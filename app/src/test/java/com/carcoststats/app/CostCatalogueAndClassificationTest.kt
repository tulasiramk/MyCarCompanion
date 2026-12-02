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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CostCatalogueAndClassificationTest {

    private val today = LocalDate.parse("2026-12-02")

    @Test
    fun exactTenMainCategoriesInOrderAndNoUnwantedCategories() {
        val expected = listOf(
            "Maintenance & Servicing",
            "Mechanical Parts & Repairs",
            "Tyres & Wheels",
            "Electrical, Electronics & AC",
            "Body, Glass & Interior",
            "Accessories & Upgrades",
            "Cleaning & Detailing",
            "Vehicle Services & Emergency",
            "Documents & Insurance",
            "Road, Toll, Parking & Trip Vehicle Charges"
        )
        assertEquals(expected, CatalogueMainCategory.entries.map { it.label })
        assertEquals(29, CostCatalogue.SUBCATEGORIES.size)
        val labels = CatalogueMainCategory.entries.map { it.label }.toSet()
        assertFalse("Fuel & Energy" in labels)
        assertFalse("Ownership/Financial Costs" in labels)
        assertFalse("Trips/Usage Expenses" in labels)
        assertFalse("Trips & Usage Expenses" in labels)
    }

    @Test
    fun hierarchicalSubcategoryAndItemFilteringWorks() {
        val tollSubs = CostCatalogue.subcategoriesFor(CatalogueMainCategory.TOLL_PARKING_CHARGES)
        assertEquals(listOf("10.1", "10.2", "10.3", "10.4", "10.5"), tollSubs.map { it.code })
        val ferryBorderItems = CostCatalogue.itemsForSubcategory(CatalogueMainCategory.TOLL_PARKING_CHARGES, "10.3")
        assertEquals(
            listOf("Ferry charges", "Vehicle ferry charges", "State border fee", "Entry fee", "Road permit fee", "Congestion charge"),
            ferryBorderItems.map { it.name }
        )
        assertEquals(AccountingClassification.OWNERSHIP_COST, CostCatalogue.byId("road_permit_fee")!!.accountingClass)
        assertEquals(AccountingClassification.RUNNING_COST, CostCatalogue.byId("highway_parking")!!.accountingClass)
        val breakdownTaxi = CostCatalogue.byId("taxi_alternate_transport_breakdown")!!
        assertEquals("10.4", breakdownTaxi.subcategoryCode)
        assertEquals(AccountingClassification.BREAKDOWN_ALTERNATE_TRANSPORT, breakdownTaxi.accountingClass)
        assertEquals(7, CostCatalogue.itemsForSubcategory(CatalogueMainCategory.TOLL_PARKING_CHARGES, "10.5").size)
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
        assertTrue(CostCatalogue.search("puc").any { it.id == "puc_certificate" })
        assertTrue(CostCatalogue.search("fastag").any { it.id == "fastag_recharge" })
        assertTrue(CostCatalogue.search("brake pad").any { it.id == "brake_pads" })
        assertTrue(CostCatalogue.search("silencer").any { it.id == "muffler" })
    }

    @Test
    fun insuranceIsOwnershipCostAndFastagRechargeIsExcluded() {
        val ins = CostCatalogue.byId("comprehensive_insurance")!!
        assertEquals(AccountingClassification.OWNERSHIP_COST, ins.accountingClass)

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
            title = "Highway toll", cost = 450.0,
            catalogueItemId = "highway_toll",
            catalogueMainCategory = CatalogueMainCategory.TOLL_PARKING_CHARGES.label,
            catalogueSubcategory = "Toll Charges",
            accountingClass = AccountingClassification.RUNNING_COST.name
        )
        val insExp = ExpenseLog(
            date = "2026-06-06", odometerKm = 10_000, category = ExpenseCategory.INSURANCE,
            title = "Comprehensive insurance", cost = 25_000.0,
            catalogueItemId = ins.id,
            catalogueMainCategory = ins.mainCategory.label,
            catalogueSubcategory = ins.subcategory,
            accountingClass = ins.accountingClass.name
        )

        val s = VehicleCostCalculator.calculate(profile, fuels, listOf(fastagTopUp, actualToll, insExp), today = today)
        assertEquals(10_450.0, s.runningCost, 0.01)
        assertEquals(25_000.0, s.insuranceCost, 0.01)
        assertEquals(2_000.0, s.excludedCost, 0.01)
        assertEquals(135_450.0, s.tco, 0.01)
        assertEquals(135_450.0, s.netOwnershipCost, 0.01)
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
            catalogueMainCategory = "Mechanical Parts & Repairs",
            catalogueSubcategory = "Braking System",
            accountingClass = AccountingClassification.RUNNING_COST.name,
            transactionPurpose = TransactionPurpose.REPLACEMENT_REPAIR.name
        )
        val json = BackupJsonHelper.vehiclesToJsonString(
            listOf(VehicleBackup(CarProfile(name = "Seltos"), emptyList(), listOf(exp), emptyList()))
        )
        val restored = BackupJsonHelper.parseBackup(json).payload.vehicles[0].expenseLogs.single()
        assertEquals("brake_pads", restored.catalogueItemId)
        assertEquals("Mechanical Parts & Repairs", restored.catalogueMainCategory)
        assertEquals("Braking System", restored.catalogueSubcategory)
        assertEquals(AccountingClassification.RUNNING_COST.name, restored.accountingClass)
        assertEquals(TransactionPurpose.REPLACEMENT_REPAIR.name, restored.transactionPurpose)
    }
}
