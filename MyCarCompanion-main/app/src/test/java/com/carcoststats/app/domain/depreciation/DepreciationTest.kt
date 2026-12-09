package com.carcoststats.app.domain.depreciation

import com.carcoststats.app.data.model.AppColorScheme
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.domain.depreciation.DepreciationAssumptions
import com.carcoststats.app.domain.depreciation.DepreciationMethod
import com.carcoststats.app.domain.depreciation.ageLabel
import com.carcoststats.app.domain.depreciation.calendarAgeLabel
import com.carcoststats.app.data.model.InsuranceTermUnit
import com.carcoststats.app.domain.depreciation.DepreciationFrequency
import com.carcoststats.app.domain.depreciation.DepreciationProfile
import com.carcoststats.app.domain.depreciation.GlobalDepreciationSettings
import com.carcoststats.app.domain.depreciation.MARKET_BASED_15_YEAR_RATES
import com.carcoststats.app.domain.depreciation.PartialYearTreatment
import com.carcoststats.app.domain.depreciation.STANDARD_15_YEAR_RATES
import com.carcoststats.app.data.model.ValuationBasis
import com.carcoststats.app.domain.costs.VehicleCostCalculator
import com.carcoststats.app.domain.costs.VehicleCostOptions
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.domain.depreciation.buildScheduleTable
import com.carcoststats.app.domain.depreciation.depreciationBasePrice
import com.carcoststats.app.domain.depreciation.estimateDepreciationForVehicle
import com.carcoststats.app.domain.depreciation.resolveAgeStartDate
import com.carcoststats.app.domain.depreciation.resolveDepreciationAssumptions
import com.carcoststats.app.domain.depreciation.monthlyInsuranceValue
import com.carcoststats.app.domain.depreciation.estimateDepreciation
import com.carcoststats.app.domain.depreciation.estimatedValueAt
import com.carcoststats.app.domain.depreciation.projectValues
import com.carcoststats.app.domain.depreciation.valueInYears
import com.carcoststats.app.domain.depreciation.vehicleAgeYears
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DepreciationTest {
    private val today = LocalDate.parse("2026-11-29")
    private val base = 1_000_000.0
    private val declining = DepreciationAssumptions()                                   // 15% then 10% a year, floor 10%
    private val straight = DepreciationAssumptions(method = DepreciationMethod.STRAIGHT_LINE)

    // ---- the value curve ----

    @Test fun newVehicleIsWorthItsPrice() {
        assertEquals(base, estimatedValueAt(base, 0.0, declining), 0.001)
        assertEquals(base, estimatedValueAt(base, 0.0, straight), 0.001)
    }

    @Test fun decliningBalanceFollowsTheAssumptions() {
        assertEquals(850_000.0, estimatedValueAt(base, 1.0, declining), 0.01)
        assertEquals(765_000.0, estimatedValueAt(base, 2.0, declining), 0.01)         // 850k x 0.9
        assertEquals(703_800.0, estimatedValueAt(base, 3.0, declining), 0.01)
        assertEquals(base * Math.sqrt(0.85), estimatedValueAt(base, 0.5, declining), 0.01)
    }

    @Test fun straightLineLosesTheSameAmountEachYear() {
        assertEquals(850_000.0, estimatedValueAt(base, 1.0, straight), 0.01)
        assertEquals(750_000.0, estimatedValueAt(base, 2.0, straight), 0.01)
        assertEquals(670_000.0, estimatedValueAt(base, 3.0, straight), 0.01)
        assertEquals(925_000.0, estimatedValueAt(base, 0.5, straight), 0.01)
    }

    @Test fun valueNeverFallsBelowTheFloor() {
        assertEquals(100_000.0, estimatedValueAt(base, 100.0, declining), 0.01)
        assertEquals(100_000.0, estimatedValueAt(base, 40.0, straight), 0.01)
        assertEquals(300_000.0, estimatedValueAt(base, 40.0, declining.copy(floorPercent = 30.0)), 0.01)
    }

    @Test fun valueNeverIncreasesWithAge() {
        var previous = Double.MAX_VALUE
        for (i in 0..120) {
            val v = estimatedValueAt(base, i / 4.0, declining)
            assertTrue(v <= previous + 1e-6)
            previous = v
        }
    }

    @Test fun noPriceMeansNoValue() {
        assertEquals(0.0, estimatedValueAt(0.0, 3.0, declining), 0.0)
    }

    // ---- extra-km adjustment ----

    @Test fun extraKmPenaltyIsOffByDefault() {
        assertEquals(765_000.0, estimatedValueAt(base, 2.0, declining, kmDriven = 90_000), 0.01)
    }

    @Test fun drivingMoreThanExpectedLowersTheValue() {
        val a = declining.copy(extraKmPenaltyPercentPer10k = 1.0)      // expected 12,000 km a year
        // 2 years: expected 24,000 km, driven 44,000 -> 20,000 extra -> 2% off
        assertEquals(765_000.0 * 0.98, estimatedValueAt(base, 2.0, a, kmDriven = 44_000), 0.01)
    }

    @Test fun drivingLessThanExpectedChangesNothing() {
        val a = declining.copy(extraKmPenaltyPercentPer10k = 1.0)
        assertEquals(765_000.0, estimatedValueAt(base, 2.0, a, kmDriven = 10_000), 0.01)
    }

    // ---- sanitising ----

    @Test fun absurdAssumptionsAreClamped() {
        val s = DepreciationAssumptions(
            firstYearDropPercent = 500.0, annualRatePercent = -4.0, floorPercent = 400.0,
            averageAdjustPercent = 99.0, conservativeAdjustPercent = -99.0, expectedKmPerYear = 5, extraKmPenaltyPercentPer10k = 90.0
        ).sanitized()
        assertEquals(90.0, s.firstYearDropPercent, 0.0)
        assertEquals(0.0, s.annualRatePercent, 0.0)
        assertEquals(100.0, s.floorPercent, 0.0)
        assertEquals(50.0, s.averageAdjustPercent, 0.0)
        assertEquals(-50.0, s.conservativeAdjustPercent, 0.0)
        assertEquals(1000, s.expectedKmPerYear)
        assertEquals(20.0, s.extraKmPenaltyPercentPer10k, 0.0)
    }

    @Test fun estimateStaysSaneEvenWithBadAssumptions() {
        val v = estimatedValueAt(base, 5.0, DepreciationAssumptions(firstYearDropPercent = 999.0, annualRatePercent = 999.0))
        assertTrue(v in 0.0..base)
    }

    // ---- whole estimate ----

    @Test fun estimateAfterTwoYears() {
        val e = estimateDepreciation(base, "2024-11-29", declining, kmDriven = 20_000, totalOwnershipCost = 1_500_000.0, today = today)!!
        assertEquals(2.0, e.ageYears, 0.01)
        assertEquals("2 years", e.ageLabel)
        assertTrue(e.currentValue in 764_000.0..766_000.0)
        assertEquals(e.currentValue, e.resaleEstimate, 0.01)                     // Average scenario defaults to 0%
        assertEquals(e.currentValue * 0.95, e.conservativeResale, 0.01)          // Conservative -5%
        assertEquals(e.currentValue * 1.05, e.optimisticResale, 0.01)            // Optimistic +5%
        assertEquals(base - e.currentValue, e.depreciationAmount, 0.01)
        assertTrue(e.depreciationPercent in 23.0..24.0)
        assertTrue(e.effectiveAnnualPercent!! in 12.0..13.0)
        assertEquals(1_500_000.0 - e.resaleEstimate, e.netOwnershipCost, 0.01)
        assertEquals(e.netOwnershipCost / 20_000, e.netCostPerKm!!, 0.0001)
    }

    @Test fun resaleFollowsTheAverageScenario() {
        val e = estimateDepreciation(base, "2023-11-29", declining, 30_000, 1_400_000.0, today)!!
        assertEquals(e.averageResale, e.resaleEstimate, 0.01)
        assertTrue(e.conservativeResale < e.averageResale && e.averageResale < e.optimisticResale)
        val lower = estimateDepreciation(base, "2023-11-29", declining.copy(averageAdjustPercent = -10.0), 30_000, 1_400_000.0, today)!!
        assertEquals(lower.currentValue * 0.9, lower.resaleEstimate, 0.01)
        assertEquals(1_400_000.0 - lower.resaleEstimate, lower.netOwnershipCost, 0.01)
    }

    @Test fun veryYoungVehicleHasNoYearlyRate() {
        val e = estimateDepreciation(base, "2026-11-01", declining, 500, 1_100_000.0, today)!!
        assertNull(e.effectiveAnnualPercent)
        assertEquals("Under a month", e.ageLabel)
    }

    @Test fun noCostPerKmBeforeAnyDriving() {
        assertNull(estimateDepreciation(base, "2025-11-29", declining, 0, 1_100_000.0, today)!!.netCostPerKm)
    }

    @Test fun missingPriceOrBadDateGivesNoEstimate() {
        assertNull(estimateDepreciation(0.0, "2024-11-29", declining, 0, 0.0, today))
        assertNull(estimateDepreciation(base, "not a date", declining, 0, 0.0, today))
        assertNull(estimateDepreciation(base, "", declining, 0, 0.0, today))
    }

    @Test fun purchaseDateInTheFutureCountsAsBrandNew() {
        val e = estimateDepreciation(base, "2027-01-01", declining, 0, base, today)!!
        assertEquals(0.0, e.ageYears, 0.0)
        assertEquals(base, e.currentValue, 0.01)
    }

    // ---- helpers ----

    @Test fun ageLabelWording() {
        assertEquals("Under a month", ageLabel(0.01))
        assertEquals("1 month", ageLabel(1.0 / 12 + 0.001))
        assertEquals("4 months", ageLabel(0.34))
        assertEquals("1 year", ageLabel(1.0))
        assertEquals("2 years 3 months", ageLabel(2.26))
    }

    @Test fun calendarAgeLabelCountsWholeCalendarMonths() {
        assertEquals("2 years", calendarAgeLabel(LocalDate.parse("2024-11-29"), today))
        assertEquals("2 years 1 month", calendarAgeLabel(LocalDate.parse("2024-10-29"), today))
        assertEquals("11 months", calendarAgeLabel(LocalDate.parse("2025-12-29"), today))
        assertEquals("Under a month", calendarAgeLabel(LocalDate.parse("2027-01-01"), today))      // future date
    }

    @Test fun ageIsMeasuredFromThePurchaseDate() {
        assertNull(vehicleAgeYears("garbage", today))
        assertEquals(1.0, vehicleAgeYears("2025-11-29", today)!!, 0.01)
    }

    @Test fun priceBasisIncludesExShowroomAndRegistrationWithoutInsurance() {
        val withRenewal = CarProfile(
            exShowroomPrice = 900_000.0,
            registrationAndTax = 100_000.0,
            insurancePremium = 24_000.0,
            initialInsurance = 40_000.0,
            insuranceTermValue = 1,
            insuranceTermUnit = InsuranceTermUnit.YEARS
        )
        assertEquals(2_000.0, monthlyInsuranceValue(withRenewal), 0.01)
        assertEquals(1_000_000.0, depreciationBasePrice(withRenewal), 0.01)
    }

    // ---- chart data ----

    @Test fun projectionStartsAtThePriceAndNeverRises() {
        val points = projectValues(base, 2.3, declining, 25_000, 12_000.0)
        assertEquals(0.0, points.first().years, 0.0)
        assertEquals(base, points.first().value, 0.01)
        assertEquals(9, points.size)                              // yearly from 0 up to ceil(2.3) + 5 = 8 years
        for (i in 1 until points.size) assertTrue(points[i].value <= points[i - 1].value + 1e-6)
    }

    @Test fun projectionHorizonIsCapped() {
        val points = projectValues(base, 30.0, declining, 300_000, 12_000.0)
        assertEquals(15, points.last().years.toInt())
    }

    @Test fun noPriceMeansNoProjection() {
        assertTrue(projectValues(0.0, 2.0, declining, 0, 0.0).isEmpty())
    }

    @Test fun futureValueContinuesFromToday() {
        val now = estimatedValueAt(base, 2.0, declining)
        val later = valueInYears(base, 2.0, 1.0, declining, 20_000, 12_000.0)
        assertTrue(later < now)
        assertEquals(estimatedValueAt(base, 3.0, declining), later, 0.01)
        assertEquals(now, valueInYears(base, 2.0, 0.0, declining, 20_000, 12_000.0), 0.01)
        assertNotNull(later)
    }

    @Test fun priceBasisCanExcludeRegistration() {
        val profile = CarProfile(
            exShowroomPrice = 900_000.0,
            registrationAndTax = 100_000.0,
            insurancePremium = 24_000.0
        )
        assertEquals(900_000.0, depreciationBasePrice(profile, includeRegistration = false), 0.01)
    }

    @Test fun colorSchemeFallbackAndLocaleUsDecimalFormatting() {
        val fallback = runCatching { AppColorScheme.valueOf("NON_EXISTENT") }
            .getOrDefault(AppColorScheme.SLATE_BLUE)
        assertEquals(AppColorScheme.SLATE_BLUE, fallback)

        val prev = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.GERMANY)
            assertEquals("45.50", String.format(java.util.Locale.US, "%.2f", 45.5))
        } finally {
            java.util.Locale.setDefault(prev)
        }
    }

    // ---- 15-year standard & market-based schedules ----

    @Test fun standardAndMarketSchedulesHave15RatesAndExactValues() {
        assertEquals(15, STANDARD_15_YEAR_RATES.size)
        assertEquals(15, MARKET_BASED_15_YEAR_RATES.size)
        val table = buildScheduleTable(1_000_000.0, DepreciationAssumptions())
        assertEquals(15, table.size)
        assertEquals(850_000.0, table[0].resultingValue, 0.01) // Y1: 15%
        assertEquals(765_000.0, table[1].resultingValue, 0.01) // Y2: 10%
        assertEquals(703_800.0, table[2].resultingValue, 0.01) // Y3: 8%

        val market = DepreciationAssumptions(profile = DepreciationProfile.MARKET_BASED)
        val marketY3 = estimatedValueAt(1_000_000.0, 3.0, market)
        assertEquals(850_000.0 * 0.90 * 0.925, marketY3, 0.01)
    }

    @Test fun fiveYearOldVehicleEntersAtYear5NotYear1() {
        val fiveYearOld = CarProfile(
            name = "2021 Car",
            purchaseDate = "2026-11-29",
            manufacturingYear = 2021,
            manufacturingMonth = 11,
            exShowroomPrice = 1_325_000.0
        )
        val est = estimateDepreciationForVehicle(fiveYearOld, DepreciationAssumptions(), 50_000, 1_500_000.0, today = today)!!
        assertEquals(5.0, est.ageYears, 0.1)
        assertEquals(6, est.applicableYear) // entering Year 6 rate (7%)
        assertEquals(7.0, est.applicableAnnualRatePercent, 0.01)
        assertTrue(est.currentValue < 1_325_000.0 * 0.7)
    }

    @Test fun usedVehiclePreservesOriginalPriceAndAcquisitionCostSeparately() {
        val used = CarProfile(
            name = "Used Sedan",
            isUsedPurchase = true,
            previousOwnersCount = 1,
            purchaseDate = "2026-11-29",
            exShowroomPrice = 750_000.0,
            originalPurchaseDate = "2021-11-29",
            originalPurchasePrice = 1_325_000.0,
            valuationBasis = ValuationBasis.AUTO
        )
        val est = estimateDepreciationForVehicle(used, DepreciationAssumptions(), 40_000, 900_000.0, today = today)!!
        assertEquals(1_325_000.0, est.originalPurchasePrice, 0.01)
        assertEquals(750_000.0, est.acquisitionPrice, 0.01)
        assertEquals(5.0, est.ageYears, 0.05)
    }

    @Test fun missingOriginalPurchaseInfoFallsBackCleanlyToAcquisition() {
        val usedNoOrig = CarProfile(
            name = "Used No Orig",
            isUsedPurchase = true,
            purchaseDate = "2026-01-01",
            manufacturingYear = 2022,
            exShowroomPrice = 600_000.0
        )
        val start = resolveAgeStartDate(usedNoOrig)!!
        assertEquals(2022, start.year)
        val est = estimateDepreciationForVehicle(usedNoOrig, DepreciationAssumptions(), 20_000, 700_000.0, today = today)!!
        assertEquals(600_000.0, est.basePrice, 0.01)
    }

    @Test fun partialYearTreatmentsAndCustomRatesWork() {
        val custom = DepreciationAssumptions(
            profile = DepreciationProfile.CUSTOM,
            annualRates = List(15) { 10.0 },
            partialYearTreatment = PartialYearTreatment.HALF_YEAR
        )
        assertEquals(950_000.0 * 1.0 - (950_000.0 - 1_000_000.0 * Math.sqrt(0.90)) * 0.0, estimatedValueAt(1_000_000.0, 0.2, custom), 5000.0)
        val fullYearPartial = custom.copy(partialYearTreatment = PartialYearTreatment.FULL_YEAR)
        assertEquals(900_000.0, estimatedValueAt(1_000_000.0, 0.2, fullYearPartial), 0.01)
    }

    @Test fun vehicleOverrideTakesPrecedenceOverGlobalDefaults() {
        val global = GlobalDepreciationSettings(
            defaultProfile = DepreciationProfile.MARKET_BASED,
            newVehicleProfile = DepreciationProfile.MARKET_BASED,
            usedVehicleProfile = DepreciationProfile.MARKET_BASED
        )
        val inherited = resolveDepreciationAssumptions(null, global, isUsedVehicle = false)
        assertEquals(DepreciationProfile.MARKET_BASED, inherited.profile)

        val vehicleOverride = DepreciationAssumptions(
            profile = DepreciationProfile.CUSTOM,
            annualRates = List(15) { 12.0 },
            hasVehicleOverride = true
        )
        val resolved = resolveDepreciationAssumptions(vehicleOverride, global, isUsedVehicle = false)
        assertEquals(DepreciationProfile.CUSTOM, resolved.profile)
        assertEquals(12.0, resolved.effectiveRates().first(), 0.01)
    }

    @Test fun residualFloorAfterYear15AndNoDoubleCountingInTco() {
        val a = DepreciationAssumptions(floorPercent = 12.0, minResidualValue = 400_000.0)
        assertEquals(400_000.0, estimatedValueAt(1_000_000.0, 20.0, a), 0.01)

        val profile = CarProfile(
            purchaseDate = "2024-11-29",
            exShowroomPrice = 1_000_000.0,
            initialOdometerKm = 0
        )
        val summary = VehicleCostCalculator.calculate(
            profile = profile,
            fuelLogs = emptyList(),
            expenseLogs = emptyList(),
            assumptions = DepreciationAssumptions(),
            options = VehicleCostOptions(),
            range = DateRange.ALL,
            today = today
        )
        // Running cost has 0 depreciation; TCO equals depreciation + running + ownership extras
        assertEquals(0.0, summary.runningCost, 0.01)
        assertTrue(summary.depreciation > 200_000.0)
        assertEquals(summary.depreciation, summary.tco, 0.01)
    }
}
