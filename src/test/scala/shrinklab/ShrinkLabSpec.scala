package shrinklab

import munit.FunSuite
import Shrink.given

class ShrinkLabSpec extends FunSuite {
  test("SplitMix64 Rng is deterministic for the same seed") {
    val (a1, r1) = Rng.fromSeed(42L).nextLong
    val (a2, r2) = Rng.fromSeed(42L).nextLong
    assertEquals(a1, a2)
    assertEquals(r1.nextInt._1, r2.nextInt._1)
  }

  test("Rng.parseSeed handles hex and decimal") {
    assertEquals(Rng.parseSeed("42"), Some(42L))
    assertEquals(Rng.parseSeed("0x2a"), Some(42L))
    assertEquals(Rng.parseSeed("not-a-seed"), None)
  }

  test("Shrink[Int] converges toward zero without duplicating input") {
    val cands = summon[Shrink[Int]].shrink(-10)
    assert(cands.nonEmpty)
    assert(cands.exists(_.value == 0))
    assert(!cands.exists(_.value == -10))
  }

  test("Shrink[List[Int]] proposes smaller sublists") {
    val cands = summon[Shrink[List[Int]]].shrink(List(5, -2, 9, 1))
    assert(cands.exists(_.value.length < 4))
    assert(cands.exists(_.rule == "take-left-half"))
  }

  test("Engine finds and shrinks JSON escape counterexample") {
    val res = Suites.runById("json-escape", 0x9e3779b97f4a7c15L, 200).get
    assert(!res.passed)
    assert(res.minimalCounterexample.isDefined)
    assert(res.shrinkSteps > 0)
    assert(res.reductionPercent > 50.0)
    assert(res.trace.exists(_.status == NodeStatus.RootFailure))
    assert(res.trace.exists(_.status == NodeStatus.Minimal))
  }

  test("Engine finds minimal passing suite with empty shrink trace") {
    val res = Suites.runById("dedup-preserve", 0x00c0ffee12345678L, 120).get
    assert(res.passed)
    assertEquals(res.trace, Nil)
    assert(res.distribution.sampleCount == 120)
    assert(res.distribution.entropyBits >= 0.0)
  }

  test("JSON encoder escapes quotes and backslashes cleanly") {
    val encoded = Json.esc("a\"b\\c")
    assertEquals(encoded, "\"a\\\"b\\\\c\"")
  }
}
