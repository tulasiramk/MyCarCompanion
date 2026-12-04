package com.carcoststats.app.domain.costs

import com.carcoststats.app.data.db.CarCostDataState
import com.carcoststats.app.domain.maintenance.buildMaintenanceStatuses
import com.carcoststats.app.ui.common.formatCurrency
import com.carcoststats.app.ui.common.formatKm
import java.time.LocalDate
import kotlin.math.roundToInt

data class WidgetSummaryData(
    val carName: String,
    val make: String,
    val isElectric: Boolean,
    val odometerText: String,
    val monthSpendText: String,
    val budgetProgressPercent: Int?,
    val nextDueText: String,
    val compactSummary: String,
    val locked: Boolean
)

object WidgetSummaryBuilder {

    fun build(
        state: CarCostDataState,
        monthlyBudget: Double = 0.0,
        locked: Boolean = false,
        today: LocalDate = LocalDate.now()
    ): WidgetSummaryData {
        val hasVehicle = state.hasVehicles
        val profile = state.carProfile
        val carName = if (hasVehicle) profile.name.ifBlank { "My Car" } else "My Car Companion"
        val isElectric = hasVehicle && profile.fuelType.isElectric

        if (locked) {
            return WidgetSummaryData(
                carName = carName,
                make = if (hasVehicle) profile.make else "",
                isElectric = isElectric,
                odometerText = "",
                monthSpendText = "",
                budgetProgressPercent = null,
                nextDueText = "",
                compactSummary = carName,
                locked = true
            )
        }

        if (!hasVehicle) {
            return WidgetSummaryData(
                carName = carName,
                make = "",
                isElectric = false,
                odometerText = "",
                monthSpendText = "Tap to add your first vehicle",
                budgetProgressPercent = null,
                nextDueText = "",
                compactSummary = "Tap to open My Car Companion",
                locked = false
            )
        }

        val cur = profile.currencySymbol
        val odoText = formatKm(state.odometerKm)
        val monthKey = today.toString().take(7)
        val fuelThisMonth = state.fuelLogs.filter { it.log.date.startsWith(monthKey) }.sumOf { it.log.totalCost }
        val expThisMonth = state.expenseLogs.filter { it.date.startsWith(monthKey) }.sumOf { it.cost }
        val monthSpend = fuelThisMonth + expThisMonth

        val spendText = if (monthlyBudget > 0.0) {
            "This month: ${formatCurrency(monthSpend, cur)} / ${formatCurrency(monthlyBudget, cur)}"
        } else {
            "This month: ${formatCurrency(monthSpend, cur)}"
        }
        val progress = if (monthlyBudget > 0.0) {
            ((monthSpend / monthlyBudget) * 100.0).roundToInt().coerceIn(0, 100)
        } else {
            null
        }

        val nextService = buildMaintenanceStatuses(
            state.maintenanceCategories,
            state.maintenanceIntervals,
            state.maintenanceRecords,
            state.odometerKm,
            state.kmPerDay,
            today
        ).firstOrNull { it.isTracked && it.hasSchedule }

        val nextDueText = when {
            nextService != null -> "Next: ${nextService.category.name} (${maintenanceDueText(nextService, today)})"
            state.reminders.isNotEmpty() -> {
                val r = state.reminders.first()
                val due = buildString {
                    if (r.dueDate.isNotBlank()) append(r.dueDate)
                    if (r.dueOdometerKm > 0) {
                        if (isNotEmpty()) append(" • ")
                        append(formatKm(r.dueOdometerKm))
                    }
                }
                if (due.isNotBlank()) "Due: ${r.title} ($due)" else "Due: ${r.title}"
            }
            else -> "No upcoming service or reminders"
        }

        val compactAmount = if (monthlyBudget > 0.0) {
            "${formatCurrency(monthSpend, cur)} / ${formatCurrency(monthlyBudget, cur)}"
        } else {
            formatCurrency(monthSpend, cur)
        }
        val compactSummary = "$carName • $odoText\nMonth: $compactAmount"

        return WidgetSummaryData(
            carName = carName,
            make = profile.make,
            isElectric = isElectric,
            odometerText = odoText,
            monthSpendText = spendText,
            budgetProgressPercent = progress,
            nextDueText = nextDueText,
            compactSummary = compactSummary,
            locked = false
        )
    }
}
