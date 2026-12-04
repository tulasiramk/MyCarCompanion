package com.carcoststats.app.data.db

import com.carcoststats.app.data.catalogue.AccountingClassification
import com.carcoststats.app.data.catalogue.CatalogueMainCategory
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.db.ExpenseMigration
import org.junit.Assert.assertEquals
import org.junit.Test
import com.carcoststats.app.data.trips.Trip

class ExpenseMigrationTest {

    @Test
    fun knownHistoricalRecordsMigrateWithoutLosingFields() {
        val service = ExpenseLog(
            id = 19L, vehicleId = 1L, date = "2026-05-23", odometerKm = 1020,
            category = ExpenseCategory.SERVICE, title = "1st free service", cost = 1.0,
            vendor = "Kia", notes = "First check", receiptUri = "receipts/abc.jpg", insuranceClaim = 0.0
        )
        val migratedService = ExpenseMigration.migrateLog(service)
        assertEquals(19L, migratedService.id)
        assertEquals(1.0, migratedService.cost, 0.0)
        assertEquals("2026-05-23", migratedService.date)
        assertEquals(1020, migratedService.odometerKm)
        assertEquals("receipts/abc.jpg", migratedService.receiptUri)
        assertEquals("periodic_service", migratedService.catalogueItemId)
        assertEquals(CatalogueMainCategory.MAINTENANCE_SERVICING.label, migratedService.catalogueMainCategory)
        assertEquals(AccountingClassification.RUNNING_COST.name, migratedService.accountingClass)

        val accident = ExpenseLog(
            id = 2L, vehicleId = 1L, date = "2026-07-16", odometerKm = 2738,
            category = ExpenseCategory.REPAIR, title = "Accidental repair", cost = 2594.0,
            vendor = "Tapaasi Kia", receiptUri = "receipts/def.jpg", insuranceClaim = 16496.0
        )
        val migratedAccident = ExpenseMigration.migrateLog(accident)
        assertEquals(2L, migratedAccident.id)
        assertEquals(16496.0, migratedAccident.insuranceClaim, 0.0)
        assertEquals("accident_repair", migratedAccident.catalogueItemId)
        assertEquals(CatalogueMainCategory.VEHICLE_SERVICES_EMERGENCY.label, migratedAccident.catalogueMainCategory)

        val dashcam = ExpenseLog(
            id = 5L, vehicleId = 1L, date = "2026-05-29", odometerKm = 1052,
            category = ExpenseCategory.ACCESSORIES, title = "Dash cam", cost = 16053.0
        )
        val migratedDashcam = ExpenseMigration.migrateLog(dashcam)
        assertEquals("dash_cam", migratedDashcam.catalogueItemId)
        assertEquals(CatalogueMainCategory.ACCESSORIES_UPGRADES.label, migratedDashcam.catalogueMainCategory)
        assertEquals(AccountingClassification.OWNERSHIP_COST.name, migratedDashcam.accountingClass)
    }

    @Test
    fun unmatchedHistoricalRecordsArePreservedAsUnmappedWithoutLoss() {
        val misc = ExpenseLog(
            id = 99L, vehicleId = 1L, date = "2026-06-01", odometerKm = 2000,
            category = ExpenseCategory.OTHER, title = "Custom miscellaneous payment", cost = 750.0,
            notes = "Keep me"
        )
        val migrated = ExpenseMigration.migrateLog(misc)
        assertEquals(99L, migrated.id)
        assertEquals(750.0, migrated.cost, 0.0)
        assertEquals("Keep me", migrated.notes)
        assertEquals("", migrated.catalogueItemId)
        assertEquals(ExpenseMigration.UNMAPPED_LABEL, migrated.catalogueMainCategory)
    }

    @Test
    fun oldCategory10AndCategory25ItemsMigrateToMergedCategory10() {
        val oldToll = ExpenseLog(
            id = 101L, vehicleId = 1L, date = "2026-06-02", odometerKm = 2100,
            category = ExpenseCategory.TOLL, title = "Highway toll", cost = 180.0,
            catalogueItemId = "highway_toll",
            catalogueMainCategory = "Toll & Parking Charges",
            catalogueSubcategory = "Toll Charges",
            accountingClass = AccountingClassification.RUNNING_COST.name
        )
        val migratedToll = ExpenseMigration.migrateLog(oldToll)
        assertEquals(101L, migratedToll.id)
        assertEquals("Road, Toll, Parking & Trip Vehicle Charges", migratedToll.catalogueMainCategory)
        assertEquals("highway_toll", migratedToll.catalogueItemId)

        val borderFee = ExpenseLog(
            id = 102L, vehicleId = 1L, date = "2026-06-03", odometerKm = 2200,
            category = ExpenseCategory.OTHER, title = "State border fee", cost = 300.0,
            catalogueMainCategory = "Trips & Usage Expenses"
        )
        val migratedBorder = ExpenseMigration.migrateLog(borderFee)
        assertEquals("state_border_fee", migratedBorder.catalogueItemId)
        assertEquals("Ferry & Border Charges", migratedBorder.catalogueSubcategory)
        assertEquals(AccountingClassification.RUNNING_COST.name, migratedBorder.accountingClass)

        val breakdownTaxi = ExpenseLog(
            id = 103L, vehicleId = 1L, date = "2026-06-04", odometerKm = 2250,
            category = ExpenseCategory.OTHER, title = "Breakdown taxi", cost = 650.0,
            catalogueMainCategory = "Trips & Usage Expenses"
        )
        val migratedTaxi = ExpenseMigration.migrateLog(breakdownTaxi)
        assertEquals("taxi_alternate_transport_breakdown", migratedTaxi.catalogueItemId)
        assertEquals(AccountingClassification.BREAKDOWN_ALTERNATE_TRANSPORT.name, migratedTaxi.accountingClass)

        val driverFood = ExpenseLog(
            id = 104L, vehicleId = 1L, date = "2026-06-05", odometerKm = 2300,
            category = ExpenseCategory.OTHER, title = "Driver food", cost = 250.0,
            catalogueMainCategory = "Trips & Usage Expenses"
        )
        val migratedDriverFood = ExpenseMigration.migrateLog(driverFood)
        assertEquals(ExpenseMigration.UNMAPPED_LABEL, migratedDriverFood.catalogueMainCategory)
        assertEquals(AccountingClassification.EXCLUDED_NON_VEHICLE.name, migratedDriverFood.accountingClass)

        val oldFastagRecharge = ExpenseLog(
            id = 105L, vehicleId = 1L, date = "2026-06-06", odometerKm = 2350,
            category = ExpenseCategory.OTHER, title = "FASTag recharge", cost = 2000.0,
            catalogueItemId = "fastag_recharge",
            catalogueMainCategory = "Documents & Insurance",
            catalogueSubcategory = "Documents & Compliance",
            accountingClass = AccountingClassification.EXCLUDED_NON_VEHICLE.name
        )
        val migratedFastag = ExpenseMigration.migrateLog(oldFastagRecharge)
        assertEquals("FASTag & Account Services", migratedFastag.catalogueSubcategory)
        assertEquals(AccountingClassification.EXCLUDED_NON_VEHICLE.name, migratedFastag.accountingClass)
    }
}
