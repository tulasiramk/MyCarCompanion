package com.carcoststats.app.data.catalogue

import com.carcoststats.app.data.catalogue.AccountingClassification
import com.carcoststats.app.data.backup.BackupJsonHelper
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.data.catalogue.CatalogueMainCategory
import com.carcoststats.app.data.catalogue.CostCatalogue
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.catalogue.TransactionPurpose
import com.carcoststats.app.data.catalogue.TransactionType
import com.carcoststats.app.data.backup.VehicleBackup
import com.carcoststats.app.domain.costs.VehicleCostCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import com.carcoststats.app.data.trips.Trip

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
        assertEquals(30, CostCatalogue.SUBCATEGORIES.size)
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

    @Test
    fun fastagAccountFeesTollDeductionsDepositAndRefundFollowAccountingRules() {
        val fastagSubs = CostCatalogue.itemsForSubcategory(CatalogueMainCategory.DOCUMENTS_INSURANCE, "9.3")
        assertEquals(11, fastagSubs.size)

        listOf(
            "fastag_issuance_fee",
            "fastag_replacement",
            "fastag_activation_fee",
            "fastag_annual_fee",
            "fastag_service_fee",
            "fastag_administrative_fee"
        ).forEach { id ->
            val item = CostCatalogue.byId(id)!!
            assertEquals("9.3", item.subcategoryCode)
            assertEquals("FASTag & Account Services", item.subcategory)
            assertEquals(AccountingClassification.RUNNING_COST, item.accountingClass)
        }

        val deposit = CostCatalogue.byId("fastag_security_deposit")!!
        val refund = CostCatalogue.byId("fastag_wallet_refund")!!
        val topUp = CostCatalogue.byId("fastag_wallet_top_up")!!
        assertEquals(AccountingClassification.EXCLUDED_NON_VEHICLE, deposit.accountingClass)
        assertEquals(AccountingClassification.EXCLUDED_NON_VEHICLE, refund.accountingClass)
        assertEquals(AccountingClassification.EXCLUDED_NON_VEHICLE, topUp.accountingClass)

        val profile = CarProfile(id = 1L, name = "My Seltos", purchaseDate = "2026-01-01", exShowroomPrice = 100_000.0)
        val fuels = listOf(FuelLog(date = "2026-06-01", odometerKm = 10_000, liters = 50.0, totalCost = 5_000.0))
        val expenses = listOf(
            ExpenseLog(date = "2026-06-02", odometerKm = 10_000, category = ExpenseCategory.OTHER, title = "FASTag recharge", cost = 2_000.0, catalogueItemId = "fastag_recharge", catalogueMainCategory = CatalogueMainCategory.DOCUMENTS_INSURANCE.label, catalogueSubcategory = "FASTag & Account Services", accountingClass = AccountingClassification.EXCLUDED_NON_VEHICLE.name),
            ExpenseLog(date = "2026-06-03", odometerKm = 10_100, category = ExpenseCategory.TOLL, title = "FASTag toll deduction", cost = 1_500.0, catalogueItemId = "fastag_toll_deduction", catalogueMainCategory = CatalogueMainCategory.TOLL_PARKING_CHARGES.label, catalogueSubcategory = "Toll Charges", accountingClass = AccountingClassification.RUNNING_COST.name),
            ExpenseLog(date = "2026-06-04", odometerKm = 10_100, category = ExpenseCategory.OTHER, title = "FASTag security deposit", cost = 500.0, catalogueItemId = "fastag_security_deposit", catalogueMainCategory = CatalogueMainCategory.DOCUMENTS_INSURANCE.label, catalogueSubcategory = "FASTag & Account Services", accountingClass = AccountingClassification.EXCLUDED_NON_VEHICLE.name),
            ExpenseLog(date = "2026-06-05", odometerKm = 10_100, category = ExpenseCategory.OTHER, title = "FASTag wallet refund", cost = 300.0, catalogueItemId = "fastag_wallet_refund", catalogueMainCategory = CatalogueMainCategory.DOCUMENTS_INSURANCE.label, catalogueSubcategory = "FASTag & Account Services", accountingClass = AccountingClassification.EXCLUDED_NON_VEHICLE.name)
        )
        val s = VehicleCostCalculator.calculate(profile, fuels, expenses, today = today)
        assertEquals(6_500.0, s.runningCost, 0.01) // 5000 fuel + 1500 toll deduction
        assertEquals(0.0, s.recoveryIncome, 0.01) // wallet refund is NOT income
        assertEquals(2_800.0, s.excludedCost, 0.01) // 2000 recharge + 500 deposit + 300 refund
    }
}
