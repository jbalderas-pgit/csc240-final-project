// EXPERIMENT 2 COPY of Exp 1's Show.kt. The logic below is unchanged on purpose:
// it has NO lock, so the check (remaining == 0 / remaining < quantity) and the
// act (remaining -= quantity) can interleave between threads. That is the bug this
// experiment tries to trigger. Do not add synchronization here (Exp 3 does that).
// Check order (from scenario rows F, E, C): invalid quantity -> sold out -> not enough seats -> confirm.

class Show(val capacity: Int) {

    init {
        // Capacity 0 or negative cannot exist as a show (see docs/decisions.md).
        // require(...) throws IllegalArgumentException when the condition is false.
        require(capacity > 0) { "Capacity must be a positive whole number, got $capacity" }
    }

    // Seats still for sale. Anyone can read it; only this class can change it.
    var remaining: Int = capacity
        private set

    fun purchase(customerId: String, quantity: Int): PurchaseOutcome {
        // 1. Quantity must be 1 through 4 (checked first: row F asks for 0 at 0 remaining).
        if (quantity !in 1..4) return PurchaseOutcome.InvalidQuantity(customerId, quantity)

        // 2. Nothing left at all (row E).
        if (remaining == 0) return PurchaseOutcome.SoldOut(customerId)

        // 3. Some seats left, but not enough for the whole request (row C). Nothing changes.
        if (remaining < quantity) return PurchaseOutcome.NotEnoughSeats(customerId, quantity)

        // 4. All-or-nothing: the full quantity is available, so take all of it.
        remaining -= quantity
        return PurchaseOutcome.Confirmed(customerId, seatsGranted = quantity)
    }
}
