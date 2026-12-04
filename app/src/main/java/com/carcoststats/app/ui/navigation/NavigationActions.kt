package com.carcoststats.app.ui.navigation

import com.carcoststats.app.domain.costs.AttentionKind
import com.carcoststats.app.domain.costs.TimelineEntry
import com.carcoststats.app.domain.costs.TimelineKind
import com.carcoststats.app.domain.costs.SetupStep

class NavigationActions(private val state: NavigationState) {

    fun selectTab(tab: AppTab) {
        state.speedDialOpen = false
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
            state.isMoreSubPage -> {
                state.moreDestination = MoreDestination.HUB
                true
            }
            else -> false
        }
    }

    fun openMore(destination: MoreDestination) {
        state.speedDialOpen = false
        state.currentTab = AppTab.MORE
        state.moreDestination = destination
    }

    fun openReminders() {
        state.speedDialOpen = false
        state.currentTab = AppTab.MORE
        state.moreDestination = MoreDestination.MAINTENANCE
        state.remindersSection = 0
    }

    fun openAttention(kind: AttentionKind) {
        when (kind) {
            AttentionKind.REMINDER -> openReminders()
            AttentionKind.MAINTENANCE -> {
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
                state.currentTab = AppTab.FUEL
                state.autoOpenFuel = true
            }
            SetupStep.DOCUMENTS -> {
                openMore(MoreDestination.DOCUMENTS)
                state.autoOpenDocument = true
            }
            SetupStep.REMINDERS -> {
                openReminders()
                state.autoOpenReminder = true
            }
            SetupStep.BACKUP -> openMore(MoreDestination.SETTINGS)
        }
    }

    fun openTimelineEntry(entry: TimelineEntry) {
        when (entry.kind) {
            TimelineKind.FUEL -> {
                state.fuelEditRequest = entry.id
                state.currentTab = AppTab.FUEL
            }
            TimelineKind.COST -> {
                state.expenseEditRequest = entry.id
                state.currentTab = AppTab.COSTS
            }
            TimelineKind.TRIP -> {
                state.tripOpenRequest = entry.id
                openMore(MoreDestination.TRIPS)
            }
            TimelineKind.SERVICE -> {
                state.remindersSection = 1
                openMore(MoreDestination.MAINTENANCE)
            }
            TimelineKind.DOCUMENT -> openMore(MoreDestination.DOCUMENTS)
        }
    }

    fun handleQuickAction(action: String) {
        when (action) {
            AppRoutes.ACTION_ADD_FUEL -> {
                state.currentTab = AppTab.FUEL
                state.autoOpenFuel = true
            }
            AppRoutes.ACTION_ADD_EXPENSE -> {
                state.currentTab = AppTab.COSTS
                state.autoOpenExpense = true
            }
            AppRoutes.ACTION_OPEN_REMINDERS -> openReminders()
        }
    }
}
