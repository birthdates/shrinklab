# ShrinkLab

[![CI](https://github.com/birthdates/shrinklab/actions/workflows/ci.yml/badge.svg)](https://github.com/birthdates/shrinklab/actions/workflows/ci.yml)
[![Scala 3](https://img.shields.io/badge/Scala-3.5.2-dc322f?logo=scala&logoColor=white)](https://scala-lang.org/)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)

**ShrinkLab** is a hyper-niche developer tool for property-based testing engineers: an interactive **Shrink-Tree Explorer, Generator Distribution Analyzer, and Counterexample Minimizer** built with a zero-dependency **Scala 3** core engine and a crisp dark-mode web UI.

Instead of only printing the final shrunk counterexample, ShrinkLab records the full shrinking trace—every candidate explored, pruned passing branch, reduction rule applied, and winning path down to the minimal counterexample—alongside Shannon entropy and edge-case hit-rate analytics.

![ShrinkLab Shrink Tree Trace](docs/preview-shrink-tree.png)

## Features

- **Deterministic Scala 3 Property Engine**: Custom `SplitMix64` PRNG (`Rng`), size-aware composable `Gen[A]`, and `Shrink[A]` typeclasses for 100% seed-reproducible runs.
- **Full Shrink-Tree Tracing**: Captures root failures, intermediate shrunk failures, pruned passing candidates, reduction rules (`take-left-half`, `drop[i]`, `bisect`, `elem[i]:...`), and size metrics.
- **Generator Distribution & Bias Analysis**: Computes size/quadrant histograms, Shannon entropy (bits), and edge-case hit rates (`empty`, `singleton`, `0`, negatives, duplicates, quotes, backslashes).
- **Embedded Web Studio**: Built-in JDK virtual-thread HTTP server serving a clean, responsive dark-mode UI directly from classpath resources—no Node.js build step required.
- **5 Built-in Demo Suites**: Immediately runnable out of the box:
  1. *Buggy Sort Ordering* (`sortBy(Math.abs)` sign-loss bug)
  2. *JSON String Round-Trip* (unescaped quote/backslash bug)
  3. *Interval Overlap Bug* (degenerate `[a, a]` boundary bug)
  4. *Run-Length Encoder Edge Case* (ASCII digit collision bug)
  5. *Stable Dedup Order (Passing)* (reference passing property & coverage baseline)

![ShrinkLab Distribution and Coverage](docs/preview-distribution.png)

## Quick Start

Requires **Java 21+** and **[scala-cli](https://scala-cli.virtuslab.org/)**.

```bash
# Launch the interactive web studio on http://127.0.0.1:8080
make run

# Or run the CLI demo across all built-in property suites
make demo

# Run the MUnit test suite
make test
```

You can also invoke `scala-cli` directly without `make`:

```bash
scala-cli run . -- 8080
scala-cli run . -- --demo-cli
scala-cli test .
```

## HTTP API

The Scala 3 backend exposes two clean JSON endpoints:

- `GET /api/suites` — Returns metadata and default seeds for all built-in property suites.
- `GET /api/run?suite=<id>&seed=<hex_or_int>&tests=<10..2000>` — Executes the property, shrinks any counterexample, and returns the full shrink trace and distribution report.

## Project Structure

```text
shrinklab/
├── src/
│   ├── main/
│   │   ├── scala/shrinklab/
│   │   │   ├── Rng.scala           # Deterministic SplitMix64 PRNG
│   │   │   ├── Gen.scala           # Size-aware composable generators
│   │   │   ├── Shrink.scala        # Shrink[A] typeclass & instances
│   │   │   ├── Engine.scala        # Property runner & shrink-tree tracer
│   │   │   ├── Distribution.scala  # Entropy & edge-case coverage metrics
│   │   │   ├── Suites.scala        # Built-in demo property suites
│   │   │   ├── Json.scala          # Zero-dependency JSON serializer
│   │   │   ├── Server.scala        # Embedded JDK HttpServer & API
│   │   │   └── Main.scala          # Web server & CLI demo entrypoint
│   │   └── resources/web/          # Interactive HTML/CSS/JS studio UI
│   └── test/scala/shrinklab/
│       └── ShrinkLabSpec.scala     # MUnit test suite
├── .github/workflows/ci.yml        # GitHub Actions compile, test & smoke CI
├── docs/                           # Preview images
├── Makefile                        # One-command quick start targets
├── project.scala                   # scala-cli build configuration
└── LICENSE                         # GNU General Public License v3.0
```

## License

This project is licensed under the **GNU General Public License v3.0 (GPL-3.0)** — see the [LICENSE](LICENSE) file for details.
