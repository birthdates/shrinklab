package shrinklab

/** Composable, size-aware generator producing deterministic values from an Rng. */
final case class Gen[A](run: (Int, Rng) => (A, Rng)) {
  def map[B](f: A => B): Gen[B] =
    Gen((size, rng) => {
      val (a, next) = run(size, rng)
      (f(a), next)
    })

  def flatMap[B](f: A => Gen[B]): Gen[B] =
    Gen((size, rng) => {
      val (a, r1) = run(size, rng)
      f(a).run(size, r1)
    })

  def sample(size: Int, rng: Rng): A = run(size, rng)._1

  def samples(count: Int, maxSize: Int, seed: Long): List[A] = {
    var r = Rng.fromSeed(seed)
    val buf = List.newBuilder[A]
    var i = 0
    while (i < count) {
      val size = if (maxSize <= 0) 0 else (i % maxSize) + 1
      val (v, next) = run(size, r)
      buf += v
      r = next
      i += 1
    }
    buf.result()
  }
}

object Gen {
  def const[A](value: A): Gen[A] = Gen((_, rng) => (value, rng))

  def intBetween(min: Int, max: Int): Gen[Int] =
    Gen((_, rng) => rng.nextIntBetween(min, max))

  def sizedInt(scale: Int = 2): Gen[Int] =
    Gen((size, rng) => {
      val bound = Math.max(1, size * scale)
      // Bias slightly toward edge cases (0, -1, 1, bound, -bound) for stronger PBT coverage
      val (roll, r1) = rng.nextIntBetween(0, 19)
      roll match {
        case 0 => (0, r1)
        case 1 => (1, r1)
        case 2 => (-1, r1)
        case 3 => (bound, r1)
        case 4 => (-bound, r1)
        case _ => r1.nextIntBetween(-bound, bound)
      }
    })

  def boolean: Gen[Boolean] = Gen((_, rng) => rng.nextBoolean)

  def listOf[A](elem: Gen[A], maxLen: Int = 12): Gen[List[A]] =
    Gen((size, rng) => {
      val cap = Math.min(maxLen, Math.max(0, size))
      val (len, r1) = rng.nextIntBetween(0, cap)
      var r = r1
      val buf = List.newBuilder[A]
      var i = 0
      while (i < len) {
        val (v, next) = elem.run(size, r)
        buf += v
        r = next
        i += 1
      }
      (buf.result(), r)
    })

  def nonEmptyListOf[A](elem: Gen[A], maxLen: Int = 12): Gen[List[A]] =
    Gen((size, rng) => {
      val cap = Math.max(1, Math.min(maxLen, Math.max(1, size)))
      val (len, r1) = rng.nextIntBetween(1, cap)
      var r = r1
      val buf = List.newBuilder[A]
      var i = 0
      while (i < len) {
        val (v, next) = elem.run(size, r)
        buf += v
        r = next
        i += 1
      }
      (buf.result(), r)
    })

  def charAlphaNum: Gen[Char] = {
    val alphabet = "abcdefghijklmnopqrstuvwxyz0123456789\"\\/{}[]:,-_ "
    intBetween(0, alphabet.length - 1).map(alphabet.charAt)
  }

  def stringOf(elem: Gen[Char], maxLen: Int = 16): Gen[String] =
    listOf(elem, maxLen).map(_.mkString)

  def oneOf[A](items: IndexedSeq[A]): Gen[A] =
    intBetween(0, items.length - 1).map(items.apply)
}
