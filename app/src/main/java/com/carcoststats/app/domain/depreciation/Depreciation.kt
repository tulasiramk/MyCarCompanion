package com.carcoststats.app.domain.depreciation

import android.content.SharedPreferences
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.pow
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.data.model.InsuranceTermUnit
import com.carcoststats.app.data.model.ValuationBasis

enum class DepreciationMethod(val label: String) {
    DECLINING_BALANCE("Reducing balance"),
    STRAIGHT_LINE("Straight line")
}

enum class DepreciationProfile(val label: String) {
    STANDARD_15_YEAR("Standard 15-Year Schedule"),
    MARKET_BASED("Market-Based Depreciation – Assistant Estimate"),
    CUSTOM("Custom Depreciation Schedule")
}

enum class DepreciationFrequency(val label: String) {
    DAILY("Daily"),
    MONTHLY("Monthly"),
    ANNUAL("Annual")
}

enum class PartialYearTreatment(val label: String) {
    PRORATED_EXACT("Prorated (exact elapsed time)"),
    FULL_YEAR("Full year"),
    HALF_YEAR("Half-year convention")
}

val STANDARD_15_YEAR_RATES: List<Double> = listOf(
    15.0, 10.0, 8.0, 8.0, 8.0,
    7.0, 6.0, 5.0, 5.0, 4.0,
    4.0, 3.0, 3.0, 2.0, 2.0
)

val MARKET_BASED_15_YEAR_RATES: List<Double> = listOf(
    15.0, 10.0, 7.5, 7.5, 7.5,
    5.5, 4.5, 4.5, 3.5, 3.5,
    3.0, 3.0, 2.5, 2.5, 2.0
)

data class DepreciationYearRate(
    val year: Int,
    val defaultPercent: Double,
    val userPercent: Double,
    val resultingValue: Double,
    val cumulativeDepreciation: Double,
    val cumulativePercent: Double
)

/**
 * Global depreciation defaults stored in SharedPreferences.
 * Vehicle-specific overrides take precedence over these defaults without altering them.
 */
data class GlobalDepreciationSettings(
    val defaultProfile: DepreciationProfile = DepreciationProfile.STANDARD_15_YEAR,
    val newVehicleProfile: DepreciationProfile = DepreciationProfile.STANDARD_15_YEAR,
    val usedVehicleProfile: DepreciationProfile = DepreciationProfile.STANDARD_15_YEAR,
    val customRates: List<Double> = STANDARD_15_YEAR_RATES,
    /** Resale scenarios as signed % adjustments to the estimated value (used by vehicles without their own override). */
    val conservativeAdjustPercent: Double = DEFAULT_CONSERVATIVE_ADJUST,
    val averageAdjustPercent: Double = DEFAULT_AVERAGE_ADJUST,
    val optimisticAdjustPercent: Double = DEFAULT_OPTIMISTIC_ADJUST
)

/** Default resale scenarios: Conservative -5%, Average 0%, Optimistic +5% against the estimated value. */
const val DEFAULT_CONSERVATIVE_ADJUST = -5.0
const val DEFAULT_AVERAGE_ADJUST = 0.0
const val DEFAULT_OPTIMISTIC_ADJUST = 5.0
/** Allowed range for a scenario adjustment, in percent. */
const val SCENARIO_ADJUST_MIN = -50.0
const val SCENARIO_ADJUST_MAX = 50.0

/**
 * Converts the old resale "haircuts" (a positive % taken off the value; 15 / 10 / 5 by default, plus a
 * legacy single resale haircut that replaced Average when it was not 10) into signed scenario adjustments.
 * Anything still on the old defaults takes the new defaults; customised values flip sign.
 */
fun legacyHaircutsToAdjustments(
    resaleHaircut: Double,
    conservativeHaircut: Double,
    averageHaircut: Double,
    optimisticHaircut: Double
): Triple<Double, Double, Double> {
    val avg = if (resaleHaircut > 0.0 && resaleHaircut != 10.0) resaleHaircut else averageHaircut
    if (conservativeHaircut == 15.0 && avg == 10.0 && optimisticHaircut == 5.0) {
        return Triple(DEFAULT_CONSERVATIVE_ADJUST, DEFAULT_AVERAGE_ADJUST, DEFAULT_OPTIMISTIC_ADJUST)
    }
    fun flip(x: Double) = if (x == 0.0) 0.0 else -x
    return Triple(flip(conservativeHaircut), flip(avg), flip(optimisticHaircut))
}

object DepreciationPreferences {
    private const val KEY_CONS_ADJ = "dep_global_conservative_adjust"
    private const val KEY_AVG_ADJ = "dep_global_average_adjust"
    private const val KEY_OPT_ADJ = "dep_global_optimistic_adjust"
    private const val KEY_DEFAULT_PROFILE = "dep_global_default_profile"
    private const val KEY_NEW_PROFILE = "dep_global_new_profile"
    private const val KEY_USED_PROFILE = "dep_global_used_profile"
    private const val KEY_CUSTOM_RATES = "dep_global_custom_rates"

    fun load(prefs: SharedPreferences): GlobalDepreciationSettings {
        fun parseProfile(key: String, fallback: DepreciationProfile): DepreciationProfile =
            runCatching { DepreciationProfile.valueOf(prefs.getString(key, fallback.name) ?: fallback.name) }
                .getOrDefault(fallback)

        val rawRates = prefs.getString(KEY_CUSTOM_RATES, null)
        val rates = if (rawRates.isNullOrBlank()) {
            STANDARD_15_YEAR_RATES
        } else {
            val parsed = rawRates.split(",").mapNotNull { it.trim().toDoubleOrNull() }
            if (parsed.size == 15) parsed else STANDARD_15_YEAR_RATES
        }
        return GlobalDepreciationSettings(
            defaultProfile = parseProfile(KEY_DEFAULT_PROFILE, DepreciationProfile.STANDARD_15_YEAR),
            newVehicleProfile = parseProfile(KEY_NEW_PROFILE, DepreciationProfile.STANDARD_15_YEAR),
            usedVehicleProfile = parseProfile(KEY_USED_PROFILE, DepreciationProfile.STANDARD_15_YEAR),
            customRates = rates,
            conservativeAdjustPercent = prefs.getFloat(KEY_CONS_ADJ, DEFAULT_CONSERVATIVE_ADJUST.toFloat()).toDouble(),
            averageAdjustPercent = prefs.getFloat(KEY_AVG_ADJ, DEFAULT_AVERAGE_ADJUST.toFloat()).toDouble(),
            optimisticAdjustPercent = prefs.getFloat(KEY_OPT_ADJ, DEFAULT_OPTIMISTIC_ADJUST.toFloat()).toDouble()
        )
    }

    fun save(prefs: SharedPreferences, settings: GlobalDepreciationSettings) {
        prefs.edit()
            .putString(KEY_DEFAULT_PROFILE, settings.defaultProfile.name)
            .putString(KEY_NEW_PROFILE, settings.newVehicleProfile.name)
            .putString(KEY_USED_PROFILE, settings.usedVehicleProfile.name)
            .putString(KEY_CUSTOM_RATES, settings.customRates.take(15).joinToString(","))
            .putFloat(KEY_CONS_ADJ, settings.conservativeAdjustPercent.toFloat())
            .putFloat(KEY_AVG_ADJ, settings.averageAdjustPercent.toFloat())
            .putFloat(KEY_OPT_ADJ, settings.optimisticAdjustPercent.toFloat())
            .apply()
    }
}

/**
 * Centralized assumptions for estimating a vehicle's depreciation and resale value.
 * Resale scenarios are signed % adjustments to the estimated value (Conservative -5, Average 0, Optimistic +5).
 */
data class DepreciationAssumptions(
    val method: DepreciationMethod = DepreciationMethod.DECLINING_BALANCE,
    val firstYearDropPercent: Double = 15.0,
    val annualRatePercent: Double = 10.0,
    val floorPercent: Double = 10.0,
    val expectedKmPerYear: Int = 12000,
    val extraKmPenaltyPercentPer10k: Double = 0.0,
    val profile: DepreciationProfile = DepreciationProfile.STANDARD_15_YEAR,
    val annualRates: List<Double> = emptyList(),
    val postYear15RatePercent: Double = 2.0,
    val minResidualValue: Double = 0.0,
    val maxDepreciationPercent: Double = 100.0,
    val annualCapPercent: Double = 90.0,
    val startDateOverride: String = "",
    val frequency: DepreciationFrequency = DepreciationFrequency.DAILY,
    val partialYearTreatment: PartialYearTreatment = PartialYearTreatment.PRORATED_EXACT,
    val hasVehicleOverride: Boolean = false,
    val conservativeAdjustPercent: Double = DEFAULT_CONSERVATIVE_ADJUST,
    val averageAdjustPercent: Double = DEFAULT_AVERAGE_ADJUST,
    val optimisticAdjustPercent: Double = DEFAULT_OPTIMISTIC_ADJUST
) {
    /** Multiplier that turns an estimated value into the resale figure for a scenario adjustment. */
    private fun factor(adjustPercent: Double) = (1.0 + adjustPercent / 100.0).coerceAtLeast(0.0)
    val conservativeFactor: Double get() = factor(conservativeAdjustPercent)
    val averageFactor: Double get() = factor(averageAdjustPercent)
    val optimisticFactor: Double get() = factor(optimisticAdjustPercent)

    /**
     * Resolves the 15 annual depreciation rates (Year 1..Year 15).
     * Explicit 15-element [annualRates] always take precedence; otherwise uses [profile],
     * while respecting legacy single-rate overrides when someone passes custom [firstYearDropPercent]/[annualRatePercent].
     */
    fun effectiveRates(): List<Double> {
        val cap = annualCapPercent.coerceIn(0.0, 100.0)
        if (annualRates.size == 15) {
            return annualRates.map { it.coerceIn(0.0, cap) }
        }
        val legacyModified = (firstYearDropPercent != 15.0 || annualRatePercent != 10.0) &&
            profile == DepreciationProfile.STANDARD_15_YEAR
        val base = when {
            legacyModified -> List(15) { idx -> if (idx == 0) firstYearDropPercent else annualRatePercent }
            profile == DepreciationProfile.MARKET_BASED -> MARKET_BASED_15_YEAR_RATES
            else -> STANDARD_15_YEAR_RATES
        }
        return base.map { it.coerceIn(0.0, cap) }
    }

    fun sanitized(): DepreciationAssumptions {
        val cap = annualCapPercent.coerceIn(0.0, 100.0)
        val cleanRates = if (annualRates.size == 15) annualRates.map { it.coerceIn(0.0, cap) } else emptyList()
        return copy(
            firstYearDropPercent = firstYearDropPercent.coerceIn(0.0, 90.0),
            annualRatePercent = annualRatePercent.coerceIn(0.0, 90.0),
            floorPercent = floorPercent.coerceIn(0.0, 100.0),
            expectedKmPerYear = expectedKmPerYear.coerceIn(1000, 100000),
            extraKmPenaltyPercentPer10k = extraKmPenaltyPercentPer10k.coerceIn(0.0, 20.0),
            annualRates = cleanRates,
            postYear15RatePercent = postYear15RatePercent.coerceIn(0.0, cap),
            minResidualValue = minResidualValue.coerceAtLeast(0.0),
            maxDepreciationPercent = maxDepreciationPercent.coerceIn(0.0, 100.0),
            annualCapPercent = cap,
            conservativeAdjustPercent = conservativeAdjustPercent.coerceIn(SCENARIO_ADJUST_MIN, SCENARIO_ADJUST_MAX),
            averageAdjustPercent = averageAdjustPercent.coerceIn(SCENARIO_ADJUST_MIN, SCENARIO_ADJUST_MAX),
            optimisticAdjustPercent = optimisticAdjustPercent.coerceIn(SCENARIO_ADJUST_MIN, SCENARIO_ADJUST_MAX)
        )
    }
}

/**
 * Resolves effective assumptions following the priority hierarchy:
 * 1. Vehicle-specific custom schedule
 * 2. Vehicle-specific selected profile
 * 3. Global selected profile (new vs used default)
 * 4. Built-in Standard 15-Year Schedule
 */
fun resolveDepreciationAssumptions(
    vehicleAssumptions: DepreciationAssumptions?,
    globalSettings: GlobalDepreciationSettings = GlobalDepreciationSettings(),
    isUsedVehicle: Boolean = false
): DepreciationAssumptions {
    if (vehicleAssumptions != null && vehicleAssumptions.hasVehicleOverride) {
        return vehicleAssumptions.sanitized()
    }
    val chosenProfile = if (isUsedVehicle) globalSettings.usedVehicleProfile else globalSettings.newVehicleProfile
    val effectiveProfile = if (chosenProfile == DepreciationProfile.STANDARD_15_YEAR) {
        globalSettings.defaultProfile
    } else {
        chosenProfile
    }
    val rates = when (effectiveProfile) {
        DepreciationProfile.STANDARD_15_YEAR -> STANDARD_15_YEAR_RATES
        DepreciationProfile.MARKET_BASED -> MARKET_BASED_15_YEAR_RATES
        DepreciationProfile.CUSTOM -> globalSettings.customRates
    }
    val base = vehicleAssumptions ?: DepreciationAssumptions()
    return base.copy(
        profile = effectiveProfile,
        annualRates = rates,
        firstYearDropPercent = rates.first(),
        annualRatePercent = rates.getOrElse(1) { 10.0 },
        conservativeAdjustPercent = globalSettings.conservativeAdjustPercent,
        averageAdjustPercent = globalSettings.averageAdjustPercent,
        optimisticAdjustPercent = globalSettings.optimisticAdjustPercent
    ).sanitized()
}

/** Monthly insurance cost derived from renewal premium (or initial insurance over 12 months if renewal is unset). */
fun monthlyInsuranceValue(profile: CarProfile): Double {
    val termMonths = (if (profile.insuranceTermUnit == InsuranceTermUnit.YEARS) {
        profile.insuranceTermValue * 12
    } else {
        profile.insuranceTermValue
    }).coerceAtLeast(1)
    return when {
        profile.insurancePremium > 0 -> profile.insurancePremium / termMonths
        profile.initialInsurance > 0 -> profile.initialInsurance / 12.0
        else -> 0.0
    }
}

/** Price the depreciation is measured from: ex-showroom price + registration charges (or ex-showroom only). */
fun depreciationBasePrice(profile: CarProfile, includeRegistration: Boolean = true): Double {
    val base = if (includeRegistration) {
        profile.exShowroomPrice + profile.registrationAndTax
    } else {
        profile.exShowroomPrice
    }
    return if (base > 0) base else profile.totalPurchaseCost
}

/** Resolves the vehicle's true age start date (never restarting depreciation when a used vehicle is added). */
fun resolveAgeStartDate(profile: CarProfile, assumptions: DepreciationAssumptions = DepreciationAssumptions()): LocalDate? {
    assumptions.startDateOverride.trim().takeIf { it.isNotBlank() }?.let { raw ->
        runCatching { LocalDate.parse(raw) }.getOrNull()?.let { return it }
    }
    profile.originalPurchaseDate.trim().takeIf { it.isNotBlank() }?.let { raw ->
        runCatching { LocalDate.parse(raw) }.getOrNull()?.let { return it }
    }
    profile.registrationDate.trim().takeIf { it.isNotBlank() }?.let { raw ->
        runCatching { LocalDate.parse(raw) }.getOrNull()?.let { return it }
    }
    if (profile.manufacturingYear in 1950..2100) {
        val month = profile.manufacturingMonth.coerceIn(1, 12).takeIf { profile.manufacturingMonth in 1..12 } ?: 1
        return LocalDate.of(profile.manufacturingYear, month, 1)
    }
    return runCatching { LocalDate.parse(profile.purchaseDate.trim()) }.getOrNull()
}

fun vehicleAgeYears(purchaseDate: String, today: LocalDate = LocalDate.now()): Double? {
    val date = runCatching { LocalDate.parse(purchaseDate) }.getOrNull() ?: return null
    return (ChronoUnit.DAYS.between(date, today).coerceAtLeast(0L)) / 365.25
}

fun vehicleAgeYears(
    profile: CarProfile,
    assumptions: DepreciationAssumptions = DepreciationAssumptions(),
    today: LocalDate = LocalDate.now()
): Double? {
    val start = resolveAgeStartDate(profile, assumptions) ?: return null
    val days = ChronoUnit.DAYS.between(start, today).coerceAtLeast(0L)
    return when (assumptions.frequency) {
        DepreciationFrequency.DAILY -> days / 365.25
        DepreciationFrequency.MONTHLY -> ChronoUnit.MONTHS.between(start, today).coerceAtLeast(0L) / 12.0
        DepreciationFrequency.ANNUAL -> ChronoUnit.YEARS.between(start, today).coerceAtLeast(0L).toDouble()
    }
}

private fun monthsLabel(months: Int): String {
    val y = months / 12
    val m = months % 12
    return when {
        months < 1 -> "Under a month"
        y == 0 -> "$m month${if (m == 1) "" else "s"}"
        m == 0 -> "$y year${if (y == 1) "" else "s"}"
        else -> "$y year${if (y == 1) "" else "s"} $m month${if (m == 1) "" else "s"}"
    }
}

fun ageLabel(years: Double): String = monthsLabel((years * 12).toInt())

/** Age in whole calendar months, so a car bought exactly two years ago reads "2 years". */
fun calendarAgeLabel(purchase: LocalDate, today: LocalDate): String =
    monthsLabel(ChronoUnit.MONTHS.between(purchase, today).coerceAtLeast(0L).toInt())

private val MC = MathContext(16, RoundingMode.HALF_UP)

/**
 * Centralized BigDecimal depreciation calculation engine.
 * Applies the 15-year schedule (Year 1..15) + post-Year 15 rate using reducing-balance or straight-line,
 * respecting partial-year treatment, annual cap, max depreciation cap, floor %, and minimum residual value.
 */
fun estimatedValueAt(
    basePrice: Double,
    ageYears: Double,
    assumptions: DepreciationAssumptions,
    kmDriven: Int = 0
): Double {
    if (basePrice <= 0.0) return 0.0
    val a = assumptions.sanitized()
    val rates = a.effectiveRates()
    val tRaw = ageYears.coerceAtLeast(0.0)
    val wholeYears = floor(tRaw).toInt()
    val rawFrac = (tRaw - wholeYears).coerceIn(0.0, 1.0)
    val frac = when {
        rawFrac <= 1e-9 -> 0.0
        a.partialYearTreatment == PartialYearTreatment.FULL_YEAR -> 1.0
        a.partialYearTreatment == PartialYearTreatment.HALF_YEAR -> 0.5
        else -> rawFrac
    }

    val baseBd = BigDecimal.valueOf(basePrice)
    val hundred = BigDecimal(100)
    var valueBd = baseBd

    fun rateForYear(yearIndex0: Int): Double =
        if (yearIndex0 < rates.size) rates[yearIndex0] else a.postYear15RatePercent

    when (a.method) {
        DepreciationMethod.DECLINING_BALANCE -> {
            for (y in 0 until wholeYears) {
                val r = BigDecimal.valueOf(rateForYear(y)).divide(hundred, MC)
                valueBd = valueBd.multiply(BigDecimal.ONE.subtract(r, MC), MC)
            }
            if (frac > 0.0) {
                val r = rateForYear(wholeYears) / 100.0
                val factor = (1.0 - r).coerceAtLeast(0.0).pow(frac)
                valueBd = valueBd.multiply(BigDecimal.valueOf(factor), MC)
            }
        }
        DepreciationMethod.STRAIGHT_LINE -> {
            var totalDropFraction = BigDecimal.ZERO
            for (y in 0 until wholeYears) {
                totalDropFraction = totalDropFraction.add(
                    BigDecimal.valueOf(rateForYear(y)).divide(hundred, MC),
                    MC
                )
            }
            if (frac > 0.0) {
                val r = BigDecimal.valueOf(rateForYear(wholeYears) * frac).divide(hundred, MC)
                totalDropFraction = totalDropFraction.add(r, MC)
            }
            val retainedFraction = BigDecimal.ONE.subtract(totalDropFraction, MC).max(BigDecimal.ZERO)
            valueBd = baseBd.multiply(retainedFraction, MC)
        }
    }

    var value = valueBd.setScale(2, RoundingMode.HALF_UP).toDouble()
    if (a.extraKmPenaltyPercentPer10k > 0.0) {
        val extraKm = max(0.0, kmDriven - a.expectedKmPerYear * tRaw)
        val kmFactor = (1.0 - a.extraKmPenaltyPercentPer10k / 100.0 * extraKm / 10000.0).coerceAtLeast(0.0)
        value *= kmFactor
    }

    val floorByPercent = basePrice * (a.floorPercent / 100.0)
    val floorByMaxDep = basePrice * (1.0 - a.maxDepreciationPercent / 100.0)
    val minFloor = maxOf(floorByPercent, floorByMaxDep, a.minResidualValue.coerceAtMost(basePrice))
    return value.coerceAtLeast(minFloor)
}

/** Builds the 15-year editable schedule table showing each year's default %, user %, value, and cumulative depreciation. */
fun buildScheduleTable(
    basePrice: Double,
    assumptions: DepreciationAssumptions
): List<DepreciationYearRate> {
    val a = assumptions.sanitized()
    val userRates = a.effectiveRates()
    val defaultRates = if (a.profile == DepreciationProfile.MARKET_BASED) MARKET_BASED_15_YEAR_RATES else STANDARD_15_YEAR_RATES
    val effectiveBase = if (basePrice > 0) basePrice else 100_000.0
    return (1..15).map { year ->
        val value = estimatedValueAt(effectiveBase, year.toDouble(), a, 0)
        val cumDep = (effectiveBase - value).coerceAtLeast(0.0)
        val cumPct = if (effectiveBase > 0) cumDep / effectiveBase * 100.0 else 0.0
        DepreciationYearRate(
            year = year,
            defaultPercent = defaultRates[year - 1],
            userPercent = userRates[year - 1],
            resultingValue = if (basePrice > 0) value else 0.0,
            cumulativeDepreciation = if (basePrice > 0) cumDep else 0.0,
            cumulativePercent = cumPct
        )
    }
}

data class DepreciationEstimate(
    val basePrice: Double,
    val ageYears: Double,
    val ageLabel: String,
    /** Estimated value today. */
    val currentValue: Double,
    /** What a sale would likely fetch: the estimated value adjusted by the Average scenario (0% by default). */
    val resaleEstimate: Double,
    val depreciationAmount: Double,
    val depreciationPercent: Double,
    /** The yearly rate the estimate works out to; null for very young vehicles where it is meaningless. */
    val effectiveAnnualPercent: Double?,
    val totalOwnershipCost: Double,
    /** Ownership cost so far minus the estimated resale value. */
    val netOwnershipCost: Double,
    val netCostPerKm: Double?,
    // Extended 15-year dashboard fields
    val applicableYear: Int = 1,
    val applicableAnnualRatePercent: Double = 15.0,
    val valueRetainedPercent: Double = 100.0,
    val residualValueEstimate: Double = 0.0,
    val conservativeResale: Double = resaleEstimate,
    val averageResale: Double = resaleEstimate,
    val optimisticResale: Double = resaleEstimate,
    val originalPurchasePrice: Double = basePrice,
    val acquisitionPrice: Double = basePrice
)

fun estimateDepreciation(
    basePrice: Double,
    purchaseDate: String,
    assumptions: DepreciationAssumptions,
    kmDriven: Int,
    totalOwnershipCost: Double,
    today: LocalDate = LocalDate.now()
): DepreciationEstimate? {
    if (basePrice <= 0) return null
    val age = vehicleAgeYears(purchaseDate, today) ?: return null
    val a = assumptions.sanitized()
    val value = estimatedValueAt(basePrice, age, a, kmDriven)
    val resale = value * a.averageFactor
    val effective = if (age >= 0.25 && value > 0) 1.0 - (value / basePrice).pow(1.0 / age) else null
    val net = totalOwnershipCost - resale
    val rates = a.effectiveRates()
    val yearIdx = floor(age).toInt().coerceAtLeast(0)
    val currentRate = if (yearIdx < rates.size) rates[yearIdx] else a.postYear15RatePercent
    val residualFloor = maxOf(
        basePrice * (a.floorPercent / 100.0),
        basePrice * (1.0 - a.maxDepreciationPercent / 100.0),
        a.minResidualValue.coerceAtMost(basePrice)
    )
    return DepreciationEstimate(
        basePrice = basePrice,
        ageYears = age,
        ageLabel = runCatching { calendarAgeLabel(LocalDate.parse(purchaseDate), today) }.getOrDefault(ageLabel(age)),
        currentValue = value,
        resaleEstimate = resale,
        depreciationAmount = basePrice - value,
        depreciationPercent = (basePrice - value) / basePrice * 100.0,
        effectiveAnnualPercent = effective?.times(100.0),
        totalOwnershipCost = totalOwnershipCost,
        netOwnershipCost = net,
        netCostPerKm = if (kmDriven > 0) net / kmDriven else null,
        applicableYear = yearIdx + 1,
        applicableAnnualRatePercent = currentRate,
        valueRetainedPercent = if (basePrice > 0) (value / basePrice * 100.0) else 0.0,
        residualValueEstimate = residualFloor,
        conservativeResale = value * a.conservativeFactor,
        averageResale = value * a.averageFactor,
        optimisticResale = value * a.optimisticFactor,
        originalPurchasePrice = basePrice,
        acquisitionPrice = basePrice
    )
}

/**
 * Vehicle-aware estimation that preserves historical original purchase price & age separately from
 * a used-car owner's current acquisition price & purchase date.
 */
fun estimateDepreciationForVehicle(
    profile: CarProfile,
    assumptions: DepreciationAssumptions,
    kmDriven: Int,
    totalOwnershipCost: Double,
    includeRegistration: Boolean = true,
    today: LocalDate = LocalDate.now()
): DepreciationEstimate? {
    val acquisitionBase = depreciationBasePrice(profile, includeRegistration)
    val startDate = resolveAgeStartDate(profile, assumptions) ?: return null
    val historicalBase = when (profile.valuationBasis) {
        ValuationBasis.CURRENT_ACQUISITION -> acquisitionBase
        ValuationBasis.ORIGINAL_PURCHASE -> if (profile.originalPurchasePrice > 0) profile.originalPurchasePrice else acquisitionBase
        ValuationBasis.AUTO -> if (profile.isUsedPurchase && profile.originalPurchasePrice > 0) profile.originalPurchasePrice else acquisitionBase
    }
    if (historicalBase <= 0) return null
    val baseEstimate = estimateDepreciation(
        basePrice = historicalBase,
        purchaseDate = startDate.toString(),
        assumptions = assumptions,
        kmDriven = kmDriven,
        totalOwnershipCost = totalOwnershipCost,
        today = today
    ) ?: return null
    return baseEstimate.copy(
        originalPurchasePrice = historicalBase,
        acquisitionPrice = if (acquisitionBase > 0) acquisitionBase else historicalBase
    )
}

data class ValuePoint(val years: Double, val value: Double)

/**
 * Value over time for the chart: one point per year from 0 to 15 years (or further if older).
 */
fun projectValues(
    basePrice: Double,
    ageYears: Double,
    assumptions: DepreciationAssumptions,
    kmDriven: Int,
    kmPerYear: Double,
    minYears: Int = 5
): List<ValuePoint> {
    if (basePrice <= 0) return emptyList()
    val horizon = (ceil(ageYears).toInt() + 5).coerceIn(minYears.coerceIn(1, 15), 15)
    return (0..horizon).map { year ->
        val t = year.toDouble()
        val km = if (ageYears > 0 && t <= ageYears) kmDriven * t / ageYears else kmDriven + (t - ageYears) * kmPerYear
        ValuePoint(t, estimatedValueAt(basePrice, t, assumptions, km.toInt()))
    }
}

/** Estimated value [yearsFromNow] years ahead, continuing at the same driving pace. */
fun valueInYears(
    basePrice: Double,
    ageYears: Double,
    yearsFromNow: Double,
    assumptions: DepreciationAssumptions,
    kmDriven: Int,
    kmPerYear: Double
): Double = estimatedValueAt(basePrice, ageYears + yearsFromNow, assumptions, (kmDriven + yearsFromNow * kmPerYear).toInt())
