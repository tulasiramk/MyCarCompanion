package com.carcoststats.app

import com.carcoststats.app.data.AccountingClassification
import com.carcoststats.app.data.BackupJsonHelper
import com.carcoststats.app.data.CarProfile
import com.carcoststats.app.data.CatalogueMainCategory
import com.carcoststats.app.data.CostCatalogue
import com.carcoststats.app.data.ExpenseCategory
import com.carcoststats.app.data.ExpenseLog
import com.carcoststats.app.data.FuelLog
import com.carcoststats.app.data.TransactionPurpose
import com.carcoststats.app.data.TransactionType
import com.carcoststats.app.data.VehicleBackup
import com.carcoststats.app.data.VehicleCostCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CostCatalogueAndClassificationTest {

    private val today = LocalDate.parse("2026-12-02")

    @Test
    fun all27MainCategoriesPresentAndNoDuplicateIds() {
        assertEquals(27, CatalogueMainCategory.entries.size)
        val ids = CostCatalogue.ITEMS.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        CatalogueMainCategory.entries.forEach { cat ->
            assertTrue("Category ${cat.label} has no items", CostCatalogue.itemsForCategory(cat).isNotEmpty())
        }
    }

    @Test
    fun replacementVsUpgradePurposeChangesClassification() {
        val cam = CostCatalogue.byId("reverse_camera_installation")!!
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
        assertTrue(CostCatalogue.search("PPF").any { it.id == "paint_protection_film" })
        assertTrue(CostCatalogue.search("injector cleaner").any { it.id == "fuel_injector_cleaner" })
        assertTrue(CostCatalogue.search("fastag").any { it.id == "fastag_recharge" })
        assertTrue(CostCatalogue.search("brake pad").any { it.id == "brake_pads" })
        assertTrue(CostCatalogue.search("silencer").any { it.id == "muffler" })
    }

    @Test
    fun fastagRechargeIsExcludedWalletTransferWhileTollIsRunningCost() {
        val fastag = CostCatalogue.byId("fastag_recharge")!!
        assertEquals(TransactionType.WALLET_TRANSFER, fastag.transactionType)
        assertEquals(AccountingClassification.EXCLUDED_NON_VEHICLE, fastag.accountingClass)

        val profile = CarProfile(purchaseDate = "2025-01-01", exShowroomPrice = 1_000_000.0, estimatedResaleValue = 900_000.0)
        val fuels = listOf(FuelLog(date = "2026-06-01", odometerKm = 10_000, liters = 100.0, totalCost = 10_000.0))
        val fastagTopUp = ExpenseLog(
            date = "2026-06-02", odometerKm = 10_000, category = ExpenseCategory.OTHER,
            title = "FASTag recharge", cost = 2_000.0,
            catalogueItemId = fastag.id,
            catalogueMainCategory = fastag.mainCategory.label,
            catalogueSubcategory = fastag.subcategory,
            accountingClass = fastag.accountingClass.name
        )
        val actualToll = ExpenseLog(
            date = "2026-06-05", odometerKm = 10_000, category = ExpenseCategory.TOLL,
            title = "Toll", cost = 450.0,
            catalogueItemId = "toll",
            catalogueMainCategory = CatalogueMainCategory.TRIP_USAGE.label,
            catalogueSubcategory = "Toll",
            accountingClass = AccountingClassification.RUNNING_COST.name
        )

        val s = VehicleCostCalculator.calculate(profile, fuels, listOf(fastagTopUp, actualToll), today = today)
        assertEquals(10_450.0, s.runningCost, 0.01)
        assertEquals(2_000.0, s.excludedCost, 0.01)
        assertEquals(110_450.0, s.tco, 0.01)
        assertEquals(110_450.0, s.netOwnershipCost, 0.01)
    }

    @Test
    fun incomeRecoveriesReduceNetOwnershipOnlyWithoutTouchingRunningOrTco() {
        val profile = CarProfile(purchaseDate = "2025-01-01", exShowroomPrice = 800_000.0, estimatedResaleValue = 700_000.0)
        val fuels = listOf(FuelLog(date = "2026-06-01", odometerKm = 5_000, liters = 100.0, totalCost = 10_000.0))
        val warrantyRefund = ExpenseLog(
            date = "2026-07-01", odometerKm = 5_000, category = ExpenseCategory.OTHER,
            title = "Warranty reimbursement", cost = 3_500.0,
            catalogueItemId = "warranty_reimbursement",
            catalogueMainCategory = CatalogueMainCategory.OWNERSHIP_FINANCIAL.label,
            catalogueSubcategory = "Warranty reimbursement",
            accountingClass = AccountingClassification.INCOME_RECOVERY.name
        )
        val food = ExpenseLog(
            date = "2026-07-02", odometerKm = 5_000, category = ExpenseCategory.FOOD,
            title = "Food during trip", cost = 1_200.0,
            catalogueItemId = "food_during_trip",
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
            catalogueItemId = "brake_pads",
            catalogueMainCategory = "Braking System",
            catalogueSubcategory = "Brake pads",
            accountingClass = AccountingClassification.RUNNING_COST.name,
            transactionPurpose = TransactionPurpose.REPLACEMENT_REPAIR.name
        )
        val json = BackupJsonHelper.vehiclesToJsonString(
            listOf(VehicleBackup(CarProfile(name = "Seltos"), emptyList(), listOf(exp), emptyList()))
        )
        val restored = BackupJsonHelper.parseBackup(json).payload.vehicles[0].expenseLogs.single()
        assertEquals("brake_pads", restored.catalogueItemId)
        assertEquals("Braking System", restored.catalogueMainCategory)
        assertEquals("Brake pads", restored.catalogueSubcategory)
        assertEquals(AccountingClassification.RUNNING_COST.name, restored.accountingClass)
        assertEquals(TransactionPurpose.REPLACEMENT_REPAIR.name, restored.transactionPurpose)
    }
}
