package com.carcoststats.app.ui.trips

import com.carcoststats.app.ui.trips.dialogs.*

import com.carcoststats.app.ui.trips.components.*

import com.carcoststats.app.data.model.formatQuantity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.carcoststats.app.R
import com.carcoststats.app.data.db.CarCostDataState
import com.carcoststats.app.data.model.DateFormatOption
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.catalogue.NewExpense
import com.carcoststats.app.domain.trips.RouteStat
import com.carcoststats.app.domain.trips.recentPlaces
import com.carcoststats.app.domain.trips.routeStats
import com.carcoststats.app.domain.trips.TRIP_EXPENSE_CATEGORIES
import com.carcoststats.app.data.trips.Trip
import com.carcoststats.app.data.trips.TripItemType
import com.carcoststats.app.domain.trips.TripSummary
import com.carcoststats.app.domain.fuel.isValidIsoDate
import com.carcoststats.app.domain.trips.linkableEntries
import com.carcoststats.app.domain.trips.summarizeAllTrips
import com.carcoststats.app.domain.trips.tripOverview
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.CategoryColors
import androidx.compose.material.icons.filled.Place
import com.carcoststats.app.ui.theme.EmptyStateView
import com.carcoststats.app.ui.theme.FlatCard
import com.carcoststats.app.ui.theme.TealSecondary
import java.time.LocalDate
import com.carcoststats.app.ui.common.DatePickerField
import com.carcoststats.app.ui.common.formatCurrency
import com.carcoststats.app.ui.common.formatCurrencyDecimal
import com.carcoststats.app.ui.common.formatDate
import com.carcoststats.app.ui.common.formatKm
import com.carcoststats.app.ui.expenses.ExpenseEntryHost

@Composable
fun TripsScreen(
    state: CarCostDataState,
    dateFormat: DateFormatOption,
    onAddTrip: (Trip) -> Unit,
    onUpdateTrip: (Trip) -> Unit,
    onDeleteTrip: (Long) -> Unit,
    onAddExpense: (List<NewExpense>) -> Unit,
    onLinkItems: (tripId: Long, fuelIds: List<Long>, expenseIds: List<Long>) -> Unit,
    onUnlink: (TripItemType, Long) -> Unit,
    autoOpenAdd: Boolean = false,
    onAutoOpenHandled: () -> Unit = {},
    onDetailOpenChange: (Boolean) -> Unit = {},
    /** Opens this trip's page (used when a timeline row is tapped); 0 = none. */
    openTripRequest: Long = 0L,
    onOpenTripHandled: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val cur = state.carProfile.currencySymbol
    val rawFuel = remember(state.fuelLogs) { state.fuelLogs.map { it.log } }
    val summaries = remember(state.trips, state.tripLinks, rawFuel, state.expenseLogs) {
        summarizeAllTrips(state.trips, state.tripLinks, rawFuel, state.expenseLogs)
    }
    var openId by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(openTripRequest, state.trips) {
        if (openTripRequest > 0L) {
            if (state.trips.any { it.id == openTripRequest }) openId = openTripRequest
            onOpenTripHandled()
        }
    }
    var creating by remember { mutableStateOf(false) }

    LaunchedEffect(autoOpenAdd) {
        if (autoOpenAdd) {
            creating = true
            onAutoOpenHandled()
        }
    }

    val open = summaries.firstOrNull { it.trip.id == openId }
    LaunchedEffect(open != null) {
        onDetailOpenChange(open != null)
    }
    DisposableEffect(Unit) {
        onDispose { onDetailOpenChange(false) }
    }
    if (openId != null && open == null) openId = null   // trip was deleted

    if (open != null) {
        TripDetail(
            summary = open, state = state, rawFuel = rawFuel, cur = cur, dateFormat = dateFormat,
            onBack = { openId = null },
            onUpdateTrip = onUpdateTrip,
            onDeleteTrip = { onDeleteTrip(it); openId = null },
            onAddExpense = onAddExpense,
            onLinkItems = onLinkItems,
            onUnlink = onUnlink,
            modifier = modifier
        )
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
                if (summaries.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Default.Place,
                            message = stringResource(R.string.trips_empty),
                            actionLabel = stringResource(R.string.nav_new_trip),
                            onAction = { creating = true }
                        )
                    }
                } else {
                    item { OverviewCard(summaries, cur) }
                    if (summaries.size >= 2) item { ComparisonCard(summaries, cur) }
                    val routes = routeStats(summaries).filter { it.tripCount >= 2 }
                    if (routes.isNotEmpty()) item { RoutesCard(routes, cur) }
                    item { Text(stringResource(R.string.trips_your_trips), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold) }
                    items(summaries, key = { it.trip.id }) { s ->
                        FlatCard(
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().clickable { openId = s.trip.id }
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(s.trip.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    Text(formatCurrency(s.totalCost, cur), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                }
                                if (s.trip.routeLabel.isNotBlank()) {
                                    Text(s.trip.routeLabel, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                                }
                                Text(
                                    dateRange(s.trip, dateFormat) + if (s.isOngoing) stringResource(R.string.trips_ongoing_suffix) else "",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    buildString {
                                        append(s.distanceKm?.let { formatKm(it) } ?: stringResource(R.string.trips_distance_unknown))
                                        s.costPerKm?.let { append(" \u2022 " + stringResource(R.string.trips_per_km, formatCurrencyDecimal(it, cur))) }
                                        append(" \u2022 " + pluralStringResource(R.plurals.trips_entries_count, s.itemCount, s.itemCount))
                                        if (s.hasCarpool) append(stringResource(R.string.trips_carpool_suffix, formatCurrency(s.carpoolIncome, cur)))
                                    },
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
        }
    }

    if (creating) {
        TripFormDialog(
            title = stringResource(R.string.trips_new_title), initial = null, defaultOdo = state.odometerKm, dateFormat = dateFormat,
            places = remember(state.trips) { recentPlaces(state.trips) },
            onDismiss = { creating = false },
            onSave = { onAddTrip(it); creating = false }
        )
    }
}

