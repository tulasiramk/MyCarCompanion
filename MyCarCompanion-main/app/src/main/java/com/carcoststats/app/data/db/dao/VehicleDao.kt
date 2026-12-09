package com.carcoststats.app.data.db.dao

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.carcoststats.app.data.db.Schema
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.data.model.FuelType
import com.carcoststats.app.data.model.InsuranceTermUnit
import com.carcoststats.app.data.model.ValuationBasis

internal class VehicleDao(
    private val dbProvider: SQLiteOpenHelper,
    private val tableCar: String,
    private val tableFuel: String,
    private val tableExpense: String,
    private val tableReminder: String
) {
    fun wipeAll() {
        val db = dbProvider.writableDatabase
        db.delete(tableFuel, null, null)
        db.delete(tableExpense, null, null)
        db.delete(tableReminder, null, null)
        db.delete(Schema.TABLE_MAINT_RECORD, null, null)
        db.delete(Schema.TABLE_TRIP_LINK, null, null)
        db.delete(Schema.TABLE_TRIP, null, null)
        db.delete(Schema.TABLE_DOCUMENT, null, null)
        db.delete(Schema.TABLE_DEPRECIATION, null, null)
        db.delete(Schema.TABLE_MAINT_INTERVAL, null, null)
        db.delete(Schema.TABLE_MAINT_CATEGORY, "key = ''", null)
        db.delete(tableCar, null, null)
    }

    fun getAllVehicles(): List<CarProfile> {
        val list = mutableListOf<CarProfile>()
        dbProvider.readableDatabase.rawQuery("SELECT * FROM $tableCar ORDER BY id ASC", null).use { c ->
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
                        fuelType = FuelType.fromName(c.str("fuel_type")),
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
        return dbProvider.writableDatabase.insertWithOnConflict(tableCar, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun insertNewVehicle(profile: CarProfile): Long = saveCarProfile(profile.copy(id = 0L))

    fun setVehicleArchived(vehicleId: Long, archived: Boolean) {
        val cv = ContentValues().apply { put("is_archived", if (archived) 1 else 0) }
        dbProvider.writableDatabase.update(tableCar, cv, "id = ?", arrayOf(vehicleId.toString()))
    }

    fun clearLogsForVehicle(vehicleId: Long) {
        val args = arrayOf(vehicleId.toString())
        val db = dbProvider.writableDatabase
        db.delete(Schema.TABLE_TRIP_LINK, "trip_id IN (SELECT id FROM ${Schema.TABLE_TRIP} WHERE vehicle_id = ?)", args)
        db.delete(Schema.TABLE_TRIP, "vehicle_id = ?", args)
        db.delete(Schema.TABLE_MAINT_RECORD, "vehicle_id = ?", args)
        db.delete(Schema.TABLE_MAINT_INTERVAL, "vehicle_id = ?", args)
        db.delete(Schema.TABLE_DOCUMENT, "vehicle_id = ?", args)
        db.delete(Schema.TABLE_DEPRECIATION, "vehicle_id = ?", args)
        db.delete(tableFuel, "vehicle_id = ?", args)
        db.delete(tableExpense, "vehicle_id = ?", args)
        db.delete(tableReminder, "vehicle_id = ?", args)
    }
}
