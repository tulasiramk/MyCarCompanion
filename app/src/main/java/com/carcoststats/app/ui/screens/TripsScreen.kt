package com.carcoststats.app.ui.screens

import com.carcoststats.app.data.formatQuantity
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
import androidx.compose.ui.unit.dp
import com.carcoststats.app.data.CarCostDataState
import com.carcoststats.app.data.DateFormatOption
import com.carcoststats.app.data.ExpenseCategory
import com.carcoststats.app.data.ExpenseLog
import com.carcoststats.app.data.NewExpense
import com.carcoststats.app.data.RouteStat
import com.carcoststats.app.data.recentPlaces
import com.carcoststats.app.data.routeStats
import com.carcoststats.app.data.TRIP_EXPENSE_CATEGORIES
import com.carcoststats.app.data.Trip
import com.carcoststats.app.data.TripItemType
import com.carcoststats.app.data.TripSummary
import com.carcoststats.app.data.isValidIsoDate
import com.carcoststats.app.data.linkableEntries
import com.carcoststats.app.data.summarizeAllTrips
import com.carcoststats.app.data.tripOverview
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.CategoryColors
import com.carcoststats.app.ui.theme.FlatCard
import com.carcoststats.app.ui.theme.TealSecondary
import java.time.LocalDate

private data class TripItemRow(val type: TripItemType, val id: Long, val date: String, val title: String, val amount: Double)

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
                        Text(
                            "No trips yet. Tap + to create one, then attach fuel, toll, parking, food and other expenses to see what the trip really cost.",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    item { OverviewCard(summaries, cur) }
                    if (summaries.size >= 2) item { ComparisonCard(summaries, cur) }
                    val routes = routeStats(summaries).filter { it.tripCount >= 2 }
                    if (routes.isNotEmpty()) item { RoutesCard(routes, cur) }
                    item { Text("Your trips", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold) }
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
                                    dateRange(s.trip, dateFormat) + if (s.isOngoing) " \u2022 ongoing" else "",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    buildString {
                                        append(s.distanceKm?.let { formatKm(it) } ?: "distance unknown")
                                        s.costPerKm?.let { append(" \u2022 ${formatCurrencyDecimal(it, cur)}/km") }
                                        append(" \u2022 ${s.itemCount} entries")
                                        if (s.hasCarpool) append(" \u2022 +${formatCurrency(s.carpoolIncome, cur)} carpool")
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
            title = "New trip", initial = null, defaultOdo = state.odometerKm, dateFormat = dateFormat,
            places = remember(state.trips) { recentPlaces(state.trips) },
            onDismiss = { creating = false },
            onSave = { onAddTrip(it); creating = false }
        )
    }
}

private fun dateRange(t: Trip, f: DateFormatOption): String =
    if (t.endDate.isBlank() || t.endDate == t.startDate) formatDate(t.startDate, f)
    else "${formatDate(t.startDate, f)} - ${formatDate(t.endDate, f)}"

@Composable
private fun OverviewCard(summaries: List<TripSummary>, cur: String) {
    val o = remember(summaries) { tripOverview(summaries) }
    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Trip history", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("${o.tripCount} trip(s) \u2022 ${formatCurrency(o.totalCost, cur)} in total", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Text("Average per trip: ${formatCurrency(o.avgCostPerTrip, cur)}", style = MaterialTheme.typography.bodySmall)
            o.avgCostPerKm?.let {
                Text("Average cost per km: ${formatCurrencyDecimal(it, cur)} over ${formatKm(o.totalDistanceKm)}", style = MaterialTheme.typography.bodySmall)
            }
            if (o.totalCarpoolIncome > 0) {
                Text("Carpool earnings: ${formatCurrency(o.totalCarpoolIncome, cur)} (net cost ${formatCurrency((o.totalCost - o.totalCarpoolIncome).coerceAtLeast(0.0), cur)})", style = MaterialTheme.typography.bodySmall, color = TealSecondary)
            }
            if (o.yearlyTotals.size > 1) {
                Text(
                    o.yearlyTotals.joinToString("  \u2022  ") { (y, total) -> "$y: ${formatCurrency(total, cur)}" },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RoutesCard(routes: List<RouteStat>, cur: String) {
    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Your routes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            routes.take(5).forEach { r ->
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(r.label, style = MaterialTheme.typography.bodyMedium, maxLines = 1, modifier = Modifier.weight(1f))
                        Text(formatCurrency(r.averageCost, cur) + " avg", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        "${r.tripCount} trips" + (r.averageCostPerKm?.let { " \u2022 ${formatCurrencyDecimal(it, cur)}/km" } ?: ""),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ComparisonCard(summaries: List<TripSummary>, cur: String) {
    val recent = summaries.take(8)
    val max = recent.maxOf { it.totalCost }.coerceAtLeast(1.0)
    val o = remember(summaries) { tripOverview(summaries) }
    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Compare trips", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            recent.forEach { s ->
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(s.trip.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, modifier = Modifier.weight(1f))
                        Text(
                            formatCurrency(s.totalCost, cur) + (s.costPerKm?.let { " \u2022 ${formatCurrencyDecimal(it, cur)}/km" } ?: ""),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Bar((s.totalCost / max).toFloat(), if (s == o.cheapestPerKm) TealSecondary else AmberAccent)
                }
            }
            o.cheapestPerKm?.let { Text("Lowest cost per km: ${it.trip.name} (${formatCurrencyDecimal(it.costPerKm ?: 0.0, cur)}/km)", style = MaterialTheme.typography.labelSmall, color = TealSecondary) }
            if (o.costliestPerKm != null && o.costliestPerKm != o.cheapestPerKm) {
                Text("Highest cost per km: ${o.costliestPerKm.trip.name} (${formatCurrencyDecimal(o.costliestPerKm.costPerKm ?: 0.0, cur)}/km)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("Bars compare total cost (latest ${recent.size} trips). Teal marks the cheapest per km.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Bar(fraction: Float, color: Color) {
    Box(modifier = Modifier.fillMaxWidth().height(8.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp))) {
        Box(modifier = Modifier.fillMaxWidth(fraction.coerceIn(0.02f, 1f)).height(8.dp).background(color, RoundedCornerShape(4.dp)))
    }
}

@Composable
private fun TripDetail(
    summary: TripSummary,
    state: CarCostDataState,
    rawFuel: List<com.carcoststats.app.data.FuelLog>,
    cur: String,
    dateFormat: DateFormatOption,
    onBack: () -> Unit,
    onUpdateTrip: (Trip) -> Unit,
    onDeleteTrip: (Long) -> Unit,
    onAddExpense: (List<NewExpense>) -> Unit,
    onLinkItems: (Long, List<Long>, List<Long>) -> Unit,
    onUnlink: (TripItemType, Long) -> Unit,
    modifier: Modifier
) {
    val trip = summary.trip
    var editing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var addingExpense by remember { mutableStateOf(false) }
    var linking by remember { mutableStateOf(false) }

    val rows = remember(state.tripLinks, rawFuel, state.expenseLogs, trip.id) {
        val mine = state.tripLinks.filter { it.tripId == trip.id }
        val fuelById = rawFuel.associateBy { it.id }
        val expById = state.expenseLogs.associateBy { it.id }
        (mine.filter { it.type == TripItemType.FUEL }.mapNotNull { l ->
            fuelById[l.itemId]?.let { TripItemRow(TripItemType.FUEL, it.id, it.date, "Fuel" + if (it.station.isNotBlank()) " - ${it.station}" else "", it.totalCost) }
        } + mine.filter { it.type == TripItemType.EXPENSE }.mapNotNull { l ->
            expById[l.itemId]?.let { TripItemRow(TripItemType.EXPENSE, it.id, it.date, "${it.category.label}: ${it.title}".trimEnd(' ', ':'), it.cost) }
        }).sortedBy { it.date }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { TextButton(onClick = onBack) { Text("\u2190 All trips") } }
        item {
            FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(trip.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    if (trip.routeLabel.isNotBlank()) {
                        Text(trip.routeLabel, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(dateRange(trip, dateFormat) + if (summary.isOngoing) " \u2022 ongoing" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(formatCurrency(summary.totalCost, cur), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                    Text(summary.distanceKm?.let { "Distance: ${formatKm(it)}" } ?: "Distance unknown - add start and end odometer", style = MaterialTheme.typography.bodySmall)
                    summary.costPerKm?.let { Text("Cost per km: ${formatCurrencyDecimal(it, cur)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) }
                    if (summary.hasCarpool) {
                        val riders = if (summary.carpoolRiders > 0) " from ${summary.carpoolRiders} rider(s)" else ""
                        Text("Carpool earned: ${formatCurrency(summary.carpoolIncome, cur)}$riders", style = MaterialTheme.typography.bodyMedium, color = TealSecondary, fontWeight = FontWeight.SemiBold)
                        Text("Your net cost: ${formatCurrency(summary.netCost, cur)}" + (summary.netCostPerKm?.let { " \u2022 ${formatCurrencyDecimal(it, cur)}/km" } ?: ""), style = MaterialTheme.typography.bodyMedium)
                        summary.carpoolRecoveredPercent?.let { Text("Carpooling covered ${it.toInt()}% of the trip's cost", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    summary.costPerDay?.let { Text("Cost per day: ${formatCurrency(it, cur)} over ${summary.durationDays} day(s)", style = MaterialTheme.typography.bodySmall) }
                    if (summary.fuelLiters > 0) Text("Fuel: ${formatQuantity(summary.fuelLiters)}", style = MaterialTheme.typography.bodySmall)
                    if (trip.notes.isNotBlank()) Text(trip.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            val parts = listOf(
                Triple("Fuel", summary.fuelCost, CategoryColors.Maintenance),
                Triple("Toll", summary.tollCost, CategoryColors.Toll),
                Triple("Parking", summary.parkingCost, CategoryColors.Parking),
                Triple("Food", summary.foodCost, CategoryColors.Food),
                Triple("Accommodation", summary.accommodationCost, CategoryColors.Accommodation),
                Triple("Other", summary.otherCost, CategoryColors.Other)
            ).filter { it.second > 0 }
            if (parts.isNotEmpty()) {
                FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Where it went", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        parts.forEach { (label, amount, color) ->
                            Column {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(label, style = MaterialTheme.typography.bodySmall)
                                    Text("${formatCurrency(amount, cur)} (${(amount / summary.totalCost * 100).toInt()}%)", style = MaterialTheme.typography.bodySmall)
                                }
                                Bar((amount / summary.totalCost).toFloat(), color)
                            }
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { addingExpense = true }, modifier = Modifier.weight(1f)) { Text("Add expense") }
                OutlinedButton(onClick = { linking = true }, modifier = Modifier.weight(1f)) { Text("Link entries") }
            }
        }
        item { Text("Entries on this trip", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold) }
        if (rows.isEmpty()) {
            item {
                Text(
                    "Nothing attached yet. Add an expense, or link fuel and expense entries you already logged.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(rows, key = { "${it.type}${it.id}" }) { r ->
            FlatCard(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(r.title, style = MaterialTheme.typography.bodyMedium)
                        Text("${formatDate(r.date, dateFormat)} \u2022 ${formatCurrency(r.amount, cur)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { onUnlink(r.type, r.id) }) { Text("Unlink") }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                OutlinedButton(onClick = { editing = true }, modifier = Modifier.weight(1f)) { Text("Edit trip") }
                OutlinedButton(onClick = { confirmDelete = true }, modifier = Modifier.weight(1f)) { Text("Delete trip") }
            }
        }
    }

    if (editing) {
        TripFormDialog(
            title = "Edit trip", initial = trip, defaultOdo = state.odometerKm, dateFormat = dateFormat,
            places = remember(state.trips) { recentPlaces(state.trips) },
            onDismiss = { editing = false },
            onSave = { onUpdateTrip(it.copy(id = trip.id, vehicleId = trip.vehicleId)); editing = false }
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete \"${trip.name}\"?") },
            text = { Text("The trip is removed. Its ${summary.itemCount} fuel and expense entries stay in your records and totals; they just stop being grouped as a trip.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDeleteTrip(trip.id) }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }
    if (addingExpense) {
        ExpenseEntryHost(
            state = state,
            dateFormat = dateFormat,
            defaultTripId = trip.id,
            lockedTripId = trip.id,
            onAdd = { onAddExpense(it); addingExpense = false },
            onDismiss = { addingExpense = false }
        )
    }
    if (linking) {
        LinkEntriesDialog(
            trip = trip, state = state, rawFuel = rawFuel, cur = cur, dateFormat = dateFormat,
            onDismiss = { linking = false },
            onLink = { f, e -> onLinkItems(trip.id, f, e); linking = false }
        )
    }
}

@Composable
private fun TripFormDialog(
    title: String,
    initial: Trip?,
    defaultOdo: Int,
    dateFormat: DateFormatOption,
    places: List<String>,
    onDismiss: () -> Unit,
    onSave: (Trip) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var fromPlace by remember { mutableStateOf(initial?.fromPlace ?: "") }
    var toPlace by remember { mutableStateOf(initial?.toPlace ?: "") }
    var start by remember { mutableStateOf(initial?.startDate ?: LocalDate.now().toString()) }
    var end by remember { mutableStateOf(initial?.endDate ?: "") }
    var startOdo by remember { mutableStateOf((initial?.startOdometerKm ?: defaultOdo).takeIf { it > 0 }?.toString() ?: "") }
    var endOdo by remember { mutableStateOf(initial?.endOdometerKm?.takeIf { it > 0 }?.toString() ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    // Optional carpool earnings: hidden until switched on, so a normal trip form stays short
    var carpool by remember { mutableStateOf((initial?.carpoolIncome ?: 0.0) > 0.0) }
    var carpoolAmount by remember { mutableStateOf(initial?.carpoolIncome?.takeIf { it > 0 }?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "") }
    var carpoolRiders by remember { mutableStateOf(initial?.carpoolRiders?.takeIf { it > 0 }?.toString() ?: "") }
    var showChecklist by remember { mutableStateOf(false) }
    val endOk = end.isBlank() || (isValidIsoDate(end) && end >= start)
    val odoOk = (endOdo.toIntOrNull() ?: 0) == 0 || (endOdo.toIntOrNull() ?: 0) > (startOdo.toIntOrNull() ?: 0)
    val valid = name.isNotBlank() && isValidIsoDate(start) && endOk && odoOk

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Trip name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fromPlace, onValueChange = { fromPlace = it }, label = { Text("From") },
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = toPlace, onValueChange = { toPlace = it }, label = { Text("To") },
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                }
                if (places.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        places.forEach { place ->
                            SuggestionChip(
                                onClick = { if (fromPlace.isBlank()) fromPlace = place else toPlace = place },
                                label = { Text(place, maxLines = 1) }
                            )
                        }
                    }
                }
                DatePickerField(value = start, onValueChange = { start = it }, label = "Start date", dateFormat = dateFormat)
                DatePickerField(value = end, onValueChange = { end = it }, label = "End date (leave empty if ongoing)", dateFormat = dateFormat)
                if (end.isNotBlank()) TextButton(onClick = { end = "" }) { Text("Clear end date") }
                if (!endOk) Text("End date must not be before the start date.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = startOdo, onValueChange = { startOdo = it.filter(Char::isDigit) }, label = { Text("Start odometer (km)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = endOdo, onValueChange = { endOdo = it.filter(Char::isDigit) }, label = { Text("End odometer (km, optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                if (!odoOk) Text("End odometer must be higher than the start.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Carpooled on this trip?", style = MaterialTheme.typography.bodyMedium)
                        Text("Optional: record what riders paid you", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = carpool, onCheckedChange = { carpool = it })
                }
                if (carpool) {
                    OutlinedTextField(
                        value = carpoolAmount,
                        onValueChange = { v -> carpoolAmount = v.filter { it.isDigit() || it == '.' }.let { f -> if (f.count { it == '.' } > 1) carpoolAmount else f } },
                        label = { Text("Carpool earnings") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = carpoolRiders, onValueChange = { carpoolRiders = it.filter(Char::isDigit).take(2) },
                        label = { Text("Riders (optional)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                }
                if (initial == null) {
                    androidx.compose.material3.TextButton(onClick = { showChecklist = true }) { Text("Pre-trip checklist") }
                }
                if (showChecklist) PreTripChecklistDialog(onDismiss = { showChecklist = false })
            }
        },
        confirmButton = {
            Button(enabled = valid, onClick = {
                onSave(
                    Trip(
                        name = name.trim(), startDate = start, endDate = end,
                        fromPlace = fromPlace.trim(), toPlace = toPlace.trim(),
                        startOdometerKm = startOdo.toIntOrNull() ?: 0, endOdometerKm = endOdo.toIntOrNull() ?: 0,
                        notes = notes.trim(),
                        carpoolIncome = if (carpool) (carpoolAmount.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0) else 0.0,
                        carpoolRiders = if (carpool) (carpoolRiders.toIntOrNull() ?: 0) else 0
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun LinkEntriesDialog(
    trip: Trip,
    state: CarCostDataState,
    rawFuel: List<com.carcoststats.app.data.FuelLog>,
    cur: String,
    dateFormat: DateFormatOption,
    onDismiss: () -> Unit,
    onLink: (fuelIds: List<Long>, expenseIds: List<Long>) -> Unit
) {
    var allDates by remember { mutableStateOf(false) }
    val (fuel, expenses) = remember(allDates, state.tripLinks, rawFuel, state.expenseLogs, trip) {
        linkableEntries(trip, state.tripLinks, rawFuel, state.expenseLogs, onlyWithinTripDates = !allDates)
    }
    var pickedFuel by remember { mutableStateOf(setOf<Long>()) }
    var pickedExp by remember { mutableStateOf(setOf<Long>()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Link existing entries") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = allDates, onCheckedChange = { allDates = it })
                    Text("  Include entries outside the trip dates", style = MaterialTheme.typography.bodySmall)
                }
                if (fuel.isEmpty() && expenses.isEmpty()) {
                    Text("No unlinked entries found.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                fuel.forEach { f ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = f.id in pickedFuel, onCheckedChange = { pickedFuel = if (it) pickedFuel + f.id else pickedFuel - f.id })
                        Text("Fuel ${formatDate(f.date, dateFormat)} \u2022 ${formatCurrency(f.totalCost, cur)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
                expenses.forEach { e ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = e.id in pickedExp, onCheckedChange = { pickedExp = if (it) pickedExp + e.id else pickedExp - e.id })
                        Text("${e.category.label} ${formatDate(e.date, dateFormat)} \u2022 ${formatCurrency(e.cost, cur)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = pickedFuel.isNotEmpty() || pickedExp.isNotEmpty(), onClick = { onLink(pickedFuel.toList(), pickedExp.toList()) }) { Text("Link") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}


/** A quick "ready to go?" list before a journey. Ticks are not saved: it is a prompt, not a record. */
@Composable
private fun PreTripChecklistDialog(onDismiss: () -> Unit) {
    val electric = com.carcoststats.app.data.DisplayUnits.fuelType == com.carcoststats.app.data.FuelType.EV
    val items = remember(electric) {
        listOf(
            if (electric) "Battery charged for the whole trip (and chargers on the route)" else "Fuel level enough for the next stretch",
            "Tyre pressure, including the spare",
            if (electric) "Charging cable and adapters packed" else "Engine oil and coolant levels",
            "Lights, indicators and horn",
            "Wipers and washer fluid",
            "RC, insurance, PUC and driving licence",
            "FASTag / toll balance and some cash",
            "Phone charger, first-aid kit, warning triangle"
        )
    }
    val checked = remember { androidx.compose.runtime.mutableStateListOf<Int>() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pre-trip checklist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items.forEachIndexed { index, label ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = index in checked,
                            onCheckedChange = { on -> if (on) checked.add(index) else checked.remove(index) }
                        )
                        Text(label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Text(
                    if (checked.size == items.size) "All set. Safe travels!" else "${checked.size} of ${items.size} done",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Done") } }
    )
}
