package com.carcoststats.app.data.backup

import com.carcoststats.app.data.model.CostSortOrder
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.FuelLogWithEconomy
import com.carcoststats.app.data.model.FuelSortOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FilteredCsvExportTest {

    private val today = LocalDate.of(2026, 10, 20)

    @Test
    fun filteredExpenseExportRespectsQueryRangeCategorySortAndDefusesFormulas() {
        val logs = listOf(
            ExpenseLog(
                id = 1,
                date = "2026-10-05",
                odometerKm = 12000,
                category = ExpenseCategory.SERVICE,
                title = "=SUM(A1:A2)",
                cost = 1500.0,
                vendor = "Bosch",
                catalogueMainCategory = "Maintenance & Service"
            ),
            ExpenseLog(
                id = 2,
                date = "2026-10-15",
                odometerKm = 12200,
                category = ExpenseCategory.SERVICE,
                title = "Oil filter",
                cost = 800.0,
                vendor = "Bosch",
                catalogueMainCategory = "Maintenance & Service"
            ),
            ExpenseLog(
                id = 3,
                date = "2025-05-01",
                odometerKm = 5000,
                category = ExpenseCategory.TOLL,
                title = "Old toll",
                cost = 200.0,
                vendor = "NHAI",
                catalogueMainCategory = "Travel & Tolls"
            )
        )

        val csv = FilteredCsvExport.filterAndExportExpenses(
            logs = logs,
            query = "bosch",
            range = DateRange.DAYS_30,
            selectedCategory = "Maintenance & Service",
            sortOrder = CostSortOrder.LOWEST_COST,
            currencySymbol = "₹",
            today = today
        )

        val lines = csv.trimEnd().lines()
        assertEquals(3, lines.size) // header + 2 matching rows
        assertTrue(lines[0].startsWith("Type,Date,OdometerKm,CategoryOrStation,TitleOrNotes,Liters,Cost(₹),"))
        // Sorted lowest cost first: 800 before 1500
        assertTrue(lines[1].contains("\"Oil filter\""))
        assertTrue(lines[1].contains(",800,"))
        // Formula defused with leading apostrophe
        assertTrue(lines[2].contains("\"'=SUM(A1:A2)\""))
        assertFalse(csv.contains("Old toll"))
    }

    @Test
    fun filteredFuelExportRespectsQueryRangeSortAndEscaping() {
        val logs = listOf(
            FuelLogWithEconomy(
                log = FuelLog(
                    id = 1,
                    date = "2026-10-01",
                    odometerKm = 10000,
                    liters = 20.0,
                    totalCost = 2000.0,
                    station = "HP, \"Main\"",
                    notes = "Line1\nLine2",
                    isFullTank = true
                ),
                distanceSincePreviousKm = 300,
                economyKmPerLiter = 15.0
            ),
            FuelLogWithEconomy(
                log = FuelLog(
                    id = 2,
                    date = "2026-10-18",
                    odometerKm = 10400,
                    liters = 10.0,
                    totalCost = 1100.0,
                    station = "HP Highway",
                    notes = "+promo",
                    isFullTank = false,
                    missedBefore = true
                ),
                distanceSincePreviousKm = null,
                economyKmPerLiter = null
            ),
            FuelLogWithEconomy(
                log = FuelLog(
                    id = 3,
                    date = "2025-01-10",
                    odometerKm = 2000,
                    liters = 30.0,
                    totalCost = 3000.0,
                    station = "HP Old"
                ),
                distanceSincePreviousKm = null,
                economyKmPerLiter = null
            )
        )

        val csv = FilteredCsvExport.filterAndExportFuel(
            logs = logs,
            query = "HP",
            range = DateRange.DAYS_30,
            sortOrder = FuelSortOrder.PRICE_PER_LITRE,
            currencySymbol = "₹",
            isElectric = false,
            today = today
        )

        val lines = csv.trimEnd().lines()
        assertEquals(3, lines.size) // header + 2 rows in last 30 days
        assertTrue(lines[0].contains(",Liters,Cost(₹),"))
        // Row 1 is id=2 (110/L > 100/L), with '+' formula defused
        assertTrue(lines[1].contains("\"'+promo\""))
        assertTrue(lines[1].endsWith(",0,1"))
        // Row 2 is id=1, with quotes escaped and newline flattened
        assertTrue(lines[2].contains("\"HP, \"\"Main\"\"\""))
        assertTrue(lines[2].contains("\"Line1 Line2\""))
        assertFalse(csv.contains("HP Old"))
    }
}
