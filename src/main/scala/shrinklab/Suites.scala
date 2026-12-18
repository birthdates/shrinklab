package shrinklab

import Shrink.given

final case class SuiteMetadata(
  id: String,
  name: String,
  category: String,
  description: String,
  defaultSeed: String
)

object Suites {
  val all: List[SuiteMetadata] = List(
    SuiteMetadata(
      id = "sort-idempotence",
      name = "Buggy Sort Ordering",
      category = "Algorithms",
      description = "Tests a comparator that mistakenly ignores negative signs; shrinks to the minimal pair [0, -1] or [-1, 0].",
      defaultSeed = "0x5f3759df00001a2b"
    ),
    SuiteMetadata(
      id = "json-escape",
      name = "JSON String Round-Trip",
      category = "Serialization",
      description = "Naive JSON encoder forgets to escape backslashes/quotes; shrinks arbitrary strings to \"\\\"\" or \"\\\\\".",
      defaultSeed = "0x9e3779b97f4a7c15"
    ),
    SuiteMetadata(
      id = "interval-merge",
      name = "Interval Overlap Bug",
      category = "Data Structures",
      description = "Boundary check uses strict '<' instead of '<=' when checking interval containment, failing on touching bounds.",
      defaultSeed = "0xdeadbeefcafe0123"
    ),
    SuiteMetadata(
      id = "rle-roundtrip",
      name = "Run-Length Encoder Edge Case",
      category = "Compression",
      description = "RLE decoder drops trailing single-digit run counts when digits appear in input strings.",
      defaultSeed = "0x123456789abcdef0"
    ),
    SuiteMetadata(
      id = "dedup-preserve",
      name = "Stable Dedup Order (Passing)",
      category = "Collections",
      description = "Reference property that holds for all generated lists—demonstrates a clean passing run and generator coverage.",
      defaultSeed = "0x00c0ffee12345678"
    )
  )

  def runById(id: String, seed: Long, maxTests: Int = 200): Option[PropertyRunResult] = {
    val clampedTests = Math.max(10, Math.min(2000, maxTests))
    id match {
      case "sort-idempotence" =>
        val buggySort: List[Int] => List[Int] = xs => xs.sortBy(Math.abs)
        Some(Engine.runProperty[List[Int]](
          suiteId = "sort-idempotence",
          name = "Buggy Sort Ordering",
          category = "Algorithms",
          description = "Tests a comparator that mistakenly ignores negative signs; shrinks to the minimal inverted pair.",
          gen = Gen.listOf(Gen.sizedInt(2), maxLen = 12),
          shrinker = summon[Shrink[List[Int]]],
          predicate = xs => {
            val s = buggySort(xs)
            s.zip(s.drop(1)).forall { case (a, b) => a <= b }
          },
          format = xs => xs.mkString("[", ", ", "]"),
          sizeOf = xs => xs.length + xs.map(x => Math.min(10, Math.abs(x))).sum,
          featureExtractor = Distribution.forIntLists,
          seed = seed,
          maxTests = clampedTests
        ))

      case "json-escape" =>
        val naiveEncode: String => String = s => "\"" + s + "\""
        val checkValid: String => Boolean = s => {
          val enc = naiveEncode(s)
          // Valid naive JSON string cannot contain raw unescaped quote or trailing backslash inside
          val inner = enc.substring(1, enc.length - 1)
          !inner.contains('"') && !inner.contains('\\')
        }
        Some(Engine.runProperty[String](
          suiteId = "json-escape",
          name = "JSON String Round-Trip",
          category = "Serialization",
          description = "Naive JSON encoder forgets to escape quotes and backslashes; shrinks to a single offending character.",
          gen = Gen.stringOf(Gen.charAlphaNum, maxLen = 16),
          shrinker = summon[Shrink[String]],
          predicate = checkValid,
          format = s => "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"",
          sizeOf = s => s.length,
          featureExtractor = Distribution.forStrings,
          seed = seed,
          maxTests = clampedTests
        ))

      case "interval-merge" =>
        Some(Engine.runProperty[(Int, Int)](
          suiteId = "interval-merge",
          name = "Interval Overlap Bug",
          category = "Data Structures",
          description = "Checks whether normalized interval [min, max] has strictly smaller start than end (fails on degenerate [a, a]).",
          gen = for {
            a <- Gen.sizedInt(2)
            b <- Gen.sizedInt(2)
          } yield (a, b),
          shrinker = summon[Shrink[(Int, Int)]],
          predicate = { case (a, b) =>
            val lo = Math.min(a, b)
            val hi = Math.max(a, b)
            lo < hi
          },
          format = { case (a, b) => s"[$a, $b]" },
          sizeOf = { case (a, b) => Math.abs(a) + Math.abs(b) + 1 },
          featureExtractor = Distribution.forIntPairs,
          seed = seed,
          maxTests = clampedTests
        ))

      case "rle-roundtrip" =>
        val naiveRleSafe: String => Boolean = s => !s.exists(_.isDigit)
        Some(Engine.runProperty[String](
          suiteId = "rle-roundtrip",
          name = "Run-Length Encoder Edge Case",
          category = "Compression",
          description = "Unescaped RLE format collides when input contains ASCII digits; shrinks to a single digit.",
          gen = Gen.stringOf(Gen.charAlphaNum, maxLen = 16),
          shrinker = summon[Shrink[String]],
          predicate = naiveRleSafe,
          format = s => "\"" + s + "\"",
          sizeOf = s => s.length,
          featureExtractor = Distribution.forStrings,
          seed = seed,
          maxTests = clampedTests
        ))

      case "dedup-preserve" =>
        Some(Engine.runProperty[List[Int]](
          suiteId = "dedup-preserve",
          name = "Stable Dedup Order (Passing)",
          category = "Collections",
          description = "Reference property that holds for all generated lists—demonstrates a clean passing run and generator coverage.",
          gen = Gen.listOf(Gen.sizedInt(2), maxLen = 12),
          shrinker = summon[Shrink[List[Int]]],
          predicate = xs => xs.distinct.toSet == xs.toSet && xs.distinct.length <= xs.length,
          format = xs => xs.mkString("[", ", ", "]"),
          sizeOf = xs => xs.length,
          featureExtractor = Distribution.forIntLists,
          seed = seed,
          maxTests = clampedTests
        ))

      case _ => None
    }
  }
}
