# Experiment 3: Synchronized Uniform Rushes (100 Runs + Timing)

**Question it answers:** Does adding synchronization eliminate overselling under real contention while still allowing different customers to win from run to run, and how long does each rush take?
**Requirements it covers:** 1, 2, 3, 4, 7, 9, 10, 11, 13, 14, 16 (see docs/coverage.md)

## Files
- `src/PurchaseOutcome.kt`: unchanged copy of Exp 2's (and Exp 1's) file.
- `src/Show.kt`: Exp 2's `Show` plus `private val lock = Any()`. The quantity check (1–4) stays outside the lock. The sold-out check, the not-enough check and `remaining -= quantity` are inside one `synchronized(lock)` block.
- `src/Rush.kt`: Exp 2's harness (one `async(Dispatchers.Default)` per request, `CompletableDeferred` starting gate, `awaitAll()`) plus a duration measured with `System.nanoTime()` from just before the gate opens until `awaitAll()` returns. Creating the coroutines is not included in the duration.
- `src/Main.kt`: runs the three cases 100 times each, with a new `Show` for every run. It prints per-run totals and PASS/FAIL, and exits with code 1 if any run fails.
- `compile-check/`: three small files for the Criterion 1 compile check (not part of the program).
- `results-run.txt`: full output of the recorded run.

Copies, not shared files, so adding the lock here cannot change Exp 2's evidence.

## How to run
Kotlin 2.5.0 (`kotlinc`) and a JDK. From this folder (`experiments/exp3-synchronized-uniform-rush/`).

The coroutines JAR is not committed. Download it once (same file and SHA-1 as Exp 2, `3d57dc678bd8d72a60e7adf0eca5c54e3f4f4b79`):

```bash
mkdir -p lib && curl -fL -o lib/kotlinx-coroutines-core-jvm.jar https://repo1.maven.org/maven2/org/jetbrains/kotlinx/kotlinx-coroutines-core-jvm/1.11.0/kotlinx-coroutines-core-jvm-1.11.0.jar
```

```bash
kotlinc -cp lib/kotlinx-coroutines-core-jvm.jar src/*.kt -include-runtime -d out/exp3.jar
```

```bash
java -cp out/exp3.jar:lib/kotlinx-coroutines-core-jvm.jar MainKt
```

Last line on success: `SUMMARY: all checks passed`.

Criterion 1 compile check (from `compile-check/`). Compile each file on its own:

```bash
kotlinc -cp ../lib/kotlinx-coroutines-core-jvm.jar SyncDelay.kt -d ../out/checkA
```

Repeat with `WithLockDelay.kt` (`../out/checkB`) and `ManualLockDelay.kt` (`../out/checkC`).

## Results
Recorded run: Dec 10, Apple M1 (8 cores, `availableProcessors = 8`), Kotlin 2.5.0, coroutines 1.11.0. Expected values come from `docs/activity-logs/exp3-synchronized-uniform-rush.md`, written before the code.

Checks in **every** run: outcomes == requests, exact counts of all four outcomes, remaining, sold, sold + remaining == capacity, remaining >= 0, and `seatsGranted == quantity` for every Confirmed. `sold` is the sum of `seatsGranted` over the returned outcomes.

| Case | Input | Expected (every run) | Actual | Match? |
|---|---|---|---|---|
| Normal | cap 100, 1,000 × qty 1, 100 runs | Confirmed 100, SoldOut 900, NotEnough 0, Invalid 0, remaining 0, sold 100, 1,000 outcomes | **100 / 100 runs** exactly as expected | Yes |
| Boundary | cap 50, 200 × qty 2, 100 runs | Confirmed 25, SoldOut 175, NotEnough 0, Invalid 0, remaining 0, sold 50, 200 outcomes | **100 / 100 runs** exactly as expected | Yes |
| Invalid | cap 50, 200 requests alternating qty 0 / qty 5 (100 each), 100 runs | Confirmed 0, SoldOut 0, NotEnough 0, Invalid 200, remaining 50, sold 0, 200 outcomes | **100 / 100 runs** exactly as expected | Yes |

Logged only (not pass/fail):

| Case | Duration ms: min / median / max | Run 1 (cold JVM) | Distinct winner sets | Threads per run (pool 8) |
|---|---|---|---|---|
| Normal | 0.264 / 1.259 / 8.373 | 8.373 | 89 of 100 (student predicted 95–100) | 3–8; 45 runs used all 8 |
| Boundary | 0.046 / 0.118 / 1.578 | 0.159 | 54 of 100 | 1–8; **6 runs used 1 thread** |
| Invalid | 0.055 / 0.145 / 0.996 | 0.327 | 1 of 100 (always the empty set, since nobody can win) | 1–8; 2 runs used 1 thread |

### Criterion 1 compile check (Kotlin 2.5.0)
| File | Code | Student prediction | Actual | Match? |
|---|---|---|---|---|
| A `SyncDelay.kt` | `synchronized(lock) { delay(1) }` | compile error | `error: the 'delay' suspension point is inside a critical section.` exit 1 | Yes |
| B `WithLockDelay.kt` | `ReentrantLock().withLock { delay(1) }` | compiles | **same error**, exit 1 | **No** |
| C `ManualLockDelay.kt` | `lock.lock(); try { delay(1) } finally { lock.unlock() }` | compiles (exit 0) | compiles, exit 0 | Yes |

Cause of the B mismatch, according to the student: their understanding. The compiler also flags `kotlin.concurrent.withLock`, not only `synchronized`. The results (A and B rejected, C accepted) fit the idea that the check recognizes these helpers by name and does not analyze `lock()`/`unlock()` calls. **The mechanism is not yet confirmed in a primary source.**

## Unresolved errors and what remains untested
- No unresolved errors. All 300 runs passed every check.
- **No mutation check yet:** this experiment has not shown that removing `synchronized` from *this* code makes the same harness fail. The evidence that the harness creates contention comes from Exp 2 (19 of 20 runs broken with the same harness and no lock).
- **Some runs had no real contention:** 6 Boundary runs and 2 Invalid runs ran every purchase on 1 thread, so they did not test the lock. Every Normal run used 3 or more threads.
- **Runtime behavior of file C not tested:** whether `unlock()` throws `IllegalMonitorStateException` when `delay` resumes on a different thread was not run.
- Durations come from one machine and one program run. Run 1 of Normal (8.373 ms) includes JVM warm-up. The numbers are not a performance claim for a full application.
- Winner variation is observed only. The 89 distinct sets do not show how *different* the sets were (for example, whether most winners came from early customer IDs).
