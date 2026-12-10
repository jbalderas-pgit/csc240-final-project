# Kotlin Activity Log 3: Synchronized Uniform Rushes (100 Runs + Timing)

**Date:** Dec 9

## NOTES
Use whatever helps: commands, code, errors, screenshots, links, observations, questions, diagrams, "this was weird," or things you want to remember.

Criterion 1 compile check (language claim, not a scenario requirement). Predictions:
- `synchronized(lock) { delay(1) }` → compile error. `kotlinc` has a built-in check that forbids suspension points inside `synchronized` blocks.
- `lock.withLock { delay(1) }` → compiles cleanly. `withLock` is a regular `inline` function with no compiler ban on suspension, so Criterion 1 does not protect it. If a coroutine suspends inside `withLock` and resumes on a different thread, `unlock()` can throw `IllegalMonitorStateException` at runtime.
- Plan: test both, and use `synchronized` for the actual Exp 3 and 4 runs so Criterion 1 holds.

Open question (Dec 10): starting gate. `CountDownLatch.await()` blocks a thread, `CompletableDeferred.await()` suspends. Blocking all `Dispatchers.Default` worker threads at a latch risks pool starvation and may not give a truly simultaneous start. Not yet tested; revisit in Exp 2 and Exp 3.


### Plan (due Thu Dec 3)
- Question this experiment answers: Does adding synchronization eliminate overselling under real contention while still allowing different customers to win from run to run, and how long does each rush take?
- What I will implement: Run the two uniform rushes (capacity 100 with 1,000 × 1-seat requests; capacity 50 with 200 × 2-seat requests) and the invalid-quantity rush using Kotlin coroutines on `Dispatchers.Default` (`async` / `awaitAll()`) with a starting gate and `synchronized` protecting seat deductions. Repeat each rush 100 times, asserting exact outcome counts, `sold + remaining == capacity`, and `outcomes.size == requests.size` on every run while logging per-run duration and distinct winner sets. Also run the Criterion 1 compile check comparing `delay()` inside `synchronized` versus `ReentrantLock.withLock`.
- Requirements it covers (see docs/coverage.md): 1, 2, 3, 4, 7, 9, 10, 11, 13, 14, 16
- Test cases, with expected results written BEFORE running:

| Case type | Setup / Input | Expected Result (Every Run Across 100 Runs) |
|---|---|---|
| Normal | Capacity 100; 1,000 concurrent requests of qty = 1 on `Dispatchers.Default` (`async`/`awaitAll()`) with `synchronized`; repeated 100 times | Confirmed = 100, SoldOut = 900, NotEnoughSeats = 0, InvalidQuantity = 0, remaining = 0, sold = 100, sold + remaining = 100, outcomes.size = 1,000. Duration and distinct winner sets logged. |
| Boundary | Capacity 50; 200 concurrent requests of qty = 2 on `Dispatchers.Default` (`async`/`awaitAll()`) with `synchronized`; repeated 100 times | Confirmed = 25, SoldOut = 175, NotEnoughSeats = 0, InvalidQuantity = 0, remaining = 0, sold = 50, sold + remaining = 50, outcomes.size = 200. Duration and distinct winner sets logged. |
| Invalid | Capacity 50; 200 concurrent requests of qty = 0 (or 5) on `Dispatchers.Default` (`async`/`awaitAll()`) with `synchronized`; repeated 100 times | Confirmed = 0, SoldOut = 0, NotEnoughSeats = 0, InvalidQuantity = 200, remaining = 50, sold = 0, sold + remaining = 50, outcomes.size = 200. |

### Results (due Tue Dec 8)
- Code location and how to run: `experiments/exp3-synchronized-uniform-rush/` (see its README; full output in `results-run.txt`)
- Actual results next to expected:
  - Criterion 1 compile check (Kotlin 2.5.0):
    - File A (`synchronized(lock) { delay(1) }`): Failed to compile (exit 1): `error: the 'delay' suspension point is inside a critical section.`
    - File B (`lock.withLock { delay(1) }`): Failed to compile (exit 1) with the same error, contradicting my prediction that `withLock` would compile.
    - File C (manual `lock.lock(); try { delay(1) } finally { lock.unlock() }`): Compiled cleanly (exit 0), matching my follow-up prediction.
  - 100-run uniform rushes (300 runs total, all checks passed, exit 0):
    - Normal (cap 100, 1,000 × 1): `100/100` passed (`Confirmed = 100`, `SoldOut = 900`, `NotEnoughSeats = 0`, `InvalidQuantity = 0`, `remaining = 0`, `sold + remaining = 100`). Median duration `1.26 ms` (run 1 cold JVM: `8.37 ms`). `89` distinct winner sets.
    - Boundary (cap 50, 200 × 2): `100/100` passed (`Confirmed = 25`, `SoldOut = 175`, `NotEnoughSeats = 0`, `InvalidQuantity = 0`, `remaining = 0`, `sold + remaining = 50`). Median duration `0.12 ms`. `54` distinct winner sets. `6` runs executed all purchases on 1 thread (the other `94/100` used 2+ threads).
    - Invalid (cap 50, 200 alternating `qty = 0` / `5`): `100/100` passed (`InvalidQuantity = 200`, `Confirmed = 0`, `SoldOut = 0`, `remaining = 50`). Median duration `0.15 ms`. `1` distinct winner set (always empty).
- Errors, sources, surprises: no runtime errors. Surprise: `withLock` + `delay` is rejected by `kotlinc` (see Debrief).

## DEBRIEF
- What worked and why: Putting `synchronized(lock)` around the full check-then-act block (while keeping stateless `quantity !in 1..4` outside) eliminated the Exp 2 lost-update race across all multi-threaded runs. Under the Java Memory Model (JLS §17.4.5), unlocking a monitor happens-before every subsequent lock of that same monitor, which guarantees both mutual exclusion and visibility of the updated `remaining` value across threads.
- Surprising language behavior (Criterion 1 boundary): On `kotlinc 2.5.0`, compiling a suspension point (`delay(1)`) inside either `synchronized(lock)` (File A) or `ReentrantLock.withLock` (File B) fails with `error: the 'delay' suspension point is inside a critical section.` (exit 1), whereas manual `lock.lock()` / `try-finally` / `lock.unlock()` (File C) compiles cleanly (exit 0). For the evaluation, Criterion 1 protects Kotlin's idiomatic lock wrappers (`synchronized` and `withLock`), not manual `ReentrantLock` calls. (Note: the "recognized by name" explanation is inferred from Files A–C, not verified in compiler source.)
- Limits of the evidence: 6 Boundary runs executed all purchases on a single thread and therefore do not count as concurrency evidence. The remaining 94/100 Boundary runs used 2+ threads (which shows purchases ran across multiple threads, though it does not by itself prove simultaneous lock contention). Winner-set clustering (89/100 Normal, 54/100 Boundary) is likely tied to FIFO queueing from `async` + `CompletableDeferred`, not yet verified by logging winner indices.
- Next step: Move to Experiment 4 (`exp4-synchronized-mixed-rush`) to test mixed quantities (`1..4`) and invalid requests under the same `synchronized` lock.
