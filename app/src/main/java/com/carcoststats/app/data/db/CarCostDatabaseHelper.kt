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
                receipt_uri TEXT NOT NULL DEFAULT ''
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

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = migrate(db)

    /** A database written by a newer/other build of the app must never stop this one from opening. */
    override fun onDowngrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = migrate(db)

    /** Self-heals databases left in an older or half-migrated shape (migrate() is idempotent). */
    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        if (!db.isReadOnly) runCatching { migrate(db) }
    }

    private fun migrate(db: SQLiteDatabase) {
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
        runCatching { migrateLegacyExpenses(db) }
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

    fun wipeAll() {
        val db = writableDatabase
        db.delete(TABLE_FUEL, null, null)
        db.delete(TABLE_EXPENSE, null, null)
        db.delete(TABLE_REMINDER, null, null)
        db.delete(Schema.TABLE_MAINT_RECORD, null, null)
        db.delete(Schema.TABLE_TRIP_LINK, null, null)
        db.delete(Schema.TABLE_TRIP, null, null)
        db.delete(Schema.TABLE_DOCUMENT, null, null)
        db.delete(Schema.TABLE_DEPRECIATION, null, null)
        db.delete(Schema.TABLE_MAINT_INTERVAL, null, null)
        // Built-in categories stay; only the user's own categories go with a full replace
        db.delete(Schema.TABLE_MAINT_CATEGORY, "key = ''", null)
        db.delete(TABLE_CAR, null, null)
    }

    fun getAllVehicles(): List<CarProfile> {
        val list = mutableListOf<CarProfile>()
        readableDatabase.rawQuery("SELECT * FROM $TABLE_CAR ORDER BY id ASC", null).use { c ->
            while (c.moveToNext()) {
                val unitStr = c.str("insurance_term_unit")
                val unit = runCatching { InsuranceTermUnit.valueOf(unitStr) }.getOrDefault(InsuranceTermUnit.YEARS)
                list.add(
                    CarProfile(
                        id = c.lng("id"),
                        name = c.str("name"),
                        registrationNumber = c.str("registration_number"),
                        make = c.str("make"),
                        purchaseDate = c.str("purchase_date"),
                        exShowroomPrice = c.dbl("ex_showroom_price"),
                        registrationAndTax = c.dbl("registration_and_tax"),
                        initialInsurance = c.dbl("initial_insurance"),
                        accessoriesCost = c.dbl("accessories_cost"),
                        initialOdometerKm = c.int("initial_odometer_km"),
                        currencySymbol = c.str("currency_symbol"),
                        downPayment = c.dbl("down_payment"),
                        loanPrincipal = c.dbl("loan_principal"),
                        annualInterestRate = c.dbl("annual_interest_rate"),
                        monthlyEmi = c.dbl("monthly_emi"),
                        emiMonthsTotal = c.int("emi_months_total"),
                        emiMonthsPaid = c.int("emi_months_paid"),
                        emiAutoTrack = c.int("emi_auto_track") == 1,
                        emiFirstDate = c.str("emi_first_date"),
                        estimatedResaleValue = c.dbl("estimated_resale_value"),
                        insuranceProvider = c.str("insurance_provider"),
                        insuranceTermValue = c.int("insurance_term_value").coerceAtLeast(1),
                        insuranceTermUnit = unit,
                        insuranceLastDate = c.str("insurance_last_date"),
                        insuranceNextDueDate = c.str("insurance_next_due_date"),
                        insurancePremium = c.dbl("insurance_premium"),
                        isArchived = c.int("is_archived") == 1,
                        fuelType = runCatching { FuelType.valueOf(c.str("fuel_type")) }.getOrDefault(FuelType.PETROL),
                        manufacturingYear = c.int("manufacturing_year"),
                        manufacturingMonth = c.int("manufacturing_month"),
                        registrationDate = c.str("registration_date"),
                        isUsedPurchase = c.int("is_used_purchase") == 1,
                        previousOwnersCount = c.int("previous_owners_count"),
                        originalPurchaseDate = c.str("original_purchase_date"),
                        originalPurchasePrice = c.dbl("original_purchase_price"),
                        valuationBasis = runCatching { ValuationBasis.valueOf(c.str("valuation_basis")) }.getOrDefault(ValuationBasis.AUTO)
                    )
                )
            }
        }
        return list
    }

    fun saveCarProfile(profile: CarProfile): Long {
        val cv = ContentValues().apply {
            if (profile.id > 0) put("id", profile.id)
            put("name", profile.name)
            put("registration_number", profile.registrationNumber)
            put("make", profile.make)
            put("purchase_date", profile.purchaseDate)
            put("ex_showroom_price", profile.exShowroomPrice)
            put("registration_and_tax", profile.registrationAndTax)
            put("initial_insurance", profile.initialInsurance)
            put("accessories_cost", profile.accessoriesCost)
            put("initial_odometer_km", profile.initialOdometerKm)
            put("currency_symbol", profile.currencySymbol)
            put("down_payment", profile.downPayment)
            put("loan_principal", profile.loanPrincipal)
            put("annual_interest_rate", profile.annualInterestRate)
            put("monthly_emi", profile.monthlyEmi)
            put("emi_months_total", profile.emiMonthsTotal)
            put("emi_months_paid", profile.emiMonthsPaid)
            put("emi_auto_track", if (profile.emiAutoTrack) 1 else 0)
            put("emi_first_date", profile.emiFirstDate)
            put("estimated_resale_value", profile.estimatedResaleValue)
            put("insurance_provider", profile.insuranceProvider)
            put("insurance_term_value", profile.insuranceTermValue)
            put("insurance_term_unit", profile.insuranceTermUnit.name)
            put("insurance_last_date", profile.insuranceLastDate)
            put("insurance_next_due_date", profile.insuranceNextDueDate)
            put("insurance_premium", profile.insurancePremium)
            put("is_archived", if (profile.isArchived) 1 else 0)
            put("fuel_type", profile.fuelType.name)
            put("manufacturing_year", profile.manufacturingYear)
            put("manufacturing_month", profile.manufacturingMonth)
            put("registration_date", profile.registrationDate)
            put("is_used_purchase", if (profile.isUsedPurchase) 1 else 0)
            put("previous_owners_count", profile.previousOwnersCount)
            put("original_purchase_date", profile.originalPurchaseDate)
            put("original_purchase_price", profile.originalPurchasePrice)
            put("valuation_basis", profile.valuationBasis.name)
        }
        return writableDatabase.insertWithOnConflict(TABLE_CAR, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun insertNewVehicle(profile: CarProfile): Long {
        return saveCarProfile(profile.copy(id = 0L))
    }

    fun setVehicleArchived(vehicleId: Long, archived: Boolean) {
        val cv = ContentValues().apply { put("is_archived", if (archived) 1 else 0) }
        writableDatabase.update(TABLE_CAR, cv, "id = ?", arrayOf(vehicleId.toString()))
    }

    fun getFuelLogsForVehicle(vehicleId: Long): List<FuelLog> {
        val list = mutableListOf<FuelLog>()
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_FUEL WHERE vehicle_id = ? ORDER BY odometer_km DESC, date DESC, id DESC",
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
                        receiptUri = c.str("receipt_uri")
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
        }
        return writableDatabase.insert(TABLE_FUEL, null, cv)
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
        }
        writableDatabase.update(TABLE_FUEL, cv, "id = ?", arrayOf(log.id.toString()))
    }

    fun deleteFuelLog(id: Long) {
        writableDatabase.delete(Schema.TABLE_TRIP_LINK, "item_type = 'FUEL' AND item_id = ?", arrayOf(id.toString()))
        writableDatabase.delete(TABLE_FUEL, "id = ?", arrayOf(id.toString()))
    }

    fun getExpenseLogsForVehicle(vehicleId: Long): List<ExpenseLog> {
        val list = mutableListOf<ExpenseLog>()
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_EXPENSE WHERE vehicle_id = ? ORDER BY date DESC, odometer_km DESC, id DESC",
            arrayOf(vehicleId.toString())
        ).use { c ->
            while (c.moveToNext()) {
                val catName = c.str("category")
                val category = runCatching { ExpenseCategory.valueOf(catName) }.getOrDefault(ExpenseCategory.OTHER)
                list.add(
                    ExpenseLog(
                        id = c.lng("id"),
                        vehicleId = c.lng("vehicle_id"),
                        date = c.str("date"),
                        odometerKm = c.int("odometer_km"),
                        category = category,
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
                        transactionPurpose = c.str("transaction_purpose"),
                        billId = c.str("bill_id")
                    )
                )
            }
        }
        return list
    }

    fun insertExpenseLog(log: ExpenseLog): Long {
        val cv = ContentValues().apply {
            put("vehicle_id", log.vehicleId)
            put("date", log.date)
            put("odometer_km", log.odometerKm)
            put("category", log.category.name)
            put("title", log.title)
            put("cost", log.cost)
            put("vendor", log.vendor)
            put("notes", log.notes)
            put("receipt_uri", log.receiptUri)
            put("insurance_claim", log.insuranceClaim)
            put("catalogue_item_id", log.catalogueItemId)
            put("catalogue_main_category", log.catalogueMainCategory)
            put("catalogue_subcategory", log.catalogueSubcategory)
            put("accounting_class", log.accountingClass)
            put("transaction_purpose", log.transactionPurpose)
            put("bill_id", log.billId)
        }
        return writableDatabase.insert(TABLE_EXPENSE, null, cv)
    }

    fun updateExpenseLog(log: ExpenseLog) {
        val cv = ContentValues().apply {
            put("date", log.date)
            put("odometer_km", log.odometerKm)
            put("category", log.category.name)
            put("title", log.title)
            put("cost", log.cost)
            put("vendor", log.vendor)
            put("notes", log.notes)
            put("receipt_uri", log.receiptUri)
            put("insurance_claim", log.insuranceClaim)
            put("catalogue_item_id", log.catalogueItemId)
            put("catalogue_main_category", log.catalogueMainCategory)
            put("catalogue_subcategory", log.catalogueSubcategory)
            put("accounting_class", log.accountingClass)
            put("transaction_purpose", log.transactionPurpose)
            put("bill_id", log.billId)
        }
        writableDatabase.update(TABLE_EXPENSE, cv, "id = ?", arrayOf(log.id.toString()))
    }

    fun deleteExpenseLog(id: Long) {
        writableDatabase.delete(Schema.TABLE_TRIP_LINK, "item_type = 'EXPENSE' AND item_id = ?", arrayOf(id.toString()))
        writableDatabase.delete(TABLE_EXPENSE, "id = ?", arrayOf(id.toString()))
    }

    fun getRemindersForVehicle(vehicleId: Long): List<ReminderItem> {
        val list = mutableListOf<ReminderItem>()
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_REMINDER WHERE vehicle_id = ? ORDER BY due_date ASC, id DESC",
            arrayOf(vehicleId.toString())
        ).use { c ->
            while (c.moveToNext()) {
                val typeStr = c.str("type")
                val rType = runCatching { ReminderType.valueOf(typeStr) }.getOrDefault(ReminderType.OTHER)
                list.add(
                    ReminderItem(
                        id = c.lng("id"),
                        vehicleId = c.lng("vehicle_id"),
                        title = c.str("title"),
                        type = rType,
                        dueDate = c.str("due_date"),
                        dueOdometerKm = c.int("due_odometer_km"),
                        notes = c.str("notes"),
                        repeatEveryKm = c.int("repeat_every_km"),
                        repeatEveryMonths = c.int("repeat_every_months")
                    )
                )
            }
        }
        return list
    }

    fun insertReminder(item: ReminderItem): Long {
        val cv = ContentValues().apply {
            put("vehicle_id", item.vehicleId)
            put("title", item.title)
            put("type", item.type.name)
            put("due_date", item.dueDate)
            put("due_odometer_km", item.dueOdometerKm)
            put("notes", item.notes)
            put("repeat_every_km", item.repeatEveryKm)
            put("repeat_every_months", item.repeatEveryMonths)
        }
        return writableDatabase.insert(TABLE_REMINDER, null, cv)
    }

    fun updateReminder(item: ReminderItem) {
        val cv = ContentValues().apply {
            put("title", item.title)
            put("type", item.type.name)
            put("due_date", item.dueDate)
            put("due_odometer_km", item.dueOdometerKm)
            put("notes", item.notes)
            put("repeat_every_km", item.repeatEveryKm)
            put("repeat_every_months", item.repeatEveryMonths)
        }
        writableDatabase.update(TABLE_REMINDER, cv, "id = ?", arrayOf(item.id.toString()))
    }

    fun deleteReminder(id: Long) {
        writableDatabase.delete(TABLE_REMINDER, "id = ?", arrayOf(id.toString()))
    }

    fun clearLogsForVehicle(vehicleId: Long) {
        val args = arrayOf(vehicleId.toString())
        writableDatabase.delete(
            Schema.TABLE_TRIP_LINK,
            "trip_id IN (SELECT id FROM ${Schema.TABLE_TRIP} WHERE vehicle_id = ?)",
            args
        )
        writableDatabase.delete(Schema.TABLE_TRIP, "vehicle_id = ?", args)
        writableDatabase.delete(Schema.TABLE_MAINT_RECORD, "vehicle_id = ?", args)
        writableDatabase.delete(Schema.TABLE_MAINT_INTERVAL, "vehicle_id = ?", args)
        writableDatabase.delete(Schema.TABLE_DOCUMENT, "vehicle_id = ?", args)
        writableDatabase.delete(Schema.TABLE_DEPRECIATION, "vehicle_id = ?", args)
        writableDatabase.delete(TABLE_FUEL, "vehicle_id = ?", args)
        writableDatabase.delete(TABLE_EXPENSE, "vehicle_id = ?", args)
        writableDatabase.delete(TABLE_REMINDER, "vehicle_id = ?", args)
    }

    // ---------------- Maintenance (schema v6) ----------------

    fun getMaintenanceCategories(): List<MaintenanceCategory> {
        val list = mutableListOf<MaintenanceCategory>()
        readableDatabase.rawQuery(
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
        return writableDatabase.insert(Schema.TABLE_MAINT_CATEGORY, null, cv)
    }

    fun updateMaintenanceCategory(cat: MaintenanceCategory) {
        val cv = ContentValues().apply {
            put("name", cat.name)
            put("default_interval_km", cat.defaultIntervalKm)
            put("default_interval_months", cat.defaultIntervalMonths)
        }
        writableDatabase.update(Schema.TABLE_MAINT_CATEGORY, cv, "id = ? AND key = ''", arrayOf(cat.id.toString()))
    }

    fun deleteMaintenanceCategory(id: Long) {
        writableDatabase.delete(Schema.TABLE_MAINT_INTERVAL, "category_id = ?", arrayOf(id.toString()))
        writableDatabase.delete(Schema.TABLE_MAINT_CATEGORY, "id = ? AND key = ''", arrayOf(id.toString()))
    }

    fun countMaintenanceRecordsForCategory(categoryId: Long): Int =
        readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM ${Schema.TABLE_MAINT_RECORD} WHERE category_id = ?", arrayOf(categoryId.toString())
        ).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }

    fun getMaintenanceIntervals(vehicleId: Long): List<MaintenanceInterval> {
        val list = mutableListOf<MaintenanceInterval>()
        readableDatabase.rawQuery(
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
        writableDatabase.replace(Schema.TABLE_MAINT_INTERVAL, null, cv)
    }

    fun clearMaintenanceInterval(vehicleId: Long, categoryId: Long) {
        writableDatabase.delete(
            Schema.TABLE_MAINT_INTERVAL, "vehicle_id = ? AND category_id = ?",
            arrayOf(vehicleId.toString(), categoryId.toString())
        )
    }

    fun getMaintenanceRecords(vehicleId: Long): List<MaintenanceRecord> {
        val list = mutableListOf<MaintenanceRecord>()
        readableDatabase.rawQuery(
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
        writableDatabase.insert(Schema.TABLE_MAINT_RECORD, null, maintenanceValues(r))

    fun updateMaintenanceRecord(r: MaintenanceRecord) {
        writableDatabase.update(Schema.TABLE_MAINT_RECORD, maintenanceValues(r), "id = ?", arrayOf(r.id.toString()))
    }

    fun deleteMaintenanceRecord(id: Long) {
        writableDatabase.delete(Schema.TABLE_MAINT_RECORD, "id = ?", arrayOf(id.toString()))
    }

    fun getExpenseLogById(id: Long): ExpenseLog? {
        if (id <= 0) return null
        readableDatabase.rawQuery("SELECT * FROM $TABLE_EXPENSE WHERE id = ?", arrayOf(id.toString())).use { c ->
            if (!c.moveToFirst()) return null
            val catName = c.str("category")
            return ExpenseLog(
                id = c.lng("id"),
                vehicleId = c.lng("vehicle_id"),
                date = c.str("date"),
                odometerKm = c.int("odometer_km"),
                category = runCatching { ExpenseCategory.valueOf(catName) }.getOrDefault(ExpenseCategory.OTHER),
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
                transactionPurpose = c.str("transaction_purpose"),
                billId = c.str("bill_id")
            )
        }
    }

    // ---------------- Trips (schema v6) ----------------

    fun getTrips(vehicleId: Long): List<Trip> {
        val list = mutableListOf<Trip>()
        readableDatabase.rawQuery(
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

    fun insertTrip(t: Trip): Long = writableDatabase.insert(Schema.TABLE_TRIP, null, tripValues(t))

    fun updateTrip(t: Trip) {
        writableDatabase.update(Schema.TABLE_TRIP, tripValues(t), "id = ?", arrayOf(t.id.toString()))
    }

    /** Removes the trip and its links only; the fuel and expense entries themselves are kept. */
    fun deleteTrip(id: Long) {
        writableDatabase.delete(Schema.TABLE_TRIP_LINK, "trip_id = ?", arrayOf(id.toString()))
        writableDatabase.delete(Schema.TABLE_TRIP, "id = ?", arrayOf(id.toString()))
    }

    fun getTripLinks(vehicleId: Long): List<TripLink> {
        val list = mutableListOf<TripLink>()
        readableDatabase.rawQuery(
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

    /** Attaches an entry to a trip, moving it if it was on another one. */
    fun linkTripItem(tripId: Long, type: TripItemType, itemId: Long) {
        val cv = ContentValues().apply {
            put("item_type", type.name)
            put("item_id", itemId)
            put("trip_id", tripId)
        }
        writableDatabase.replace(Schema.TABLE_TRIP_LINK, null, cv)
    }

    /** Like [linkTripItem] but leaves an entry alone if it is already on a trip (used when merging a backup). */
    fun linkTripItemIfFree(tripId: Long, type: TripItemType, itemId: Long) {
        val cv = ContentValues().apply {
            put("item_type", type.name)
            put("item_id", itemId)
            put("trip_id", tripId)
        }
        writableDatabase.insertWithOnConflict(Schema.TABLE_TRIP_LINK, null, cv, SQLiteDatabase.CONFLICT_IGNORE)
    }

    fun unlinkTripItem(type: TripItemType, itemId: Long) {
        writableDatabase.delete(
            Schema.TABLE_TRIP_LINK, "item_type = ? AND item_id = ?", arrayOf(type.name, itemId.toString())
        )
    }

    // ---------------- Document locker (schema v6) ----------------

    private fun readDocuments(sql: String, args: Array<String>): List<VehicleDocument> {
        val list = mutableListOf<VehicleDocument>()
        readableDatabase.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) {
                list.add(
                    VehicleDocument(
                        id = c.lng("id"),
                        vehicleId = c.lng("vehicle_id"),
                        type = runCatching { DocumentType.valueOf(c.str("type")) }
                            .getOrDefault(DocumentType.OTHER),
                        title = c.str("title"),
                        number = c.str("doc_number"),
                        issueDate = c.str("issue_date"),
                        expiryDate = c.str("expiry_date"),
                        remindDaysBefore = c.int("remind_days"),
                        notes = c.str("notes"),
                        filePath = c.str("file_path"),
                        fileName = c.str("file_name")
                    )
                )
            }
        }
        return list
    }

    /** Documents of exactly this vehicle id (0 = the general, not-vehicle-specific ones). */
    fun getDocuments(vehicleId: Long): List<VehicleDocument> =
        readDocuments("SELECT * FROM ${Schema.TABLE_DOCUMENT} WHERE vehicle_id = ? ORDER BY id ASC", arrayOf(vehicleId.toString()))

    fun getAllDocuments(): List<VehicleDocument> =
        readDocuments("SELECT * FROM ${Schema.TABLE_DOCUMENT} ORDER BY id ASC", emptyArray())

    private fun documentValues(d: VehicleDocument) = ContentValues().apply {
        put("vehicle_id", d.vehicleId)
        put("type", d.type.name)
        put("title", d.title)
        put("doc_number", d.number)
        put("issue_date", d.issueDate)
        put("expiry_date", d.expiryDate)
        put("remind_days", d.remindDaysBefore)
        put("notes", d.notes)
        put("file_path", d.filePath)
        put("file_name", d.fileName)
    }

    fun insertDocument(d: VehicleDocument): Long = writableDatabase.insert(Schema.TABLE_DOCUMENT, null, documentValues(d))

    fun updateDocument(d: VehicleDocument) {
        writableDatabase.update(Schema.TABLE_DOCUMENT, documentValues(d), "id = ?", arrayOf(d.id.toString()))
    }

    fun deleteDocument(id: Long) {
        writableDatabase.delete(Schema.TABLE_DOCUMENT, "id = ?", arrayOf(id.toString()))
    }

    // ---------------- Depreciation assumptions (schema v6) ----------------

    /** The saved assumptions for a vehicle, or null if the user never changed them. */
    fun getDepreciation(vehicleId: Long): DepreciationAssumptions? {
        readableDatabase.rawQuery(
            "SELECT * FROM ${Schema.TABLE_DEPRECIATION} WHERE vehicle_id = ?", arrayOf(vehicleId.toString())
        ).use { c ->
            if (!c.moveToFirst()) return null
            val rawRates = c.str("annual_rates_json")
            val parsedRates = if (rawRates.isBlank()) emptyList() else {
                rawRates.split(",").mapNotNull { it.trim().toDoubleOrNull() }.takeIf { it.size == 15 } ?: emptyList()
            }
            return DepreciationAssumptions(
                method = runCatching { DepreciationMethod.valueOf(c.str("method")) }
                    .getOrDefault(DepreciationMethod.DECLINING_BALANCE),
                firstYearDropPercent = c.dbl("first_year_percent"),
                annualRatePercent = c.dbl("annual_percent"),
                floorPercent = c.dbl("floor_percent"),
                expectedKmPerYear = c.int("expected_km_per_year"),
                extraKmPenaltyPercentPer10k = c.dbl("extra_km_penalty_percent"),
                profile = runCatching { DepreciationProfile.valueOf(c.str("profile")) }
                    .getOrDefault(DepreciationProfile.STANDARD_15_YEAR),
                annualRates = parsedRates,
                postYear15RatePercent = c.dbl("post_y15_rate").let { if (it <= 0.0 && rawRates.isBlank()) 2.0 else it },
                minResidualValue = c.dbl("min_residual_value"),
                maxDepreciationPercent = c.dbl("max_dep_percent").let { if (it <= 0.0 && rawRates.isBlank()) 100.0 else it },
                annualCapPercent = c.dbl("annual_cap_percent").let { if (it <= 0.0 && rawRates.isBlank()) 90.0 else it },
                startDateOverride = c.str("start_date_override"),
                frequency = runCatching { DepreciationFrequency.valueOf(c.str("frequency")) }
                    .getOrDefault(DepreciationFrequency.DAILY),
                partialYearTreatment = runCatching { PartialYearTreatment.valueOf(c.str("partial_year")) }
                    .getOrDefault(PartialYearTreatment.PRORATED_EXACT),
                hasVehicleOverride = c.int("has_override") == 1,
                conservativeAdjustPercent = c.dbl("conservative_adjust"),
                averageAdjustPercent = c.dbl("average_adjust"),
                optimisticAdjustPercent = c.dbl("optimistic_adjust")
            ).sanitized()
        }
    }

    fun saveDepreciation(vehicleId: Long, a: DepreciationAssumptions) {
        val s = a.sanitized()
        val cv = ContentValues().apply {
            put("vehicle_id", vehicleId)
            put("method", s.method.name)
            put("first_year_percent", s.firstYearDropPercent)
            put("annual_percent", s.annualRatePercent)
            put("floor_percent", s.floorPercent)
            put("expected_km_per_year", s.expectedKmPerYear)
            put("extra_km_penalty_percent", s.extraKmPenaltyPercentPer10k)
            put("profile", s.profile.name)
            put("annual_rates_json", if (s.annualRates.size == 15) s.annualRates.joinToString(",") else "")
            put("post_y15_rate", s.postYear15RatePercent)
            put("min_residual_value", s.minResidualValue)
            put("max_dep_percent", s.maxDepreciationPercent)
            put("annual_cap_percent", s.annualCapPercent)
            put("start_date_override", s.startDateOverride)
            put("frequency", s.frequency.name)
            put("partial_year", s.partialYearTreatment.name)
            put("has_override", if (s.hasVehicleOverride) 1 else 0)
            put("conservative_adjust", s.conservativeAdjustPercent)
            put("average_adjust", s.averageAdjustPercent)
            put("optimistic_adjust", s.optimisticAdjustPercent)
        }
        writableDatabase.replace(Schema.TABLE_DEPRECIATION, null, cv)
    }

    fun deleteDepreciation(vehicleId: Long) {
        writableDatabase.delete(Schema.TABLE_DEPRECIATION, "vehicle_id = ?", arrayOf(vehicleId.toString()))
    }

    companion object {
        private const val DATABASE_NAME = "car_cost_stats.db"
        private const val DATABASE_VERSION = Schema.VERSION
        private const val TABLE_CAR = "car_profile"
        private const val TABLE_FUEL = "fuel_logs"
        private const val TABLE_EXPENSE = "expense_logs"
        private const val TABLE_REMINDER = "reminders"
    }
}

// Readers that survive NULLs and columns an older database never had (they give "" / 0 instead of crashing).
private fun android.database.Cursor.str(col: String): String {
    val i = getColumnIndex(col)
    return if (i < 0 || isNull(i)) "" else getString(i) ?: ""
}
private fun android.database.Cursor.int(col: String): Int {
    val i = getColumnIndex(col)
    return if (i < 0 || isNull(i)) 0 else runCatching { getInt(i) }.getOrDefault(0)
}
private fun android.database.Cursor.lng(col: String): Long {
    val i = getColumnIndex(col)
    return if (i < 0 || isNull(i)) 0L else runCatching { getLong(i) }.getOrDefault(0L)
}
private fun android.database.Cursor.dbl(col: String): Double {
    val i = getColumnIndex(col)
    return if (i < 0 || isNull(i)) 0.0 else runCatching { getDouble(i) }.getOrDefault(0.0)
}
