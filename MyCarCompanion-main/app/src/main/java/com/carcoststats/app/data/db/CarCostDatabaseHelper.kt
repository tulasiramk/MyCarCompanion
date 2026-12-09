package com.carcoststats.app.data.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.carcoststats.app.data.documents.DocumentType
import com.carcoststats.app.data.documents.VehicleDocument
import com.carcoststats.app.data.maintenance.MaintenanceCategory
import com.carcoststats.app.data.maintenance.MaintenanceInterval
import com.carcoststats.app.data.maintenance.MaintenanceRecord
import com.carcoststats.app.data.db.dao.DepreciationDao
import com.carcoststats.app.data.db.dao.DocumentDao
import com.carcoststats.app.data.db.dao.ExpenseDao
import com.carcoststats.app.data.db.dao.FuelDao
import com.carcoststats.app.data.db.dao.MaintenanceDao
import com.carcoststats.app.data.db.dao.TripDao
import com.carcoststats.app.data.db.dao.VehicleDao
import com.carcoststats.app.data.db.dao.dbl
import com.carcoststats.app.data.db.dao.int
import com.carcoststats.app.data.db.dao.lng
import com.carcoststats.app.data.db.dao.str
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.FuelType
import com.carcoststats.app.data.model.InsuranceTermUnit
import com.carcoststats.app.data.model.ReminderItem
import com.carcoststats.app.data.model.ReminderType
import com.carcoststats.app.data.model.ValuationBasis
import com.carcoststats.app.data.trips.Trip
import com.carcoststats.app.data.trips.TripItemType
import com.carcoststats.app.data.trips.TripLink
import com.carcoststats.app.domain.depreciation.DepreciationAssumptions
import com.carcoststats.app.domain.depreciation.DepreciationFrequency
import com.carcoststats.app.domain.depreciation.DepreciationMethod
import com.carcoststats.app.domain.depreciation.DepreciationProfile
import com.carcoststats.app.domain.depreciation.PartialYearTreatment
import com.carcoststats.app.domain.depreciation.legacyHaircutsToAdjustments

class CarCostDatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_CAR (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                registration_number TEXT NOT NULL,
                purchase_date TEXT NOT NULL,
                ex_showroom_price REAL NOT NULL,
                registration_and_tax REAL NOT NULL,
                initial_insurance REAL NOT NULL,
                accessories_cost REAL NOT NULL,
                initial_odometer_km INTEGER NOT NULL,
                currency_symbol TEXT NOT NULL,
                down_payment REAL NOT NULL DEFAULT 0,
                loan_principal REAL NOT NULL DEFAULT 0,
                annual_interest_rate REAL NOT NULL DEFAULT 0,
                monthly_emi REAL NOT NULL DEFAULT 0,
                emi_months_total INTEGER NOT NULL DEFAULT 0,
                emi_months_paid INTEGER NOT NULL DEFAULT 0,
                emi_auto_track INTEGER NOT NULL DEFAULT 0,
                emi_first_date TEXT NOT NULL DEFAULT '',
                estimated_resale_value REAL NOT NULL DEFAULT 0,
                insurance_provider TEXT NOT NULL DEFAULT '',
                insurance_term_value INTEGER NOT NULL DEFAULT 1,
                insurance_term_unit TEXT NOT NULL DEFAULT 'YEARS',
                insurance_last_date TEXT NOT NULL DEFAULT '',
                insurance_next_due_date TEXT NOT NULL DEFAULT '',
                insurance_premium REAL NOT NULL DEFAULT 0,
                is_archived INTEGER NOT NULL DEFAULT 0,
                fuel_type TEXT NOT NULL DEFAULT 'PETROL',
                manufacturing_year INTEGER NOT NULL DEFAULT 0,
                manufacturing_month INTEGER NOT NULL DEFAULT 0,
                registration_date TEXT NOT NULL DEFAULT '',
                is_used_purchase INTEGER NOT NULL DEFAULT 0,
                previous_owners_count INTEGER NOT NULL DEFAULT 0,
                original_purchase_date TEXT NOT NULL DEFAULT '',
                original_purchase_price REAL NOT NULL DEFAULT 0,
                valuation_basis TEXT NOT NULL DEFAULT 'AUTO'
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TABLE_FUEL (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                vehicle_id INTEGER NOT NULL DEFAULT 1,
                date TEXT NOT NULL,
                odometer_km INTEGER NOT NULL,
                liters REAL NOT NULL,
                total_cost REAL NOT NULL,
                is_full_tank INTEGER NOT NULL,
                station TEXT NOT NULL,
                notes TEXT NOT NULL,
                receipt_uri TEXT NOT NULL DEFAULT '',
                kwh_unit INTEGER NOT NULL DEFAULT 0,
                charger_type TEXT NOT NULL DEFAULT '',
                battery_start INTEGER NOT NULL DEFAULT -1,
                battery_end INTEGER NOT NULL DEFAULT -1
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TABLE_EXPENSE (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                vehicle_id INTEGER NOT NULL DEFAULT 1,
                date TEXT NOT NULL,
                odometer_km INTEGER NOT NULL,
                category TEXT NOT NULL,
                title TEXT NOT NULL,
                cost REAL NOT NULL,
                vendor TEXT NOT NULL,
                notes TEXT NOT NULL,
                receipt_uri TEXT NOT NULL DEFAULT '',
                insurance_claim REAL NOT NULL DEFAULT 0,
                catalogue_item_id TEXT NOT NULL DEFAULT '',
                catalogue_main_category TEXT NOT NULL DEFAULT '',
                catalogue_subcategory TEXT NOT NULL DEFAULT '',
                accounting_class TEXT NOT NULL DEFAULT '',
                transaction_purpose TEXT NOT NULL DEFAULT '',
                bill_id TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TABLE_REMINDER (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                vehicle_id INTEGER NOT NULL DEFAULT 1,
                title TEXT NOT NULL,
                type TEXT NOT NULL,
                due_date TEXT NOT NULL,
                due_odometer_km INTEGER NOT NULL DEFAULT 0,
                notes TEXT NOT NULL DEFAULT '',
                repeat_every_km INTEGER NOT NULL DEFAULT 0,
                repeat_every_months INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        Schema.v6Statements().forEach { db.execSQL(it) }
    }

    private fun addColumnIfMissing(db: SQLiteDatabase, table: String, column: String, definition: String) {
        var tableExists = false
        db.rawQuery("PRAGMA table_info($table)", null).use { c ->
            while (c.moveToNext()) {
                tableExists = true
                if (c.str("name") == column) return
            }
        }
        if (!tableExists) return
        runCatching { db.execSQL("ALTER TABLE $table ADD COLUMN $column $definition") }
    }

    private fun columnNames(db: SQLiteDatabase, table: String): Set<String> {
        val names = mutableSetOf<String>()
        db.rawQuery("PRAGMA table_info($table)", null).use { c -> while (c.moveToNext()) names += c.str("name") }
        return names
    }

    /**
     * Old rows stored resale "haircuts" (a positive % taken off the value; 15 / 10 / 5 by default).
     * New rows store signed adjustments. Rows still on the old defaults take the new defaults
     * (-5 / 0 / +5); customised rows are converted by flipping the sign (a 12% haircut becomes -12%).
     */
    private fun convertLegacyScenarios(db: SQLiteDatabase) {
        runCatching {
            data class Row(val id: Long, val cons: Double, val avg: Double, val opt: Double)
            val rows = mutableListOf<Row>()
            db.rawQuery(
                "SELECT vehicle_id, resale_haircut_percent, conservative_haircut, average_haircut, optimistic_haircut " +
                    "FROM ${Schema.TABLE_DEPRECIATION}", null
            ).use { c ->
                while (c.moveToNext()) {
                    val (cons, avg, opt) = legacyHaircutsToAdjustments(
                        resaleHaircut = c.getDouble(1),
                        conservativeHaircut = c.getDouble(2),
                        averageHaircut = c.getDouble(3),
                        optimisticHaircut = c.getDouble(4)
                    )
                    rows += Row(c.getLong(0), cons, avg, opt)
                }
            }
            rows.forEach { r ->
                db.execSQL(
                    "UPDATE ${Schema.TABLE_DEPRECIATION} SET conservative_adjust = ?, average_adjust = ?, optimistic_adjust = ? WHERE vehicle_id = ?",
                    arrayOf<Any>(r.cons, r.avg, r.opt, r.id)
                )
            }
        }
    }

    private fun runSafely(db: SQLiteDatabase, statements: List<String>) {
        statements.forEach { sql -> runCatching { db.execSQL(sql) } }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = migrate(db, scanLegacyExpenses = true)

    /** A database written by a newer/other build of the app must never stop this one from opening. */
    override fun onDowngrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = migrate(db, scanLegacyExpenses = true)

    /** Self-heals databases left in an older or half-migrated shape (migrate() is idempotent). */
    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        // Self-heal once per process: every worker/receiver opens its own helper, and re-running the whole
        // column check (and the legacy expense scan) on each open is wasted work.
        if (!db.isReadOnly && !healedThisProcess.get()) {
            runCatching { migrate(db, scanLegacyExpenses = false) }
            healedThisProcess.set(true)
        }
    }

    private fun migrate(db: SQLiteDatabase, scanLegacyExpenses: Boolean) {
        addColumnIfMissing(db, TABLE_CAR, "down_payment", "REAL NOT NULL DEFAULT 0")
        addColumnIfMissing(db, TABLE_CAR, "loan_principal", "REAL NOT NULL DEFAULT 0")
        addColumnIfMissing(db, TABLE_CAR, "annual_interest_rate", "REAL NOT NULL DEFAULT 0")
        addColumnIfMissing(db, TABLE_CAR, "monthly_emi", "REAL NOT NULL DEFAULT 0")
        addColumnIfMissing(db, TABLE_CAR, "emi_months_total", "INTEGER NOT NULL DEFAULT 0")
        addColumnIfMissing(db, TABLE_CAR, "emi_months_paid", "INTEGER NOT NULL DEFAULT 0")
        // v15: auto-count EMIs from the first due date
        addColumnIfMissing(db, TABLE_CAR, "emi_auto_track", "INTEGER NOT NULL DEFAULT 0")
        addColumnIfMissing(db, TABLE_CAR, "emi_first_date", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, TABLE_CAR, "estimated_resale_value", "REAL NOT NULL DEFAULT 0")
        addColumnIfMissing(db, TABLE_CAR, "insurance_provider", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, TABLE_CAR, "insurance_term_value", "INTEGER NOT NULL DEFAULT 1")
        addColumnIfMissing(db, TABLE_CAR, "insurance_term_unit", "TEXT NOT NULL DEFAULT 'YEARS'")
        addColumnIfMissing(db, TABLE_CAR, "insurance_last_date", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, TABLE_CAR, "insurance_next_due_date", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, TABLE_CAR, "insurance_premium", "REAL NOT NULL DEFAULT 0")

        addColumnIfMissing(db, TABLE_CAR, "purchase_date", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, TABLE_CAR, "registration_number", "TEXT NOT NULL DEFAULT ''")
        // v16: manufacturer chosen by the user (drives the logo)
        addColumnIfMissing(db, TABLE_CAR, "make", "TEXT NOT NULL DEFAULT ''")
        // v17: EV / plug-in hybrid charging metadata on fuel_logs
        addColumnIfMissing(db, TABLE_FUEL, "kwh_unit", "INTEGER NOT NULL DEFAULT 0")
        addColumnIfMissing(db, TABLE_FUEL, "charger_type", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, TABLE_FUEL, "battery_start", "INTEGER NOT NULL DEFAULT -1")
        addColumnIfMissing(db, TABLE_FUEL, "battery_end", "INTEGER NOT NULL DEFAULT -1")
        addColumnIfMissing(db, TABLE_CAR, "currency_symbol", "TEXT NOT NULL DEFAULT '\u20B9'")
        addColumnIfMissing(db, TABLE_CAR, "initial_odometer_km", "INTEGER NOT NULL DEFAULT 0")
        addColumnIfMissing(db, TABLE_CAR, "ex_showroom_price", "REAL NOT NULL DEFAULT 0")
        addColumnIfMissing(db, TABLE_CAR, "registration_and_tax", "REAL NOT NULL DEFAULT 0")
        addColumnIfMissing(db, TABLE_CAR, "initial_insurance", "REAL NOT NULL DEFAULT 0")
        addColumnIfMissing(db, TABLE_CAR, "accessories_cost", "REAL NOT NULL DEFAULT 0")
        addColumnIfMissing(db, TABLE_CAR, "is_archived", "INTEGER NOT NULL DEFAULT 0")
        // v9: fuel type (petrol, diesel, CNG, hybrid, electric)
        addColumnIfMissing(db, TABLE_CAR, "fuel_type", "TEXT NOT NULL DEFAULT 'PETROL'")
        addColumnIfMissing(db, TABLE_CAR, "manufacturing_year", "INTEGER NOT NULL DEFAULT 0")
        addColumnIfMissing(db, TABLE_CAR, "manufacturing_month", "INTEGER NOT NULL DEFAULT 0")
        addColumnIfMissing(db, TABLE_CAR, "registration_date", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, TABLE_CAR, "is_used_purchase", "INTEGER NOT NULL DEFAULT 0")
        addColumnIfMissing(db, TABLE_CAR, "previous_owners_count", "INTEGER NOT NULL DEFAULT 0")
        addColumnIfMissing(db, TABLE_CAR, "original_purchase_date", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, TABLE_CAR, "original_purchase_price", "REAL NOT NULL DEFAULT 0")
        addColumnIfMissing(db, TABLE_CAR, "valuation_basis", "TEXT NOT NULL DEFAULT 'AUTO'")

        addColumnIfMissing(db, Schema.TABLE_DEPRECIATION, "profile", "TEXT NOT NULL DEFAULT 'STANDARD_15_YEAR'")
        addColumnIfMissing(db, Schema.TABLE_DEPRECIATION, "annual_rates_json", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, Schema.TABLE_DEPRECIATION, "post_y15_rate", "REAL NOT NULL DEFAULT 2")
        addColumnIfMissing(db, Schema.TABLE_DEPRECIATION, "min_residual_value", "REAL NOT NULL DEFAULT 0")
        addColumnIfMissing(db, Schema.TABLE_DEPRECIATION, "max_dep_percent", "REAL NOT NULL DEFAULT 100")
        addColumnIfMissing(db, Schema.TABLE_DEPRECIATION, "annual_cap_percent", "REAL NOT NULL DEFAULT 90")
        addColumnIfMissing(db, Schema.TABLE_DEPRECIATION, "start_date_override", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, Schema.TABLE_DEPRECIATION, "frequency", "TEXT NOT NULL DEFAULT 'DAILY'")
        addColumnIfMissing(db, Schema.TABLE_DEPRECIATION, "partial_year", "TEXT NOT NULL DEFAULT 'PRORATED_EXACT'")
        addColumnIfMissing(db, Schema.TABLE_DEPRECIATION, "has_override", "INTEGER NOT NULL DEFAULT 0")
        addColumnIfMissing(db, Schema.TABLE_DEPRECIATION, "conservative_haircut", "REAL NOT NULL DEFAULT 15")
        addColumnIfMissing(db, Schema.TABLE_DEPRECIATION, "average_haircut", "REAL NOT NULL DEFAULT 10")
        addColumnIfMissing(db, Schema.TABLE_DEPRECIATION, "optimistic_haircut", "REAL NOT NULL DEFAULT 5")
        // v15: resale scenarios become signed adjustments (Conservative -5, Average 0, Optimistic +5).
        // The conversion runs once, when the new columns are first added to an existing table.
        val depColumns = columnNames(db, Schema.TABLE_DEPRECIATION)
        val convertScenarios = depColumns.isNotEmpty() && "conservative_adjust" !in depColumns
        addColumnIfMissing(db, Schema.TABLE_DEPRECIATION, "conservative_adjust", "REAL NOT NULL DEFAULT -5")
        addColumnIfMissing(db, Schema.TABLE_DEPRECIATION, "average_adjust", "REAL NOT NULL DEFAULT 0")
        addColumnIfMissing(db, Schema.TABLE_DEPRECIATION, "optimistic_adjust", "REAL NOT NULL DEFAULT 5")
        if (convertScenarios) convertLegacyScenarios(db)

        addColumnIfMissing(db, TABLE_FUEL, "station", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, TABLE_FUEL, "notes", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, TABLE_FUEL, "is_full_tank", "INTEGER NOT NULL DEFAULT 1")
        addColumnIfMissing(db, TABLE_FUEL, "missed_before", "INTEGER NOT NULL DEFAULT 0")
        addColumnIfMissing(db, TABLE_EXPENSE, "vendor", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, TABLE_EXPENSE, "notes", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, TABLE_EXPENSE, "title", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, TABLE_EXPENSE, "category", "TEXT NOT NULL DEFAULT 'OTHER'")
        // v7: part of a bill paid by the insurer (the cost column stays what the owner paid)
        addColumnIfMissing(db, TABLE_EXPENSE, "insurance_claim", "REAL NOT NULL DEFAULT 0")
        // v10: 3-level Smart Cost Catalogue classification
        addColumnIfMissing(db, TABLE_EXPENSE, "catalogue_item_id", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, TABLE_EXPENSE, "catalogue_main_category", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, TABLE_EXPENSE, "catalogue_subcategory", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, TABLE_EXPENSE, "accounting_class", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, TABLE_EXPENSE, "transaction_purpose", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, TABLE_EXPENSE, "bill_id", "TEXT NOT NULL DEFAULT ''")

        addColumnIfMissing(db, TABLE_FUEL, "vehicle_id", "INTEGER NOT NULL DEFAULT 1")
        addColumnIfMissing(db, TABLE_FUEL, "receipt_uri", "TEXT NOT NULL DEFAULT ''")

        addColumnIfMissing(db, TABLE_EXPENSE, "vehicle_id", "INTEGER NOT NULL DEFAULT 1")
        addColumnIfMissing(db, TABLE_EXPENSE, "receipt_uri", "TEXT NOT NULL DEFAULT ''")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_REMINDER (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                vehicle_id INTEGER NOT NULL DEFAULT 1,
                title TEXT NOT NULL,
                type TEXT NOT NULL,
                due_date TEXT NOT NULL,
                due_odometer_km INTEGER NOT NULL DEFAULT 0,
                notes TEXT NOT NULL DEFAULT '',
                repeat_every_km INTEGER NOT NULL DEFAULT 0,
                repeat_every_months INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        addColumnIfMissing(db, TABLE_REMINDER, "repeat_every_km", "INTEGER NOT NULL DEFAULT 0")
        addColumnIfMissing(db, TABLE_REMINDER, "repeat_every_months", "INTEGER NOT NULL DEFAULT 0")

        // v6: maintenance tables (purely additive; existing tables and rows are untouched).
        // Each statement is independent so one that cannot apply never blocks the rest; columns that an
        // earlier work-in-progress build may have left out are added, then the statements run again.
        runSafely(db, Schema.v6Statements())
        addColumnIfMissing(db, Schema.TABLE_MAINT_CATEGORY, "key", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, Schema.TABLE_MAINT_CATEGORY, "default_interval_km", "INTEGER NOT NULL DEFAULT 0")
        addColumnIfMissing(db, Schema.TABLE_MAINT_CATEGORY, "default_interval_months", "INTEGER NOT NULL DEFAULT 0")
        addColumnIfMissing(db, Schema.TABLE_MAINT_RECORD, "odometer_km", "INTEGER NOT NULL DEFAULT 0")
        addColumnIfMissing(db, Schema.TABLE_MAINT_RECORD, "notes", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, Schema.TABLE_MAINT_RECORD, "expense_id", "INTEGER NOT NULL DEFAULT 0")
        addColumnIfMissing(db, Schema.TABLE_TRIP, "end_date", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, Schema.TABLE_TRIP, "start_odometer_km", "INTEGER NOT NULL DEFAULT 0")
        addColumnIfMissing(db, Schema.TABLE_TRIP, "end_odometer_km", "INTEGER NOT NULL DEFAULT 0")
        addColumnIfMissing(db, Schema.TABLE_TRIP, "notes", "TEXT NOT NULL DEFAULT ''")
        // v9: optional carpool earnings on a trip
        addColumnIfMissing(db, Schema.TABLE_TRIP, "carpool_income", "REAL NOT NULL DEFAULT 0")
        addColumnIfMissing(db, Schema.TABLE_TRIP, "carpool_riders", "INTEGER NOT NULL DEFAULT 0")
        // v14: optional route (from / to) on a trip
        addColumnIfMissing(db, Schema.TABLE_TRIP, "from_place", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, Schema.TABLE_TRIP, "to_place", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, Schema.TABLE_DOCUMENT, "doc_number", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, Schema.TABLE_DOCUMENT, "issue_date", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, Schema.TABLE_DOCUMENT, "expiry_date", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, Schema.TABLE_DOCUMENT, "remind_days", "INTEGER NOT NULL DEFAULT 30")
        addColumnIfMissing(db, Schema.TABLE_DOCUMENT, "notes", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, Schema.TABLE_DOCUMENT, "file_path", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, Schema.TABLE_DOCUMENT, "file_name", "TEXT NOT NULL DEFAULT ''")
        runSafely(db, Schema.v6Statements())
        // Indexes for the hot per-vehicle queries (the v6 statements only index the newer tables).
        runSafely(db, listOf(
            "CREATE INDEX IF NOT EXISTS idx_fuel_vehicle_date ON $TABLE_FUEL(vehicle_id, date)",
            "CREATE INDEX IF NOT EXISTS idx_expense_vehicle_date ON $TABLE_EXPENSE(vehicle_id, date)",
            "CREATE INDEX IF NOT EXISTS idx_reminder_vehicle ON $TABLE_REMINDER(vehicle_id)"
        ))
        if (scanLegacyExpenses) runCatching { migrateLegacyExpenses(db) }
    }

    private fun migrateLegacyExpenses(db: SQLiteDatabase) {
        val updates = mutableListOf<ExpenseLog>()
        db.rawQuery("SELECT * FROM $TABLE_EXPENSE", null).use { c ->
            while (c.moveToNext()) {
                val cat = runCatching { ExpenseCategory.valueOf(c.str("category")) }.getOrDefault(ExpenseCategory.OTHER)
                val log = ExpenseLog(
                    id = c.lng("id"),
                    vehicleId = c.lng("vehicle_id"),
                    date = c.str("date"),
                    odometerKm = c.int("odometer_km"),
                    category = cat,
                    title = c.str("title"),
                    cost = c.dbl("cost"),
                    vendor = c.str("vendor"),
                    notes = c.str("notes"),
                    receiptUri = c.str("receipt_uri"),
                    insuranceClaim = c.dbl("insurance_claim"),
                    catalogueItemId = c.str("catalogue_item_id"),
                    catalogueMainCategory = c.str("catalogue_main_category"),
                    catalogueSubcategory = c.str("catalogue_subcategory"),
                    accountingClass = c.str("accounting_class"),
                    transactionPurpose = c.str("transaction_purpose")
                )
                if (ExpenseMigration.needsMigration(log)) {
                    updates += ExpenseMigration.migrateLog(log)
                }
            }
        }
        updates.forEach { u ->
            val cv = ContentValues().apply {
                put("catalogue_item_id", u.catalogueItemId)
                put("catalogue_main_category", u.catalogueMainCategory)
                put("catalogue_subcategory", u.catalogueSubcategory)
                put("accounting_class", u.accountingClass)
            }
            db.update(TABLE_EXPENSE, cv, "id = ?", arrayOf(u.id.toString()))
        }
    }

    fun runInTransaction(block: () -> Unit) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            block()
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }


    private val vehicleDao by lazy { VehicleDao(this, TABLE_CAR, TABLE_FUEL, TABLE_EXPENSE, TABLE_REMINDER) }
    private val fuelDao by lazy { FuelDao(this, TABLE_FUEL) }
    private val expenseDao by lazy { ExpenseDao(this, TABLE_EXPENSE, TABLE_REMINDER) }
    private val maintenanceDao by lazy { MaintenanceDao(this) }
    private val tripDao by lazy { TripDao(this) }
    private val documentDao by lazy { DocumentDao(this) }
    private val depreciationDao by lazy { DepreciationDao(this) }

    // ---------------- Vehicles ----------------
    fun wipeAll() = vehicleDao.wipeAll()
    fun getAllVehicles(): List<CarProfile> = vehicleDao.getAllVehicles()
    fun saveCarProfile(profile: CarProfile): Long = vehicleDao.saveCarProfile(profile)
    fun insertNewVehicle(profile: CarProfile): Long = vehicleDao.insertNewVehicle(profile)
    fun setVehicleArchived(vehicleId: Long, archived: Boolean) = vehicleDao.setVehicleArchived(vehicleId, archived)
    fun clearLogsForVehicle(vehicleId: Long) = vehicleDao.clearLogsForVehicle(vehicleId)

    // ---------------- Fuel / Charging ----------------
    fun getFuelLogsForVehicle(vehicleId: Long): List<FuelLog> = fuelDao.getFuelLogsForVehicle(vehicleId)
    fun insertFuelLog(log: FuelLog): Long = fuelDao.insertFuelLog(log)
    fun updateFuelLog(log: FuelLog) = fuelDao.updateFuelLog(log)
    fun deleteFuelLog(id: Long) = fuelDao.deleteFuelLog(id)

    // ---------------- Expenses & Reminders ----------------
    fun getExpenseLogsForVehicle(vehicleId: Long): List<ExpenseLog> = expenseDao.getExpenseLogsForVehicle(vehicleId)
    fun getExpenseLogById(id: Long): ExpenseLog? = expenseDao.getExpenseLogById(id)
    fun insertExpenseLog(log: ExpenseLog): Long = expenseDao.insertExpenseLog(log)
    fun updateExpenseLog(log: ExpenseLog) = expenseDao.updateExpenseLog(log)
    fun deleteExpenseLog(id: Long) = expenseDao.deleteExpenseLog(id)
    fun getRemindersForVehicle(vehicleId: Long): List<ReminderItem> = expenseDao.getRemindersForVehicle(vehicleId)
    fun insertReminder(item: ReminderItem): Long = expenseDao.insertReminder(item)
    fun updateReminder(item: ReminderItem) = expenseDao.updateReminder(item)
    fun deleteReminder(id: Long) = expenseDao.deleteReminder(id)

    // ---------------- Maintenance ----------------
    fun getMaintenanceCategories(): List<MaintenanceCategory> = maintenanceDao.getMaintenanceCategories()
    fun insertMaintenanceCategory(cat: MaintenanceCategory): Long = maintenanceDao.insertMaintenanceCategory(cat)
    fun updateMaintenanceCategory(cat: MaintenanceCategory) = maintenanceDao.updateMaintenanceCategory(cat)
    fun deleteMaintenanceCategory(id: Long) = maintenanceDao.deleteMaintenanceCategory(id)
    fun countMaintenanceRecordsForCategory(categoryId: Long): Int = maintenanceDao.countMaintenanceRecordsForCategory(categoryId)
    fun getMaintenanceIntervals(vehicleId: Long): List<MaintenanceInterval> = maintenanceDao.getMaintenanceIntervals(vehicleId)
    fun setMaintenanceInterval(i: MaintenanceInterval) = maintenanceDao.setMaintenanceInterval(i)
    fun clearMaintenanceInterval(vehicleId: Long, categoryId: Long) = maintenanceDao.clearMaintenanceInterval(vehicleId, categoryId)
    fun getMaintenanceRecords(vehicleId: Long): List<MaintenanceRecord> = maintenanceDao.getMaintenanceRecords(vehicleId)
    fun insertMaintenanceRecord(r: MaintenanceRecord): Long = maintenanceDao.insertMaintenanceRecord(r)
    fun updateMaintenanceRecord(r: MaintenanceRecord) = maintenanceDao.updateMaintenanceRecord(r)
    fun deleteMaintenanceRecord(id: Long) = maintenanceDao.deleteMaintenanceRecord(id)

    // ---------------- Trips ----------------
    fun getTrips(vehicleId: Long): List<Trip> = tripDao.getTrips(vehicleId)
    fun insertTrip(t: Trip): Long = tripDao.insertTrip(t)
    fun updateTrip(t: Trip) = tripDao.updateTrip(t)
    fun deleteTrip(id: Long) = tripDao.deleteTrip(id)
    fun getTripLinks(vehicleId: Long): List<TripLink> = tripDao.getTripLinks(vehicleId)
    fun linkTripItem(tripId: Long, type: TripItemType, itemId: Long) = tripDao.linkTripItem(tripId, type, itemId)
    fun linkTripItemIfFree(tripId: Long, type: TripItemType, itemId: Long) = tripDao.linkTripItemIfFree(tripId, type, itemId)
    fun unlinkTripItem(type: TripItemType, itemId: Long) = tripDao.unlinkTripItem(type, itemId)

    // ---------------- Document locker ----------------
    fun getDocuments(vehicleId: Long): List<VehicleDocument> = documentDao.getDocuments(vehicleId)
    fun getAllDocuments(): List<VehicleDocument> = documentDao.getAllDocuments()
    fun insertDocument(d: VehicleDocument): Long = documentDao.insertDocument(d)
    fun updateDocument(d: VehicleDocument) = documentDao.updateDocument(d)
    fun deleteDocument(id: Long) = documentDao.deleteDocument(id)

    // ---------------- Depreciation ----------------
    fun getDepreciation(vehicleId: Long): DepreciationAssumptions? = depreciationDao.getDepreciation(vehicleId)
    fun saveDepreciation(vehicleId: Long, a: DepreciationAssumptions) = depreciationDao.saveDepreciation(vehicleId, a)
    fun deleteDepreciation(vehicleId: Long) = depreciationDao.deleteDepreciation(vehicleId)

    companion object {
        private val healedThisProcess = java.util.concurrent.atomic.AtomicBoolean(false)
        private const val DATABASE_NAME = "car_cost_stats.db"
        private const val DATABASE_VERSION = Schema.VERSION
        private const val TABLE_CAR = "car_profile"
        private const val TABLE_FUEL = "fuel_logs"
        private const val TABLE_EXPENSE = "expense_logs"
        private const val TABLE_REMINDER = "reminders"
    }
}
