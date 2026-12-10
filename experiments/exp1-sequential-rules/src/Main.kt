// Experiment 1 test runner. Runs every case from docs/activity-logs/exp1-sequential-rules.md
// one request at a time (no concurrency). Each request's expected outcome and expected
// remaining seats were written by the student BEFORE this code existed.
// Prints PASS/FAIL per request, a summary, and exits with code 1 if anything failed.

import kotlin.system.exitProcess

// One request inside a case, with what the student expects afterward.
data class Step(
    val customerId: String,
    val quantity: Int,
    val expected: PurchaseOutcome,
    val expectedRemaining: Int,
)

// One test case: a fresh show with this capacity, then these requests in order.
data class Case(val name: String, val capacity: Int, val steps: List<Step>)

var passed = 0
var failed = 0

fun report(ok: Boolean, label: String, expected: String, actual: String) {
    if (ok) passed++ else failed++
    println("  ${if (ok) "PASS" else "FAIL"}  $label")
    println("        expected: $expected")
    println("        actual:   $actual")
}

// A plain-English label for an outcome. This `when` has NO else branch: because
// PurchaseOutcome is sealed, the compiler refuses to build if one of the four is missing.
fun describe(outcome: PurchaseOutcome): String = when (outcome) {
    is PurchaseOutcome.Confirmed -> "Confirmed ${outcome.seatsGranted} seat(s)"
    is PurchaseOutcome.NotEnoughSeats -> "Rejected: not enough seats"
    is PurchaseOutcome.SoldOut -> "Rejected: sold out"
    is PurchaseOutcome.InvalidQuantity -> "Rejected: invalid quantity"
}

fun runCase(case: Case) {
    println("== ${case.name} (capacity ${case.capacity})")
    val show = Show(case.capacity)
    for (step in case.steps) {
        val actual = show.purchase(step.customerId, step.quantity)
        // Data classes compare by their field values, so this checks the outcome type
        // AND customerId AND seatsGranted/requested all at once.
        val ok = actual == step.expected && show.remaining == step.expectedRemaining
        report(
            ok,
            "${step.customerId} qty=${step.quantity} -> ${describe(actual)}",
            "${step.expected}, remaining=${step.expectedRemaining}",
            "$actual, remaining=${show.remaining}",
        )
    }
}

// Invalid capacity: creating the show itself should throw IllegalArgumentException.
fun runCapacityCase(name: String, capacity: Int) {
    println("== $name (capacity $capacity)")
    val actual = try {
        Show(capacity)
        "no exception (show was created)"
    } catch (e: IllegalArgumentException) {
        "IllegalArgumentException: ${e.message}"
    }
    report(actual.startsWith("IllegalArgumentException"), "Show($capacity)", "throws IllegalArgumentException", actual)
}

fun main() {
    // Shorter names for the four outcomes, so the case table stays readable.
    fun ok(id: String, n: Int) = PurchaseOutcome.Confirmed(id, n)
    fun notEnough(id: String, n: Int) = PurchaseOutcome.NotEnoughSeats(id, n)
    fun soldOut(id: String) = PurchaseOutcome.SoldOut(id)
    fun invalid(id: String, n: Int) = PurchaseOutcome.InvalidQuantity(id, n)

    val cases = listOf(
        Case("Normal: scenario A-G table", 10, listOf(
            Step("A", 4, ok("A", 4), 6),
            Step("B", 4, ok("B", 4), 2),
            Step("C", 3, notEnough("C", 3), 2),
            Step("D", 2, ok("D", 2), 0),
            Step("E", 1, soldOut("E"), 0),
            Step("F", 0, invalid("F", 0), 0),
            Step("G", 5, invalid("G", 5), 0),
        )),
        Case("Boundary: minimum valid capacity", 1, listOf(Step("B1", 1, ok("B1", 1), 0))),
        Case("Boundary: minimum valid quantity", 5, listOf(Step("B2", 1, ok("B2", 1), 4))),
        Case("Boundary: maximum valid quantity", 5, listOf(Step("B3", 4, ok("B3", 4), 1))),
        Case("Boundary: exact remaining sellout", 4, listOf(Step("B4", 4, ok("B4", 4), 0))),
        Case("Near-miss by 1 seat, then recovery", 2, listOf(
            Step("B5", 3, notEnough("B5", 3), 2),
            Step("B6", 2, ok("B6", 2), 0),
        )),
        Case("Boundary: valid request at 0 remaining", 1, listOf(
            Step("B7", 1, ok("B7", 1), 0),
            Step("B8", 1, soldOut("B8"), 0),
        )),
        Case("Invalid: quantity below range (0)", 5, listOf(Step("I1", 0, invalid("I1", 0), 5))),
        Case("Invalid: negative quantity", 5, listOf(Step("I2", -1, invalid("I2", -1), 5))),
        Case("Invalid: quantity above range (5)", 10, listOf(Step("I3", 5, invalid("I3", 5), 10))),
    )

    cases.forEach(::runCase)
    runCapacityCase("Invalid: zero capacity", 0)
    runCapacityCase("Invalid: negative capacity", -5)

    println()
    println("SUMMARY: $passed passed, $failed failed")
    if (failed > 0) exitProcess(1)
}
