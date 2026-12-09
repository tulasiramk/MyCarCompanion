package com.carcoststats.app.domain.trips

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.trips.Trip
import com.carcoststats.app.data.trips.TripItemType
import com.carcoststats.app.data.trips.TripLink
import com.carcoststats.app.data.trips.routeKey
import com.carcoststats.app.data.trips.routeLabelOf

data class TripSummary(
    val trip: Trip,
    val fuelCost: Double,
    val tollCost: Double,
    val parkingCost: Double,
    val foodCost: Double,
    val accommodationCost: Double,
    val otherCost: Double,
    val fuelLiters: Double,
    val itemCount: Int,
    /** Km driven: from the trip's start/end odometer, else the span of linked readings; null if unknown. */
    val distanceKm: Int?,
    val durationDays: Int?,
    /** Optional carpool earnings recorded on the trip; 0 when the trip was not shared. */
    val carpoolIncome: Double = 0.0,
    val carpoolRiders: Int = 0
) {
    val totalCost: Double get() = fuelCost + tollCost + parkingCost + foodCost + accommodationCost + otherCost
    val hasCarpool: Boolean get() = carpoolIncome > 0
    /** What the trip really cost you after carpool earnings (never below zero). */
    val netCost: Double get() = (totalCost - carpoolIncome).coerceAtLeast(0.0)
    val costPerKm: Double? get() = distanceKm?.takeIf { it > 0 }?.let { totalCost / it }
    val netCostPerKm: Double? get() = distanceKm?.takeIf { it > 0 }?.let { netCost / it }
    val costPerDay: Double? get() = durationDays?.takeIf { it > 0 }?.let { totalCost / it }
    /** Share of the trip's cost that carpooling paid back, 0..100; null when there was no carpool income. */
    val carpoolRecoveredPercent: Double? get() =
        if (carpoolIncome > 0 && totalCost > 0) (carpoolIncome / totalCost * 100).coerceAtMost(100.0) else null
    val isOngoing: Boolean get() = trip.endDate.isBlank()
}

/** Expense categories shown as their own line in a trip breakdown; everything else is "Other". */
val TRIP_EXPENSE_CATEGORIES = listOf(
    ExpenseCategory.TOLL, ExpenseCategory.PARKING, ExpenseCategory.FOOD,
    ExpenseCategory.ACCOMMODATION, ExpenseCategory.FINES, ExpenseCategory.OTHER
)

/** Builds the totals for one trip from the fuel and expense entries linked to it. */
fun summarizeTrip(trip: Trip, fuel: List<FuelLog>, expenses: List<ExpenseLog>): TripSummary {
    fun sum(cat: ExpenseCategory) = expenses.filter { it.category == cat }.sumOf { it.cost }
    val named = setOf(ExpenseCategory.TOLL, ExpenseCategory.PARKING, ExpenseCategory.FOOD, ExpenseCategory.ACCOMMODATION)
    val other = expenses.filter { it.category !in named }.sumOf { it.cost }

    val distance = when {
        trip.startOdometerKm > 0 && trip.endOdometerKm > trip.startOdometerKm -> trip.endOdometerKm - trip.startOdometerKm
        else -> {
            val readings = (fuel.map { it.odometerKm } + expenses.map { it.odometerKm }).filter { it > 0 }
            if (readings.size >= 2) (readings.max() - readings.min()).takeIf { it > 0 } else null
        }
    }
    val days = runCatching {
        val start = LocalDate.parse(trip.startDate)
        val end = if (trip.endDate.isBlank()) null else LocalDate.parse(trip.endDate)
        end?.let { (ChronoUnit.DAYS.between(start, it) + 1).toInt().takeIf { d -> d > 0 } }
    }.getOrNull()

    return TripSummary(
        trip = trip,
        fuelCost = fuel.sumOf { it.totalCost },
        tollCost = sum(ExpenseCategory.TOLL),
        parkingCost = sum(ExpenseCategory.PARKING),
        foodCost = sum(ExpenseCategory.FOOD),
        accommodationCost = sum(ExpenseCategory.ACCOMMODATION),
        otherCost = other,
        fuelLiters = fuel.sumOf { it.liters },
        itemCount = fuel.size + expenses.size,
        distanceKm = distance,
        durationDays = days,
        carpoolIncome = trip.carpoolIncome,
        carpoolRiders = trip.carpoolRiders
    )
}

/** Summaries for every trip, newest first, using the links to find each trip's entries. */
fun summarizeAllTrips(
    trips: List<Trip>,
    links: List<TripLink>,
    fuel: List<FuelLog>,
    expenses: List<ExpenseLog>
): List<TripSummary> {
    val fuelById = fuel.associateBy { it.id }
    val expenseById = expenses.associateBy { it.id }
    return trips.map { t ->
        val mine = links.filter { it.tripId == t.id }
        summarizeTrip(
            t,
            mine.filter { it.type == TripItemType.FUEL }.mapNotNull { fuelById[it.itemId] },
            mine.filter { it.type == TripItemType.EXPENSE }.mapNotNull { expenseById[it.itemId] }
        )
    }.sortedWith(compareByDescending<TripSummary> { it.trip.startDate }.thenByDescending { it.trip.id })
}

data class TripOverview(
    val tripCount: Int,
    val totalCost: Double,
    val totalDistanceKm: Int,
    /** Total cost / total distance, over trips with a known distance. */
    val avgCostPerKm: Double?,
    val avgCostPerTrip: Double,
    val cheapestPerKm: TripSummary?,
    val costliestPerKm: TripSummary?,
    val mostExpensive: TripSummary?,
    val yearlyTotals: List<Pair<String, Double>>,
    val totalCarpoolIncome: Double = 0.0
)

/** Historical analytics across all trips, and which trips stand out in a comparison. */
fun tripOverview(summaries: List<TripSummary>): TripOverview {
    val withDistance = summaries.filter { (it.distanceKm ?: 0) > 0 }
    val dist = withDistance.sumOf { it.distanceKm ?: 0 }
    val perKm = summaries.filter { it.costPerKm != null }
    return TripOverview(
        tripCount = summaries.size,
        totalCost = summaries.sumOf { it.totalCost },
        totalDistanceKm = dist,
        avgCostPerKm = if (dist > 0) withDistance.sumOf { it.totalCost } / dist else null,
        avgCostPerTrip = if (summaries.isEmpty()) 0.0 else summaries.sumOf { it.totalCost } / summaries.size,
        cheapestPerKm = perKm.minByOrNull { it.costPerKm!! },
        costliestPerKm = perKm.maxByOrNull { it.costPerKm!! },
        mostExpensive = summaries.maxByOrNull { it.totalCost },
        yearlyTotals = summaries
            .filter { it.trip.startDate.length >= 4 }
            .groupBy { it.trip.startDate.take(4) }
            .map { (year, list) -> year to list.sumOf { it.totalCost } }
            .sortedBy { it.first },
        totalCarpoolIncome = summaries.sumOf { it.carpoolIncome }
    )
}

/** Fuel and expense entries still free to attach to a trip, optionally limited to the trip's dates. */
fun linkableEntries(
    trip: Trip,
    links: List<TripLink>,
    fuel: List<FuelLog>,
    expenses: List<ExpenseLog>,
    onlyWithinTripDates: Boolean
): Pair<List<FuelLog>, List<ExpenseLog>> {
    val usedFuel = links.filter { it.type == TripItemType.FUEL }.map { it.itemId }.toSet()
    val usedExpense = links.filter { it.type == TripItemType.EXPENSE }.map { it.itemId }.toSet()
    fun inRange(date: String) = !onlyWithinTripDates ||
        (date >= trip.startDate && (trip.endDate.isBlank() || date <= trip.endDate))
    return fuel.filter { it.id !in usedFuel && inRange(it.date) } to
        expenses.filter { it.id !in usedExpense && inRange(it.date) }
}

/** What trips on the same route cost on average. */
data class RouteStat(
    val label: String,
    val tripCount: Int,
    val averageCost: Double,
    val averageCostPerKm: Double?,
    val lastTripName: String
)

/** Groups finished or ongoing trips by route (needs both ends) and averages their cost, most-travelled first. */
fun routeStats(summaries: List<TripSummary>): List<RouteStat> =
    summaries
        .filter { routeKey(it.trip.fromPlace, it.trip.toPlace).isNotEmpty() }
        .groupBy { routeKey(it.trip.fromPlace, it.trip.toPlace) }
        .map { (_, list) ->
            val newest = list.maxByOrNull { it.trip.startDate } ?: list.first()
            val perKm = list.mapNotNull { it.costPerKm }
            RouteStat(
                label = routeLabelOf(newest.trip.fromPlace, newest.trip.toPlace),
                tripCount = list.size,
                averageCost = list.sumOf { it.totalCost } / list.size,
                averageCostPerKm = if (perKm.isEmpty()) null else perKm.average(),
                lastTripName = newest.trip.name
            )
        }
        .sortedWith(compareByDescending<RouteStat> { it.tripCount }.thenBy { it.label })

/** Distinct places used on earlier trips, most recent first, for one-tap suggestions. */
fun recentPlaces(trips: List<Trip>, limit: Int = 8): List<String> =
    trips.sortedByDescending { it.startDate }
        .flatMap { listOf(it.toPlace, it.fromPlace) }
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
        .take(limit)

/** Trips offered as one-tap choices when adding an entry: ongoing ones first, then the most recent. */
fun tripChoices(trips: List<Trip>, limit: Int = 4): List<Trip> =
    (trips.filter { it.endDate.isBlank() }.sortedByDescending { it.startDate } +
        trips.filter { it.endDate.isNotBlank() }.sortedByDescending { it.startDate })
        .distinctBy { it.id }
        .take(limit)

/** The trip new entries are filed under automatically: the chosen auto-trip, only while it exists and is ongoing. */
fun activeTripId(trips: List<Trip>, autoTripId: Long): Long =
    if (autoTripId > 0L && trips.any { it.id == autoTripId && it.endDate.isBlank() }) autoTripId else 0L
