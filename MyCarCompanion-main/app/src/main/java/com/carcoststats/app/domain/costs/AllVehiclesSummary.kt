package com.carcoststats.app.domain.costs

data class AllVehiclesTotals(
    val vehicleCount: Int,
    val totalFuelCost: Double,
    val totalExpenseCost: Double,
    val totalSpend: Double,
    val totalDistanceKm: Int
)

fun computeAllVehiclesTotals(
    vehicleCount: Int,
    fuelCosts: List<Double>,
    expenseCosts: List<Double>,
    distancesKm: List<Int>
): AllVehiclesTotals {
    val fuel = fuelCosts.sum()
    val other = expenseCosts.sum()
    return AllVehiclesTotals(
        vehicleCount = vehicleCount,
        totalFuelCost = fuel,
        totalExpenseCost = other,
        totalSpend = fuel + other,
        totalDistanceKm = distancesKm.sum()
    )
}
