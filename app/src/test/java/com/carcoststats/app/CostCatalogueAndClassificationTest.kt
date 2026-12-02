package com.carcoststats.app

import com.carcoststats.app.data.AccountingClassification
import com.carcoststats.app.data.BackupJsonHelper
import com.carcoststats.app.data.CarProfile
import com.carcoststats.app.data.CatalogueMainCategory
import com.carcoststats.app.data.CostCatalogue
import com.carcoststats.app.data.DateRange
import com.carcoststats.app.data.ExpenseCategory
import com.carcoststats.app.data.ExpenseLog
import com.carcoststats.app.data.FuelLog
import com.carcoststats.app.data.TransactionPurpose
import com.carcoststats.app.data.VehicleBackup
import com.carcoststats.app.data.VehicleCostCalculator
import com.carcoststats.app.data.VehicleCostOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CostCatalogueAndClassificationTest {

    private val today = LocalDate.parse("2026-12-02")

    @Test
    fun all21MainCategoriesPresentAndNoDuplicateIds() {
        assertEquals(21, CatalogueMainCategory.entries.size)
        val ids = CostCatalogue.ITEMS.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        CatalogueMainCategory.entries.forEach { cat ->
            assertTrue("Category ${cat.label} has no items", CostCatalogue.itemsForCategory(cat).isNotEmpty())
        }
    }

    @Test
    fun replacementVsUpgradePurposeChangesClassification() {
        val cam = CostCatalogue.byId("acc_reverse_cam")!!
        assertTrue(cam.requiresPurposePrompt)

        val asReplacement = CostCatalogue.resolvePurpose(cam, TransactionPurpose.REPLACEMENT_REPAIR)
        assertEquals(AccountingClassification.RUNNING_COST, asReplacement.accountingClass)
        assertEquals(ExpenseCategory.SPARES, asReplacement.legacyCategory)

        val asUpgrade = CostCatalogue.resolvePurpose(cam, TransactionPurpose.UPGRADE_ADDITION)
        assertEquals(AccountingClassification.OWNERSHIP_COST, asUpgrade.accountingClass)
        assertEquals(ExpenseCategory.ACCESSORIES, asUpgrade.legacyCategory)
    }

    @Test
    fun searchSupportsAliasesCaseInsensitiveAndPartialWords() {
        val ppf = CostCatalogue.search("PPF")
        assertTrue(ppf.any { it.id == "wash_ppf" })

        val puc = CostCatalogue.search("pollution")
        assertTrue(puc.any { it.id == "doc_puc" })

        val fastag = CostCatalogue.search("fastag top")
        assertTrue(fastag.any { it.id == "doc_fastag_topup" })

        val brakePad = CostCatalogue.search("brk pad".replace("brk", "brake"))
        assertTrue(brakePad.any { it.id == "brk_pads" })
    }

    @Test
    fun fastagRechargeIsExcludedWhileTollDeductionIsRunningCost() {
        val profile = CarProfile(purchaseDate = "2025-01-01", exShowroomPrice = 1_000_000.0, estimatedResaleValue = 900_000.0)
        val fuels = listOf(FuelLog(date = "2026-06-01", odometerKm = 10_000, liters = 100.0, totalCost = 10_000.0))
        val fastagTopUp = ExpenseLog(
            date = "2026-06-02", odometerKm = 10_000, category = ExpenseCategory.OTHER,
            title = "FASTag recharge", cost = 2_000.0,
            catalogueItemId = "doc_fastag_topup",
            catalogueMainCategory = CatalogueMainCategory.DOCUMENTS_COMPLIANCE.label,
            catalogueSubcategory = "FASTag recharge",
            accountingClass = AccountingClassification.EXCLUDED_NON_VEHICLE.name
        )
        val actualToll = ExpenseLog(
            date = "2026-06-05", odometerKm = 10_000, category = ExpenseCategory.TOLL,
            title = "Toll", cost = 450.0,
            catalogueItemId = "trip_toll",
            catalogueMainCategory = CatalogueMainCategory.TRIP_EXPENSES.label,
            catalogueSubcategory = "Toll",
            accountingClass = AccountingClassification.RUNNING_COST.name
        )

        val s = VehicleCostCalculator.calculate(profile, fuels, listOf(fastagTopUp, actualToll), today = today)
        assertEquals(10_450.0, s.runningCost, 0.01)
        assertEquals(2_000.0, s.excludedCost, 0.01)
        // FASTag top-up must NOT be in TCO or Net Ownership Cost
        assertEquals(110_450.0, s.tco, 0.01)
        assertEquals(110_450.0, s.netOwnershipCost, 0.01)
    }

    @Test
    fun incomeRecoveriesReduceNetOwnershipOnlyWithoutTouchingRunningOrTco() {
        val profile = CarProfile(purchaseDate = "2025-01-01", exShowroomPrice = 800_000.0, estimatedResaleValue = 700_000.0)
        val fuels = listOf(FuelLog(date = "2026-06-01", odometerKm = 5_000, liters = 100.0, totalCost = 10_000.0))
        val warrantyRefund = ExpenseLog(
            date = "2026-07-01", odometerKm = 5_000, category = ExpenseCategory.OTHER,
            title = "Manufacturer warranty reimbursement", cost = 3_500.0,
            catalogueItemId = "inc_mfg_warranty",
            catalogueMainCategory = CatalogueMainCategory.INCOME_RECOVERIES.label,
            catalogueSubcategory = "Manufacturer warranty reimbursement",
            accountingClass = AccountingClassification.INCOME_RECOVERY.name
        )
        val food = ExpenseLog(
            date = "2026-07-02", odometerKm = 5_000, category = ExpenseCategory.FOOD,
            title = "Food during trip", cost = 1_200.0,
            catalogueItemId = "trip_food",
            accountingClass = AccountingClassification.EXCLUDED_NON_VEHICLE.name
        )

        val s = VehicleCostCalculator.calculate(profile, fuels, listOf(warrantyRefund, food), today = today)
        assertEquals(10_000.0, s.runningCost, 0.01)
        assertEquals(110_000.0, s.tco, 0.01)
        assertEquals(3_500.0, s.recoveryIncome, 0.01)
        assertEquals(1_200.0, s.excludedCost, 0.01)
        assertEquals(106_500.0, s.netOwnershipCost, 0.01)
        assertEquals(2.0, s.runningCostPerKm!!, 0.001)
        assertEquals(21.3, s.netOwnershipCostPerKm!!, 0.001)
        assertEquals(22.0, s.tcoPerKm!!, 0.001)
    }

    @Test
    fun legacyExpenseClassificationAndZeroDistanceSafety() {
        val legacyService = ExpenseLog(date = "2026-01-01", odometerKm = 0, category = ExpenseCategory.SERVICE, title = "Service", cost = 5_000.0)
        val legacyInsurance = ExpenseLog(date = "2026-01-01", odometerKm = 0, category = ExpenseCategory.INSURANCE, title = "Ins", cost = 15_000.0)
        val legacyFood = ExpenseLog(date = "2026-01-01", odometerKm = 0, category = ExpenseCategory.FOOD, title = "Lunch", cost = 500.0)

        assertEquals(AccountingClassification.RUNNING_COST, VehicleCostCalculator.classifyExpense(legacyService))
        assertEquals(AccountingClassification.OWNERSHIP_COST, VehicleCostCalculator.classifyExpense(legacyInsurance))
        assertEquals(AccountingClassification.EXCLUDED_NON_VEHICLE, VehicleCostCalculator.classifyExpense(legacyFood))

        val s = VehicleCostCalculator.calculate(CarProfile(purchaseDate = "2026-01-01"), emptyList(), listOf(legacyService), today = today)
        assertEquals(0, s.distanceKm)
        assertNull(s.runningCostPerKm)
        assertNull(s.netOwnershipCostPerKm)
        assertNull(s.tcoPerKm)
    }

    @Test
    fun catalogueFieldsRoundTripInBackupJson() {
        val exp = ExpenseLog(
            date = "2026-08-01", odometerKm = 4000, category = ExpenseCategory.SPARES,
            title = "Brake pads", cost = 3200.0,
            catalogueItemId = "brk_pads",
            catalogueMainCategory = "Brakes",
            catalogueSubcategory = "Brake pads",
            accountingClass = AccountingClassification.RUNNING_COST.name,
            transactionPurpose = TransactionPurpose.REPLACEMENT_REPAIR.name
        )
        val json = BackupJsonHelper.vehiclesToJsonString(
            listOf(VehicleBackup(CarProfile(name = "Seltos"), emptyList(), listOf(exp), emptyList()))
        )
        val restored = BackupJsonHelper.parseBackup(json).payload.vehicles[0].expenseLogs.single()
        assertEquals("brk_pads", restored.catalogueItemId)
        assertEquals("Brakes", restored.catalogueMainCategory)
        assertEquals("Brake pads", restored.catalogueSubcategory)
        assertEquals(AccountingClassification.RUNNING_COST.name, restored.accountingClass)
        assertEquals(TransactionPurpose.REPLACEMENT_REPAIR.name, restored.transactionPurpose)
    }
}
