package shrinklab

final case class Bucket(label: String, count: Int, percent: Double)
final case class EdgeCaseMetric(label: String, count: Int, hitRatePercent: Double)

final case class DistributionReport(
  sampleCount: Int,
  entropyBits: Double,
  buckets: List[Bucket],
  edgeCases: List[EdgeCaseMetric]
)

object Distribution {
  def analyze(
    total: Int,
    rawBuckets: List[(String, Int)],
    rawEdges: List[(String, Int)]
  ): DistributionReport = {
    val safeTotal = Math.max(1, total)
    val buckets = rawBuckets.map { case (label, count) =>
      Bucket(label, count, round1((count.toDouble / safeTotal) * 100.0))
    }
    val edges = rawEdges.map { case (label, count) =>
      EdgeCaseMetric(label, count, round1((count.toDouble / safeTotal) * 100.0))
    }
    val sum = rawBuckets.map(_._2).sum.toDouble
    val entropy =
      if (sum <= 0.0) 0.0
      else {
        rawBuckets.foldLeft(0.0) { case (acc, (_, c)) =>
          if (c <= 0) acc
          else {
            val p = c.toDouble / sum
            acc - p * (Math.log(p) / Math.log(2.0))
          }
        }
      }
    DistributionReport(total, round2(entropy), buckets, edges)
  }

  def forIntLists(samples: List[List[Int]]): DistributionReport = {
    val b0 = samples.count(_.isEmpty)
    val b1 = samples.count(xs => xs.length >= 1 && xs.length <= 2)
    val b2 = samples.count(xs => xs.length >= 3 && xs.length <= 5)
    val b3 = samples.count(xs => xs.length >= 6 && xs.length <= 9)
    val b4 = samples.count(_.length >= 10)

    val containsZero = samples.count(_.contains(0))
    val containsNeg = samples.count(_.exists(_ < 0))
    val hasDuplicates = samples.count(xs => xs.distinct.length < xs.length)
    val singletons = samples.count(_.length == 1)

    analyze(
      samples.length,
      List("len 0" -> b0, "len 1-2" -> b1, "len 3-5" -> b2, "len 6-9" -> b3, "len 10+" -> b4),
      List(
        "empty list" -> b0,
        "singleton" -> singletons,
        "contains 0" -> containsZero,
        "contains negative" -> containsNeg,
        "has duplicates" -> hasDuplicates
      )
    )
  }

  def forStrings(samples: List[String]): DistributionReport = {
    val b0 = samples.count(_.isEmpty)
    val b1 = samples.count(s => s.length >= 1 && s.length <= 3)
    val b2 = samples.count(s => s.length >= 4 && s.length <= 7)
    val b3 = samples.count(s => s.length >= 8 && s.length <= 12)
    val b4 = samples.count(_.length >= 13)

    val hasQuote = samples.count(_.contains('"'))
    val hasBackslash = samples.count(_.contains('\\'))
    val hasSpace = samples.count(_.contains(' '))
    val hasBrace = samples.count(s => s.contains('{') || s.contains('}'))

    analyze(
      samples.length,
      List("len 0" -> b0, "len 1-3" -> b1, "len 4-7" -> b2, "len 8-12" -> b3, "len 13+" -> b4),
      List(
        "empty string" -> b0,
        "contains quote" -> hasQuote,
        "contains backslash" -> hasBackslash,
        "contains brace" -> hasBrace,
        "contains space" -> hasSpace
      )
    )
  }

  def forIntPairs(samples: List[(Int, Int)]): DistributionReport = {
    val q1 = samples.count { case (a, b) => a >= 0 && b >= 0 }
    val q2 = samples.count { case (a, b) => a < 0 && b >= 0 }
    val q3 = samples.count { case (a, b) => a < 0 && b < 0 }
    val q4 = samples.count { case (a, b) => a >= 0 && b < 0 }

    val eq = samples.count { case (a, b) => a == b }
    val inverted = samples.count { case (a, b) => a > b }
    val zeroTouching = samples.count { case (a, b) => a == 0 || b == 0 }
    val adjacent = samples.count { case (a, b) => Math.abs(a - b) == 1 }

    analyze(
      samples.length,
      List("(+,+)" -> q1, "(-,+)" -> q2, "(-,-)" -> q3, "(+,-)" -> q4),
      List(
        "a == b" -> eq,
        "a > b (inverted)" -> inverted,
        "touches zero" -> zeroTouching,
        "adjacent (|a-b|=1)" -> adjacent
      )
    )
  }

  private def round1(d: Double): Double = Math.round(d * 10.0) / 10.0
  private def round2(d: Double): Double = Math.round(d * 100.0) / 100.0
}
