package com.carcoststats.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListSortTest {

    private fun expense(
        id: Long,
        date: String,
        cost: Double,
        category: ExpenseCategory = ExpenseCategory.SERVICE,
        mainCat: String = ""
    ) = ExpenseLog(
        id = id,
        date = date,
        odometerKm = 1000,
        category = category,
        title = "Item $id",
        cost = cost,
        catalogueMainCategory = mainCat
    )

    private fun fuel(
        id: Long,
        date: String,
        odometerKm: Int,
        liters: Double,
        totalCost: Double
    ) = FuelLogWithEconomy(
        log = FuelLog(
            id = id,
            date = date,
            odometerKm = odometerKm,
            liters = liters,
            totalCost = totalCost
        ),
        distanceSincePreviousKm = null,
        economyKmPerLiter = null
    )

    @Test
    fun sortOrderDateFlags() {
        assertTrue(SortOrder.NEWEST.isDateSorted)
        assertTrue(SortOrder.OLDEST.isDateSorted)
        assertFalse(SortOrder.HIGHEST_COST.isDateSorted)
        assertFalse(SortOrder.LOWEST_COST.isDateSorted)

        assertTrue(CostSortOrder.NEWEST.isDateSorted)
        assertTrue(CostSortOrder.OLDEST.isDateSorted)
        assertFalse(CostSortOrder.BY_CATEGORY.isDateSorted)

        assertTrue(FuelSortOrder.NEWEST.isDateSorted)
        assertTrue(FuelSortOrder.OLDEST.isDateSorted)
        assertFalse(FuelSortOrder.PRICE_PER_LITRE.isDateSorted)
    }

    @Test
    fun sortExpensesBySortOrder() {
        val a = expense(1, "2026-09-01", 500.0, ExpenseCategory.TOLL, "Travel & Tolls")
        val b = expense(2, "2026-10-15", 100.0, ExpenseCategory.PARKING, "Travel & Tolls")
        val c = expense(3, "2026-10-01", 2500.0, ExpenseCategory.SERVICE, "Maintenance & Service")
        val input = listOf(a, b, c)

        assertEquals(listOf(2L, 3L, 1L), sortExpenses(input, SortOrder.NEWEST).map { it.id })
        assertEquals(listOf(1L, 3L, 2L), sortExpenses(input, SortOrder.OLDEST).map { it.id })
        assertEquals(listOf(3L, 1L, 2L), sortExpenses(input, SortOrder.HIGHEST_COST).map { it.id })
        assertEquals(listOf(2L, 1L, 3L), sortExpenses(input, SortOrder.LOWEST_COST).map { it.id })
    }

    @Test
    fun sortExpensesByCategoryGroupsAlphabeticallyNewestFirstWithinCategory() {
        val a = expense(1, "2026-09-01", 500.0, mainCat = "Travel & Tolls")
        val b = expense(2, "2026-10-15", 100.0, mainCat = "Travel & Tolls")
        val c = expense(3, "2026-10-01", 2500.0, mainCat = "Maintenance & Service")
        val sorted = sortExpenses(listOf(a, b, c), CostSortOrder.BY_CATEGORY)
        assertEquals(listOf(3L, 2L, 1L), sorted.map { it.id })
    }

    @Test
    fun costCategoryChipsAreSortedBySpendDescendingWithCounts() {
        val logs = listOf(
            expense(1, "2026-10-01", 200.0, mainCat = "Tolls"),
            expense(2, "2026-10-02", 300.0, mainCat = "Tolls"),
            expense(3, "2026-10-03", 1200.0, mainCat = "Service"),
            expense(4, "2026-10-04", 50.0, mainCat = "Parking")
        )
        val chips = costCategoryChips(logs) { it.catalogueMainCategory }
        assertEquals(listOf("Service", "Tolls", "Parking"), chips.map { it.label })
        assertEquals(listOf(1, 2, 1), chips.map { it.count })
        assertEquals(1200.0, chips[0].totalSpend, 0.001)
        assertEquals(500.0, chips[1].totalSpend, 0.001)
    }

    @Test
    fun sortFuelLogsCoversAllOrdersAndPricePerLitre() {
        val f1 = fuel(1, "2026-09-01", 1000, 10.0, 1000.0) // 100/L
        val f2 = fuel(2, "2026-10-10", 1500, 20.0, 1800.0) // 90/L
        val f3 = fuel(3, "2026-10-05", 1300, 5.0, 550.0)   // 110/L
        val input = listOf(f1, f2, f3)

        assertEquals(listOf(2L, 3L, 1L), sortFuelLogs(input, SortOrder.NEWEST).map { it.log.id })
        assertEquals(listOf(1L, 3L, 2L), sortFuelLogs(input, SortOrder.OLDEST).map { it.log.id })
        assertEquals(listOf(2L, 1L, 3L), sortFuelLogs(input, SortOrder.HIGHEST_COST).map { it.log.id })
        assertEquals(listOf(3L, 1L, 2L), sortFuelLogs(input, SortOrder.LOWEST_COST).map { it.log.id })
        assertEquals(listOf(3L, 1L, 2L), sortFuelLogs(input, FuelSortOrder.PRICE_PER_LITRE).map { it.log.id })
    }

    @Test
    fun orderVehiclesLastUsedFirstPlacesActiveAndRecentFirst() {
        val vehicles = listOf(
            CarProfile(id = 1, name = "Swift"),
            CarProfile(id = 2, name = "Creta"),
            CarProfile(id = 3, name = "Nexon")
        )
        val ordered = orderVehiclesLastUsedFirst(
            vehicles = vehicles,
            activeVehicleId = 3L,
            recentOrder = listOf(3L, 2L)
        )
        assertEquals(listOf(3L, 2L, 1L), ordered.map { it.id })
    }
}
