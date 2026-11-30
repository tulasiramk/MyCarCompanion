package com.carcoststats.app.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.carcoststats.app.data.AppThemeMode
import com.carcoststats.app.data.BackupManager
import com.carcoststats.app.data.BackupPreview
import com.carcoststats.app.data.RestoreMode
import com.carcoststats.app.data.CarCostDataState
import com.carcoststats.app.data.CarCostDatabaseHelper
import com.carcoststats.app.data.CarCostRepository
import com.carcoststats.app.data.CarProfile
import com.carcoststats.app.data.DateFormatOption
import com.carcoststats.app.data.DateRange
import com.carcoststats.app.data.ExpenseCategory
import com.carcoststats.app.data.ExpenseLog
import com.carcoststats.app.data.FuelLog
import com.carcoststats.app.data.DepreciationAssumptions
import com.carcoststats.app.data.DocumentStore
import com.carcoststats.app.data.MaintenanceCategory
import com.carcoststats.app.data.VehicleDocument
import com.carcoststats.app.data.MaintenanceRecord
import com.carcoststats.app.data.Trip
import com.carcoststats.app.data.TripItemType
import com.carcoststats.app.data.ReminderItem
import com.carcoststats.app.data.ReminderType
import com.carcoststats.app.data.expenseCategoryFor
import com.carcoststats.app.data.nextDueAfterDone
import com.carcoststats.app.report.PdfExporter
import com.carcoststats.app.security.AppLock
import com.carcoststats.app.work.Scheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Shown as a snackbar after a delete; [undo] puts the entry back. */
data class PendingRestore(
    val preview: BackupPreview,
    val hasExistingData: Boolean,
    internal val staged: BackupManager.StagedBackup
)

data class UndoEvent(val message: String, val undo: suspend () -> Unit)

class CarCostViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val prefs = application.getSharedPreferences(BackupManager.PREFS, Context.MODE_PRIVATE)
    private val repository = CarCostRepository(CarCostDatabaseHelper(application))
    val uiState: StateFlow<CarCostDataState> = repository.state

    private val _themeMode = MutableStateFlow(loadThemeMode())
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    /** Follows the phone's region; there is no manual date-format setting. */
    val dateFormat: StateFlow<DateFormatOption> = MutableStateFlow(DateFormatOption.deviceDefault()).asStateFlow()

    private val _heroRange = MutableStateFlow(loadHeroRange())
    val heroRange: StateFlow<DateRange> = _heroRange.asStateFlow()

    private val _autoBackupEnabled = MutableStateFlow(prefs.getBoolean(BackupManager.KEY_ENABLED, false))
    val autoBackupEnabled: StateFlow<Boolean> = _autoBackupEnabled.asStateFlow()

    private val _autoBackupUri = MutableStateFlow(prefs.getString(BackupManager.KEY_URI, null))
    val autoBackupUri: StateFlow<String?> = _autoBackupUri.asStateFlow()

    private val _lastBackupMs = MutableStateFlow(prefs.getLong(BackupManager.KEY_LAST_SUCCESS, 0L))
    val lastBackupMs: StateFlow<Long> = _lastBackupMs.asStateFlow()

    private val _lastBackupError = MutableStateFlow(prefs.getString(BackupManager.KEY_LAST_ERROR, null))
    val lastBackupError: StateFlow<String?> = _lastBackupError.asStateFlow()

    private val _appLockEnabled = MutableStateFlow(prefs.getBoolean(AppLock.KEY_ENABLED, false))
    val appLockEnabled: StateFlow<Boolean> = _appLockEnabled.asStateFlow()

    private val _backupStatus = MutableStateFlow<String?>(null)
    val backupStatus: StateFlow<String?> = _backupStatus.asStateFlow()

    private val _undoEvents = MutableSharedFlow<UndoEvent>(extraBufferCapacity = 1)
    val undoEvents: SharedFlow<UndoEvent> = _undoEvents.asSharedFlow()

    // The background backup worker writes these keys; mirror them into the UI as they change.
    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { p, key ->
        when (key) {
            BackupManager.KEY_LAST_SUCCESS -> _lastBackupMs.value = p.getLong(BackupManager.KEY_LAST_SUCCESS, 0L)
            BackupManager.KEY_LAST_ERROR -> _lastBackupError.value = p.getString(BackupManager.KEY_LAST_ERROR, null)
        }
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(prefsListener)
        viewModelScope.launch {
            runCatching { repository.refresh() }.onFailure { err ->
                _backupStatus.value = "Your saved data could not be read (${err.message ?: err.javaClass.simpleName}). " +
                    "Nothing was deleted. Restore a backup file below, or reinstall the previous version and export a backup first."
            }
        }
        runCatching { Scheduler.ensureScheduled(appContext) }
    }

    override fun onCleared() {
        prefs.unregisterOnSharedPreferenceChangeListener(prefsListener)
        super.onCleared()
    }

    private fun loadThemeMode(): AppThemeMode {
        val raw = prefs.getString("theme_mode", AppThemeMode.SYSTEM.name) ?: AppThemeMode.SYSTEM.name
        return runCatching { AppThemeMode.valueOf(raw) }.getOrDefault(AppThemeMode.SYSTEM)
    }

    private fun loadHeroRange(): DateRange {
        val raw = prefs.getString("hero_date_range", DateRange.THIS_YEAR.name) ?: DateRange.THIS_YEAR.name
        return runCatching { DateRange.valueOf(raw) }.getOrDefault(DateRange.THIS_YEAR)
    }

    /** Every data change: queue a background Drive backup and re-check reminder notifications. */
    private fun afterChange() {
        BackupManager.onDataChanged(appContext)
        Scheduler.checkRemindersSoon(appContext)
    }

    fun setThemeMode(mode: AppThemeMode) {
        prefs.edit().putString("theme_mode", mode.name).apply()
        _themeMode.value = mode
    }

    fun setHeroRange(range: DateRange) {
        prefs.edit().putString("hero_date_range", range.name).apply()
        _heroRange.value = range
    }

    fun setAppLockEnabled(enabled: Boolean) {
        if (enabled && !AppLock.canAuthenticate(appContext)) {
            _backupStatus.value = "Set up a screen lock or fingerprint in your phone's settings first."
            return
        }
        prefs.edit().putBoolean(AppLock.KEY_ENABLED, enabled).apply()
        _appLockEnabled.value = enabled
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(BackupManager.KEY_ENABLED, enabled).apply()
        _autoBackupEnabled.value = enabled
        Scheduler.refreshBackupPeriodic(appContext)
        if (enabled) BackupManager.onDataChanged(appContext)
    }

    fun registerAutoBackupUri(uri: Uri) {
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        prefs.edit()
            .putString(BackupManager.KEY_URI, uri.toString())
            .putBoolean(BackupManager.KEY_ENABLED, true)
            .remove(BackupManager.KEY_LAST_ERROR)
            .apply()
        _autoBackupUri.value = uri.toString()
        _autoBackupEnabled.value = true
        _lastBackupError.value = null
        Scheduler.refreshBackupPeriodic(appContext)
        BackupManager.onDataChanged(appContext)
        _backupStatus.value = "Auto-backup is on. Changes are saved to that file in the background."
    }

    /** Makes [uri] the auto-backup target if the app holds write access to it. Returns false otherwise. */
    private fun linkRestoredFile(uri: Uri): Boolean {
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        val writable = appContext.contentResolver.persistedUriPermissions.any { it.uri == uri && it.isWritePermission }
        if (!writable) return false
        prefs.edit()
            .putString(BackupManager.KEY_URI, uri.toString())
            .putBoolean(BackupManager.KEY_ENABLED, true)
            .remove(BackupManager.KEY_LAST_ERROR)
            .apply()
        _autoBackupUri.value = uri.toString()
        _autoBackupEnabled.value = true
        _lastBackupError.value = null
        Scheduler.refreshBackupPeriodic(appContext)
        return true
    }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { BackupManager.writeToUri(appContext, uri) }
            }.onSuccess {
                _backupStatus.value = "Backup saved (all vehicles and receipts)."
            }.onFailure { err ->
                _backupStatus.value = "Backup failed: ${err.message}"
            }
        }
    }

    private val _pendingRestore = MutableStateFlow<PendingRestore?>(null)
    /** A backup that has been read and validated and is waiting for the user's confirmation. */
    val pendingRestore: StateFlow<PendingRestore?> = _pendingRestore.asStateFlow()

    /**
     * Step 1 of a restore: read and validate the file without changing any data, then expose a
     * preview. Nothing is overwritten until [confirmRestore] is called.
     */
    fun restoreBackupFromUri(uri: Uri) = startRestore(uri, linkAsAutoBackup = false)

    /**
     * First-start flow: the user picked an existing backup file (e.g. on Google Drive). After the restore
     * is confirmed and applied, that same file becomes the auto-backup target.
     */
    fun restoreAndLinkBackup(uri: Uri) = startRestore(uri, linkAsAutoBackup = true)

    /** File to link as the auto-backup target once its restore has succeeded. */
    private var linkAfterRestore: Uri? = null

    private fun startRestore(uri: Uri, linkAsAutoBackup: Boolean) {
        linkAfterRestore = if (linkAsAutoBackup) uri else null
        viewModelScope.launch {
            _backupStatus.value = "Checking backup file..."
            runCatching { withContext(Dispatchers.IO) { BackupManager.inspect(appContext, uri) } }
                .onSuccess { staged ->
                    if (!staged.validation.isValid) {
                        withContext(Dispatchers.IO) { BackupManager.discard(appContext) }
                        linkAfterRestore = null
                        _backupStatus.value = "Restore cancelled. This backup is damaged and was not used: " +
                            staged.validation.errors.take(3).joinToString(" ")
                    } else {
                        _backupStatus.value = null
                        _pendingRestore.value = PendingRestore(
                            preview = staged.preview,
                            hasExistingData = uiState.value.hasVehicles,
                            staged = staged
                        )
                    }
                }
                .onFailure { err ->
                    linkAfterRestore = null
                    _backupStatus.value = "Restore failed: ${err.message}. Your data was not changed."
                }
        }
    }

    fun cancelRestore() {
        _pendingRestore.value = null
        linkAfterRestore = null
        viewModelScope.launch { withContext(Dispatchers.IO) { BackupManager.discard(appContext) } }
        _backupStatus.value = "Restore cancelled. Your data was not changed."
    }

    /** Step 2: apply the validated backup (after a safety copy when replacing existing data). */
    fun confirmRestore(mode: RestoreMode) {
        val pending = _pendingRestore.value ?: return
        _pendingRestore.value = null
        val linkUri = linkAfterRestore
        linkAfterRestore = null
        viewModelScope.launch {
            _backupStatus.value = "Restoring..."
            val outcome = runCatching {
                if (mode == RestoreMode.REPLACE && pending.hasExistingData) {
                    withContext(Dispatchers.IO) { BackupManager.createSafetyBackup(appContext) }
                }
                repository.restoreBackup(pending.staged.parsed.payload, mode)
            }
            outcome.onSuccess { res ->
                val failedReceipts = runCatching {
                    withContext(Dispatchers.IO) { BackupManager.commitReceipts(appContext, pending.staged) }
                }.getOrDefault(pending.staged.stagedReceiptCount)
                withContext(Dispatchers.IO) { BackupManager.discard(appContext) }
                // Locker files that no document refers to any more are removed (privacy: no stray copies)
                runCatching { DocumentStore.purgeUnreferenced(appContext, repository.allDocumentPaths()) }
                _backupStatus.value = buildString {
                    if (mode == RestoreMode.MERGE) {
                        append("Merged: added ${res.vehicles} vehicle(s), ${res.fuel} fuel, ${res.expenses} expense, ${res.reminders} reminder, ${res.maintenance} service, ${res.trips} trip and ${res.documents} document entries")
                        if (res.skippedDuplicates > 0) append(" (${res.skippedDuplicates} duplicates skipped)")
                    } else {
                        append("Restored ${res.vehicles} vehicle(s): ${res.fuel} fuel, ${res.expenses} expense, ${res.reminders} reminder, ${res.maintenance} service, ${res.trips} trip and ${res.documents} document entries")
                    }
                    val files = pending.staged.stagedReceiptCount
                    append(" and ${files - failedReceipts} attached file(s).")
                    if (failedReceipts > 0) append(" $failedReceipts file(s) could not be copied.")
                }
                // The file the user restored from keeps being updated automatically from now on
                val linked = linkUri != null && linkRestoredFile(linkUri)
                if (linkUri != null) {
                    _backupStatus.value = _backupStatus.value + if (linked) {
                        " Auto-backup is now on and keeps saving to that same file."
                    } else {
                        " That file can't be written to, so auto-backup is off. Choose a backup file in Garage → Vehicle to turn it on."
                    }
                }
                afterChange()
            }.onFailure { err ->
                withContext(Dispatchers.IO) { BackupManager.discard(appContext) }
                _backupStatus.value = "Restore failed: ${err.message}. Your existing data was not changed."
            }
        }
    }

    fun importCsvFromUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val csvText = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Could not read CSV file")
                }
                repository.importCsv(csvText)
            }.onSuccess { (fuelCount, expCount) ->
                _backupStatus.value = "Imported $fuelCount fuel and $expCount expense logs from CSV."
                afterChange()
            }.onFailure { err ->
                _backupStatus.value = "CSV import failed: ${err.message}"
            }
        }
    }

    fun exportPdfReport(onDone: (Uri?) -> Unit) {
        viewModelScope.launch {
            val uri = withContext(Dispatchers.IO) {
                runCatching { PdfExporter.export(appContext, uiState.value) }.getOrNull()
            }
            onDone(uri)
        }
    }

    fun switchVehicle(vehicleId: Long) {
        viewModelScope.launch { repository.switchVehicle(vehicleId) }
    }

    fun setVehicleArchived(vehicleId: Long, archived: Boolean) {
        viewModelScope.launch {
            repository.setVehicleArchived(vehicleId, archived)
            afterChange()
        }
    }

    fun addVehicle(profile: CarProfile) {
        viewModelScope.launch {
            repository.addVehicle(profile)
            afterChange()
        }
    }

    fun addVehicleByName(name: String) {
        viewModelScope.launch {
            repository.addVehicle(CarProfile(name = name.ifBlank { "New Car" }))
            afterChange()
        }
    }

    fun saveCarProfile(profile: CarProfile) {
        viewModelScope.launch {
            repository.saveCarProfile(profile)
            afterChange()
        }
    }

    fun addFuelLog(
        date: String,
        odometerKm: Int,
        liters: Double,
        totalCost: Double,
        isFullTank: Boolean,
        station: String,
        notes: String,
        receiptUri: String = ""
    ) {
        viewModelScope.launch {
            repository.addFuelLog(
                FuelLog(
                    date = date,
                    odometerKm = odometerKm,
                    liters = liters,
                    totalCost = totalCost,
                    isFullTank = isFullTank,
                    station = station,
                    notes = notes,
                    receiptUri = receiptUri
                )
            )
            afterChange()
        }
    }

    fun updateFuelLog(log: FuelLog) {
        viewModelScope.launch {
            repository.updateFuelLog(log)
            afterChange()
        }
    }

    fun deleteFuelLog(id: Long) {
        val removed = uiState.value.fuelLogs.firstOrNull { it.log.id == id }?.log
        viewModelScope.launch {
            repository.deleteFuelLog(id)
            afterChange()
            if (removed != null) {
                _undoEvents.tryEmit(
                    UndoEvent("Fuel entry deleted") {
                        repository.addFuelLog(removed)
                        afterChange()
                    }
                )
            }
        }
    }

    fun addExpenseLog(
        date: String,
        odometerKm: Int,
        category: ExpenseCategory,
        title: String,
        cost: Double,
        vendor: String,
        notes: String,
        receiptUri: String = "",
        insuranceClaim: Double = 0.0
    ) {
        viewModelScope.launch {
            repository.addExpenseLog(
                ExpenseLog(
                    date = date,
                    odometerKm = odometerKm,
                    category = category,
                    title = title,
                    cost = cost,
                    vendor = vendor,
                    notes = notes,
                    receiptUri = receiptUri,
                    insuranceClaim = insuranceClaim
                )
            )
            afterChange()
        }
    }

    fun updateExpenseLog(log: ExpenseLog) {
        viewModelScope.launch {
            repository.updateExpenseLog(log)
            afterChange()
        }
    }

    fun deleteExpenseLog(id: Long) {
        val removed = uiState.value.expenseLogs.firstOrNull { it.id == id }
        viewModelScope.launch {
            repository.deleteExpenseLog(id)
            afterChange()
            if (removed != null) {
                _undoEvents.tryEmit(
                    UndoEvent("Expense deleted") {
                        repository.addExpenseLog(removed)
                        afterChange()
                    }
                )
            }
        }
    }

    fun addReminder(
        title: String,
        type: ReminderType,
        dueDate: String,
        dueOdometerKm: Int,
        notes: String,
        repeatEveryKm: Int = 0,
        repeatEveryMonths: Int = 0
    ) {
        viewModelScope.launch {
            repository.addReminder(
                ReminderItem(
                    title = title,
                    type = type,
                    dueDate = dueDate,
                    dueOdometerKm = dueOdometerKm,
                    notes = notes,
                    repeatEveryKm = repeatEveryKm,
                    repeatEveryMonths = repeatEveryMonths
                )
            )
            afterChange()
        }
    }

    fun updateReminder(item: ReminderItem) {
        viewModelScope.launch {
            repository.updateReminder(item)
            afterChange()
        }
    }

    /**
     * Marks a reminder done: optionally logs the cost as an expense, then either schedules the next
     * due date/odometer (when the reminder repeats) or removes it.
     */
    fun completeReminder(item: ReminderItem, doneDate: String, doneOdometerKm: Int, cost: Double) {
        viewModelScope.launch {
            if (cost > 0.0) {
                repository.addExpenseLog(
                    ExpenseLog(
                        date = doneDate,
                        odometerKm = doneOdometerKm,
                        category = expenseCategoryFor(item.type),
                        title = item.title,
                        cost = cost
                    )
                )
            }
            val next = nextDueAfterDone(item, doneDate, doneOdometerKm)
            if (next != null) {
                repository.updateReminder(item.copy(dueDate = next.first, dueOdometerKm = next.second))
            } else {
                repository.deleteReminder(item.id)
            }
            afterChange()
        }
    }

    // ---------------- Depreciation ----------------

    fun saveDepreciation(assumptions: DepreciationAssumptions) {
        viewModelScope.launch { repository.saveDepreciation(assumptions); afterChange() }
    }

    fun resetDepreciation() {
        viewModelScope.launch { repository.resetDepreciation(); afterChange() }
    }

    // ---------------- Document locker ----------------

    private val _documentMessage = MutableStateFlow<String?>(null)
    val documentMessage: StateFlow<String?> = _documentMessage.asStateFlow()
    fun clearDocumentMessage() { _documentMessage.value = null }

    /**
     * Saves a document. [pickedUri] (if any) is copied into the private locker; [removeFile] drops the
     * attached file. A file that was replaced or removed is deleted only after the database update succeeded.
     */
    fun saveDocument(draft: VehicleDocument, pickedUri: Uri?, removeFile: Boolean) {
        viewModelScope.launch {
            val outcome = runCatching {
                withContext(Dispatchers.IO) {
                    val imported = pickedUri?.let {
                        DocumentStore.importUri(appContext, it)
                            ?: error("That file could not be added. Choose a PDF or an image under 50 MB.")
                    }
                    val newPath = when { imported != null -> imported.path; removeFile -> ""; else -> draft.filePath }
                    val newName = when { imported != null -> imported.displayName; removeFile -> ""; else -> draft.fileName }
                    val toSave = draft.copy(filePath = newPath, fileName = newName)
                    try {
                        if (draft.id == 0L) repository.addDocument(toSave) else repository.updateDocument(toSave)
                    } catch (e: Exception) {
                        imported?.let { DocumentStore.delete(appContext, it.path) }
                        throw e
                    }
                    if (draft.filePath.isNotBlank() && newPath != draft.filePath) DocumentStore.delete(appContext, draft.filePath)
                }
            }
            outcome.onFailure { _documentMessage.value = it.message ?: "Could not save the document." }
            afterChange()
        }
    }

    fun deleteDocument(doc: VehicleDocument) {
        viewModelScope.launch {
            repository.deleteDocument(doc.id)
            if (doc.filePath.isNotBlank()) withContext(Dispatchers.IO) { DocumentStore.delete(appContext, doc.filePath) }
            afterChange()
        }
    }

    // ---------------- Trips ----------------

    fun addTrip(trip: Trip) {
        viewModelScope.launch { repository.addTrip(trip); afterChange() }
    }

    fun updateTrip(trip: Trip) {
        viewModelScope.launch { repository.updateTrip(trip); afterChange() }
    }

    fun deleteTrip(tripId: Long) {
        viewModelScope.launch { repository.deleteTrip(tripId); afterChange() }
    }

    fun addTripExpense(tripId: Long, expense: ExpenseLog) {
        viewModelScope.launch { repository.addTripExpense(tripId, expense); afterChange() }
    }

    fun linkToTrip(tripId: Long, fuelIds: List<Long>, expenseIds: List<Long>) {
        viewModelScope.launch { repository.linkToTrip(tripId, fuelIds, expenseIds); afterChange() }
    }

    fun unlinkFromTrip(type: TripItemType, itemId: Long) {
        viewModelScope.launch { repository.unlinkFromTrip(type, itemId); afterChange() }
    }

    // ---------------- Maintenance ----------------

    fun addMaintenanceRecord(categoryId: Long, date: String, odometerKm: Int, cost: Double, notes: String) {
        viewModelScope.launch {
            repository.addMaintenanceRecord(
                MaintenanceRecord(
                    vehicleId = uiState.value.activeVehicleId, categoryId = categoryId,
                    date = date, odometerKm = odometerKm, notes = notes
                ),
                cost
            )
            afterChange()
        }
    }

    fun updateMaintenanceRecord(record: MaintenanceRecord, cost: Double) {
        viewModelScope.launch {
            repository.updateMaintenanceRecord(record, cost)
            afterChange()
        }
    }

    fun deleteMaintenanceRecord(record: MaintenanceRecord) {
        viewModelScope.launch {
            repository.deleteMaintenanceRecord(record)
            afterChange()
        }
    }

    fun addMaintenanceCategory(name: String, intervalKm: Int, intervalMonths: Int) {
        viewModelScope.launch {
            repository.addMaintenanceCategory(name, intervalKm, intervalMonths)
            afterChange()
        }
    }

    fun updateMaintenanceCategory(category: MaintenanceCategory) {
        viewModelScope.launch {
            repository.updateMaintenanceCategory(category)
            afterChange()
        }
    }

    fun deleteMaintenanceCategory(category: MaintenanceCategory) {
        viewModelScope.launch {
            repository.deleteMaintenanceCategory(category)
            afterChange()
        }
    }

    fun setMaintenanceInterval(categoryId: Long, intervalKm: Int, intervalMonths: Int) {
        viewModelScope.launch {
            repository.setMaintenanceInterval(categoryId, intervalKm, intervalMonths)
            afterChange()
        }
    }

    fun resetMaintenanceInterval(categoryId: Long) {
        viewModelScope.launch {
            repository.resetMaintenanceInterval(categoryId)
            afterChange()
        }
    }

    fun deleteReminder(id: Long) {
        val removed = uiState.value.reminders.firstOrNull { it.id == id }
        viewModelScope.launch {
            repository.deleteReminder(id)
            afterChange()
            if (removed != null) {
                _undoEvents.tryEmit(
                    UndoEvent("Reminder deleted") {
                        repository.addReminder(removed)
                        afterChange()
                    }
                )
            }
        }
    }

    fun clearAllLogs() {
        viewModelScope.launch {
            repository.clearAllLogs()
            afterChange()
        }
    }

    fun getCsvExportText(): String = repository.buildCsvSummary()
}
