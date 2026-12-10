# Kotlin Activity Log 1: Sequential Rules & Validation

**Date:** Dec 9

## NOTES
Use whatever helps: commands, code, errors, screenshots, links, observations, questions, diagrams, "this was weird," or things you want to remember.

Sources checked so far: [`kotlin.concurrent.withLock`](https://kotlinlang.org/api/core/kotlin-stdlib/kotlin.concurrent/with-lock.html), [`kotlin.synchronized`](https://kotlinlang.org/api/core/kotlin-stdlib/kotlin/synchronized.html).

Dropped the "quantity 5 at 0 remaining" case: Row G already covers it.

Outcome design: `val customerId: String` goes on the `sealed interface PurchaseOutcome`, so every outcome (not just `Confirmed`) must carry it. This covers Requirement 3: every entry in the outcome list identifies the customer and the exact result.

```kotlin
sealed interface PurchaseOutcome {
    val customerId: String

    data class Confirmed(override val customerId: String, val seatsGranted: Int) : PurchaseOutcome
    data class NotEnoughSeats(override val customerId: String, val requested: Int) : PurchaseOutcome
    data class SoldOut(override val customerId: String) : PurchaseOutcome
    data class InvalidQuantity(override val customerId: String, val requested: Int) : PurchaseOutcome
}
```

Blank customer ID: out of scope (see `docs/decisions.md`).

### Plan (due Thu Dec 3)
- Question this experiment answers: Does the core reservation logic enforce validation (1–4), all-or-nothing deductions, and all four distinct outcomes (`Confirmed`, `NotEnoughSeats`, `SoldOut`, `InvalidQuantity`) without concurrency getting in the way?
- What I will implement: Running the exact A–G table against capacity 10 gives a deterministic baseline. It verifies capacity validation and Kotlin's closed outcome modeling (`sealed interface` + exhaustive `when`) before introducing threads. `Confirmed` records `customerId` and `seatsGranted`. Capacity 0 or less throws `IllegalArgumentException` via `require(capacity > 0)` in `init` (see `docs/decisions.md`).
- Requirements it covers (see docs/coverage.md): 1, 3, 5, 6, 7, 8, 12
- Test cases, with expected results written BEFORE running:

| Case type | Input | Expected |
|---|---|---|
| Normal: scenario A–G table | Capacity 10; run rows A through G in exact scenario order | Every row matches the scenario table's outcome, exact `seatsGranted` (for confirmed rows), and remaining count (including Row C `NotEnoughSeats`, Row D leaving 0, Row E `SoldOut`, and Row F `InvalidQuantity`) |
| Boundary: minimum valid capacity | Capacity 1; request ("B1", qty = 1) | `Confirmed(customerId = "B1", seatsGranted = 1)`, remaining = 0 |
| Boundary: minimum valid quantity | Capacity 5; request ("B2", qty = 1) | `Confirmed(customerId = "B2", seatsGranted = 1)`, remaining = 4 |
| Boundary: maximum valid quantity | Capacity 5; request ("B3", qty = 4) | `Confirmed(customerId = "B3", seatsGranted = 4)`, remaining = 1 |
| Boundary: exact remaining sellout | Capacity 4; request ("B4", qty = 4) | `Confirmed(customerId = "B4", seatsGranted = 4)`, remaining = 0 |
| Near-miss by 1 seat, then recovery (Rule 8 standalone check) | Capacity 2; req 1: ("B5", qty = 3), req 2: ("B6", qty = 2) | Req 1: `NotEnoughSeats`, remaining = 2; Req 2: `Confirmed(seatsGranted = 2)`, remaining = 0 |
| Boundary: valid request at 0 remaining | Capacity 1; req 1: ("B7", qty = 1), req 2: ("B8", qty = 1) | Req 1: `Confirmed(seatsGranted = 1)`, remaining = 0; Req 2: `SoldOut`, remaining = 0 |
| Invalid: zero capacity | Create show with capacity = 0 | Throws `IllegalArgumentException` |
| Invalid: negative capacity | Create show with capacity = -5 | Throws `IllegalArgumentException` |
| Invalid: quantity below range (0) | Capacity 5; request ("I1", qty = 0) | `InvalidQuantity`, remaining = 5 |
| Invalid: negative quantity | Capacity 5; request ("I2", qty = -1) | `InvalidQuantity`, remaining = 5 |
| Invalid: quantity above range (5) | Capacity 10; request ("I3", qty = 5) | `InvalidQuantity`, remaining = 10 |

### Results (due Tue Dec 8)
- Code location and how to run: `experiments/exp1-sequential-rules/` (commands and full expected-vs-actual table in its `README.md`)
- Actual results next to expected:

All 20 automated checks passed (`20 passed, 0 failed`, exit code `0`):

* Normal (A–G table, capacity 10): All 7 rows matched the scenario's expected outcomes, `seatsGranted` values, and `remaining` counts.
* Boundary & near-miss (8 requests): Minimum/maximum valid quantities (`1` and `4`), exact sellout, Rule 8 near-miss recovery (`3` rejected at `2` remaining, then `2` confirmed), and valid request at `0` remaining (`SoldOut`) all matched.
* Invalid (5 checks): Capacities `0` and `-5` threw `IllegalArgumentException` at construction; quantities `0`, `-1`, and `5` returned `InvalidQuantity` without changing `remaining`.

Mutation & compiler checks (run on scratchpad copy):

* Check-order swap (`SoldOut` / `NotEnoughSeats`): Failed exactly 2 checks (`E` and `B8`; `18 passed, 2 failed`, exit code `1`), both returning `NotEnoughSeats` instead of `SoldOut`. Confirms the test suite catches check-order regressions.
* Exhaustive `when` (Criterion 3): Removing `SoldOut` from `describe()` failed compilation (`kotlinc` exit code `1`) with:
`Main.kt:31:50: error: 'when' expression must be exhaustive. Add the 'is SoldOut' branch or an 'else' branch.`
* Remaining gap: Moving `InvalidQuantity` after the seat checks has not been mutation-tested yet (Rows F and G would be expected to fail).

- Errors, sources, surprises:

Note for Exp 3: `private set` prevents external writes to `remaining`, but does not synchronize reads—verify in Exp 3 that `show.remaining` is only read after all coroutines complete (or under the same lock).

## DEBRIEF
1. **What actually happened?** All 20/20 sequential baseline checks passed (exit code 0) across Normal (A–G, capacity 10), Boundary/near-miss (8 checks), and Invalid (2 invalid capacities throwing `IllegalArgumentException` and 3 invalid quantities returning `InvalidQuantity`). In a scratchpad copy, swapping `SoldOut` and `NotEnoughSeats` broke exactly 2 checks (E and B8, exit 1), and deleting the `is SoldOut` branch from `describe()` failed compilation (`kotlinc` exit 1).
2. **What did you learn?** Encoding outcomes as a `sealed` hierarchy turns missing business states into compile-time errors rather than runtime surprises, and check ordering (`InvalidQuantity` -> `SoldOut` -> `NotEnoughSeats`) must be verified with targeted boundary cases (E, B8) so 0 remaining seats never reports `NotEnoughSeats`.
3. **What would you tell another developer so they do not have to rediscover this?** Model domain outcomes as a `sealed` interface/class without an `else` branch in `when`, and test exact boundary transitions (`remaining == 0` vs. `0 < remaining < quantity`) before adding any concurrency.
4. **What should you try next?** Run the remaining Exp 1 mutation check—moving `quantity !in 1..4` after the `SoldOut` and `NotEnoughSeats` checks—to confirm the baseline suite catches misordered input validation too, then move to concurrent rushes in Exp 2.
