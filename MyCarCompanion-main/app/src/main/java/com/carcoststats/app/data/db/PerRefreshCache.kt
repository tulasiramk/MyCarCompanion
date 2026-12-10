package com.carcoststats.app.data.db

/**
 * Remembers one value per vehicle for the length of a single refresh. The multi-vehicle summaries, the
 * all-vehicles totals and the switcher metadata all need every vehicle's logs, so without this each
 * other vehicle's fuel and expense rows were read from SQLite up to three times per save.
 * Not thread-safe: create one per refresh and use it on that refresh's thread only.
 */
internal class PerRefreshCache<T>(private val load: (Long) -> T) {
    private val values = HashMap<Long, T>()

    /** Number of times [load] actually ran; lets tests prove that repeated reads hit the cache. */
    var loads: Int = 0
        private set

    /** Provide a value that was already read, so it is never loaded again. */
    fun seed(vehicleId: Long, value: T): PerRefreshCache<T> {
        values[vehicleId] = value
        return this
    }

    operator fun invoke(vehicleId: Long): T = values.getOrPut(vehicleId) {
        loads++
        load(vehicleId)
    }
}
