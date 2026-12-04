package com.carcoststats.app.data.db

/**
 * SQL for the tables added in database version 6. Every statement is idempotent
 * (IF NOT EXISTS / INSERT OR IGNORE), so it is safe to run on a fresh install (onCreate) and when
 * upgrading any older database (onUpgrade) without touching existing tables or rows.
 * Kept free of Android classes so the migration can be unit-tested against a real SQLite engine.
 */
object Schema {
    const val VERSION = 15

    const val TABLE_MAINT_CATEGORY = "maintenance_category"
    const val TABLE_MAINT_INTERVAL = "maintenance_interval"
    const val TABLE_MAINT_RECORD = "maintenance_record"
    const val TABLE_TRIP = "trip"
    const val TABLE_TRIP_LINK = "trip_link"
    const val TABLE_DOCUMENT = "vehicle_document"
    const val TABLE_DEPRECIATION = "depreciation_settings"

    data class BuiltInCategory(val key: String, val name: String, val intervalKm: Int, val intervalMonths: Int)

    /** Generic starting intervals; users can override them per vehicle. */
    val BUILT_IN_CATEGORIES = listOf(
        BuiltInCategory("OIL_CHANGE", "Oil change", 10000, 12),
        BuiltInCategory("GENERAL_SERVICE", "Periodic service", 10000, 12),
        BuiltInCategory("TYRE_ROTATION", "Tyre rotation", 8000, 6),
        BuiltInCategory("TYRE_REPLACEMENT", "Tyre replacement", 40000, 48),
        BuiltInCategory("BATTERY", "Battery replacement", 0, 36),
        BuiltInCategory("BRAKE", "Brake pads / fluid", 30000, 24),
        BuiltInCategory("AIR_FILTER", "Air filter", 15000, 12),
        BuiltInCategory("COOLANT", "Coolant", 40000, 24)
    )

    fun v6Statements(): List<String> {
        val ddl = listOf(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_MAINT_CATEGORY (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                key TEXT NOT NULL DEFAULT '',
                name TEXT NOT NULL,
                default_interval_km INTEGER NOT NULL DEFAULT 0,
                default_interval_months INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
            "CREATE UNIQUE INDEX IF NOT EXISTS idx_maint_category_key ON $TABLE_MAINT_CATEGORY(key) WHERE key <> ''",
            """
            CREATE TABLE IF NOT EXISTS $TABLE_MAINT_INTERVAL (
                vehicle_id INTEGER NOT NULL,
                category_id INTEGER NOT NULL,
                interval_km INTEGER NOT NULL DEFAULT 0,
                interval_months INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY (vehicle_id, category_id)
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS $TABLE_MAINT_RECORD (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                vehicle_id INTEGER NOT NULL,
                category_id INTEGER NOT NULL,
                date TEXT NOT NULL,
                odometer_km INTEGER NOT NULL DEFAULT 0,
                notes TEXT NOT NULL DEFAULT '',
                expense_id INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
            "CREATE INDEX IF NOT EXISTS idx_maint_record_vehicle ON $TABLE_MAINT_RECORD(vehicle_id)",
            """
            CREATE TABLE IF NOT EXISTS $TABLE_TRIP (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                vehicle_id INTEGER NOT NULL,
                name TEXT NOT NULL,
                start_date TEXT NOT NULL,
                end_date TEXT NOT NULL DEFAULT '',
                start_odometer_km INTEGER NOT NULL DEFAULT 0,
                end_odometer_km INTEGER NOT NULL DEFAULT 0,
                notes TEXT NOT NULL DEFAULT '',
                carpool_income REAL NOT NULL DEFAULT 0,
                carpool_riders INTEGER NOT NULL DEFAULT 0,
                from_place TEXT NOT NULL DEFAULT '',
                to_place TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent(),
            // An entry can belong to only one trip: the primary key is the entry itself.
            """
            CREATE TABLE IF NOT EXISTS $TABLE_TRIP_LINK (
                item_type TEXT NOT NULL,
                item_id INTEGER NOT NULL,
                trip_id INTEGER NOT NULL,
                PRIMARY KEY (item_type, item_id)
            )
            """.trimIndent(),
            "CREATE INDEX IF NOT EXISTS idx_trip_link_trip ON $TABLE_TRIP_LINK(trip_id)",
            "CREATE INDEX IF NOT EXISTS idx_trip_vehicle ON $TABLE_TRIP(vehicle_id)",
            // vehicle_id 0 = not tied to one vehicle (e.g. a driving licence)
            """
            CREATE TABLE IF NOT EXISTS $TABLE_DOCUMENT (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                vehicle_id INTEGER NOT NULL DEFAULT 0,
                type TEXT NOT NULL,
                title TEXT NOT NULL,
                doc_number TEXT NOT NULL DEFAULT '',
                issue_date TEXT NOT NULL DEFAULT '',
                expiry_date TEXT NOT NULL DEFAULT '',
                remind_days INTEGER NOT NULL DEFAULT 30,
                notes TEXT NOT NULL DEFAULT '',
                file_path TEXT NOT NULL DEFAULT '',
                file_name TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent(),
            "CREATE INDEX IF NOT EXISTS idx_document_vehicle ON $TABLE_DOCUMENT(vehicle_id)",
            // One row per vehicle; no row means "use the default assumptions"
            """
            CREATE TABLE IF NOT EXISTS $TABLE_DEPRECIATION (
                vehicle_id INTEGER PRIMARY KEY,
                method TEXT NOT NULL DEFAULT 'DECLINING_BALANCE',
                first_year_percent REAL NOT NULL DEFAULT 15,
                annual_percent REAL NOT NULL DEFAULT 10,
                floor_percent REAL NOT NULL DEFAULT 10,
                resale_haircut_percent REAL NOT NULL DEFAULT 10,
                expected_km_per_year INTEGER NOT NULL DEFAULT 12000,
                extra_km_penalty_percent REAL NOT NULL DEFAULT 0,
                profile TEXT NOT NULL DEFAULT 'STANDARD_15_YEAR',
                annual_rates_json TEXT NOT NULL DEFAULT '',
                post_y15_rate REAL NOT NULL DEFAULT 2,
                min_residual_value REAL NOT NULL DEFAULT 0,
                max_dep_percent REAL NOT NULL DEFAULT 100,
                annual_cap_percent REAL NOT NULL DEFAULT 90,
                start_date_override TEXT NOT NULL DEFAULT '',
                frequency TEXT NOT NULL DEFAULT 'DAILY',
                partial_year TEXT NOT NULL DEFAULT 'PRORATED_EXACT',
                has_override INTEGER NOT NULL DEFAULT 0,
                conservative_haircut REAL NOT NULL DEFAULT 15,
                average_haircut REAL NOT NULL DEFAULT 10,
                optimistic_haircut REAL NOT NULL DEFAULT 5,
                conservative_adjust REAL NOT NULL DEFAULT -5,
                average_adjust REAL NOT NULL DEFAULT 0,
                optimistic_adjust REAL NOT NULL DEFAULT 5
            )
            """.trimIndent()
        )
        val seeds = BUILT_IN_CATEGORIES.map {
            "INSERT OR IGNORE INTO $TABLE_MAINT_CATEGORY (key, name, default_interval_km, default_interval_months) " +
                "VALUES ('${it.key}', '${it.name}', ${it.intervalKm}, ${it.intervalMonths})"
        }
        return ddl + seeds
    }
}
