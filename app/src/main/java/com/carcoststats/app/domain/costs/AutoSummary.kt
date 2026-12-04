package com.carcoststats.app.domain.costs

import com.carcoststats.app.ui.common.formatCurrency
import com.carcoststats.app.ui.common.formatCurrencyDecimal
import com.carcoststats.app.ui.common.formatKm
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import com.carcoststats.app.data.db.CarCostDataState
import com.carcoststats.app.data.documents.DocStatus
import com.carcoststats.app.data.documents.documentStatus
import com.carcoststats.app.data.documents.documentsNeedingAttention
import com.carcoststats.app.data.documents.sortDocumentsByUrgency
import com.carcoststats.app.data.model.formatEconomy
import com.carcoststats.app.data.trips.Trip
import com.carcoststats.app.domain.fuel.fuelCostPerKm
import com.carcoststats.app.domain.maintenance.MaintenanceStatus
import com.carcoststats.app.domain.maintenance.buildMaintenanceStatuses
import com.carcoststats.app.domain.trips.summarizeAllTrips

/** One glanceable line for the car screen: a short title and one line of detail. */
data class AutoRow(val title: String, val detail: String)

private fun daysText(days: Long): String = when {
    days < 0 -> "${-days} days overdue"
    days == 0L -> "due today"
    days == 1L -> "due tomorrow"
    else -> "due in $days days"
}

/** Wording for the next-due line of a maintenance item, e.g. "1,200 km to go - due in 20 days". */
fun maintenanceDueText(st: MaintenanceStatus, today: LocalDate): String {
    val parts = mutableListOf<String>()
    st.kmRemaining?.let { parts += if (it >= 0) "${formatKm(it)} to go" else "${formatKm(-it)} overdue" }
    if (st.dueDate.isNotBlank()) {
        runCatching { ChronoUnit.DAYS.between(today, LocalDate.parse(st.dueDate)) }.getOrNull()?.let { parts += daysText(it) }
    }
    return parts.joinToString(" \u2022 ").ifBlank { st.category.name }
}

/**
 * The rows shown on the Android Auto screen, most useful first, cut to [limit] (the car's list limit).
 * Information only: nothing here needs input, and private details such as document numbers or
 * policy numbers are deliberately never shown on the car display.
 */
fun buildAutoSummaryRows(state: CarCostDataState, today: LocalDate = LocalDate.now(), limit: Int = 6): List<AutoRow> {
    if (!state.hasVehicles) {
        return listOf(AutoRow("No vehicle added yet", "Open My Car Companion on your phone to add your first vehicle."))
    }
    val profile = state.carProfile
    val stats = state.stats
    val cur = profile.currencySymbol
    val rows = mutableListOf<AutoRow>()

    // One count of everything that needs attention (reminders, service, documents, insurance)
    val attentionCount = state.attentionItems(today).size
    rows += AutoRow(
        "Odometer: ${formatKm(state.odometerKm)}",
        "${profile.name} \u2022 Driven: ${formatKm(stats.totalDistanceKm)}" + if (attentionCount > 0) " \u2022 $attentionCount need attention" else ""
    )

    // Next service: only for categories where a service has been logged, so nothing is guessed
    buildMaintenanceStatuses(
        state.maintenanceCategories, state.maintenanceIntervals, state.maintenanceRecords,
        state.odometerKm, state.kmPerDay, today
    ).firstOrNull { it.isTracked && it.hasSchedule }?.let { st ->
        rows += AutoRow("Service: ${st.category.name}", maintenanceDueText(st, today))
    }

    // Documents: title and status only
    val tracked = sortDocumentsByUrgency(state.documents, today).filter { documentStatus(it, today).status != DocStatus.NO_EXPIRY }
    if (tracked.isNotEmpty()) {
        val first = tracked.first()
        val st = documentStatus(first, today)
        val attention = documentsNeedingAttention(state.documents, today)
        if (st.status == DocStatus.EXPIRED || st.status == DocStatus.EXPIRING_SOON) {
            val days = st.daysLeft ?: 0
            val text = when {
                days < 0 -> "Expired ${-days} days ago"
                days == 0L -> "Expires today"
                else -> "Expires in $days days"
            } + if (attention > 1) " \u2022 +${attention - 1} more" else ""
            rows += AutoRow("Document: ${first.title}", text)
        } else {
            rows += AutoRow("Documents", "All ${tracked.size} valid")
        }
    }

    state.reminders.firstOrNull()?.let { rem ->
        val due = buildString {
            if (rem.dueDate.isNotBlank()) append("Due: ${rem.dueDate}")
            if (rem.dueOdometerKm > 0) {
                if (isNotEmpty()) append(" \u2022 ")
                append("Odo: ${formatKm(rem.dueOdometerKm)}")
            }
        }.ifBlank { rem.type.label }
        rows += AutoRow("Reminder: ${rem.title}", due)
    }

    if (profile.insuranceNextDueDate.isNotBlank()) {
        rows += AutoRow("Insurance (${profile.insuranceTermLabel})", "Next due: ${profile.insuranceNextDueDate}")
    }

    val ft = state.carProfile.fuelType
    val economy = if (stats.averageFuelEconomyKmPerL > 0) formatEconomy(stats.averageFuelEconomyKmPerL, 2, fuelType = ft) else "--"
    val price = if (stats.avgPricePerLiter > 0) "${formatCurrencyDecimal(stats.avgPricePerLiter, cur)}/${ft.quantityUnit}" else "--"
    val econTitle = if (ft.isElectric) "Efficiency: $economy" else "Fuel economy: $economy"
    val costLabel = if (ft.isElectric) "Energy/km" else "Fuel/km"
    rows += AutoRow(econTitle, "Avg price: $price \u2022 $costLabel: ${formatCurrencyDecimal(stats.fuelCostPerKm, cur)}")

    rows += AutoRow(
        "${VehicleCostStandard.TCO_SHORT}: ${formatCurrency(stats.tco, cur)} • ${VehicleCostStandard.NET_OWNERSHIP_COST}: ${formatCurrency(stats.netOwnershipCost, cur)}",
        "${VehicleCostStandard.RUNNING_COST}: ${formatCurrency(stats.totalRunningCost, cur)} (${VehicleCostStandard.formatPerKm(stats.costSummary?.runningCostPerKm, cur)})"
    )

    summarizeAllTrips(state.trips, state.tripLinks, state.fuelLogs.map { it.log }, state.expenseLogs).firstOrNull()?.let { t ->
        val perKm = t.costPerKm?.let { " \u2022 ${formatCurrencyDecimal(it, cur)}/km" } ?: ""
        rows += AutoRow("Trip: ${t.trip.name}", "${formatCurrency(t.totalCost, cur)}$perKm" + if (t.isOngoing) " \u2022 ongoing" else "")
    }

    return rows.take(limit.coerceAtLeast(1))
}
