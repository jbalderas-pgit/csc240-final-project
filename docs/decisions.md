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
