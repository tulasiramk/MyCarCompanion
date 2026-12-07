package com.carcoststats.app.ui.navigation

import com.carcoststats.app.domain.costs.AttentionKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationActionsTest {

    @Test
    fun backReturnsToOriginFromHomeBellAndGear() {
        val state = NavigationState()
        val actions = NavigationActions(state)

        // From Home -> Settings gear -> Back -> Home
        actions.openMore(MoreDestination.SETTINGS)
        assertEquals(AppTab.MORE, state.currentTab)
        assertEquals(MoreDestination.SETTINGS, state.moreDestination)
        assertTrue(actions.navigateBack())
        assertEquals(AppTab.DASHBOARD, state.currentTab)
        assertEquals(MoreDestination.HUB, state.moreDestination)

        // From Fuel -> Bell icon (Reminders) -> Back -> Fuel
        actions.selectTab(AppTab.FUEL)
        actions.openReminders()
        assertEquals(AppTab.MORE, state.currentTab)
        assertEquals(MoreDestination.MAINTENANCE, state.moreDestination)
        assertEquals(0, state.remindersSection)
        assertTrue(actions.navigateBack())
        assertEquals(AppTab.FUEL, state.currentTab)

        // From Home -> Attention (Document) -> Back -> Home
        actions.selectTab(AppTab.DASHBOARD)
        actions.openAttention(AttentionKind.DOCUMENT)
        assertEquals(MoreDestination.DOCUMENTS, state.moreDestination)
        assertTrue(actions.navigateBack())
        assertEquals(AppTab.DASHBOARD, state.currentTab)
    }

    @Test
    fun backFromMoreHubSubPageReturnsToMoreHub() {
        val state = NavigationState()
        val actions = NavigationActions(state)

        actions.selectTab(AppTab.MORE)
        actions.openMore(MoreDestination.TRIPS)
        assertEquals(MoreDestination.TRIPS, state.moreDestination)

        assertTrue(actions.navigateBack())
        assertEquals(AppTab.MORE, state.currentTab)
        assertEquals(MoreDestination.HUB, state.moreDestination)
        assertFalse(actions.navigateBack())
    }

    @Test
    fun orderedSpeedDialActionsPutsMostRecentFirst() {
        assertEquals(
            listOf(SpeedDialAction.FUEL, SpeedDialAction.EXPENSE, SpeedDialAction.TRIP),
            orderedSpeedDialActions(null)
        )
        assertEquals(
            listOf(SpeedDialAction.TRIP, SpeedDialAction.FUEL, SpeedDialAction.EXPENSE),
            orderedSpeedDialActions(SpeedDialAction.TRIP)
        )
        assertEquals(
            listOf(SpeedDialAction.EXPENSE, SpeedDialAction.FUEL, SpeedDialAction.TRIP),
            orderedSpeedDialActions(SpeedDialAction.EXPENSE)
        )
    }
}
