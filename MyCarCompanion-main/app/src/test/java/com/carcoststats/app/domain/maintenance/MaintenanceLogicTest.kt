package com.carcoststats.app.domain.maintenance

import com.carcoststats.app.data.maintenance.MaintenanceCategory
import com.carcoststats.app.data.maintenance.MaintenanceInterval
import com.carcoststats.app.data.maintenance.MaintenanceRecord
import com.carcoststats.app.data.reminders.ReminderStage
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.FuelType
import com.carcoststats.app.domain.maintenance.averageKmPerDay
import com.carcoststats.app.domain.maintenance.buildMaintenanceStatuses
import com.carcoststats.app.domain.maintenance.maintenanceExpenseCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import com.carcoststats.app.domain.maintenance.MaintenanceStatus

class MaintenanceLogicTest {
    private val today = LocalDate.parse("2026-11-29")
    private val oil = MaintenanceCategory(id = 1, key = "OIL_CHANGE", name = "Oil change", defaultIntervalKm = 10000, defaultIntervalMonths = 12)
    private val battery = MaintenanceCategory(id = 2, key = "BATTERY", name = "Battery", defaultIntervalKm = 0, defaultIntervalMonths = 36)
    private val custom = MaintenanceCategory(id = 3, key = "", name = "Alignment", defaultIntervalKm = 0, defaultIntervalMonths = 0)

    private fun rec(id: Long, cat: Long, date: String, odo: Int) =
        MaintenanceRecord(id = id, vehicleId = 1, categoryId = cat, date = date, odometerKm = odo)

    private fun status(list: List<com.carcoststats.app.domain.maintenance.MaintenanceStatus>, id: Long) = list.first { it.category.id == id }

    @Test fun nextDueComesFromLastServiceAndInterval() {
        val s = buildMaintenanceStatuses(listOf(oil), emptyList(), listOf(rec(1, 1, "2026-06-01", 20000)), 21000, null, today)
        val st = status(s, 1)
        assertEquals("2027-06-01", st.dueDate)
        assertEquals(30000, st.dueOdometerKm)
        assertEquals(ReminderStage.NONE, st.stage)
        assertEquals(9000, st.kmRemaining)
    }

    @Test fun usesTheMostRecentRecordForACategory() {
        val s = buildMaintenanceStatuses(listOf(oil), emptyList(),
            listOf(rec(1, 1, "2025-01-01", 5000), rec(2, 1, "2026-09-01", 25000)), 26000, null, today)
        assertEquals(35000, status(s, 1).dueOdometerKm)
    }

    @Test fun overdueByDateIsFlagged() {
        val s = buildMaintenanceStatuses(listOf(oil), emptyList(), listOf(rec(1, 1, "2025-10-01", 20000)), 22000, null, today)
        assertEquals(ReminderStage.OVERDUE, status(s, 1).stage)
    }

    @Test fun overdueByOdometerIsFlagged() {
        val s = buildMaintenanceStatuses(listOf(oil), emptyList(), listOf(rec(1, 1, "2026-10-01", 20000)), 31000, null, today)
        val st = status(s, 1)
        assertEquals(ReminderStage.OVERDUE, st.stage)
        assertEquals(-1000, st.kmRemaining)
    }

    @Test fun dueSoonByOdometerWithin500Km() {
        val s = buildMaintenanceStatuses(listOf(oil), emptyList(), listOf(rec(1, 1, "2026-10-01", 20000)), 29700, null, today)
        assertEquals(ReminderStage.ODO_SOON, status(s, 1).stage)
    }

    @Test fun userIntervalOverridesTheDefault() {
        val override = MaintenanceInterval(1, 1, intervalKm = 5000, intervalMonths = 6)
        val s = buildMaintenanceStatuses(listOf(oil), listOf(override), listOf(rec(1, 1, "2026-06-01", 20000)), 21000, null, today)
        val st = status(s, 1)
        assertEquals("2026-12-01", st.dueDate)
        assertEquals(25000, st.dueOdometerKm)
    }

    @Test fun dateOnlyCategoryHasNoOdometerTarget() {
        val s = buildMaintenanceStatuses(listOf(battery), emptyList(), listOf(rec(1, 2, "2024-01-01", 0)), 20000, null, today)
        val st = status(s, 2)
        assertEquals("2027-01-01", st.dueDate)
        assertEquals(0, st.dueOdometerKm)
        assertNull(st.kmRemaining)
    }

    @Test fun categoriesWithNothingLoggedAreUntrackedNotGuessed() {
        val s = buildMaintenanceStatuses(listOf(oil), emptyList(), emptyList(), 20000, null, today)
        val st = status(s, 1)
        assertFalse(st.isTracked)
        assertEquals(ReminderStage.NONE, st.stage)
        assertEquals("", st.dueDate)
    }

    @Test fun noIntervalMeansNoSchedule() {
        val s = buildMaintenanceStatuses(listOf(custom), emptyList(), listOf(rec(1, 3, "2026-01-01", 1000)), 5000, null, today)
        assertFalse(status(s, 3).hasSchedule)
        assertEquals(ReminderStage.NONE, status(s, 3).stage)
    }

    @Test fun predictionUsesDrivingRateWhenItBeatsTheDate() {
        // 9,000 km left at 100 km/day = 90 days, well before the 12-month date
        val s = buildMaintenanceStatuses(listOf(oil), emptyList(), listOf(rec(1, 1, "2026-10-01", 20000)), 21000, 100.0, today)
        assertEquals(today.plusDays(90).toString(), status(s, 1).expectedDate)
    }

    @Test fun predictionFallsBackToDueDateWithoutDrivingData() {
        val s = buildMaintenanceStatuses(listOf(oil), emptyList(), listOf(rec(1, 1, "2026-10-01", 20000)), 21000, null, today)
        assertEquals("2027-10-01", status(s, 1).expectedDate)
    }

    @Test fun mostUrgentIsListedFirstAndUntrackedLast() {
        val s = buildMaintenanceStatuses(listOf(oil, battery, custom), emptyList(),
            listOf(rec(1, 1, "2026-10-01", 20000), rec(2, 2, "2023-01-01", 0)), 21000, null, today)
        assertEquals(2L, s.first().category.id)   // battery overdue
        assertEquals(3L, s.last().category.id)
    }

    // ---- driving rate ----

    @Test fun averageKmPerDayFromReadings() {
        val v = averageKmPerDay(listOf("2026-01-01" to 1000, "2026-03-02" to 4000))
        assertNotNull(v)
        assertEquals(50.0, v!!, 0.01)   // 3000 km over 60 days
    }

    @Test fun averageKmPerDayIgnoresBackwardsReadings() {
        val v = averageKmPerDay(listOf("2026-01-01" to 1000, "2026-01-20" to 100, "2026-03-02" to 4000))
        assertEquals(50.0, v!!, 0.01)
    }

    @Test fun averageKmPerDayNeedsEnoughData() {
        assertNull(averageKmPerDay(emptyList()))
        assertNull(averageKmPerDay(listOf("2026-01-01" to 1000)))
        assertNull(averageKmPerDay(listOf("2026-01-01" to 1000, "2026-01-05" to 1200)))   // under two weeks
        assertNull(averageKmPerDay(listOf("2026-01-01" to 1000, "2026-03-01" to 1000)))   // no distance
    }

    @Test fun maintenanceCostsAreFiledUnderSensibleExpenseCategories() {
        assertEquals(ExpenseCategory.SERVICE, maintenanceExpenseCategory("OIL_CHANGE"))
        assertEquals(ExpenseCategory.SPARES, maintenanceExpenseCategory("BATTERY"))
        assertEquals(ExpenseCategory.MAINTENANCE, maintenanceExpenseCategory(""))
        assertTrue(maintenanceExpenseCategory("BRAKE") == ExpenseCategory.MAINTENANCE)
    }

    @Test
    fun suggestedIntervalsDependOnFuelTypeAndVehicleAge() {
        val evOil = suggestedServiceInterval("OIL_CHANGE", FuelType.EV, vehicleAgeYears = 2)
        assertEquals(0, evOil.intervalKm)
        assertEquals(0, evOil.intervalMonths)

        val evBrakes = suggestedServiceInterval("BRAKE", FuelType.EV, vehicleAgeYears = 2)
        assertEquals(50000, evBrakes.intervalKm)

        val oldPetrolService = suggestedServiceInterval("GENERAL_SERVICE", FuelType.PETROL, vehicleAgeYears = 8)
        assertEquals(8000, oldPetrolService.intervalKm)

        val newPetrolService = suggestedServiceInterval("GENERAL_SERVICE", FuelType.PETROL, vehicleAgeYears = 2)
        assertEquals(10000, newPetrolService.intervalKm)

        val profile = CarProfile(manufacturingYear = 2018, manufacturingMonth = 1)
        assertEquals(8, vehicleAgeYears(profile, LocalDate.parse("2026-05-01")))
    }
}
