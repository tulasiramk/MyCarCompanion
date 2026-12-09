package com.carcoststats.app.data.trips

import org.junit.Assert.assertEquals
import org.junit.Test

class LinkedElsewhereTest {
    private val links = listOf(
        TripLink(tripId = 1, type = TripItemType.EXPENSE, itemId = 10),
        TripLink(tripId = 2, type = TripItemType.EXPENSE, itemId = 11),
        TripLink(tripId = 2, type = TripItemType.FUEL, itemId = 10)   // fuel id 10 is unrelated to expense 10
    )

    @Test fun countsOnlyExpensesInOtherTrips() {
        assertEquals(1, countExpensesLinkedElsewhere(links, setOf(10L, 11L), targetTripId = 2))
    }

    @Test fun nothingToMoveWhenAlreadyInTargetOrUnlinked() {
        assertEquals(0, countExpensesLinkedElsewhere(links, setOf(11L, 99L), targetTripId = 2))
    }

    @Test fun ignoresFuelLinksWithTheSameId() {
        assertEquals(0, countExpensesLinkedElsewhere(links, setOf(10L), targetTripId = 1))
    }
}
