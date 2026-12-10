// Experiment 2 runner: unsynchronized rushes. Builds the request lists, runs each
// case, counts the outcomes, and prints expected vs. actual.
// Case 1: plain runBlocking (the "silent serialization" trap).
// Case 2: Dispatchers.Default, repeated runs (does the race actually show up?).
// Case 3: invalid requests mixed into the race (validation must stay exact).

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlin.coroutines.EmptyCoroutineContext

// Totals for one rush, computed only from the returned outcomes.
data class Tally(
    val confirmed: Int,
    val notEnoughSeats: Int,
    val soldOut: Int,
    val invalidQuantity: Int,
    val sold: Int,          // sum of seatsGranted over Confirmed outcomes
    val outcomeCount: Int,
)

fun tally(outcomes: List<PurchaseOutcome>): Tally = Tally(
    confirmed = outcomes.count { it is PurchaseOutcome.Confirmed },
    notEnoughSeats = outcomes.count { it is PurchaseOutcome.NotEnoughSeats },
    soldOut = outcomes.count { it is PurchaseOutcome.SoldOut },
    invalidQuantity = outcomes.count { it is PurchaseOutcome.InvalidQuantity },
    sold = outcomes.filterIsInstance<PurchaseOutcome.Confirmed>().sumOf { it.seatsGranted },
    outcomeCount = outcomes.size,
)

var failures = 0

fun check(label: String, expected: Any, actual: Any) {
    val ok = expected == actual
    if (!ok) failures++
    println("  ${if (ok) "PASS" else "FAIL"}  $label: expected $expected, actual $actual")
}

fun main() {
    // ---- Case 1: plain runBlocking, no dispatcher (trap baseline) ----
    println("Case 1: runBlocking only, capacity 100, 1,000 x 1 seat, no lock")
    val show = Show(100)
    val requests = (1..1000).map { Request("C$it", 1) }

    // No dispatcher given: the coroutines inherit runBlocking's single-thread event loop.
    val result = runBlocking { rush(show, requests, EmptyCoroutineContext) }
    val t = tally(result.outcomes)

    check("outcomes", 1000, t.outcomeCount)
    check("confirmed", 100, t.confirmed)
    check("SoldOut", 900, t.soldOut)
    check("NotEnoughSeats", 0, t.notEnoughSeats)
    check("InvalidQuantity", 0, t.invalidQuantity)
    check("remaining", 0, show.remaining)
    check("sold + remaining", 100, t.sold + show.remaining)
    check("distinct thread IDs", 1, result.threadIds.size)

    // ---- Case 2: Dispatchers.Default, no lock (contention baseline), repeated ----
    // A broken run is EXPECTED here. The check passes if the race shows up in at least
    // one run, which proves the harness really runs requests in parallel.
    val runs = 20
    println()
    println("Case 2: Dispatchers.Default, capacity 100, 1,000 x 1 seat, no lock, $runs runs")
    println("  availableProcessors = ${Runtime.getRuntime().availableProcessors()}")
    var brokenRuns = 0
    val threadCounts = mutableListOf<Int>()
    for (run in 1..runs) {
        val s = Show(100)
        val r = runBlocking { rush(s, requests, Dispatchers.Default) }
        val c = tally(r.outcomes)
        val broken = c.confirmed > 100 || s.remaining < 0 || c.sold + s.remaining != 100
        if (broken) brokenRuns++
        threadCounts += r.threadIds.size
        println(
            "  run %2d: confirmed=%d SoldOut=%d NotEnough=%d remaining=%d sold+remaining=%d threads=%d %s".format(
                run, c.confirmed, c.soldOut, c.notEnoughSeats, s.remaining,
                c.sold + s.remaining, r.threadIds.size, if (broken) "<-- RACE" else "clean"
            )
        )
    }
    println("  broken runs: $brokenRuns of $runs; threads per run: min ${threadCounts.min()}, max ${threadCounts.max()}")
    check("race observed in at least 1 of $runs runs", true, brokenRuns > 0)
    check("more than 1 thread in every run", true, threadCounts.all { it > 1 })

    // ---- Case 3: valid and invalid requests mixed, Dispatchers.Default, no lock ----
    // Requests alternate: valid (qty 1), invalid (qty 0), valid, invalid (qty 5), ...
    // Pass/fail (from the activity log): InvalidQuantity == 500 and 1,000 outcomes, every run.
    // Everything else (confirmed, SoldOut, remaining) is only observed and printed.
    val mixed = (1..1000).map { i ->
        when {
            i % 2 == 1 -> Request("V$i", 1)   // valid
            i % 4 == 0 -> Request("I$i", 5)   // invalid: too many
            else -> Request("I$i", 0)         // invalid: zero
        }
    }
    println()
    println("Case 3: Dispatchers.Default, capacity 100, 500 valid (qty 1) + 500 invalid (qty 0 or 5), no lock, $runs runs")
    var invalidOk = 0
    var countOk = 0
    for (run in 1..runs) {
        val s = Show(100)
        val r = runBlocking { rush(s, mixed, Dispatchers.Default) }
        val c = tally(r.outcomes)
        if (c.invalidQuantity == 500) invalidOk++
        if (c.outcomeCount == 1000) countOk++
        println(
            "  run %2d: Invalid=%d outcomes=%d | observed: confirmed=%d SoldOut=%d NotEnough=%d remaining=%d sold+remaining=%d threads=%d".format(
                run, c.invalidQuantity, c.outcomeCount, c.confirmed, c.soldOut, c.notEnoughSeats,
                s.remaining, c.sold + s.remaining, r.threadIds.size
            )
        )
    }
    check("InvalidQuantity == 500 in every run", runs, invalidOk)
    check("outcomes == 1000 in every run", runs, countOk)

    println()
    println("SUMMARY: ${if (failures == 0) "all checks passed" else "$failures check(s) failed"}")
    if (failures > 0) kotlin.system.exitProcess(1)
}
