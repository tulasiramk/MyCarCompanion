package com.carcoststats.app.ui.navigation

import kotlinx.serialization.Serializable

/**
 * Type-safe navigation routes (migration step 1).
 *
 * Nothing navigates with these yet: [NavigationState] still drives the UI. They mirror today's
 * structure one-to-one ([AppTab] and [MoreDestination]) so the NavHost added in step 2 can sit
 * beside the old state and the two can be switched over screen by screen. The Activity / Care /
 * Garage tabs from the redesign are added in step 7, once the old tabs are gone.
 *
 * Entry routes use 0 / blank for "new", matching the existing `*EditRequest` conventions.
 */
sealed interface AppRoute

// Top-level tabs (same five as AppTab)
@Serializable data object DashboardRoute : AppRoute
@Serializable data object TimelineRoute : AppRoute
@Serializable data object FuelRoute : AppRoute
@Serializable data object CostsRoute : AppRoute
@Serializable data object MoreRoute : AppRoute

// Destinations that live under More today (same as MoreDestination, minus HUB)
@Serializable data object MaintenanceRoute : AppRoute
@Serializable data object TripsRoute : AppRoute
@Serializable data object GarageRoute : AppRoute
@Serializable data object DocumentsRoute : AppRoute
@Serializable data object ValueRoute : AppRoute
@Serializable data object AttentionRoute : AppRoute
@Serializable data object SettingsRoute : AppRoute

// Entry screens that are flags on NavigationState today
@Serializable data class FuelEntryRoute(val id: Long = 0L) : AppRoute
@Serializable data class ExpenseEntryRoute(val id: Long = 0L, val billId: String = "") : AppRoute
@Serializable data class TripDetailRoute(val id: Long) : AppRoute
@Serializable data object AddSheetRoute : AppRoute

fun AppTab.toRoute(): AppRoute = when (this) {
    AppTab.DASHBOARD -> DashboardRoute
    AppTab.TIMELINE -> TimelineRoute
    AppTab.FUEL -> FuelRoute
    AppTab.COSTS -> CostsRoute
    AppTab.MORE -> MoreRoute
}

fun MoreDestination.toRoute(): AppRoute = when (this) {
    MoreDestination.HUB -> MoreRoute
    MoreDestination.MAINTENANCE -> MaintenanceRoute
    MoreDestination.TRIPS -> TripsRoute
    MoreDestination.VEHICLE -> GarageRoute
    MoreDestination.DOCUMENTS -> DocumentsRoute
    MoreDestination.VALUE -> ValueRoute
    MoreDestination.ATTENTION -> AttentionRoute
    MoreDestination.SETTINGS -> SettingsRoute
}

/** Which tab a route belongs to; entry routes return null because they open over whatever is current. */
fun AppRoute.tabOrNull(): AppTab? = when (this) {
    DashboardRoute -> AppTab.DASHBOARD
    TimelineRoute -> AppTab.TIMELINE
    FuelRoute -> AppTab.FUEL
    CostsRoute -> AppTab.COSTS
    MoreRoute, MaintenanceRoute, TripsRoute, GarageRoute, DocumentsRoute,
    ValueRoute, AttentionRoute, SettingsRoute -> AppTab.MORE
    is FuelEntryRoute, is ExpenseEntryRoute, is TripDetailRoute, AddSheetRoute -> null
}

/** The More sub-page for a route, or null when the route is not one (including the hub itself). */
fun AppRoute.moreDestinationOrNull(): MoreDestination? = when (this) {
    MaintenanceRoute -> MoreDestination.MAINTENANCE
    TripsRoute -> MoreDestination.TRIPS
    GarageRoute -> MoreDestination.VEHICLE
    DocumentsRoute -> MoreDestination.DOCUMENTS
    ValueRoute -> MoreDestination.VALUE
    AttentionRoute -> MoreDestination.ATTENTION
    SettingsRoute -> MoreDestination.SETTINGS
    else -> null
}
