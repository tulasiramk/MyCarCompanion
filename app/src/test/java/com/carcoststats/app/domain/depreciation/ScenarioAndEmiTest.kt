package com.carcoststats.app.domain.depreciation

import com.carcoststats.app.data.backup.BackupJsonHelper
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.domain.depreciation.DEFAULT_AVERAGE_ADJUST
import com.carcoststats.app.domain.depreciation.DEFAULT_CONSERVATIVE_ADJUST
import com.carcoststats.app.domain.depreciation.DEFAULT_OPTIMISTIC_ADJUST
import com.carcoststats.app.domain.depreciation.DepreciationAssumptions
import com.carcoststats.app.domain.costs.EmiSchedule
import com.carcoststats.app.domain.depreciation.GlobalDepreciationSettings
import com.carcoststats.app.data.backup.VehicleBackup
import com.carcoststats.app.domain.depreciation.legacyHaircutsToAdjustments
import com.carcoststats.app.domain.depreciation.resolveDepreciationAssumptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Resale scenarios (-5 / 0 / +5) and EMI auto-counting. */
class ScenarioAndEmiTest {

    // ---------- scenarios ----------

    @Test fun scenarioDefaultsAreMinus5Zero5() {
        val a = DepreciationAssumptions()
        assertEquals(-5.0, a.conservativeAdjustPercent, 0.0)
        assertEquals(0.0, a.averageAdjustPercent, 0.0)
        assertEquals(5.0, a.optimisticAdjustPercent, 0.0)
        assertEquals(-5.0, DEFAULT_CONSERVATIVE_ADJUST, 0.0)
        assertEquals(0.0, DEFAULT_AVERAGE_ADJUST, 0.0)
        assertEquals(5.0, DEFAULT_OPTIMISTIC_ADJUST, 0.0)
        assertEquals(0.95, a.conservativeFactor, 1e-9)
        assertEquals(1.0, a.averageFactor, 1e-9)
        assertEquals(1.05, a.optimisticFactor, 1e-9)
    }

    @Test fun oldHaircutDefaultsBecomeTheNewDefaults() {
        assertEquals(Triple(-5.0, 0.0, 5.0), legacyHaircutsToAdjustments(10.0, 15.0, 10.0, 5.0))
    }

    @Test fun customisedHaircutsFlipSign() {
        assertEquals(Triple(-20.0, -12.0, -4.0), legacyHaircutsToAdjustments(10.0, 20.0, 12.0, 4.0))
    }

    @Test fun legacySingleResaleHaircutOverridesAverage() {
        // The old model used resaleHaircutPercent instead of the Average haircut when it was not 10.
        assertEquals(Triple(-15.0, -7.0, -5.0), legacyHaircutsToAdjustments(7.0, 15.0, 10.0, 5.0))
    }

    @Test fun vehiclesWithoutOverrideTakeTheGlobalScenarios() {
        val global = GlobalDepreciationSettings(conservativeAdjustPercent = -8.0, averageAdjustPercent = 1.0, optimisticAdjustPercent = 7.0)
        val resolved = resolveDepreciationAssumptions(null, global, isUsedVehicle = false)
        assertEquals(-8.0, resolved.conservativeAdjustPercent, 0.0)
        assertEquals(1.0, resolved.averageAdjustPercent, 0.0)
        assertEquals(7.0, resolved.optimisticAdjustPercent, 0.0)
    }

    @Test fun vehicleOverrideKeepsItsOwnScenarios() {
        val global = GlobalDepreciationSettings(conservativeAdjustPercent = -8.0)
        val own = DepreciationAssumptions(hasVehicleOverride = true, conservativeAdjustPercent = -2.0, optimisticAdjustPercent = 3.0)
        val resolved = resolveDepreciationAssumptions(own, global)
        assertEquals(-2.0, resolved.conservativeAdjustPercent, 0.0)
        assertEquals(3.0, resolved.optimisticAdjustPercent, 0.0)
    }

    @Test fun oldBackupWithDefaultHaircutsReadsAsNewDefaults() {
        val json = """{"version":2,"vehicles":[{"carProfile":{"name":"Old"},"fuelLogs":[],"expenseLogs":[],"reminders":[],
            "depreciation":{"method":"DECLINING_BALANCE","firstYearDropPercent":15,"annualRatePercent":10,"floorPercent":10,
            "resaleHaircutPercent":10,"expectedKmPerYear":12000,"extraKmPenaltyPercentPer10k":0}}]}"""
        val d = BackupJsonHelper.parseBackup(json).payload.vehicles[0].depreciation!!
        assertEquals(-5.0, d.conservativeAdjustPercent, 0.0)
        assertEquals(0.0, d.averageAdjustPercent, 0.0)
        assertEquals(5.0, d.optimisticAdjustPercent, 0.0)
    }

    @Test fun oldBackupWithCustomHaircutsIsConverted() {
        val json = """{"version":2,"vehicles":[{"carProfile":{"name":"Old"},"fuelLogs":[],"expenseLogs":[],"reminders":[],
            "depreciation":{"resaleHaircutPercent":10,"conservativeHaircutPercent":20,"averageHaircutPercent":12,"optimisticHaircutPercent":4}}]}"""
        val d = BackupJsonHelper.parseBackup(json).payload.vehicles[0].depreciation!!
        assertEquals(-20.0, d.conservativeAdjustPercent, 0.0)
        assertEquals(-12.0, d.averageAdjustPercent, 0.0)
        assertEquals(-4.0, d.optimisticAdjustPercent, 0.0)
    }

    // ---------- EMI schedule ----------

    private val first = LocalDate.of(2026, 1, 15)

    @Test fun nothingPaidBeforeTheFirstDueDate() {
        assertEquals(0, EmiSchedule.countPaid(first, LocalDate.of(2026, 1, 14), 60))
    }

    @Test fun anEmiCountsOnItsDueDate() {
        assertEquals(1, EmiSchedule.countPaid(first, LocalDate.of(2026, 1, 15), 60))
        assertEquals(1, EmiSchedule.countPaid(first, LocalDate.of(2026, 2, 14), 60))
        assertEquals(2, EmiSchedule.countPaid(first, LocalDate.of(2026, 2, 15), 60))
        assertEquals(12, EmiSchedule.countPaid(first, LocalDate.of(2026, 12, 15), 60))
        assertEquals(13, EmiSchedule.countPaid(first, LocalDate.of(2027, 1, 15), 60))
    }

    @Test fun countIsCappedAtTheTenure() {
        assertEquals(12, EmiSchedule.countPaid(first, LocalDate.of(2030, 6, 1), 12))
        assertTrue(EmiSchedule.countPaid(first, LocalDate.of(2030, 6, 1), 0) > 12) // unknown tenure: no cap
    }

    @Test fun dayThatMonthLacksFallsOnTheLastDay() {
        val thirtyFirst = LocalDate.of(2026, 1, 31)
        assertEquals(LocalDate.of(2026, 2, 28), EmiSchedule.dueDate(thirtyFirst, 1))
        assertEquals(LocalDate.of(2026, 3, 31), EmiSchedule.dueDate(thirtyFirst, 2))
        assertEquals(LocalDate.of(2026, 4, 30), EmiSchedule.dueDate(thirtyFirst, 3))
        assertEquals(1, EmiSchedule.countPaid(thirtyFirst, LocalDate.of(2026, 2, 27), 24))
        assertEquals(2, EmiSchedule.countPaid(thirtyFirst, LocalDate.of(2026, 2, 28), 24))
    }

    @Test fun nextDueIsTheFollowingEmiAndNullWhenDone() {
        assertEquals(LocalDate.of(2026, 1, 15), EmiSchedule.nextDue(first, LocalDate.of(2026, 1, 1), 12))
        assertEquals(LocalDate.of(2026, 3, 15), EmiSchedule.nextDue(first, LocalDate.of(2026, 2, 20), 12))
        assertNull(EmiSchedule.nextDue(first, LocalDate.of(2027, 1, 15), 12))
    }

    // ---------- profile integration ----------

    private fun loan(auto: Boolean, firstDate: String = "2026-01-15", manualPaid: Int = 3) = CarProfile(
        loanPrincipal = 600_000.0, annualInterestRate = 9.0, emiMonthsTotal = 60,
        emiMonthsPaid = manualPaid, emiAutoTrack = auto, emiFirstDate = firstDate
    )

    @Test fun manualModeKeepsTheTypedFigure() {
        assertEquals(3, loan(auto = false).emisPaidOn(LocalDate.of(2026, 12, 20)))
    }

    @Test fun autoModeCountsFromTheCalendar() {
        assertEquals(12, loan(auto = true).emisPaidOn(LocalDate.of(2026, 12, 20)))
    }

    @Test fun autoModeWithoutAValidDateFallsBackToManual() {
        assertEquals(3, loan(auto = true, firstDate = "").emisPaidOn(LocalDate.of(2026, 12, 20)))
        assertEquals(3, loan(auto = true, firstDate = "not a date").emisPaidOn(LocalDate.of(2026, 12, 20)))
    }

    @Test fun balanceAndInterestFollowTheAutoCount() {
        val day = LocalDate.of(2026, 12, 20)
        val auto = loan(auto = true)
        val manual12 = loan(auto = false, manualPaid = 12)
        assertEquals(manual12.calculateRemainingLoanBalance(day), auto.calculateRemainingLoanBalance(day), 0.01)
        assertEquals(manual12.calculateEmiInterestPaid(day), auto.calculateEmiInterestPaid(day), 0.01)
        assertTrue(auto.calculateRemainingLoanBalance(day) < loan(auto = false).calculateRemainingLoanBalance(day))
    }

    @Test fun emiSettingsSurviveABackupRoundTrip() {
        val v = VehicleBackup(loan(auto = true, firstDate = "2026-03-05"), emptyList(), emptyList(), emptyList())
        val parsed = BackupJsonHelper.parseBackup(BackupJsonHelper.vehiclesToJsonString(listOf(v))).payload.vehicles[0].carProfile
        assertTrue(parsed.emiAutoTrack)
        assertEquals("2026-03-05", parsed.emiFirstDate)
    }
}
