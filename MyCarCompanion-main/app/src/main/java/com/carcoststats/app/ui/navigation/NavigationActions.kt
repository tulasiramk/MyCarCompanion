package com.carcoststats.app.ui.navigation

import com.carcoststats.app.domain.costs.AttentionKind
import com.carcoststats.app.domain.costs.SetupStep
import com.carcoststats.app.domain.costs.TimelineEntry
import com.carcoststats.app.domain.costs.TimelineKind

class NavigationActions(private val state: NavigationState) {

    fun selectTab(tab: AppTab) {
        state.speedDialOpen = false
        state.backStack.clear()
        if (tab == AppTab.MORE && state.currentTab == AppTab.MORE) {
            state.moreDestination = MoreDestination.HUB
        }
        state.currentTab = tab
    }

    fun navigateBack(): Boolean {
        return when {
            state.speedDialOpen -> {
                state.speedDialOpen = false
                true
            }
            state.backStack.isNotEmpty() -> {
                val origin = state.backStack.removeAt(state.backStack.lastIndex)
                state.currentTab = origin.tab
                state.moreDestination = origin.moreDestination
                state.remindersSection = origin.remindersSection
                true
            }
            state.isMoreSubPage -> {
                state.moreDestination = MoreDestination.HUB
                true
            }
            else -> false
        }
    }

    fun openMore(destination: MoreDestination) {
        state.speedDialOpen = false
        if (state.currentTab == AppTab.MORE && state.moreDestination == destination) return
        pushOrigin()
        state.currentTab = AppTab.MORE
        state.moreDestination = destination
    }

    fun openReminders() {
        state.speedDialOpen = false
        if (state.currentTab == AppTab.MORE &&
            state.moreDestination == MoreDestination.MAINTENANCE &&
            state.remindersSection == 0
        ) {
            return
        }
        pushOrigin()
        state.currentTab = AppTab.MORE
        state.moreDestination = MoreDestination.MAINTENANCE
        state.remindersSection = 0
    }

    fun openAttention(kind: AttentionKind) {
        when (kind) {
            AttentionKind.REMINDER -> openReminders()
            AttentionKind.MAINTENANCE -> {
                state.speedDialOpen = false
                if (!(state.currentTab == AppTab.MORE &&
                        state.moreDestination == MoreDestination.MAINTENANCE &&
                        state.remindersSection == 1)
                ) {
                    pushOrigin()
                }
                state.currentTab = AppTab.MORE
                state.moreDestination = MoreDestination.MAINTENANCE
                state.remindersSection = 1
            }
            AttentionKind.DOCUMENT -> openMore(MoreDestination.DOCUMENTS)
            AttentionKind.INSURANCE -> openMore(MoreDestination.VEHICLE)
        }
    }

    fun openSetupStep(step: SetupStep) {
        when (step) {
            SetupStep.PURCHASE, SetupStep.INSURANCE -> openMore(MoreDestination.VEHICLE)
            SetupStep.FIRST_FUEL -> {
                state.backStack.clear()
                state.currentTab = AppTab.FUEL
                state.fuelRequest = FuelRequest.AddInTab
            }
            SetupStep.DOCUMENTS -> {
                openMore(MoreDestination.DOCUMENTS)
                state.addRequest = AddRequest.Document
            }
            SetupStep.REMINDERS -> {
                openReminders()
                state.addRequest = AddRequest.Reminder
            }
            SetupStep.BACKUP -> openMore(MoreDestination.SETTINGS)
        }
    }

    fun openTimelineEntry(entry: TimelineEntry) {
        when (entry.kind) {
            TimelineKind.FUEL -> {
                state.backStack.clear()
                state.fuelRequest = FuelRequest.Edit(entry.id)
                state.currentTab = AppTab.FUEL
            }
            TimelineKind.COST -> {
                state.backStack.clear()
                state.expenseRequest = ExpenseRequest.Edit(entry.id)
                state.currentTab = AppTab.COSTS
            }
            TimelineKind.TRIP -> {
                state.tripOpenRequest = entry.id
                openMore(MoreDestination.TRIPS)
            }
            TimelineKind.SERVICE -> {
                openAttention(AttentionKind.MAINTENANCE)
            }
            TimelineKind.DOCUMENT -> openMore(MoreDestination.DOCUMENTS)
        }
    }

    fun handleQuickAction(action: String) {
        when (action) {
            AppRoutes.ACTION_ADD_FUEL -> {
                state.backStack.clear()
                state.currentTab = AppTab.FUEL
                state.fuelRequest = FuelRequest.AddInTab
            }
            AppRoutes.ACTION_ADD_EXPENSE -> {
                state.backStack.clear()
                state.currentTab = AppTab.COSTS
                state.expenseRequest = ExpenseRequest.AddInTab
            }
            AppRoutes.ACTION_OPEN_REMINDERS -> openReminders()
        }
    }

    /**
     * Applies a typed [AppRoute] to the existing state (migration bridge). Deep links, widgets and the
     * future NavController all enter through here, so each screen can move to real destinations one at
     * a time without changing its callers. Entry routes with id 0 mean "new".
     */
    fun navigate(route: AppRoute) {
        when (route) {
            DashboardRoute, TimelineRoute, FuelRoute, CostsRoute, MoreRoute ->
                selectTab(checkNotNull(route.tabOrNull()))
            MaintenanceRoute, TripsRoute, GarageRoute, DocumentsRoute,
            ValueRoute, AttentionRoute, SettingsRoute ->
                openMore(checkNotNull(route.moreDestinationOrNull()))
            is FuelEntryRoute -> {
                state.speedDialOpen = false
                if (route.id == 0L) {
                    state.fuelRequest = FuelRequest.AddOverlay
                } else {
                    state.backStack.clear()
                    state.fuelRequest = FuelRequest.Edit(route.id)
                    state.currentTab = AppTab.FUEL
                }
            }
            is ExpenseEntryRoute -> {
                state.speedDialOpen = false
                when {
                    route.billId.isNotBlank() -> state.expenseRequest = ExpenseRequest.EditBill(route.billId)
                    route.id != 0L -> {
                        state.backStack.clear()
                        state.expenseRequest = ExpenseRequest.Edit(route.id)
                        state.currentTab = AppTab.COSTS
                    }
                    else -> state.expenseRequest = ExpenseRequest.AddOverlay
                }
            }
            is TripDetailRoute -> {
                state.tripOpenRequest = route.id
                openMore(MoreDestination.TRIPS)
            }
            AddSheetRoute -> state.speedDialOpen = true
        }
    }

    private fun pushOrigin() {
        state.backStack.add(
            NavOrigin(
                tab = state.currentTab,
                moreDestination = state.moreDestination,
                remindersSection = state.remindersSection
            )
        )
    }
}
