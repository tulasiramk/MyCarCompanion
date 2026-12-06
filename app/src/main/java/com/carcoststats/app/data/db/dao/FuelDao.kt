package com.carcoststats.app.data.db.dao

import android.content.ContentValues
import android.database.sqlite.SQLiteOpenHelper
import com.carcoststats.app.data.db.Schema
import com.carcoststats.app.data.model.FuelLog

internal class FuelDao(
    private val dbProvider: SQLiteOpenHelper,
    private val tableFuel: String
) {
    fun getFuelLogsForVehicle(vehicleId: Long): List<FuelLog> {
        val list = mutableListOf<FuelLog>()
        dbProvider.readableDatabase.rawQuery(
            "SELECT * FROM $tableFuel WHERE vehicle_id = ? ORDER BY odometer_km DESC, date DESC, id DESC",
            arrayOf(vehicleId.toString())
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    FuelLog(
                        id = c.lng("id"),
                        vehicleId = c.lng("vehicle_id"),
                        date = c.str("date"),
                        odometerKm = c.int("odometer_km"),
                        liters = c.dbl("liters"),
                        totalCost = c.dbl("total_cost"),
                        isFullTank = c.int("is_full_tank") == 1,
                        station = c.str("station"),
                        notes = c.str("notes"),
                        receiptUri = c.str("receipt_uri"),
                        isKwh = c.int("kwh_unit") == 1,
                        chargerType = c.str("charger_type"),
                        batteryStartPercent = c.optBatteryPct("battery_start"),
                        batteryEndPercent = c.optBatteryPct("battery_end"),
                        missedBefore = c.int("missed_before") == 1
                    )
                )
            }
        }
        return list
    }

    fun insertFuelLog(log: FuelLog): Long {
        val cv = ContentValues().apply {
            put("vehicle_id", log.vehicleId)
            put("date", log.date)
            put("odometer_km", log.odometerKm)
            put("liters", log.liters)
            put("total_cost", log.totalCost)
            put("is_full_tank", if (log.isFullTank) 1 else 0)
            put("station", log.station)
            put("notes", log.notes)
            put("receipt_uri", log.receiptUri)
            put("kwh_unit", if (log.isKwh) 1 else 0)
            put("charger_type", log.chargerType)
            put("battery_start", log.batteryStartPercent ?: -1)
            put("battery_end", log.batteryEndPercent ?: -1)
            put("missed_before", if (log.missedBefore) 1 else 0)
        }
        return dbProvider.writableDatabase.insert(tableFuel, null, cv)
    }

    fun updateFuelLog(log: FuelLog) {
        val cv = ContentValues().apply {
            put("date", log.date)
            put("odometer_km", log.odometerKm)
            put("liters", log.liters)
            put("total_cost", log.totalCost)
            put("is_full_tank", if (log.isFullTank) 1 else 0)
            put("station", log.station)
            put("notes", log.notes)
            put("receipt_uri", log.receiptUri)
            put("kwh_unit", if (log.isKwh) 1 else 0)
            put("charger_type", log.chargerType)
            put("battery_start", log.batteryStartPercent ?: -1)
            put("battery_end", log.batteryEndPercent ?: -1)
            put("missed_before", if (log.missedBefore) 1 else 0)
        }
        dbProvider.writableDatabase.update(tableFuel, cv, "id = ?", arrayOf(log.id.toString()))
    }

    fun deleteFuelLog(id: Long) {
        dbProvider.writableDatabase.delete(Schema.TABLE_TRIP_LINK, "item_type = 'FUEL' AND item_id = ?", arrayOf(id.toString()))
        dbProvider.writableDatabase.delete(tableFuel, "id = ?", arrayOf(id.toString()))
    }
}
