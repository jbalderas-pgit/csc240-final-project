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
- Code location and how to run: `experiments/exp3-synchronized-uniform-rush/`
- Actual results next to expected:
- Errors, sources, surprises:

## DEBRIEF
1. What actually happened?
2. What did you learn?
3. What would you tell another developer so they do not have to rediscover this?
4. What should you try next?
