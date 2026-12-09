package com.carcoststats.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

data class NavOrigin(
    val tab: AppTab,
    val moreDestination: MoreDestination = MoreDestination.HUB,
    val remindersSection: Int = 1
)

@Stable
class NavigationState(
    initialTab: AppTab = AppTab.DASHBOARD,
    initialMore: MoreDestination = MoreDestination.HUB
) {
    var currentTab by mutableStateOf(initialTab)
    var moreDestination by mutableStateOf(initialMore)
    var remindersSection by mutableIntStateOf(1)
    val backStack = mutableStateListOf<NavOrigin>()
    var speedDialOpen by mutableStateOf(false)
    var autoOpenFuel by mutableStateOf(false)
    var autoOpenExpense by mutableStateOf(false)
    var homeExpenseOpen by mutableStateOf(false)
    var homeFuelOpen by mutableStateOf(false)
    var fuelEditRequest by mutableLongStateOf(0L)
    var expenseEditRequest by mutableLongStateOf(0L)
    var billEditId by mutableStateOf("")
    var tripOpenRequest by mutableLongStateOf(0L)
    var autoOpenTrip by mutableStateOf(false)
    var tripDetailOpen by mutableStateOf(false)
    var autoOpenReminder by mutableStateOf(false)
    var autoOpenMaintenance by mutableStateOf(false)
    var autoOpenDocument by mutableStateOf(false)

    val isMoreSubPage: Boolean
        get() = currentTab == AppTab.MORE && moreDestination != MoreDestination.HUB

    val canNavigateBack: Boolean
        get() = speedDialOpen || backStack.isNotEmpty() || isMoreSubPage
}

@Composable
fun rememberNavigationState(): NavigationState {
    val state = remember { NavigationState() }
    var savedTab by rememberSaveable { mutableStateOf(AppTab.DASHBOARD) }
    var savedMore by rememberSaveable { mutableStateOf(MoreDestination.HUB) }
    var savedRemindersSection by rememberSaveable { mutableIntStateOf(1) }

    // Sync initial saved values once, then keep saveable state updated
    remember(savedTab, savedMore, savedRemindersSection) {
        state.currentTab = savedTab
        state.moreDestination = savedMore
        state.remindersSection = savedRemindersSection
        true
    }
    androidx.compose.runtime.SideEffect {
        savedTab = state.currentTab
        savedMore = state.moreDestination
        savedRemindersSection = state.remindersSection
    }
    return state
}
