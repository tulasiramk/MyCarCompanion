package com.carcoststats.app.data.db.store

import android.content.SharedPreferences
import com.carcoststats.app.data.backup.BackupPayload
import com.carcoststats.app.data.backup.RestoreMerge
import com.carcoststats.app.data.backup.RestoreMode
import com.carcoststats.app.data.backup.RestoreResult
import com.carcoststats.app.data.backup.SpreadsheetPasteParser
import com.carcoststats.app.data.backup.TripBackup
import com.carcoststats.app.data.backup.VehicleBackup
import com.carcoststats.app.data.backup.toDocument
import com.carcoststats.app.data.documents.documentKey
import com.carcoststats.app.data.db.CarCostDataState
import com.carcoststats.app.data.db.CarCostDatabaseHelper
import com.carcoststats.app.data.db.ExpenseMigration
import com.carcoststats.app.data.maintenance.MaintenanceCategory
import com.carcoststats.app.data.maintenance.MaintenanceInterval
import com.carcoststats.app.data.maintenance.MaintenanceRecord
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.trips.Trip
import com.carcoststats.app.data.trips.TripItemType
import com.carcoststats.app.domain.costs.TimelineKind
import com.carcoststats.app.domain.costs.TimelineLogic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class BackupSupport(
    private val dbHelper: CarCostDatabaseHelper,
    private val prefs: SharedPreferences?
) {
    suspend fun allDocumentPaths(): Set<String> = withContext(Dispatchers.IO) {
        dbHelper.getAllDocuments().map { it.filePath }.filter { it.isNotBlank() }.toSet()
    }

    suspend fun allReceiptPaths(): Set<String> = withContext(Dispatchers.IO) {
        val paths = mutableSetOf<String>()
        dbHelper.getAllVehicles().forEach { v ->
            dbHelper.getFuelLogsForVehicle(v.id).forEach { if (it.receiptUri.isNotBlank()) paths += it.receiptUri }
            dbHelper.getExpenseLogsForVehicle(v.id).forEach { if (it.receiptUri.isNotBlank()) paths += it.receiptUri }
        }
        paths
    }

    suspend fun restoreBackup(
        payload: BackupPayload,
        mode: RestoreMode,
        currentVehicleId: Long
    ): Pair<Long, RestoreResult> {
        var newCurrent = currentVehicleId
        var result = RestoreResult(0, 0, 0, 0, 0)
        val pendingBudgets = mutableListOf<Pair<Long, Double>>()
        withContext(Dispatchers.IO) {
            dbHelper.runInTransaction {
                val (current, res) = if (mode == RestoreMode.MERGE) {
                    mergeBackup(payload, pendingBudgets, currentVehicleId)
                } else {
                    replaceBackup(payload, pendingBudgets, currentVehicleId)
                }
                newCurrent = current
                result = res
            }
            prefs?.let { p ->
                val editor = p.edit()
                if (mode == RestoreMode.REPLACE && !payload.isLegacySingle) {
                    p.all.keys.filter { it.startsWith("monthly_budget_") }.forEach { editor.remove(it) }
                }
                pendingBudgets.forEach { (vid, budget) ->
                    if (budget > 0) editor.putString("monthly_budget_$vid", budget.toString())
                }
                editor.apply()
            }
        }
        return newCurrent to result
    }

    private fun replaceBackup(
        payload: BackupPayload,
        pendingBudgets: MutableList<Pair<Long, Double>>,
        currentVehicleId: Long
    ): Pair<Long, RestoreResult> {
        var current = currentVehicleId
        val categories = ensureCustomCategories(payload)
        if (payload.isLegacySingle) {
            val v = payload.vehicles.first()
            if (current == 0L) {
                current = dbHelper.insertNewVehicle(v.carProfile)
            } else {
                dbHelper.clearLogsForVehicle(current)
                dbHelper.saveCarProfile(v.carProfile.copy(id = current))
            }
            insertVehicleLogs(v, current, categories, pendingBudgets)
        } else {
            dbHelper.wipeAll()
            val freshCategories = ensureCustomCategories(payload)
            var firstId = 0L
            var firstActiveId = 0L
            payload.vehicles.forEachIndexed { index, v ->
                val newId = dbHelper.insertNewVehicle(v.carProfile)
                if (index == 0) firstId = newId
                if (firstActiveId == 0L && !v.carProfile.isArchived) firstActiveId = newId
                insertVehicleLogs(v, newId, freshCategories, pendingBudgets)
            }
            current = if (firstActiveId > 0L) firstActiveId else firstId
            payload.generalDocuments.forEach { dbHelper.insertDocument(it.toDocument(0L)) }
        }
        return current to RestoreResult(
            vehicles = payload.vehicles.size,
            fuel = payload.vehicles.sumOf { it.fuelLogs.size },
            expenses = payload.vehicles.sumOf { it.expenseLogs.size },
            reminders = payload.vehicles.sumOf { it.reminders.size },
            skippedDuplicates = 0,
            maintenance = payload.vehicles.sumOf { it.maintenanceRecords.size },
            trips = payload.vehicles.sumOf { it.trips.size },
            documents = payload.vehicles.sumOf { it.documents.size } + payload.generalDocuments.size
        )
    }

    private fun mergeBackup(
        payload: BackupPayload,
        pendingBudgets: MutableList<Pair<Long, Double>>,
        currentVehicleId: Long
    ): Pair<Long, RestoreResult> {
        val known = dbHelper.getAllVehicles().toMutableList()
        val categories = ensureCustomCategories(payload)
        var current = currentVehicleId
        var vehiclesAdded = 0
        var fuel = 0
        var expenses = 0
        var reminders = 0
        var maintenance = 0
        var tripsAdded = 0
        var documentsAdded = 0
        var skipped = 0
        payload.vehicles.forEach { v ->
            val match = RestoreMerge.findMatchingVehicle(known, v.carProfile)
            if (match == null) {
                val id = dbHelper.insertNewVehicle(v.carProfile)
                known += v.carProfile.copy(id = id)
                insertVehicleLogs(v, id, categories, pendingBudgets)
                vehiclesAdded++
                fuel += v.fuelLogs.size
                expenses += v.expenseLogs.size
                reminders += v.reminders.size
                maintenance += v.maintenanceRecords.size
                tripsAdded += v.trips.size
                documentsAdded += v.documents.size
                if (current == 0L) current = id
            } else {
                val newRem = RestoreMerge.newItems(dbHelper.getRemindersForVehicle(match.id), v.reminders, RestoreMerge::reminderKey)
                newRem.forEach { dbHelper.insertReminder(it.copy(vehicleId = match.id)) }

                val fuelIdByKey = HashMap<String, Long>()
                dbHelper.getFuelLogsForVehicle(match.id).forEach { fuelIdByKey.putIfAbsent(RestoreMerge.fuelKey(it), it.id) }
                var newFuelCount = 0
                v.fuelLogs.forEach { f ->
                    val key = RestoreMerge.fuelKey(f)
                    if (!fuelIdByKey.containsKey(key)) {
                        fuelIdByKey[key] = dbHelper.insertFuelLog(f.copy(vehicleId = match.id))
                        newFuelCount++
                    }
                }

                val expenseIdByKey = HashMap<String, Long>()
                dbHelper.getExpenseLogsForVehicle(match.id).forEach { expenseIdByKey.putIfAbsent(RestoreMerge.expenseKey(it), it.id) }
                var newExpenses = 0
                v.expenseLogs.forEach { e ->
                    val key = RestoreMerge.expenseKey(e)
                    if (!expenseIdByKey.containsKey(key)) {
                        val migrated = ExpenseMigration.migrateLog(e.copy(vehicleId = match.id))
                        expenseIdByKey[key] = dbHelper.insertExpenseLog(migrated)
                        newExpenses++
                    }
                }

                val haveInterval = dbHelper.getMaintenanceIntervals(match.id).map { it.categoryId }.toSet()
                v.maintenanceIntervals.forEach { i ->
                    val catId = resolveCategoryId(categories, i.categoryKey, i.categoryName)
                    if (catId !in haveInterval) {
                        dbHelper.setMaintenanceInterval(MaintenanceInterval(match.id, catId, i.intervalKm, i.intervalMonths))
                    }
                }

                val seen = dbHelper.getMaintenanceRecords(match.id)
                    .map { "${it.categoryId}|${it.date}|${it.odometerKm}" }.toMutableSet()
                var newMaintenance = 0
                v.maintenanceRecords.forEach { m ->
                    val catId = resolveCategoryId(categories, m.categoryKey, m.categoryName)
                    if (seen.add("$catId|${m.date}|${m.odometerKm}")) {
                        val linked = v.expenseLogs.getOrNull(m.expenseIndex)
                            ?.let { expenseIdByKey[RestoreMerge.expenseKey(it)] } ?: 0L
                        dbHelper.insertMaintenanceRecord(
                            MaintenanceRecord(
                                vehicleId = match.id, categoryId = catId, date = m.date,
                                odometerKm = m.odometerKm, notes = m.notes, expenseId = linked
                            )
                        )
                        newMaintenance++
                    }
                }

                val haveTrips = dbHelper.getTrips(match.id).map { "${it.name.trim().lowercase()}|${it.startDate}|${it.endDate}" }.toMutableSet()
                var newTrips = 0
                v.trips.forEach { t ->
                    if (haveTrips.add("${t.name.trim().lowercase()}|${t.startDate}|${t.endDate}")) {
                        val tripId = dbHelper.insertTrip(
                            Trip(
                                vehicleId = match.id, name = t.name, startDate = t.startDate, endDate = t.endDate,
                                startOdometerKm = t.startOdometerKm, endOdometerKm = t.endOdometerKm, notes = t.notes,
                                carpoolIncome = t.carpoolIncome, carpoolRiders = t.carpoolRiders,
                                fromPlace = t.fromPlace, toPlace = t.toPlace
                            )
                        )
                        t.fuelIndexes.mapNotNull { v.fuelLogs.getOrNull(it) }
                            .mapNotNull { fuelIdByKey[RestoreMerge.fuelKey(it)] }
                            .forEach { dbHelper.linkTripItemIfFree(tripId, TripItemType.FUEL, it) }
                        t.expenseIndexes.mapNotNull { v.expenseLogs.getOrNull(it) }
                            .mapNotNull { expenseIdByKey[RestoreMerge.expenseKey(it)] }
                            .forEach { dbHelper.linkTripItemIfFree(tripId, TripItemType.EXPENSE, it) }
                        newTrips++
                    }
                }
                if (v.depreciation != null && dbHelper.getDepreciation(match.id) == null) {
                    dbHelper.saveDepreciation(match.id, v.depreciation)
                }
                val haveDocs = dbHelper.getDocuments(match.id).map { documentKey(it) }.toMutableSet()
                var newDocs = 0
                v.documents.forEach { d ->
                    val doc = d.toDocument(match.id)
                    if (haveDocs.add(documentKey(doc))) { dbHelper.insertDocument(doc); newDocs++ }
                }
                documentsAdded += newDocs
                skipped += v.documents.size - newDocs
                fuel += newFuelCount
                expenses += newExpenses
                reminders += newRem.size
                maintenance += newMaintenance
                tripsAdded += newTrips
                skipped += (v.fuelLogs.size - newFuelCount) + (v.expenseLogs.size - newExpenses) +
                    (v.reminders.size - newRem.size) + (v.maintenanceRecords.size - newMaintenance) +
                    (v.trips.size - newTrips)
            }
        }
        val haveGeneral = dbHelper.getDocuments(0L).map { documentKey(it) }.toMutableSet()
        payload.generalDocuments.forEach { d ->
            val doc = d.toDocument(0L)
            if (haveGeneral.add(documentKey(doc))) { dbHelper.insertDocument(doc); documentsAdded++ } else skipped++
        }
        return current to RestoreResult(vehiclesAdded, fuel, expenses, reminders, skipped, maintenance, tripsAdded, documentsAdded)
    }

    private fun resolveCategoryId(cache: MutableList<MaintenanceCategory>, key: String, name: String): Long {
        if (key.isNotEmpty()) cache.firstOrNull { it.key == key }?.let { return it.id }
        val clean = name.trim()
        cache.firstOrNull { it.name.equals(clean, ignoreCase = true) }?.let { return it.id }
        val label = clean.ifEmpty { "Other maintenance" }
        val created = MaintenanceCategory(name = label)
        val id = dbHelper.insertMaintenanceCategory(created)
        cache += created.copy(id = id)
        return id
    }

    private fun insertTrip(vehicleId: Long, t: TripBackup, fuelIds: List<Long>, expenseIds: List<Long>) {
        val tripId = dbHelper.insertTrip(
            Trip(
                vehicleId = vehicleId, name = t.name, startDate = t.startDate, endDate = t.endDate,
                startOdometerKm = t.startOdometerKm, endOdometerKm = t.endOdometerKm, notes = t.notes,
                carpoolIncome = t.carpoolIncome, carpoolRiders = t.carpoolRiders,
                fromPlace = t.fromPlace, toPlace = t.toPlace
            )
        )
        t.fuelIndexes.mapNotNull { fuelIds.getOrNull(it) }.forEach { dbHelper.linkTripItem(tripId, TripItemType.FUEL, it) }
        t.expenseIndexes.mapNotNull { expenseIds.getOrNull(it) }.forEach { dbHelper.linkTripItem(tripId, TripItemType.EXPENSE, it) }
    }

    private fun ensureCustomCategories(payload: BackupPayload): MutableList<MaintenanceCategory> {
        val cache = dbHelper.getMaintenanceCategories().toMutableList()
        payload.customCategories.forEach { c ->
            if (cache.none { it.name.equals(c.name, ignoreCase = true) }) {
                val id = dbHelper.insertMaintenanceCategory(c.copy(id = 0L, key = ""))
                cache += c.copy(id = id, key = "")
            }
        }
        return cache
    }

    private fun insertVehicleLogs(
        v: VehicleBackup,
        vehicleId: Long,
        categories: MutableList<MaintenanceCategory>,
        pendingBudgets: MutableList<Pair<Long, Double>>
    ) {
        if (v.monthlyBudget > 0) pendingBudgets += vehicleId to v.monthlyBudget
        val fuelIds = v.fuelLogs.map { dbHelper.insertFuelLog(it.copy(vehicleId = vehicleId)) }
        val expenseIds = v.expenseLogs.map { dbHelper.insertExpenseLog(ExpenseMigration.migrateLog(it.copy(vehicleId = vehicleId))) }
        v.reminders.forEach { dbHelper.insertReminder(it.copy(vehicleId = vehicleId)) }
        v.maintenanceIntervals.forEach { i ->
            val catId = resolveCategoryId(categories, i.categoryKey, i.categoryName)
            dbHelper.setMaintenanceInterval(MaintenanceInterval(vehicleId, catId, i.intervalKm, i.intervalMonths))
        }
        v.trips.forEach { t -> insertTrip(vehicleId, t, fuelIds, expenseIds) }
        v.documents.forEach { dbHelper.insertDocument(it.toDocument(vehicleId)) }
        v.depreciation?.let { dbHelper.saveDepreciation(vehicleId, it) }
        v.maintenanceRecords.forEach { m ->
            dbHelper.insertMaintenanceRecord(
                MaintenanceRecord(
                    vehicleId = vehicleId,
                    categoryId = resolveCategoryId(categories, m.categoryKey, m.categoryName),
                    date = m.date, odometerKm = m.odometerKm, notes = m.notes,
                    expenseId = expenseIds.getOrNull(m.expenseIndex) ?: 0L
                )
            )
        }
    }

    suspend fun importCsv(csvText: String, vehicleId: Long, isElectricDefault: Boolean): Triple<Long, Int, Int> {
        var activeId = vehicleId
        var addedFuel = 0
        var addedExpenses = 0
        withContext(Dispatchers.IO) {
            if (activeId == 0L) {
                activeId = dbHelper.insertNewVehicle(CarProfile(name = "Imported Car"))
            }
            val lines = csvText.lines().map { it.trim() }.filter { it.isNotEmpty() }
            for (i in 1 until lines.size) {
                val cols = SpreadsheetPasteParser.splitDelimitedLine(lines[i], ',')
                if (cols.size < 7) continue
                val type = cols[0].uppercase()
                val date = cols[1]
                val odo = cols[2].toIntOrNull() ?: 0
                val vendorOrStation = cols[3]
                val titleOrNotes = cols[4]
                val liters = cols[5].toDoubleOrNull() ?: 0.0
                val cost = cols[6].toDoubleOrNull() ?: 0.0

                if (type == "FUEL" || type == "CHARGE") {
                    val chargerCol = cols.getOrNull(8)?.trim().orEmpty()
                    val battStartCol = cols.getOrNull(9)?.trim()?.toIntOrNull()?.takeIf { it in 0..100 }
                    val battEndCol = cols.getOrNull(10)?.trim()?.toIntOrNull()?.takeIf { it in 0..100 }
                    dbHelper.insertFuelLog(
                        FuelLog(
                            vehicleId = activeId,
                            date = date,
                            odometerKm = odo,
                            liters = liters,
                            totalCost = cost,
                            isFullTank = true,
                            station = vendorOrStation,
                            notes = titleOrNotes,
                            isKwh = type == "CHARGE" || isElectricDefault,
                            chargerType = chargerCol,
                            batteryStartPercent = battStartCol,
                            batteryEndPercent = battEndCol
                        )
                    )
                    addedFuel++
                } else {
                    val cat = runCatching { ExpenseCategory.valueOf(type) }.getOrDefault(ExpenseCategory.OTHER)
                    dbHelper.insertExpenseLog(
                        ExpenseLog(
                            vehicleId = activeId,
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
        return Triple(activeId, addedFuel, addedExpenses)
    }

    suspend fun importFuelLogs(logs: List<FuelLog>, vehicleId: Long): Pair<Long, Int> {
        if (logs.isEmpty()) return vehicleId to 0
        var activeId = vehicleId
        withContext(Dispatchers.IO) {
            if (activeId == 0L) {
                activeId = dbHelper.insertNewVehicle(CarProfile(name = "My Car"))
            }
            logs.forEach { log ->
                dbHelper.insertFuelLog(log.copy(vehicleId = activeId))
            }
        }
        return activeId to logs.size
    }

    fun buildCsvSummary(s: CarCostDataState): String {
        val sb = StringBuilder()
        fun esc(v: String) = v.replace("\"", "\"\"")
        val isEv = s.carProfile.fuelType.isElectric
        val qtyHeader = if (isEv) "kWh" else "Liters"
        sb.appendLine("Type,Date,OdometerKm,CategoryOrStation,TitleOrNotes,$qtyHeader,Cost(${s.carProfile.currencySymbol}),BillId,ChargerType,BatteryStart,BatteryEnd")
        val categoryNames = s.maintenanceCategories.associate { it.id to it.name }
        val fuelById = s.fuelLogs.associate { it.log.id to it.log }
        val timeline = TimelineLogic.build(
            fuel = s.fuelLogs.map { it.log },
            expenses = s.expenseLogs,
            records = s.maintenanceRecords,
            categoryNames = categoryNames,
            trips = s.trips,
            documents = s.documents
        )
        timeline.forEach { row ->
            val fuelRow = if (row.kind == TimelineKind.FUEL) fuelById[row.id] else null
            val typeCol = when (row.kind) {
                TimelineKind.FUEL -> if (isEv || fuelRow?.isKwh == true) "CHARGE" else "FUEL"
                TimelineKind.COST -> row.expenseCategory?.name ?: "COST"
                TimelineKind.SERVICE -> "SERVICE"
                TimelineKind.DOCUMENT -> "DOCUMENT"
                TimelineKind.TRIP -> "TRIP"
            }
            val litersCol = if (row.kind == TimelineKind.FUEL) row.liters.toString() else "0"
            val costCol = row.amount?.toString() ?: ""
            val chargerCol = fuelRow?.chargerType.orEmpty()
            val bStartCol = fuelRow?.batteryStartPercent?.toString().orEmpty()
            val bEndCol = fuelRow?.batteryEndPercent?.toString().orEmpty()
            sb.appendLine(
                "$typeCol,${row.date},${row.odometerKm},\"${esc(row.detail)}\",\"${esc(row.title)}\",$litersCol,$costCol,\"${esc(row.billId)}\",\"${esc(chargerCol)}\",$bStartCol,$bEndCol"
            )
        }
        return sb.toString()
    }
}
