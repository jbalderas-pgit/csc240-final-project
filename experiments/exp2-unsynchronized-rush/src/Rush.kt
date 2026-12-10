// The rush harness: fires many purchase requests at one Show "at the same time".
// Each request is its own coroutine. All of them wait at a starting gate
// (a CompletableDeferred) until every coroutine exists, then the gate opens at once.
// Each coroutine RETURNS its own outcome and thread ID; nothing here writes to a
// shared counter, so any broken total must come from Show.purchase itself.

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlin.coroutines.CoroutineContext

data class Request(val customerId: String, val quantity: Int)

data class RushResult(
    val outcomes: List<PurchaseOutcome>,
    val threadIds: Set<Long>,   // distinct threads that ran a purchase
)

// `context` decides WHERE the coroutines run:
//   EmptyCoroutineContext -> inherit the caller's context (inside plain runBlocking: one thread)
//   Dispatchers.Default   -> a pool of worker threads (real parallelism)
suspend fun rush(show: Show, requests: List<Request>, context: CoroutineContext): RushResult =
    coroutineScope {
        val gate = CompletableDeferred<Unit>()

        val jobs = requests.map { request ->
            async(context) {
                gate.await()   // suspend here until every request is ready
                val outcome = show.purchase(request.customerId, request.quantity)
                outcome to Thread.currentThread().threadId()
            }
        }

        gate.complete(Unit)        // open the gate: all requests go
        val results = jobs.awaitAll()

        RushResult(
            outcomes = results.map { it.first },
            threadIds = results.map { it.second }.toSet(),
        )
    }
