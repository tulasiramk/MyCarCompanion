package com.carcoststats.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

data class CarCostDataState(
    val hasVehicles: Boolean = false,
    val vehicles: List<CarProfile> = emptyList(),
    val activeVehicleId: Long = 0L,
    val carProfile: CarProfile = CarProfile(),
    val fuelLogs: List<FuelLogWithEconomy> = emptyList(),
    val expenseLogs: List<ExpenseLog> = emptyList(),
    val reminders: List<ReminderItem> = emptyList(),
    val stats: DashboardStats = DashboardStats()
)

class CarCostRepository(private val dbHelper: CarCostDatabaseHelper) {

    private val _state = MutableStateFlow(CarCostDataState())
    val state: StateFlow<CarCostDataState> = _state.asStateFlow()

    private var currentVehicleId: Long = 0L

    suspend fun refresh(vehicleId: Long = currentVehicleId) = withContext(Dispatchers.IO) {
        val vehicles = dbHelper.getAllVehicles()
        if (vehicles.isEmpty()) {
            currentVehicleId = 0L
            _state.value = CarCostDataState(hasVehicles = false)
            return@withContext
        }

        val active = vehicles.find { it.id == vehicleId } ?: vehicles.first()
        currentVehicleId = active.id

        val rawFuel = dbHelper.getFuelLogsForVehicle(active.id)
        val expenses = dbHelper.getExpenseLogsForVehicle(active.id)
        val reminders = dbHelper.getRemindersForVehicle(active.id)

        val fuelWithEconomy = computeFuelEconomy(rawFuel)
        val stats = computeStats(active, fuelWithEconomy, expenses)

        _state.value = CarCostDataState(
            hasVehicles = true,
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

    suspend fun addVehicle(profile: CarProfile): Long {
        val newId = withContext(Dispatchers.IO) { dbHelper.insertNewVehicle(profile) }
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

    suspend fun updateFuelLog(log: FuelLog) {
        withContext(Dispatchers.IO) { dbHelper.updateFuelLog(log.copy(vehicleId = currentVehicleId)) }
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

    suspend fun updateExpenseLog(log: ExpenseLog) {
        withContext(Dispatchers.IO) { dbHelper.updateExpenseLog(log.copy(vehicleId = currentVehicleId)) }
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

    suspend fun updateReminder(item: ReminderItem) {
        withContext(Dispatchers.IO) { dbHelper.updateReminder(item.copy(vehicleId = currentVehicleId)) }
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
            dbHelper.runInTransaction {
                if (payload.isLegacySingle) {
                    // Old single-car file: restore into the active car (or create it)
                    val v = payload.vehicles.first()
                    if (currentVehicleId == 0L) {
                        currentVehicleId = dbHelper.insertNewVehicle(v.carProfile)
                    } else {
                        dbHelper.clearLogsForVehicle(currentVehicleId)
                        dbHelper.saveCarProfile(v.carProfile.copy(id = currentVehicleId))
                    }
                    insertVehicleLogs(v, currentVehicleId)
                } else {
                    // Full backup: replaces everything with the vehicles in the file
                    dbHelper.wipeAll()
                    var firstId = 0L
                    payload.vehicles.forEachIndexed { index, v ->
                        val newId = dbHelper.insertNewVehicle(v.carProfile)
                        if (index == 0) firstId = newId
                        insertVehicleLogs(v, newId)
                    }
                    currentVehicleId = firstId
                }
            }
        }
        refresh(currentVehicleId)
    }

    private fun insertVehicleLogs(v: VehicleBackup, vehicleId: Long) {
        v.fuelLogs.forEach { dbHelper.insertFuelLog(it.copy(vehicleId = vehicleId)) }
        v.expenseLogs.forEach { dbHelper.insertExpenseLog(it.copy(vehicleId = vehicleId)) }
        v.reminders.forEach { dbHelper.insertReminder(it.copy(vehicleId = vehicleId)) }
    }

    suspend fun importCsv(csvText: String): Pair<Int, Int> {
        var addedFuel = 0
        var addedExpenses = 0
        withContext(Dispatchers.IO) {
            if (currentVehicleId == 0L) {
                currentVehicleId = dbHelper.insertNewVehicle(CarProfile(name = "Imported Car"))
            }
            val lines = csvText.lines().map { it.trim() }.filter { it.isNotEmpty() }
            for (i in 1 until lines.size) {
                val cols = parseCsvLine(lines[i])
                if (cols.size < 7) continue
                val type = cols[0].uppercase()
                val date = cols[1]
                val odo = cols[2].toIntOrNull() ?: 0
                val vendorOrStation = cols[3]
                val titleOrNotes = cols[4]
                val liters = cols[5].toDoubleOrNull() ?: 0.0
                val cost = cols[6].toDoubleOrNull() ?: 0.0

                if (type == "FUEL") {
                    dbHelper.insertFuelLog(
                        FuelLog(
                            vehicleId = currentVehicleId,
                            date = date,
                            odometerKm = odo,
                            liters = liters,
                            totalCost = cost,
                            isFullTank = true,
                            station = vendorOrStation,
                            notes = titleOrNotes
                        )
                    )
                    addedFuel++
                } else {
                    val cat = runCatching { ExpenseCategory.valueOf(type) }.getOrDefault(ExpenseCategory.OTHER)
                    dbHelper.insertExpenseLog(
                        ExpenseLog(
                            vehicleId = currentVehicleId,
                            date = date,
                            odometerKm = odo,
                            category = cat,
                            title = titleOrNotes.ifBlank { cat.label },
                            cost = cost,
                            vendor = vendorOrStation
                        )
                    )
                    addedExpenses++
                }
            }
        }
        refresh(currentVehicleId)
        return addedFuel to addedExpenses
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result.add(cur.toString().trim())
                    cur.clear()
                }
                else -> cur.append(ch)
            }
        }
        result.add(cur.toString().trim())
        return result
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
        val tollCost = expenses.filter { it.category == ExpenseCategory.TOLL }.sumOf { it.cost }
        val parkingCost = expenses.filter { it.category == ExpenseCategory.PARKING }.sumOf { it.cost }
        val finesCost = expenses.filter { it.category == ExpenseCategory.FINES }.sumOf { it.cost }

        val emiInterestCost = profile.calculateEmiInterestPaid()
        val remainingBalance = profile.calculateRemainingLoanBalance()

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
            totalEmiInterestCost = emiInterestCost,
            averageFuelEconomyKmPerL = avgEconomy,
            latestFuelEconomyKmPerL = latestEconomy,
            estimatedDepreciation = depreciation,
            totalLoanPaid = profile.totalLoanPaid,
            remainingLoanBalance = remainingBalance,
            monthlyBreakdown = monthlyBreakdown,
            yearlyBreakdown = yearlyBreakdown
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
