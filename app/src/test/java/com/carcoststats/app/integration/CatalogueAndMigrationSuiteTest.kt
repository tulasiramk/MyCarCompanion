package com.carcoststats.app.integration

import com.carcoststats.app.data.catalogue.AccountingClassification
import com.carcoststats.app.data.backup.BackupJsonHelper
import com.carcoststats.app.data.backup.BackupValidator
import com.carcoststats.app.data.model.CostLineItem
import com.carcoststats.app.data.model.mergeLineItemsIntoNotes
import com.carcoststats.app.data.model.parseLineItemsFromNotes
import com.carcoststats.app.data.model.sumCostLineItems
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.data.catalogue.CatalogueMainCategory
import com.carcoststats.app.data.catalogue.CostCatalogue
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.db.ExpenseMigration
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.catalogue.TransactionPurpose
import com.carcoststats.app.data.catalogue.TransactionType
import com.carcoststats.app.data.backup.VehicleBackup
import com.carcoststats.app.domain.costs.VehicleCostCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * End-to-end verification suite for the 10-category Smart Cost Catalogue,
 * hierarchical selection, legacy migration, edit preservation, accounting rules,
 * and backward-compatible backup/restore.
 */
class CatalogueAndMigrationSuiteTest {

    private val today = LocalDate.parse("2026-12-02")

    @Test
    fun everyMainCategoryAndSubcategoryHasValidNonEmptyItems() {
        assertEquals(10, CatalogueMainCategory.entries.size)
        assertEquals(10, CatalogueMainCategory.entries.map { it.label }.toSet().size)
        assertEquals(30, CostCatalogue.SUBCATEGORIES.size)

        CatalogueMainCategory.entries.forEach { main ->
            val subs = CostCatalogue.subcategoriesFor(main)
            assertTrue("Main category ${main.label} must have subcategories", subs.isNotEmpty())
            subs.forEach { sub ->
                assertEquals(main, sub.mainCategory)
                val items = CostCatalogue.itemsForSubcategory(main, sub.code)
                assertTrue("Subcategory ${sub.code} ${sub.label} must have items", items.isNotEmpty())
                items.forEach { item ->
                    assertEquals(main, item.mainCategory)
                    assertEquals(sub.code, item.subcategoryCode)
                    assertEquals(sub.label, item.subcategory)
                }
            }
        }
    }

    @Test
    fun addCostUsingEachMainCategoryAssignsCorrectHierarchy() {
        CatalogueMainCategory.entries.forEach { main ->
            val firstSub = CostCatalogue.subcategoriesFor(main).first()
            val firstItem = CostCatalogue.itemsForSubcategory(main, firstSub.code).first()
            val resolved = CostCatalogue.resolvePurpose(firstItem, TransactionPurpose.DEFAULT)

            val saved = ExpenseLog(
                id = main.number.toLong(),
                date = "2026-12-01",
                odometerKm = 5500,
                category = resolved.legacyCategory,
                title = firstItem.name,
                cost = 1000.0,
                catalogueItemId = firstItem.id,
                catalogueMainCategory = firstItem.mainCategory.label,
                catalogueSubcategory = firstItem.subcategory,
                accountingClass = resolved.accountingClass.name,
                transactionPurpose = resolved.purpose.name
            )
            assertEquals(main.label, saved.catalogueMainCategory)
            assertEquals(firstSub.label, saved.catalogueSubcategory)
            assertEquals(resolved.accountingClass, VehicleCostCalculator.classifyExpense(saved))
        }
    }

    @Test
    fun editOldMigratedExpensePreservesIdAndUpdatesHierarchyCleanly() {
        val legacy = ExpenseLog(
            id = 42L,
            vehicleId = 1L,
            date = "2026-06-15",
            odometerKm = 3200,
            category = ExpenseCategory.MAINTENANCE,
            title = "Car Wash",
            cost = 550.0,
            vendor = "Local Wash",
            notes = "Foam",
            receiptUri = "receipts/wash.jpg"
        )
        val migrated = ExpenseMigration.migrateLog(legacy)
        assertEquals(42L, migrated.id)
        assertEquals("regular_car_wash", migrated.catalogueItemId)
        assertEquals(CatalogueMainCategory.CLEANING_DETAILING.label, migrated.catalogueMainCategory)

        // User edits the item to Ceramic coating (Ownership Cost)
        val newItem = CostCatalogue.byId("ceramic_coating")!!
        val resolved = CostCatalogue.resolvePurpose(newItem, TransactionPurpose.DEFAULT)
        val updated = migrated.copy(
            title = newItem.name,
            category = resolved.legacyCategory,
            catalogueItemId = newItem.id,
            catalogueMainCategory = newItem.mainCategory.label,
            catalogueSubcategory = newItem.subcategory,
            accountingClass = resolved.accountingClass.name
        )
        assertEquals(42L, updated.id)
        assertEquals("receipts/wash.jpg", updated.receiptUri)
        assertEquals(550.0, updated.cost, 0.0)
        assertEquals(CatalogueMainCategory.ACCESSORIES_UPGRADES.label, updated.catalogueMainCategory)
        assertEquals(AccountingClassification.OWNERSHIP_COST, VehicleCostCalculator.classifyExpense(updated))
    }

    @Test
    fun smallConsumablesVsDurableUpgradesAndTollFerryTransportAccounting() {
        val cloth = CostCatalogue.byId("microfibre_cloth")!!
        assertEquals(AccountingClassification.RUNNING_COST, cloth.accountingClass)

        val dashCam = CostCatalogue.byId("dash_cam")!!
        assertEquals(AccountingClassification.OWNERSHIP_COST, dashCam.accountingClass)

        val ferry = CostCatalogue.byId("ferry_charges")!!
        assertEquals(CatalogueMainCategory.TOLL_PARKING_CHARGES, ferry.mainCategory)
        assertEquals(AccountingClassification.RUNNING_COST, ferry.accountingClass)

        val transport = CostCatalogue.byId("car_transport_by_truck")!!
        assertEquals(CatalogueMainCategory.TOLL_PARKING_CHARGES, transport.mainCategory)
        assertEquals(AccountingClassification.RUNNING_COST, transport.accountingClass)

        val fastag = CostCatalogue.byId("fastag_recharge")!!
        assertEquals(TransactionType.WALLET_TRANSFER, fastag.transactionType)
        assertEquals(AccountingClassification.EXCLUDED_NON_VEHICLE, fastag.accountingClass)
    }

    @Test
    fun legacyBackupWithoutCatalogueFieldsMigratesCleanlyOnRestore() {
        val legacyJson = """
            {
              "version": 3,
              "counts": { "vehicles": 1, "fuelLogs": 1, "expenseLogs": 2, "reminders": 0, "maintenanceRecords": 0, "trips": 0, "documents": 0, "receipts": 0 },
              "receipts": [],
              "vehicles": [
                {
                  "carProfile": { "name": "My Seltos", "purchaseDate": "2026-05-01", "exShowroomPrice": 1000000 },
                  "fuelLogs": [
                    { "date": "2026-06-01", "odometerKm": 1000, "liters": 30.0, "totalCost": 3000.0 }
                  ],
                  "expenseLogs": [
                    { "date": "2026-06-05", "odometerKm": 1020, "category": "SERVICE", "title": "1st free service", "cost": 1.0 },
                    { "date": "2026-06-10", "odometerKm": 1050, "category": "OTHER", "title": "Random legacy item", "cost": 500.0 }
                  ],
                  "reminders": []
                }
              ]
            }
        """.trimIndent()

        val parsed = BackupJsonHelper.parseBackup(legacyJson)
        assertTrue(BackupValidator.validate(parsed, emptyMap()).isValid)

        val migratedExpenses = parsed.payload.vehicles[0].expenseLogs.map { ExpenseMigration.migrateLog(it) }
        assertEquals("periodic_service", migratedExpenses[0].catalogueItemId)
        assertEquals(CatalogueMainCategory.MAINTENANCE_SERVICING.label, migratedExpenses[0].catalogueMainCategory)

        assertEquals("", migratedExpenses[1].catalogueItemId)
        assertEquals(ExpenseMigration.UNMAPPED_LABEL, migratedExpenses[1].catalogueMainCategory)
        assertEquals(500.0, migratedExpenses[1].cost, 0.0)
    }

    @Test
    fun insuranceExpenseSyncsGarageProfileDatesAndPremium() {
        val profile = CarProfile(
            id = 1L,
            name = "My Seltos",
            insuranceProvider = "Old Insurer",
            insuranceLastDate = "2025-05-01",
            insuranceNextDueDate = "2026-05-01",
            insurancePremium = 18000.0
        )
        val insExpense = ExpenseLog(
            date = "2026-05-02",
            odometerKm = 12000,
            category = ExpenseCategory.INSURANCE,
            title = "Comprehensive insurance",
            cost = 21500.0,
            vendor = "HDFC ERGO",
            catalogueItemId = "comprehensive_insurance",
            catalogueMainCategory = CatalogueMainCategory.DOCUMENTS_INSURANCE.label,
            catalogueSubcategory = "Insurance & Protection"
        )
        val updated = profile.withInsuranceExpense(insExpense, "2027-05-01")
        assertEquals("2026-05-02", updated.insuranceLastDate)
        assertEquals("2027-05-01", updated.insuranceNextDueDate)
        assertEquals(21500.0, updated.insurancePremium, 0.0)
        assertEquals("HDFC ERGO", updated.insuranceProvider)

        // Non-insurance expense must leave Garage insurance dates untouched
        val serviceExpense = ExpenseLog(
            date = "2026-06-01",
            odometerKm = 12500,
            category = ExpenseCategory.SERVICE,
            title = "Periodic service",
            cost = 4500.0
        )
        assertEquals(updated, updated.withInsuranceExpense(serviceExpense, "2028-01-01"))
        assertEquals(updated, updated.withInsuranceExpense(insExpense, ""))
    }

    @Test
    fun multipleLineItemsSumAndRoundTripThroughNotes() {
        val items = listOf(
            CostLineItem("Engine oil", 2800.0),
            CostLineItem("Oil filter", 450.0),
            CostLineItem("Service labour", 1250.0)
        )
        assertEquals(4500.0, sumCostLineItems(items), 0.001)

        val merged = mergeLineItemsIntoNotes("Paid via UPI", items)
        val (parsed, remainingNotes) = parseLineItemsFromNotes(merged)
        assertEquals("Paid via UPI", remainingNotes)
        assertEquals(3, parsed.size)
        assertEquals("Engine oil", parsed[0].name)
        assertEquals(2800.0, parsed[0].amount, 0.001)
        assertEquals(4500.0, sumCostLineItems(parsed), 0.001)
    }
}
