package com.carcoststats.app.ui.fuel

import com.carcoststats.app.R
import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.carcoststats.app.data.backup.BackupManager
import com.carcoststats.app.data.db.CarCostRepository
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.FuelSortOrder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.carcoststats.app.data.receipts.ReceiptStore
import com.carcoststats.app.ui.common.AppEventBus
import com.carcoststats.app.ui.common.UndoEvent
import kotlinx.coroutines.launch

class FuelViewModel(
    application: Application,
    private val repository: CarCostRepository
) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val prefs = application.getSharedPreferences(BackupManager.PREFS, Context.MODE_PRIVATE)

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _range = MutableStateFlow(DateRange.ALL)
    val range: StateFlow<DateRange> = _range.asStateFlow()

    private val _sortOrder = MutableStateFlow(FuelSortOrder.NEWEST)
    val sortOrder: StateFlow<FuelSortOrder> = _sortOrder.asStateFlow()

    private val _searchExpanded = MutableStateFlow(false)
    val searchExpanded: StateFlow<Boolean> = _searchExpanded.asStateFlow()

    private val _filtersExpanded = MutableStateFlow(false)
    val filtersExpanded: StateFlow<Boolean> = _filtersExpanded.asStateFlow()

    fun setQuery(value: String) { _query.value = value }
    fun setRange(value: DateRange) { _range.value = value }
    fun setSortOrder(value: FuelSortOrder) { _sortOrder.value = value }
    fun toggleSearch() { _searchExpanded.value = !_searchExpanded.value }
    fun toggleFilters() { _filtersExpanded.value = !_filtersExpanded.value }

    private fun resolveTripId(requested: Long): Long = when {
        requested < 0L -> 0L
        requested > 0L -> requested
        else -> {
            val id = prefs.getLong("auto_trip_id", 0L)
            if (id > 0L && repository.state.value.trips.any { it.id == id }) id else 0L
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
        receiptUri: String = "",
        /** -1 = use the automatic trip (if any), 0 = no trip, otherwise file it under that trip. */
        tripId: Long = -1L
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
                ),
                resolveTripId(tripId)
            )
            AppEventBus.afterDataChange(appContext)
        }
    }

    fun addFuelEntry(log: FuelLog, tripId: Long = -1L) {
        viewModelScope.launch {
            repository.addFuelLog(log, resolveTripId(tripId))
            AppEventBus.afterDataChange(appContext)
        }
    }

    fun updateFuelLog(log: FuelLog) {
        viewModelScope.launch {
            repository.updateFuelLog(log)
            AppEventBus.afterDataChange(appContext)
        }
    }

    fun importPastedFuelLogs(logs: List<FuelLog>, onDone: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val count = repository.importFuelLogs(logs)
            AppEventBus.afterDataChange(appContext)
            onDone(count)
        }
    }

    fun deleteFuelLog(id: Long) {
        val removed = repository.state.value.fuelLogs.firstOrNull { it.log.id == id }?.log
        viewModelScope.launch {
            repository.deleteFuelLog(id)
            AppEventBus.afterDataChange(appContext)
            if (removed != null) {
                AppEventBus.emitUndo(
                    UndoEvent(if (removed.isKwh) R.string.undo_charge_deleted else R.string.undo_fuel_deleted) {
                        repository.addFuelLog(removed)
                        AppEventBus.afterDataChange(appContext)
                    }
                )
            }
        }
    }

}
