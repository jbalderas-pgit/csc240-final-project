# Kotlin Activity Log 4: Synchronized Mixed-Quantity Rush (100 Runs + Timing)

**Date:** Dec 9

## NOTES
Use whatever helps: commands, code, errors, screenshots, links, observations, questions, diagrams, "this was weird," or things you want to remember.



### Plan (due Thu Dec 3)
- Question this experiment answers: Under simultaneous mixed requests (quantities 1–4 plus invalid ones), do all-or-nothing rejections hold without leaving negative seats or broken totals?
- What I will implement: Run a synchronized rush of mixed quantities 1–4 plus invalid quantities, 100 times with timing. Assert `sold + remaining == capacity`, `remaining >= 0`, and `seatsGranted == quantity` for every confirmed request. Track `NotEnoughSeats` separately from `SoldOut`: a run that ends at 0 remaining with `NotEnoughSeats > 0` shows a larger request was rejected while a smaller one still succeeded.
- Requirements it covers (see docs/coverage.md): 1, 2, 3, 4, 6, 7, 8, 9, 10, 11, 15, 16
- Test cases, with expected results written BEFORE running:

| Case type | Setup / Input | Expected Result (Every Run Across 100 Runs) |
|---|---|---|
| Normal | Capacity 100; 500 concurrent requests with quantities 1..4 generated via `Random(runIndex)` on `Dispatchers.Default` (`async`/`awaitAll()`) with `synchronized`; repeated 100 times | sold + remaining = 100, remaining >= 0, InvalidQuantity = 0, outcomes.size = 500, every Confirmed has seatsGranted == request.quantity. Seed, duration, and NotEnoughSeats count logged. |
| Boundary | Capacity 5; 50 concurrent requests with quantities 1..3 generated via `Random(runIndex)` on `Dispatchers.Default` (`async`/`awaitAll()`) with `synchronized`; repeated 100 times | sold + remaining = 5, remaining >= 0, InvalidQuantity = 0, outcomes.size = 50, every Confirmed has seatsGranted == request.quantity. Seed, duration, and NotEnoughSeats count logged (not asserted > 0 per run, since 3 + 2 can sell out cleanly). |
| Invalid | Capacity 100; 400 valid mixed requests (1..4 via `Random(runIndex)`) + 100 invalid requests (50 × qty = 0, 50 × qty = 5) on `Dispatchers.Default` (`async`/`awaitAll()`) with `synchronized`; repeated 100 times | InvalidQuantity = 100 on every run, sold + remaining = 100, remaining >= 0, outcomes.size = 500, every Confirmed has seatsGranted == request.quantity. Seed and duration logged. |

### Results (due Tue Dec 8)
- Code location and how to run: `experiments/exp4-synchronized-mixed-rush/` (see its `README.md`; recorded run in `results-run.txt`)
- Actual results next to expected:
  * Synchronized 300-run suite (`Show.kt`, `Rush.kt`, `PurchaseOutcome.kt` unchanged from Exp 3; `Random(runIndex)` per run; exit 0):
     * Normal (cap 100, 500 × `1..4`, 100 runs): `100/100` passed all invariants (`sold + remaining == 100`, `remaining >= 0`, `InvalidQuantity == 0`, `outcomes.size == 500`, `seatsGranted == quantity`, input contains `{1,2,3,4}`). `remaining == 0` in all 100 runs; `NotEnoughSeats` ranged `0–16` (39 runs at `0`, 73 runs at `0–3`); `2–8` threads per run; `94` distinct winner sets; median duration `0.740 ms` (run 1 cold JVM: `4.213 ms`).
     * Boundary (cap 5, 50 × `1..3`, 100 runs): `100/100` passed all invariants and `{1,2,3}` input check. `remaining == 0` in all 100 runs; `NotEnoughSeats` ranged `0–11` (54 runs at `0`); `0` runs used 1 thread, `100/100` used `2–8` threads (38 runs used 3 threads); `85` distinct winner sets; median duration `0.065 ms` (JVM already warm).
     * Invalid (cap 100, 400 × `1..4` + 50 × `0` + 50 × `5` shuffled with `Random(runIndex)`, 100 runs): `100/100` passed all invariants, `{0,1,2,3,4,5}` input check, and an added per-request check (`(outcome is InvalidQuantity) == (request.quantity !in 1..4)`). `InvalidQuantity == 100` and `remaining == 0` in all 100 runs.
  * Mutation checks (run on scratchpad copy, exit 1 for both):
     * M1 (remove `synchronized`, first M1 run): Failed `67/100` Normal (sold up to `122`), `10/100` Boundary (sold up to `11` of `5`), and `96/100` Invalid (sold up to `182`; `1` run hit `remaining = -1`). `seatsGranted == quantity` never failed.
     * M2 (widen `1..4` to `1..5`): `0/100` failed in Normal and Boundary; `100/100` failed in Invalid on both `InvalidQuantity == 100` (`50` actual) and the per-request check, while `sold + remaining == 100` and `seatsGranted == quantity` still held.
     * M1 order-swap follow-up (6 runs × 300 = 1,800 mutant runs): Position 1 always ran ~`0.70–0.75 ms` and Position 3 ~`0.28–0.36 ms`. Normal failed `70–83` in Position 1 vs. `51–54` in Position 3; Invalid failed `66–91` in Position 3 vs. `68–88` in Position 1. Only `1` of `1,800` runs produced `remaining < 0`.
- Errors, sources, surprises: see DEBRIEF below and the README's "Surprising language behavior" section.

## DEBRIEF
1. **What actually happened?** All 300/300 mixed-quantity runs passed (exit 0): 100/100 Normal (500 × `1..4`, 2–8 threads, 0.485 / 0.740 / 4.213 ms min/median/max), 100/100 Boundary (cap 5, 50 × `1..3`, 2–8 threads with no 1-thread runs), and 100/100 Invalid (400 × `1..4` + 50 × 0 + 50 × 5 shuffled, 99/100 multi-threaded, 1 single-thread run). Removing `synchronized` (M1) broke 173/300 initial runs (67/100 Normal, 10/100 Boundary, 96/100 Invalid), and widening `1..4` to `1..5` (M2) broke 100/100 Invalid runs. Running 1,800 additional M1 order-swap runs showed Position 3 still ran faster (0.28–0.36 ms vs. 0.69–0.75 ms in Position 1) while Normal failures dropped (51–54 vs. 70–83), and `remaining < 0` appeared only twice across all 2,100 M1 runs.
2. **What did you learn?** Invariant-based assertions (`sold + remaining == capacity`, `seatsGranted == quantity`, and per-request `InvalidQuantity` matching) verify nondeterministic mixed-quantity rushes cleanly without brittle winner expectations. The order-swap follow-up refuted the warm-JVM failure hypothesis while showing overlapping failure ranges (66–91 Invalid vs. 70–83 Normal in original order), and 2+ worker threads proves parallel execution rather than guaranteed simultaneous lock contention.
3. **What would you tell another developer so they do not have to rediscover this?** Test concurrent code with mixed request sizes, tight capacities, and shuffled invalid traffic—and always run a lock-removal mutation (M1) to prove your invariants actually catch missing synchronization rather than passing by coincidence.
4. **What should you try next?** Record `remaining` inside the `synchronized` block at each rejection to verify per-request `NotEnoughSeats` vs. `SoldOut` ordering under concurrency, test same-seed determinism (`Random(7)` run twice), and benchmark equivalent implementations in Go and C#.

### Earlier notes (from the build)
* What worked: `synchronized(lock)` held every invariant across all 300 mixed-quantity runs, including tight capacity (`5`) and shuffled invalid requests (`0` and `5`). Adding the input-coverage check (`{1,2,3,4}`, `{1,2,3}`, `{0..5}`) and per-request `InvalidQuantity` check closed two gaps where buggy generators or misrouted rejections could have slipped past count-only assertions.
* Strongest finding (lost updates dominate even with mixed quantities): Across 2,100 total M1 mutant runs (300 initial + 1,800 order-swap), `remaining` went negative only twice, while runs routinely oversold by dozens of seats (up to `182` on capacity `100`). Checking `remaining >= 0` alone is not enough; `sold + remaining == capacity` (summing `seatsGranted` from outcomes) is what catches overselling.
* Surprises & refuted assumptions:
   * `NotEnoughSeats` in Normal had a much longer tail than predicted (up to `16` in one run; exact cause—whether a streak at `remaining == 1` or spread across `3, 2, 1`—is unverified).
   * Boundary had `0/100` single-thread runs despite having just 50 requests (likely because the thread pool was already active from Normal, though unverified).
   * Swapping Normal and Invalid under M1 refuted the hypothesis that a warmer, faster Position 3 increases race failures: Normal ran faster in Position 3 and broke less.
* Limits of the evidence: Same-seed determinism (`Random(7)` run twice) was not directly tested; `2+` threads proves multi-threaded execution, not simultaneous lock contention; and all runs were measured on a single 8-core Apple M1 machine.
