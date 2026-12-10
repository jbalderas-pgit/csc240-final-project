// EXPERIMENT 3 version of Show: the same rules as Exp 1 and Exp 2, plus a lock.
// The quantity check stays OUTSIDE the lock: it reads only the call's own `quantity`.
// The whole check-then-act on `remaining` (sold out? enough? deduct) is INSIDE
// synchronized(lock), so only one thread at a time can read, decide, and write.
// That removes the lost update Exp 2 showed (two threads reading the same `remaining`).
// Check order (from scenario rows F, E, C): invalid quantity -> sold out -> not enough seats -> confirm.

class Show(val capacity: Int) {

    init {
        // Capacity 0 or negative cannot exist as a show (see docs/decisions.md).
        require(capacity > 0) { "Capacity must be a positive whole number, got $capacity" }
    }

    // Private lock object: no code outside Show can lock on it by accident.
    private val lock = Any()

    // Seats still for sale. Anyone can read it; only this class can change it.
    // Only read it AFTER a rush has finished (awaitAll), never mid-rush.
    var remaining: Int = capacity
        private set

    fun purchase(customerId: String, quantity: Int): PurchaseOutcome {
        // 1. Quantity must be 1 through 4. No shared state, so no lock needed.
        if (quantity !in 1..4) return PurchaseOutcome.InvalidQuantity(customerId, quantity)

        // 2-4. Check and deduct as ONE step. synchronized releases the lock on every
        // exit path, including the early `return`s inside the block.
        synchronized(lock) {
            if (remaining == 0) return PurchaseOutcome.SoldOut(customerId)
            if (remaining < quantity) return PurchaseOutcome.NotEnoughSeats(customerId, quantity)
            remaining -= quantity
            return PurchaseOutcome.Confirmed(customerId, seatsGranted = quantity)
        }
    }
}
