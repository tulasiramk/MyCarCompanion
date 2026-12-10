package com.carcoststats.app.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoutesTest {
    @Test
    fun everyTabMapsToARouteThatMapsBack() {
        AppTab.entries.forEach { tab -> assertEquals(tab, tab.toRoute().tabOrNull()) }
    }

    @Test
    fun everyMoreDestinationMapsToARouteInTheMoreTab() {
        MoreDestination.entries.forEach { dest ->
            assertEquals(AppTab.MORE, dest.toRoute().tabOrNull())
        }
    }

    @Test
    fun moreSubPagesRoundTripAndHubIsNotASubPage() {
        MoreDestination.entries.filter { it != MoreDestination.HUB }.forEach { dest ->
            assertEquals(dest, dest.toRoute().moreDestinationOrNull())
        }
        assertNull(MoreDestination.HUB.toRoute().moreDestinationOrNull())
    }

    @Test
    fun entryRoutesBelongToNoTab() {
        listOf(FuelEntryRoute(), ExpenseEntryRoute(), TripDetailRoute(1L), AddSheetRoute)
            .forEach { assertNull(it.tabOrNull()) }
    }

    @Test
    fun entryRoutesDefaultToNew() {
        assertEquals(0L, FuelEntryRoute().id)
        assertEquals(0L, ExpenseEntryRoute().id)
        assertEquals("", ExpenseEntryRoute().billId)
    }
}
