package com.carcoststats.app.data.backup

import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvImportTest {

    private val header = "Type,Date,OdometerKm,CategoryOrStation,TitleOrNotes,Liters,Cost,BillId,ChargerType,BatteryStart,BatteryEnd,FullTank"

    @Test
    fun amountsUnderstandThousandsAndDecimalCommas() {
        assertEquals(1234.5, CsvImport.parseAmount("1,234.50")!!, 0.0001)
        assertEquals(1234.5, CsvImport.parseAmount("1.234,50")!!, 0.0001)
        assertEquals(45.5, CsvImport.parseAmount("45,50")!!, 0.0001)
        assertEquals(12345.0, CsvImport.parseAmount("12,345")!!, 0.0001)
        assertEquals(1200.0, CsvImport.parseAmount("\u20B9 1,200")!!, 0.0001)
        assertEquals(12.0, CsvImport.parseAmount("12 L")!!, 0.0001)
        assertNull(CsvImport.parseAmount("abc"))
        assertNull(CsvImport.parseAmount(""))
    }

    @Test
    fun quotedLineBreaksStayInsideOneRecord() {
        val records = CsvImport.splitRecords("a,b\n\"x\ny\",z\r\n\n")
        assertEquals(2, records.size)
        assertTrue(records[1].contains("x y"))
    }

    @Test
    fun importsFuelAndExpensesAndKeepsFullTankFlag() {
        val csv = listOf(
            header,
            "FUEL,2026-10-01,10000,\"Shell\",\"\",30.5,3050,\"\",\"\",,,0",
            "TOLL,2026-10-02,10050,\"NH48\",\"Toll\",0,120,\"\",\"\",,,",
            "FUEL,2026-10-20,10600,\"BP\",\"\",32,3200,\"\",\"\",,,"
        ).joinToString("\n")
        val r = CsvImport.parse(csv, vehicleId = 7, isElectricDefault = false)
        assertEquals(2, r.fuel.size)
        assertEquals(1, r.expenses.size)
        assertFalse(r.fuel[0].isFullTank)
        assertTrue(r.fuel[1].isFullTank)
        assertEquals(7L, r.fuel[0].vehicleId)
        assertEquals(ExpenseCategory.TOLL, r.expenses[0].category)
        assertEquals(0, r.skippedInvalid)
    }

    @Test
    fun exportOnlyRowsAreIgnoredNotImportedAsZeroCostExpenses() {
        val csv = listOf(
            header,
            "SERVICE,2026-10-01,10000,\"Periodic service\",\"Oil change\",0,,\"\",\"\",,,",
            "DOCUMENT,2026-10-01,0,\"RC\",\"Registration\",0,,\"\",\"\",,,",
            "TRIP,2026-10-01,0,\"Goa\",\"Goa trip\",0,,\"\",\"\",,,"
        ).joinToString("\n")
        val r = CsvImport.parse(csv, 1, false)
        assertEquals(0, r.imported)
        assertEquals(3, r.ignoredRows)
    }

    @Test
    fun badDatesAndNumbersAreSkippedNotImportedAsZero() {
        val csv = listOf(
            header,
            "FUEL,not-a-date,10000,\"Shell\",\"\",30,3000",
            "FUEL,2026-10-01,10000,\"Shell\",\"\",abc,3000",
            "TOLL,2026-10-01,10000,\"x\",\"Toll\",0,",
            "FUEL,2026-10-01"
        ).joinToString("\n")
        val r = CsvImport.parse(csv, 1, false)
        assertEquals(0, r.imported)
        assertEquals(4, r.skippedInvalid)
    }

    @Test
    fun duplicatesAgainstExistingDataAndWithinTheFileAreSkipped() {
        val existingFuel = listOf(FuelLog(date = "2026-10-01", odometerKm = 10000, liters = 30.0, totalCost = 3000.0))
        val existingExpense = listOf(
            ExpenseLog(date = "2026-10-02", odometerKm = 0, category = ExpenseCategory.TOLL, title = "Toll", cost = 120.0)
        )
        val csv = listOf(
            header,
            "FUEL,2026-10-01,10000,\"Shell\",\"\",30,3000",
            "TOLL,2026-10-02,0,\"NH\",\"toll\",0,120",
            "FUEL,2026-11-01,11000,\"Shell\",\"\",31,3100",
            "FUEL,2026-11-01,11000,\"Shell\",\"\",31,3100"
        ).joinToString("\n")
        val r = CsvImport.parse(csv, 1, false, existingFuel, existingExpense)
        assertEquals(1, r.fuel.size)
        assertEquals(0, r.expenses.size)
        assertEquals(3, r.skippedDuplicates)
    }

    @Test
    fun slashDatesAreParsedConsistently() {
        val csv = listOf(
            header,
            "FUEL,25/12/2026,10000,\"Shell\",\"\",30,3000",
            "FUEL,03/01/2027,10500,\"Shell\",\"\",30,3000"
        ).joinToString("\n")
        val r = CsvImport.parse(csv, 1, false)
        assertEquals(listOf("2026-12-25", "2027-01-03"), r.fuel.map { it.date })
    }

    @Test
    fun exportHelpersFlattenBreaksDefuseFormulasAndAvoidFloatNoise() {
        assertEquals("\"a b\"", CsvImport.csvField("a\nb"))
        assertEquals("\"'=SUM(A1)\"", CsvImport.csvField("=SUM(A1)"))
        assertEquals("\"say \"\"hi\"\"\"", CsvImport.csvField("say \"hi\""))
        assertEquals("45.6", CsvImport.number(45.599999999999994))
        assertEquals("10000000", CsvImport.number(1.0E7))
        assertEquals("0", CsvImport.number(0.0))
    }
}
