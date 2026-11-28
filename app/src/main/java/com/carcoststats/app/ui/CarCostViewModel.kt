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
import com.carcoststats.app.data.CarCostDataState
import com.carcoststats.app.data.CarCostDatabaseHelper
import com.carcoststats.app.data.CarCostRepository
import com.carcoststats.app.data.CarProfile
import com.carcoststats.app.data.DateFormatOption
import com.carcoststats.app.data.DateRange
import com.carcoststats.app.data.ExpenseCategory
import com.carcoststats.app.data.ExpenseLog
import com.carcoststats.app.data.FuelLog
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
data class UndoEvent(val message: String, val undo: suspend () -> Unit)

class CarCostViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val prefs = application.getSharedPreferences(BackupManager.PREFS, Context.MODE_PRIVATE)
    private val repository = CarCostRepository(CarCostDatabaseHelper(application))
    val uiState: StateFlow<CarCostDataState> = repository.state

    private val _themeMode = MutableStateFlow(loadThemeMode())
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    private val _dateFormat = MutableStateFlow(loadDateFormat())
    val dateFormat: StateFlow<DateFormatOption> = _dateFormat.asStateFlow()

    private val _heroRange = MutableStateFlow(loadHeroRange())
    val heroRange: StateFlow<DateRange> = _heroRange.asStateFlow()

    private val _includeEmiInterest = MutableStateFlow(prefs.getBoolean("include_emi_interest", true))
    val includeEmiInterest: StateFlow<Boolean> = _includeEmiInterest.asStateFlow()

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
        viewModelScope.launch { repository.refresh() }
        Scheduler.ensureScheduled(appContext)
    }

    override fun onCleared() {
        prefs.unregisterOnSharedPreferenceChangeListener(prefsListener)
        super.onCleared()
    }

    private fun loadThemeMode(): AppThemeMode {
        val raw = prefs.getString("theme_mode", AppThemeMode.SYSTEM.name) ?: AppThemeMode.SYSTEM.name
        return runCatching { AppThemeMode.valueOf(raw) }.getOrDefault(AppThemeMode.SYSTEM)
    }

    private fun loadDateFormat(): DateFormatOption {
        val raw = prefs.getString("date_format", DateFormatOption.ISO_YYYY_MM_DD.name) ?: DateFormatOption.ISO_YYYY_MM_DD.name
        return runCatching { DateFormatOption.valueOf(raw) }.getOrDefault(DateFormatOption.ISO_YYYY_MM_DD)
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

    fun setDateFormat(option: DateFormatOption) {
        prefs.edit().putString("date_format", option.name).apply()
        _dateFormat.value = option
    }

    fun setHeroRange(range: DateRange) {
        prefs.edit().putString("hero_date_range", range.name).apply()
        _heroRange.value = range
    }

    fun setIncludeEmiInterest(include: Boolean) {
        prefs.edit().putBoolean("include_emi_interest", include).apply()
        _includeEmiInterest.value = include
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

    fun restoreBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val payload = withContext(Dispatchers.IO) { BackupManager.readPayload(appContext, uri) }
                repository.restoreBackup(payload)
                payload
            }.onSuccess { payload ->
                val fuel = payload.vehicles.sumOf { it.fuelLogs.size }
                val exp = payload.vehicles.sumOf { it.expenseLogs.size }
                _backupStatus.value = "Restored ${payload.vehicles.size} vehicle(s): $fuel fuel and $exp expense entries."
                afterChange()
            }.onFailure { err ->
                _backupStatus.value = "Restore failed: ${err.message}"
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
        receiptUri: String = ""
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
                    receiptUri = receiptUri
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
