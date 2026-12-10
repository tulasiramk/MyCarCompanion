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

/** What the fuel UI should open next. Consumed by whichever host shows the form, then reset to [None]. */
sealed interface FuelRequest {
    data object None : FuelRequest
    /** Open the add form inside the Fuel tab (the tab's own button, setup step, widget shortcut). */
    data object AddInTab : FuelRequest
    /** Open the add form over whatever screen is current (Add sheet, FuelEntryRoute()). */
    data object AddOverlay : FuelRequest
    /** Open the edit form for an existing log inside the Fuel tab. */
    data class Edit(val id: Long) : FuelRequest
}

/** What the cost UI should open next. Consumed by whichever host shows the form, then reset to [None]. */
sealed interface ExpenseRequest {
    data object None : ExpenseRequest
    /** Open the add form inside the Costs tab. */
    data object AddInTab : ExpenseRequest
    /** Open the add form over whatever screen is current (Add sheet, ExpenseEntryRoute()). */
    data object AddOverlay : ExpenseRequest
    /** Open the edit form for one expense inside the Costs tab. */
    data class Edit(val id: Long) : ExpenseRequest
    /** Open the multi-line bill editor over the current screen. */
    data class EditBill(val billId: String) : ExpenseRequest
}

/** Which More screen should open its add form next. Consumed by that screen, then reset to [None]. */
enum class AddRequest { None, Reminder, Maintenance, Trip, Document }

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
    /** The one pending cost / expense request. Replaces four flags that could be set at the same time. */
    var expenseRequest: ExpenseRequest by mutableStateOf(ExpenseRequest.None)
    /** The one pending fuel / charge entry request. Replaces three separate flags that could disagree. */
    var fuelRequest: FuelRequest by mutableStateOf(FuelRequest.None)
    var tripOpenRequest by mutableLongStateOf(0L)
    var tripDetailOpen by mutableStateOf(false)
    /** The one pending "open the add form" request for the More screens (only one of them is visible at a time). */
    var addRequest: AddRequest by mutableStateOf(AddRequest.None)

    /** The route that matches what is on screen now (migration bridge; the flags above still drive the UI). */
    val currentRoute: AppRoute
        get() = if (currentTab == AppTab.MORE) moreDestination.toRoute() else currentTab.toRoute()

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
