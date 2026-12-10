# Evaluation

## Results
Summary table per experiment is in each experiment's README. Here: what held up across them.

Across four isolated experiments on an 8-core Apple M1 (`kotlinc 2.5.0`, `kotlinx-coroutines-core-jvm 1.11.0`), the core concurrency, validation, and type-exhaustiveness behaviors held up as follows:

- **Sequential Baseline & Outcome Modeling (`exp1-sequential-rules`):** All 20/20 automated checks passed (exit code 0) across Normal (A–G table, capacity 10), Boundary/near-miss (8 checks), and Invalid (5 checks: 2 invalid capacities `Show(0)` and `Show(-5)` throwing `IllegalArgumentException`, and 3 invalid quantities `0`, `-1`, `5` returning `InvalidQuantity`). Mutation checks in a scratchpad copy confirmed the test suite and compiler catch regressions: swapping `SoldOut` and `NotEnoughSeats` check order failed exactly 2 checks (E and B8; 18 passed, 2 failed, exit 1), and deleting the `is SoldOut` branch from `describe()` failed compilation (`kotlinc` exit 1) under Kotlin's exhaustiveness check.
- **Single-Thread Trap & Unsynchronized Races (`exp2-unsynchronized-rush`):**
  - Case 1 (`runBlocking` alone, no lock): Passed all 8/8 checks (100 confirmed, 900 `SoldOut`, 0 remaining, 1 distinct thread ID), confirming that a single-threaded event loop leaves the race bug in place without ever exercising it on unsynchronized code.
  - Cases 2 & 3 (`Dispatchers.Default` + `CompletableDeferred` gate, no lock): Broke seat-conservation invariants (`sold + remaining == capacity`) in 38/40 runs in the recorded batch (19/20 in Case 2 with 100–126 confirmed across 5–8 threads; 19/20 in Case 3 with 100–119 confirmed) and 74/80 runs across both batches (19/20 and 17/20 in the first batch). Stateless `InvalidQuantity == 500` held 20/20 in both Case 3 batches because `quantity !in 1..4` never touches shared `remaining`. Across all 80 inspected race runs, `remaining` ended at 0 every single time (never < 0), proving that lost updates—not negative seat counts—are the dominant failure mode.
- **Synchronized Uniform Rushes & Compiler Guard (`exp3-synchronized-uniform-rush`):**
  - Compile Check (`kotlinc 2.5.0`): Placing `delay(1)` inside `synchronized(lock)` (File A) and inside `ReentrantLock.withLock` (File B) both failed compilation (exit 1: `error: the 'delay' suspension point is inside a critical section.`), whereas manual `lock.lock()` / `try-finally` / `lock.unlock()` (File C) compiled cleanly (exit 0).
  - 300-Run Suite: All 300/300 runs passed (exit 0) across Normal (100/100, cap 100, 1,000 × 1, median 1.26 ms, cold first run 8.37 ms, 89/100 distinct winner sets), Boundary (100/100, cap 50, 200 × 2, median 0.12 ms, 94/100 multi-threaded, 6 single-thread runs, 54/100 distinct winner sets), and Invalid (100/100, cap 50, 100 × 0 + 100 × 5, median 0.15 ms, 98/100 multi-threaded, 2 single-thread runs).
- **Synchronized Mixed Rushes & Mutation Suite (`exp4-synchronized-mixed-rush`):**
  - 300-Run Suite: All 300/300 runs passed (exit 0) across Normal (100/100, cap 100, 500 × `1..4`, `remaining == 0` in all 100 runs, `NotEnoughSeats` 0–16 in the recorded batch, 2–8 threads, 94/100 distinct winner sets, 0.485 / 0.740 / 4.213 ms min/median/max), Boundary (100/100, cap 5, 50 × `1..3`, `remaining == 0` in all 100 runs, `NotEnoughSeats` 0–11 in the recorded batch, 2–8 threads with no 1-thread runs, 85/100 distinct winner sets), and Invalid (100/100, cap 100, 400 × `1..4` + 50 × 0 + 50 × 5 shuffled, 99/100 multi-threaded, 1 single-thread run, 100/100 distinct winner sets, passing both `{0..5}` input coverage and per-request `(outcome is InvalidQuantity) == (request.quantity !in 1..4)`).
  - Mutation & Order-Swap Checks: Removing `synchronized` (M1) failed 173/300 initial runs (67/100 Normal, 10/100 Boundary, 96/100 Invalid; `remaining < 0` occurred once). Widening `1..4` to `1..5` (M2) failed 0/100 Normal/Boundary and 100/100 Invalid (`InvalidQuantity == 50` instead of 100). Running 1,800 additional M1 order-swap runs refuted the hypothesis that Position 3's faster runtime (0.28–0.36 ms vs. 0.69–0.75 ms in Position 1) increases failure rates—Normal dropped from 70–83 failures in Position 1 to 51–54 in Position 3, and overlapping ranges (66–91 Invalid vs. 70–83 Normal in original order) did not establish a reliable difference between workload mixes. Across all 2,100 M1 runs, `remaining < 0` occurred only twice.

## Requirements: tested, passed, failed, or not tested
| # | Requirement | Status | Evidence |
|---|---|---|---|
| 1 | All-or-nothing purchase | Tested and passed | Verified in Exp 1 (20/20 checks), Exp 3 (300/300 runs, including 100 Boundary runs with quantity 2), and Exp 4 (300/300 runs with mixed quantities `1..4`, `seatsGranted == quantity`, and `remaining >= 0`). |
| 2 | No overselling under concurrency | Tested and passed | Unsynchronized runs failed in Exp 2 (38/40 recorded, 74/80 total) and Exp 4 M1 (173/300 initial), while synchronized runs passed with zero overselling in Exp 3 (300/300; 94/100 Boundary and 98/100 Invalid multi-threaded) and Exp 4 (300/300; 100/100 Normal, 100/100 Boundary, 99/100 Invalid multi-threaded). |
| 3 | Visibility of every outcome and remaining seats | Tested and passed | Manager/caller observability verified via `outcomes.size == requests.size` and final remaining output across Exp 1 (20/20), Exp 3 (300/300), and Exp 4 (300/300), plus `kotlinc` exit 1 on missing `when` branch in Exp 1. |
| 4 | Rush timing for the manager | Tested and passed | Per-rush duration recorded across all 300/300 Exp 3 runs and 300/300 Exp 4 runs (e.g., Exp 4 Normal 0.485 / 0.740 / 4.213 ms min/median/max); no pass/fail latency threshold was defined. |
| 5 | Capacity is a positive whole number | Tested and passed | Exp 1 ran 2 invalid capacity checks (`Show(0)`, `Show(-5)`) throwing `IllegalArgumentException` within 20/20 passing checks, plus valid capacities (5, 10, 50, 100) across Exp 1–4. |
| 6 | Request has a customer ID and a valid quantity (1–4) | Partly tested | Quantity validation (`1..4`) passed in Exp 1 (20/20), Exp 2 Case 3 (20/20 runs, 500 invalid each), Exp 3 Invalid (100/100 runs, 200 invalid each), and Exp 4 Invalid (100/100 runs, 100 invalid each, verified per request); customer ID validation was out of scope and not tested. |
| 7 | Succeeds only if full quantity available, then deducts | Tested and passed | Verified in Exp 1 (20/20), Exp 3 (300/300), and Exp 4 (300/300, including tight-capacity 5 Boundary where requests of `1..3` either deducted full quantity or returned `NotEnoughSeats`/`SoldOut`). |
| 8 | `NotEnoughSeats` vs. `SoldOut` | Partly tested | Sequentially verified and mutation-tested in Exp 1 (20/20 passed; swapping check order failed 2/20 checks, E and B8) and counted in Exp 4 recorded runs (`NotEnoughSeats` 0–16 in 100/100 Normal, 0–11 in 100/100 Boundary); per-request ordering under concurrency is untested because the log does not record `remaining` inside the lock at each rejection. |
| 9 | Simultaneous rush; winners vary, totals do not | Partly tested | Totals invariants passed in Exp 3 (300/300) and Exp 4 (300/300); simultaneous start used a `CompletableDeferred` gate and winner variation was only observed (89/100 Exp 3 Normal, 54/100 Exp 3 Boundary; 94/100 Exp 4 Normal, 85/100 Exp 4 Boundary, 100/100 Exp 4 Invalid), not enforced as a pass/fail assertion. |
| 10 | Post-rush invariants | Tested and passed | `sold + remaining == capacity`, `remaining >= 0`, `seatsGranted == quantity`, and outcome sums passed in Exp 2 Case 1 (8/8), Exp 3 (300/300), and Exp 4 (300/300), and caught broken invariants in Exp 2 Cases 2–3 (38/40 recorded, 74/80 total) and Exp 4 M1 (173/300 initial). |
| 11 | Each rush's duration recorded (no pass/fail limit) | Tested and passed | Duration recorded for all 300/300 Exp 3 runs and 300/300 Exp 4 runs with no pass/fail limit defined. |
| 12 | In-order A–G table, capacity 10 | Tested and passed | Passed in Exp 1 (7/7 Normal A–G checks within 20/20 total checks, exit 0). |
| 13 | Cap 100, 1,000 × 1 → 100 / 900 / 0 | Tested and passed | Passed on single-threaded `runBlocking` in Exp 2 Case 1 (8/8), failed without locks on `Dispatchers.Default` in Exp 2 Case 2 (19/20 broken), and passed under `synchronized` in Exp 3 Normal (100/100 runs: 100 confirmed, 900 `SoldOut`, 0 remaining). |
| 14 | Cap 50, 200 × 2 → 25 / 175 | Tested and passed | Passed under `synchronized` in Exp 3 Boundary (100/100 runs: 25 confirmed, 175 `SoldOut`, 94/100 multi-threaded). |
| 15 | Mixed-quantity rush satisfies the invariant | Tested and passed | Passed under `synchronized` in Exp 4 (300/300 runs across Normal `1..4`, Boundary `1..3`, and shuffled Invalid `0..5`) and caught lock-removal failures in Exp 4 M1 (173/300 initial broken). |
| 16 | About 100 repeated runs, correct every time | Tested and passed | 100/100 runs passed in each of Exp 3's three cases (300/300 total) and each of Exp 4's three cases (300/300 total). |

**Impact of Partial/Untested Rows:** Conclusions apply strictly to quantity validation and single-process seat conservation under the tested workloads. Customer ID validation (Row 6), production latency SLAs (Rows 4 & 11), per-request concurrent `NotEnoughSeats` vs. `SoldOut` logs (Row 8), and guaranteed winner non-determinism on short bursts (Row 9) remain unverified.

## Which part of the scenario put the most pressure on the language?
How did each of my three candidates handle it? Mark what I tested and what I only read in the docs.

The highest pressure came from atomic check-then-act mutation on shared remaining seats (`remaining >= quantity` followed by `remaining -= quantity`) under a simultaneous multi-threaded rush, paired with returning closed, exhaustive outcomes (`Confirmed`, `SoldOut`, `NotEnoughSeats`, `InvalidQuantity`). Purely stateless input checks (`quantity !in 1..4`) exerted no concurrency pressure (`InvalidQuantity == 500` held 20/20 without locks in Exp 2 Case 3).

- **Kotlin (JVM):**
  - `synchronized(lock)` (`Any()`) preserved `sold + remaining == capacity` across 300/300 Exp 3 runs and 300/300 Exp 4 runs, while removing it broke 38/40 recorded Exp 2 runs and 173/300 initial Exp 4 M1 runs (tested). Monitor unlock/lock happens-before provides mutual exclusion and memory visibility (read in docs — JLS §17.4.5).
  - `kotlinc 2.5.0` rejected `delay(1)` inside both `synchronized(lock)` and `ReentrantLock.withLock` with a compile error (exit 1), while allowing manual `lock.lock()` / `try-finally` / `lock.unlock()` (exit 0) (tested; diagnostic identifier `SUSPENSION_POINT_INSIDE_CRITICAL_SECTION` / KT-26128 & KT-61826 verified via YouTrack).
  - Plain `runBlocking` ran all 1,000 coroutines on 1 thread and passed unsafe code (8/8 checks), whereas `Dispatchers.Default` with a `CompletableDeferred` gate ran across 3–8 worker threads and exposed lost updates (tested).
  - `sealed` `PurchaseOutcome` + `when` enforced compile-time exhaustiveness, failing compilation (exit 1) when `is SoldOut` was removed (tested).
- **Go:**
  - Go uses asynchronously preemptible goroutines (`go.dev/doc/go1.14`, read in docs) and coordinates rushes with `sync.WaitGroup`, channels, and `sync.Mutex` (`pkg.go.dev/sync`, read in docs), with `go test -race` catching data races dynamically (`go.dev/doc/articles/race_detector`, read in docs).
  - Under Criterion 1, Go has no documented compile-time suspension guard equivalent to Kotlin's `synchronized` check; instead, `pkg.go.dev/sync#Mutex` warns not to copy a Mutex (such as via a value-receiver method), while what `go test` runs by default is documented in `cmd/go` (`go help test`) rather than on `pkg.go.dev/sync#Mutex` (read in docs). Full goroutine deadlocks panic only at runtime (untested runtime behavior).
  - Under Criterion 3, Go lacks native closed sum types; `switch` statements do not enforce exhaustiveness at compile time without third-party linters (`go.dev/ref/spec#Switch_statements`, read in docs).
- **C# (.NET):**
  - C# enforces a compile-time error (`CS1996`: "Cannot await in the body of a lock statement") when `await` appears inside the lexical `lock` block (read in docs — Microsoft Learn: async-await-errors & lock-semantics), while manual `Monitor.Enter` / `Monitor.Exit` around `await` bypasses that syntax check and risks `SynchronizationLockException` at runtime if resumed on a different thread (read in docs, not run — Microsoft Learn: `Monitor.Exit`).
  - Under Criterion 3, non-exhaustive `switch` expressions emit compiler warning `CS8509` by default (throwing `SwitchExpressionException` at runtime if unmatched) rather than a hard compile error unless warnings are elevated to errors (read in docs — Microsoft Learn: `CS8509` & switch-expression).

Because Kotlin was empirically tested across 600 compiled and executed rush runs while Go and C# were evaluated solely from language and standard-library documentation, the evidence shows only that Kotlin demonstrably handled this workload's concurrency and exhaustiveness requirements, whereas Go and C# appear capable on paper without tested proof of equivalent behavior under the same harness.

## What I learned
- **About the language (what changed in my understanding of Kotlin and my Kotlin learning map):**
  - Lost updates dominate negative counts: Across 80 unsynchronized Exp 2 runs and 2,100 M1 mutant runs, `remaining` ended at 0 in most broken runs (`remaining < 0` happened only twice in 2,100 M1 runs). Testing `remaining >= 0` alone misses real data races; invariants must verify `sold + remaining == capacity`.
  - Compiler critical-section checks cover `withLock` too: I updated my Kotlin learning map to record that `kotlinc 2.5.0` rejects `delay()` inside both `ReentrantLock.withLock` and `synchronized` while leaving manual `lock()`/`unlock()` unguarded, and to separate single-thread `runBlocking` execution from multi-thread `Dispatchers.Default` races (dated updates under Q15–Q20), after discovering that `kotlinc 2.5.0` rejects `delay()` inside `ReentrantLock.withLock` as well as `synchronized`, leaving manual `lock()`/`unlock()` as the unguarded boundary.
  - Tooling vs. core language: Coroutines live in `kotlinx-coroutines-core-jvm` (requiring explicit `-cp` setup with bare `kotlinc`), whereas `synchronized` and `sealed` `when` are built directly into the compiler and standard library.
- **Assumptions that turned out wrong:**
  - The `withLock` compile prediction (Exp 3): I predicted File B (`lock.withLock { delay(1) }`) would compile like manual `lock()`/`unlock()`, but `kotlinc 2.5.0` rejected it with the same suspension-point error as `synchronized`.
  - The warm-JVM failure hypothesis (Exp 4): I hypothesized that Position 3's warmer, faster JVM caused higher M1 failure rates (96/100 Invalid vs. 67/100 Normal). Swapping Normal and Invalid across 1,800 runs refuted this: Position 3 still ran faster (0.28–0.36 ms vs. 0.69–0.75 ms), yet Normal failed less in Position 3 (51–54 vs. 70–83 in Position 1).
  - The Boundary single-thread assumption: In Exp 4, Boundary (cap 5, 50 × `1..3`) had zero 1-thread runs (the lone 1-thread run occurred in Invalid), and M1 Boundary failed only 10/100 runs (below my 20–60 prediction).

## Recommendation
Does the evidence support or reject my original choice? Every claim should trace to a result or a source.

For an in-memory, single-process JVM ticket-booking component, use Kotlin with `synchronized` around check-then-act seat updates and a `sealed` outcome hierarchy: Kotlin demonstrably preserved `sold + remaining == capacity` across 600 tested rush runs (Exp 3 and Exp 4) while enforcing compile-time errors on both missing `when` branches and `delay()` inside `synchronized`/`withLock` (verified by running code on Kotlin; compared against C# and Go via documentation). However, teams must avoid Kotlin's single-threaded `runBlocking` test trap by explicitly targeting `Dispatchers.Default` (confirmed in Exp 2 Case 1)—and if default multi-threaded scheduling without that trap matters more than compiler-enforced outcome exhaustiveness, Go is the strongest alternative on paper.

## Tested vs. not tested
- **What the experiments showed (compiled and executed on Apple M1, `kotlinc 2.5.0`):**
  - Sequential business rules, `SoldOut` vs. `NotEnoughSeats` check order, and `when` exhaustiveness compile error (Exp 1).
  - Single-threaded `runBlocking` trap (Exp 2 Case 1) vs. unsynchronized `Dispatchers.Default` races (Exp 2 Cases 2–3, Exp 4 M1 and order-swap).
  - `kotlinc 2.5.0` compile-time rejection of `delay(1)` inside `synchronized` and `ReentrantLock.withLock` vs. compilation of manual `lock()`/`unlock()` (Exp 3).
  - 600 synchronized uniform and mixed-quantity rush runs (Exp 3 300/300, Exp 4 300/300) and M2 quantity-range mutation (Exp 4).
- **What they did not show (read in docs, hypothetical, or out of scope):**
  - Customer ID validation (marked out of scope in Exp 1) and moving `InvalidQuantity` after seat checks (untested mutation in Exp 1).
  - Per-request `NotEnoughSeats` vs. `SoldOut` ordering under concurrency (not logged inside the lock at rejection time in Exp 4).
  - Lock-removal mutation inside Exp 3 itself (covered by Exp 2 and Exp 4 M1), runtime behavior of manual `lock()`/`unlock()` around `delay()`, and hypothetical `delay()` inside `purchase()` on single-threaded `runBlocking`.
  - Direct contention instrumentation (2+ distinct thread IDs shows multi-threaded execution, not simultaneous lock contention; 8 Exp 3 runs and 1 Exp 4 Invalid run used 1 thread).
  - Multi-process / distributed / database-backed locking, non-M1 hardware, same-seed determinism (`Random(7)` twice), FIFO winner-index clustering, and executed benchmarks in Go or C# (Go and C# were evaluated from documentation only).

## If I used AI
How much of what I noticed comes from the language, and how much from how well my tool handled it?

I used Claude across scoping, code generation, Go learning-map coaching, activity-log review, and this evaluation coaching (`docs/ai-log.md`).

- **Attribution:** Core architectural and experimental choices came from me—specifically placing `synchronized(lock)` only around the check-then-act block while keeping `quantity !in 1..4` outside (Exp 3), forming the warm-JVM hypothesis that the Exp 4 order-swap refuted, and predicting the compile-check outcomes for Files A and C.
- **What came from Kotlin vs. only from Claude:**
  - From Kotlin's library/tooling setup: Needing `kotlinx-coroutines-core-jvm` explicitly on the `kotlinc` classpath (`-cp`) came from Kotlin's packaging architecture (coroutines are a separate library rather than part of `kotlin-stdlib`), whereas `synchronized` and `sealed` `when` worked with bare `kotlinc`.
  - Only from Claude: An initial M2 edit that failed to compile was a tool code-editing mistake rather than a Kotlin restriction. Conversely, Claude caught and flagged my incorrect "cold JVM" mislabel on later cases in the activity logs, and I verified `kotlinc` behavior directly by running the compiler and checking YouTrack (KT-26128, KT-61826) rather than relying on unverified tool claims.
