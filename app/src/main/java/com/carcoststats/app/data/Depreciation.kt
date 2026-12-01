package com.carcoststats.app.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.pow

enum class DepreciationMethod(val label: String) {
    DECLINING_BALANCE("Declining balance"),
    STRAIGHT_LINE("Straight line")
}

/**
 * The user's own assumptions for estimating a vehicle's value. The defaults are generic starting points,
 * not market data: every figure derived from them is an estimate, never an actual resale price.
 */
data class DepreciationAssumptions(
    val method: DepreciationMethod = DepreciationMethod.DECLINING_BALANCE,
    /** Share of the price lost during the first year (new vehicles lose the most early on). */
    val firstYearDropPercent: Double = 15.0,
    /** Yearly loss after the first year (of the remaining value for declining balance, of the price for straight line). */
    val annualRatePercent: Double = 10.0,
    /** The estimate never goes below this share of the purchase price. */
    val floorPercent: Double = 10.0,
    /** What a sale usually yields below the estimated value (dealer margin, negotiation, paperwork). */
    val resaleHaircutPercent: Double = 10.0,
    val expectedKmPerYear: Int = 12000,
    /** Value lost per 10,000 km driven beyond the expected distance; 0 turns the adjustment off. */
    val extraKmPenaltyPercentPer10k: Double = 0.0
) {
    /** Values forced into sensible ranges so a typo can never produce a negative or absurd estimate. */
    fun sanitized() = copy(
        firstYearDropPercent = firstYearDropPercent.coerceIn(0.0, 90.0),
        annualRatePercent = annualRatePercent.coerceIn(0.0, 90.0),
        floorPercent = floorPercent.coerceIn(0.0, 100.0),
        resaleHaircutPercent = resaleHaircutPercent.coerceIn(0.0, 90.0),
        expectedKmPerYear = expectedKmPerYear.coerceIn(1000, 100000),
        extraKmPenaltyPercentPer10k = extraKmPenaltyPercentPer10k.coerceIn(0.0, 20.0)
    )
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

/** Price the depreciation is measured from: ex-showroom price + registration charges + monthly insurance value. */
fun depreciationBasePrice(profile: CarProfile, includeRegAndInsurance: Boolean = true): Double {
    val base = if (includeRegAndInsurance) {
        profile.exShowroomPrice + profile.registrationAndTax + monthlyInsuranceValue(profile)
    } else {
        profile.exShowroomPrice
    }
    return if (base > 0) base else profile.totalPurchaseCost
}

fun vehicleAgeYears(purchaseDate: String, today: LocalDate = LocalDate.now()): Double? {
    val date = runCatching { LocalDate.parse(purchaseDate) }.getOrNull() ?: return null
    return (ChronoUnit.DAYS.between(date, today).coerceAtLeast(0L)) / 365.25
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

/** Estimated market value of the vehicle after [ageYears], given the assumptions and the km driven so far. */
fun estimatedValueAt(basePrice: Double, ageYears: Double, assumptions: DepreciationAssumptions, kmDriven: Int = 0): Double {
    if (basePrice <= 0) return 0.0
    val a = assumptions.sanitized()
    val t = ageYears.coerceAtLeast(0.0)
    val first = a.firstYearDropPercent / 100
    val rate = a.annualRatePercent / 100
    var factor = when (a.method) {
        DepreciationMethod.DECLINING_BALANCE ->
            if (t <= 1) (1 - first).pow(t) else (1 - first) * (1 - rate).pow(t - 1)
        DepreciationMethod.STRAIGHT_LINE ->
            if (t <= 1) 1 - first * t else (1 - first) - rate * (t - 1)
    }
    if (a.extraKmPenaltyPercentPer10k > 0) {
        val extraKm = max(0.0, kmDriven - a.expectedKmPerYear * t)
        factor *= (1 - a.extraKmPenaltyPercentPer10k / 100 * extraKm / 10000).coerceAtLeast(0.0)
    }
    return basePrice * factor.coerceAtLeast(a.floorPercent / 100)
}

data class DepreciationEstimate(
    val basePrice: Double,
    val ageYears: Double,
    val ageLabel: String,
    /** Estimated value today. */
    val currentValue: Double,
    /** What a sale would likely fetch: the estimated value less the resale haircut. */
    val resaleEstimate: Double,
    val depreciationAmount: Double,
    val depreciationPercent: Double,
    /** The yearly rate the estimate works out to; null for very young vehicles where it is meaningless. */
    val effectiveAnnualPercent: Double?,
    val totalOwnershipCost: Double,
    /** Ownership cost so far minus the estimated resale value. */
    val netOwnershipCost: Double,
    val netCostPerKm: Double?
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
    val resale = value * (1 - a.resaleHaircutPercent / 100)
    val effective = if (age >= 0.25 && value > 0) 1 - (value / basePrice).pow(1 / age) else null
    val net = totalOwnershipCost - resale
    return DepreciationEstimate(
        basePrice = basePrice,
        ageYears = age,
        ageLabel = runCatching { calendarAgeLabel(LocalDate.parse(purchaseDate), today) }.getOrDefault(ageLabel(age)),
        currentValue = value,
        resaleEstimate = resale,
        depreciationAmount = basePrice - value,
        depreciationPercent = (basePrice - value) / basePrice * 100,
        effectiveAnnualPercent = effective?.times(100),
        totalOwnershipCost = totalOwnershipCost,
        netOwnershipCost = net,
        netCostPerKm = if (kmDriven > 0) net / kmDriven else null
    )
}

data class ValuePoint(val years: Double, val value: Double)

/**
 * Value over time for the chart: one point per year from purchase to about five years past today
 * (at most 15 years). Km driven beyond today is projected at [kmPerYear].
 */
fun projectValues(
    basePrice: Double,
    ageYears: Double,
    assumptions: DepreciationAssumptions,
    kmDriven: Int,
    kmPerYear: Double
): List<ValuePoint> {
    if (basePrice <= 0) return emptyList()
    val horizon = (ceil(ageYears).toInt() + 5).coerceIn(5, 15)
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
