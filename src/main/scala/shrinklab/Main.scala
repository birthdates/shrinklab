package shrinklab

@main def run(args: String*): Unit = {
  val port = args.headOption.flatMap(_.toIntOption).getOrElse(8080)
  if (args.contains("--demo-cli")) {
    println("ShrinkLab — Property-Based Shrink-Tree Studio (CLI Demo)")
    println("=" * 60)
    Suites.all.foreach { s =>
      val seed = Rng.parseSeed(s.defaultSeed).getOrElse(42L)
      Suites.runById(s.id, seed, 200).foreach { res =>
        val status = if (res.passed) "PASS" else "FAIL"
        println(f"[$status] ${res.name}%-30s tests=${res.testsRun}%3d shrinks=${res.shrinkSteps}%2d reduced=${res.reductionPercent}%5.1f%%")
        res.minimalCounterexample.foreach(c => println(s"       minimal: $c"))
      }
    }
  } else {
    val server = Server.start(port)
    println(s"ShrinkLab running at http://127.0.0.1:$port")
    println("Press Ctrl+C to stop.")
    val latch = new java.util.concurrent.CountDownLatch(1)
    Runtime.getRuntime.addShutdownHook(new Thread(() => {
      server.stop(0)
      latch.countDown()
    }))
    latch.await()
  }
}
