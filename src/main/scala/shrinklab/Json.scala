package shrinklab

/** Zero-dependency JSON serializer for ShrinkLab API responses. */
object Json {
  def esc(s: String): String = {
    val sb = new StringBuilder(s.length + 2)
    sb.append('"')
    var i = 0
    while (i < s.length) {
      s.charAt(i) match {
        case '"'  => sb.append("\\\"")
        case '\\' => sb.append("\\\\")
        case '\n' => sb.append("\\n")
        case '\r' => sb.append("\\r")
        case '\t' => sb.append("\\t")
        case c if c < ' ' => sb.append(f"\\u${c.toInt}%04x")
        case c    => sb.append(c)
      }
      i += 1
    }
    sb.append('"')
    sb.toString()
  }

  private def optStr(o: Option[String]): String = o.map(esc).getOrElse("null")
  private def optInt(o: Option[Int]): String = o.map(_.toString).getOrElse("null")

  def encodeSuiteList(suites: List[SuiteMetadata]): String = {
    val items = suites.map { s =>
      s"""{"id":${esc(s.id)},"name":${esc(s.name)},"category":${esc(s.category)},"description":${esc(s.description)},"defaultSeed":${esc(s.defaultSeed)}}"""
    }
    s"[${items.mkString(",")}]"
  }

  def encodeNode(n: ShrinkNode): String =
    s"""{"id":${n.id},"parentId":${optInt(n.parentId)},"depth":${n.depth},"value":${esc(n.value)},"rule":${esc(n.rule)},"status":${esc(n.status.label)},"sizeMetric":${n.sizeMetric},"winningPath":${n.winningPath}}"""

  def encodeDistribution(d: DistributionReport): String = {
    val bs = d.buckets.map(b => s"""{"label":${esc(b.label)},"count":${b.count},"percent":${b.percent}}""").mkString(",")
    val es = d.edgeCases.map(e => s"""{"label":${esc(e.label)},"count":${e.count},"hitRatePercent":${e.hitRatePercent}}""").mkString(",")
    s"""{"sampleCount":${d.sampleCount},"entropyBits":${d.entropyBits},"buckets":[$bs],"edgeCases":[$es]}"""
  }

  def encodeResult(r: PropertyRunResult): String = {
    val trace = r.trace.map(encodeNode).mkString(",")
    s"""{"suiteId":${esc(r.suiteId)},"name":${esc(r.name)},"category":${esc(r.category)},"description":${esc(r.description)},"seed":${esc(r.seed)},"testsRun":${r.testsRun},"maxTests":${r.maxTests},"passed":${r.passed},"initialCounterexample":${optStr(r.initialCounterexample)},"minimalCounterexample":${optStr(r.minimalCounterexample)},"initialSize":${r.initialSize},"minimalSize":${r.minimalSize},"reductionPercent":${r.reductionPercent},"shrinkSteps":${r.shrinkSteps},"candidatesExplored":${r.candidatesExplored},"durationMs":${r.durationMs},"trace":[$trace],"distribution":${encodeDistribution(r.distribution)}}"""
  }

  def encodeError(message: String): String =
    s"""{"error":${esc(message)}}"""
}
