# Language Recommendation: Kotlin for Ticket Sales Under Load

**Product Stakeholder Brief** | **Scenario 3 Evaluation** | **Juan Balderas Solorzano** | **December 10, 2026**

> **1. Scenario & Recommendation:** Scenario 3 (*Ticket Sales Under Load*) requires handling simultaneous 1–4 seat requests without overselling, partially filling orders, or misclassifying outcomes (`Confirmed`, `Not Enough Seats`, `Sold Out`, `Invalid Quantity`).  
> **Recommendation:** Adopt **Kotlin (JVM)** for the reservation core—with mandatory multi-threaded tests and a ban on manual locks—rather than falling back to plain Java or switching untested to Go or C#.

---

## 2. Why Kotlin Was Investigated

Go, C# (.NET 7), and Kotlin were ranked against three scenario needs—excluding speed, Java familiarity, and setup convenience:

* **Atomic check-and-deduct:** Kotlin tied C#; both compilers reject waiting inside idiomatic locks (`synchronized`/`withLock` in Kotlin; `lock` in C#), avoiding Go's copied-mutex trap (skipped by default `go test`).
* **Closed outcomes:** Kotlin won outright—`sealed interface` plus `when` breaks the build if any of the four outcomes is unhandled (C# warns; Go uses plain constants).
* **Simultaneous rush:** Go won because goroutines multiplex across CPU cores by default, preventing accidental serialization.

C# was the first pick only because .NET was installed, then replaced when C# beat Kotlin on zero criteria.

## 3. Language Overview

Kotlin 2.5.0 is a statically typed JVM language that compiles to a standard `.jar` executed with `java`, keeping direct interoperability with Java libraries. Structured concurrency comes from `kotlinx-coroutines-core-jvm` 1.11.0—one standalone JAR with no extra dependencies.

## 4. What Was Tested

| Experiment | Scope & Setup (8-Core Apple M1) | Key Outcome |
| :--- | :--- | :--- |
| **Exp 1: Sequential** | 20 checks (A–G rows, boundaries, invalid inputs), check-order swap, and exhaustive-`when` compile test. | 20/20 passed; swap failed 2 checks; omitting `SoldOut` failed compilation. |
| **Exp 2: Unsync Rush** | 1 `runBlocking` trap baseline (8 checks) + 2 `Dispatchers.Default` cases × 20 runs (run twice: 80 race runs). | `runBlocking` passed on 1 thread with no lock; Case 2 oversold in 19/20 runs (up to +34 seats). |
| **Exp 3: Sync Uniform** | `synchronized(lock)` across 3 uniform cases × 100 runs (300 runs) + 3 lock/`delay` compile checks. | 300/300 passed (medians: 1.26 ms, 0.12 ms, 0.15 ms); `synchronized` & `withLock` rejected `delay()`. |
| **Exp 4: Sync Mixed** | 3 mixed-qty cases (1–4 + invalid) × 100 runs (300 runs) + M1 (no lock, 2,100 runs) & M2 (qty `1..5`). | 300/300 passed (Normal median 0.74 ms); M1 oversold up to +82 seats (182/100); M2 failed 100/100. |

## 5. What Was Learned

* **Worked:** `synchronized(lock)` held every invariant across all 600 synchronized runs (594 verified on 2+ threads; 6 Exp 3 Boundary runs ran on 1 thread). All 20 sequential checks passed, missing a `when` branch failed the build, and median rush times stayed low: **1.26 ms** (Exp 3 Normal, 1,000 × 1), **0.12 ms** (Exp 3 Boundary, 200 × 2), and **0.74 ms** (Exp 4 Normal, 500 × 1–4).
* **Failed or surprised us:**
  1. *Silent overselling:* Unsynchronized Exp 2 oversold in 19/20 Case 2 runs (up to +34 seats; +26 recorded), yet `remaining` never went negative in all 80 Exp 2 runs. Under Exp 4 M1, mixed traffic sold up to 182 seats on capacity 100 (+82), hitting `remaining = -1` only twice in 2,100 mutant runs—`remaining >= 0` misses lost updates; asserting `sold + remaining == capacity` caught them.
  2. *`runBlocking` trap:* Plain `runBlocking` ran on 1 thread and passed all 8 checks without a lock.
  3. *Lock boundary:* `kotlinc 2.5.0` rejected `delay(1)` inside both `synchronized` and `withLock` (disproving our prediction that `withLock` would compile), while manual `lock()`/`unlock()` compiled cleanly.
* **Not tested:** Go and C# were docs-only (never run); same-seed repeatability (`Random(7)` twice) was unchecked; 2+ threads proved multi-threaded execution, not simultaneous lock contention; moving `InvalidQuantity` after seat checks was not mutation-tested; and testing stayed on one 8-core M1 without a database, network, or multiple servers.

## 6. Recommendation, Trade-offs, Risks & Next Steps

**Verdict — Use Kotlin (not a plain-Java fallback):** Experiments supported the Dec 8 choice. On the hardest need—atomic check-and-deduct for variable quantities—Kotlin's `synchronized`/`withLock` matches C#'s `lock` by catching mid-lock suspension at compile time while avoiding Go's copied-mutex trap. Go stays cleaner on paper for default multi-core scheduling, but Kotlin's exhaustive sealed outcomes and JVM interop fit rule-heavy ticket logic better.

* **Confidence:** High on Kotlin's in-memory invariants; moderate on the three-way ranking (Go/C# are docs-only).
* **Risks:** (1) `runBlocking` silently turns concurrency tests single-threaded; (2) manual `lock()`/`unlock()` bypasses compiler protection; (3) reading `remaining` without `lock` is unsafe for live seat displays.
* **Next steps:** Enforce `Dispatchers.Default` plus distinct-thread checks in CI, ban manual `ReentrantLock` pairs in code review, prototype database-backed multi-node locking, and benchmark Go only if infrastructure favors a non-JVM stack.

## 7. Developer Experience

Kotlin felt concise and low-ceremony next to Java: sealed interfaces, `1..4` range checks, and single-JAR coroutines kept `Show.kt` under 40 lines with strong compile-time safety. The highlight was watching experiments overturn two predictions—seeing lost updates hide 34 (and later 82) oversold seats behind `remaining = 0`, and finding `kotlinc` caught `withLock { delay(1) }` at compile time.