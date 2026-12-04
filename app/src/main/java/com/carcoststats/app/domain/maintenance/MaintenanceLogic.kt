package com.carcoststats.app.domain.maintenance

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import com.carcoststats.app.data.maintenance.MaintenanceCategory
import com.carcoststats.app.data.maintenance.MaintenanceInterval
import com.carcoststats.app.data.maintenance.MaintenanceRecord
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.FuelType
import com.carcoststats.app.data.reminders.ReminderStage
import com.carcoststats.app.data.reminders.reminderStage

/** Which expense category a maintenance record's cost is filed under. */
fun maintenanceExpenseCategory(categoryKey: String): ExpenseCategory = when (categoryKey) {
    "OIL_CHANGE", "GENERAL_SERVICE" -> ExpenseCategory.SERVICE
    "TYRE_REPLACEMENT", "BATTERY", "AIR_FILTER" -> ExpenseCategory.SPARES
    else -> ExpenseCategory.MAINTENANCE
}

/**
 * Average distance driven per day from dated odometer readings. Readings that go backwards are
 * ignored (typos), and fewer than two usable readings or under two weeks of data give null so
 * no prediction is shown on thin data.
 */
fun averageKmPerDay(readings: List<Pair<String, Int>>): Double? {
    val dated = readings
        .mapNotNull { (d, o) -> runCatching { LocalDate.parse(d) }.getOrNull()?.let { it to o } }
        .filter { it.second > 0 }
        .sortedBy { it.first }
    var maxSoFar = 0
    val usable = mutableListOf<Pair<LocalDate, Int>>()
    dated.forEach { if (it.second >= maxSoFar) { usable += it; maxSoFar = it.second } }
    if (usable.size < 2) return null
    val days = ChronoUnit.DAYS.between(usable.first().first, usable.last().first)
    val km = usable.last().second - usable.first().second
    if (days < 14 || km <= 0) return null
    return km.toDouble() / days
}

data class MaintenanceStatus(
    val category: MaintenanceCategory,
    val intervalKm: Int,
    val intervalMonths: Int,
    val last: MaintenanceRecord?,
    val dueDate: String,
    val dueOdometerKm: Int,
    val stage: ReminderStage,
    /** Best estimate of when it falls due: the earlier of the due date and the date the odometer is projected to reach the target. */
    val expectedDate: String,
    val kmRemaining: Int?
) {
    val hasSchedule: Boolean get() = intervalKm > 0 || intervalMonths > 0
    /** Tracked = at least one service logged, so a next-due can be worked out. */
    val isTracked: Boolean get() = last != null
}

fun effectiveInterval(category: MaintenanceCategory, override: MaintenanceInterval?): Pair<Int, Int> =
    if (override != null) override.intervalKm to override.intervalMonths
    else category.defaultIntervalKm to category.defaultIntervalMonths

/**
 * Next-due for every category: last service + interval (by date and/or odometer). Categories with
 * no service logged yet are listed as untracked rather than guessed. Most urgent first.
 */
fun buildMaintenanceStatuses(
    categories: List<MaintenanceCategory>,
    intervals: List<MaintenanceInterval>,
    records: List<MaintenanceRecord>,
    currentOdoKm: Int,
    kmPerDay: Double?,
    today: LocalDate = LocalDate.now()
): List<MaintenanceStatus> {
    val latest = compareBy<MaintenanceRecord>({ it.date }, { it.odometerKm }, { it.id })
    val list = categories.map { cat ->
        val (km, months) = effectiveInterval(cat, intervals.firstOrNull { it.categoryId == cat.id })
        val last = records.filter { it.categoryId == cat.id }.maxWithOrNull(latest)
        if (last == null || (km <= 0 && months <= 0)) {
            return@map MaintenanceStatus(cat, km, months, last, "", 0, ReminderStage.NONE, "", null)
        }
        val dueDate = if (months > 0) {
            runCatching { LocalDate.parse(last.date).plusMonths(months.toLong()).toString() }.getOrDefault("")
        } else ""
        val dueOdo = if (km > 0 && last.odometerKm > 0) last.odometerKm + km else 0
        val stage = reminderStage(dueDate, dueOdo, currentOdoKm, today)

        val candidates = mutableListOf<LocalDate>()
        runCatching { if (dueDate.isNotBlank()) candidates += LocalDate.parse(dueDate) }
        if (dueOdo > 0 && kmPerDay != null && kmPerDay > 0 && currentOdoKm > 0) {
            val remaining = (dueOdo - currentOdoKm).coerceAtLeast(0)
            candidates += today.plusDays(ceil(remaining / kmPerDay).toLong())
        }
        MaintenanceStatus(
            category = cat, intervalKm = km, intervalMonths = months, last = last,
            dueDate = dueDate, dueOdometerKm = dueOdo, stage = stage,
            expectedDate = candidates.minOrNull()?.toString() ?: "",
            kmRemaining = if (dueOdo > 0 && currentOdoKm > 0) dueOdo - currentOdoKm else null
        )
    }
    return list.sortedWith(
        compareBy<MaintenanceStatus> { if (it.isTracked && it.hasSchedule) 0 else 1 }
            .thenByDescending { it.stage.ordinal }
            .thenBy { it.expectedDate.ifBlank { "9999-12-31" } }
            .thenBy { it.category.id }
    )
}

data class SuggestedInterval(
    val intervalKm: Int,
    val intervalMonths: Int,
    val note: String = ""
)

/** Approximate vehicle age in whole years (>= 0) from manufacturing year, registration date, or purchase date. */
fun vehicleAgeYears(profile: CarProfile, today: LocalDate = LocalDate.now()): Int {
    if (profile.manufacturingYear > 1900) {
        val m = profile.manufacturingMonth.takeIf { it in 1..12 } ?: 1
        val start = runCatching { LocalDate.of(profile.manufacturingYear, m, 1) }.getOrNull()
        if (start != null) return ChronoUnit.YEARS.between(start, today).toInt().coerceAtLeast(0)
    }
    val dateStr = profile.originalPurchaseDate.ifBlank { profile.registrationDate }.ifBlank { profile.purchaseDate }
    val start = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: return 0
    return ChronoUnit.YEARS.between(start, today).toInt().coerceAtLeast(0)
}

/**
 * Pure suggested service intervals derived from [fuelType] and [vehicleAgeYears].
 * Clearly labelled as "Suggested" in the UI; users can override per vehicle.
 */
fun suggestedServiceInterval(
    categoryKey: String,
    fuelType: FuelType,
    vehicleAgeYears: Int
): SuggestedInterval {
    val older = vehicleAgeYears >= 7
    val midAge = vehicleAgeYears >= 5
    return when (categoryKey) {
        "OIL_CHANGE" -> when {
            fuelType == FuelType.EV -> SuggestedInterval(0, 0, "Not needed for electric vehicles")
            fuelType == FuelType.PHEV || fuelType == FuelType.HYBRID ->
                if (older) SuggestedInterval(10000, 12, "Suggested for older hybrids")
                else SuggestedInterval(12000, 12, "Suggested for hybrid engines")
            fuelType == FuelType.DIESEL ->
                if (older) SuggestedInterval(7500, 9, "Shorter interval for older diesel")
                else SuggestedInterval(10000, 12, "Suggested for diesel")
            else ->
                if (older) SuggestedInterval(8000, 9, "Shorter interval for older vehicle")
                else SuggestedInterval(10000, 12, "Standard interval")
        }
        "GENERAL_SERVICE" -> when {
            fuelType == FuelType.EV ->
                if (midAge) SuggestedInterval(12000, 12, "Suggested EV inspection")
                else SuggestedInterval(15000, 12, "Suggested EV inspection")
            older -> SuggestedInterval(8000, 12, "Suggested for vehicles 7+ years old")
            else -> SuggestedInterval(10000, 12, "Standard interval")
        }
        "BRAKE" -> when {
            fuelType.isElectric || fuelType == FuelType.HYBRID ->
                SuggestedInterval(50000, 24, "Regenerative braking extends pad life")
            older -> SuggestedInterval(25000, 24, "Suggested for older vehicle")
            else -> SuggestedInterval(30000, 24, "Standard interval")
        }
        "AIR_FILTER" -> when {
            fuelType == FuelType.EV -> SuggestedInterval(15000, 12, "Cabin filter only")
            older -> SuggestedInterval(10000, 12, "Suggested for older vehicle")
            else -> SuggestedInterval(15000, 12, "Standard interval")
        }
        "COOLANT" -> when {
            fuelType == FuelType.EV -> SuggestedInterval(60000, 36, "Battery & inverter coolant")
            older -> SuggestedInterval(30000, 24, "Suggested for older vehicle")
            else -> SuggestedInterval(40000, 24, "Standard interval")
        }
        "TYRE_ROTATION" -> SuggestedInterval(8000, 6, "Standard interval")
        "TYRE_REPLACEMENT" -> SuggestedInterval(40000, 48, "Standard interval")
        "BATTERY" -> SuggestedInterval(0, 36, if (fuelType == FuelType.EV) "12V auxiliary battery" else "Standard interval")
        else -> SuggestedInterval(10000, 12, "Suggested interval")
    }
}
