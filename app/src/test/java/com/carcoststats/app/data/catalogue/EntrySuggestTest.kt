package com.carcoststats.app.data.catalogue

import com.carcoststats.app.data.catalogue.AccountingClassification
import com.carcoststats.app.data.catalogue.CostCatalogue
import com.carcoststats.app.data.catalogue.EntrySuggest
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.db.ExpenseMigration
import com.carcoststats.app.data.catalogue.NewExpense
import com.carcoststats.app.data.catalogue.QUICK_ENTRY_CHIPS
import com.carcoststats.app.data.catalogue.TRIP_PERSONAL_LABEL
import com.carcoststats.app.data.catalogue.TransactionPurpose
import com.carcoststats.app.data.catalogue.expenseGroupLabel
import com.carcoststats.app.data.catalogue.insuranceEndDateForEdit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EntrySuggestTest {

    private fun log(cat: ExpenseCategory, main: String = "") =
        ExpenseLog(date = "2026-10-01", odometerKm = 0, category = cat, title = "x", cost = 10.0, catalogueMainCategory = main)

    @Test fun everyQuickChipResolvesToAChoice() {
        QUICK_ENTRY_CHIPS.forEach { chip ->
            val c = EntrySuggest.choiceFromChip(chip)
            assertNotNull("chip ${chip.label} must resolve", c)
            if (chip.itemId != null) assertNotNull("catalogue item ${chip.itemId} must exist", CostCatalogue.byId(chip.itemId))
        }
    }

    @Test fun tollChipIsATollWithCatalogueClassification() {
        val c = EntrySuggest.choiceFromChip(QUICK_ENTRY_CHIPS.first { it.label == "Toll" })!!
        assertEquals(ExpenseCategory.TOLL, c.category)
        assertEquals("highway_toll", c.catalogueItemId)
        assertTrue(c.catalogueMainCategory.isNotBlank())
        assertTrue(c.accountingClass.isNotBlank())
    }

    @Test fun foodAndStayChipsAreNotVehicleCosts() {
        val food = EntrySuggest.choiceFromChip(QUICK_ENTRY_CHIPS.first { it.label == "Food" })!!
        val stay = EntrySuggest.choiceFromChip(QUICK_ENTRY_CHIPS.first { it.label == "Stay" })!!
        assertEquals(ExpenseCategory.FOOD, food.category)
        assertEquals(ExpenseCategory.ACCOMMODATION, stay.category)
        assertEquals(AccountingClassification.EXCLUDED_NON_VEHICLE.name, food.accountingClass)
        assertEquals("", food.catalogueItemId)
        assertNull(food.selection)
    }

    @Test fun suggestPutsExactAndPrefixMatchesFirst() {
        val hits = EntrySuggest.suggest("periodic service")
        assertTrue(hits.isNotEmpty())
        assertEquals("periodic_service", hits.first().id)
        assertTrue(EntrySuggest.suggest("toll").isNotEmpty())
        assertTrue(EntrySuggest.suggest("   ").isEmpty())
        assertTrue(EntrySuggest.suggest("zzzzqqqq").isEmpty())
        assertTrue(EntrySuggest.suggest("toll", limit = 3).size <= 3)
    }

    @Test fun suggestIsCaseInsensitive() {
        assertEquals(EntrySuggest.suggest("OIL CHANGE").map { it.id }, EntrySuggest.suggest("oil change").map { it.id })
    }

    @Test fun repairOrUpgradeItemsStartAsRepairAndCanSwitch() {
        val item = CostCatalogue.ITEMS.firstOrNull { it.requiresPurposePrompt } ?: return
        val start = EntrySuggest.choiceFromItem(item)
        assertTrue(start.needsPurpose)
        assertEquals(TransactionPurpose.REPLACEMENT_REPAIR, start.purpose)
        assertEquals(AccountingClassification.RUNNING_COST.name, start.accountingClass)
        val upgrade = EntrySuggest.choiceFromItem(item, TransactionPurpose.UPGRADE_ADDITION)
        assertEquals(AccountingClassification.OWNERSHIP_COST.name, upgrade.accountingClass)
        assertEquals(ExpenseCategory.ACCESSORIES, upgrade.category)
    }

    @Test fun typedTextFallsBackSensibly() {
        assertNull(EntrySuggest.choiceForTyped("   "))
        assertEquals("periodic_service", EntrySuggest.choiceForTyped("Periodic service")!!.catalogueItemId)
        val lunch = EntrySuggest.choiceForTyped("lunch at dhaba")!!
        assertEquals(ExpenseCategory.FOOD, lunch.category)
        assertEquals("lunch at dhaba", lunch.title)
        assertEquals(ExpenseCategory.ACCOMMODATION, EntrySuggest.choiceForTyped("hotel booking")!!.category)
        val other = EntrySuggest.choiceForTyped("qwertyuiop")!!
        assertEquals(ExpenseCategory.OTHER, other.category)
        assertEquals("", other.catalogueItemId)
    }

    @Test fun fallbackWordsNeedWholeWords() {
        assertNull(EntrySuggest.fallbackForText("steaming"))      // contains "tea" but is not the word
        assertEquals(ExpenseCategory.FOOD, EntrySuggest.fallbackForText("Tea"))
    }

    @Test fun builtExpenseCarriesTheChoiceAndTrip() {
        val toll = EntrySuggest.choiceFromChip(QUICK_ENTRY_CHIPS.first { it.label == "Toll" })!!
        val e: NewExpense = EntrySuggest.buildNewExpense(toll, 120.0, "2026-10-02", 10500, vendor = "  NHAI ", tripId = 7L)
        assertEquals(120.0, e.cost, 0.0001)
        assertEquals(ExpenseCategory.TOLL, e.category)
        assertEquals("NHAI", e.vendor)
        assertEquals(7L, e.tripId)
        assertEquals("", e.insuranceEndDate)
        assertEquals("highway_toll", e.catalogueItemId)
    }

    @Test fun tripDefaultsToAutomatic() {
        val c = EntrySuggest.fallbackChoice(ExpenseCategory.FOOD)
        assertEquals(-1L, EntrySuggest.buildNewExpense(c, 50.0, "2026-10-02", 0).tripId)
    }

    @Test fun insuranceGetsAOneYearCoverEnd() {
        val c = EntrySuggest.choiceFromChip(QUICK_ENTRY_CHIPS.first { it.label == "Insurance" })!!
        assertEquals(ExpenseCategory.INSURANCE, c.category)
        assertEquals("2027-03-15", EntrySuggest.buildNewExpense(c, 15000.0, "2026-03-15", 0).insuranceEndDate)
    }

    @Test fun groupLabelKeepsMealsOutOfNeedsReview() {
        assertEquals(TRIP_PERSONAL_LABEL, expenseGroupLabel(log(ExpenseCategory.FOOD)))
        assertEquals(TRIP_PERSONAL_LABEL, expenseGroupLabel(log(ExpenseCategory.ACCOMMODATION, ExpenseMigration.UNMAPPED_LABEL)))
        assertEquals(ExpenseMigration.UNMAPPED_LABEL, expenseGroupLabel(log(ExpenseCategory.OTHER)))
        assertEquals("Maintenance & Servicing", expenseGroupLabel(log(ExpenseCategory.SERVICE, "Maintenance & Servicing")))
        assertFalse(expenseGroupLabel(log(ExpenseCategory.FOOD)) == ExpenseMigration.UNMAPPED_LABEL)
    }

    @Test fun olderInsuranceEntryDoesNotShowTheCurrentDueDate() {
        assertEquals("2027-06-01", insuranceEndDateForEdit("2026-06-01", isNewestInsurance = true, vehicleDueDate = "2027-06-01"))
        assertEquals("2025-06-01", insuranceEndDateForEdit("2024-06-01", isNewestInsurance = false, vehicleDueDate = "2027-06-01"))
        assertEquals("2027-06-01", insuranceEndDateForEdit("2026-06-01", isNewestInsurance = true, vehicleDueDate = ""))
        assertEquals("", insuranceEndDateForEdit("not-a-date", isNewestInsurance = false, vehicleDueDate = "2027-06-01"))
    }
}
