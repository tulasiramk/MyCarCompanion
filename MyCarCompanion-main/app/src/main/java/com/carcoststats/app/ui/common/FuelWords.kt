package com.carcoststats.app.ui.common

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.carcoststats.app.R
import com.carcoststats.app.data.model.FuelType

/**
 * The words a screen uses for the active vehicle's fuel type ("Fill-up" / "Charge", "Litres" / "Energy (kWh)"…),
 * resolved from string resources so they follow the app language. The [FuelType] enum keeps English
 * fallbacks for code that has no resources (validation messages, tests).
 */
@Immutable
class FuelWords(
    val label: String,
    val quantityName: String,
    val fillName: String,
    val tabLabel: String,
    val logSectionTitle: String
) {
    companion object {
        /** Resolves every word through [get]; pure, so it works from Compose, the PDF exporter and tests. */
        fun of(type: FuelType, get: (Int) -> String) = FuelWords(
            label = get(fuelTypeLabelRes(type)),
            quantityName = get(
                when (type) {
                    FuelType.PETROL, FuelType.DIESEL, FuelType.HYBRID -> R.string.fuel_word_qty_litres
                    FuelType.PHEV, FuelType.EV -> R.string.fuel_word_qty_kwh
                    FuelType.CNG -> R.string.fuel_word_qty_kg
                }
            ),
            fillName = get(if (type.isElectric) R.string.fuel_word_charge else R.string.fuel_word_fill),
            tabLabel = get(if (type.isElectric) R.string.fuel_word_tab_charge else R.string.fuel_word_tab_fuel),
            logSectionTitle = get(if (type.isElectric) R.string.fuel_word_log_charging else R.string.fuel_word_log_fuel)
        )

        /** English words straight from the enum; the default when nothing has been provided. */
        fun fallback(type: FuelType) =
            FuelWords(type.label, type.quantityName, type.fillName, type.tabLabel, type.logSectionTitle)
    }
}

@StringRes
fun fuelTypeLabelRes(type: FuelType): Int = when (type) {
    FuelType.PETROL -> R.string.fuel_word_type_petrol
    FuelType.DIESEL -> R.string.fuel_word_type_diesel
    FuelType.HYBRID -> R.string.fuel_word_type_hybrid
    FuelType.PHEV -> R.string.fuel_word_type_phev
    FuelType.CNG -> R.string.fuel_word_type_cng
    FuelType.EV -> R.string.fuel_word_type_ev
}

/** Words for the vehicle on screen. Provided once at the app root; read with `LocalFuelWords.current`. */
val LocalFuelWords = compositionLocalOf { FuelWords.fallback(FuelType.PETROL) }

@Composable
fun rememberFuelWords(type: FuelType): FuelWords {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(type, configuration) { FuelWords.of(type) { context.getString(it) } }
}

/** Localized name of a fuel type, for pickers that list every type. */
@Composable
fun FuelType.localizedLabel(): String = stringResource(fuelTypeLabelRes(this))
