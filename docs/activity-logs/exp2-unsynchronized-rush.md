# Kotlin Activity Log 2: Unsynchronized Rush (Contention Baseline)

**Date:** Dec 9

## NOTES
Use whatever helps: commands, code, errors, screenshots, links, observations, questions, diagrams, "this was weird," or things you want to remember.

`sold` is computed from the returned outcomes (`outcomes.filterIsInstance<Confirmed>().sumOf { it.seatsGranted }`), never from a shared `sold++` counter. Each coroutine returns its own `PurchaseOutcome` (collected with `awaitAll()`), so the sum has no shared-state race, and any mismatch between `sold + remaining` and `capacity` must come from the unsynchronized seat deduction itself.

Case 1 reasoning: every request asks for 1 seat and they run one at a time on one thread, so `remaining` steps down 100 → 99 → … → 0. No request ever sees `0 < remaining < 1`, so `NotEnoughSeats` is impossible; once `remaining` hits 0, all 900 remaining requests get `SoldOut`.

Before downloading `kotlinx-coroutines-core-jvm`: check its `.pom` on Maven Central for any other JARs it needs.

Planned build and run (the `kotlin` runner is deprecated, so run with `java -cp`):
```
kotlinc -cp lib/kotlinx-coroutines-core-jvm.jar -include-runtime -d app.jar Main.kt
java -cp app.jar:lib/kotlinx-coroutines-core-jvm.jar MainKt
```

### Plan (due Thu Dec 3)
- Question this experiment answers: Does the rush harness actually execute requests concurrently enough to trigger a real race condition?
- What I will implement: Use coroutines, to test Criterion 2 from my language choice. Run the unsynchronized rush first inside plain `runBlocking` (single-threaded: I expect no overselling, which would show the silent-serialization trap), then on `Dispatchers.Default` (multi-threaded: I expect overselling to appear). Get `kotlinx-coroutines-core-jvm` as a single JAR from Maven Central into a `lib/` folder and pass it with `-cp`. Backup plan (15-minute timebox): if the JAR does not work with `kotlinc 2.5.0` or takes more than 15 minutes to set up, fall back to JVM threads (`ExecutorService` + `CountDownLatch`) and document the gap in the evaluation. Threads version: fire 1,000 concurrent requests for 1 seat against capacity 100 with no synchronization (unsynchronized check-then-act). Release all workers at once with a `CountDownLatch` and print distinct thread IDs to confirm real parallelism. A clean run does not mean the code is safe. If `Thread.yield()` is ever added between the check and the subtract to widen the race window, it will be logged as a modified-code test, not plain-code behavior.
- Requirements it covers (see docs/coverage.md): 2 (intentionally broken), 9, 10 (intentionally broken), 13 (baseline)
- Test cases, with expected results written BEFORE running:

| Case type | Input | Expected |
|---|---|---|
| 1. `runBlocking` only (trap baseline) | Capacity 100; 1,000 × 1 seat; no lock; launched inside plain `runBlocking` | confirmed = 100, rejected = 900 (`SoldOut` = 900, `NotEnoughSeats` = 0, `InvalidQuantity` = 0), remaining = 0, sold + remaining = 100, distinct thread IDs = 1. Totals look clean despite having no lock, demonstrating silent single-threaded serialization. |
| 2. `Dispatchers.Default` (contention baseline) | Capacity 100; 1,000 × 1 seat; no lock; launched on `Dispatchers.Default` | Race shows up if ANY invariant breaks: confirmed > 100 (overselling), remaining < 0, or sold + remaining != 100 (lost updates), with distinct thread IDs > 1. If it does not show up: record the clean totals and distinct thread count, note that this does not prove safety, and run a clearly labeled secondary check (repeated runs, or `Thread.yield()` between check and subtract, explicitly logged as modified code). |
| 3. Conflicting / invalid input under race | Capacity 100; 500 valid requests (qty = 1) + 500 invalid requests (qty = 0 or 5); no lock; on `Dispatchers.Default` | All 500 invalid requests return `InvalidQuantity` (stateless validation never touches remaining), while only the 500 valid requests contend for seats. Total outcomes still equal 1,000. **Pass/fail:** strictly `InvalidQuantity == 500` and `outcomes.size == 1,000`. **Observed only:** `confirmed` is non-deterministic, expected `>= 100` and up to 500 if multiple threads read `remaining >= 1` before any of them decrements it. Log `confirmed`, `SoldOut`, `remaining`, and `sold + remaining`. |

### Results (due Tue Dec 8)
- Code location and how to run: `experiments/exp2-unsynchronized-rush/`
- Actual results next to expected:
- Errors, sources, surprises:

## DEBRIEF
1. What actually happened?
2. What did you learn?
3. What would you tell another developer so they do not have to rediscover this?
4. What should you try next?
