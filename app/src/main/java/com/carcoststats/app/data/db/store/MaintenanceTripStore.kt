package com.carcoststats.app.data.db.store

import com.carcoststats.app.data.db.CarCostDatabaseHelper
import com.carcoststats.app.data.documents.VehicleDocument
import com.carcoststats.app.data.maintenance.MaintenanceCategory
import com.carcoststats.app.data.maintenance.MaintenanceInterval
import com.carcoststats.app.data.maintenance.MaintenanceRecord
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.trips.Trip
import com.carcoststats.app.data.trips.TripItemType
import com.carcoststats.app.domain.depreciation.DepreciationAssumptions
import com.carcoststats.app.domain.maintenance.maintenanceExpenseCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class MaintenanceTripStore(private val dbHelper: CarCostDatabaseHelper) {
    private fun linkedExpenseFor(record: MaintenanceRecord, cat: MaintenanceCategory?, cost: Double): ExpenseLog =
        ExpenseLog(
            vehicleId = record.vehicleId,
            date = record.date,
            odometerKm = record.odometerKm,
            category = maintenanceExpenseCategory(cat?.key.orEmpty()),
            title = cat?.name ?: "Service",
            cost = cost,
            notes = record.notes
        )

    suspend fun addMaintenanceRecord(
        record: MaintenanceRecord,
        vehicleId: Long,
        categories: List<MaintenanceCategory>,
        cost: Double
    ) {
        val cat = categories.firstOrNull { it.id == record.categoryId }
        val r = record.copy(vehicleId = vehicleId)
        withContext(Dispatchers.IO) {
            dbHelper.runInTransaction {
                val expenseId = if (cost > 0) dbHelper.insertExpenseLog(linkedExpenseFor(r, cat, cost)) else 0L
                dbHelper.insertMaintenanceRecord(r.copy(expenseId = expenseId))
            }
        }
    }

    suspend fun updateMaintenanceRecord(
        record: MaintenanceRecord,
        categories: List<MaintenanceCategory>,
        cost: Double
    ) {
        val cat = categories.firstOrNull { it.id == record.categoryId }
        withContext(Dispatchers.IO) {
            dbHelper.runInTransaction {
                val existingExpense = if (record.expenseId > 0) dbHelper.getExpenseLogById(record.expenseId) else null
                val expenseId = when {
                    cost > 0 && existingExpense != null -> {
                        dbHelper.updateExpenseLog(
                            existingExpense.copy(
                                date = record.date,
                                odometerKm = record.odometerKm,
                                category = maintenanceExpenseCategory(cat?.key.orEmpty()),
                                title = cat?.name ?: existingExpense.title,
                                cost = cost,
                                notes = record.notes
                            )
                        )
                        existingExpense.id
                    }
                    cost > 0 -> dbHelper.insertExpenseLog(linkedExpenseFor(record, cat, cost))
                    existingExpense != null -> {
                        dbHelper.deleteExpenseLog(existingExpense.id)
                        0L
                    }
                    else -> 0L
                }
                dbHelper.updateMaintenanceRecord(record.copy(expenseId = expenseId))
            }
        }
    }

    suspend fun deleteMaintenanceRecord(record: MaintenanceRecord) {
        withContext(Dispatchers.IO) {
            dbHelper.runInTransaction {
                if (record.expenseId > 0) dbHelper.deleteExpenseLog(record.expenseId)
                dbHelper.deleteMaintenanceRecord(record.id)
            }
        }
    }

    suspend fun addMaintenanceCategory(name: String, intervalKm: Int, intervalMonths: Int) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        withContext(Dispatchers.IO) {
            dbHelper.insertMaintenanceCategory(
                MaintenanceCategory(name = clean, defaultIntervalKm = intervalKm, defaultIntervalMonths = intervalMonths)
            )
        }
    }

    suspend fun updateMaintenanceCategory(category: MaintenanceCategory) {
        if (category.isBuiltIn) return
        withContext(Dispatchers.IO) { dbHelper.updateMaintenanceCategory(category) }
    }

    suspend fun deleteMaintenanceCategory(category: MaintenanceCategory): Boolean {
        if (category.isBuiltIn) return false
        return withContext(Dispatchers.IO) {
            if (dbHelper.countMaintenanceRecordsForCategory(category.id) > 0) return@withContext false
            dbHelper.deleteMaintenanceCategory(category.id)
            true
        }
    }

    suspend fun setMaintenanceInterval(vehicleId: Long, categoryId: Long, intervalKm: Int, intervalMonths: Int) {
        withContext(Dispatchers.IO) {
            dbHelper.setMaintenanceInterval(MaintenanceInterval(vehicleId, categoryId, intervalKm, intervalMonths))
        }
    }

    suspend fun resetMaintenanceInterval(vehicleId: Long, categoryId: Long) {
        withContext(Dispatchers.IO) { dbHelper.clearMaintenanceInterval(vehicleId, categoryId) }
    }

    suspend fun addTrip(trip: Trip, vehicleId: Long) {
        withContext(Dispatchers.IO) { dbHelper.insertTrip(trip.copy(vehicleId = vehicleId)) }
    }

    suspend fun updateTrip(trip: Trip, vehicleId: Long) {
        withContext(Dispatchers.IO) { dbHelper.updateTrip(trip.copy(vehicleId = vehicleId)) }
    }

    suspend fun deleteTrip(tripId: Long) {
        withContext(Dispatchers.IO) { dbHelper.deleteTrip(tripId) }
    }

    suspend fun addTripExpense(tripId: Long, expense: ExpenseLog, vehicleId: Long) {
        withContext(Dispatchers.IO) {
            dbHelper.runInTransaction {
                val id = dbHelper.insertExpenseLog(expense.copy(vehicleId = vehicleId))
                dbHelper.linkTripItem(tripId, TripItemType.EXPENSE, id)
            }
        }
    }

    suspend fun linkToTrip(tripId: Long, fuelIds: List<Long>, expenseIds: List<Long>) {
        withContext(Dispatchers.IO) {
            dbHelper.runInTransaction {
                fuelIds.forEach { dbHelper.linkTripItem(tripId, TripItemType.FUEL, it) }
                expenseIds.forEach { dbHelper.linkTripItem(tripId, TripItemType.EXPENSE, it) }
            }
        }
    }

    suspend fun unlinkFromTrip(type: TripItemType, itemId: Long) {
        withContext(Dispatchers.IO) { dbHelper.unlinkTripItem(type, itemId) }
    }

    suspend fun addDocument(doc: VehicleDocument) {
        withContext(Dispatchers.IO) { dbHelper.insertDocument(doc) }
    }

    suspend fun updateDocument(doc: VehicleDocument) {
        withContext(Dispatchers.IO) { dbHelper.updateDocument(doc) }
    }

    suspend fun deleteDocument(id: Long) {
        withContext(Dispatchers.IO) { dbHelper.deleteDocument(id) }
    }

    suspend fun saveDepreciation(vehicleId: Long, assumptions: DepreciationAssumptions) {
        withContext(Dispatchers.IO) { dbHelper.saveDepreciation(vehicleId, assumptions) }
    }

    suspend fun resetDepreciation(vehicleId: Long) {
        withContext(Dispatchers.IO) { dbHelper.deleteDepreciation(vehicleId) }
    }
}
