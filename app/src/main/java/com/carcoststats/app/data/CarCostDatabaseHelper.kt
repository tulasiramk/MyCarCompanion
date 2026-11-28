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
        writableDatabase.delete(TABLE_FUEL, "vehicle_id = ?", arrayOf(vehicleId.toString()))
        writableDatabase.delete(TABLE_EXPENSE, "vehicle_id = ?", arrayOf(vehicleId.toString()))
        writableDatabase.delete(TABLE_REMINDER, "vehicle_id = ?", arrayOf(vehicleId.toString()))
    }

    companion object {
        private const val DATABASE_NAME = "car_cost_stats.db"
        private const val DATABASE_VERSION = 5
        private const val TABLE_CAR = "car_profile"
        private const val TABLE_FUEL = "fuel_logs"
        private const val TABLE_EXPENSE = "expense_logs"
        private const val TABLE_REMINDER = "reminders"
    }
}
