package com.carcoststats.app.data.trips

data class Trip(
    val id: Long = 0L,
    val vehicleId: Long = 1L,
    val name: String,
    val startDate: String,
    /** Blank while the trip is still ongoing. */
    val endDate: String = "",
    val startOdometerKm: Int = 0,
    val endOdometerKm: Int = 0,
    val notes: String = "",
    /** Optional: money received from occasional carpooling on this trip (0 = none). */
    val carpoolIncome: Double = 0.0,
    /** Optional: how many riders shared the trip (0 = not recorded). */
    val carpoolRiders: Int = 0,
    /** Optional route: where the trip started and where it went (blank = not recorded). */
    val fromPlace: String = "",
    val toPlace: String = ""
) {
    /** "Pune → Goa", "Pune → ?" style label; blank when no route was recorded. */
    val routeLabel: String get() = routeLabelOf(fromPlace, toPlace)
}

/** Builds the short route text shown on trip cards. Blank when neither end is known. */
fun routeLabelOf(from: String, to: String): String {
    val f = from.trim()
    val t = to.trim()
    return when {
        f.isEmpty() && t.isEmpty() -> ""
        f.isEmpty() -> "to $t"
        t.isEmpty() -> "from $f"
        else -> "$f \u2192 $t"
    }
}

/** Identity of a route for grouping: case and spacing are ignored, direction is kept (A to B differs from B to A). Blank if an end is missing. */
fun routeKey(from: String, to: String): String {
    val f = from.trim().lowercase()
    val t = to.trim().lowercase()
    return if (f.isEmpty() || t.isEmpty()) "" else "$f>$t"
}

enum class TripItemType { FUEL, EXPENSE }

/** Links an existing fuel or expense entry to a trip. An entry belongs to at most one trip. */
data class TripLink(val tripId: Long, val type: TripItemType, val itemId: Long)

/**
 * How many of [expenseIds] already belong to a trip other than [targetTripId]. Linking those would
 * move them, so the UI asks for confirmation first. An entry belongs to at most one trip.
 */
fun countExpensesLinkedElsewhere(links: List<TripLink>, expenseIds: Set<Long>, targetTripId: Long): Int =
    links.count { it.type == TripItemType.EXPENSE && it.itemId in expenseIds && it.tripId != targetTripId }
