package com.carcoststats.app.data.maintenance

data class MaintenanceCategory(
    val id: Long = 0L,
    /** Stable key for built-in categories ("OIL_CHANGE"); empty for categories the user created. */
    val key: String = "",
    val name: String,
    val defaultIntervalKm: Int = 0,
    val defaultIntervalMonths: Int = 0
) {
    val isBuiltIn: Boolean get() = key.isNotEmpty()
}

/** Per-vehicle override of a category's interval (0 = no limit of that kind). */
data class MaintenanceInterval(
    val vehicleId: Long,
    val categoryId: Long,
    val intervalKm: Int,
    val intervalMonths: Int
)

/**
 * One piece of maintenance done. Its cost lives in the linked expense ([expenseId]) so there is a
 * single source of truth for money; 0 means no expense is linked.
 */
data class MaintenanceRecord(
    val id: Long = 0L,
    val vehicleId: Long = 1L,
    val categoryId: Long,
    val date: String,
    val odometerKm: Int = 0,
    val notes: String = "",
    val expenseId: Long = 0L
)
