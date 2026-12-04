package com.carcoststats.app.data.receipts

import com.carcoststats.app.data.receipts.ReceiptParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReceiptParserTest {
    private val today = LocalDate.parse("2026-11-29")

    private val fuelReceipt = """
        HP PETROL PUMP
        KOCHI
        GSTIN: 32ABCDE1234F1Z5
        Tel: 0484 2345678
        Date: 12/03/2026  Time: 10:45
        Vehicle No: KL07AB1234
        Product: PETROL
        Rate: 102.50
        Volume (Ltr): 30.00
        Amount: 3075.00
        Thank you
    """.trimIndent()

    private val restaurantBill = """
        Hotel Sree Krishna
        12 Mar 2026
        Item        Qty  Rate  Amt
        Masala Dosa  2   60.00  120.00
        Sub Total        1,120.00
        CGST 2.5%          28.00
        SGST 2.5%          28.00
        Grand Total      1,176.00
    """.trimIndent()

    // ---- whole receipts ----

    @Test fun fuelReceiptGivesMerchantDateTotalAndLitres() {
        val s = ReceiptParser.parse(fuelReceipt, today)
        assertEquals("HP PETROL PUMP", s.merchants.first())
        assertEquals(listOf("2026-03-12"), s.dates)
        assertEquals(3075.0, s.amounts.first(), 0.001)      // not the rate, litres or phone number
        assertEquals(listOf(30.0), s.liters)
        assertFalse(s.isEmpty)
    }

    @Test fun grandTotalBeatsSubtotalAndTaxLines() {
        val s = ReceiptParser.parse(restaurantBill, today)
        assertEquals("Hotel Sree Krishna", s.merchants.first())
        assertEquals(listOf("2026-03-12"), s.dates)
        assertEquals(1176.0, s.amounts.first(), 0.001)
    }

    @Test fun rawTextIsKeptForTheUserToCheck() {
        assertTrue(ReceiptParser.parse(fuelReceipt, today).rawText.startsWith("HP PETROL PUMP"))
    }

    // ---- OCR mistakes ----

    @Test fun lettersMistakenForDigitsAreRepaired() {
        val s = ReceiptParser.parse("Some Shop\n1O/O3/2O26\nTotal  1,2OO.OO", today)
        assertEquals(listOf("2026-03-10"), s.dates)
        assertEquals(1200.0, s.amounts.first(), 0.001)
    }

    @Test fun wordsAreNotDamagedByTheDigitFix() {
        assertEquals("Total: 450.50", ReceiptParser.fixNumericTokens("Total: 450.50"))
        assertEquals("Hello World", ReceiptParser.fixNumericTokens("Hello World"))
        assertEquals("Rs.1,200.00", ReceiptParser.fixNumericTokens("Rs.1,2OO.OO"))
        assertEquals("INR 100", ReceiptParser.fixNumericTokens("INR 1O0"))     // only the number is repaired, not the INR label
        assertEquals("III", ReceiptParser.fixNumericTokens("III"))             // no digits: not a number, left alone
    }

    @Test fun totalGluedToItsLabelStillWorks() {
        assertEquals(450.5, ReceiptParser.findAmounts("Call 9876543210\nTotal:450.50").first(), 0.001)
    }

    // ---- amounts ----

    @Test fun rupeeFormatsAreUnderstood() {
        assertEquals(850.0, ReceiptParser.findAmounts("Total Rs.850/-").first(), 0.001)
        assertEquals(1250.0, ReceiptParser.findAmounts("Net Payable \u20B9 1,250").first(), 0.001)
        assertEquals(125000.0, ReceiptParser.findAmounts("TOTAL\n1,25,000.00").first(), 0.001)   // Indian grouping, label on its own line
    }

    @Test fun phoneNumbersAndIdsAreNotAmounts() {
        assertTrue(ReceiptParser.findAmounts("Ph: 9876543210\nGSTIN 32ABCDE1234F1Z5\nInvoice No 4471").isEmpty())
    }

    @Test fun timesAndDatesAreNotAmounts() {
        assertTrue(ReceiptParser.findAmounts("12/03/2026 10:45").isEmpty())
        assertTrue(ReceiptParser.findAmounts("12 Mar 2026").isEmpty())
    }

    @Test fun atMostThreeAmountsAreOffered() {
        val text = (1..8).joinToString("\n") { "Item $it  ${it * 10}.00" }
        assertTrue(ReceiptParser.findAmounts(text).size <= 3)
    }

    // ---- dates ----

    @Test fun commonDateFormats() {
        assertEquals(listOf("2026-03-05"), ReceiptParser.findDates("Mar 5, 2026", today))
        assertEquals(listOf("2026-03-12"), ReceiptParser.findDates("2026-03-12", today))
        assertEquals(listOf("2026-04-15"), ReceiptParser.findDates("15.04.26", today))
        assertEquals(listOf("2026-01-07"), ReceiptParser.findDates("Date 7-Jan-26", today))
        assertEquals(listOf("2026-04-05"), ReceiptParser.findDates("5th April 2026", today))
    }

    @Test fun dayFirstButMonthFirstIsAcceptedWhenOnlyThatMakesSense() {
        assertEquals(listOf("2026-03-04"), ReceiptParser.findDates("04/03/2026", today))   // 4 March (day first)
        assertEquals(listOf("2026-03-25"), ReceiptParser.findDates("03/25/2026", today))   // cannot be day 25 month 3? it is month 25 -> swapped
    }

    @Test fun impossibleOrFutureDatesAreIgnored() {
        assertTrue(ReceiptParser.findDates("31/02/2026", today).isEmpty())
        assertTrue(ReceiptParser.findDates("01/01/2030", today).isEmpty())
        assertTrue(ReceiptParser.findDates("12/03/1985", today).isEmpty())
    }

    @Test fun datesComeBackInOrderOfAppearance() {
        assertEquals(listOf("2026-03-01", "2026-03-15"), ReceiptParser.findDates("Billed 01/03/2026 due 15/03/2026", today))
    }

    // ---- merchants ----

    @Test fun headersAndContactLinesAreNotMerchants() {
        val text = "TAX INVOICE\nABC MOTORS\nTel: 0484 1234567\nGSTIN: 32ABCDE1234F1Z5\nwww.abcmotors.in"
        assertEquals(listOf("ABC MOTORS"), ReceiptParser.findMerchants(text))
    }

    @Test fun numbersOnlyOrVeryLongLinesAreNotMerchants() {
        assertTrue(ReceiptParser.findMerchants("123456\n!!!\n" + "x".repeat(60)).isEmpty())
    }

    // ---- litres ----

    @Test fun litresComeFromQuantityLines() {
        assertEquals(listOf(30.0), ReceiptParser.findLiters("Qty (L): 30.00\nRate 102.50\nAmount 3075.00"))
        assertTrue(ReceiptParser.findLiters("Amount 3075.00").isEmpty())
    }

    // ---- nothing readable ----

    @Test fun emptyOrGarbageTextGivesNothingInsteadOfGuesses() {
        assertTrue(ReceiptParser.parse("", today).isEmpty)
        assertTrue(ReceiptParser.parse("   \n  ", today).isEmpty)
        assertTrue(ReceiptParser.parse("~~ ## ?? !!", today).isEmpty)
    }
}
