package com.carcoststats.app.data.model

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/** How fuel economy is shown. Stored data stays in km per litre; this only changes the display. */
enum class EconomyUnit(val label: String) {
    KM_PER_L("km/L"),
    L_PER_100KM("L/100 km"),
    MPG_US("mpg (US)"),
    MPG_UK("mpg (UK)")
}

/**
 * What powers a vehicle. Quantities are stored in the same column whatever the fuel (litres, kg or kWh),
 * so this only changes the words and units shown. [fixedEconomyUnit] is used as is, with no conversion.
 *
 * [label], [quantityName], [fillName], [tabLabel] and [logSectionTitle] are English fallbacks. Screens read the
 * localized words from `LocalFuelWords` (ui/common/FuelWords.kt) instead.
 */
enum class FuelType(
    val label: String,
    val quantityUnit: String,
    val quantityName: String,
    val fillName: String,
    val fixedEconomyUnit: String?
) {
    PETROL("Petrol", "L", "Litres", "Fill-up", null),
    DIESEL("Diesel", "L", "Litres", "Fill-up", null),
    HYBRID("Hybrid", "L", "Litres", "Fill-up", null),
    PHEV("Plug-in Hybrid", "kWh", "Energy (kWh)", "Charge", "km/kWh"),
    CNG("CNG", "kg", "Kilograms", "Fill-up", "km/kg"),
    EV("Electric", "kWh", "Energy (kWh)", "Charge", "km/kWh");

    val isElectric: Boolean get() = this == EV || this == PHEV
    val tabLabel: String get() = if (isElectric) "Charge" else "Fuel"
    val logSectionTitle: String get() = if (isElectric) "Charging log" else "Fuel log"

    companion object {
        fun fromName(raw: String?): FuelType = when (raw?.trim()?.uppercase()) {
            "ELECTRIC", "EV" -> EV
            "PLUG_IN_HYBRID", "PLUG-IN HYBRID", "PHEV" -> PHEV
            else -> runCatching { valueOf(raw?.trim()?.uppercase() ?: "") }.getOrDefault(PETROL)
        }
    }
}

/** Digit grouping used for money and distances. */
enum class NumberStyle(val label: String, val example: String) {
    INDIAN("Indian", "12,34,567"),
    INTERNATIONAL("International", "1,234,567")
}

const val DEFAULT_CURRENCY = "\u20B9"
const val PREF_CURRENCY = "currency_symbol"

/** Symbols offered in Settings → General. */
val CURRENCY_OPTIONS = listOf("\u20B9", "$", "\u20AC", "\u00A3", "\u00A5", "A$", "C$", "AED", "S$")

/**
 * Display preferences shared by every formatter. Backed by Compose state, so screens that format
 * through these functions refresh by themselves when the person changes a setting.
 */
object DisplayUnits {
    var economy: EconomyUnit by mutableStateOf(EconomyUnit.KM_PER_L)
    var numberStyle: NumberStyle by mutableStateOf(defaultNumberStyle())
    /** The one currency symbol used for every vehicle; set in Settings → General. */
    var currency: String by mutableStateOf(DEFAULT_CURRENCY)
    /** Fuel type of the vehicle on screen; the app sets it whenever the active vehicle changes. */
    var fuelType: FuelType by mutableStateOf(FuelType.PETROL)

    fun defaultNumberStyle(): NumberStyle =
        if (Locale.getDefault().country.equals("IN", ignoreCase = true)) NumberStyle.INDIAN else NumberStyle.INTERNATIONAL

    fun numberLocale(): Locale = when (numberStyle) {
        NumberStyle.INDIAN -> Locale.forLanguageTag("en-IN")
        NumberStyle.INTERNATIONAL -> Locale.US
    }
}

private const val MPG_US_PER_KM_PER_L = 2.352145
private const val MPG_UK_PER_KM_PER_L = 2.824810

/** Converts a km/L figure into the chosen unit. L/100 km is the reciprocal, so lower is better there. */
fun convertEconomy(kmPerL: Double, unit: EconomyUnit): Double = when (unit) {
    EconomyUnit.KM_PER_L -> kmPerL
    EconomyUnit.L_PER_100KM -> if (kmPerL > 0) 100.0 / kmPerL else 0.0
    EconomyUnit.MPG_US -> kmPerL * MPG_US_PER_KM_PER_L
    EconomyUnit.MPG_UK -> kmPerL * MPG_UK_PER_KM_PER_L
}

/** e.g. "18.4 km/L", "5.4 L/100 km", "43.3 mpg (US)", or "6.1 km/kWh" for an electric car. */
fun formatEconomy(
    kmPerL: Double,
    decimals: Int = 1,
    unit: EconomyUnit = DisplayUnits.economy,
    fuelType: FuelType = DisplayUnits.fuelType
): String {
    fuelType.fixedEconomyUnit?.let { return "%.${decimals}f %s".format(Locale.US, kmPerL, it) }
    return "%.${decimals}f %s".format(Locale.US, convertEconomy(kmPerL, unit), unit.label)
}

/** Just the number, without the unit, for tables whose header already names the unit. */
fun formatEconomyValue(
    kmPerL: Double,
    decimals: Int = 1,
    unit: EconomyUnit = DisplayUnits.economy,
    fuelType: FuelType = DisplayUnits.fuelType
): String =
    if (fuelType.fixedEconomyUnit != null) "%.${decimals}f".format(Locale.US, kmPerL)
    else "%.${decimals}f".format(Locale.US, convertEconomy(kmPerL, unit))

val economyUnitLabel: String get() = DisplayUnits.fuelType.fixedEconomyUnit ?: DisplayUnits.economy.label

/** Quantity with its unit, e.g. "32.5 L" or "18.2 kWh". */
fun formatQuantity(amount: Double, decimals: Int = 1, fuelType: FuelType = DisplayUnits.fuelType): String =
    "%.${decimals}f %s".format(Locale.US, amount, fuelType.quantityUnit)

/** Unit suffix for a price, e.g. "/L" or "/kWh". */
val priceUnitSuffix: String get() = "/" + DisplayUnits.fuelType.quantityUnit
