package shrinklab

/** A single shrink candidate along with the rule label that produced it. */
final case class ShrinkCandidate[A](value: A, rule: String)

/** Typeclass providing ordered, size-reducing shrink candidates. */
trait Shrink[A] {
  def shrink(value: A): List[ShrinkCandidate[A]]
}

object Shrink {
  def towardZero(n: Int): List[ShrinkCandidate[Int]] = {
    if (n == 0) return Nil
    val out = scala.collection.mutable.LinkedHashMap.empty[Int, String]
    out.getOrElseUpdate(0, "zero")
    if (n < 0) out.getOrElseUpdate(-n, "negate")
    var d = n / 2
    while (d != 0 && Math.abs(d) < Math.abs(n)) {
      out.getOrElseUpdate(n - d, s"bisect($d)")
      d /= 2
    }
    if (n > 1) out.getOrElseUpdate(n - 1, "dec")
    if (n < -1) out.getOrElseUpdate(n + 1, "inc")
    out.toList.filter(_._1 != n).map { case (v, rule) => ShrinkCandidate(v, rule) }
  }

  given Shrink[Int] with {
    def shrink(value: Int): List[ShrinkCandidate[Int]] = towardZero(value)
  }

  given [A](using elemShrink: Shrink[A]): Shrink[List[A]] with {
    def shrink(xs: List[A]): List[ShrinkCandidate[List[A]]] = {
      if (xs.isEmpty) return Nil
      val buf = List.newBuilder[ShrinkCandidate[List[A]]]
      if (xs.length > 1) {
        val mid = xs.length / 2
        buf += ShrinkCandidate(xs.take(mid), "take-left-half")
        buf += ShrinkCandidate(xs.drop(mid), "take-right-half")
      }
      // Drop single elements
      xs.indices.foreach { i =>
        buf += ShrinkCandidate(xs.patch(i, Nil, 1), s"drop[$i]")
      }
      // Shrink individual elements in place (first few to keep trace crisp)
      xs.indices.take(6).foreach { i =>
        elemShrink.shrink(xs(i)).take(3).foreach { cand =>
          buf += ShrinkCandidate(xs.updated(i, cand.value), s"elem[$i]:${cand.rule}")
        }
      }
      buf.result()
    }
  }

  given Shrink[String] with {
    def shrink(s: String): List[ShrinkCandidate[String]] = {
      if (s.isEmpty) return Nil
      val buf = List.newBuilder[ShrinkCandidate[String]]
      if (s.length > 1) {
        val mid = s.length / 2
        buf += ShrinkCandidate(s.take(mid), "take-left-half")
        buf += ShrinkCandidate(s.drop(mid), "take-right-half")
      }
      s.indices.take(8).foreach { i =>
        buf += ShrinkCandidate(s.substring(0, i) + s.substring(i + 1), s"drop-char[$i]")
      }
      s.indices.take(4).foreach { i =>
        val c = s.charAt(i)
        if (c != 'a') {
          buf += ShrinkCandidate(s.updated(i, 'a'), s"simplify[$i]->'a'")
        }
      }
      buf.result()
    }
  }

  given [A, B](using sa: Shrink[A], sb: Shrink[B]): Shrink[(A, B)] with {
    def shrink(pair: (A, B)): List[ShrinkCandidate[(A, B)]] = {
      val (a, b) = pair
      sa.shrink(a).take(4).map(c => ShrinkCandidate((c.value, b), s"fst:${c.rule}")) ++
        sb.shrink(b).take(4).map(c => ShrinkCandidate((a, c.value), s"snd:${c.rule}"))
    }
  }
}
