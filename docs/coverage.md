# Requirements coverage

List every client need and rule from my scenario, and which experiment tests it.
Every row needs at least one experiment. Plan at least two experiments.

| # | Requirement (client need or rule) | Experiment | How it is verified |
|---|---|---|---|
| 1 | All-or-nothing purchase | Exp 1, Exp 3, Exp 4 | Confirmed requests deduct their full quantity; rejected requests deduct 0 |
| 2 | No overselling under concurrency | Exp 2 (breaks), Exp 3, Exp 4 | Exp 2 demonstrates the race; Exp 3 and 4 assert sold <= capacity every run |
| 3 | Visibility of every outcome and remaining seats | Exp 1, Exp 3, Exp 4 | `outcomes.size == requests.size`, and final remaining is printed and checked |
| 4 | Rush timing for the manager | Exp 3, Exp 4 | Duration recorded and reported per rush |
| 5 | Capacity is a positive whole number | Exp 1 | Capacity 0 and -5 throw `IllegalArgumentException` at construction (see `docs/decisions.md`) |
| 6 | Request has a customer ID and a valid quantity (1–4) | Exp 1, Exp 4 | Quantities 1–4 accepted; out-of-range returns `InvalidQuantity` (including at 0 remaining) |
| 7 | Succeeds only if the full quantity is available, then deducts | Exp 1, Exp 3, Exp 4 | Remaining decreases by the exact quantity on `Confirmed` |
| 8 | `NotEnoughSeats` vs. `SoldOut` (0 remaining) | Exp 1, Exp 4 | Row C and the sellout rows in Exp 1; separate counters tracked in Exp 4 |
| 9 | Simultaneous rush; winners vary, totals do not | Exp 2, Exp 3, Exp 4 | Coroutines on `Dispatchers.Default` (`async`/`awaitAll()`) with a `CountDownLatch` or `CompletableDeferred` starting gate, plus thread IDs; totals are pass/fail. Winner variation is only observed, not asserted: count of distinct winner sets across 100 runs is logged |
| 10 | Post-rush invariants (sold + remaining == capacity, remaining >= 0, exact quantity) | Exp 2 (breaks), Exp 3, Exp 4 | Asserted after every run. `Confirmed` records `seatsGranted`, so each confirmed request checks `seatsGranted == quantity`, and the sum of `seatsGranted` + remaining == capacity |
| 11 | Each rush's duration recorded (no pass/fail limit) | Exp 3, Exp 4 | Per-run and summary timings logged, with no threshold assertion |
| 12 | In-order A–G table against capacity 10 | Exp 1 | Exact row-by-row match against the scenario table |
| 13 | Capacity 100, 1,000 × 1 seat → 100 confirmed, 900 rejected, 0 remaining | Exp 2 (baseline), Exp 3 | Exact counts asserted across 100 runs in Exp 3 |
| 14 | Capacity 50, 200 × 2 seats → 25 confirmed, 175 rejected | Exp 3 | Exact counts asserted across 100 runs |
| 15 | Mixed-quantity rush (1–4) satisfies sold + remaining == capacity | Exp 4 | Mixed 1–4 requests plus invariant assertions across 100 runs |
| 16 | About 100 repeated runs, correct every time | Exp 3, Exp 4 | 100-iteration loop with zero allowed failures |

## Experiments
| # | Name | Question it answers | Folder |
|---|---|---|---|
| 1 | Sequential Rules & Validation | Does the core reservation logic enforce validation (1–4), all-or-nothing deductions, and all four distinct outcomes without concurrency getting in the way? | experiments/exp1-sequential-rules/ |
| 2 | Unsynchronized Rush (Contention Baseline) | Does the rush harness actually execute requests concurrently enough to trigger a real race condition? | experiments/exp2-unsynchronized-rush/ |
| 3 | Synchronized Uniform Rushes (100 Runs + Timing) | Does adding synchronization eliminate overselling under real contention, every run, and how long does each rush take? | experiments/exp3-synchronized-uniform-rush/ |
| 4 | Synchronized Mixed-Quantity Rush (100 Runs + Timing) | Under simultaneous mixed requests (quantities 1–4 plus invalid ones), do all-or-nothing rejections hold without negative seats or broken totals? | experiments/exp4-synchronized-mixed-rush/ |
