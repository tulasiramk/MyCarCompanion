package com.carcoststats.app.domain.trips

import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.trips.Trip
import com.carcoststats.app.domain.trips.activeTripId
import com.carcoststats.app.domain.trips.recentPlaces
import com.carcoststats.app.data.trips.routeKey
import com.carcoststats.app.data.trips.routeLabelOf
import com.carcoststats.app.domain.trips.routeStats
import com.carcoststats.app.domain.trips.summarizeTrip
import com.carcoststats.app.domain.trips.tripChoices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TripRouteTest {
    private fun trip(id: Long, from: String, to: String, start: String = "2026-10-01", end: String = "2026-10-02", name: String = "T$id") =
        Trip(id = id, name = name, startDate = start, endDate = end, startOdometerKm = 1000, endOdometerKm = 1200, fromPlace = from, toPlace = to)

    private fun summary(t: Trip, cost: Double) =
        summarizeTrip(t, listOf(FuelLog(id = t.id, date = t.startDate, odometerKm = 1000, liters = 10.0, totalCost = cost)), emptyList())

    @Test fun routeLabelReadsNaturally() {
        assertEquals("Pune \u2192 Goa", routeLabelOf("Pune", "Goa"))
        assertEquals("from Pune", routeLabelOf(" Pune ", ""))
        assertEquals("to Goa", routeLabelOf("", "Goa"))
        assertEquals("", routeLabelOf("  ", ""))
        assertEquals("Pune \u2192 Goa", trip(1, "Pune", "Goa").routeLabel)
    }

    @Test fun routeKeyIgnoresCaseButNotDirection() {
        assertEquals(routeKey("Pune", "Goa"), routeKey(" pune ", "GOA"))
        assertTrue(routeKey("Pune", "Goa") != routeKey("Goa", "Pune"))
        assertEquals("", routeKey("Pune", ""))
    }

    @Test fun routeStatsAverageTripsOnTheSameRoute() {
        val s = listOf(
            summary(trip(1, "Pune", "Goa", start = "2026-01-01"), 4000.0),
            summary(trip(2, "pune", "goa", start = "2026-06-01"), 6000.0),
            summary(trip(3, "Pune", "Mumbai"), 1000.0),
            summary(trip(4, "", "Goa"), 9999.0)                 // no start: not a route
        )
        val stats = routeStats(s)
        assertEquals(2, stats.size)
        assertEquals(2, stats[0].tripCount)
        assertEquals(5000.0, stats[0].averageCost, 0.001)
        assertEquals("pune \u2192 goa", stats[0].label.lowercase())   // label comes from the newest trip
        assertEquals(25.0, stats[0].averageCostPerKm!!, 0.001)       // 5000 / 200 km
        assertEquals(1, stats[1].tripCount)
    }

    @Test fun routeStatsEmptyWithoutRoutes() {
        assertTrue(routeStats(listOf(summary(trip(1, "", ""), 100.0))).isEmpty())
        assertTrue(routeStats(emptyList()).isEmpty())
    }

    @Test fun recentPlacesAreDistinctAndNewestFirst() {
        val places = recentPlaces(
            listOf(
                trip(1, "Pune", "Goa", start = "2026-01-01"),
                trip(2, "Pune", "Mumbai", start = "2026-05-01"),
                trip(3, "", "", start = "2026-07-01")
            )
        )
        assertEquals(listOf("Mumbai", "Pune", "Goa"), places)
        assertEquals(1, recentPlaces(listOf(trip(1, "A", "B"), trip(2, "C", "D")), limit = 1).size)
    }

    @Test fun tripChoicesListOngoingFirst() {
        val trips = listOf(
            trip(1, "", "", start = "2026-01-01", end = "2026-01-03"),
            trip(2, "", "", start = "2026-02-01", end = ""),
            trip(3, "", "", start = "2026-03-01", end = "2026-03-02")
        )
        assertEquals(listOf(2L, 3L, 1L), tripChoices(trips).map { it.id })
        assertEquals(2, tripChoices(trips, limit = 2).size)
    }

    @Test fun autoTripOnlyWhileOngoing() {
        val ongoing = trip(5, "", "", end = "")
        val finished = trip(6, "", "")
        assertEquals(5L, activeTripId(listOf(ongoing, finished), 5L))
        assertEquals(0L, activeTripId(listOf(ongoing, finished), 6L))
        assertEquals(0L, activeTripId(listOf(ongoing), 99L))
        assertEquals(0L, activeTripId(listOf(ongoing), 0L))
    }

    @Test fun tripsWithoutRouteStayValid() {
        val t = Trip(id = 1, name = "Old", startDate = "2026-01-01")
        assertEquals("", t.fromPlace)
        assertEquals("", t.routeLabel)
        assertNull(summary(t, 100.0).costPerKm)
    }
}
