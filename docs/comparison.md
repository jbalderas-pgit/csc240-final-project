# Language comparison (in my own words)

Compare all three languages against the **same** needs from my scenario.

## The needs that matter most
Which client needs or rules of my scenario will test a language the hardest, and why?

1. **Atomic all-or-nothing check-and-deduct for variable quantities (1–4).** Scenario anchor: Rule 2 and Client Needs 1–2. Checking `remaining >= quantity` and then subtracting is a two-step read-modify-write. With mixed quantities, a request for 3 when 2 remain must fail without changing state, while a concurrent request for 2 can still succeed. Any gap between reading `remaining` and deducting lets two buyers claim the same seats or drive `remaining` below zero. The language must make the read, the check, and the deduction one indivisible operation, without subtle traps like copying a lock by value or yielding mid-critical-section.
2. **True simultaneous rush execution and deterministic completion across 100 runs.** Scenario anchor: Rule 3 and Expected Results. Starting 1,000 workers doesn't automatically mean they overlap; some runtimes run async code on the calling thread unless it is explicitly scheduled. Running 100 trials also means waiting for every worker to finish before checking totals and resetting state. The language must launch many lightweight workers cleanly and coordinate full-rush completion.
3. **Closed-set outcome modeling, input validation (1–4), and thread-safe per-request logging.** Scenario anchor: Rules 1–2, Client Need 3, and the Sample Data (`Confirmed`, `Rejected: not enough seats`, `Rejected: sold out`, `Rejected: invalid quantity`). Every request must produce a result tied to its customer ID and quantity, and the four outcomes must be distinguished at the moment of the decision. Pre-allocating one result slot per request is my design and works in any language; what differs by language is closed-set modeling and exhaustiveness checking.

**Not used as criteria (expected three-way tie or not a language property):**
- Post-rush invariant checks and elapsed timing: Go (`time.Since`), C# (`Stopwatch`), and Kotlin (`measureTime` / `System.nanoTime`) all handle this, so it won't separate them. Rule 5 says "There is no time limit to pass or fail," so speed is out; timing only has to be measured and reported.
- Built-in race detection: a Go feature (`go test -race`), not a client requirement. Keeping it would tilt the comparison toward Go.
- Familiarity: a property of me (prior Java experience), not of Kotlin. If it counts at all, it is an explicit tie-breaker, never a language advantage.
- Setup cost: whether a compiler is already installed says nothing about how well the language models Scenario 3. It is a schedule constraint, not a criterion.

## Comparison
For each cell: what I believe, where I verified it (doc link or a program I ran), and how sure I am. Labels: **verified** (ran code), **read in docs**, **unverified**. As of Dec 8, nothing in this table has been run yet.

### Criterion 1: Atomic check-and-deduct

| Language | What I believe | Source | Label |
|---|---|---|---|
| Go | Wrapping `if remaining >= qty { remaining -= qty }` in `s.mu.Lock(); defer s.mu.Unlock()` on a pointer receiver `(s *SeatInventory)` makes the check-and-deduct atomic. **Trap:** a value receiver `(s SeatInventory)` copies the struct and its `sync.Mutex` on every call, breaking exclusion. `go vet` flags this (`copylocks`), but default `go test` runs only a subset of vet checks that excludes `copylocks`, so a copied mutex compiles and passes `go test` silently. | `pkg.go.dev/sync` (`Mutex`); `go.dev/tour/methods/4`, `methods/8`, `concurrency/9` | read in docs (value-copy and `Mutex` rules); unverified (`go vet` output, default `go test` vet list, rush code) |
| C# (.NET 7) | A synchronous `lock (_gate)` on a `private readonly object _gate = new();` in a shared `class` makes the check-and-deduct atomic. **Traps:** `await` inside `lock` fails to compile (`CS1996`), so async code needs `SemaphoreSlim(1, 1).WaitAsync()`; using a `struct` copies by value and loses updates. (I dropped `System.Threading.Lock` because it needs .NET 9 and I have .NET 7.) | learn.microsoft.com: `lock` statement; `struct` types | read in docs (`lock`, `CS1996`, `struct` rules); unverified (`CS1996` compile check, rush code) |
| Kotlin | On the JVM, `synchronized(lock)` (for non-suspending in-memory deduction) or `kotlinx.coroutines.sync.Mutex` (`mutex.withLock { ... }`) makes the deduction atomic. **Traps:** because `synchronized` is an `inline` function, the compiler catches a suspension point inside it (exact message not yet seen); `Mutex` is not reentrant, so nested `withLock` deadlocks; `val` on a mutable list only fixes the reference. | `kotlinlang.org/docs/shared-mutable-state-and-concurrency.html`; kotlinx.coroutines `Mutex` API docs | read in docs (shared mutable state guide); unverified (`Mutex` API docs, `synchronized` + suspend compile check, rush code) |

### Criterion 2: True simultaneous rush across 100 runs

| Language | What I believe | Source | Label |
|---|---|---|---|
| Go | `go f()` launches goroutines multiplexed across multiple OS threads by the runtime, and `sync.WaitGroup` waits for all workers before checking and resetting. `runtime.GOMAXPROCS(0)` reports the thread limit without changing it (default: logical CPU count); I can compare behavior at `1` vs. the default. | `go.dev/tour/concurrency/1`; `pkg.go.dev/runtime#GOMAXPROCS` | read in docs (goroutine multiplexing); unverified (`GOMAXPROCS(0)`, `WaitGroup`, 100-run code) |
| C# (.NET 7) | `Task.WhenAll` only awaits tasks that already exist; it does not schedule work onto the `ThreadPool`. **Trap:** calling an `async` method directly runs it synchronously on the calling thread until its first yielding `await`, so true parallel contention needs explicit `Task.Run(...)`. | learn.microsoft.com: Asynchronous programming | read in docs; unverified (100-run `Task.Run` / `Task.WhenAll` test) |
| Kotlin | Coroutines launched with `launch` and awaited with `joinAll()` run concurrently. **Trap:** `runBlocking { launch { ... } }` confines child coroutines to the single calling thread by default; they only interleave at suspension points and never run in parallel unless dispatched onto `Dispatchers.Default`. | `kotlinlang.org/docs/coroutines-basics.html`; `kotlinlang.org/docs/shared-mutable-state-and-concurrency.html` | read in docs (`Dispatchers.Default`, coroutine basics); unverified (`runBlocking` single-thread confinement, 100-run `joinAll()`) |

### Criterion 3: Closed outcomes, validation, and logging

| Language | What I believe | Source | Label |
|---|---|---|---|
| Go | Range check `qty < 1 \|\| qty > 4` rejects invalid quantities up front; inside the lock, `remaining == 0` vs. `remaining < qty` separates "sold out" from "not enough seats." Go has no closed sum types, so outcomes use `iota` constants plus a `Result` struct, with no compile-time exhaustiveness check. Pre-allocated `results[i]` slots log outcomes without locks. | `go.dev/doc/faq`; `go.dev/tour/moretypes/7` (`iota` exhaustiveness from my own reasoning) | read in docs (map non-atomicity, slices); unverified (outcome modeling, slot logging) |
| C# (.NET 7) | Pattern `qty is < 1 or > 4` rejects invalid quantities. C# has no built-in closed unions like Kotlin `sealed`; an `enum` can hold any integer value, so a `switch` expression over all four named values still warns (`CS8524`), and a missing case is a warning (`CS8509`), not an error. Adding `_ =>` silences both, including for a future fifth outcome. A pre-allocated `Result[]` indexed by request records outcomes. | learn.microsoft.com: `switch` expression | unverified (warning behavior and `enum` edge cases need a compiler check) |
| Kotlin | `qty !in 1..4` rejects invalid requests up front. A `sealed interface` models the four outcomes (`Confirmed`, `NotEnoughSeats`, `SoldOut`, `InvalidQuantity`) as a closed hierarchy, and `when` gives a hard compiler error if a case is missing. A pre-allocated `Array<Result?>` indexed by request logs outcomes. | `kotlinlang.org/docs/control-flow.html` (`when`, ranges) | read in docs (`when`, ranges); unverified (`sealed interface` exhaustiveness, array logging) |

### Ranking

I use one rule for all three languages: silent correctness traps count, because forgetting `Dispatchers.Default` in Kotlin or `Task.Run` in C# passes every count check while quietly breaking Rule 3.

| Criterion | 1st | 2nd | 3rd |
|---|---|---|---|
| 1. Atomic check-and-deduct | Kotlin and C# (tie) | | Go (`copylocks` excluded from default `go test`) |
| 2. True simultaneous rush | Go | Kotlin and C# (tie) | |
| 3. Closed outcomes, validation, logging | Kotlin | C# | Go |

## My choice
**Chosen language:** Kotlin

**One advantage:** On Criterion 3 (modeling closed outcomes and logging every request), Kotlin lets me represent the four required results (confirmed, not enough seats, sold out, and invalid quantity) as a `sealed interface`, so the compiler refuses to build if any handler forgets a case.

**One limitation:** On Criterion 2 (running a true simultaneous rush), `runBlocking` confines coroutines to a single thread by default, so forgetting to pass `Dispatchers.Default` silently runs requests one after another instead of in parallel.

**Why this one over the other two:** Kotlin ties C# on Criterion 1 because both prevent suspension points inside critical-section locks at compile time (`synchronized` in Kotlin and `lock` in C#), while avoiding Go's trap where a value-receiver method copies `sync.Mutex` without failing default `go test`. It also beats both C# and Go on Criterion 3 by enforcing true compile-time exhaustiveness over all four request outcomes, rather than relying on warning-suppressing catch-all arms or plain integer constants. With no hard deadline today forcing an environment shortcut, Kotlin gives the strongest compile-time guarantees across the scenario's rules.

**The strongest argument for the one I did not choose:** Go wins Criterion 2 cleanly because `go f()` spawns concurrent goroutines scheduled across multiple CPU cores by default, making it impossible to accidentally serialize a rush the way you can in Kotlin or C#.
