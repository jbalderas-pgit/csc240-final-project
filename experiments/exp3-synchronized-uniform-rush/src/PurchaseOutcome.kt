// The four possible results of one purchase request.
// A sealed interface means these four are the ONLY outcomes: a `when` over
// PurchaseOutcome that forgets one of them will not compile.
// Every outcome carries the customerId, so each result says whose request it was.

sealed interface PurchaseOutcome {
    val customerId: String

    data class Confirmed(override val customerId: String, val seatsGranted: Int) : PurchaseOutcome
    data class NotEnoughSeats(override val customerId: String, val requested: Int) : PurchaseOutcome
    data class SoldOut(override val customerId: String) : PurchaseOutcome
    data class InvalidQuantity(override val customerId: String, val requested: Int) : PurchaseOutcome
}
