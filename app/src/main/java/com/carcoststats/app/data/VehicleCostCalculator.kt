package com.carcoststats.app.data

import java.text.NumberFormat
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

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

    const val TRUE_COST = "True Cost of Ownership"
    const val TRUE_COST_PER_KM = "True Cost / KM"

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
            summary = "Actual net cash expenditure to acquire, finance, maintain, and own the vehicle after resale proceeds.",
            formula = "Purchase Cost + Loan Interest + Running Cost + Insurance + Road Tax/Other + Accessories − Resale Value"
        ),
        MetricDefinition(
            name = TCO,
            perKmName = TCO_PER_KM,
            summary = "Economic cost of owning and operating the vehicle over the selected reporting period.",
            formula = "Depreciation + Loan Interest + Running Cost + Insurance + Road Tax/Other + Accessories"
        ),
        MetricDefinition(
            name = TRUE_COST,
            perKmName = TRUE_COST_PER_KM,
            summary = "Broadest economic measure adding optional opportunity cost of capital to TCO.",
            formula = "TCO + Optional Opportunity Cost of Capital"
        )
    )

    fun formatInr(amount: Double, symbol: String = "₹"): String {
        val nf = NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
            maximumFractionDigits = 0
            minimumFractionDigits = 0
        }
        return "$symbol${nf.format(amount)}"
    }

    fun formatInrDecimal(amount: Double, symbol: String = "₹"): String {
        val nf = NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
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
 * Opportunity Cost of Capital in True Cost of Ownership).
 */
data class VehicleCostOptions(
    val includeParkingInRunning: Boolean = true,
    val includeTollsInRunning: Boolean = true,
    val includeOpportunityCost: Boolean = false,
    val opportunityCostRatePercent: Double = 7.0,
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
    val opportunityCost: Double,
    val netOwnershipCost: Double,
    val tco: Double,
    val trueCost: Double,
    val runningCostPerKm: Double?,
    val netOwnershipCostPerKm: Double?,
    val tcoPerKm: Double?,
    val trueCostPerKm: Double?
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
        today: LocalDate = LocalDate.now()
    ): VehicleCostSummary {
        val filteredFuel = fuelLogs.filter { inDateRange(it.date, range, today) }
        val filteredExpenses = expenseLogs.filter { inDateRange(it.date, range, today) }

        val distanceKm = calculateDistanceKm(
            profile = profile,
            allFuelLogs = fuelLogs,
            allExpenseLogs = expenseLogs,
            periodFuelLogs = filteredFuel,
            periodExpenseLogs = filteredExpenses,
            range = range
        )

        val fuelCost = filteredFuel.sumOf { it.totalCost }
        val serviceCost = filteredExpenses.filter { it.category == ExpenseCategory.SERVICE }.sumOf { it.cost }
        val maintenanceCost = filteredExpenses.filter { it.category == ExpenseCategory.MAINTENANCE }.sumOf { it.cost }
        val sparesCost = filteredExpenses.filter { it.category == ExpenseCategory.SPARES }.sumOf { it.cost }
        val repairCost = filteredExpenses.filter { it.category == ExpenseCategory.REPAIR }.sumOf { it.cost }
        val parkingCost = filteredExpenses.filter { it.category == ExpenseCategory.PARKING }.sumOf { it.cost }
        val tollCost = filteredExpenses.filter { it.category == ExpenseCategory.TOLL }.sumOf { it.cost }
        val insuranceCost = filteredExpenses.filter { it.category == ExpenseCategory.INSURANCE }.sumOf { it.cost }
        val accessoriesExpenseCost = filteredExpenses.filter { it.category == ExpenseCategory.ACCESSORIES }.sumOf { it.cost }
        val roadTaxAndOtherCost = filteredExpenses.filter { it.category == ExpenseCategory.OTHER }.sumOf { it.cost }
        val otherOwnershipExpenses = filteredExpenses
            .filter {
                it.category == ExpenseCategory.FINES ||
                    it.category == ExpenseCategory.FOOD ||
                    it.category == ExpenseCategory.ACCOMMODATION
            }
            .sumOf { it.cost }

        val runningCost = fuelCost + serviceCost + maintenanceCost + sparesCost + repairCost +
            (if (options.includeParkingInRunning) parkingCost else 0.0) +
            (if (options.includeTollsInRunning) tollCost else 0.0)

        val uncountedParkingAndTolls =
            (if (options.includeParkingInRunning) 0.0 else parkingCost) +
                (if (options.includeTollsInRunning) 0.0 else tollCost)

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
            range = DateRange.ALL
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

        // Net Ownership Cost = Purchase Cost + Loan Interest + Running Cost + Ownership Extras - Resale Value
        val netOwnershipCost = if (range == DateRange.ALL) {
            purchaseCost + loanInterest + runningCost + ownershipExtras - resaleValue
        } else {
            // For partial periods, net economic outlay mirrors TCO (since full purchase - resale is lifetime)
            depreciation + loanInterest + runningCost + ownershipExtras
        }

        // TCO = Depreciation + Loan Interest + Running Cost + Ownership Extras (no purchase cost, no resale deduction)
        val tco = depreciation + loanInterest + runningCost + ownershipExtras

        // Opportunity Cost of Capital (optional, 0 when disabled)
        val opportunityCost = if (options.includeOpportunityCost && options.opportunityCostRatePercent > 0.0) {
            val capital = if (purchaseCost > 0.0) purchaseCost else depreciationBasePrice(profile, options.includeRegistrationInDepreciation)
            val years = periodYears(profile.purchaseDate, range, today)
            (capital * (options.opportunityCostRatePercent.coerceIn(0.0, 50.0) / 100.0) * years).coerceAtLeast(0.0)
        } else 0.0

        val trueCost = tco + opportunityCost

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
            opportunityCost = opportunityCost,
            netOwnershipCost = netOwnershipCost,
            tco = tco,
            trueCost = trueCost,
            runningCostPerKm = dist?.let { runningCost / it },
            netOwnershipCostPerKm = dist?.let { netOwnershipCost / it },
            tcoPerKm = dist?.let { tco / it },
            trueCostPerKm = dist?.let { trueCost / it }
        )
    }

    private fun calculateDistanceKm(
        profile: CarProfile,
        allFuelLogs: List<FuelLog>,
        allExpenseLogs: List<ExpenseLog>,
        periodFuelLogs: List<FuelLog>,
        periodExpenseLogs: List<ExpenseLog>,
        range: DateRange
    ): Int {
        if (range == DateRange.ALL) {
            val maxFuel = allFuelLogs.maxOfOrNull { it.odometerKm } ?: 0
            val maxExp = allExpenseLogs.maxOfOrNull { it.odometerKm } ?: 0
            val currentOdo = maxOf(profile.initialOdometerKm, maxFuel, maxExp)
            return (currentOdo - profile.initialOdometerKm).coerceAtLeast(0)
        }
        val periodOdos = (periodFuelLogs.map { it.odometerKm } + periodExpenseLogs.map { it.odometerKm }).filter { it > 0 }
        if (periodOdos.isEmpty()) return 0
        val maxPeriodOdo = periodOdos.max()
        val minPeriodOdo = periodOdos.min()
        // Use the highest odometer strictly before the period as baseline when available
        val cutoff = rangeStartDate(range)
        val priorOdo = if (cutoff != null) {
            val prior = (allFuelLogs.filter { it.date.isNotBlank() && it.date < cutoff.toString() }.map { it.odometerKm } +
                allExpenseLogs.filter { it.date.isNotBlank() && it.date < cutoff.toString() }.map { it.odometerKm })
                .filter { it > 0 }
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
        val base = depreciationBasePrice(profile, options.includeRegistrationInDepreciation)
        val totalAge = vehicleAgeYears(profile.purchaseDate, today) ?: 0.0
        if (profile.estimatedResaleValue > 0 && profile.totalPurchaseCost > 0) {
            val lifetimeDep = (profile.totalPurchaseCost - profile.estimatedResaleValue).coerceAtLeast(0.0)
            val periodDep = if (range == DateRange.ALL) lifetimeDep else lifetimeDep * periodFractionOfOwnership(profile.purchaseDate, range, today)
            return periodDep to profile.estimatedResaleValue
        }
        if (base <= 0.0) return 0.0 to 0.0
        val a = assumptions.sanitized()
        val endValue = estimatedValueAt(base, totalAge, a, lifetimeDistance)
        val resale = endValue * (1.0 - a.resaleHaircutPercent / 100.0)
        if (range == DateRange.ALL) {
            return (base - endValue).coerceAtLeast(0.0) to resale
        }
        val periodAge = periodYears(profile.purchaseDate, range, today)
        val startAge = (totalAge - periodAge).coerceAtLeast(0.0)
        val startKm = if (totalAge > 0) (lifetimeDistance * (startAge / totalAge)).toInt() else 0
        val startValue = estimatedValueAt(base, startAge, a, startKm)
        return (startValue - endValue).coerceAtLeast(0.0) to resale
    }
}
