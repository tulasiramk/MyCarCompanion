package com.carcoststats.app.domain.costs

import java.text.NumberFormat
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import com.carcoststats.app.data.catalogue.AccountingClassification
import com.carcoststats.app.data.maintenance.MaintenanceRecord
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.data.model.DisplayUnits
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.ValuationBasis
import com.carcoststats.app.data.model.inDateRange
import com.carcoststats.app.data.trips.Trip
import com.carcoststats.app.domain.depreciation.DepreciationAssumptions
import com.carcoststats.app.domain.depreciation.depreciationBasePrice
import com.carcoststats.app.domain.depreciation.estimatedValueAt
import com.carcoststats.app.domain.depreciation.resolveAgeStartDate
import com.carcoststats.app.domain.depreciation.vehicleAgeYears

/**
 * Standardized metric names, descriptions, and formatting helpers used across every screen and report.
 */
object VehicleCostStandard {
    const val RUNNING_COST = "Running Cost"
    const val RUNNING_COST_PER_KM = "Running Cost / KM"

    const val NET_OWNERSHIP_COST = "Net Ownership Cost"
    const val NET_OWNERSHIP_COST_PER_KM = "Net Ownership Cost / KM"

    const val TCO = "Total Cost of Ownership (TCO)"
    const val TCO_SHORT = "TCO"
    const val TCO_PER_KM = "TCO / KM"


    data class MetricDefinition(
        val name: String,
        val perKmName: String,
        val summary: String,
        val formula: String
    )

    val DEFINITIONS = listOf(
        MetricDefinition(
            name = RUNNING_COST,
            perKmName = RUNNING_COST_PER_KM,
            summary = "Direct operating and maintenance expenses for driving the vehicle.",
            formula = "Fuel + Maintenance + Periodic Service + Repairs + Spare Parts (+ optional Parking & Tolls)"
        ),
        MetricDefinition(
            name = NET_OWNERSHIP_COST,
            perKmName = NET_OWNERSHIP_COST_PER_KM,
            summary = "Actual net cash expenditure to acquire, finance, maintain, and own the vehicle after resale proceeds and carpool income.",
            formula = "Purchase Cost + Loan Interest + Running Cost + Insurance + Road Tax/Other + Accessories − Resale Value − Carpool Income"
        ),
        MetricDefinition(
            name = TCO,
            perKmName = TCO_PER_KM,
            summary = "Economic cost of owning and operating the vehicle over the selected reporting period.",
            formula = "Depreciation + Loan Interest + Running Cost + Insurance + Road Tax/Other + Accessories"
        )
    )

    fun formatInr(amount: Double, symbol: String = "₹"): String {
        val nf = NumberFormat.getNumberInstance(DisplayUnits.numberLocale()).apply {
            maximumFractionDigits = 0
            minimumFractionDigits = 0
        }
        return "$symbol${nf.format(amount)}"
    }

    fun formatInrDecimal(amount: Double, symbol: String = "₹"): String {
        val nf = NumberFormat.getNumberInstance(DisplayUnits.numberLocale()).apply {
            maximumFractionDigits = 2
            minimumFractionDigits = 2
        }
        return "$symbol${nf.format(amount)}"
    }

    fun formatPerKm(value: Double?, symbol: String = "₹"): String =
        if (value == null || value.isNaN() || value.isInfinite()) "N/A"
        else "${formatInrDecimal(value, symbol)}/km"
}

/**
 * User-configurable options for optional cost components (Parking/Tolls in Running Cost,
 * Registration in Depreciation).
 */
data class VehicleCostOptions(
    val includeParkingInRunning: Boolean = true,
    val includeTollsInRunning: Boolean = true,
    val includeRegistrationInDepreciation: Boolean = true
)

/**
 * Unified output of [VehicleCostCalculator] for a vehicle (lifetime or a selected [DateRange]).
 */
data class VehicleCostSummary(
    val distanceKm: Int,
    val purchaseCost: Double,
    val loanInterest: Double,
    val runningCost: Double,
    val insuranceCost: Double,
    val roadTaxAndOtherCost: Double,
    val accessoriesCost: Double,
    val otherOwnershipExpenses: Double,
    val parkingCost: Double,
    val tollCost: Double,
    val depreciation: Double,
    val resaleValue: Double,
    val carpoolIncome: Double = 0.0,
    val recoveryIncome: Double = 0.0,
    val excludedCost: Double = 0.0,
    val netOwnershipCost: Double,
    val tco: Double,
    val runningCostPerKm: Double?,
    val netOwnershipCostPerKm: Double?,
    val tcoPerKm: Double?
)

/**
 * Single centralized financial calculation engine for all screens, charts, and reports.
 */
object VehicleCostCalculator {

    fun calculate(
        profile: CarProfile,
        fuelLogs: List<FuelLog>,
        expenseLogs: List<ExpenseLog>,
        assumptions: DepreciationAssumptions = DepreciationAssumptions(),
        options: VehicleCostOptions = VehicleCostOptions(),
        range: DateRange = DateRange.ALL,
        today: LocalDate = LocalDate.now(),
        maintenanceRecords: List<MaintenanceRecord> = emptyList(),
        trips: List<Trip> = emptyList()
    ): VehicleCostSummary {
        val filteredFuel = fuelLogs.filter { inDateRange(it.date, range, today) }
        val filteredExpenses = expenseLogs.filter { inDateRange(it.date, range, today) }
        val filteredMaint = maintenanceRecords.filter { inDateRange(it.date, range, today) }
        val filteredTrips = trips.filter { inDateRange(it.startDate, range, today) }
        val carpoolIncome = filteredTrips.sumOf { it.carpoolIncome.coerceAtLeast(0.0) }

        val distanceKm = calculateDistanceKm(
            profile = profile,
            allFuelLogs = fuelLogs,
            allExpenseLogs = expenseLogs,
            periodFuelLogs = filteredFuel,
            periodExpenseLogs = filteredExpenses,
            range = range,
            today = today,
            allMaintenance = maintenanceRecords,
            periodMaintenance = filteredMaint
        )

        val fuelCost = filteredFuel.sumOf { it.totalCost }
        val classified = filteredExpenses.map { it to classifyExpense(it, options) }
        val runningEntries = classified.filter { it.second == AccountingClassification.RUNNING_COST }.map { it.first }
        val ownershipEntries = classified.filter { it.second == AccountingClassification.OWNERSHIP_COST }.map { it.first }
        val incomeEntries = classified.filter { it.second == AccountingClassification.INCOME_RECOVERY }.map { it.first }
        val excludedEntries = classified.filter { it.second == AccountingClassification.EXCLUDED_NON_VEHICLE }.map { it.first }

        val parkingCost = filteredExpenses.filter { it.category == ExpenseCategory.PARKING }.sumOf { it.cost }
        val tollCost = filteredExpenses.filter { it.category == ExpenseCategory.TOLL }.sumOf { it.cost }

        val runningCost = fuelCost + runningEntries.sumOf { it.cost.coerceAtLeast(0.0) }
        val insuranceCost = ownershipEntries.filter { it.category == ExpenseCategory.INSURANCE }.sumOf { it.cost }
        val accessoriesExpenseCost = ownershipEntries.filter { it.category == ExpenseCategory.ACCESSORIES }.sumOf { it.cost }
        val roadTaxAndOtherCost = ownershipEntries.filter { it.category == ExpenseCategory.OTHER }.sumOf { it.cost }
        val otherOwnershipExpenses = ownershipEntries
            .filter {
                it.category != ExpenseCategory.INSURANCE &&
                    it.category != ExpenseCategory.ACCESSORIES &&
                    it.category != ExpenseCategory.OTHER
            }
            .sumOf { it.cost }
        val uncountedParkingAndTolls = 0.0

        val loggedRecoveries = incomeEntries.sumOf { it.cost.coerceAtLeast(0.0) }
        val recoveryIncome = carpoolIncome + loggedRecoveries
        val excludedCost = excludedEntries.sumOf { it.cost.coerceAtLeast(0.0) }

        // Purchase cost: full acquisition price (loan principal is never added separately)
        val purchaseCost = profile.totalPurchaseCost
        val totalAccessories = accessoriesExpenseCost

        val lifetimeInterest = profile.calculateEmiInterestPaid()
        val periodFraction = periodFractionOfOwnership(profile.purchaseDate, range, today)
        val loanInterest = if (range == DateRange.ALL) lifetimeInterest else lifetimeInterest * periodFraction

        val lifetimeDistance = calculateDistanceKm(
            profile = profile,
            allFuelLogs = fuelLogs,
            allExpenseLogs = expenseLogs,
            periodFuelLogs = fuelLogs,
            periodExpenseLogs = expenseLogs,
            range = DateRange.ALL,
            today = today,
            allMaintenance = maintenanceRecords,
            periodMaintenance = maintenanceRecords
        )

        val (depreciation, resaleValue) = calculateDepreciationAndResale(
            profile = profile,
            assumptions = assumptions,
            options = options,
            lifetimeDistance = lifetimeDistance,
            range = range,
            today = today
        )

        val ownershipExtras = insuranceCost + roadTaxAndOtherCost + totalAccessories +
            otherOwnershipExpenses + uncountedParkingAndTolls

        // Net Ownership Cost = Purchase/Depreciation + Loan Interest + Running Cost + Ownership Extras - Resale Value - Recoveries
        val netOwnershipCost = if (range == DateRange.ALL) {
            purchaseCost + loanInterest + runningCost + ownershipExtras - resaleValue - recoveryIncome
        } else {
            // For partial periods, net economic outlay mirrors TCO less eligible income/recoveries
            depreciation + loanInterest + runningCost + ownershipExtras - recoveryIncome
        }

        // TCO = Depreciation + Loan Interest + Running Cost + Ownership Extras (no purchase cost, no resale deduction)
        val tco = depreciation + loanInterest + runningCost + ownershipExtras



        val dist = distanceKm.takeIf { it > 0 }?.toDouble()
        return VehicleCostSummary(
            distanceKm = distanceKm,
            purchaseCost = purchaseCost,
            loanInterest = loanInterest,
            runningCost = runningCost,
            insuranceCost = insuranceCost,
            roadTaxAndOtherCost = roadTaxAndOtherCost,
            accessoriesCost = totalAccessories,
            otherOwnershipExpenses = otherOwnershipExpenses,
            parkingCost = parkingCost,
            tollCost = tollCost,
            depreciation = depreciation,
            resaleValue = resaleValue,
            carpoolIncome = carpoolIncome,
            recoveryIncome = recoveryIncome,
            excludedCost = excludedCost,
            netOwnershipCost = netOwnershipCost,
            tco = tco,
            runningCostPerKm = dist?.let { runningCost / it },
            netOwnershipCostPerKm = dist?.let { netOwnershipCost / it },
            tcoPerKm = dist?.let { tco / it }
        )
    }

    /**
     * Single central expense classifier used across all screens, summaries, and reports.
     * Uses explicit catalogue classification when present, falling back deterministically
     * to legacy [ExpenseCategory] rules for older records.
     */
    fun classifyExpense(
        log: ExpenseLog,
        options: VehicleCostOptions = VehicleCostOptions()
    ): AccountingClassification {
        val explicit = runCatching {
            if (log.accountingClass.isNotBlank()) AccountingClassification.valueOf(log.accountingClass) else null
        }.getOrNull()
        if (explicit != null) {
            if (explicit == AccountingClassification.RUNNING_COST) {
                if (log.category == ExpenseCategory.PARKING && !options.includeParkingInRunning) {
                    return AccountingClassification.OWNERSHIP_COST
                }
                if (log.category == ExpenseCategory.TOLL && !options.includeTollsInRunning) {
                    return AccountingClassification.OWNERSHIP_COST
                }
            }
            return explicit
        }
        return when (log.category) {
            ExpenseCategory.SERVICE,
            ExpenseCategory.MAINTENANCE,
            ExpenseCategory.SPARES,
            ExpenseCategory.REPAIR,
            ExpenseCategory.FINES -> AccountingClassification.RUNNING_COST
            ExpenseCategory.PARKING -> if (options.includeParkingInRunning) AccountingClassification.RUNNING_COST else AccountingClassification.OWNERSHIP_COST
            ExpenseCategory.TOLL -> if (options.includeTollsInRunning) AccountingClassification.RUNNING_COST else AccountingClassification.OWNERSHIP_COST
            ExpenseCategory.INSURANCE,
            ExpenseCategory.ACCESSORIES,
            ExpenseCategory.OTHER -> AccountingClassification.OWNERSHIP_COST
            ExpenseCategory.FOOD,
            ExpenseCategory.ACCOMMODATION -> AccountingClassification.EXCLUDED_NON_VEHICLE
        }
    }

    private fun calculateDistanceKm(
        profile: CarProfile,
        allFuelLogs: List<FuelLog>,
        allExpenseLogs: List<ExpenseLog>,
        periodFuelLogs: List<FuelLog>,
        periodExpenseLogs: List<ExpenseLog>,
        range: DateRange,
        today: LocalDate = LocalDate.now(),
        allMaintenance: List<MaintenanceRecord> = emptyList(),
        periodMaintenance: List<MaintenanceRecord> = emptyList()
    ): Int {
        if (range == DateRange.ALL) {
            val maxFuel = allFuelLogs.maxOfOrNull { it.odometerKm } ?: 0
            val maxExp = allExpenseLogs.maxOfOrNull { it.odometerKm } ?: 0
            val maxMaint = allMaintenance.maxOfOrNull { it.odometerKm } ?: 0
            val currentOdo = maxOf(profile.initialOdometerKm, maxFuel, maxExp, maxMaint)
            return (currentOdo - profile.initialOdometerKm).coerceAtLeast(0)
        }
        val periodOdos = (
            periodFuelLogs.map { it.odometerKm } +
                periodExpenseLogs.map { it.odometerKm } +
                periodMaintenance.map { it.odometerKm }
            ).filter { it > 0 }
        if (periodOdos.isEmpty()) return 0
        val maxPeriodOdo = periodOdos.max()
        val minPeriodOdo = periodOdos.min()
        // Use the highest odometer strictly before the period as baseline when available
        val cutoff = rangeStartDate(range, today)
        val priorOdo = if (cutoff != null) {
            val prior = (
                allFuelLogs.filter { it.date.isNotBlank() && it.date < cutoff.toString() }.map { it.odometerKm } +
                    allExpenseLogs.filter { it.date.isNotBlank() && it.date < cutoff.toString() }.map { it.odometerKm } +
                    allMaintenance.filter { it.date.isNotBlank() && it.date < cutoff.toString() }.map { it.odometerKm }
                ).filter { it > 0 }
            prior.maxOrNull() ?: maxOf(profile.initialOdometerKm, minPeriodOdo)
        } else {
            minPeriodOdo
        }
        return (maxPeriodOdo - priorOdo).coerceAtLeast(0)
    }

    private fun rangeStartDate(range: DateRange, today: LocalDate = LocalDate.now()): LocalDate? = when (range) {
        DateRange.DAYS_30 -> today.minusDays(30)
        DateRange.MONTHS_3 -> today.minusMonths(3)
        DateRange.THIS_YEAR -> today.withDayOfYear(1)
        DateRange.LAST_YEAR -> LocalDate.of(today.year - 1, 1, 1)
        DateRange.ALL -> null
    }

    private fun rangeEndDate(range: DateRange, today: LocalDate): LocalDate = when (range) {
        DateRange.LAST_YEAR -> LocalDate.of(today.year - 1, 12, 31)
        else -> today
    }

    private fun periodYears(purchaseDate: String, range: DateRange, today: LocalDate): Double {
        val purchase = runCatching { LocalDate.parse(purchaseDate) }.getOrNull()
        val totalDays = purchase?.let { ChronoUnit.DAYS.between(it, today).coerceAtLeast(0L) } ?: 0L
        if (range == DateRange.ALL) return totalDays / 365.25
        val start = rangeStartDate(range, today) ?: return totalDays / 365.25
        val end = rangeEndDate(range, today)
        val effectiveStart = if (purchase != null && purchase.isAfter(start)) purchase else start
        return ChronoUnit.DAYS.between(effectiveStart, end).coerceAtLeast(0L) / 365.25
    }

    private fun periodFractionOfOwnership(purchaseDate: String, range: DateRange, today: LocalDate): Double {
        if (range == DateRange.ALL) return 1.0
        val totalYears = periodYears(purchaseDate, DateRange.ALL, today)
        if (totalYears <= 0.0) return 0.0
        val partYears = periodYears(purchaseDate, range, today)
        return (partYears / totalYears).coerceIn(0.0, 1.0)
    }

    private fun calculateDepreciationAndResale(
        profile: CarProfile,
        assumptions: DepreciationAssumptions,
        options: VehicleCostOptions,
        lifetimeDistance: Int,
        range: DateRange,
        today: LocalDate
    ): Pair<Double, Double> {
        val acquisitionBase = depreciationBasePrice(profile, options.includeRegistrationInDepreciation)
        val historicalBase = when (profile.valuationBasis) {
            ValuationBasis.CURRENT_ACQUISITION -> acquisitionBase
            ValuationBasis.ORIGINAL_PURCHASE -> if (profile.originalPurchasePrice > 0) profile.originalPurchasePrice else acquisitionBase
            ValuationBasis.AUTO -> if (profile.isUsedPurchase && profile.originalPurchasePrice > 0) profile.originalPurchasePrice else acquisitionBase
        }
        val startDate = resolveAgeStartDate(profile, assumptions)?.toString() ?: profile.purchaseDate
        val totalAge = vehicleAgeYears(profile, assumptions, today) ?: 0.0
        if (profile.estimatedResaleValue > 0 && profile.totalPurchaseCost > 0) {
            val lifetimeDep = (profile.totalPurchaseCost - profile.estimatedResaleValue).coerceAtLeast(0.0)
            val periodDep = if (range == DateRange.ALL) lifetimeDep else lifetimeDep * periodFractionOfOwnership(profile.purchaseDate, range, today)
            return periodDep to profile.estimatedResaleValue
        }
        if (historicalBase <= 0.0) return 0.0 to 0.0
        val a = assumptions.sanitized()
        val endValue = estimatedValueAt(historicalBase, totalAge, a, lifetimeDistance)
        val resale = endValue * a.averageFactor
        if (range == DateRange.ALL) {
            val dep = if (profile.isUsedPurchase && acquisitionBase > 0 && profile.originalPurchasePrice > 0) {
                (acquisitionBase - endValue).coerceAtLeast(0.0)
            } else {
                (historicalBase - endValue).coerceAtLeast(0.0)
            }
            return dep to resale
        }
        val periodAge = periodYears(startDate, range, today)
        val startAge = (totalAge - periodAge).coerceAtLeast(0.0)
        val startKm = if (totalAge > 0) (lifetimeDistance * (startAge / totalAge)).toInt() else 0
        val startValue = estimatedValueAt(historicalBase, startAge, a, startKm)
        return (startValue - endValue).coerceAtLeast(0.0) to resale
    }
}
