package com.carcoststats.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.carcoststats.app.data.BackupJsonHelper
import com.carcoststats.app.data.CarCostDataState
import com.carcoststats.app.data.CarCostDatabaseHelper
import com.carcoststats.app.data.CarCostRepository
import com.carcoststats.app.data.CarProfile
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
    private val repository = CarCostRepository(CarCostDatabaseHelper(application))
    val uiState: StateFlow<CarCostDataState> = repository.state

    private val _backupStatus = MutableStateFlow<String?>(null)
    val backupStatus: StateFlow<String?> = _backupStatus.asStateFlow()

    init {
        viewModelScope.launch {
            repository.refresh()
        }
    }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val json = BackupJsonHelper.stateToJsonString(uiState.value)
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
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
            }.onFailure { err ->
                _backupStatus.value = "CSV import failed: ${err.message}"
            }
        }
    }

    fun switchVehicle(vehicleId: Long) {
        viewModelScope.launch { repository.switchVehicle(vehicleId) }
    }

    fun addVehicle(profile: CarProfile) {
        viewModelScope.launch { repository.addVehicle(profile) }
    }

    fun addVehicleByName(name: String) {
        viewModelScope.launch { repository.addVehicle(CarProfile(name = name.ifBlank { "New Car" })) }
    }

    fun saveCarProfile(profile: CarProfile) {
        viewModelScope.launch { repository.saveCarProfile(profile) }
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
        }
    }

    fun updateFuelLog(log: FuelLog) {
        viewModelScope.launch { repository.updateFuelLog(log) }
    }

    fun deleteFuelLog(id: Long) {
        viewModelScope.launch { repository.deleteFuelLog(id) }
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
        }
    }

    fun updateExpenseLog(log: ExpenseLog) {
        viewModelScope.launch { repository.updateExpenseLog(log) }
    }

    fun deleteExpenseLog(id: Long) {
        viewModelScope.launch { repository.deleteExpenseLog(id) }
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
        }
    }

    fun deleteReminder(id: Long) {
        viewModelScope.launch { repository.deleteReminder(id) }
    }

    fun clearAllLogs() {
        viewModelScope.launch { repository.clearAllLogs() }
    }

    fun getCsvExportText(): String = repository.buildCsvSummary()
}
