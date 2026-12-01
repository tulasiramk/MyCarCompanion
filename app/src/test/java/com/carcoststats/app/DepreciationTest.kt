package com.carcoststats.app

import com.carcoststats.app.data.AppColorScheme
import com.carcoststats.app.data.CarProfile
import com.carcoststats.app.data.DepreciationAssumptions
import com.carcoststats.app.data.DepreciationMethod
import com.carcoststats.app.data.ageLabel
import com.carcoststats.app.data.calendarAgeLabel
import com.carcoststats.app.data.InsuranceTermUnit
import com.carcoststats.app.data.depreciationBasePrice
import com.carcoststats.app.data.monthlyInsuranceValue
import com.carcoststats.app.data.estimateDepreciation
import com.carcoststats.app.data.estimatedValueAt
import com.carcoststats.app.data.projectValues
import com.carcoststats.app.data.valueInYears
import com.carcoststats.app.data.vehicleAgeYears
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
        assertEquals(688_500.0, estimatedValueAt(base, 3.0, declining), 0.01)
        assertEquals(base * Math.sqrt(0.85), estimatedValueAt(base, 0.5, declining), 0.01)
    }

    @Test fun straightLineLosesTheSameAmountEachYear() {
        assertEquals(850_000.0, estimatedValueAt(base, 1.0, straight), 0.01)
        assertEquals(750_000.0, estimatedValueAt(base, 2.0, straight), 0.01)
        assertEquals(650_000.0, estimatedValueAt(base, 3.0, straight), 0.01)
        assertEquals(925_000.0, estimatedValueAt(base, 0.5, straight), 0.01)
    }

    @Test fun valueNeverFallsBelowTheFloor() {
        assertEquals(100_000.0, estimatedValueAt(base, 40.0, declining), 0.01)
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
            resaleHaircutPercent = 99.0, expectedKmPerYear = 5, extraKmPenaltyPercentPer10k = 90.0
        ).sanitized()
        assertEquals(90.0, s.firstYearDropPercent, 0.0)
        assertEquals(0.0, s.annualRatePercent, 0.0)
        assertEquals(100.0, s.floorPercent, 0.0)
        assertEquals(90.0, s.resaleHaircutPercent, 0.0)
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
        assertEquals(e.currentValue * 0.9, e.resaleEstimate, 0.01)               // default 10% resale haircut
        assertEquals(base - e.currentValue, e.depreciationAmount, 0.01)
        assertTrue(e.depreciationPercent in 23.0..24.0)
        assertTrue(e.effectiveAnnualPercent!! in 12.0..13.0)
        assertEquals(1_500_000.0 - e.resaleEstimate, e.netOwnershipCost, 0.01)
        assertEquals(e.netOwnershipCost / 20_000, e.netCostPerKm!!, 0.0001)
    }

    @Test fun resaleIsAlwaysBelowTheEstimatedValue() {
        val e = estimateDepreciation(base, "2023-11-29", declining, 30_000, 1_400_000.0, today)!!
        assertTrue(e.resaleEstimate < e.currentValue)
        assertEquals(e.currentValue, estimateDepreciation(base, "2023-11-29", declining.copy(resaleHaircutPercent = 0.0), 30_000, 1_400_000.0, today)!!.resaleEstimate, 0.01)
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

    @Test fun priceBasisIncludesExShowroomRegistrationAndMonthlyInsurance() {
        val withRenewal = CarProfile(
            exShowroomPrice = 900_000.0,
            registrationAndTax = 100_000.0,
            insurancePremium = 24_000.0,
            insuranceTermValue = 1,
            insuranceTermUnit = InsuranceTermUnit.YEARS
        )
        assertEquals(2_000.0, monthlyInsuranceValue(withRenewal), 0.01)
        assertEquals(1_002_000.0, depreciationBasePrice(withRenewal), 0.01)

        val withInitialOnly = CarProfile(
            exShowroomPrice = 900_000.0,
            registrationAndTax = 100_000.0,
            initialInsurance = 24_000.0
        )
        assertEquals(2_000.0, monthlyInsuranceValue(withInitialOnly), 0.01)
        assertEquals(1_002_000.0, depreciationBasePrice(withInitialOnly), 0.01)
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

    @Test fun priceBasisCanExcludeRegistrationAndInsurance() {
        val profile = CarProfile(
            exShowroomPrice = 900_000.0,
            registrationAndTax = 100_000.0,
            insurancePremium = 24_000.0
        )
        assertEquals(900_000.0, depreciationBasePrice(profile, includeRegAndInsurance = false), 0.01)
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
}
