package com.carcoststats.app.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.carcoststats.app.data.AppThemeMode
import com.carcoststats.app.data.BackupJsonHelper
import com.carcoststats.app.data.CarCostDataState
import com.carcoststats.app.data.CarCostDatabaseHelper
import com.carcoststats.app.data.CarCostRepository
import com.carcoststats.app.data.CarProfile
import com.carcoststats.app.data.DateFormatOption
import com.carcoststats.app.data.ExpenseCategory
import com.carcoststats.app.data.ExpenseLog
import com.carcoststats.app.data.FuelLog
import com.carcoststats.app.data.ReminderItem
import com.carcoststats.app.data.ReminderType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CarCostViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val prefs = application.getSharedPreferences("app_settings_prefs", Context.MODE_PRIVATE)
    private val repository = CarCostRepository(CarCostDatabaseHelper(application))
    val uiState: StateFlow<CarCostDataState> = repository.state

    private val _themeMode = MutableStateFlow(loadThemeMode())
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    private val _dateFormat = MutableStateFlow(loadDateFormat())
    val dateFormat: StateFlow<DateFormatOption> = _dateFormat.asStateFlow()

    private val _autoBackupEnabled = MutableStateFlow(prefs.getBoolean("auto_backup_enabled", false))
    val autoBackupEnabled: StateFlow<Boolean> = _autoBackupEnabled.asStateFlow()

    private val _autoBackupUri = MutableStateFlow(prefs.getString("auto_backup_uri", null))
    val autoBackupUri: StateFlow<String?> = _autoBackupUri.asStateFlow()

    private val _backupStatus = MutableStateFlow<String?>(null)
    val backupStatus: StateFlow<String?> = _backupStatus.asStateFlow()

    init {
        viewModelScope.launch {
            repository.refresh()
        }
    }

    private fun loadThemeMode(): AppThemeMode {
        val raw = prefs.getString("theme_mode", AppThemeMode.SYSTEM.name) ?: AppThemeMode.SYSTEM.name
        return runCatching { AppThemeMode.valueOf(raw) }.getOrDefault(AppThemeMode.SYSTEM)
    }

    private fun loadDateFormat(): DateFormatOption {
        val raw = prefs.getString("date_format", DateFormatOption.ISO_YYYY_MM_DD.name) ?: DateFormatOption.ISO_YYYY_MM_DD.name
        return runCatching { DateFormatOption.valueOf(raw) }.getOrDefault(DateFormatOption.ISO_YYYY_MM_DD)
    }

    fun setThemeMode(mode: AppThemeMode) {
        prefs.edit().putString("theme_mode", mode.name).apply()
        _themeMode.value = mode
    }

    fun setDateFormat(option: DateFormatOption) {
        prefs.edit().putString("date_format", option.name).apply()
        _dateFormat.value = option
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("auto_backup_enabled", enabled).apply()
        _autoBackupEnabled.value = enabled
        if (enabled && _autoBackupUri.value != null) {
            viewModelScope.launch { maybeAutoBackup() }
        }
    }

    fun registerAutoBackupUri(uri: Uri) {
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        prefs.edit()
            .putString("auto_backup_uri", uri.toString())
            .putBoolean("auto_backup_enabled", true)
            .apply()
        _autoBackupUri.value = uri.toString()
        _autoBackupEnabled.value = true
        exportBackupToUri(uri)
    }

    private suspend fun maybeAutoBackup() {
        val uriStr = _autoBackupUri.value ?: return
        if (!_autoBackupEnabled.value || !uiState.value.hasVehicles) return
        val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return
        runCatching {
            val json = BackupJsonHelper.stateToJsonString(uiState.value)
            withContext(Dispatchers.IO) {
                appContext.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                } ?: appContext.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
            }
        }.onSuccess {
            _backupStatus.value = "Auto-backup updated for '${uiState.value.carProfile.name}'."
        }
    }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val json = BackupJsonHelper.stateToJsonString(uiState.value)
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Could not open file for writing")
                }
            }.onSuccess {
                _backupStatus.value = "Backup saved for '${uiState.value.carProfile.name}'."
            }.onFailure { err ->
                _backupStatus.value = "Backup failed: ${err.message}"
            }
        }
    }

    fun restoreBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val jsonText = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Could not read backup file")
                }
                val payload = BackupJsonHelper.jsonStringToBackupPayload(jsonText)
                repository.restoreBackup(payload)
                payload
            }.onSuccess { payload ->
                _backupStatus.value = "Restored '${payload.carProfile.name}' (${payload.fuelLogs.size} fuel, ${payload.expenseLogs.size} expenses)."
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
                maybeAutoBackup()
            }.onFailure { err ->
                _backupStatus.value = "CSV import failed: ${err.message}"
            }
        }
    }

    fun switchVehicle(vehicleId: Long) {
        viewModelScope.launch { repository.switchVehicle(vehicleId) }
    }

    fun addVehicle(profile: CarProfile) {
        viewModelScope.launch {
            repository.addVehicle(profile)
            maybeAutoBackup()
        }
    }

    fun addVehicleByName(name: String) {
        viewModelScope.launch {
            repository.addVehicle(CarProfile(name = name.ifBlank { "New Car" }))
            maybeAutoBackup()
        }
    }

    fun saveCarProfile(profile: CarProfile) {
        viewModelScope.launch {
            repository.saveCarProfile(profile)
            maybeAutoBackup()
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
            maybeAutoBackup()
        }
    }

    fun updateFuelLog(log: FuelLog) {
        viewModelScope.launch {
            repository.updateFuelLog(log)
            maybeAutoBackup()
        }
    }

    fun deleteFuelLog(id: Long) {
        viewModelScope.launch {
            repository.deleteFuelLog(id)
            maybeAutoBackup()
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
            maybeAutoBackup()
        }
    }

    fun updateExpenseLog(log: ExpenseLog) {
        viewModelScope.launch {
            repository.updateExpenseLog(log)
            maybeAutoBackup()
        }
    }

    fun deleteExpenseLog(id: Long) {
        viewModelScope.launch {
            repository.deleteExpenseLog(id)
            maybeAutoBackup()
        }
    }

    fun addReminder(
        title: String,
        type: ReminderType,
        dueDate: String,
        dueOdometerKm: Int,
        notes: String
    ) {
        viewModelScope.launch {
            repository.addReminder(
                ReminderItem(
                    title = title,
                    type = type,
                    dueDate = dueDate,
                    dueOdometerKm = dueOdometerKm,
                    notes = notes
                )
            )
            maybeAutoBackup()
        }
    }

    fun deleteReminder(id: Long) {
        viewModelScope.launch {
            repository.deleteReminder(id)
            maybeAutoBackup()
        }
    }

    fun clearAllLogs() {
        viewModelScope.launch {
            repository.clearAllLogs()
            maybeAutoBackup()
        }
    }

    fun getCsvExportText(): String = repository.buildCsvSummary()
}
