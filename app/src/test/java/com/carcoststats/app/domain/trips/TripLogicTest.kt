package com.carcoststats.app.domain.trips

import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.trips.Trip
import com.carcoststats.app.data.trips.TripItemType
import com.carcoststats.app.data.trips.TripLink
import com.carcoststats.app.domain.trips.linkableEntries
import com.carcoststats.app.domain.trips.summarizeAllTrips
import com.carcoststats.app.domain.trips.summarizeTrip
import com.carcoststats.app.domain.trips.tripOverview
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TripLogicTest {
    private fun fuel(id: Long, date: String, odo: Int, cost: Double, liters: Double = 10.0) =
        FuelLog(id = id, date = date, odometerKm = odo, liters = liters, totalCost = cost)

    private fun exp(id: Long, date: String, cat: ExpenseCategory, cost: Double, odo: Int = 0) =
        ExpenseLog(id = id, date = date, odometerKm = odo, category = cat, title = cat.label, cost = cost)

    private val goa = Trip(id = 1, name = "Goa", startDate = "2026-10-01", endDate = "2026-10-05", startOdometerKm = 10000, endOdometerKm = 10800)

    @Test fun totalsAndBreakdownAddUp() {
        val s = summarizeTrip(
            goa,
            listOf(fuel(1, "2026-10-01", 10000, 3000.0, 30.0), fuel(2, "2026-10-04", 10600, 2000.0, 20.0)),
            listOf(
                exp(1, "2026-10-02", ExpenseCategory.TOLL, 450.0),
                exp(2, "2026-10-02", ExpenseCategory.PARKING, 100.0),
                exp(3, "2026-10-03", ExpenseCategory.FOOD, 1500.0),
                exp(4, "2026-10-03", ExpenseCategory.ACCOMMODATION, 6000.0),
                exp(5, "2026-10-04", ExpenseCategory.FINES, 500.0)
            )
        )
        assertEquals(5000.0, s.fuelCost, 0.001)
        assertEquals(450.0, s.tollCost, 0.001)
        assertEquals(1500.0, s.foodCost, 0.001)
        assertEquals(6000.0, s.accommodationCost, 0.001)
        assertEquals(500.0, s.otherCost, 0.001)            // fines land in "other"
        assertEquals(13550.0, s.totalCost, 0.001)
        assertEquals(50.0, s.fuelLiters, 0.001)
        assertEquals(7, s.itemCount)
    }

    @Test fun costPerKmUsesTripOdometer() {
        val s = summarizeTrip(goa, listOf(fuel(1, "2026-10-01", 10000, 8000.0)), emptyList())
        assertEquals(800, s.distanceKm)
        assertEquals(10.0, s.costPerKm!!, 0.001)
    }

    @Test fun distanceFallsBackToLinkedReadings() {
        val t = goa.copy(startOdometerKm = 0, endOdometerKm = 0)
        val s = summarizeTrip(t, listOf(fuel(1, "2026-10-01", 10000, 2000.0), fuel(2, "2026-10-04", 10500, 2000.0)), emptyList())
        assertEquals(500, s.distanceKm)
        assertEquals(8.0, s.costPerKm!!, 0.001)
    }

    @Test fun unknownDistanceGivesNoCostPerKmInsteadOfGuessing() {
        val t = goa.copy(startOdometerKm = 0, endOdometerKm = 0)
        val s = summarizeTrip(t, listOf(fuel(1, "2026-10-01", 10000, 2000.0)), listOf(exp(1, "2026-10-02", ExpenseCategory.TOLL, 100.0)))
        assertNull(s.distanceKm)
        assertNull(s.costPerKm)
    }

    @Test fun endOdometerNotAboveStartIsIgnored() {
        val t = goa.copy(startOdometerKm = 10000, endOdometerKm = 9000)
        assertNull(summarizeTrip(t, emptyList(), emptyList()).distanceKm)
    }

    @Test fun durationIsInclusiveAndOngoingTripsHaveNone() {
        assertEquals(5, summarizeTrip(goa, emptyList(), emptyList()).durationDays)
        val ongoing = summarizeTrip(goa.copy(endDate = ""), emptyList(), emptyList())
        assertNull(ongoing.durationDays)
        assertTrue(ongoing.isOngoing)
    }

    @Test fun emptyTripIsSafe() {
        val s = summarizeTrip(goa, emptyList(), emptyList())
        assertEquals(0.0, s.totalCost, 0.0)
        assertEquals(0, s.itemCount)
    }

    @Test fun summariesPickUpOnlyTheirOwnLinkedEntriesAndIgnoreDeletedOnes() {
        val trips = listOf(goa, Trip(id = 2, name = "Ooty", startDate = "2026-11-01"))
        val links = listOf(
            TripLink(1, TripItemType.FUEL, 1),
            TripLink(1, TripItemType.EXPENSE, 10),
            TripLink(2, TripItemType.EXPENSE, 11),
            TripLink(2, TripItemType.EXPENSE, 99)     // entry no longer exists
        )
        val all = summarizeAllTrips(
            trips, links,
            listOf(fuel(1, "2026-10-01", 10000, 1000.0)),
            listOf(exp(10, "2026-10-02", ExpenseCategory.TOLL, 200.0), exp(11, "2026-11-02", ExpenseCategory.FOOD, 300.0))
        )
        assertEquals(listOf("Ooty", "Goa"), all.map { it.trip.name })        // newest first
        assertEquals(1200.0, all.first { it.trip.id == 1L }.totalCost, 0.001)
        assertEquals(300.0, all.first { it.trip.id == 2L }.totalCost, 0.001)
    }

    @Test fun overviewComparesTripsAndGroupsByYear() {
        val a = summarizeTrip(Trip(id = 1, name = "A", startDate = "2025-05-01", startOdometerKm = 0), listOf(fuel(1, "2025-05-01", 1000, 1000.0), fuel(2, "2025-05-02", 1500, 0.0)), emptyList())
        val b = summarizeTrip(Trip(id = 2, name = "B", startDate = "2026-05-01", startOdometerKm = 100, endOdometerKm = 300), emptyList(), listOf(exp(1, "2026-05-01", ExpenseCategory.TOLL, 1000.0)))
        val o = tripOverview(listOf(a, b))
        assertEquals(2, o.tripCount)
        assertEquals(2000.0, o.totalCost, 0.001)
        assertEquals("A", o.cheapestPerKm!!.trip.name)      // 1000 / 500 km = 2 per km vs 5 per km
        assertEquals("B", o.costliestPerKm!!.trip.name)
        assertEquals(listOf("2025" to 1000.0, "2026" to 1000.0), o.yearlyTotals)
        assertEquals(2000.0 / 700, o.avgCostPerKm!!, 0.0001)
    }

    @Test fun overviewOfNothingIsSafe() {
        val o = tripOverview(emptyList())
        assertEquals(0, o.tripCount)
        assertNull(o.avgCostPerKm)
        assertNull(o.cheapestPerKm)
    }

    @Test fun anEntryAlreadyOnATripCannotBeLinkedAgain() {
        val links = listOf(TripLink(1, TripItemType.EXPENSE, 10))
        val (f, e) = linkableEntries(
            goa, links,
            listOf(fuel(1, "2026-10-02", 1, 1.0)),
            listOf(exp(10, "2026-10-02", ExpenseCategory.TOLL, 1.0), exp(11, "2026-10-03", ExpenseCategory.TOLL, 1.0)),
            onlyWithinTripDates = true
        )
        assertEquals(1, f.size)
        assertEquals(listOf(11L), e.map { it.id })
    }

    @Test fun dateFilterLimitsCandidatesToTheTrip() {
        val fuelLogs = listOf(fuel(1, "2026-09-30", 1, 1.0), fuel(2, "2026-10-03", 1, 1.0), fuel(3, "2026-10-06", 1, 1.0))
        val inRange = linkableEntries(goa, emptyList(), fuelLogs, emptyList(), true).first
        assertEquals(listOf(2L), inRange.map { it.id })
        assertEquals(3, linkableEntries(goa, emptyList(), fuelLogs, emptyList(), false).first.size)
        // an ongoing trip has no end, so everything from the start date onward qualifies
        assertEquals(2, linkableEntries(goa.copy(endDate = ""), emptyList(), fuelLogs, emptyList(), true).first.size)
        assertFalse(linkableEntries(goa, emptyList(), fuelLogs, emptyList(), true).first.any { it.id == 1L })
    }
}
