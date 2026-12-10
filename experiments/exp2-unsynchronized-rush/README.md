# Experiment 2: Unsynchronized Rush (Contention Baseline)

**Question it answers:** Does the rush harness actually execute requests concurrently enough to trigger a real race condition?
**Requirements it covers:** 2 (intentionally broken), 9, 10 (intentionally broken), 13 (baseline) (see docs/coverage.md)

## Files
- `src/PurchaseOutcome.kt`, `src/Show.kt`: **copies** of Exp 1's files. The purchase logic is unchanged (no lock). They are copied, not shared, so that adding a lock in Exp 3 cannot change Exp 2's evidence; only the header comment of `Show.kt` differs.
- `src/Rush.kt`: `rush(show, requests, context)`. Starts one coroutine per request with `async(context)`, holds them all at a `CompletableDeferred` starting gate, opens the gate, and collects `(outcome, threadId)` with `awaitAll()`. No shared counters.
- `src/Main.kt`: runs Cases 1–3, prints per-run totals, PASS/FAIL, and exits with code 1 if any check fails.
- `results-run.txt`: full output of the run recorded in the Results table below.

## How to run
Kotlin 2.5.0 (`kotlinc`) and a JDK. From this folder (`experiments/exp2-unsynchronized-rush/`).

The coroutines library is not committed (`*.jar` is in `.gitignore`). Download it once from Maven Central:

```bash
mkdir -p lib && curl -fL -o lib/kotlinx-coroutines-core-jvm.jar https://repo1.maven.org/maven2/org/jetbrains/kotlinx/kotlinx-coroutines-core-jvm/1.11.0/kotlinx-coroutines-core-jvm-1.11.0.jar
```

Expected SHA-1 (`shasum -a 1 lib/kotlinx-coroutines-core-jvm.jar`): `3d57dc678bd8d72a60e7adf0eca5c54e3f4f4b79` (matches the `.sha1` file on Maven Central, checked Dec 10).

Build and run (the `kotlin` runner is deprecated, so use `java -cp`):

```bash
kotlinc -cp lib/kotlinx-coroutines-core-jvm.jar src/*.kt -include-runtime -d out/exp2.jar
```

```bash
java -cp out/exp2.jar:lib/kotlinx-coroutines-core-jvm.jar MainKt
```

Last line on success: `SUMMARY: all checks passed`. The 1.11.0 POM also lists `org.jetbrains:annotations` and `kotlin-stdlib`. Neither had to be downloaded separately: `-include-runtime` bundles the stdlib, and the program ran without the annotations JAR (verified by running, Dec 10).

## Results
Recorded run: Dec 10, Apple M1 (8 cores, `availableProcessors = 8`), Kotlin 2.5.0, coroutines 1.11.0. Full output in `results-run.txt`. Expected values come from `docs/activity-logs/exp2-unsynchronized-rush.md`, written before the code.

A **broken run** means at least one of: confirmed > 100, remaining < 0, sold + remaining != 100. `sold` is the sum of `seatsGranted` over the returned `Confirmed` outcomes.

| Case | Input | Expected | Actual | Match? |
|---|---|---|---|---|
| 1. `runBlocking` only | cap 100, 1,000 × 1 seat, no lock, no dispatcher | confirmed 100, SoldOut 900, NotEnough 0, Invalid 0, remaining 0, sold + remaining 100, 1 thread | confirmed 100, SoldOut 900, NotEnough 0, Invalid 0, remaining 0, sold + remaining 100, 1 thread | Yes (8/8 checks) |
| 2. `Dispatchers.Default`, 20 runs | cap 100, 1,000 × 1 seat, no lock | Race appears (any invariant breaks), threads > 1. Predicted 15–20 of 20 broken, 6–8 threads | **19 of 20 runs broken**; confirmed 100–126 (up to 26 seats oversold); **remaining = 0 in every run**; threads 5–8 | Race: Yes. Threads: partly (fewer than predicted in some runs) |
| 3. Mixed valid/invalid, 20 runs | cap 100, 500 × qty 1 + 500 × qty 0 or 5 (alternating), no lock | **Pass/fail:** Invalid == 500 and 1,000 outcomes in every run. **Observed:** confirmed ≥ 100. Predicted overselling about the same or slightly milder than Case 2 | Invalid = 500 and 1,000 outcomes in **20/20** runs. Observed: 19 of 20 broken, confirmed 100–119, remaining 0 every run, threads 4–8 | Yes |

Earlier interactive runs the same day (same code, before the recorded run) varied, as expected for a race:
- Case 2: 19 of 20 broken, confirmed 100–134, threads 4–8.
- Case 3: 17 of 20 broken, confirmed 100–120, threads 3–8.

In every race run whose output was inspected (80 in total: Case 2 × 2 program runs, Case 3 × 2 program runs), `remaining` was never negative. (The Case 2 lines from the program run that first showed Case 3 were filtered out of the display and not inspected.)

## What the results show
- **The silent-serialization trap is real (Case 1).** With no lock at all, plain `runBlocking` gave perfect totals on one thread. A clean result here says nothing about safety.
- **The harness does create real contention (Case 2).** Moving the same code to `Dispatchers.Default` oversold in 19 of 20 runs.
- **The race shows up as lost updates, not negative seats.** Two threads read the same `remaining`, both pass the checks, and both write back the same `remaining - 1`. Two customers are confirmed, but `remaining` drops by 1. So `remaining` still ends at exactly 0 while up to 34 extra seats were sold (worst case across all runs). A check of `remaining >= 0` alone would miss this bug. Only `sold + remaining == capacity`, computed from the returned outcomes, caught it.
- **Validation is unaffected by the race (Case 3).** The `quantity !in 1..4` check reads only the call's own `quantity` parameter, never `remaining`, so InvalidQuantity was exactly 500 in every run.

## Language behavior observed
- `runBlocking` with no dispatcher runs its coroutines on the calling thread's event loop, so 1,000 `async` children ran on 1 thread. Source: https://kotlinlang.org/docs/coroutine-context-and-dispatchers.html and https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines/run-blocking.html
- `Dispatchers.Default` is backed by a pool sized to the CPU count (8 here, printed by the program). Each run used 3–8 of those threads, never more. Source: https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines/-dispatchers/-default.html
- `async(context)` with `EmptyCoroutineContext` inherits the parent's dispatcher. That is how Case 1 and Case 2 share one `rush` function and differ only in the argument.

## Unresolved errors and what remains untested
- No unresolved errors. All checks passed in every run.
- **Why some runs used only 3–5 of 8 threads is not verified.** Likely explanation: each `purchase` is so short that the threads already awake drain the queue before the idle ones wake up. Nothing measured thread wake-up times. Fewer threads did not reliably mean a clean run (for example, an earlier Case 3 run used 7 threads and was clean).
- **`remaining < 0` was never observed** (0 of 80 inspected race runs), so this experiment does not show that negative seats can happen with qty 1. It is still possible in theory (see the activity log reasoning). It was not forced with `Thread.yield()`, so no modified-code test was run.
- Race frequency (17–19 of 20) is from one machine and three program runs. It is not a rate that would hold on other hardware.
- Exp 2 deliberately has no lock. Requirements 2 and 10 are shown **broken** here; whether a lock fixes them is Exp 3's question.
- Timing (requirements 4 and 11) is not measured in Exp 2.
