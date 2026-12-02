package com.carcoststats.app

import com.carcoststats.app.data.AccountingClassification
import com.carcoststats.app.data.CatalogueMainCategory
import com.carcoststats.app.data.ExpenseCategory
import com.carcoststats.app.data.ExpenseLog
import com.carcoststats.app.data.ExpenseMigration
import org.junit.Assert.assertEquals
import org.junit.Test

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
}
