package com.carcoststats.app.ui.vehicle

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.carcoststats.app.data.backup.BackupManager
import com.carcoststats.app.data.db.CarCostRepository
import com.carcoststats.app.data.documents.DocumentStore
import com.carcoststats.app.data.documents.VehicleDocument
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.domain.costs.VehicleCostOptions
import com.carcoststats.app.ui.common.AppEventBus
import com.carcoststats.app.ui.common.UndoEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import android.content.Context
import com.carcoststats.app.data.backup.BackupManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class VehicleViewModel(
    application: Application,
    private val repository: CarCostRepository
) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val prefs = application.getSharedPreferences(BackupManager.PREFS, Context.MODE_PRIVATE)

    private val _recentVehicleIds = MutableStateFlow(loadRecentVehicleIds())
    val recentVehicleIds: StateFlow<List<Long>> = _recentVehicleIds.asStateFlow()

    private fun loadRecentVehicleIds(): List<Long> =
        prefs.getString("recent_vehicle_ids", "")
            ?.split(",")
            ?.mapNotNull { it.trim().toLongOrNull() }
            .orEmpty()

    private fun recordRecentVehicle(id: Long) {
        if (id <= 0L) return
        val updated = (listOf(id) + _recentVehicleIds.value.filter { it != id }).take(10)
        prefs.edit().putString("recent_vehicle_ids", updated.joinToString(",")).apply()
        _recentVehicleIds.value = updated
    }
    private val prefs = application.getSharedPreferences(BackupManager.PREFS, Context.MODE_PRIVATE)

    fun getCostOptions(vehicleId: Long = repository.state.value.activeVehicleId): VehicleCostOptions =
        repository.readCostOptions(vehicleId)

    fun updateCostOptions(vehicleId: Long, options: VehicleCostOptions) {
        prefs.edit()
            .putBoolean("cost_parking_in_running", options.includeParkingInRunning)
            .putBoolean("cost_tolls_in_running", options.includeTollsInRunning)
            .putBoolean("dep_include_reg_$vehicleId", options.includeRegistrationInDepreciation)
            .apply()
        viewModelScope.launch { repository.refresh(vehicleId) }
    }


    fun switchVehicle(vehicleId: Long) {
        recordRecentVehicle(vehicleId)
        viewModelScope.launch { repository.switchVehicle(vehicleId) }
    }

    fun setVehicleArchived(vehicleId: Long, archived: Boolean) {
        viewModelScope.launch {
            repository.setVehicleArchived(vehicleId, archived)
            AppEventBus.afterDataChange(appContext)
        }
    }

    fun addVehicle(profile: CarProfile, initialFuelLogs: List<com.carcoststats.app.data.model.FuelLog> = emptyList()) {
        viewModelScope.launch {
            repository.addVehicle(profile)
            if (initialFuelLogs.isNotEmpty()) {
                repository.importFuelLogs(initialFuelLogs)
            }
            AppEventBus.afterDataChange(appContext)
        }
    }

    fun addVehicleByName(name: String) {
        viewModelScope.launch {
            repository.addVehicle(CarProfile(name = name.ifBlank { "New Car" }))
            AppEventBus.afterDataChange(appContext)
        }
    }

    fun saveCarProfile(profile: CarProfile) {
        viewModelScope.launch {
            repository.saveCarProfile(profile)
            AppEventBus.afterDataChange(appContext)
        }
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
            AppEventBus.afterDataChange(appContext)
        }
    }

    fun deleteDocument(doc: VehicleDocument) {
        viewModelScope.launch {
            repository.deleteDocument(doc.id)
            AppEventBus.afterDataChange(appContext)
            AppEventBus.emitUndo(
                UndoEvent("Document deleted") {
                    repository.addDocument(doc.copy(id = 0L))
                    AppEventBus.afterDataChange(appContext)
                }
            )
        }
    }

    // ---------------- Trips ----------------

}
