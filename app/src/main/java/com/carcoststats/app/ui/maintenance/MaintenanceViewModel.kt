package com.carcoststats.app.ui.maintenance

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.carcoststats.app.data.db.CarCostRepository
import com.carcoststats.app.data.maintenance.MaintenanceCategory
import com.carcoststats.app.data.maintenance.MaintenanceRecord
import com.carcoststats.app.ui.common.AppEventBus
import com.carcoststats.app.ui.common.UndoEvent
import com.carcoststats.app.ui.common.UndoEvent
import kotlinx.coroutines.launch

class MaintenanceViewModel(
    application: Application,
    private val repository: CarCostRepository
) : AndroidViewModel(application) {
    private val appContext = application.applicationContext

    fun addMaintenanceRecord(categoryId: Long, date: String, odometerKm: Int, cost: Double, notes: String) {
        viewModelScope.launch {
            repository.addMaintenanceRecord(
                MaintenanceRecord(
                    vehicleId = repository.state.value.activeVehicleId, categoryId = categoryId,
                    date = date, odometerKm = odometerKm, notes = notes
                ),
                cost
            )
            AppEventBus.afterDataChange(appContext)
        }
    }

    fun updateMaintenanceRecord(record: MaintenanceRecord, cost: Double) {
        viewModelScope.launch {
            repository.updateMaintenanceRecord(record, cost)
            AppEventBus.afterDataChange(appContext)
        }
    }

    fun deleteMaintenanceRecord(record: MaintenanceRecord) {
        val linkedCost = repository.state.value.expenseLogs.firstOrNull { it.id == record.expenseId }?.cost ?: 0.0
        viewModelScope.launch {
            repository.deleteMaintenanceRecord(record)
            AppEventBus.afterDataChange(appContext)
            AppEventBus.emitUndo(
                UndoEvent("Service record deleted") {
                    repository.addMaintenanceRecord(record.copy(id = 0L, expenseId = 0L), linkedCost)
                    AppEventBus.afterDataChange(appContext)
                }
            )
        }
    }

    fun addMaintenanceCategory(name: String, intervalKm: Int, intervalMonths: Int) {
        viewModelScope.launch {
            repository.addMaintenanceCategory(name, intervalKm, intervalMonths)
            AppEventBus.afterDataChange(appContext)
        }
    }

    fun updateMaintenanceCategory(category: MaintenanceCategory) {
        viewModelScope.launch {
            repository.updateMaintenanceCategory(category)
            AppEventBus.afterDataChange(appContext)
        }
    }

    fun deleteMaintenanceCategory(category: MaintenanceCategory) {
        viewModelScope.launch {
            repository.deleteMaintenanceCategory(category)
            AppEventBus.afterDataChange(appContext)
        }
    }

    fun setMaintenanceInterval(categoryId: Long, intervalKm: Int, intervalMonths: Int) {
        viewModelScope.launch {
            repository.setMaintenanceInterval(categoryId, intervalKm, intervalMonths)
            AppEventBus.afterDataChange(appContext)
        }
    }

    fun resetMaintenanceInterval(categoryId: Long) {
        viewModelScope.launch {
            repository.resetMaintenanceInterval(categoryId)
            AppEventBus.afterDataChange(appContext)
        }
    }

}
