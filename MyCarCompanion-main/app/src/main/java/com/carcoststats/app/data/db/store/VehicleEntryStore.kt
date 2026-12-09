package com.carcoststats.app.data.db.store

import android.content.SharedPreferences
import com.carcoststats.app.data.db.CarCostDataState
import com.carcoststats.app.data.db.CarCostDatabaseHelper
import com.carcoststats.app.data.db.ExpenseMigration
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.data.model.DEFAULT_CURRENCY
import com.carcoststats.app.data.model.DisplayUnits
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.PREF_CURRENCY
import com.carcoststats.app.data.model.ReminderItem
import com.carcoststats.app.data.trips.TripItemType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class VehicleEntryStore(
    private val dbHelper: CarCostDatabaseHelper,
    private val prefs: SharedPreferences?
) {
    fun applyGlobalCurrency(vehicles: List<CarProfile>): List<CarProfile> {
        val stored = prefs?.getString(PREF_CURRENCY, null)?.takeIf { it.isNotBlank() }
        val symbol = stored ?: (vehicles.firstOrNull { !it.isArchived } ?: vehicles.firstOrNull())
            ?.currencySymbol?.takeIf { it.isNotBlank() }
            ?.also { prefs?.edit()?.putString(PREF_CURRENCY, it)?.apply() }
            ?: DisplayUnits.currency
        if (DisplayUnits.currency != symbol) DisplayUnits.currency = symbol
        return vehicles.map { if (it.currencySymbol == symbol) it else it.copy(currencySymbol = symbol) }
    }

    fun setCurrencySymbol(symbol: String) {
        val clean = symbol.trim().ifBlank { DEFAULT_CURRENCY }
        prefs?.edit()?.putString(PREF_CURRENCY, clean)?.apply()
        DisplayUnits.currency = clean
    }

    suspend fun setVehicleArchived(vehicleId: Long, archived: Boolean, activeVehicleId: Long): Long? =
        withContext(Dispatchers.IO) {
            val all = dbHelper.getAllVehicles()
            if (archived && all.count { !it.isArchived && it.id != vehicleId } == 0) {
                return@withContext null
            }
            dbHelper.setVehicleArchived(vehicleId, archived)
            if (archived && activeVehicleId == vehicleId) {
                all.firstOrNull { !it.isArchived && it.id != vehicleId }?.id
            } else {
                activeVehicleId
            }
        }

    suspend fun addVehicle(profile: CarProfile): Long =
        withContext(Dispatchers.IO) { dbHelper.insertNewVehicle(profile.copy(currencySymbol = DisplayUnits.currency)) }

    suspend fun saveCarProfile(profile: CarProfile, vehicleId: Long) {
        withContext(Dispatchers.IO) { dbHelper.saveCarProfile(profile.copy(id = vehicleId, currencySymbol = DisplayUnits.currency)) }
    }

    suspend fun addFuelLog(log: FuelLog, vehicleId: Long, tripId: Long) {
        withContext(Dispatchers.IO) {
            val row = log.copy(vehicleId = vehicleId)
            if (tripId > 0L) {
                dbHelper.runInTransaction {
                    val id = dbHelper.insertFuelLog(row)
                    dbHelper.linkTripItem(tripId, TripItemType.FUEL, id)
                }
            } else {
                dbHelper.insertFuelLog(row)
            }
        }
    }

    suspend fun updateFuelLog(log: FuelLog, vehicleId: Long) {
        withContext(Dispatchers.IO) { dbHelper.updateFuelLog(log.copy(vehicleId = vehicleId)) }
    }

    suspend fun deleteFuelLog(id: Long) {
        withContext(Dispatchers.IO) { dbHelper.deleteFuelLog(id) }
    }

    suspend fun addExpenseLog(
        log: ExpenseLog,
        vehicleId: Long,
        activeProfile: CarProfile,
        tripId: Long,
        insuranceEndDate: String
    ) {
        withContext(Dispatchers.IO) {
            val row = ExpenseMigration.migrateLog(log.copy(vehicleId = vehicleId))
            dbHelper.runInTransaction {
                val id = dbHelper.insertExpenseLog(row)
                if (tripId > 0L) dbHelper.linkTripItem(tripId, TripItemType.EXPENSE, id)
                if (row.category == ExpenseCategory.INSURANCE && insuranceEndDate.isNotBlank()) {
                    dbHelper.saveCarProfile(activeProfile.withInsuranceExpense(row, insuranceEndDate))
                }
            }
        }
    }

    suspend fun updateExpenseLog(
        log: ExpenseLog,
        vehicleId: Long,
        state: CarCostDataState,
        insuranceEndDate: String
    ) {
        withContext(Dispatchers.IO) {
            val row = ExpenseMigration.migrateLog(log.copy(vehicleId = vehicleId))
            dbHelper.runInTransaction {
                dbHelper.updateExpenseLog(row)
                val newestInsuranceId = state.expenseLogs
                    .filter { it.category == ExpenseCategory.INSURANCE }
                    .maxWithOrNull(compareBy<ExpenseLog>({ it.date }, { it.id }))
                    ?.id
                if (row.category == ExpenseCategory.INSURANCE && insuranceEndDate.isNotBlank() && row.id == newestInsuranceId) {
                    dbHelper.saveCarProfile(state.carProfile.withInsuranceExpense(row, insuranceEndDate))
                }
            }
        }
    }

    suspend fun deleteExpenseLog(id: Long) {
        withContext(Dispatchers.IO) { dbHelper.deleteExpenseLog(id) }
    }

    suspend fun addReminder(item: ReminderItem, vehicleId: Long) {
        withContext(Dispatchers.IO) { dbHelper.insertReminder(item.copy(vehicleId = vehicleId)) }
    }

    suspend fun updateReminder(item: ReminderItem, vehicleId: Long) {
        withContext(Dispatchers.IO) { dbHelper.updateReminder(item.copy(vehicleId = vehicleId)) }
    }

    suspend fun deleteReminder(id: Long) {
        withContext(Dispatchers.IO) { dbHelper.deleteReminder(id) }
    }
}
