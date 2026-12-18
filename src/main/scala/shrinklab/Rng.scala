package shrinklab

/** Deterministic, splittable 64-bit PRNG based on SplitMix64.
  * Every property run and shrink trace is 100% reproducible from its seed.
  */
final case class Rng(state: Long) {
  def nextLong: (Long, Rng) = {
    val nextState = state + 0x9e3779b97f4a7c15L
    var z = nextState
    z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L
    z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL
    z = z ^ (z >>> 31)
    (z, Rng(nextState))
  }

  def nextInt: (Int, Rng) = {
    val (l, r) = nextLong
    ((l >>> 32).toInt, r)
  }

  def nextIntBetween(minInclusive: Int, maxInclusive: Int): (Int, Rng) = {
    require(minInclusive <= maxInclusive, s"Invalid range: [$minInclusive, $maxInclusive]")
    if (minInclusive == maxInclusive) return (minInclusive, this)
    val range = maxInclusive.toLong - minInclusive.toLong + 1L
    val (l, r) = nextLong
    val nonNeg = l & Long.MaxValue
    val value = minInclusive + (nonNeg % range).toInt
    (value, r)
  }

  def nextDouble: (Double, Rng) = {
    val (l, r) = nextLong
    (((l >>> 11) * (1.0 / (1L << 53))), r)
  }

  def nextBoolean: (Boolean, Rng) = {
    val (l, r) = nextLong
    ((l & 1L) == 0L, r)
  }

  def split: (Rng, Rng) = {
    val (s1, r1) = nextLong
    val (s2, _) = r1.nextLong
    (Rng(s1), Rng(s2))
  }
}

object Rng {
  def fromSeed(seed: Long): Rng = Rng(seed)
  def toHex(seed: Long): String = f"0x$seed%016x"
  def parseSeed(raw: String): Option[Long] = {
    val trimmed = raw.trim
    try {
      if (trimmed.startsWith("0x") || trimmed.startsWith("0X"))
        Some(java.lang.Long.parseUnsignedLong(trimmed.drop(2), 16))
      else
        Some(trimmed.toLong)
    } catch {
      case _: NumberFormatException => None
    }
  }
}
