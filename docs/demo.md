# Demo Script — Ticket Sales Under Load (Kotlin)

Order: scenario → choice → experiments → evidence → recommendation.

## 1. Scenario
* **What the client needs:** An in-memory, single-process ticket-booking component that handles concurrent buyers fairly and returns one of four clear outcomes (`Confirmed`, `SoldOut`, `NotEnoughSeats`, `InvalidQuantity`).
* **The one thing that must never happen:** Overselling—granting more seats than capacity or losing seat updates when requests arrive together.

## 2. Language Choice
* **Why Kotlin:** Mutual exclusion itself comes from `synchronized`, which is comparable to `sync.Mutex` in Go and `lock` in C#. I chose Kotlin for the compile-time guardrails around that lock: a `sealed` outcome hierarchy with `when` turns a missing outcome branch into a compile error, and `kotlinc 2.5.0` rejects `delay()` inside idiomatic critical sections (`synchronized` and `ReentrantLock.withLock`), matching C#'s `CS1996` `lock`-statement check—though both languages leave manual lock calls (`lock()`/`unlock()` in Kotlin, `Monitor.Enter`/`Exit` in C#) unguarded at compile time.
* **Why not Go (on paper):** Go lacks native closed sum types in the language spec so `switch` exhaustiveness isn't enforced by default without extra linters, and copying a `sync.Mutex` (such as via a value-receiver method) is a documented trap (`pkg.go.dev/sync#Mutex`) that default `go test` does not catch without `go vet` (`cmd/go`).
* **Why not C# (on paper):** A non-exhaustive `switch` expression emits compiler warning `CS8509` by default rather than a hard compile error, and manual `Monitor.Enter`/`Exit` around `await` bypasses `CS1996` just like manual `lock()`/`unlock()` in Kotlin.

## 3. Experiments (`Exp 1`–`Exp 4`)
* **Exp 1 (Sequential Rules):** Verifies input validation, check order (`SoldOut` before `NotEnoughSeats`), and exhaustive `when` handling on one thread (`20/20` passed; swapping check order broke rows `E` and `B8`, and deleting `is SoldOut` failed compilation).
* **Exp 2 (Unsynchronized Rush):** Shows why bare `runBlocking` is a test trap (`8/8` passed on 1 thread) while `Dispatchers.Default` with a `CompletableDeferred` starting gate exposes real races (`19/20` broken in Case 2 and `19/20` in Case 3).
* **Why Exp 2 belongs in the demo:** A demo that only shows passing locked runs cannot prove the lock is doing any work or that `remaining >= 0` is too weak. Exp 2 proves unsafe code passes on one thread and shows that lost updates leave `remaining == 0` even when seats are oversold.
* **Exp 3 (Synchronized Uniform Rush):** Verifies `synchronized(lock)` across `300/300` uniform runs and tests where `kotlinc 2.5.0` blocks `delay(1)` (`synchronized` and `withLock` fail compilation; manual `lock()`/`unlock()` compiles).
* **Exp 4 (Synchronized Mixed Rush):** Stress-tests the same lock with mixed quantities (`1..4`), tight capacity (`5`), and shuffled valid/invalid requests (`300/300` passed), plus `M1` lock-removal (`173/300` initial failures) and `M2` range-widening (`100/100` Invalid caught) mutations.

## 4. Evidence to Show Live
* **Headline numbers:** `19/20` unsynchronized rushes overselling in Exp 2 (with `remaining == 0` across all 80 race runs, proving we must assert `sold + remaining == capacity`) vs. `300/300` passing runs in Exp 3 and `300/300` in Exp 4 (`600` total).
* **Kotlin feature to highlight:** `sealed` `PurchaseOutcome` + exhaustive `when` (compile error on missing branch) alongside `kotlinc 2.5.0` rejecting `delay(1)` inside `synchronized` and `withLock`.
* **One real difficulty:** Catching subtle misreadings—seeing `remaining` finish at `0` during lost updates instead of going negative, and recognizing that invalid quantities (`0` and `5`) in Exp 3 were checked outside `synchronized(lock)` so they tested stateless rejection rather than lock contention.

## 5. Recommendation & Known Limits
* **What to tell the client:** For an in-memory, single-process JVM booking component, use Kotlin with `synchronized` around check-then-act seat updates and a `sealed` outcome hierarchy—and make sure concurrency tests run on `Dispatchers.Default`, never bare `runBlocking`. If default multi-threaded scheduling without that event-loop trap matters more than compile-time `when` exhaustiveness, Go is the strongest alternative on paper.
* **What was not tested:** Customer ID validation, per-request concurrent `NotEnoughSeats` vs. `SoldOut` logs inside the lock, multi-process or database-backed state, latency SLAs, and executed benchmarks in Go or C#.

## Questions I expect, and my answers
* **Why did you choose Kotlin over Go and C#, and what is the strongest argument for a rejected language?**
   * Answer: For an in-memory, single-process JVM component, Kotlin gave tested compile-time guardrails around the lock (`sealed` + exhaustive `when` errors and `kotlinc` rejecting `delay()` inside `synchronized`/`withLock`), while Go's built-in `go test -race` and default `GOMAXPROCS` multi-threaded scheduling (read in docs) are the strongest case for Go on paper.
* **What does `SUMMARY: all checks passed` mean in Experiment 2 on code that oversells?**
   * Answer: In Case 1, passing `8/8` means unsafe code looks clean on a single-threaded `runBlocking` loop (the test trap), whereas in Case 2, passing means the harness succeeded in reproducing and catching the unsynchronized race bug.
* **Why did `java -jar out/exp2.jar` print `Case 1:` before crashing?**
   * Answer: `kotlinc` wrote a `Main-Class` entry and the JVM loads classes lazily on first active use, so it ran `Case 1:` until `Main.kt:45` tried to load `kotlinx/coroutines/BuildersKt` without the coroutines JAR on the classpath.
* **In `Show.kt`, why is `quantity !in 1..4` outside `synchronized(lock)` while the seat checks are inside, and what happens if `remaining == 0` moves above the lock?**
   * Answer: `quantity !in 1..4` is stateless so keeping it outside avoids locking on invalid input; moving `remaining == 0` above `synchronized(lock)` still prevents overselling (because `remaining < quantity` stays inside the lock) but can mislabel `SoldOut` as `NotEnoughSeats` and loses `happens-before` visibility.
* **Would your 600 passing runs in Experiments 3 and 4 have caught that `remaining == 0` mutation?**
   * Answer: Exp 3 might catch it because it asserts exact `SoldOut` counts (if the race window triggers, though I didn't run that mutant), whereas Exp 4 wouldn't because it only logs `NotEnoughSeats`—proving `300/300` verifies seat conservation, not per-request outcome labels under contention.
* **Which parts did the AI write, and what did the AI get wrong?**
   * Answer: I designed the experiments, lock placement, and hypotheses while Claude generated the Kotlin code and harnesses; I pushed back on Claude's overstatements that C# struct copies are as hidden as Go `sync.Mutex` copies and that C# enums are no safer than Go's `iota`, keeping the doc comparison accurate.
* **What would change your recommendation, and why shouldn't the client just pick Go?**
   * Answer: I only tested a single-process JVM component (so `synchronized` won't help across multiple servers or a database) and can only recommend what I measured alongside Kotlin's `when` exhaustiveness, while an existing Go codebase, mandatory `go test -race` in CI, or negligible cost for mislabeled rejections would flip me to Go.
   * Spoken version (~45 s): "First, where I could still be wrong for this client: I only tested an in-memory, single-process JVM component—if they run multiple server instances or a database, `synchronized` won't help at all—and I didn't log `remaining` inside the lock per rejection to verify `NotEnoughSeats` versus `SoldOut` labels under contention. Within that single-process scope, I tested Kotlin and measured `sold + remaining == capacity` holding across 600 rushes, plus compile errors on missing `when` branches and `delay()` inside `synchronized` or `withLock`. I can only recommend what I measured, and Go lacks built-in `switch` exhaustiveness per the Go spec. What flips me to Go is a concrete client constraint: an existing Go codebase, mandatory `go test -race` in CI, or a domain where a mislabeled rejection costs them almost nothing."

## Where another student's conclusion might differ, and why
* **Different synchronization model in Go or C#:** A team using Go might avoid explicit locks altogether by funneling requests through a single-owner goroutine over a buffered channel (message passing rather than shared memory), or by relying on `go test -race` to verify a `sync.Mutex` implementation—making their recommendation center on runtime race detection and default multi-threaded goroutine scheduling rather than compile-time type exhaustiveness.
* **Different scope or invariant checks:** A team that tested multi-process or database-backed persistence (using row-level locking or optimistic concurrency) would rightly reject in-memory `synchronized` / `Mutex` / `lock` primitives, while a team that only checked `remaining >= 0` without running an unsynchronized control (`Exp 2`) or lock-removal mutant (`M1`) might miss lost updates altogether.

## Questions to compare with students who chose the same scenario
1. What exact post-rush invariant did you assert—did you check `sold + remaining == capacity` (and witness an actual oversell when synchronization was removed), or only `remaining >= 0`?
2. How did you confirm your rush truly ran across multiple threads at once rather than executing sequentially on a single-threaded event loop or pool?
3. Did you run any mutation checks (such as removing your lock or dropping an outcome case) to prove your test suite and compiler actually catch regressions?

## Live run
From `experiments/exp2-unsynchronized-rush/`: `java -cp out/exp2.jar:lib/kotlinx-coroutines-core-jvm.jar MainKt` (about 0.3 s). Point at Case 2's printed `broken runs` line. Fallback: `results-run.txt` and the Exp 2 README tables.
