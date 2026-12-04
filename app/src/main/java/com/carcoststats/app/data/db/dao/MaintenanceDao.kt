package com.carcoststats.app.data.db.dao

import android.content.ContentValues
import android.database.sqlite.SQLiteOpenHelper
import com.carcoststats.app.data.db.Schema
import com.carcoststats.app.data.maintenance.MaintenanceCategory
import com.carcoststats.app.data.maintenance.MaintenanceInterval
import com.carcoststats.app.data.maintenance.MaintenanceRecord

internal class MaintenanceDao(private val dbProvider: SQLiteOpenHelper) {
    fun getMaintenanceCategories(): List<MaintenanceCategory> {
        val list = mutableListOf<MaintenanceCategory>()
        dbProvider.readableDatabase.rawQuery(
            "SELECT * FROM ${Schema.TABLE_MAINT_CATEGORY} ORDER BY (key = '') ASC, id ASC", null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    MaintenanceCategory(
                        id = c.lng("id"),
                        key = c.str("key"),
                        name = c.str("name"),
                        defaultIntervalKm = c.int("default_interval_km"),
                        defaultIntervalMonths = c.int("default_interval_months")
                    )
                )
            }
        }
        return list
    }

    fun insertMaintenanceCategory(cat: MaintenanceCategory): Long {
        val cv = ContentValues().apply {
            put("key", cat.key)
            put("name", cat.name)
            put("default_interval_km", cat.defaultIntervalKm)
            put("default_interval_months", cat.defaultIntervalMonths)
        }
        return dbProvider.writableDatabase.insert(Schema.TABLE_MAINT_CATEGORY, null, cv)
    }

    fun updateMaintenanceCategory(cat: MaintenanceCategory) {
        val cv = ContentValues().apply {
            put("name", cat.name)
            put("default_interval_km", cat.defaultIntervalKm)
            put("default_interval_months", cat.defaultIntervalMonths)
        }
        dbProvider.writableDatabase.update(Schema.TABLE_MAINT_CATEGORY, cv, "id = ? AND key = ''", arrayOf(cat.id.toString()))
    }

    fun deleteMaintenanceCategory(id: Long) {
        dbProvider.writableDatabase.delete(Schema.TABLE_MAINT_INTERVAL, "category_id = ?", arrayOf(id.toString()))
        dbProvider.writableDatabase.delete(Schema.TABLE_MAINT_CATEGORY, "id = ? AND key = ''", arrayOf(id.toString()))
    }

    fun countMaintenanceRecordsForCategory(categoryId: Long): Int =
        dbProvider.readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM ${Schema.TABLE_MAINT_RECORD} WHERE category_id = ?", arrayOf(categoryId.toString())
        ).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }

    fun getMaintenanceIntervals(vehicleId: Long): List<MaintenanceInterval> {
        val list = mutableListOf<MaintenanceInterval>()
        dbProvider.readableDatabase.rawQuery(
            "SELECT * FROM ${Schema.TABLE_MAINT_INTERVAL} WHERE vehicle_id = ?", arrayOf(vehicleId.toString())
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    MaintenanceInterval(
                        vehicleId = c.lng("vehicle_id"),
                        categoryId = c.lng("category_id"),
                        intervalKm = c.int("interval_km"),
                        intervalMonths = c.int("interval_months")
                    )
                )
            }
        }
        return list
    }

    fun setMaintenanceInterval(i: MaintenanceInterval) {
        val cv = ContentValues().apply {
            put("vehicle_id", i.vehicleId)
            put("category_id", i.categoryId)
            put("interval_km", i.intervalKm)
            put("interval_months", i.intervalMonths)
        }
        dbProvider.writableDatabase.replace(Schema.TABLE_MAINT_INTERVAL, null, cv)
    }

    fun clearMaintenanceInterval(vehicleId: Long, categoryId: Long) {
        dbProvider.writableDatabase.delete(
            Schema.TABLE_MAINT_INTERVAL, "vehicle_id = ? AND category_id = ?",
            arrayOf(vehicleId.toString(), categoryId.toString())
        )
    }

    fun getMaintenanceRecords(vehicleId: Long): List<MaintenanceRecord> {
        val list = mutableListOf<MaintenanceRecord>()
        dbProvider.readableDatabase.rawQuery(
            "SELECT * FROM ${Schema.TABLE_MAINT_RECORD} WHERE vehicle_id = ? ORDER BY date DESC, odometer_km DESC, id DESC",
            arrayOf(vehicleId.toString())
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    MaintenanceRecord(
                        id = c.lng("id"),
                        vehicleId = c.lng("vehicle_id"),
                        categoryId = c.lng("category_id"),
                        date = c.str("date"),
                        odometerKm = c.int("odometer_km"),
                        notes = c.str("notes"),
                        expenseId = c.lng("expense_id")
                    )
                )
            }
        }
        return list
    }

    private fun maintenanceValues(r: MaintenanceRecord) = ContentValues().apply {
        put("vehicle_id", r.vehicleId)
        put("category_id", r.categoryId)
        put("date", r.date)
        put("odometer_km", r.odometerKm)
        put("notes", r.notes)
        put("expense_id", r.expenseId)
    }

    fun insertMaintenanceRecord(r: MaintenanceRecord): Long =
        dbProvider.writableDatabase.insert(Schema.TABLE_MAINT_RECORD, null, maintenanceValues(r))

    fun updateMaintenanceRecord(r: MaintenanceRecord) {
        dbProvider.writableDatabase.update(Schema.TABLE_MAINT_RECORD, maintenanceValues(r), "id = ?", arrayOf(r.id.toString()))
    }

    fun deleteMaintenanceRecord(id: Long) {
        dbProvider.writableDatabase.delete(Schema.TABLE_MAINT_RECORD, "id = ?", arrayOf(id.toString()))
    }
}
