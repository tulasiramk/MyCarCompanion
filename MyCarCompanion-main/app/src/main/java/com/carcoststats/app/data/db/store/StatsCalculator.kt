package com.carcoststats.app.data.db.store

import android.content.SharedPreferences
import com.carcoststats.app.data.db.CarCostDatabaseHelper
import com.carcoststats.app.data.db.VehicleSummaryMeta
import com.carcoststats.app.data.documents.VehicleDocument
import com.carcoststats.app.data.maintenance.MaintenanceCategory
import com.carcoststats.app.data.maintenance.MaintenanceInterval
import com.carcoststats.app.data.maintenance.MaintenanceRecord
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.data.model.DashboardStats
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLogWithEconomy
import com.carcoststats.app.data.model.MonthlyCostSummary
import com.carcoststats.app.data.model.ReminderItem
import com.carcoststats.app.data.model.YearlyCostSummary
import com.carcoststats.app.data.trips.Trip
import com.carcoststats.app.domain.costs.AttentionSeverity
import com.carcoststats.app.domain.costs.VehicleCostCalculator
import com.carcoststats.app.domain.costs.VehicleCostOptions
import com.carcoststats.app.domain.costs.buildAttentionItems
import com.carcoststats.app.domain.depreciation.DepreciationAssumptions
import com.carcoststats.app.domain.fuel.computeChargeEfficiency
import com.carcoststats.app.domain.fuel.isFullCharge
import com.carcoststats.app.domain.maintenance.averageKmPerDay

internal class StatsCalculator(
    private val dbHelper: CarCostDatabaseHelper,
    private val prefs: SharedPreferences?
) {
    fun readCostOptions(vehicleId: Long): VehicleCostOptions {
        val p = prefs ?: return VehicleCostOptions()
        return VehicleCostOptions(
            includeParkingInRunning = p.getBoolean("cost_parking_in_running", true),
            includeTollsInRunning = p.getBoolean("cost_tolls_in_running", true),
            includeRegistrationInDepreciation = p.getBoolean("dep_include_reg_$vehicleId", true)
        )
    }

    fun computeStats(
        profile: CarProfile,
        fuelLogs: List<FuelLogWithEconomy>,
        expenses: List<ExpenseLog>,
        maintenanceRecords: List<MaintenanceRecord> = emptyList(),
        savedDepreciation: DepreciationAssumptions? = null,
        trips: List<Trip> = emptyList()
    ): DashboardStats {
        val maxFuelOdo = fuelLogs.maxOfOrNull { it.log.odometerKm } ?: 0
        val maxExpOdo = expenses.maxOfOrNull { it.odometerKm } ?: 0
        val maxMaintOdo = maintenanceRecords.maxOfOrNull { it.odometerKm } ?: 0
        val currentOdo = maxOf(profile.initialOdometerKm, maxFuelOdo, maxExpOdo, maxMaintOdo)
        val totalDistance = (currentOdo - profile.initialOdometerKm).coerceAtLeast(0)

        val totalFuelCost = fuelLogs.sumOf { it.log.totalCost }
        val totalFuelLiters = fuelLogs.sumOf { it.log.liters }
        val avgPricePerLiter = if (totalFuelLiters > 0) totalFuelCost / totalFuelLiters else 0.0
        val latestPricePerLiter = fuelLogs.firstOrNull()?.log?.pricePerLiter

        val serviceCost = expenses.filter { it.category == ExpenseCategory.SERVICE }.sumOf { it.cost }
        val maintenanceCost = expenses.filter { it.category == ExpenseCategory.MAINTENANCE }.sumOf { it.cost }
        val sparesCost = expenses.filter { it.category == ExpenseCategory.SPARES }.sumOf { it.cost }
        val repairCost = expenses.filter { it.category == ExpenseCategory.REPAIR }.sumOf { it.cost }
        val accessoriesCost = expenses.filter { it.category == ExpenseCategory.ACCESSORIES }.sumOf { it.cost }
        val insuranceCost = expenses.filter { it.category == ExpenseCategory.INSURANCE }.sumOf { it.cost }
        val otherCost = expenses.filter { it.category == ExpenseCategory.OTHER }.sumOf { it.cost }
        val tollCost = expenses.filter { it.category == ExpenseCategory.TOLL }.sumOf { it.cost }
        val parkingCost = expenses.filter { it.category == ExpenseCategory.PARKING }.sumOf { it.cost }
        val finesCost = expenses.filter { it.category == ExpenseCategory.FINES }.sumOf { it.cost }
        val foodCost = expenses.filter { it.category == ExpenseCategory.FOOD }.sumOf { it.cost }
        val accommodationCost = expenses.filter { it.category == ExpenseCategory.ACCOMMODATION }.sumOf { it.cost }

        val insuranceBenefit = expenses.sumOf { it.insuranceClaim }
        val emiInterestCost = profile.calculateEmiInterestPaid()
        val remainingBalance = profile.calculateRemainingLoanBalance()

        val validEconomies = fuelLogs.filter { isFullCharge(it.log) }.mapNotNull { it.economyKmPerLiter }
            .ifEmpty {
                if (profile.fuelType.isElectric) {
                    computeChargeEfficiency(fuelLogs.map { it.log }).mapNotNull { it.kmPerKwh }
                } else emptyList()
            }
        val latestEconomy = validEconomies.firstOrNull()
        val avgEconomy = if (validEconomies.isNotEmpty()) {
            validEconomies.average()
        } else if (totalDistance > 0 && totalFuelLiters > 0) {
            totalDistance / totalFuelLiters
        } else {
            0.0
        }

        val costOptions = readCostOptions(profile.id)
        val assump = savedDepreciation ?: DepreciationAssumptions()
        val costSummary = VehicleCostCalculator.calculate(
            profile = profile,
            fuelLogs = fuelLogs.map { it.log },
            expenseLogs = expenses,
            assumptions = assump,
            options = costOptions,
            range = DateRange.ALL,
            maintenanceRecords = maintenanceRecords,
            trips = trips
        )

        val monthlyMap = mutableMapOf<String, Pair<Double, Double>>()
        fuelLogs.forEach { item ->
            val mk = item.log.date.take(7)
            if (mk.length == 7) {
                val cur = monthlyMap[mk] ?: (0.0 to 0.0)
                monthlyMap[mk] = (cur.first + item.log.totalCost) to cur.second
            }
        }
        expenses.forEach { e ->
            val mk = e.date.take(7)
            if (mk.length == 7) {
                val cur = monthlyMap[mk] ?: (0.0 to 0.0)
                monthlyMap[mk] = cur.first to (cur.second + e.cost)
            }
        }
        val monthlyBreakdown = monthlyMap.entries
            .sortedByDescending { it.key }
            .map { (mk, pair) ->
                MonthlyCostSummary(mk, pair.first, pair.second, pair.first + pair.second)
            }

        val yearlyMap = sortedMapOf<String, Pair<Double, Double>>()
        fuelLogs.forEach { item ->
            val yk = item.log.date.take(4)
            if (yk.length == 4) {
                val cur = yearlyMap[yk] ?: (0.0 to 0.0)
                yearlyMap[yk] = (cur.first + item.log.totalCost) to cur.second
            }
        }
        expenses.forEach { e ->
            val yk = e.date.take(4)
            if (yk.length == 4) {
                val cur = yearlyMap[yk] ?: (0.0 to 0.0)
                yearlyMap[yk] = cur.first to (cur.second + e.cost)
            }
        }
        val yearlyBreakdown = yearlyMap.entries.reversed().map { (yk, pair) ->
            YearlyCostSummary(year = yk, fuelCost = pair.first, otherCost = pair.second)
        }

        return DashboardStats(
            currentOdometerKm = currentOdo,
            totalDistanceKm = totalDistance,
            totalPurchaseCost = profile.totalPurchaseCost,
            totalFuelCost = totalFuelCost,
            fuelCostPerKmFromSpans = com.carcoststats.app.domain.fuel.fuelCostPerKm(fuelLogs.map { it.log }),
            totalFuelLiters = totalFuelLiters,
            avgPricePerLiter = avgPricePerLiter,
            latestPricePerLiter = latestPricePerLiter,
            totalServiceCost = serviceCost,
            totalMaintenanceCost = maintenanceCost,
            totalSparesCost = sparesCost,
            totalRepairCost = repairCost,
            totalAccessoriesCost = accessoriesCost,
            totalInsuranceCost = insuranceCost,
            totalOtherCost = otherCost,
            totalTollCost = tollCost,
            totalParkingCost = parkingCost,
            totalFinesCost = finesCost,
            totalFoodCost = foodCost,
            totalAccommodationCost = accommodationCost,
            totalEmiInterestCost = emiInterestCost,
            totalInsuranceBenefit = insuranceBenefit,
            averageFuelEconomyKmPerL = avgEconomy,
            latestFuelEconomyKmPerL = latestEconomy,
            estimatedDepreciation = costSummary.depreciation,
            estimatedResaleValue = costSummary.resaleValue,
            totalLoanPaid = profile.totalLoanPaid,
            remainingLoanBalance = remainingBalance,
            monthlyBreakdown = monthlyBreakdown,
            yearlyBreakdown = yearlyBreakdown,
            costSummary = costSummary
        )
    }

    fun buildVehicleMeta(
        vehicles: List<CarProfile>,
        active: CarProfile,
        rawFuel: List<com.carcoststats.app.data.model.FuelLog>,
        expenses: List<ExpenseLog>,
        reminders: List<ReminderItem>,
        maintRecords: List<MaintenanceRecord>,
        maintCats: List<MaintenanceCategory>,
        activeMaintIntervals: List<MaintenanceInterval>,
        activeDocs: List<VehicleDocument>,
        fuelOf: (Long) -> List<com.carcoststats.app.data.model.FuelLog> = { dbHelper.getFuelLogsForVehicle(it) },
        expensesOf: (Long) -> List<ExpenseLog> = { dbHelper.getExpenseLogsForVehicle(it) }
    ): Map<Long, VehicleSummaryMeta> =
        vehicles.associate { v ->
            val vFuel = if (v.id == active.id) rawFuel else fuelOf(v.id)
            val vExp = if (v.id == active.id) expenses else expensesOf(v.id)
            val vRem = if (v.id == active.id) reminders else dbHelper.getRemindersForVehicle(v.id)
            val vMaint = if (v.id == active.id) maintRecords else runCatching { dbHelper.getMaintenanceRecords(v.id) }.getOrDefault(emptyList())
            val vIntervals = if (v.id == active.id) activeMaintIntervals else runCatching { dbHelper.getMaintenanceIntervals(v.id) }.getOrDefault(emptyList())
            val vDocs = if (v.id == active.id) activeDocs else runCatching { dbHelper.getDocuments(v.id) + dbHelper.getDocuments(0L) }.getOrDefault(emptyList())
            val maxOdo = listOfNotNull(
                v.initialOdometerKm.takeIf { it > 0 },
                vFuel.maxOfOrNull { it.odometerKm },
                vExp.maxOfOrNull { it.odometerKm },
                vMaint.maxOfOrNull { it.odometerKm }
            ).maxOrNull() ?: 0
            val vReadings = vFuel.map { it.date to it.odometerKm } +
                vExp.map { it.date to it.odometerKm } +
                vMaint.map { it.date to it.odometerKm }
            val overdue = buildAttentionItems(
                reminders = vRem,
                categories = maintCats,
                intervals = vIntervals,
                records = vMaint,
                documents = vDocs,
                insuranceNextDueDate = v.insuranceNextDueDate,
                currentOdoKm = maxOdo,
                kmPerDay = averageKmPerDay(vReadings)
            ).count { it.severity == AttentionSeverity.OVERDUE }
            v.id to VehicleSummaryMeta(odometerKm = maxOdo, overdueCount = overdue)
        }
}
