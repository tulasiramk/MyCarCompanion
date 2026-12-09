package com.carcoststats.app.ui.trips

import com.carcoststats.app.R
import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.carcoststats.app.data.backup.BackupManager
import com.carcoststats.app.data.db.CarCostRepository
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.trips.Trip
import com.carcoststats.app.data.trips.TripItemType
import com.carcoststats.app.ui.common.AppEventBus
import com.carcoststats.app.ui.common.UndoEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class TripsViewModel(
    application: Application,
    private val repository: CarCostRepository
) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val prefs = application.getSharedPreferences(BackupManager.PREFS, Context.MODE_PRIVATE)

    private val _autoTripId = MutableStateFlow(prefs.getLong("auto_trip_id", 0L))
    val autoTripId: StateFlow<Long> = _autoTripId.asStateFlow()

    fun setAutoTrip(tripId: Long) {
        _autoTripId.value = tripId
        prefs.edit().putLong("auto_trip_id", tripId).apply()
    }

    fun addTrip(trip: Trip) {
        viewModelScope.launch { repository.addTrip(trip); AppEventBus.afterDataChange(appContext) }
    }

    fun updateTrip(trip: Trip) {
        viewModelScope.launch { repository.updateTrip(trip); AppEventBus.afterDataChange(appContext) }
    }

    fun deleteTrip(tripId: Long) {
        val removed = repository.state.value.trips.firstOrNull { it.id == tripId }
        viewModelScope.launch {
            repository.deleteTrip(tripId)
            AppEventBus.afterDataChange(appContext)
            if (removed != null) {
                AppEventBus.emitUndo(
                    UndoEvent(R.string.undo_trip_deleted) {
                        repository.addTrip(removed.copy(id = 0L))
                        AppEventBus.afterDataChange(appContext)
                    }
                )
            }
        }
    }

    fun addTripExpense(tripId: Long, expense: ExpenseLog) {
        viewModelScope.launch { repository.addTripExpense(tripId, expense); AppEventBus.afterDataChange(appContext) }
    }

    fun linkToTrip(tripId: Long, fuelIds: List<Long>, expenseIds: List<Long>) {
        viewModelScope.launch { repository.linkToTrip(tripId, fuelIds, expenseIds); AppEventBus.afterDataChange(appContext) }
    }

    fun unlinkFromTrip(type: TripItemType, itemId: Long) {
        viewModelScope.launch { repository.unlinkFromTrip(type, itemId); AppEventBus.afterDataChange(appContext) }
    }

    // ---------------- Maintenance ----------------

}
