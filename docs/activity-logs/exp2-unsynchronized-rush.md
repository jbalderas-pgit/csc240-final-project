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
  - Setup: `kotlinx-coroutines-core-jvm` 1.11.0 (1,577,052 bytes, SHA-1 verified) compiled and ran cleanly with `kotlinc 2.5.0` using `-cp` and `-include-runtime`, with no extra dependency JARs needed. The 15-minute fallback to plain JVM threads was not needed.
  - Case 1 (`runBlocking` only, no lock): All 8 checks passed (`outcomes = 1000`, `confirmed = 100`, `SoldOut = 900`, `NotEnoughSeats = 0`, `InvalidQuantity = 0`, `remaining = 0`, `sold + remaining = 100`, `distinct thread IDs = 1`). The Criterion 2 trap held: with no lock at all, single-threaded `runBlocking` produced clean totals.
  - Case 2 (`Dispatchers.Default`, 20 runs, no lock), first run: Broke invariants in 19 of 20 runs (worst oversell: `confirmed = 134`, selling 34 extra seats). Run 19 came out clean (`confirmed = 100`). `remaining` ended at `0` in all 20 runs (never negative), `NotEnoughSeats = 0`, and distinct thread IDs ranged from `4` to `8` (`availableProcessors = 8`). The recorded run in `results-run.txt` (used in the README table): 19 of 20 broken, `confirmed` 100–126, threads 5–8, `remaining = 0` every run.
  - Case 3 (500 valid + 500 invalid on `Dispatchers.Default`, 20 runs, no lock): Pass/fail held 20/20 in both runs (`InvalidQuantity = 500`, `outcomes = 1000`). Observed overselling was milder than Case 2's peak (`100–120` confirmed, 17/20 broken in the first run; `100–119` confirmed, 19/20 broken in the recorded run).
- Errors, sources, surprises:
  - Errors: None. The single `kotlinx-coroutines-core-jvm` 1.11.0 JAR compiled and ran cleanly with `kotlinc 2.5.0`.
  - Biggest surprise: `remaining` ended at `0` (never negative) in all 80 inspected race runs, even when up to 34 extra seats were oversold (explained in the "Strongest finding: lost updates vs. `remaining >= 0`" bullet in the Debrief below).
  - Sources: `kotlinlang.org/docs/shared-mutable-state-and-concurrency.html` (non-atomic read-modify-write lost updates on `Dispatchers.Default`) and `kotlinlang.org/docs/coroutine-context-and-dispatchers.html` (`runBlocking` single-threaded event loop vs. `Dispatchers.Default` core-sized pool).

## DEBRIEF
1. **What actually happened?** Case 1 (`runBlocking` alone, no lock) passed all 8/8 checks (100 confirmed, 900 `SoldOut`, 0 remaining) on 1 thread. Switching to `Dispatchers.Default` with a `CompletableDeferred` starting gate exposed real data races: invariants broke in 19/20 runs in Case 2 (100–126 confirmed in the recorded run across 5–8 threads) and 19/20 recorded runs in Case 3 (17/20 first run), while stateless `InvalidQuantity == 500` held 20/20. Across all 80 race runs, `remaining` ended at 0 every single time.
2. **What did you learn?** Bare `runBlocking` executes non-suspending code on a single event-loop thread, leaving the race bug in place without ever exercising it (note: as hypothetical reasoning, adding a `delay()` between check and deduction would allow interleaving even on one thread). Under real parallelism, lost updates on `remaining -= quantity` dominate over negative seat counts—so `remaining >= 0` misses the bug while `sold + remaining == capacity` catches it.
3. **What would you tell another developer so they do not have to rediscover this?** Never validate thread-safety with bare `runBlocking`, and never rely on `remaining >= 0` alone as a concurrency assertion—always assert conservation (`sold + remaining == capacity`) across repeated multi-threaded runs (`Dispatchers.Default`) and record thread IDs to confirm parallel scheduling.
4. **What should you try next?** Protect the check-then-act block in `Show.purchase` with `synchronized(lock)` (Exp 3), verify at compile time that `kotlinc` blocks `delay()` inside critical sections, and run 300 synchronized rushes.

### Earlier notes (from the build)

- Strongest finding (lost updates vs. `remaining >= 0`): Across all 80 inspected race runs, `remaining` never went negative, yet runs still oversold by up to 34 seats. Two threads reading the same `remaining` value and both writing back `value - 1` drops the counter by 1 while confirming 2 purchases. A client checking only `remaining >= 0` would have missed the bug completely; summing `seatsGranted` from returned outcomes (`sold + remaining == capacity`) is what caught it.
- Why one clean run proves nothing: Run 19 of Case 2 passed with exact totals (`100` confirmed, `0` remaining) despite having zero synchronization.
- Why stateless validation held: `InvalidQuantity` stayed at exactly `500` in every Case 3 run because `quantity !in 1..4` checks only the call's own parameter and returns before touching shared `remaining`.
- Note on prediction shift: My first guess for Case 2 was "sometimes or rarely" for a single run, which I later revised to 15–20 of 20 before running Piece 2. That shift wasn't based on new evidence. I just reconsidered how often 1,000 coroutines on 8 cores would collide on a non-atomic read-modify-write.
- Unverified / open items:
  - Why some runs used only 3–5 threads out of 8 (likely because tiny `purchase()` calls finish before idle worker threads wake up, but unverified).
  - Whether fewer threads caused the clean runs in Case 3 (two used 3 threads, one used 7; too few runs to conclude anything).
  - `remaining < 0` was never observed and was never forced with `Thread.yield()`.
- What to try next: Move to Experiment 3: add `synchronized` to `Show.purchase()`, run the Criterion 1 compile check (`synchronized` vs. `ReentrantLock.withLock` with `delay()`), and verify that all 100 runs of both uniform rushes hold every invariant. Of the three unverified items from Exp 2, forcing `remaining < 0` with `Thread.yield()` does not matter to the client; we already proved overselling through `sold + remaining != capacity`. The thread-count / wake-up question matters most for the client's test: in Exp 3, keep logging distinct thread IDs across all 100 runs so we know the synchronized code is actually passing under real multi-threaded contention rather than accidentally running on 1–2 threads.

### Live demo rehearsals (Dec 10)
Ran three live rehearsals from a clean terminal using `java -cp out/exp2.jar:lib/kotlinx-coroutines-core-jvm.jar MainKt`. Wall-clock runtime was 0.31 s in Rehearsal 2 and 0.30 s in Rehearsal 3, confirming the live demo fits easily within the presentation slot. Across the three rehearsals, Case 2 broke invariants in 19/20, 17/20, and 18/20 runs (17–19/20), with Rehearsal 2 confirming up to 139 seats (39 extra seats oversold) and every broken run ending at `remaining = 0`. Case 3 broke invariants in 18/20, 19/20, and 16/20 runs (16–19/20), and distinct worker threads dropped as low as 3 in one run (3–8 overall), reinforcing that exact race and thread counts vary with OS/pool scheduling.
