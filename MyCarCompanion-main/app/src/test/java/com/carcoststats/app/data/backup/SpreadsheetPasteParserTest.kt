package com.carcoststats.app.data.backup

import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.FuelType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class SpreadsheetPasteParserTest {

    @Test
    fun parsesTabDelimitedWithDdMmYyyyAndOptionalStation() {
        val raw = """
            Date	Odometer	Litres	Total Cost	Station
            01/03/2026	10000	30.0	3000	Shell
            15/03/2026	10450	30.0	3150
        """.trimIndent()
        val res = SpreadsheetPasteParser.parse(
            rawText = raw,
            fuelType = FuelType.PETROL,
            today = LocalDate.parse("2026-04-01"),
            defaultLocale = Locale.UK
        )
        assertEquals('	', res.delimiter)
        assertTrue(res.skippedHeader)
        assertEquals(2, res.validCount)
        assertEquals(0, res.errorCount)
        assertEquals("2026-03-01", res.rows[0].date)
        assertEquals("Shell", res.rows[0].station)
        assertEquals("2026-03-15", res.rows[1].date)
        assertEquals("", res.rows[1].station)
    }

    @Test
    fun autoDetectsSemicolonAndMmDdYyyyWhenDayExceeds12() {
        val raw = """
            03/15/2026;12000;40;4000;HP
            03/25/2026;12400;35;3500;BP
        """.trimIndent()
        val res = SpreadsheetPasteParser.parse(raw, today = LocalDate.parse("2026-04-01"))
        assertEquals(';', res.delimiter)
        assertEquals(2, res.validCount)
        assertEquals("2026-03-15", res.rows[0].date)
        assertEquals("2026-03-25", res.rows[1].date)
    }

    @Test
    fun invalidRowsHavePerRowErrorsWhileValidRowsImport() {
        val raw = """
            2026-03-01,10000,30,3000,IOCL
            bad-date,10400,25,2500,Shell
            2026-03-20,10800,0,1000,HP
            2026-03-25,11200,32,3200
        """.trimIndent()
        val res = SpreadsheetPasteParser.parse(raw, today = LocalDate.parse("2026-04-01"))
        assertEquals(',', res.delimiter)
        assertEquals(2, res.validCount)
        assertEquals(2, res.errorCount)
        assertNotNull(res.rows[1].error)
        assertNull(res.rows[1].log)
        assertNotNull(res.rows[2].error)
        assertEquals(listOf("2026-03-01", "2026-03-25"), res.validLogs.map { it.date })
    }

    @Test
    fun fuelSanityFlagsSuspiciousRowsWithoutBlockingImport() {
        val existing = listOf(FuelLog(date = "2026-03-10", odometerKm = 15000, liters = 30.0, totalCost = 3000.0))
        val raw = """
            2026-03-20,14500,45.0,675,Home AC
        """.trimIndent()
        val res = SpreadsheetPasteParser.parse(
            rawText = raw,
            fuelType = FuelType.EV,
            existingLogs = existing,
            today = LocalDate.parse("2026-04-01")
        )
        assertEquals(1, res.validCount)
        assertEquals(1, res.warningCount)
        assertTrue(res.rows[0].warnings.any { it.contains("lower than your previous entry") })
        assertTrue(res.validLogs[0].isKwh)
    }
}
