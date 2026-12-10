# Experiment 1: Sequential Rules & Validation

**Question it answers:** Does the core reservation logic enforce validation (1–4), all-or-nothing deductions, and all four distinct outcomes (`Confirmed`, `NotEnoughSeats`, `SoldOut`, `InvalidQuantity`) without concurrency getting in the way?
**Requirements it covers:** 1, 3, 5, 6, 7, 8, 12 (see docs/coverage.md)

## Files
- `src/PurchaseOutcome.kt`: the sealed interface with the four outcomes. Every outcome carries `customerId`.
- `src/Show.kt`: `Show(capacity)` with `require(capacity > 0)` in `init`, and `purchase(customerId, quantity)`. Check order: invalid quantity, then sold out, then not enough seats, then confirm (decided from scenario rows F, E, C).
- `src/Main.kt`: test runner. Runs every case below, prints PASS/FAIL with expected vs. actual, and exits with code 1 if any check fails.

## How to run
Kotlin 2.5.0 (`kotlinc`) and a JDK. From this folder (`experiments/exp1-sequential-rules/`):

```bash
kotlinc src/*.kt -include-runtime -d out/exp1.jar
java -jar out/exp1.jar
```

Last line on success: `SUMMARY: 20 passed, 0 failed`. `out/` is build output and is ignored by `.gitignore`.

## Results
Run on Dec 10 (Kotlin 2.5.0). Each check compares the whole outcome object (type, `customerId`, `seatsGranted`/`requested`) and `remaining` after the request. Expected values come from `docs/activity-logs/exp1-sequential-rules.md`, written before the code existed.

| Case | Input | Expected | Actual | Match? |
|---|---|---|---|---|
| A–G row A | cap 10, A qty 4 | `Confirmed(A, 4)`, remaining 6 | `Confirmed(A, 4)`, remaining 6 | Yes |
| A–G row B | B qty 4 | `Confirmed(B, 4)`, remaining 2 | `Confirmed(B, 4)`, remaining 2 | Yes |
| A–G row C | C qty 3 | `NotEnoughSeats(C, 3)`, remaining 2 | `NotEnoughSeats(C, 3)`, remaining 2 | Yes |
| A–G row D | D qty 2 | `Confirmed(D, 2)`, remaining 0 | `Confirmed(D, 2)`, remaining 0 | Yes |
| A–G row E | E qty 1 | `SoldOut(E)`, remaining 0 | `SoldOut(E)`, remaining 0 | Yes |
| A–G row F | F qty 0 | `InvalidQuantity(F, 0)`, remaining 0 | `InvalidQuantity(F, 0)`, remaining 0 | Yes |
| A–G row G | G qty 5 | `InvalidQuantity(G, 5)`, remaining 0 | `InvalidQuantity(G, 5)`, remaining 0 | Yes |
| Min valid capacity | cap 1, B1 qty 1 | `Confirmed(B1, 1)`, remaining 0 | `Confirmed(B1, 1)`, remaining 0 | Yes |
| Min valid quantity | cap 5, B2 qty 1 | `Confirmed(B2, 1)`, remaining 4 | `Confirmed(B2, 1)`, remaining 4 | Yes |
| Max valid quantity | cap 5, B3 qty 4 | `Confirmed(B3, 4)`, remaining 1 | `Confirmed(B3, 4)`, remaining 1 | Yes |
| Exact remaining sellout | cap 4, B4 qty 4 | `Confirmed(B4, 4)`, remaining 0 | `Confirmed(B4, 4)`, remaining 0 | Yes |
| Near-miss, req 1 | cap 2, B5 qty 3 | `NotEnoughSeats(B5, 3)`, remaining 2 | `NotEnoughSeats(B5, 3)`, remaining 2 | Yes |
| Near-miss, req 2 | B6 qty 2 | `Confirmed(B6, 2)`, remaining 0 | `Confirmed(B6, 2)`, remaining 0 | Yes |
| Valid at 0 remaining, req 1 | cap 1, B7 qty 1 | `Confirmed(B7, 1)`, remaining 0 | `Confirmed(B7, 1)`, remaining 0 | Yes |
| Valid at 0 remaining, req 2 | B8 qty 1 | `SoldOut(B8)`, remaining 0 | `SoldOut(B8)`, remaining 0 | Yes |
| Quantity 0 | cap 5, I1 qty 0 | `InvalidQuantity(I1, 0)`, remaining 5 | `InvalidQuantity(I1, 0)`, remaining 5 | Yes |
| Negative quantity | cap 5, I2 qty -1 | `InvalidQuantity(I2, -1)`, remaining 5 | `InvalidQuantity(I2, -1)`, remaining 5 | Yes |
| Quantity 5 | cap 10, I3 qty 5 | `InvalidQuantity(I3, 5)`, remaining 10 | `InvalidQuantity(I3, 5)`, remaining 10 | Yes |
| Zero capacity | `Show(0)` | throws `IllegalArgumentException` | `IllegalArgumentException` ("Capacity must be a positive whole number, got 0") | Yes |
| Negative capacity | `Show(-5)` | throws `IllegalArgumentException` | `IllegalArgumentException` ("... got -5") | Yes |

**Summary: 20 passed, 0 failed.**

Note: the activity log lists the outcome type for rejected rows but not their fields. The `requested` and `customerId` values in the Expected column follow the outcome design in the activity log (each outcome carries its customer's ID; `requested` is the quantity asked for).

## Language behavior observed
- `require(condition) { message }` throws `IllegalArgumentException` when the condition is false (seen in the zero and negative capacity runs). Source: https://kotlinlang.org/api/core/kotlin-stdlib/kotlin/require.html
- `==` on data classes compares field values, so one comparison checks the outcome type and every field. Source: https://kotlinlang.org/docs/data-classes.html
- `describe()` in `Main.kt` uses a `when` over the sealed interface with no `else` branch, and it compiles. Source: https://kotlinlang.org/docs/sealed-classes.html

## Mutation checks (breaking the code on purpose)
Run Dec 10 on copies of `src/` in a scratch folder. The files in `src/` were not changed. Predictions were written before running.

| Mutation | Predicted | Actual | Match? |
|---|---|---|---|
| Swap the `SoldOut` and `NotEnoughSeats` checks in `Show.kt` | 2 fail (row E, B8 both return `NotEnoughSeats`), 18 pass | `SUMMARY: 18 passed, 2 failed`, exit code 1. Failures: E and B8, each `NotEnoughSeats(…, requested=1), remaining=0` instead of `SoldOut` | Yes |
| Delete the `SoldOut` branch from `describe()` in `Main.kt` | Compile fails with a non-exhaustive `when` error | `kotlinc` exit code 1: `Main.kt:31:50: error: 'when' expression must be exhaustive. Add the 'is SoldOut' branch or an 'else' branch.` | Yes |

The first check shows the runner catches a wrong check order. The second shows Criterion 3 (`docs/comparison.md`) with a real compiler error, not just the docs.

## Unresolved errors and what remains untested
- No unresolved errors.
- The other wrong check order (`InvalidQuantity` after the seat checks) was not tried as a mutation.
- No concurrency here by design. Requirements 2, 4, 9, 10, 11, 13–16 belong to Exp 2–4.
- Blank customer ID is out of scope (see `docs/decisions.md`) and is not tested.
