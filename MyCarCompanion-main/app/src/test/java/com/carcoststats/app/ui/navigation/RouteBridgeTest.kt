package com.carcoststats.app.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteBridgeTest {
    private fun fresh() = NavigationState().let { it to NavigationActions(it) }

    @Test
    fun currentRouteFollowsTabAndMoreDestination() {
        val (state, actions) = fresh()
        assertEquals(DashboardRoute, state.currentRoute)
        actions.selectTab(AppTab.COSTS)
        assertEquals(CostsRoute, state.currentRoute)
        actions.openMore(MoreDestination.SETTINGS)
        assertEquals(SettingsRoute, state.currentRoute)
        actions.navigateBack()
        assertEquals(CostsRoute, state.currentRoute)
    }

    @Test
    fun navigateToEveryTabAndMoreRouteLandsOnThatRoute() {
        val routes = AppTab.entries.map { it.toRoute() } +
            MoreDestination.entries.map { it.toRoute() }
        routes.forEach { route ->
            val (state, actions) = fresh()
            actions.navigate(route)
            assertEquals(route, state.currentRoute)
        }
    }

    @Test
    fun backAfterNavigateToMoreRouteReturnsToOrigin() {
        val (state, actions) = fresh()
        actions.navigate(TripsRoute)
        assertTrue(actions.navigateBack())
        assertEquals(DashboardRoute, state.currentRoute)
    }

    @Test
    fun newFuelAndExpenseEntriesOpenTheHomeDialogsWithoutChangingTab() {
        val (state, actions) = fresh()
        actions.selectTab(AppTab.TIMELINE)
        actions.navigate(FuelEntryRoute())
        assertEquals(FuelRequest.AddOverlay, state.fuelRequest)
        actions.navigate(ExpenseEntryRoute())
        assertEquals(ExpenseRequest.AddOverlay, state.expenseRequest)
        assertEquals(AppTab.TIMELINE, state.currentTab)
    }

    @Test
    fun editEntriesSetTheEditRequestAndSwitchTab() {
        val (state, actions) = fresh()
        actions.navigate(FuelEntryRoute(id = 7L))
        assertEquals(FuelRequest.Edit(7L), state.fuelRequest)
        assertEquals(AppTab.FUEL, state.currentTab)

        actions.navigate(ExpenseEntryRoute(id = 9L))
        assertEquals(ExpenseRequest.Edit(9L), state.expenseRequest)
        assertEquals(AppTab.COSTS, state.currentTab)
    }

    @Test
    fun billRouteSetsBillEditIdAndLeavesTheTabAlone() {
        val (state, actions) = fresh()
        actions.selectTab(AppTab.COSTS)
        actions.navigate(ExpenseEntryRoute(id = 3L, billId = "bill-1"))
        assertEquals(ExpenseRequest.EditBill("bill-1"), state.expenseRequest)
        assertEquals(AppTab.COSTS, state.currentTab)
    }

    @Test
    fun tripDetailOpensTripsWithTheRequestedId() {
        val (state, actions) = fresh()
        actions.navigate(TripDetailRoute(5L))
        assertEquals(5L, state.tripOpenRequest)
        assertEquals(TripsRoute, state.currentRoute)
    }

    @Test
    fun addSheetOpensTheSpeedDialAndBackClosesIt() {
        val (state, actions) = fresh()
        actions.navigate(AddSheetRoute)
        assertTrue(state.speedDialOpen)
        assertTrue(actions.navigateBack())
        assertFalse(state.speedDialOpen)
    }

    @Test
    fun fuelRequestStartsEmptyAndLastRequestWins() {
        val (state, actions) = fresh()
        assertEquals(FuelRequest.None, state.fuelRequest)
        actions.navigate(FuelEntryRoute())
        actions.navigate(FuelEntryRoute(id = 4L))
        assertEquals(FuelRequest.Edit(4L), state.fuelRequest)
    }

    @Test
    fun quickActionAndSetupStepOpenTheAddFormInsideTheFuelTab() {
        val (state, actions) = fresh()
        actions.handleQuickAction(AppRoutes.ACTION_ADD_FUEL)
        assertEquals(AppTab.FUEL, state.currentTab)
        assertEquals(FuelRequest.AddInTab, state.fuelRequest)

        val (state2, actions2) = fresh()
        actions2.openSetupStep(com.carcoststats.app.domain.costs.SetupStep.FIRST_FUEL)
        assertEquals(AppTab.FUEL, state2.currentTab)
        assertEquals(FuelRequest.AddInTab, state2.fuelRequest)
    }

    @Test
    fun expenseRequestStartsEmptyAndLastRequestWins() {
        val (state, actions) = fresh()
        assertEquals(ExpenseRequest.None, state.expenseRequest)
        actions.navigate(ExpenseEntryRoute())
        actions.navigate(ExpenseEntryRoute(id = 2L, billId = "b-9"))
        assertEquals(ExpenseRequest.EditBill("b-9"), state.expenseRequest)
    }

    @Test
    fun expenseQuickActionOpensTheAddFormInsideTheCostsTab() {
        val (state, actions) = fresh()
        actions.handleQuickAction(AppRoutes.ACTION_ADD_EXPENSE)
        assertEquals(AppTab.COSTS, state.currentTab)
        assertEquals(ExpenseRequest.AddInTab, state.expenseRequest)
    }

    @Test
    fun fuelAndExpenseRequestsAreIndependent() {
        val (state, actions) = fresh()
        actions.navigate(FuelEntryRoute())
        actions.navigate(ExpenseEntryRoute())
        assertEquals(FuelRequest.AddOverlay, state.fuelRequest)
        assertEquals(ExpenseRequest.AddOverlay, state.expenseRequest)
    }

    @Test
    fun setupStepsOpenTheMatchingAddForm() {
        val (state, actions) = fresh()
        actions.openSetupStep(com.carcoststats.app.domain.costs.SetupStep.DOCUMENTS)
        assertEquals(MoreDestination.DOCUMENTS, state.moreDestination)
        assertEquals(AddRequest.Document, state.addRequest)

        val (state2, actions2) = fresh()
        actions2.openSetupStep(com.carcoststats.app.domain.costs.SetupStep.REMINDERS)
        assertEquals(MoreDestination.MAINTENANCE, state2.moreDestination)
        assertEquals(0, state2.remindersSection)
        assertEquals(AddRequest.Reminder, state2.addRequest)
    }

    @Test
    fun addRequestStartsEmpty() {
        assertEquals(AddRequest.None, NavigationState().addRequest)
    }
}
