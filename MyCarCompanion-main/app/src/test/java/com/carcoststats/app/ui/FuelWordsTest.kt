package com.carcoststats.app.ui

import com.carcoststats.app.R
import com.carcoststats.app.data.model.FuelType
import com.carcoststats.app.ui.common.FuelWords
import org.junit.Assert.assertEquals
import org.junit.Test

class FuelWordsTest {
    private fun words(type: FuelType) = FuelWords.of(type) { "s$it" }
    private fun id(res: Int) = "s$res"

    @Test
    fun combustionTypesUseFuelWordsAndLitres() {
        listOf(FuelType.PETROL, FuelType.DIESEL, FuelType.HYBRID).forEach {
            val w = words(it)
            assertEquals(id(R.string.fuel_word_fill), w.fillName)
            assertEquals(id(R.string.fuel_word_tab_fuel), w.tabLabel)
            assertEquals(id(R.string.fuel_word_log_fuel), w.logSectionTitle)
            assertEquals(id(R.string.fuel_word_qty_litres), w.quantityName)
        }
    }

    @Test
    fun electricTypesUseChargeWordsAndKwh() {
        listOf(FuelType.EV, FuelType.PHEV).forEach {
            val w = words(it)
            assertEquals(id(R.string.fuel_word_charge), w.fillName)
            assertEquals(id(R.string.fuel_word_tab_charge), w.tabLabel)
            assertEquals(id(R.string.fuel_word_log_charging), w.logSectionTitle)
            assertEquals(id(R.string.fuel_word_qty_kwh), w.quantityName)
        }
    }

    @Test
    fun cngUsesKilograms() {
        assertEquals(id(R.string.fuel_word_qty_kg), words(FuelType.CNG).quantityName)
    }

    @Test
    fun everyFuelTypeHasItsOwnLabel() {
        val labels = FuelType.entries.map { words(it).label }
        assertEquals(FuelType.entries.size, labels.toSet().size)
    }

    @Test
    fun fallbackMatchesTheEnumsEnglishWords() {
        FuelType.entries.forEach {
            val f = FuelWords.fallback(it)
            assertEquals(it.label, f.label)
            assertEquals(it.fillName, f.fillName)
            assertEquals(it.tabLabel, f.tabLabel)
            assertEquals(it.quantityName, f.quantityName)
            assertEquals(it.logSectionTitle, f.logSectionTitle)
        }
    }
}
