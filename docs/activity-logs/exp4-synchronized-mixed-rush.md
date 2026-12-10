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
- Code location and how to run: `experiments/exp4-synchronized-mixed-rush/`
- Actual results next to expected:
- Errors, sources, surprises:

## DEBRIEF
1. What actually happened?
2. What did you learn?
3. What would you tell another developer so they do not have to rediscover this?
4. What should you try next?
