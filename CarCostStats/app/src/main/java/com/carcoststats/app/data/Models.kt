package com.carcoststats.app.data

import java.time.LocalDate

enum class ExpenseCategory(val label: String) {
    SERVICE("Service"),
    MAINTENANCE("Maintenance"),
    SPARES("Spares"),
    REPAIR("Repair"),
    ACCESSORIES("Accessories"),
    INSURANCE("Insurance"),
    OTHER("Tax / Other")
}

enum class InsuranceCycle(val label: String, val months: Long) {
    ANNUAL("Annual (12 mo)", 12L),
    BIANNUAL("Biannual (6 mo)", 6L)
}

enum class ReminderType(val label: String) {
    SERVICE("Service"),
    INSURANCE("Insurance"),
    PUC("PUC / Emission"),
    TYRES("Tyres / Alignment"),
    OTHER("Other")
}

data class CarProfile(
    val id: Long = 1L,
    val name: String = "My Car",
    val registrationNumber: String = "",
    val purchaseDate: String = LocalDate.now().toString(),
    val exShowroomPrice: Double = 0.0,
    val registrationAndTax: Double = 0.0,
    val initialInsurance: Double = 0.0,
    val accessoriesCost: Double = 0.0,
    val initialOdometerKm: Int = 0,
    val currencySymbol: String = "₹",
    // Loan / EMI & Depreciation
    val downPayment: Double = 0.0,
    val monthlyEmi: Double = 0.0,
    val emiMonthsTotal: Int = 0,
    val emiMonthsPaid: Int = 0,
    val estimatedResaleValue: Double = 0.0,
    // Insurance Renewal (Annual or Biannual)
    val insuranceProvider: String = "",
    val insuranceCycle: InsuranceCycle = InsuranceCycle.ANNUAL,
    val insuranceLastDate: String = "",
    val insuranceNextDueDate: String = "",
    val insurancePremium: Double = 0.0
) {
    val totalPurchaseCost: Double
        get() = exShowroomPrice + registrationAndTax + initialInsurance + accessoriesCost

    val totalLoanPaid: Double
        get() = downPayment + (monthlyEmi * emiMonthsPaid)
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
    val economyKmPerLiter: Double?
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
    val notes: String = ""
)

data class MonthlyCostSummary(
    val monthKey: String,
    val fuelCost: Double,
    val maintenanceCost: Double,
    val totalCost: Double
)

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
    val averageFuelEconomyKmPerL: Double = 0.0,
    val latestFuelEconomyKmPerL: Double? = null,
    val estimatedDepreciation: Double = 0.0,
    val totalLoanPaid: Double = 0.0,
    val monthlyBreakdown: List<MonthlyCostSummary> = emptyList()
) {
    val totalRunningCost: Double
        get() = totalFuelCost + totalServiceCost + totalMaintenanceCost + totalSparesCost + totalRepairCost + totalAccessoriesCost + totalInsuranceCost + totalOtherCost

    val totalOwnershipCost: Double
        get() = totalPurchaseCost + totalRunningCost

    val fuelCostPerKm: Double
        get() = if (totalDistanceKm > 0) totalFuelCost / totalDistanceKm else 0.0

    val runningCostPerKm: Double
        get() = if (totalDistanceKm > 0) totalRunningCost / totalDistanceKm else 0.0

    val totalCostPerKm: Double
        get() = if (totalDistanceKm > 0) totalOwnershipCost / totalDistanceKm else 0.0
}
