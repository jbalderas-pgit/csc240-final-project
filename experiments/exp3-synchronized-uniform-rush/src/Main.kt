// Experiment 3 runner: synchronized rushes on Dispatchers.Default, 100 runs per case.
// Every run uses a NEW Show and checks exact outcome counts and the invariants
// (sold + remaining == capacity, remaining >= 0, seatsGranted == quantity, one outcome per request).
// Timing and winner variation are only LOGGED, never pass/fail (requirements 9 and 11).
// Exit code 1 if any check fails in any run.

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

data class Tally(
    val confirmed: Int, val notEnoughSeats: Int, val soldOut: Int, val invalidQuantity: Int,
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

// Expected values for one case, copied from docs/activity-logs/exp3-synchronized-uniform-rush.md.
data class Expected(
    val confirmed: Int, val soldOut: Int, val notEnoughSeats: Int, val invalidQuantity: Int,
    val remaining: Int, val sold: Int,
)

var totalFailures = 0

fun runCase(name: String, capacity: Int, requests: List<Request>, exp: Expected, runs: Int = 100) {
    println("=== $name ===")
    println("capacity $capacity, ${requests.size} requests, $runs runs, Dispatchers.Default + synchronized")
    var passedRuns = 0
    val durationsMs = mutableListOf<Double>()
    val winnerSets = mutableSetOf<Set<String>>()
    val threadCounts = mutableListOf<Int>()

    for (run in 1..runs) {
        val show = Show(capacity)
        val result = runBlocking { rush(show, requests, Dispatchers.Default) }
        val t = tally(result.outcomes)
        val remaining = show.remaining

        // Every confirmed request got exactly the quantity it asked for (outcomes are in request order).
        val exactQuantities = result.outcomes.zip(requests).all { (o, r) ->
            o !is PurchaseOutcome.Confirmed || o.seatsGranted == r.quantity
        }

        val checks = listOf(
            "outcomes" to (requests.size to t.outcomeCount),
            "confirmed" to (exp.confirmed to t.confirmed),
            "SoldOut" to (exp.soldOut to t.soldOut),
            "NotEnoughSeats" to (exp.notEnoughSeats to t.notEnoughSeats),
            "InvalidQuantity" to (exp.invalidQuantity to t.invalidQuantity),
            "remaining" to (exp.remaining to remaining),
            "sold" to (exp.sold to t.sold),
            "sold + remaining" to (capacity to t.sold + remaining),
            "remaining >= 0" to (true to (remaining >= 0)),
            "seatsGranted == quantity" to (true to exactQuantities),
        )
        val failed = checks.filter { (_, ev) -> ev.first != ev.second }

        val ms = result.durationNanos / 1_000_000.0
        durationsMs += ms
        winnerSets += result.outcomes.filterIsInstance<PurchaseOutcome.Confirmed>().map { it.customerId }.toSet()
        threadCounts += result.threadIds.size

        println("run %3d: %s  confirmed=%d SoldOut=%d NotEnough=%d Invalid=%d remaining=%d sold=%d  threads=%d  %.3f ms"
            .format(run, if (failed.isEmpty()) "PASS" else "FAIL", t.confirmed, t.soldOut, t.notEnoughSeats,
                t.invalidQuantity, remaining, t.sold, result.threadIds.size, ms))
        for ((label, ev) in failed) println("         FAIL $label: expected ${ev.first}, actual ${ev.second}")

        if (failed.isEmpty()) passedRuns++ else totalFailures++
    }

    val sorted = durationsMs.sorted()
    val rest = durationsMs.drop(1).sorted()
    println("SUMMARY $name: $passedRuns / $runs runs passed every check")
    println("  duration ms (all runs): min %.3f  median %.3f  max %.3f".format(sorted.first(), sorted[sorted.size / 2], sorted.last()))
    println("  duration ms run 1 (cold JVM): %.3f;  runs 2-$runs median %.3f".format(durationsMs.first(), rest[rest.size / 2]))
    println("  distinct winner sets: ${winnerSets.size} of $runs (observed, not asserted)")
    println("  threads per run: min ${threadCounts.min()}  max ${threadCounts.max()}  (pool size ${Runtime.getRuntime().availableProcessors()})")
    println()
}

fun main() {
    // Normal: capacity 100, 1,000 requests of 1 seat.
    runCase("Normal", 100, (1..1000).map { Request("C$it", 1) },
        Expected(confirmed = 100, soldOut = 900, notEnoughSeats = 0, invalidQuantity = 0, remaining = 0, sold = 100))

    // Boundary: capacity 50, 200 requests of 2 seats (50 / 2 = 25 exactly, so no NotEnoughSeats).
    runCase("Boundary", 50, (1..200).map { Request("C$it", 2) },
        Expected(confirmed = 25, soldOut = 175, notEnoughSeats = 0, invalidQuantity = 0, remaining = 0, sold = 50))

    // Invalid: capacity 50, 200 requests alternating qty 0 and qty 5 (100 of each).
    runCase("Invalid", 50, (1..200).map { Request("C$it", if (it % 2 == 1) 0 else 5) },
        Expected(confirmed = 0, soldOut = 0, notEnoughSeats = 0, invalidQuantity = 200, remaining = 50, sold = 0))

    if (totalFailures == 0) {
        println("SUMMARY: all checks passed")
    } else {
        println("SUMMARY: $totalFailures failing run(s)")
        kotlin.system.exitProcess(1)
    }
}
