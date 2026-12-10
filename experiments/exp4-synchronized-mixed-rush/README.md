# Experiment 4: Synchronized Mixed-Quantity Rush (100 Runs + Timing)

**Question it answers:** Under simultaneous mixed requests (quantities 1–4 plus invalid ones), do all-or-nothing rejections hold without leaving negative seats or broken totals?
**Requirements it covers:** 1, 2, 3, 4, 6, 7, 8, 9, 10, 11, 15, 16 (see docs/coverage.md)

## Files
- `src/PurchaseOutcome.kt`, `src/Show.kt`, `src/Rush.kt`: **unchanged copies** of Exp 3's files (checked with `diff`). `Show.purchase` checks the quantity (1–4) outside the lock, then does sold out / not enough / deduct inside one `synchronized(lock)` block.
- `src/Main.kt`: new. Builds each run's requests from `Random(runIndex)` and runs three cases 100 times each, with a new `Show` per run. Mixed quantities mean the number of winners changes per run, so it checks **invariants** instead of exact counts. Exits with code 1 if any run fails.
- `results-run.txt`: full output of the recorded run.
- `mutation-results/`: full outputs of the two mutation runs (M1, M2). The mutated code was in a scratch copy and is not in this repo.

## How to run
Kotlin 2.5.0 (`kotlinc`) and a JDK. From this folder (`experiments/exp4-synchronized-mixed-rush/`).

The coroutines JAR is not committed. Download it once (same file and SHA-1 as Exp 2 and Exp 3, `3d57dc678bd8d72a60e7adf0eca5c54e3f4f4b79`):

```bash
mkdir -p lib && curl -fL -o lib/kotlinx-coroutines-core-jvm.jar https://repo1.maven.org/maven2/org/jetbrains/kotlinx/kotlinx-coroutines-core-jvm/1.11.0/kotlinx-coroutines-core-jvm-1.11.0.jar
```

```bash
kotlinc -cp lib/kotlinx-coroutines-core-jvm.jar src/*.kt -include-runtime -d out/exp4.jar
```

```bash
java -cp out/exp4.jar:lib/kotlinx-coroutines-core-jvm.jar MainKt
```

Last line on success: `SUMMARY: all checks passed`.

## Results
Recorded run: Dec 10, Apple M1 (8 cores, `availableProcessors = 8`), Kotlin 2.5.0, coroutines 1.11.0. Expected values come from `docs/activity-logs/exp4-synchronized-mixed-rush.md`, written before the code.

Checks in **every** run:
- one outcome per request
- the expected InvalidQuantity count
- sold + remaining == capacity
- remaining >= 0
- `seatsGranted == quantity` for every Confirmed

`sold` is the sum of `seatsGranted` over the returned outcomes. Two checks were added during the build, beyond the activity-log table:
- **Quantities in input:** the generated list contains every intended quantity. This tests the generator, and would catch writing `nextInt(1, 4)` where `nextInt(1, 5)` was meant.
- **InvalidQuantity iff quantity outside 1..4,** checked per request. A count alone could hide a bug that rejects the wrong 100 requests.

| Case | Input | Expected (every run) | Actual | Match? |
|---|---|---|---|---|
| Normal | cap 100, 500 requests, qty `1..4` from `Random(run)`, 100 runs | sold + remaining = 100, remaining >= 0, Invalid 0, 500 outcomes, seatsGranted == quantity | **100 / 100 runs** passed every check | Yes |
| Boundary | cap 5, 50 requests, qty `1..3` from `Random(run)`, 100 runs | sold + remaining = 5, remaining >= 0, Invalid 0, 50 outcomes, seatsGranted == quantity | **100 / 100 runs** passed every check | Yes |
| Invalid | cap 100, 400 valid `1..4` + 50 × qty 0 + 50 × qty 5, shuffled with the same `Random(run)`, 100 runs | Invalid 100, sold + remaining = 100, remaining >= 0, 500 outcomes, seatsGranted == quantity | **100 / 100 runs** passed every check | Yes |

Logged only (not pass/fail), recorded run:

| Case | Remaining at end | NotEnoughSeats per run (count → runs) | Duration ms: min / median / max | Run 1 | Distinct winner sets | Threads per run (pool 8) |
|---|---|---|---|---|---|---|
| Normal | 0 in 100 runs | `{0=39, 1=21, 2=6, 3=7, 4=8, 5=7, 6=2, 7=3, 8=1, 9=2, 10=1, 11=1, 13=1, 16=1}` | 0.485 / 0.740 / 4.213 | 4.213 (cold JVM) | 94 of 100 | 2–8 |
| Boundary | 0 in 100 runs | `{0=54, 1=14, 2=10, 3=5, 4=6, 5=4, 6=5, 7=1, 11=1}` | 0.034 / 0.065 / 0.358 | 0.134 (warm) | 85 of 100 | 2–8; no 1-thread runs |
| Invalid | 0 in 100 runs | `{0=39, 1=21, 2=17, 3=4, 4=7, 5=4, 6=4, 8=1, 12=1, 20=1, 28=1}` | 0.116 / 0.399 / 1.509 | 0.650 (warm) | 100 of 100 | 1–8; **1 run on 1 thread** |

Only Normal's run 1 starts on a cold JVM. Boundary and Invalid run later in the same process.

### Predictions vs. logged behavior
| Prediction (student, before running) | Actual | Match? |
|---|---|---|
| Normal: NotEnoughSeats usually 0–3, sometimes 4–6 | First Normal run: 0–3 in 72 runs, 4–6 in 13, 7+ in 15 (max 26) | Partly. Student's diagnosis: their understanding. The near-sellout window stays open over several steps. Explanation of the long tail is **plausible, not verified**. The log does not record `remaining` at each rejection |
| Boundary: 15–40 single-thread runs (more than Exp 3's 6) | First Boundary run: 1 of 100; recorded run: 0 of 100 | No. Hypothesis: the `Dispatchers.Default` pool is already active after 100 Normal runs. **Not verified** in a primary source |
| Invalid: NotEnoughSeats about the same as Normal | Similar shape (39 runs at 0, long tail to 28) | Yes, by eye; not tested statistically |

## Mutation checks (breaking the code on purpose)
Run Dec 10 on copies of `src/` in a scratch folder, compiled with the same `Main.kt`. The files in `src/` were not changed. Predictions were written by the student before running. Full outputs: `mutation-results/`.

- **M1:** removed `synchronized(lock) { ... }` from `Show.purchase`, keeping its four lines as they were (the Exp 2 version of the logic).
- **M2:** changed `quantity !in 1..4` to `quantity !in 1..5`.

Process note: the first M2 build failed to compile because of an editing mistake (a comment was put in the middle of the line and cut off the code). That was fixed and M2 was rebuilt. The compile error was not a result.

| Mutation | Case | Predicted | Actual (exit code 1 for both mutants) | Match? |
|---|---|---|---|---|
| M1 | Normal | 75–95 of 100 fail; `sold + remaining` fails; `remaining >= 0` fails in some runs; `seatsGranted` never fails | **67 / 100 fail**, all on `sold + remaining` (sold up to 122). `remaining` never negative. `seatsGranted` never failed | Partly (fewer fails; no negative) |
| M1 | Boundary | 20–60 of 100 fail | **10 / 100 fail**, all on `sold + remaining` (sold up to 11 of 5) | No (fewer) |
| M1 | Invalid | 70–95 fail, a bit milder than Normal | **96 / 100 fail**: 96 on `sold + remaining` (sold up to 182), **1 on `remaining >= 0` (remaining = -1)** | Partly: count in range, but **worse** than Normal, not milder |
| M2 | Normal | 0 fail | **0 / 100 fail** | Yes |
| M2 | Boundary | 0 fail | **0 / 100 fail** | Yes |
| M2 | Invalid | 100 fail on `InvalidQuantity` and the per-request check; Invalid = 50; `seatsGranted` and `sold + remaining` hold | **100 / 100 fail** on exactly those two checks; Invalid = 50 in every run; `sold + remaining` and `seatsGranted` held | Yes |

What this shows: the Exp 4 checks **do fail** when the lock is removed (173 of 300 runs) and when the quantity range is wrong (100 of 100 Invalid runs). The per-request check added during the build has now been seen to fail. In M1, most broken runs still ended with `remaining == 0`. The oversell showed up as `sold > capacity` (lost updates), not as negative seats.

### Follow-up: does case order explain why Invalid broke more under M1?
The student's hypothesis (before running): Invalid broke more because it ran **third**, on a warm JVM and thread pool, where faster execution puts more threads into the unlocked check-then-act at once. Prediction: swapping the order (Invalid first, Normal last) flips the failure rates.

Method: the M1 mutant in both orders, 3 program runs each, alternating original and swapped. Same code apart from the order of the `runCase` calls in `main()`. Outputs: `mutation-results/m1-order-swap/`.

Failing runs out of 100 (median duration in ms):

| Order | Try | Position 1 | Position 2 (Boundary) | Position 3 |
|---|---|---|---|---|
| Original | 1 | Normal **70** (0.750) | 9 | Invalid **66** (0.356) |
| Original | 2 | Normal **73** (0.704) | 16 | Invalid **78** (0.343) |
| Original | 3 | Normal **83** (0.723) | 16 | Invalid **91** (0.359) |
| Swapped | 1 | Invalid **88** (0.692) | 10 | Normal **51** (0.294) |
| Swapped | 2 | Invalid **68** (0.734) | 12 | Normal **53** (0.316) |
| Swapped | 3 | Invalid **71** (0.696) | 9 | Normal **54** (0.278) |

Observed (not yet interpreted):
- The first recorded M1 run (Normal 67, Invalid 96) was not repeated exactly. Invalid failed 66–91 in the original order.
- Median duration follows **position**: about 0.7 ms first, about 0.3 ms third, whichever case is in that position.
- Normal failed in 70–83 runs when first and 51–54 when third.
- Invalid failed in 68–88 runs when first and 66–91 when third.
- Negative `remaining` happened in 1 of these 1,800 mutant runs (swapped order, try 2).

Student's interpretation: Swapping Normal and Invalid refuted the hypothesis that a warmer, faster JVM in Position 3 causes more race failures. The timing drop (~0.70 ms in Position 1 vs. ~0.30–0.36 ms in Position 3) clearly follows position rather than case, but when Normal moved to Position 3 it ran faster and failed less (51–54 vs. 70–83). Across all 6 tries, Invalid and Normal overlapped in the original order (66–91 vs. 70–83), so the initial 96 vs. 67 gap was not consistent. With only 3 tries per order and no statistical test, the data shows both cases break heavily without a lock (51–91% of runs), but does not establish a reliable difference between them or explain why Normal's failure rate dropped in Position 3. Across all 1,800 mutant runs, `remaining < 0` occurred only once, reinforcing that lost updates—not negative seat counts—are the dominant failure mode.

## Surprising language behavior
- `Random.nextInt(from, until)`: `until` is **exclusive**, so `nextInt(1, 5)` gives 1–4. An off-by-one here would silently drop qty 4, and none of the original invariants would notice. Source: Kotlin API reference for `kotlin.random.Random.nextInt`.
- `Random(seed)` makes the **input** reproducible, not the **outcome**. Different winners come from thread scheduling and the order in which threads get the lock (observed: 94–100 distinct winner sets per 100 runs in Normal and Invalid). Re-running a single seed twice was **not** tested.

## Unresolved errors and what remains untested
- No unresolved errors. All 300 runs passed every check in the recorded run. The earlier development runs (Normal ×2, Boundary ×1) also passed 100 / 100.
- **Mutation checks ran (see above), each one time only.** The M1 failure counts change between program runs (see the order-swap follow-up: Normal 51–83, Invalid 66–91 across 6 runs). Why the cases differ is not yet explained. Three runs per order is a small sample, and no statistical test was done.
- Not tried as mutations: moving only `remaining -= quantity` outside the lock, and putting the quantity check after the seat checks.
- **A thread count is not proof of contention:** a run on 2 or more threads shows that purchases ran on different threads, not that two threads waited for the lock at the same moment. One Invalid run used 1 thread and did not test the lock.
- **NotEnoughSeats vs. SoldOut is counted but not checked per request:** the log does not record the `remaining` value each rejection saw, so whether every NotEnoughSeats happened while `remaining > 0` is not asserted. That follows from the code's check order (verified in Exp 1), not from this experiment.
- Same seed run twice (does run 7 give the same winners?) is not tested.
- Durations come from one machine and one program run. They are not a performance claim for a full application.
