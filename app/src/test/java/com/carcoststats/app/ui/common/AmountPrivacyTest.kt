package com.carcoststats.app.ui.common

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class AmountPrivacyTest {
    @After fun reset() { AmountPrivacy.hidden = false }

    @Test
    fun shownAmountsMatchThePlainFormatters() {
        AmountPrivacy.hidden = false
        assertEquals(formatCurrency(1234.0, "₹"), formatCurrencyMasked(1234.0, "₹"))
        assertEquals(formatCurrencyDecimal(5.5, "₹"), formatCurrencyDecimalMasked(5.5, "₹"))
    }

    @Test
    fun hiddenAmountsAreMaskedAndLeakNoDigits() {
        AmountPrivacy.hidden = true
        val masked = listOf(
            formatCurrencyMasked(98765.0, "₹"),
            formatCurrencyDecimalMasked(12.34, "₹"),
            formatPerKmMasked(7.5, "₹")
        )
        masked.forEach { assertEquals("\u2022\u2022\u2022\u2022", it) }
    }

    @Test
    fun plainFormattersAreNeverMasked() {
        AmountPrivacy.hidden = true
        assertNotEquals("\u2022\u2022\u2022\u2022", formatCurrency(100.0, "₹"))
    }
}
