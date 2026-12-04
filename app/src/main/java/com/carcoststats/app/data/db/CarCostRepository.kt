package com.carcoststats.app.data.db

import android.content.Context
import android.content.SharedPreferences
import com.carcoststats.app.data.backup.BackupManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import com.carcoststats.app.data.backup.BackupPayload
import com.carcoststats.app.data.backup.RestoreMerge
import com.carcoststats.app.data.backup.RestoreMode
import com.carcoststats.app.data.backup.RestoreResult
import com.carcoststats.app.data.backup.TripBackup
import com.carcoststats.app.data.backup.VehicleBackup
import com.carcoststats.app.data.backup.toDocument
import com.carcoststats.app.data.documents.VehicleDocument
import com.carcoststats.app.data.documents.documentKey
import com.carcoststats.app.data.maintenance.MaintenanceCategory
import com.carcoststats.app.data.maintenance.MaintenanceInterval
import com.carcoststats.app.data.maintenance.MaintenanceRecord
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.data.model.DEFAULT_CURRENCY
import com.carcoststats.app.data.model.DashboardStats
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.data.model.DisplayUnits
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.FuelLogWithEconomy
import com.carcoststats.app.data.model.MonthlyCostSummary
import com.carcoststats.app.data.model.PREF_CURRENCY
import com.carcoststats.app.data.model.ReminderItem
import com.carcoststats.app.data.model.YearlyCostSummary
import com.carcoststats.app.data.trips.Trip
import com.carcoststats.app.data.trips.TripItemType
import com.carcoststats.app.data.trips.TripLink
import com.carcoststats.app.domain.costs.AttentionSeverity
import com.carcoststats.app.domain.costs.TimelineKind
import com.carcoststats.app.domain.costs.TimelineLogic
import com.carcoststats.app.domain.costs.VehicleCostCalculator
import com.carcoststats.app.domain.costs.VehicleCostOptions
import com.carcoststats.app.domain.costs.buildAttentionItems
import com.carcoststats.app.domain.depreciation.DepreciationAssumptions
import com.carcoststats.app.domain.depreciation.DepreciationPreferences
import com.carcoststats.app.domain.depreciation.resolveDepreciationAssumptions
import com.carcoststats.app.domain.fuel.VehicleFuelSummary
import com.carcoststats.app.domain.fuel.computeFuelEconomy
import com.carcoststats.app.domain.fuel.vehicleFuelSummary
import com.carcoststats.app.domain.maintenance.averageKmPerDay
import com.carcoststats.app.domain.maintenance.maintenanceExpenseCategory

data class VehicleSummaryMeta(
    val odometerKm: Int = 0,
    val overdueCount: Int = 0
)

data class CarCostDataState(
    val hasVehicles: Boolean = false,
    val vehicles: List<CarProfile> = emptyList(),
    val activeVehicleId: Long = 0L,
    val carProfile: CarProfile = CarProfile(),
    val fuelLogs: List<FuelLogWithEconomy> = emptyList(),
    val expenseLogs: List<ExpenseLog> = emptyList(),
    val reminders: List<ReminderItem> = emptyList(),
    val stats: DashboardStats = DashboardStats(),
    val maintenanceCategories: List<MaintenanceCategory> = emptyList(),
    val maintenanceIntervals: List<MaintenanceInterval> = emptyList(),
    val maintenanceRecords: List<MaintenanceRecord> = emptyList(),
    /** Average km driven per day for the active vehicle (null until there is enough data). */
    val kmPerDay: Double? = null,
    val trips: List<Trip> = emptyList(),
    val tripLinks: List<TripLink> = emptyList(),
    /** This vehicle's documents plus the general ones (e.g. driving licence). */
    val documents: List<VehicleDocument> = emptyList(),
    /** Depreciation assumptions for the active vehicle (the defaults until the user changes them). */
    val depreciation: DepreciationAssumptions = DepreciationAssumptions(),
    val hasCustomDepreciation: Boolean = false,
    /** Fuel figures for every vehicle, filled only when there is more than one vehicle. */
    val vehicleFuelSummaries: List<VehicleFuelSummary> = emptyList(),
    /** Latest odometer and overdue count per vehicle for the vehicle switcher dropdown. */
    val vehicleMeta: Map<Long, VehicleSummaryMeta> = emptyMap()
) {
    /** Highest odometer seen anywhere for the active vehicle, including service records. */
    val odometerKm: Int
        get() = maxOf(stats.currentOdometerKm, maintenanceRecords.maxOfOrNull { it.odometerKm } ?: 0)
}

class CarCostRepository(private val dbHelper: CarCostDatabaseHelper, private val prefs: SharedPreferences? = null) {

    private val _state = MutableStateFlow(CarCostDataState())
    val state: StateFlow<CarCostDataState> = _state.asStateFlow()

    private var currentVehicleId: Long = 0L

    suspend fun refresh(vehicleId: Long = currentVehicleId) = withContext(Dispatchers.IO) {
        val vehicles = applyGlobalCurrency(dbHelper.getAllVehicles())
        if (vehicles.isEmpty()) {
            currentVehicleId = 0L
            _state.value = CarCostDataState(hasVehicles = false)
            return@withContext
        }

        val active = vehicles.find { it.id == vehicleId }
            ?: vehicles.firstOrNull { !it.isArchived }
            ?: vehicles.first()
        currentVehicleId = active.id

        val rawFuel = dbHelper.getFuelLogsForVehicle(active.id)
        val expenses = dbHelper.getExpenseLogsForVehicle(active.id)
        val reminders = dbHelper.getRemindersForVehicle(active.id)
        val maintRecords = safe(emptyList()) { dbHelper.getMaintenanceRecords(active.id) }
        val trips = safe(emptyList()) { dbHelper.getTrips(active.id) }
        val savedDepreciation = safe(null) { dbHelper.getDepreciation(active.id) }

        val fuelWithEconomy = computeFuelEconomy(rawFuel)
        val stats = computeStats(active, fuelWithEconomy, expenses, maintRecords, savedDepreciation, trips)
        val readings = rawFuel.map { it.date to it.odometerKm } +
            expenses.map { it.date to it.odometerKm } +
            maintRecords.map { it.date to it.odometerKm }
        val activeVehicles = vehicles.filter { !it.isArchived }
        val fuelSummaries = if (activeVehicles.size > 1) {
            safe(emptyList()) { activeVehicles.map { v -> vehicleFuelSummary(v.id, v.name, dbHelper.getFuelLogsForVehicle(v.id)) } }
        } else emptyList()
        val maintCats = safe(emptyList()) { dbHelper.getMaintenanceCategories() }
        val activeMaintIntervals = safe(emptyList()) { dbHelper.getMaintenanceIntervals(active.id) }
        val activeDocs = safe(emptyList()) { dbHelper.getDocuments(active.id) + dbHelper.getDocuments(0L) }
        val metaVehicles = (activeVehicles + active).distinctBy { it.id }
        val vehicleMeta = safe(emptyMap()) {
            metaVehicles.associate { v ->
                val vFuel = if (v.id == active.id) rawFuel else dbHelper.getFuelLogsForVehicle(v.id)
                val vExp = if (v.id == active.id) expenses else dbHelper.getExpenseLogsForVehicle(v.id)
                val vRem = if (v.id == active.id) reminders else dbHelper.getRemindersForVehicle(v.id)
                val vMaint = if (v.id == active.id) maintRecords else safe(emptyList()) { dbHelper.getMaintenanceRecords(v.id) }
                val vIntervals = if (v.id == active.id) activeMaintIntervals else safe(emptyList()) { dbHelper.getMaintenanceIntervals(v.id) }
                val vDocs = if (v.id == active.id) activeDocs else safe(emptyList()) { dbHelper.getDocuments(v.id) + dbHelper.getDocuments(0L) }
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

        _state.value = CarCostDataState(
            hasVehicles = true,
            vehicles = vehicles,
            activeVehicleId = active.id,
            carProfile = active,
            fuelLogs = fuelWithEconomy,
            expenseLogs = expenses,
            reminders = reminders,
            stats = stats,
            maintenanceCategories = maintCats,
            maintenanceIntervals = activeMaintIntervals,
            maintenanceRecords = maintRecords,
            kmPerDay = averageKmPerDay(readings),
            trips = trips,
            tripLinks = safe(emptyList()) { dbHelper.getTripLinks(active.id) },
            documents = activeDocs,
            depreciation = if (prefs != null) resolveDepreciationAssumptions(savedDepreciation, DepreciationPreferences.load(prefs), active.isUsedPurchase) else (savedDepreciation ?: DepreciationAssumptions()),
            hasCustomDepreciation = savedDepreciation != null,
            vehicleFuelSummaries = fuelSummaries,
            vehicleMeta = vehicleMeta
        )
    }

    /** Optional sections (service, trips, documents...) must never stop the core data from loading. */
    private fun <T> safe(default: T, block: () -> T): T = runCatching(block).getOrDefault(default)

    suspend fun switchVehicle(vehicleId: Long) {
        refresh(vehicleId)
    }

    suspend fun setVehicleArchived(vehicleId: Long, archived: Boolean) {
        val nextActiveId = withContext(Dispatchers.IO) {
            val all = dbHelper.getAllVehicles()
            if (archived && all.count { !it.isArchived && it.id != vehicleId } == 0) {
                return@withContext null
            }
            dbHelper.setVehicleArchived(vehicleId, archived)
            if (archived && state.value.activeVehicleId == vehicleId) {
                all.firstOrNull { !it.isArchived && it.id != vehicleId }?.id
            } else {
                state.value.activeVehicleId
            }
        }
        if (nextActiveId != null) refresh(nextActiveId)
    }

    /**
     * Currency is an app-wide setting, not a per-vehicle one. The first time this runs after the setting
     * was introduced it is taken from the first active vehicle; afterwards every vehicle shows the global symbol.
     */
    private fun applyGlobalCurrency(vehicles: List<CarProfile>): List<CarProfile> {
        val stored = prefs?.getString(PREF_CURRENCY, null)?.takeIf { it.isNotBlank() }
        val symbol = stored ?: (vehicles.firstOrNull { !it.isArchived } ?: vehicles.firstOrNull())
            ?.currencySymbol?.takeIf { it.isNotBlank() }
            ?.also { prefs?.edit()?.putString(PREF_CURRENCY, it)?.apply() }
            ?: DisplayUnits.currency
        if (DisplayUnits.currency != symbol) DisplayUnits.currency = symbol
        return vehicles.map { if (it.currencySymbol == symbol) it else it.copy(currencySymbol = symbol) }
    }

    /** Changes the app-wide currency and re-reads everything so every screen shows it. */
    suspend fun setCurrency(symbol: String) {
        val clean = symbol.trim().ifBlank { DEFAULT_CURRENCY }
        prefs?.edit()?.putString(PREF_CURRENCY, clean)?.apply()
        DisplayUnits.currency = clean
        refresh(currentVehicleId)
    }

    suspend fun addVehicle(profile: CarProfile): Long {
        val newId = withContext(Dispatchers.IO) { dbHelper.insertNewVehicle(profile.copy(currencySymbol = DisplayUnits.currency)) }
        refresh(newId)
        return newId
    }

    suspend fun saveCarProfile(profile: CarProfile) {
        withContext(Dispatchers.IO) { dbHelper.saveCarProfile(profile.copy(id = currentVehicleId, currencySymbol = DisplayUnits.currency)) }
        refresh(currentVehicleId)
    }

    /** Adds a fill-up; when [tripId] is set it is linked to that trip in the same transaction. */
    suspend fun addFuelLog(log: FuelLog, tripId: Long = 0L) {
        withContext(Dispatchers.IO) {
            val row = log.copy(vehicleId = currentVehicleId)
            if (tripId > 0L) {
                dbHelper.runInTransaction {
                    val id = dbHelper.insertFuelLog(row)
                    dbHelper.linkTripItem(tripId, TripItemType.FUEL, id)
                }
            } else {
                dbHelper.insertFuelLog(row)
            }
            Unit
        }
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

    /** Adds an expense; when [tripId] is set it is linked to that trip in the same transaction. */
    suspend fun addExpenseLog(log: ExpenseLog, tripId: Long = 0L, insuranceEndDate: String = "") {
        withContext(Dispatchers.IO) {
            val row = log.copy(vehicleId = currentVehicleId)
            if (tripId > 0L) {
                dbHelper.runInTransaction {
                    val id = dbHelper.insertExpenseLog(row)
                    dbHelper.linkTripItem(tripId, TripItemType.EXPENSE, id)
                }
            } else {
                dbHelper.insertExpenseLog(row)
            }
            syncInsuranceProfileIfNeeded(row, insuranceEndDate)
        }
        refresh(currentVehicleId)
    }

    suspend fun updateExpenseLog(log: ExpenseLog, insuranceEndDate: String = "") {
        withContext(Dispatchers.IO) {
            val row = log.copy(vehicleId = currentVehicleId)
            dbHelper.updateExpenseLog(row)
            syncInsuranceProfileIfNeeded(row, insuranceEndDate)
        }
        refresh(currentVehicleId)
    }

    private fun syncInsuranceProfileIfNeeded(log: ExpenseLog, insuranceEndDate: String) {
        if (log.category != ExpenseCategory.INSURANCE || insuranceEndDate.isBlank()) return
        val activeProfile = dbHelper.getAllVehicles().firstOrNull { it.id == currentVehicleId } ?: return
        val updated = activeProfile.withInsuranceExpense(log, insuranceEndDate)
        if (updated != activeProfile) {
            dbHelper.saveCarProfile(updated)
        }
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

    // ---------------- Maintenance ----------------

    private fun expenseFor(record: MaintenanceRecord, cat: MaintenanceCategory?, cost: Double, base: ExpenseLog? = null) =
        (base ?: ExpenseLog(vehicleId = record.vehicleId, date = record.date, odometerKm = record.odometerKm,
            category = ExpenseCategory.MAINTENANCE, title = "", cost = cost)).copy(
            vehicleId = record.vehicleId,
            date = record.date,
            odometerKm = record.odometerKm,
            category = maintenanceExpenseCategory(cat?.key.orEmpty()),
            title = cat?.name ?: "Maintenance",
            cost = cost
        )

    /** Saves a service record; a cost above zero is also filed as an expense so totals stay correct. */
    suspend fun addMaintenanceRecord(record: MaintenanceRecord, cost: Double) {
        withContext(Dispatchers.IO) {
            dbHelper.runInTransaction {
                val cat = dbHelper.getMaintenanceCategories().firstOrNull { it.id == record.categoryId }
                val expenseId = if (cost > 0.0) dbHelper.insertExpenseLog(expenseFor(record, cat, cost).copy(notes = record.notes)) else 0L
                dbHelper.insertMaintenanceRecord(record.copy(expenseId = expenseId))
            }
        }
        refresh()
    }

    suspend fun updateMaintenanceRecord(record: MaintenanceRecord, cost: Double) {
        withContext(Dispatchers.IO) {
            dbHelper.runInTransaction {
                val cat = dbHelper.getMaintenanceCategories().firstOrNull { it.id == record.categoryId }
                val linked = dbHelper.getExpenseLogById(record.expenseId)
                var expenseId = record.expenseId
                if (cost > 0.0 && linked != null) {
                    dbHelper.updateExpenseLog(expenseFor(record, cat, cost, linked))
                } else if (cost > 0.0) {
                    expenseId = dbHelper.insertExpenseLog(expenseFor(record, cat, cost).copy(notes = record.notes))
                } else if (linked != null) {
                    // Cost cleared: the linked expense goes too, so the totals do not double count
                    dbHelper.deleteExpenseLog(linked.id)
                    expenseId = 0L
                } else {
                    expenseId = 0L
                }
                dbHelper.updateMaintenanceRecord(record.copy(expenseId = expenseId))
            }
        }
        refresh()
    }

    /** Deletes a record together with its linked expense (if it still exists). */
    suspend fun deleteMaintenanceRecord(record: MaintenanceRecord) {
        withContext(Dispatchers.IO) {
            dbHelper.runInTransaction {
                if (record.expenseId > 0) dbHelper.deleteExpenseLog(record.expenseId)
                dbHelper.deleteMaintenanceRecord(record.id)
            }
        }
        refresh()
    }

    suspend fun addMaintenanceCategory(name: String, intervalKm: Int, intervalMonths: Int) {
        withContext(Dispatchers.IO) {
            dbHelper.insertMaintenanceCategory(MaintenanceCategory(name = name.trim(), defaultIntervalKm = intervalKm, defaultIntervalMonths = intervalMonths))
        }
        refresh()
    }

    suspend fun updateMaintenanceCategory(category: MaintenanceCategory) {
        withContext(Dispatchers.IO) { dbHelper.updateMaintenanceCategory(category) }
        refresh()
    }

    /** Only custom categories with no history can be removed. Returns false when it was kept. */
    suspend fun deleteMaintenanceCategory(category: MaintenanceCategory): Boolean {
        val removed = withContext(Dispatchers.IO) {
            if (category.isBuiltIn || dbHelper.countMaintenanceRecordsForCategory(category.id) > 0) false
            else { dbHelper.deleteMaintenanceCategory(category.id); true }
        }
        refresh()
        return removed
    }

    suspend fun setMaintenanceInterval(categoryId: Long, intervalKm: Int, intervalMonths: Int) {
        withContext(Dispatchers.IO) {
            dbHelper.setMaintenanceInterval(MaintenanceInterval(currentVehicleId, categoryId, intervalKm, intervalMonths))
        }
        refresh()
    }

    suspend fun resetMaintenanceInterval(categoryId: Long) {
        withContext(Dispatchers.IO) { dbHelper.clearMaintenanceInterval(currentVehicleId, categoryId) }
        refresh()
    }

    // ---------------- Trips ----------------

    suspend fun addTrip(trip: Trip) {
        withContext(Dispatchers.IO) { dbHelper.insertTrip(trip.copy(vehicleId = currentVehicleId)) }
        refresh()
    }

    suspend fun updateTrip(trip: Trip) {
        withContext(Dispatchers.IO) { dbHelper.updateTrip(trip) }
        refresh()
    }

    /** Deletes the trip only; its fuel and expense entries stay in the vehicle's records. */
    suspend fun deleteTrip(tripId: Long) {
        withContext(Dispatchers.IO) { dbHelper.deleteTrip(tripId) }
        refresh()
    }

    /** Creates an expense and attaches it to the trip in one transaction. */
    suspend fun addTripExpense(tripId: Long, expense: ExpenseLog) {
        withContext(Dispatchers.IO) {
            dbHelper.runInTransaction {
                val id = dbHelper.insertExpenseLog(expense.copy(vehicleId = currentVehicleId))
                dbHelper.linkTripItem(tripId, TripItemType.EXPENSE, id)
            }
        }
        refresh()
    }

    suspend fun linkToTrip(tripId: Long, fuelIds: List<Long>, expenseIds: List<Long>) {
        withContext(Dispatchers.IO) {
            dbHelper.runInTransaction {
                fuelIds.forEach { dbHelper.linkTripItem(tripId, TripItemType.FUEL, it) }
                expenseIds.forEach { dbHelper.linkTripItem(tripId, TripItemType.EXPENSE, it) }
            }
        }
        refresh()
    }

    suspend fun unlinkFromTrip(type: TripItemType, itemId: Long) {
        withContext(Dispatchers.IO) { dbHelper.unlinkTripItem(type, itemId) }
        refresh()
    }

    // ---------------- Document locker ----------------

    suspend fun addDocument(doc: VehicleDocument) {
        withContext(Dispatchers.IO) { dbHelper.insertDocument(doc) }
        refresh()
    }

    suspend fun updateDocument(doc: VehicleDocument) {
        withContext(Dispatchers.IO) { dbHelper.updateDocument(doc) }
        refresh()
    }

    suspend fun deleteDocument(id: Long) {
        withContext(Dispatchers.IO) { dbHelper.deleteDocument(id) }
        refresh()
    }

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

    // ---------------- Depreciation ----------------

    suspend fun saveDepreciation(assumptions: DepreciationAssumptions) {
        withContext(Dispatchers.IO) { dbHelper.saveDepreciation(currentVehicleId, assumptions) }
        refresh()
    }

    suspend fun resetDepreciation() {
        withContext(Dispatchers.IO) { dbHelper.deleteDepreciation(currentVehicleId) }
        refresh()
    }

    /**
     * Applies a validated backup inside one database transaction: if anything fails the transaction
     * rolls back and the existing data is untouched. [RestoreMode.REPLACE] swaps everything for the
     * backup contents; [RestoreMode.MERGE] adds only what is not already in the app.
     */
    suspend fun restoreBackup(payload: BackupPayload, mode: RestoreMode = RestoreMode.REPLACE): RestoreResult {
        var newCurrent = currentVehicleId
        var result = RestoreResult(0, 0, 0, 0, 0)
        val pendingBudgets = mutableListOf<Pair<Long, Double>>()
        withContext(Dispatchers.IO) {
            dbHelper.runInTransaction {
                val (current, res) = if (mode == RestoreMode.MERGE) {
                    mergeBackup(payload, pendingBudgets)
                } else {
                    replaceBackup(payload, pendingBudgets)
                }
                newCurrent = current
                result = res
            }
            // Apply SharedPreferences budget updates only after the DB transaction commits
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
        // Only touch in-memory state after the transaction has committed
        currentVehicleId = newCurrent
        refresh(currentVehicleId)
        return result
    }

    private fun replaceBackup(
        payload: BackupPayload,
        pendingBudgets: MutableList<Pair<Long, Double>>
    ): Pair<Long, RestoreResult> {
        var current = currentVehicleId
        val categories = ensureCustomCategories(payload)
        if (payload.isLegacySingle) {
            // Old single-car file: restore into the active car (or create it)
            val v = payload.vehicles.first()
            if (current == 0L) {
                current = dbHelper.insertNewVehicle(v.carProfile)
            } else {
                dbHelper.clearLogsForVehicle(current)
                dbHelper.saveCarProfile(v.carProfile.copy(id = current))
            }
            insertVehicleLogs(v, current, categories, pendingBudgets)
        } else {
            // Full backup: replaces everything with the vehicles in the file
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
        pendingBudgets: MutableList<Pair<Long, Double>>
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

                // Fuel: same idea as expenses, so trips can still link to entries that already existed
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

                // Expenses: remember which expense each key maps to so service records can still link to it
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

                // Intervals: keep the user's own settings, only fill in categories that have none
                val haveInterval = dbHelper.getMaintenanceIntervals(match.id).map { it.categoryId }.toSet()
                v.maintenanceIntervals.forEach { i ->
                    val catId = resolveCategoryId(categories, i.categoryKey, i.categoryName)
                    if (catId !in haveInterval) {
                        dbHelper.setMaintenanceInterval(MaintenanceInterval(match.id, catId, i.intervalKm, i.intervalMonths))
                    }
                }

                // Service records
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
                // Trips: add the ones not already there and attach their entries (new or pre-existing)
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
        // Documents that belong to no particular vehicle
        val haveGeneral = dbHelper.getDocuments(0L).map { documentKey(it) }.toMutableSet()
        payload.generalDocuments.forEach { d ->
            val doc = d.toDocument(0L)
            if (haveGeneral.add(documentKey(doc))) { dbHelper.insertDocument(doc); documentsAdded++ } else skipped++
        }
        return current to RestoreResult(vehiclesAdded, fuel, expenses, reminders, skipped, maintenance, tripsAdded, documentsAdded)
    }

    /** Finds (or creates) the category a backup entry refers to: by key, else by name, else a new custom one. */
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

    fun readCostOptions(vehicleId: Long): VehicleCostOptions {
        val p = prefs ?: return VehicleCostOptions()
        return VehicleCostOptions(
            includeParkingInRunning = p.getBoolean("cost_parking_in_running", true),
            includeTollsInRunning = p.getBoolean("cost_tolls_in_running", true),
            includeRegistrationInDepreciation = p.getBoolean("dep_include_reg_$vehicleId", true)
        )
    }

    private fun computeStats(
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

        val validEconomies = fuelLogs.filter { it.log.isFullTank }.mapNotNull { it.economyKmPerLiter }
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
        val depreciation = costSummary.depreciation
        val effectiveResale = costSummary.resaleValue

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
            totalFoodCost = foodCost,
            totalAccommodationCost = accommodationCost,
            totalEmiInterestCost = emiInterestCost,
            totalInsuranceBenefit = insuranceBenefit,
            averageFuelEconomyKmPerL = avgEconomy,
            latestFuelEconomyKmPerL = latestEconomy,
            estimatedDepreciation = depreciation,
            estimatedResaleValue = effectiveResale,
            totalLoanPaid = profile.totalLoanPaid,
            remainingLoanBalance = remainingBalance,
            monthlyBreakdown = monthlyBreakdown,
            yearlyBreakdown = yearlyBreakdown,
            costSummary = costSummary
        )
    }

    fun buildCsvSummary(): String {
        val s = _state.value
        val sb = StringBuilder()
        fun esc(v: String) = v.replace("\"", "\"\"")
        sb.appendLine("Type,Date,OdometerKm,CategoryOrStation,TitleOrNotes,Liters,Cost(${s.carProfile.currencySymbol}),BillId")
        val categoryNames = s.maintenanceCategories.associate { it.id to it.name }
        val timeline = TimelineLogic.build(
            fuel = s.fuelLogs.map { it.log },
            expenses = s.expenseLogs,
            records = s.maintenanceRecords,
            categoryNames = categoryNames,
            trips = s.trips,
            documents = s.documents
        )
        timeline.forEach { row ->
            val typeCol = when (row.kind) {
                TimelineKind.FUEL -> "FUEL"
                TimelineKind.COST -> row.expenseCategory?.name ?: "COST"
                TimelineKind.SERVICE -> "SERVICE"
                TimelineKind.DOCUMENT -> "DOCUMENT"
                TimelineKind.TRIP -> "TRIP"
            }
            val litersCol = if (row.kind == TimelineKind.FUEL) row.liters.toString() else "0"
            val costCol = row.amount?.toString() ?: ""
            sb.appendLine(
                "$typeCol,${row.date},${row.odometerKm},\"${esc(row.detail)}\",\"${esc(row.title)}\",$litersCol,$costCol,\"${esc(row.billId)}\""
            )
        }
        return sb.toString()
    }

    companion object {
        @Volatile
        private var instance: CarCostRepository? = null

        fun getInstance(context: Context): CarCostRepository {
            return instance ?: synchronized(this) {
                instance ?: run {
                    val appCtx = context.applicationContext
                    val prefs = appCtx.getSharedPreferences(BackupManager.PREFS, Context.MODE_PRIVATE)
                    CarCostRepository(CarCostDatabaseHelper(appCtx), prefs).also { instance = it }
                }
            }
        }
    }
}
