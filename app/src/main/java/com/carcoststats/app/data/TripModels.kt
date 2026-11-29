package com.carcoststats.app.data

data class Trip(
    val id: Long = 0L,
    val vehicleId: Long = 1L,
    val name: String,
    val startDate: String,
    /** Blank while the trip is still ongoing. */
    val endDate: String = "",
    val startOdometerKm: Int = 0,
    val endOdometerKm: Int = 0,
    val notes: String = ""
)

enum class TripItemType { FUEL, EXPENSE }

/** Links an existing fuel or expense entry to a trip. An entry belongs to at most one trip. */
data class TripLink(val tripId: Long, val type: TripItemType, val itemId: Long)
