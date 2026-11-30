package com.carcoststats.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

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
                estimated_resale_value REAL NOT NULL DEFAULT 0,
                insurance_provider TEXT NOT NULL DEFAULT '',
                insurance_term_value INTEGER NOT NULL DEFAULT 1,
                insurance_term_unit TEXT NOT NULL DEFAULT 'YEARS',
                insurance_last_date TEXT NOT NULL DEFAULT '',
                insurance_next_due_date TEXT NOT NULL DEFAULT '',
                insurance_premium REAL NOT NULL DEFAULT 0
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
                receipt_uri TEXT NOT NULL DEFAULT ''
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
        db.rawQuery("PRAGMA table_info($table)", null).use { c ->
            while (c.moveToNext()) {
                if (c.getString(c.getColumnIndexOrThrow("name")) == column) return
            }
        }
        db.execSQL("ALTER TABLE $table ADD COLUMN $column $definition")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        addColumnIfMissing(db, TABLE_CAR, "down_payment", "REAL NOT NULL DEFAULT 0")
        addColumnIfMissing(db, TABLE_CAR, "loan_principal", "REAL NOT NULL DEFAULT 0")
        addColumnIfMissing(db, TABLE_CAR, "annual_interest_rate", "REAL NOT NULL DEFAULT 0")
        addColumnIfMissing(db, TABLE_CAR, "monthly_emi", "REAL NOT NULL DEFAULT 0")
        addColumnIfMissing(db, TABLE_CAR, "emi_months_total", "INTEGER NOT NULL DEFAULT 0")
        addColumnIfMissing(db, TABLE_CAR, "emi_months_paid", "INTEGER NOT NULL DEFAULT 0")
        addColumnIfMissing(db, TABLE_CAR, "estimated_resale_value", "REAL NOT NULL DEFAULT 0")
        addColumnIfMissing(db, TABLE_CAR, "insurance_provider", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, TABLE_CAR, "insurance_term_value", "INTEGER NOT NULL DEFAULT 1")
        addColumnIfMissing(db, TABLE_CAR, "insurance_term_unit", "TEXT NOT NULL DEFAULT 'YEARS'")
        addColumnIfMissing(db, TABLE_CAR, "insurance_last_date", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, TABLE_CAR, "insurance_next_due_date", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, TABLE_CAR, "insurance_premium", "REAL NOT NULL DEFAULT 0")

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

        // v6: maintenance tables (purely additive; existing tables and rows are untouched)
        Schema.v6Statements().forEach { db.execSQL(it) }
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
                val unitStr = c.getString(c.getColumnIndexOrThrow("insurance_term_unit"))
                val unit = runCatching { InsuranceTermUnit.valueOf(unitStr) }.getOrDefault(InsuranceTermUnit.YEARS)
                list.add(
                    CarProfile(
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        name = c.getString(c.getColumnIndexOrThrow("name")),
                        registrationNumber = c.getString(c.getColumnIndexOrThrow("registration_number")),
                        purchaseDate = c.getString(c.getColumnIndexOrThrow("purchase_date")),
                        exShowroomPrice = c.getDouble(c.getColumnIndexOrThrow("ex_showroom_price")),
                        registrationAndTax = c.getDouble(c.getColumnIndexOrThrow("registration_and_tax")),
                        initialInsurance = c.getDouble(c.getColumnIndexOrThrow("initial_insurance")),
                        accessoriesCost = c.getDouble(c.getColumnIndexOrThrow("accessories_cost")),
                        initialOdometerKm = c.getInt(c.getColumnIndexOrThrow("initial_odometer_km")),
                        currencySymbol = c.getString(c.getColumnIndexOrThrow("currency_symbol")),
                        downPayment = c.getDouble(c.getColumnIndexOrThrow("down_payment")),
                        loanPrincipal = c.getDouble(c.getColumnIndexOrThrow("loan_principal")),
                        annualInterestRate = c.getDouble(c.getColumnIndexOrThrow("annual_interest_rate")),
                        monthlyEmi = c.getDouble(c.getColumnIndexOrThrow("monthly_emi")),
                        emiMonthsTotal = c.getInt(c.getColumnIndexOrThrow("emi_months_total")),
                        emiMonthsPaid = c.getInt(c.getColumnIndexOrThrow("emi_months_paid")),
                        estimatedResaleValue = c.getDouble(c.getColumnIndexOrThrow("estimated_resale_value")),
                        insuranceProvider = c.getString(c.getColumnIndexOrThrow("insurance_provider")),
                        insuranceTermValue = c.getInt(c.getColumnIndexOrThrow("insurance_term_value")).coerceAtLeast(1),
                        insuranceTermUnit = unit,
                        insuranceLastDate = c.getString(c.getColumnIndexOrThrow("insurance_last_date")),
                        insuranceNextDueDate = c.getString(c.getColumnIndexOrThrow("insurance_next_due_date")),
                        insurancePremium = c.getDouble(c.getColumnIndexOrThrow("insurance_premium"))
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
            put("estimated_resale_value", profile.estimatedResaleValue)
            put("insurance_provider", profile.insuranceProvider)
            put("insurance_term_value", profile.insuranceTermValue)
            put("insurance_term_unit", profile.insuranceTermUnit.name)
            put("insurance_last_date", profile.insuranceLastDate)
            put("insurance_next_due_date", profile.insuranceNextDueDate)
            put("insurance_premium", profile.insurancePremium)
        }
        return writableDatabase.insertWithOnConflict(TABLE_CAR, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun insertNewVehicle(profile: CarProfile): Long {
        return saveCarProfile(profile.copy(id = 0L))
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
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        vehicleId = c.getLong(c.getColumnIndexOrThrow("vehicle_id")),
                        date = c.getString(c.getColumnIndexOrThrow("date")),
                        odometerKm = c.getInt(c.getColumnIndexOrThrow("odometer_km")),
                        liters = c.getDouble(c.getColumnIndexOrThrow("liters")),
                        totalCost = c.getDouble(c.getColumnIndexOrThrow("total_cost")),
                        isFullTank = c.getInt(c.getColumnIndexOrThrow("is_full_tank")) == 1,
                        station = c.getString(c.getColumnIndexOrThrow("station")),
                        notes = c.getString(c.getColumnIndexOrThrow("notes")),
                        receiptUri = c.getString(c.getColumnIndexOrThrow("receipt_uri"))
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
                val catName = c.getString(c.getColumnIndexOrThrow("category"))
                val category = runCatching { ExpenseCategory.valueOf(catName) }.getOrDefault(ExpenseCategory.OTHER)
                list.add(
                    ExpenseLog(
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        vehicleId = c.getLong(c.getColumnIndexOrThrow("vehicle_id")),
                        date = c.getString(c.getColumnIndexOrThrow("date")),
                        odometerKm = c.getInt(c.getColumnIndexOrThrow("odometer_km")),
                        category = category,
                        title = c.getString(c.getColumnIndexOrThrow("title")),
                        cost = c.getDouble(c.getColumnIndexOrThrow("cost")),
                        vendor = c.getString(c.getColumnIndexOrThrow("vendor")),
                        notes = c.getString(c.getColumnIndexOrThrow("notes")),
                        receiptUri = c.getString(c.getColumnIndexOrThrow("receipt_uri"))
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
                val typeStr = c.getString(c.getColumnIndexOrThrow("type"))
                val rType = runCatching { ReminderType.valueOf(typeStr) }.getOrDefault(ReminderType.OTHER)
                list.add(
                    ReminderItem(
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        vehicleId = c.getLong(c.getColumnIndexOrThrow("vehicle_id")),
                        title = c.getString(c.getColumnIndexOrThrow("title")),
                        type = rType,
                        dueDate = c.getString(c.getColumnIndexOrThrow("due_date")),
                        dueOdometerKm = c.getInt(c.getColumnIndexOrThrow("due_odometer_km")),
                        notes = c.getString(c.getColumnIndexOrThrow("notes")),
                        repeatEveryKm = c.getInt(c.getColumnIndexOrThrow("repeat_every_km")),
                        repeatEveryMonths = c.getInt(c.getColumnIndexOrThrow("repeat_every_months"))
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
        writableDatabase.delete(
            Schema.TABLE_TRIP_LINK,
            "trip_id IN (SELECT id FROM ${Schema.TABLE_TRIP} WHERE vehicle_id = ?)",
            arrayOf(vehicleId.toString())
        )
        writableDatabase.delete(TABLE_FUEL, "vehicle_id = ?", arrayOf(vehicleId.toString()))
        writableDatabase.delete(TABLE_EXPENSE, "vehicle_id = ?", arrayOf(vehicleId.toString()))
        writableDatabase.delete(TABLE_REMINDER, "vehicle_id = ?", arrayOf(vehicleId.toString()))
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
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        key = c.getString(c.getColumnIndexOrThrow("key")),
                        name = c.getString(c.getColumnIndexOrThrow("name")),
                        defaultIntervalKm = c.getInt(c.getColumnIndexOrThrow("default_interval_km")),
                        defaultIntervalMonths = c.getInt(c.getColumnIndexOrThrow("default_interval_months"))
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
                        vehicleId = c.getLong(c.getColumnIndexOrThrow("vehicle_id")),
                        categoryId = c.getLong(c.getColumnIndexOrThrow("category_id")),
                        intervalKm = c.getInt(c.getColumnIndexOrThrow("interval_km")),
                        intervalMonths = c.getInt(c.getColumnIndexOrThrow("interval_months"))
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
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        vehicleId = c.getLong(c.getColumnIndexOrThrow("vehicle_id")),
                        categoryId = c.getLong(c.getColumnIndexOrThrow("category_id")),
                        date = c.getString(c.getColumnIndexOrThrow("date")),
                        odometerKm = c.getInt(c.getColumnIndexOrThrow("odometer_km")),
                        notes = c.getString(c.getColumnIndexOrThrow("notes")),
                        expenseId = c.getLong(c.getColumnIndexOrThrow("expense_id"))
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
            val catName = c.getString(c.getColumnIndexOrThrow("category"))
            return ExpenseLog(
                id = c.getLong(c.getColumnIndexOrThrow("id")),
                vehicleId = c.getLong(c.getColumnIndexOrThrow("vehicle_id")),
                date = c.getString(c.getColumnIndexOrThrow("date")),
                odometerKm = c.getInt(c.getColumnIndexOrThrow("odometer_km")),
                category = runCatching { ExpenseCategory.valueOf(catName) }.getOrDefault(ExpenseCategory.OTHER),
                title = c.getString(c.getColumnIndexOrThrow("title")),
                cost = c.getDouble(c.getColumnIndexOrThrow("cost")),
                vendor = c.getString(c.getColumnIndexOrThrow("vendor")),
                notes = c.getString(c.getColumnIndexOrThrow("notes")),
                receiptUri = c.getString(c.getColumnIndexOrThrow("receipt_uri"))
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
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        vehicleId = c.getLong(c.getColumnIndexOrThrow("vehicle_id")),
                        name = c.getString(c.getColumnIndexOrThrow("name")),
                        startDate = c.getString(c.getColumnIndexOrThrow("start_date")),
                        endDate = c.getString(c.getColumnIndexOrThrow("end_date")),
                        startOdometerKm = c.getInt(c.getColumnIndexOrThrow("start_odometer_km")),
                        endOdometerKm = c.getInt(c.getColumnIndexOrThrow("end_odometer_km")),
                        notes = c.getString(c.getColumnIndexOrThrow("notes"))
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
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        vehicleId = c.getLong(c.getColumnIndexOrThrow("vehicle_id")),
                        type = runCatching { DocumentType.valueOf(c.getString(c.getColumnIndexOrThrow("type"))) }
                            .getOrDefault(DocumentType.OTHER),
                        title = c.getString(c.getColumnIndexOrThrow("title")),
                        number = c.getString(c.getColumnIndexOrThrow("doc_number")),
                        issueDate = c.getString(c.getColumnIndexOrThrow("issue_date")),
                        expiryDate = c.getString(c.getColumnIndexOrThrow("expiry_date")),
                        remindDaysBefore = c.getInt(c.getColumnIndexOrThrow("remind_days")),
                        notes = c.getString(c.getColumnIndexOrThrow("notes")),
                        filePath = c.getString(c.getColumnIndexOrThrow("file_path")),
                        fileName = c.getString(c.getColumnIndexOrThrow("file_name"))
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
            return DepreciationAssumptions(
                method = runCatching { DepreciationMethod.valueOf(c.getString(c.getColumnIndexOrThrow("method"))) }
                    .getOrDefault(DepreciationMethod.DECLINING_BALANCE),
                firstYearDropPercent = c.getDouble(c.getColumnIndexOrThrow("first_year_percent")),
                annualRatePercent = c.getDouble(c.getColumnIndexOrThrow("annual_percent")),
                floorPercent = c.getDouble(c.getColumnIndexOrThrow("floor_percent")),
                resaleHaircutPercent = c.getDouble(c.getColumnIndexOrThrow("resale_haircut_percent")),
                expectedKmPerYear = c.getInt(c.getColumnIndexOrThrow("expected_km_per_year")),
                extraKmPenaltyPercentPer10k = c.getDouble(c.getColumnIndexOrThrow("extra_km_penalty_percent"))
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
            put("resale_haircut_percent", s.resaleHaircutPercent)
            put("expected_km_per_year", s.expectedKmPerYear)
            put("extra_km_penalty_percent", s.extraKmPenaltyPercentPer10k)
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
