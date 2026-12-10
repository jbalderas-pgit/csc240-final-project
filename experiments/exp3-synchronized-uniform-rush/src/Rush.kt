// The rush harness (Exp 2's harness plus timing). One coroutine per request, all held at a
// CompletableDeferred starting gate, then released together on Dispatchers.Default.
// Each coroutine RETURNS its own outcome and thread ID; nothing here writes to a shared
// counter, so any broken total would have to come from Show.purchase itself.
// Duration = from just before the gate opens until awaitAll() returns (coroutine creation
// is NOT included). Measured with System.nanoTime(), a monotonic clock for elapsed time.

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlin.coroutines.CoroutineContext

data class Request(val customerId: String, val quantity: Int)

data class RushResult(
    val outcomes: List<PurchaseOutcome>,   // same order as `requests` (awaitAll keeps order)
    val threadIds: Set<Long>,              // distinct threads that ran a purchase
    val durationNanos: Long,
)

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

        val start = System.nanoTime()
        gate.complete(Unit)        // open the gate: all requests go
        val results = jobs.awaitAll()
        val duration = System.nanoTime() - start

        RushResult(
            outcomes = results.map { it.first },
            threadIds = results.map { it.second }.toSet(),
            durationNanos = duration,
        )
    }
