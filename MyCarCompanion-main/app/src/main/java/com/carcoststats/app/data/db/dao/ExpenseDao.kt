package com.carcoststats.app.data.db.dao

import android.content.ContentValues
import android.database.sqlite.SQLiteOpenHelper
import com.carcoststats.app.data.db.Schema
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.ReminderItem
import com.carcoststats.app.data.model.ReminderType

internal class ExpenseDao(
    private val dbProvider: SQLiteOpenHelper,
    private val tableExpense: String,
    private val tableReminder: String
) {
    fun getExpenseLogsForVehicle(vehicleId: Long): List<ExpenseLog> {
        val list = mutableListOf<ExpenseLog>()
        dbProvider.readableDatabase.rawQuery(
            "SELECT * FROM $tableExpense WHERE vehicle_id = ? ORDER BY date DESC, odometer_km DESC, id DESC",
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

    fun getExpenseLogById(id: Long): ExpenseLog? {
        if (id <= 0) return null
        dbProvider.readableDatabase.rawQuery("SELECT * FROM $tableExpense WHERE id = ?", arrayOf(id.toString())).use { c ->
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
        return dbProvider.writableDatabase.insert(tableExpense, null, cv)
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
        dbProvider.writableDatabase.update(tableExpense, cv, "id = ?", arrayOf(log.id.toString()))
    }

    fun deleteExpenseLog(id: Long) {
        dbProvider.writableDatabase.delete(Schema.TABLE_TRIP_LINK, "item_type = 'EXPENSE' AND item_id = ?", arrayOf(id.toString()))
        dbProvider.writableDatabase.delete(tableExpense, "id = ?", arrayOf(id.toString()))
    }

    fun getRemindersForVehicle(vehicleId: Long): List<ReminderItem> {
        val list = mutableListOf<ReminderItem>()
        dbProvider.readableDatabase.rawQuery(
            "SELECT * FROM $tableReminder WHERE vehicle_id = ? ORDER BY due_date ASC, id DESC",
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
        return dbProvider.writableDatabase.insert(tableReminder, null, cv)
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
        dbProvider.writableDatabase.update(tableReminder, cv, "id = ?", arrayOf(item.id.toString()))
    }

    fun deleteReminder(id: Long) {
        dbProvider.writableDatabase.delete(tableReminder, "id = ?", arrayOf(id.toString()))
    }
}
