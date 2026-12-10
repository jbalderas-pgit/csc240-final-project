# Decisions

Record decisions someone might ask "why?" about (scope, language choice, what to test). Skip small ones.

## Scenario: 3. Ticket Sales Under Load (Dec 1)
- **Decision:** Ticket Sales Under Load.
- **Why:** It sounds similar to real-world issues I've heard about in industry, such as race conditions and concurrency. I think the hardest part will be handling race conditions. My TypeScript/React and REST API experience makes it an interesting step up in difficulty.
- **Other options I considered:** The other four scenarios (Registration Intake, Task Planner, Invoice and Bill Split, Order Lifecycle).

## TODO: three candidate languages (Go, C#, Kotlin)
- **Decision:** Go, C# (.NET), Kotlin. I have never used any of them; Kotlin is closest because it is based on Java.
- **Why:** TODO (what I expect each to be good or bad at for this scenario)
- **Other options I considered:** TODO

## Language choice: Kotlin (Dec 8)
- **Decision:** Kotlin.
- **Why:** Kotlin ties C# on Criterion 1 (atomic check-and-deduct: `synchronized` and `lock` both block suspension points inside the critical section at compile time) and beats both C# and Go on Criterion 3 (a `sealed interface` plus `when` gives a hard compile error if any of the four outcomes is unhandled). Go wins Criterion 2 (no way to accidentally serialize a rush), but Kotlin's trap there (`runBlocking` without `Dispatchers.Default`) is one I can test for. Speed, familiarity, and setup cost were kept out of the criteria on purpose (see `docs/comparison.md`).
- **Other options I considered:** C# was my first choice because the .NET SDK was already installed and the `results` date was today. I revised it when comparing `lock` with `synchronized` showed C# had no criterion where it beat Kotlin, and the dates turned out to be pacing guides, not hard deadlines. Go was the runner-up on Criterion 2.

## Capacity 0 or negative throws at construction (Dec 9)
- **Decision:** Creating a show with capacity 0 or less throws `IllegalArgumentException` (Kotlin's `require(capacity > 0)` in the class's `init` block). It does not return a request outcome.
- **Why:** The scenario says capacity must be a positive whole number but not what happens otherwise. An invalid purchase quantity is a normal runtime outcome (`InvalidQuantity`), whereas a non-positive capacity means the show itself cannot exist in a valid state.
- **Other options I considered:** Not recorded. (Rejection order is not a decision: row F of the scenario table already shows `InvalidQuantity` wins over `SoldOut`.)

## Blank customer ID is out of scope (Dec 9)
- **Decision:** Accept any String as the customer ID, including `""`. It is treated as an opaque label.
- **Why:** Scenario 3 defines only four request outcomes and gives validation rules only for `quantity` (1–4). Adding a fifth outcome would deviate from the scenario, and throwing an exception on a blank ID adds behavior the client never asked for.
- **Other options I considered:** Rejecting it with a new outcome, or throwing an exception.

## Coroutines instead of plain JVM threads (Dec 9)
- **Decision:** Use `kotlinx.coroutines` for the rushes, with a fallback to JVM threads if it can't be set up in 15 minutes.
- **Why:** With threads only, two of my three reasons for choosing Kotlin (Criterion 1: suspension points blocked inside `synchronized`; Criterion 2: the `runBlocking` trap) would go untested, which weakens the comparison against Go and C#.
- **Other options I considered:** JVM threads only (`ExecutorService` + `CountDownLatch` + `synchronized`). No extra library, but it mostly tests the JVM, not Kotlin.
