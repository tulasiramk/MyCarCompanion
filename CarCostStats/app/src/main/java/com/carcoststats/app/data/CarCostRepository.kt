package com.carcoststats.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

data class CarCostDataState(
    val vehicles: List<CarProfile> = listOf(CarProfile()),
    val activeVehicleId: Long = 1L,
    val carProfile: CarProfile = CarProfile(),
    val fuelLogs: List<FuelLogWithEconomy> = emptyList(),
    val expenseLogs: List<ExpenseLog> = emptyList(),
    val reminders: List<ReminderItem> = emptyList(),
    val stats: DashboardStats = DashboardStats()
)

class CarCostRepository(private val dbHelper: CarCostDatabaseHelper) {

    private val _state = MutableStateFlow(CarCostDataState())
    val state: StateFlow<CarCostDataState> = _state.asStateFlow()

    private var currentVehicleId: Long = 1L

    suspend fun refresh(vehicleId: Long = currentVehicleId) = withContext(Dispatchers.IO) {
        val vehicles = dbHelper.getAllVehicles()
        val active = vehicles.find { it.id == vehicleId } ?: vehicles.first()
        currentVehicleId = active.id

        val rawFuel = dbHelper.getFuelLogsForVehicle(active.id)
        val expenses = dbHelper.getExpenseLogsForVehicle(active.id)
        val reminders = dbHelper.getRemindersForVehicle(active.id)

        val fuelWithEconomy = computeFuelEconomy(rawFuel)
        val stats = computeStats(active, fuelWithEconomy, expenses)

        _state.value = CarCostDataState(
            vehicles = vehicles,
            activeVehicleId = active.id,
            carProfile = active,
            fuelLogs = fuelWithEconomy,
            expenseLogs = expenses,
            reminders = reminders,
            stats = stats
        )
    }

    suspend fun switchVehicle(vehicleId: Long) {
        refresh(vehicleId)
    }

    suspend fun addVehicle(name: String): Long {
        val newId = withContext(Dispatchers.IO) { dbHelper.insertNewVehicle(name) }
        refresh(newId)
        return newId
    }

    suspend fun saveCarProfile(profile: CarProfile) {
        withContext(Dispatchers.IO) { dbHelper.saveCarProfile(profile.copy(id = currentVehicleId)) }
        refresh(currentVehicleId)
    }

    suspend fun addFuelLog(log: FuelLog) {
        withContext(Dispatchers.IO) { dbHelper.insertFuelLog(log.copy(vehicleId = currentVehicleId)) }
        refresh(currentVehicleId)
    }

    suspend fun deleteFuelLog(id: Long) {
        withContext(Dispatchers.IO) { dbHelper.deleteFuelLog(id) }
        refresh(currentVehicleId)
    }

    suspend fun addExpenseLog(log: ExpenseLog) {
        withContext(Dispatchers.IO) { dbHelper.insertExpenseLog(log.copy(vehicleId = currentVehicleId)) }
        refresh(currentVehicleId)
    }

    suspend fun deleteExpenseLog(id: Long) {
        withContext(Dispatchers.IO) { dbHelper.deleteExpenseLog(id) }
        refresh(currentVehicleId)
    }

    suspend fun addReminder(item: ReminderItem) {
        withContext(Dispatchers.IO) { dbHelper.insertReminder(item.copy(vehicleId = currentVehicleId)) }
        refresh(currentVehicleId)
    }

    suspend fun deleteReminder(id: Long) {
        withContext(Dispatchers.IO) { dbHelper.deleteReminder(id) }
        refresh(currentVehicleId)
    }

    suspend fun clearAllLogs() {
        withContext(Dispatchers.IO) { dbHelper.clearLogsForVehicle(currentVehicleId) }
        refresh(currentVehicleId)
    }

    suspend fun restoreBackup(payload: BackupPayload) {
        withContext(Dispatchers.IO) {
            dbHelper.clearLogsForVehicle(currentVehicleId)
            dbHelper.saveCarProfile(payload.carProfile.copy(id = currentVehicleId))
            payload.fuelLogs.forEach { dbHelper.insertFuelLog(it.copy(vehicleId = currentVehicleId)) }
            payload.expenseLogs.forEach { dbHelper.insertExpenseLog(it.copy(vehicleId = currentVehicleId)) }
            payload.reminders.forEach { dbHelper.insertReminder(it.copy(vehicleId = currentVehicleId)) }
        }
        refresh(currentVehicleId)
    }

    private fun computeFuelEconomy(logsDesc: List<FuelLog>): List<FuelLogWithEconomy> {
        if (logsDesc.isEmpty()) return emptyList()
        val asc = logsDesc.sortedWith(compareBy<FuelLog> { it.odometerKm }.thenBy { it.date }.thenBy { it.id })
        val resultAsc = mutableListOf<FuelLogWithEconomy>()

        var lastFullTankOdo: Int? = null
        var accumulatedLiters = 0.0

        for (i in asc.indices) {
            val current = asc[i]
            val prevOdo = if (i > 0) asc[i - 1].odometerKm else null
            val deltaSincePrev = prevOdo?.let { (current.odometerKm - it).coerceAtLeast(0) }

            var economy: Double? = null
            if (lastFullTankOdo == null) {
                if (current.isFullTank) {
                    lastFullTankOdo = current.odometerKm
                    accumulatedLiters = 0.0
                }
            } else {
                accumulatedLiters += current.liters
                if (current.isFullTank && accumulatedLiters > 0.0 && current.odometerKm > lastFullTankOdo) {
                    val dist = current.odometerKm - lastFullTankOdo
                    economy = dist / accumulatedLiters
                    lastFullTankOdo = current.odometerKm
                    accumulatedLiters = 0.0
                }
            }

            resultAsc.add(
                FuelLogWithEconomy(
                    log = current,
                    distanceSincePreviousKm = deltaSincePrev,
                    economyKmPerLiter = economy
                )
            )
        }
        return resultAsc.reversed()
    }

    private fun computeStats(
        profile: CarProfile,
        fuelLogs: List<FuelLogWithEconomy>,
        expenses: List<ExpenseLog>
    ): DashboardStats {
        val maxFuelOdo = fuelLogs.maxOfOrNull { it.log.odometerKm } ?: 0
        val maxExpOdo = expenses.maxOfOrNull { it.odometerKm } ?: 0
        val currentOdo = maxOf(profile.initialOdometerKm, maxFuelOdo, maxExpOdo)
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

        val validEconomies = fuelLogs.mapNotNull { it.economyKmPerLiter }
        val latestEconomy = validEconomies.firstOrNull()
        val avgEconomy = if (validEconomies.isNotEmpty()) {
            validEconomies.average()
        } else if (totalDistance > 0 && totalFuelLiters > 0) {
            totalDistance / totalFuelLiters
        } else {
            0.0
        }

        val depreciation = if (profile.estimatedResaleValue > 0 && profile.totalPurchaseCost > 0) {
            (profile.totalPurchaseCost - profile.estimatedResaleValue).coerceAtLeast(0.0)
        } else 0.0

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
                MonthlyCostSummary(
                    monthKey = mk,
                    fuelCost = pair.first,
                    maintenanceCost = pair.second,
                    totalCost = pair.first + pair.second
                )
            }

        return DashboardStats(
            currentOdometerKm = currentOdo,
            totalDistanceKm = totalDistance,
            totalPurchaseCost = profile.totalPurchaseCost,
            totalFuelCost = totalFuelCost,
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
            averageFuelEconomyKmPerL = avgEconomy,
            latestFuelEconomyKmPerL = latestEconomy,
            estimatedDepreciation = depreciation,
            totalLoanPaid = profile.totalLoanPaid,
            monthlyBreakdown = monthlyBreakdown
        )
    }

    fun buildCsvSummary(): String {
        val s = _state.value
        val sb = StringBuilder()
        sb.appendLine("Type,Date,OdometerKm,CategoryOrStation,TitleOrNotes,Liters,Cost(${s.carProfile.currencySymbol})")
        s.fuelLogs.forEach { item ->
            val l = item.log
            sb.appendLine("FUEL,${l.date},${l.odometerKm},\"${l.station}\",\"${l.notes}\",${l.liters},${l.totalCost}")
        }
        s.expenseLogs.forEach { e ->
            sb.appendLine("${e.category.name},${e.date},${e.odometerKm},\"${e.vendor}\",\"${e.title}\",0,${e.cost}")
        }
        return sb.toString()
    }
}
