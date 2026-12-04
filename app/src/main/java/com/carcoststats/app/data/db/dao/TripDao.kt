package com.carcoststats.app.data.db.dao

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.carcoststats.app.data.db.Schema
import com.carcoststats.app.data.trips.Trip
import com.carcoststats.app.data.trips.TripItemType
import com.carcoststats.app.data.trips.TripLink

internal class TripDao(private val dbProvider: SQLiteOpenHelper) {
    fun getTrips(vehicleId: Long): List<Trip> {
        val list = mutableListOf<Trip>()
        dbProvider.readableDatabase.rawQuery(
            "SELECT * FROM ${Schema.TABLE_TRIP} WHERE vehicle_id = ? ORDER BY start_date DESC, id DESC",
            arrayOf(vehicleId.toString())
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    Trip(
                        id = c.lng("id"),
                        vehicleId = c.lng("vehicle_id"),
                        name = c.str("name"),
                        startDate = c.str("start_date"),
                        endDate = c.str("end_date"),
                        startOdometerKm = c.int("start_odometer_km"),
                        endOdometerKm = c.int("end_odometer_km"),
                        notes = c.str("notes"),
                        carpoolIncome = c.dbl("carpool_income"),
                        carpoolRiders = c.int("carpool_riders"),
                        fromPlace = c.str("from_place"),
                        toPlace = c.str("to_place")
                    )
                )
            }
        }
        return list
    }

    private fun tripValues(t: Trip) = ContentValues().apply {
        put("vehicle_id", t.vehicleId)
        put("name", t.name)
        put("start_date", t.startDate)
        put("end_date", t.endDate)
        put("start_odometer_km", t.startOdometerKm)
        put("end_odometer_km", t.endOdometerKm)
        put("notes", t.notes)
        put("carpool_income", t.carpoolIncome)
        put("carpool_riders", t.carpoolRiders)
        put("from_place", t.fromPlace)
        put("to_place", t.toPlace)
    }

    fun insertTrip(t: Trip): Long = dbProvider.writableDatabase.insert(Schema.TABLE_TRIP, null, tripValues(t))

    fun updateTrip(t: Trip) {
        dbProvider.writableDatabase.update(Schema.TABLE_TRIP, tripValues(t), "id = ?", arrayOf(t.id.toString()))
    }

    fun deleteTrip(id: Long) {
        dbProvider.writableDatabase.delete(Schema.TABLE_TRIP_LINK, "trip_id = ?", arrayOf(id.toString()))
        dbProvider.writableDatabase.delete(Schema.TABLE_TRIP, "id = ?", arrayOf(id.toString()))
    }

    fun getTripLinks(vehicleId: Long): List<TripLink> {
        val list = mutableListOf<TripLink>()
        dbProvider.readableDatabase.rawQuery(
            "SELECT l.item_type, l.item_id, l.trip_id FROM ${Schema.TABLE_TRIP_LINK} l " +
                "JOIN ${Schema.TABLE_TRIP} t ON t.id = l.trip_id WHERE t.vehicle_id = ?",
            arrayOf(vehicleId.toString())
        ).use { c ->
            while (c.moveToNext()) {
                val type = runCatching { TripItemType.valueOf(c.getString(0)) }.getOrNull() ?: continue
                list.add(TripLink(tripId = c.getLong(2), type = type, itemId = c.getLong(1)))
            }
        }
        return list
    }

    fun linkTripItem(tripId: Long, type: TripItemType, itemId: Long) {
        val cv = ContentValues().apply {
            put("item_type", type.name)
            put("item_id", itemId)
            put("trip_id", tripId)
        }
        dbProvider.writableDatabase.replace(Schema.TABLE_TRIP_LINK, null, cv)
    }

    fun linkTripItemIfFree(tripId: Long, type: TripItemType, itemId: Long) {
        val cv = ContentValues().apply {
            put("item_type", type.name)
            put("item_id", itemId)
            put("trip_id", tripId)
        }
        dbProvider.writableDatabase.insertWithOnConflict(Schema.TABLE_TRIP_LINK, null, cv, SQLiteDatabase.CONFLICT_IGNORE)
    }

    fun unlinkTripItem(type: TripItemType, itemId: Long) {
        dbProvider.writableDatabase.delete(
            Schema.TABLE_TRIP_LINK, "item_type = ? AND item_id = ?", arrayOf(type.name, itemId.toString())
        )
    }
}
