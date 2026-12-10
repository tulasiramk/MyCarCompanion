package com.carcoststats.app.data.db

import android.content.Context
import android.content.SharedPreferences
import com.carcoststats.app.data.backup.BackupManager
import com.carcoststats.app.data.db.store.BackupSupport
import com.carcoststats.app.data.db.store.MaintenanceTripStore
import com.carcoststats.app.data.db.store.StatsCalculator
import com.carcoststats.app.data.db.store.VehicleEntryStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
import com.carcoststats.app.domain.costs.AllVehiclesTotals
import com.carcoststats.app.domain.costs.VehicleCostCalculator
import com.carcoststats.app.domain.costs.computeAllVehiclesTotals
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

/** Parts of the data load that may fail on their own without blocking the rest of the screen. */
enum class DataSection {
    MAINTENANCE_RECORDS, MAINTENANCE_CATEGORIES, MAINTENANCE_INTERVALS,
    TRIPS, TRIP_LINKS, DEPRECIATION, DOCUMENTS, FUEL_SUMMARIES, ALL_VEHICLES_TOTALS, VEHICLE_META
}

/**
 * Runs one optional part of a refresh. On failure the section is recorded in [failed] and [default] is
 * returned, so the UI can warn that data may be missing instead of silently showing an empty list.
 * Cancellation is rethrown: swallowing it would keep a cancelled refresh running.
 */
internal inline fun <T> guardedLoad(
    section: DataSection,
    failed: MutableSet<DataSection>,
    default: T,
    block: () -> T
): T = try {
    block()
} catch (e: kotlinx.coroutines.CancellationException) {
    throw e
} catch (e: Exception) {
    failed += section
    default
}

data class VehicleSummaryMeta(
    val odometerKm: Int = 0,
    val overdueCount: Int = 0
)

data class CarCostDataState(
    /** False only until the first read of the database finishes; stops the "add your first vehicle" screen flashing at launch. */
    val isLoaded: Boolean = false,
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
    val vehicleMeta: Map<Long, VehicleSummaryMeta> = emptyMap(),
    val allVehiclesTotals: AllVehiclesTotals? = null,
    /** Optional sections that failed to load in the last refresh; their data may be missing from the screen. */
    val loadWarnings: Set<DataSection> = emptySet()
) {
    /** Highest odometer seen anywhere for the active vehicle, including service records. */
    val odometerKm: Int
        get() = maxOf(stats.currentOdometerKm, maintenanceRecords.maxOfOrNull { it.odometerKm } ?: 0)
}

class CarCostRepository(private val dbHelper: CarCostDatabaseHelper, private val prefs: SharedPreferences? = null) {

    private val _state = MutableStateFlow(CarCostDataState())
    val state: StateFlow<CarCostDataState> = _state.asStateFlow()

    @Volatile
    private var currentVehicleId: Long = 0L

    /** Serialises refreshes so two quick saves can never publish an older snapshot over a newer one. */
    private val refreshMutex = Mutex()


    private val statsCalculator = StatsCalculator(dbHelper, prefs)
    private val vehicleEntryStore = VehicleEntryStore(dbHelper, prefs)
    private val maintenanceTripStore = MaintenanceTripStore(dbHelper)
    private val backupSupport = BackupSupport(dbHelper, prefs)

    suspend fun refresh(vehicleId: Long = currentVehicleId) = refreshMutex.withLock { withContext(Dispatchers.IO) {
        val vehicles = vehicleEntryStore.applyGlobalCurrency(dbHelper.getAllVehicles())
        if (vehicles.isEmpty()) {
            currentVehicleId = 0L
            _state.value = CarCostDataState(isLoaded = true, hasVehicles = false)
            return@withContext
        }

        val active = vehicles.find { it.id == vehicleId }
            ?: vehicles.firstOrNull { !it.isArchived }
            ?: vehicles.first()
        currentVehicleId = active.id

        val failed = linkedSetOf<DataSection>()
        fun <T> safe(section: DataSection, default: T, block: () -> T): T = guardedLoad(section, failed, default, block)

        val rawFuel = dbHelper.getFuelLogsForVehicle(active.id)
        val expenses = dbHelper.getExpenseLogsForVehicle(active.id)
        val reminders = dbHelper.getRemindersForVehicle(active.id)
        val maintRecords = safe(DataSection.MAINTENANCE_RECORDS, emptyList()) { dbHelper.getMaintenanceRecords(active.id) }
        val trips = safe(DataSection.TRIPS, emptyList()) { dbHelper.getTrips(active.id) }
        val savedDepreciation = safe(DataSection.DEPRECIATION, null) { dbHelper.getDepreciation(active.id) }

        // Each other vehicle's rows are read at most once per refresh, however many sections need them.
        val fuelOf = PerRefreshCache { id: Long -> dbHelper.getFuelLogsForVehicle(id) }.seed(active.id, rawFuel)
        val expensesOf = PerRefreshCache { id: Long -> dbHelper.getExpenseLogsForVehicle(id) }.seed(active.id, expenses)

        val fuelWithEconomy = computeFuelEconomy(rawFuel)
        val stats = statsCalculator.computeStats(active, fuelWithEconomy, expenses, maintRecords, savedDepreciation, trips)
        val readings = rawFuel.map { it.date to it.odometerKm } +
            expenses.map { it.date to it.odometerKm } +
            maintRecords.map { it.date to it.odometerKm }
        val activeVehicles = vehicles.filter { !it.isArchived }
        val fuelSummaries = if (activeVehicles.size > 1) {
            safe(DataSection.FUEL_SUMMARIES, emptyList()) { activeVehicles.map { v -> vehicleFuelSummary(v.id, v.name, fuelOf(v.id), v.fuelType) } }
        } else emptyList()
        val maintCats = safe(DataSection.MAINTENANCE_CATEGORIES, emptyList()) { dbHelper.getMaintenanceCategories() }
        val activeMaintIntervals = safe(DataSection.MAINTENANCE_INTERVALS, emptyList()) { dbHelper.getMaintenanceIntervals(active.id) }
        val activeDocs = safe(DataSection.DOCUMENTS, emptyList()) { dbHelper.getDocuments(active.id) + dbHelper.getDocuments(0L) }
        val metaVehicles = (activeVehicles + active).distinctBy { it.id }
        val vehicleMeta = safe(DataSection.VEHICLE_META, emptyMap()) {
            statsCalculator.buildVehicleMeta(
                metaVehicles, active, rawFuel, expenses, reminders, maintRecords, maintCats, activeMaintIntervals, activeDocs,
                fuelOf = { fuelOf(it) },
                expensesOf = { expensesOf(it) }
            )
        }
        val allVehiclesTotals = if (activeVehicles.size > 1) {
            safe(DataSection.ALL_VEHICLES_TOTALS, null) {
                val fCosts = mutableListOf<Double>()
                val eCosts = mutableListOf<Double>()
                val dists = mutableListOf<Int>()
                activeVehicles.forEach { v ->
                    val vFuel = fuelOf(v.id)
                    val vExp = expensesOf(v.id)
                    fCosts += vFuel.sumOf { it.totalCost }
                    eCosts += vExp.sumOf { it.cost }
                    val maxOdo = maxOf(
                        v.initialOdometerKm,
                        vFuel.maxOfOrNull { it.odometerKm } ?: 0,
                        vExp.maxOfOrNull { it.odometerKm } ?: 0
                    )
                    dists += (maxOdo - v.initialOdometerKm).coerceAtLeast(0)
                }
                computeAllVehiclesTotals(activeVehicles.size, fCosts, eCosts, dists)
            }
        } else null

        val tripLinks = safe(DataSection.TRIP_LINKS, emptyList()) { dbHelper.getTripLinks(active.id) }

        _state.value = CarCostDataState(
            isLoaded = true,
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
            tripLinks = tripLinks,
            documents = activeDocs,
            depreciation = if (prefs != null) resolveDepreciationAssumptions(savedDepreciation, DepreciationPreferences.load(prefs), active.isUsedPurchase) else (savedDepreciation ?: DepreciationAssumptions()),
            hasCustomDepreciation = savedDepreciation != null,
            vehicleFuelSummaries = fuelSummaries,
            vehicleMeta = vehicleMeta,
            allVehiclesTotals = allVehiclesTotals,
            loadWarnings = failed.toSet()
        )
    } }

    suspend fun switchVehicle(vehicleId: Long) {
        refresh(vehicleId)
    }

    suspend fun setVehicleArchived(vehicleId: Long, archived: Boolean) {
        val nextActiveId = vehicleEntryStore.setVehicleArchived(vehicleId, archived, state.value.activeVehicleId)
        if (nextActiveId != null) refresh(nextActiveId)
    }

    suspend fun setCurrency(symbol: String) {
        vehicleEntryStore.setCurrencySymbol(symbol)
        refresh(currentVehicleId)
    }

    suspend fun addVehicle(profile: CarProfile): Long {
        val newId = vehicleEntryStore.addVehicle(profile)
        refresh(newId)
        return newId
    }

    suspend fun saveCarProfile(profile: CarProfile) {
        vehicleEntryStore.saveCarProfile(profile, currentVehicleId)
        refresh(currentVehicleId)
    }

    suspend fun addFuelLog(log: FuelLog, tripId: Long = 0L) {
        vehicleEntryStore.addFuelLog(log, currentVehicleId, tripId)
        refresh(currentVehicleId)
    }

    suspend fun updateFuelLog(log: FuelLog) {
        vehicleEntryStore.updateFuelLog(log, currentVehicleId)
        refresh(currentVehicleId)
    }

    suspend fun deleteFuelLog(id: Long) {
        vehicleEntryStore.deleteFuelLog(id)
        refresh(currentVehicleId)
    }

    suspend fun addExpenseLog(log: ExpenseLog, tripId: Long = 0L, insuranceEndDate: String = "") {
        vehicleEntryStore.addExpenseLog(log, currentVehicleId, state.value.carProfile, tripId, insuranceEndDate)
        refresh(currentVehicleId)
    }

    suspend fun updateExpenseLog(log: ExpenseLog, insuranceEndDate: String = "") {
        vehicleEntryStore.updateExpenseLog(log, currentVehicleId, state.value, insuranceEndDate)
        refresh(currentVehicleId)
    }

    suspend fun deleteExpenseLog(id: Long) {
        vehicleEntryStore.deleteExpenseLog(id)
        refresh(currentVehicleId)
    }

    suspend fun addReminder(item: ReminderItem) {
        vehicleEntryStore.addReminder(item, currentVehicleId)
        refresh(currentVehicleId)
    }

    suspend fun updateReminder(item: ReminderItem) {
        vehicleEntryStore.updateReminder(item, currentVehicleId)
        refresh(currentVehicleId)
    }

    suspend fun deleteReminder(id: Long) {
        vehicleEntryStore.deleteReminder(id)
        refresh(currentVehicleId)
    }

    suspend fun addMaintenanceRecord(record: MaintenanceRecord, cost: Double) {
        maintenanceTripStore.addMaintenanceRecord(record, currentVehicleId, state.value.maintenanceCategories, cost)
        refresh()
    }

    suspend fun updateMaintenanceRecord(record: MaintenanceRecord, cost: Double) {
        maintenanceTripStore.updateMaintenanceRecord(record, state.value.maintenanceCategories, cost)
        refresh()
    }

    suspend fun deleteMaintenanceRecord(record: MaintenanceRecord) {
        maintenanceTripStore.deleteMaintenanceRecord(record)
        refresh()
    }

    suspend fun addMaintenanceCategory(name: String, intervalKm: Int, intervalMonths: Int) {
        maintenanceTripStore.addMaintenanceCategory(name, intervalKm, intervalMonths)
        refresh()
    }

    suspend fun updateMaintenanceCategory(category: MaintenanceCategory) {
        maintenanceTripStore.updateMaintenanceCategory(category)
        refresh()
    }

    suspend fun deleteMaintenanceCategory(category: MaintenanceCategory): Boolean {
        val deleted = maintenanceTripStore.deleteMaintenanceCategory(category)
        if (deleted) refresh()
        return deleted
    }

    suspend fun setMaintenanceInterval(categoryId: Long, intervalKm: Int, intervalMonths: Int) {
        maintenanceTripStore.setMaintenanceInterval(currentVehicleId, categoryId, intervalKm, intervalMonths)
        refresh()
    }

    suspend fun resetMaintenanceInterval(categoryId: Long) {
        maintenanceTripStore.resetMaintenanceInterval(currentVehicleId, categoryId)
        refresh()
    }

    suspend fun addTrip(trip: Trip) {
        maintenanceTripStore.addTrip(trip, currentVehicleId)
        refresh()
    }

    suspend fun updateTrip(trip: Trip) {
        maintenanceTripStore.updateTrip(trip, currentVehicleId)
        refresh()
    }

    suspend fun deleteTrip(tripId: Long) {
        maintenanceTripStore.deleteTrip(tripId)
        refresh()
    }

    suspend fun addTripExpense(tripId: Long, expense: ExpenseLog) {
        maintenanceTripStore.addTripExpense(tripId, expense, currentVehicleId)
        refresh()
    }

    suspend fun linkToTrip(tripId: Long, fuelIds: List<Long>, expenseIds: List<Long>) {
        maintenanceTripStore.linkToTrip(tripId, fuelIds, expenseIds)
        refresh()
    }

    suspend fun unlinkFromTrip(type: TripItemType, itemId: Long) {
        maintenanceTripStore.unlinkFromTrip(type, itemId)
        refresh()
    }

    suspend fun addDocument(doc: VehicleDocument) {
        maintenanceTripStore.addDocument(doc)
        refresh()
    }

    suspend fun updateDocument(doc: VehicleDocument) {
        maintenanceTripStore.updateDocument(doc)
        refresh()
    }

    suspend fun deleteDocument(id: Long) {
        maintenanceTripStore.deleteDocument(id)
        refresh()
    }

    suspend fun allDocumentPaths(): Set<String> = backupSupport.allDocumentPaths()

    suspend fun allReceiptPaths(): Set<String> = backupSupport.allReceiptPaths()

    suspend fun saveDepreciation(assumptions: DepreciationAssumptions) {
        maintenanceTripStore.saveDepreciation(currentVehicleId, assumptions)
        refresh()
    }

    suspend fun resetDepreciation() {
        maintenanceTripStore.resetDepreciation(currentVehicleId)
        refresh()
    }

    suspend fun restoreBackup(payload: BackupPayload, mode: RestoreMode = RestoreMode.REPLACE): RestoreResult {
        val (newCurrent, result) = backupSupport.restoreBackup(payload, mode, currentVehicleId)
        currentVehicleId = newCurrent
        refresh(currentVehicleId)
        return result
    }

    suspend fun importCsv(csvText: String): com.carcoststats.app.data.backup.CsvImport.Result {
        val (activeId, result) = backupSupport.importCsv(
            csvText, currentVehicleId, _state.value.carProfile.fuelType.isElectric
        )
        currentVehicleId = activeId
        refresh(currentVehicleId)
        return result
    }

    suspend fun importFuelLogs(logs: List<FuelLog>): Int {
        val (activeId, count) = backupSupport.importFuelLogs(logs, currentVehicleId)
        currentVehicleId = activeId
        if (count > 0) refresh(currentVehicleId)
        return count
    }

    fun readCostOptions(vehicleId: Long): VehicleCostOptions = statsCalculator.readCostOptions(vehicleId)

    fun buildCsvSummary(): String = backupSupport.buildCsvSummary(_state.value)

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
