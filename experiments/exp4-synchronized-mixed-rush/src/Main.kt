// Experiment 4 runner: synchronized rushes with MIXED quantities, 100 runs per case.
// Show.kt, Rush.kt and PurchaseOutcome.kt are unchanged copies from Exp 3.
// Mixed quantities mean the exact winner count changes from run to run, so instead of exact
// counts every run checks the INVARIANTS: one outcome per request, sold + remaining == capacity,
// remaining >= 0, seatsGranted == quantity for every Confirmed, and the expected InvalidQuantity count.
// Remaining, NotEnoughSeats, timing and winner sets are only LOGGED, never pass/fail.
// Exit code 1 if any check fails in any run.

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlin.random.Random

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

var totalFailures = 0
var firstCaseInProcess = true   // only the first case's run 1 starts on a cold JVM

// makeRequests(seed) builds the request list for one run. Same seed -> same list.
fun runCase(
    name: String,
    capacity: Int,
    expectedInvalid: Int,
    expectedQuantities: Set<Int>,   // every one of these must appear in the generated list (checks the generator)
    runs: Int = 100,
    makeRequests: (seed: Int) -> List<Request>,
) {
    println("=== $name ===")
    println("capacity $capacity, $runs runs, Dispatchers.Default + synchronized, requests from Random(runIndex)")
    var passedRuns = 0
    val durationsMs = mutableListOf<Double>()
    val winnerSets = mutableSetOf<Set<String>>()
    val threadCounts = mutableListOf<Int>()
    val remainings = mutableListOf<Int>()
    val notEnoughCounts = mutableListOf<Int>()

    for (run in 1..runs) {
        val requests = makeRequests(run)
        val show = Show(capacity)
        val result = runBlocking { rush(show, requests, Dispatchers.Default) }
        val t = tally(result.outcomes)
        val remaining = show.remaining

        // Every confirmed request got exactly the quantity it asked for (outcomes are in request order).
        val exactQuantities = result.outcomes.zip(requests).all { (o, r) ->
            o !is PurchaseOutcome.Confirmed || o.seatsGranted == r.quantity
        }

        // Added Dec 10 (beyond the activity-log table): each request is InvalidQuantity exactly when its
        // quantity is outside 1..4. A count alone (InvalidQuantity == 100) could hide rejecting the wrong requests.
        val invalidMatchesQuantity = result.outcomes.zip(requests).all { (o, r) ->
            (o is PurchaseOutcome.InvalidQuantity) == (r.quantity !in 1..4)
        }

        val checks = listOf(
            "quantities in input" to (expectedQuantities to requests.map { it.quantity }.toSet()),
            "outcomes" to (requests.size to t.outcomeCount),
            "InvalidQuantity" to (expectedInvalid to t.invalidQuantity),
            "sold + remaining" to (capacity to t.sold + remaining),
            "remaining >= 0" to (true to (remaining >= 0)),
            "seatsGranted == quantity" to (true to exactQuantities),
            "InvalidQuantity iff qty outside 1..4" to (true to invalidMatchesQuantity),
        )
        val failed = checks.filter { (_, ev) -> ev.first != ev.second }

        val ms = result.durationNanos / 1_000_000.0
        durationsMs += ms
        winnerSets += result.outcomes.filterIsInstance<PurchaseOutcome.Confirmed>().map { it.customerId }.toSet()
        threadCounts += result.threadIds.size
        remainings += remaining
        notEnoughCounts += t.notEnoughSeats

        println("run %3d seed %3d: %s  requests=%d confirmed=%d SoldOut=%d NotEnough=%d Invalid=%d remaining=%d sold=%d  threads=%d  %.3f ms"
            .format(run, run, if (failed.isEmpty()) "PASS" else "FAIL", requests.size, t.confirmed, t.soldOut,
                t.notEnoughSeats, t.invalidQuantity, remaining, t.sold, result.threadIds.size, ms))
        for ((label, ev) in failed) println("         FAIL $label: expected ${ev.first}, actual ${ev.second}")

        if (failed.isEmpty()) passedRuns++ else totalFailures++
    }

    val sorted = durationsMs.sorted()
    val rest = durationsMs.drop(1).sorted()
    println("SUMMARY $name: $passedRuns / $runs runs passed every check")
    println("  duration ms (all runs): min %.3f  median %.3f  max %.3f".format(sorted.first(), sorted[sorted.size / 2], sorted.last()))
    val run1Label = if (firstCaseInProcess) "run 1 (cold JVM)" else "run 1 (JVM already warm from earlier cases)"
    firstCaseInProcess = false
    println("  duration ms $run1Label: %.3f;  runs 2-$runs median %.3f".format(durationsMs.first(), rest[rest.size / 2]))
    println("  remaining at end (value -> runs): ${remainings.groupingBy { it }.eachCount().toSortedMap()}")
    println("  NotEnoughSeats per run (count -> runs): ${notEnoughCounts.groupingBy { it }.eachCount().toSortedMap()}")
    println("  distinct winner sets: ${winnerSets.size} of $runs (observed, not asserted)")
    println("  threads per run: min ${threadCounts.min()}  max ${threadCounts.max()}  (pool size ${Runtime.getRuntime().availableProcessors()})")
    println()
}

fun main() {
    // Normal: capacity 100, 500 requests, each quantity 1..4 from Random(seed).
    // nextInt(from, until): `until` is EXCLUSIVE, so nextInt(1, 5) gives 1, 2, 3 or 4.
    runCase("Normal", capacity = 100, expectedInvalid = 0, expectedQuantities = setOf(1, 2, 3, 4)) { seed ->
        val rng = Random(seed)
        (1..500).map { Request("C$it", rng.nextInt(1, 5)) }
    }

    // Boundary: capacity 5, 50 requests, each quantity 1..3 from Random(seed). nextInt(1, 4) -> 1, 2 or 3.
    runCase("Boundary", capacity = 5, expectedInvalid = 0, expectedQuantities = setOf(1, 2, 3)) { seed ->
        val rng = Random(seed)
        (1..50).map { Request("C$it", rng.nextInt(1, 4)) }
    }

    // Invalid: capacity 100, 400 valid (1..4) + 50 x qty 0 + 50 x qty 5, shuffled with the SAME Random(seed),
    // so invalid requests land inside the sellout window, not only after it. Customer IDs are given
    // AFTER the shuffle, so C1..C500 follow list order and say nothing about which ones are invalid.
    runCase("Invalid", capacity = 100, expectedInvalid = 100, expectedQuantities = setOf(0, 1, 2, 3, 4, 5)) { seed ->
        val rng = Random(seed)
        val quantities = List(400) { rng.nextInt(1, 5) } + List(50) { 0 } + List(50) { 5 }
        quantities.shuffled(rng).mapIndexed { i, q -> Request("C${i + 1}", q) }
    }

    if (totalFailures == 0) {
        println("SUMMARY: all checks passed")
    } else {
        println("SUMMARY: $totalFailures failing run(s)")
        kotlin.system.exitProcess(1)
    }
}
