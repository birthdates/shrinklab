package shrinklab

enum NodeStatus(val label: String) {
  case RootFailure extends NodeStatus("root_failure")
  case ShrunkFailure extends NodeStatus("shrunk_failure")
  case Minimal extends NodeStatus("minimal")
  case Passed extends NodeStatus("passed")
  case Discarded extends NodeStatus("discarded")
}

final case class ShrinkNode(
  id: Int,
  parentId: Option[Int],
  depth: Int,
  value: String,
  rule: String,
  status: NodeStatus,
  sizeMetric: Int,
  winningPath: Boolean
)

final case class PropertyRunResult(
  suiteId: String,
  name: String,
  category: String,
  description: String,
  seed: String,
  testsRun: Int,
  maxTests: Int,
  passed: Boolean,
  initialCounterexample: Option[String],
  minimalCounterexample: Option[String],
  initialSize: Int,
  minimalSize: Int,
  reductionPercent: Double,
  shrinkSteps: Int,
  candidatesExplored: Int,
  durationMs: Double,
  trace: List[ShrinkNode],
  distribution: DistributionReport
)

object Engine {
  def runProperty[A](
    suiteId: String,
    name: String,
    category: String,
    description: String,
    gen: Gen[A],
    shrinker: Shrink[A],
    predicate: A => Boolean,
    format: A => String,
    sizeOf: A => Int,
    featureExtractor: List[A] => DistributionReport,
    seed: Long,
    maxTests: Int = 200,
    maxShrinkSteps: Int = 40
  ): PropertyRunResult = {
    val startNs = System.nanoTime()
    var rng = Rng.fromSeed(seed)
    val sampled = List.newBuilder[A]

    var i = 0
    var failing: Option[A] = None
    var testsRun = 0

    while (i < maxTests) {
      val size = Math.min(20, (i / 4) + 2)
      val (v, nextRng) = gen.run(size, rng)
      rng = nextRng
      sampled += v
      if (failing.isEmpty) {
        testsRun += 1
        val ok = try predicate(v) catch { case _: Throwable => false }
        if (!ok) failing = Some(v)
      }
      i += 1
    }

    val distReport = featureExtractor(sampled.result())

    failing match {
      case None =>
        val elapsedMs = (System.nanoTime() - startNs) / 1e6
        PropertyRunResult(
          suiteId = suiteId,
          name = name,
          category = category,
          description = description,
          seed = Rng.toHex(seed),
          testsRun = testsRun,
          maxTests = maxTests,
          passed = true,
          initialCounterexample = None,
          minimalCounterexample = None,
          initialSize = 0,
          minimalSize = 0,
          reductionPercent = 0.0,
          shrinkSteps = 0,
          candidatesExplored = 0,
          durationMs = round2(elapsedMs),
          trace = Nil,
          distribution = distReport
        )

      case Some(rootVal) =>
        val nodes = scala.collection.mutable.ArrayBuffer.empty[ShrinkNode]
        var nextId = 0
        def addNode(
          parentId: Option[Int],
          depth: Int,
          v: A,
          rule: String,
          status: NodeStatus,
          winning: Boolean
        ): Int = {
          val id = nextId
          nextId += 1
          nodes += ShrinkNode(id, parentId, depth, format(v), rule, status, sizeOf(v), winning)
          id
        }

        val rootId = addNode(None, 0, rootVal, "initial-failure", NodeStatus.RootFailure, winning = true)
        var currentVal = rootVal
        var currentId = rootId
        var currentDepth = 0
        var shrinkSteps = 0
        var candidatesExplored = 0
        val seen = scala.collection.mutable.HashSet[String](format(rootVal))

        var keepShrinking = true
        while (keepShrinking && shrinkSteps < maxShrinkSteps) {
          keepShrinking = false
          val candidates = shrinker.shrink(currentVal).take(10)
          var j = 0
          while (j < candidates.length && !keepShrinking) {
            val cand = candidates(j)
            val formatted = format(cand.value)
            if (!seen.contains(formatted)) {
              seen += formatted
              candidatesExplored += 1
              val ok = try predicate(cand.value) catch { case _: Throwable => false }
              if (!ok) {
                val cid = addNode(Some(currentId), currentDepth + 1, cand.value, cand.rule, NodeStatus.ShrunkFailure, winning = true)
                currentVal = cand.value
                currentId = cid
                currentDepth += 1
                shrinkSteps += 1
                keepShrinking = true
              } else {
                addNode(Some(currentId), currentDepth + 1, cand.value, cand.rule, NodeStatus.Passed, winning = false)
              }
            }
            j += 1
          }
        }

        // Mark final winning node as Minimal
        val idx = nodes.indexWhere(_.id == currentId)
        if (idx >= 0) {
          nodes(idx) = nodes(idx).copy(status = NodeStatus.Minimal)
        }

        val initSz = Math.max(1, sizeOf(rootVal))
        val minSz = sizeOf(currentVal)
        val reduction = Math.max(0.0, Math.min(100.0, ((initSz - minSz).toDouble / initSz.toDouble) * 100.0))
        val elapsedMs = (System.nanoTime() - startNs) / 1e6

        PropertyRunResult(
          suiteId = suiteId,
          name = name,
          category = category,
          description = description,
          seed = Rng.toHex(seed),
          testsRun = testsRun,
          maxTests = maxTests,
          passed = false,
          initialCounterexample = Some(format(rootVal)),
          minimalCounterexample = Some(format(currentVal)),
          initialSize = sizeOf(rootVal),
          minimalSize = minSz,
          reductionPercent = round2(reduction),
          shrinkSteps = shrinkSteps,
          candidatesExplored = candidatesExplored,
          durationMs = round2(elapsedMs),
          trace = nodes.toList,
          distribution = distReport
        )
    }
  }

  private def round2(d: Double): Double = Math.round(d * 100.0) / 100.0
}
