package com.carcoststats.app.data

import java.time.LocalDate
import kotlin.math.pow

enum class ExpenseCategory(val label: String) {
    SERVICE("Service"),
    MAINTENANCE("Maintenance"),
    SPARES("Spares"),
    REPAIR("Repair"),
    ACCESSORIES("Accessories"),
    INSURANCE("Insurance"),
    TOLL("Toll"),
    PARKING("Parking"),
    FINES("Fines / Challan"),
    FOOD("Food"),
    ACCOMMODATION("Accommodation"),
    OTHER("Tax / Other")
}

enum class InsuranceTermUnit(val label: String) {
    MONTHS("Months"),
    YEARS("Years")
}

enum class DateFormatOption(val label: String, val pattern: String) {
    ISO_YYYY_MM_DD("YYYY-MM-DD", "yyyy-MM-dd"),
    DMY_SLASH("DD/MM/YYYY", "dd/MM/yyyy"),
    MDY_SLASH("MM/DD/YYYY", "MM/dd/yyyy"),
    DMY_DASH("DD-MM-YYYY", "dd-MM-yyyy")
}

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class ReminderType(val label: String) {
    SERVICE("Service"),
    INSURANCE("Insurance"),
    PUC("PUC / Emission"),
    TYRES("Tyres / Alignment"),
    OTHER("Other")
}

data class CarProfile(
    val id: Long = 0L,
    val name: String = "My Car",
    val registrationNumber: String = "",
    val purchaseDate: String = LocalDate.now().toString(),
    val exShowroomPrice: Double = 0.0,
    val registrationAndTax: Double = 0.0,
    val initialInsurance: Double = 0.0,
    val accessoriesCost: Double = 0.0,
    val initialOdometerKm: Int = 0,
    val currencySymbol: String = "₹",
    // Reworked Loan / EMI & Depreciation
    val downPayment: Double = 0.0,
    val loanPrincipal: Double = 0.0,
    val annualInterestRate: Double = 0.0,
    val monthlyEmi: Double = 0.0,
    val emiMonthsTotal: Int = 0,
    val emiMonthsPaid: Int = 0,
    val estimatedResaleValue: Double = 0.0,
    // Flexible Insurance Renewal (Months / Years)
    val insuranceProvider: String = "",
    val insuranceTermValue: Int = 1,
    val insuranceTermUnit: InsuranceTermUnit = InsuranceTermUnit.YEARS,
    val insuranceLastDate: String = "",
    val insuranceNextDueDate: String = "",
    val insurancePremium: Double = 0.0
) {
    val totalPurchaseCost: Double
        get() = exShowroomPrice + registrationAndTax + initialInsurance + accessoriesCost

    val insuranceTermLabel: String
        get() = "$insuranceTermValue ${insuranceTermUnit.label.lowercase()}"

    val effectiveMonthlyEmi: Double
        get() {
            if (monthlyEmi > 0) return monthlyEmi
            if (loanPrincipal <= 0 || emiMonthsTotal <= 0) return 0.0
            val r = (annualInterestRate / 100.0) / 12.0
            if (r <= 0.0) return loanPrincipal / emiMonthsTotal
            val factor = (1.0 + r).pow(emiMonthsTotal)
            return loanPrincipal * r * factor / (factor - 1.0)
        }

    fun calculateEmiInterestPaid(): Double {
        val emi = effectiveMonthlyEmi
        if (emiMonthsPaid <= 0 || emi <= 0.0 || loanPrincipal <= 0.0) return 0.0
        val months = emiMonthsPaid.coerceAtMost(if (emiMonthsTotal > 0) emiMonthsTotal else emiMonthsPaid)
        val r = (annualInterestRate / 100.0) / 12.0
        if (r > 0.0) {
            var balance = loanPrincipal
            var interestPaid = 0.0
            for (m in 1..months) {
                if (balance <= 0.0) break
                val interest = balance * r
                val principalPart = (emi - interest).coerceAtLeast(0.0)
                interestPaid += interest
                balance = (balance - principalPart).coerceAtLeast(0.0)
            }
            return interestPaid
        }
        val totalPayable = emi * (if (emiMonthsTotal > 0) emiMonthsTotal else months)
        val totalInterest = (totalPayable - loanPrincipal).coerceAtLeast(0.0)
        return if (emiMonthsTotal > 0) (totalInterest / emiMonthsTotal) * months else 0.0
    }

    fun calculateRemainingLoanBalance(): Double {
        val emi = effectiveMonthlyEmi
        if (loanPrincipal <= 0.0) return 0.0
        if (emiMonthsPaid <= 0 || emi <= 0.0) return loanPrincipal
        val months = emiMonthsPaid.coerceAtMost(if (emiMonthsTotal > 0) emiMonthsTotal else emiMonthsPaid)
        val r = (annualInterestRate / 100.0) / 12.0
        if (r > 0.0) {
            var balance = loanPrincipal
            for (m in 1..months) {
                if (balance <= 0.0) break
                val interest = balance * r
                val principalPart = (emi - interest).coerceAtLeast(0.0)
                balance = (balance - principalPart).coerceAtLeast(0.0)
            }
            return balance
        }
        return (loanPrincipal - (emi * months)).coerceAtLeast(0.0)
    }

    val totalLoanPaid: Double
        get() = downPayment + (effectiveMonthlyEmi * emiMonthsPaid)
}

data class FuelLog(
    val id: Long = 0L,
    val vehicleId: Long = 1L,
    val date: String,
    val odometerKm: Int,
    val liters: Double,
    val totalCost: Double,
    val isFullTank: Boolean = true,
    val station: String = "",
    val notes: String = "",
    val receiptUri: String = ""
) {
    val pricePerLiter: Double
        get() = if (liters > 0) totalCost / liters else 0.0
}

data class FuelLogWithEconomy(
    val log: FuelLog,
    val distanceSincePreviousKm: Int?,
    val economyKmPerLiter: Double?,
    /** Number of fill-ups combined into [economyKmPerLiter] (more than 1 when partial fills were involved). */
    val fillsInSpan: Int = 1
)

data class ExpenseLog(
    val id: Long = 0L,
    val vehicleId: Long = 1L,
    val date: String,
    val odometerKm: Int,
    val category: ExpenseCategory,
    val title: String,
    val cost: Double,
    val vendor: String = "",
    val notes: String = "",
    val receiptUri: String = ""
)

data class ReminderItem(
    val id: Long = 0L,
    val vehicleId: Long = 1L,
    val title: String,
    val type: ReminderType = ReminderType.SERVICE,
    val dueDate: String = "",
    val dueOdometerKm: Int = 0,
    val notes: String = "",
    // Optional repeat: when marked done, the next due date / odometer is scheduled automatically
    val repeatEveryKm: Int = 0,
    val repeatEveryMonths: Int = 0
)

data class MonthlyCostSummary(
    val monthKey: String,
    val fuelCost: Double,
    val maintenanceCost: Double,
    val totalCost: Double
)

data class YearlyCostSummary(
    val year: String,
    val fuelCost: Double,
    val otherCost: Double
) {
    val totalCost: Double get() = fuelCost + otherCost
}

data class DashboardStats(
    val currentOdometerKm: Int = 0,
    val totalDistanceKm: Int = 0,
    val totalPurchaseCost: Double = 0.0,
    val totalFuelCost: Double = 0.0,
    val totalFuelLiters: Double = 0.0,
    val avgPricePerLiter: Double = 0.0,
    val latestPricePerLiter: Double? = null,
    val totalServiceCost: Double = 0.0,
    val totalMaintenanceCost: Double = 0.0,
    val totalSparesCost: Double = 0.0,
    val totalRepairCost: Double = 0.0,
    val totalAccessoriesCost: Double = 0.0,
    val totalInsuranceCost: Double = 0.0,
    val totalOtherCost: Double = 0.0,
    val totalTollCost: Double = 0.0,
    val totalParkingCost: Double = 0.0,
    val totalFinesCost: Double = 0.0,
    val totalFoodCost: Double = 0.0,
    val totalAccommodationCost: Double = 0.0,
    val totalEmiInterestCost: Double = 0.0,
    val averageFuelEconomyKmPerL: Double = 0.0,
    val latestFuelEconomyKmPerL: Double? = null,
    val estimatedDepreciation: Double = 0.0,
    val totalLoanPaid: Double = 0.0,
    val remainingLoanBalance: Double = 0.0,
    val monthlyBreakdown: List<MonthlyCostSummary> = emptyList(),
    val yearlyBreakdown: List<YearlyCostSummary> = emptyList()
) {
    val totalRunningCost: Double
        get() = totalFuelCost + totalServiceCost + totalMaintenanceCost + totalSparesCost +
            totalRepairCost + totalAccessoriesCost + totalInsuranceCost + totalOtherCost +
            totalTollCost + totalParkingCost + totalFinesCost + totalFoodCost + totalAccommodationCost +
            totalEmiInterestCost

    val totalOwnershipCost: Double
        get() = totalPurchaseCost + totalRunningCost

    val fuelCostPerKm: Double
        get() = if (totalDistanceKm > 0) totalFuelCost / totalDistanceKm else 0.0

    val runningCostPerKm: Double
        get() = if (totalDistanceKm > 0) totalRunningCost / totalDistanceKm else 0.0

    val totalCostPerKm: Double
        get() = if (totalDistanceKm > 0) totalOwnershipCost / totalDistanceKm else 0.0

    /** Running cost plus depreciation (purchase price minus resale value) per km driven. */
    val costPerKmAfterDepreciation: Double
        get() = if (totalDistanceKm > 0) (totalRunningCost + estimatedDepreciation) / totalDistanceKm else 0.0
}
