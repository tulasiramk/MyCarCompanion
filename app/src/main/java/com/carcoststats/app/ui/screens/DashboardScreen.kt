package com.carcoststats.app.ui.screens

import com.carcoststats.app.data.priceUnitSuffix
import com.carcoststats.app.data.formatQuantity
import com.carcoststats.app.data.DisplayUnits
import com.carcoststats.app.data.economyUnitLabel
import com.carcoststats.app.data.formatEconomy
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.carcoststats.app.ui.theme.CategoryColors
import com.carcoststats.app.ui.theme.SegmentedTabs
import com.carcoststats.app.ui.theme.FlatCard
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.FilledTonalButton
import androidx.compose.foundation.layout.PaddingValues as BtnPaddingValues
import androidx.compose.ui.unit.dp
import com.carcoststats.app.data.AttentionKind
import com.carcoststats.app.data.CarCostDataState
import com.carcoststats.app.data.SetupStep
import com.carcoststats.app.data.attentionItems
import com.carcoststats.app.data.fuelTrendInsights
import com.carcoststats.app.data.inPreviousPeriod
import com.carcoststats.app.data.percentChange
import com.carcoststats.app.data.projectMonthSpend
import com.carcoststats.app.data.setupChecklist
import com.carcoststats.app.data.spentThisMonth
import com.carcoststats.app.data.summarizeAllTrips
import com.carcoststats.app.data.typicalMonthlySpend
import com.carcoststats.app.data.DateFormatOption
import com.carcoststats.app.data.DateRange
import com.carcoststats.app.data.ExpenseCategory
import com.carcoststats.app.data.MonthlyCostSummary
import com.carcoststats.app.data.ReminderStage
import com.carcoststats.app.data.fillsWithoutOdometer
import com.carcoststats.app.data.VehicleCostCalculator
import com.carcoststats.app.data.VehicleCostOptions
import com.carcoststats.app.data.VehicleCostStandard
import com.carcoststats.app.data.fuelCostPerKm
import com.carcoststats.app.data.monthlyFuelSpend
import com.carcoststats.app.data.priceTrend
import com.carcoststats.app.data.reminderStageLabel
import com.carcoststats.app.data.upcomingReminders
import com.carcoststats.app.data.inDateRange
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.CoralRepair
import com.carcoststats.app.ui.theme.IndigoSpares
import com.carcoststats.app.data.isIncomeOrRecovery
import com.carcoststats.app.data.isWalletTransfer
import com.carcoststats.app.data.reportableExpenses
import com.carcoststats.app.ui.theme.AdaptiveTwoColumn
import com.carcoststats.app.ui.theme.AdaptiveWidthClass
import com.carcoststats.app.ui.theme.LocalAdaptiveWidthClass
import com.carcoststats.app.ui.theme.TealSecondary
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.roundToInt

private val TAB_TITLES = listOf("Spending", "Fuel", "Ownership")

private data class EntryLine(val date: String, val title: String, val amount: Double)

private data class Slice(
    val label: String,
    val amount: Double,
    val color: Color,
    val entries: List<EntryLine>,
    val note: String? = null
)

private data class EconPoint(val date: String, val value: Double, val fills: Int)

@Composable
fun DashboardScreen(
    state: CarCostDataState,
    dateFormat: DateFormatOption,
    range: DateRange,
    onRangeChange: (DateRange) -> Unit,
    backupWarning: String? = null,
    monthlyBudget: Double = 0.0,
    onSetMonthlyBudget: (Double) -> Unit = {},
    autoTripId: Long = 0L,
    onSetAutoTrip: (Long) -> Unit = {},
    autoBackupOn: Boolean = false,
    showSetupCard: Boolean = true,
    onDismissSetupCard: () -> Unit = {},
    onOpenAttention: (AttentionKind) -> Unit = {},
    onOpenTrips: () -> Unit = {},
    onSetupStep: (SetupStep) -> Unit = {},
    onOpenBackupSettings: () -> Unit = {},
    onQuickAddFuel: () -> Unit = {},
    onQuickAddExpense: () -> Unit = {},
    onQuickAddTrip: () -> Unit = {},
    onQuickAddMaintenance: () -> Unit = {},
    onQuickAddReminder: () -> Unit = {},
    onQuickAddDocument: () -> Unit = {},
    onOpenGarage: () -> Unit = {},
    onOpenFuel: () -> Unit = {},
    costOptions: VehicleCostOptions = VehicleCostOptions(),
    modifier: Modifier = Modifier
) {
    val stats = state.stats
    val profile = state.carProfile
    val cur = profile.currencySymbol

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var insightsOpen by rememberSaveable { mutableStateOf(false) }

    val periodFuel = remember(state.fuelLogs, range) {
        state.fuelLogs.map { it.log }.filter { inDateRange(it.date, range) }
    }
    val widthClass = LocalAdaptiveWidthClass.current
    val useTwoColumns = widthClass != AdaptiveWidthClass.COMPACT
    val periodExpenses = remember(state.expenseLogs, range) {
        state.expenseLogs.reportableExpenses().filterNot { it.isIncomeOrRecovery() }.filter { inDateRange(it.date, range) }
    }
    val fuelTotal = remember(periodFuel) { periodFuel.sumOf { it.totalCost } }
    val otherTotal = remember(periodExpenses) { periodExpenses.sumOf { it.cost } }
    val periodTotal = fuelTotal + otherTotal
    val entryCount = periodFuel.size + periodExpenses.size
    val periodSummary = remember(state, range, costOptions) {
        VehicleCostCalculator.calculate(
            profile = profile,
            fuelLogs = state.fuelLogs.map { it.log },
            expenseLogs = state.expenseLogs,
            assumptions = state.depreciation,
            options = costOptions,
            range = range,
            maintenanceRecords = state.maintenanceRecords,
            trips = state.trips
        )
    }

    val slices = remember(periodFuel, periodExpenses) {
        buildSlices(periodFuel.map { EntryLine(it.date, it.station.ifBlank { "Fuel fill-up" }, it.totalCost) }, periodExpenses)
    }

    val previousTotal = remember(state.fuelLogs, state.expenseLogs, range) {
        state.fuelLogs.filter { inPreviousPeriod(it.log.date, range) }.sumOf { it.log.totalCost } +
            state.expenseLogs.reportableExpenses().filterNot { it.isIncomeOrRecovery() }
                .filter { inPreviousPeriod(it.date, range) }.sumOf { it.cost }
    }
    val periodChange = if (range == DateRange.ALL) null else percentChange(periodTotal, previousTotal)

    val attention = remember(state) { state.attentionItems() }
    val spentMonth = remember(state.fuelLogs, state.expenseLogs) {
        val reportable = state.expenseLogs.reportableExpenses().filterNot { it.isIncomeOrRecovery() }
        spentThisMonth(state.fuelLogs.map { it.log.date to it.log.totalCost } + reportable.map { it.date to it.cost })
    }
    val typicalMonth = remember(stats.monthlyBreakdown) { typicalMonthlySpend(stats.monthlyBreakdown) }
    val tripSummaries = remember(state.trips, state.tripLinks, state.fuelLogs, state.expenseLogs) {
        summarizeAllTrips(state.trips, state.tripLinks, state.fuelLogs.map { it.log }, state.expenseLogs)
    }
    val ongoingTrip = remember(tripSummaries) { tripSummaries.firstOrNull { it.isOngoing } }
    val recentActivity = remember(state.fuelLogs, state.expenseLogs, state.maintenanceRecords, state.trips, state.documents, cur) {
        val list = mutableListOf<RecentActivityItem>()
        state.fuelLogs.take(4).forEach { f ->
            list += RecentActivityItem(
                date = f.log.date,
                kind = DisplayUnits.fuelType.fillName,
                title = f.log.station.ifBlank { "${DisplayUnits.fuelType.fillName} entry" },
                detail = formatQuantity(f.log.liters, 1),
                amountText = formatCurrency(f.log.totalCost, cur)
            )
        }
        state.expenseLogs.take(4).forEach { e ->
            list += RecentActivityItem(
                date = e.date,
                kind = if (e.isWalletTransfer()) "Transfer" else if (e.isIncomeOrRecovery()) "Income" else e.category.label,
                title = e.title.ifBlank { e.category.label },
                detail = e.vendor.ifBlank { e.catalogueMainCategory },
                amountText = formatCurrency(e.cost, cur)
            )
        }
        state.maintenanceRecords.take(3).forEach { m ->
            val catName = state.maintenanceCategories.firstOrNull { it.id == m.categoryId }?.name ?: "Service"
            list += RecentActivityItem(
                date = m.date,
                kind = "Service",
                title = catName,
                detail = if (m.odometerKm > 0) formatKm(m.odometerKm) else m.notes
            )
        }
        state.trips.take(2).forEach { t ->
            list += RecentActivityItem(
                date = t.startDate,
                kind = "Trip",
                title = t.name,
                detail = if (t.endDate.isBlank()) "Ongoing" else "Completed"
            )
        }
        list.sortedByDescending { it.date }.take(6)
    }
    val trends = remember(state.fuelLogs) {
        fuelTrendInsights(
            economyNewestFirst = state.fuelLogs.mapNotNull { it.economyKmPerLiter },
            priceNewestFirst = state.fuelLogs.map { it.log.pricePerLiter }
        )
    }
    val setup = remember(state, autoBackupOn) {
        setupChecklist(
            profile, state.fuelLogs.size, state.documents.size,
            state.reminders.size, state.maintenanceRecords.size, autoBackupOn
        )
    }
    var showBudgetDialog by remember { mutableStateOf(false) }
    if (showBudgetDialog) {
        BudgetDialog(
            current = monthlyBudget,
            currency = cur,
            onSave = { onSetMonthlyBudget(it); showBudgetDialog = false },
            onDismiss = { showBudgetDialog = false }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        backupWarningItem(backupWarning, onClick = onOpenBackupSettings)

        item {
            VehicleIdentityCard(
                vehicleName = profile.name,
                registrationNumber = profile.registrationNumber,
                fuelTypeLabel = profile.fuelType.label,
                currentOdometerKm = state.odometerKm,
                distanceDrivenKm = stats.totalDistanceKm,
                ownershipStatus = buildString {
                    append(if (profile.isArchived) "Archived" else "Active")
                    if (profile.purchaseDate.isNotBlank()) append(" • Since ${formatDate(profile.purchaseDate, dateFormat)}")
                },
                onOpenGarage = onOpenGarage
            )
        }

        item {
            QuickActionsStrip(
                onAddFuel = onQuickAddFuel,
                onAddExpense = onQuickAddExpense,
                onAddTrip = onQuickAddTrip,
                onAddMaintenance = onQuickAddMaintenance,
                onAddReminder = onQuickAddReminder,
                onAddDocument = onQuickAddDocument,
                onScanReceipt = onQuickAddExpense
            )
        }

        // Hero: one calm card with the period's spend, how it compares, the month's budget and the odometer
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val fg = MaterialTheme.colorScheme.onSurface
                val quiet = MaterialTheme.colorScheme.onSurfaceVariant
                var menuOpen by remember { mutableStateOf(false) }
                Column(modifier = Modifier.padding(start = 20.dp, top = 12.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Spent", style = MaterialTheme.typography.labelMedium, color = quiet)
                        Box {
                            androidx.compose.material3.TextButton(onClick = { menuOpen = true }) {
                                Text(range.label, style = MaterialTheme.typography.labelMedium)
                                Spacer(modifier = Modifier.width(2.dp))
                                Icon(Icons.Default.ExpandMore, contentDescription = "Change period", modifier = Modifier.size(18.dp))
                            }
                            androidx.compose.material3.DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DateRange.entries.forEach { r ->
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = { Text(r.label) },
                                        onClick = { onRangeChange(r); menuOpen = false }
                                    )
                                }
                            }
                        }
                    }
                    Text(formatCurrency(periodTotal, cur), style = MaterialTheme.typography.headlineLarge, color = fg)
                    if (periodChange != null) {
                        // For spending, up is the worrying direction
                        val up = periodChange >= 0
                        Text(
                            "${if (up) "\u25B2" else "\u25BC"} ${String.format("%.0f", kotlin.math.abs(periodChange))}% vs previous period",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = if (up) CoralRepair else TealSecondary
                        )
                    }
                    HeroBudgetLine(budget = monthlyBudget, spentThisMonth = spentMonth, currency = cur, onEdit = { showBudgetDialog = true })
                    Text(
                        "$entryCount entries \u2022 Odo ${formatKm(stats.currentOdometerKm)} \u2022 Driven ${formatKm(stats.totalDistanceKm)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = quiet
                    )
                    if (spentMonth > 0) {
                        val day = java.time.LocalDate.now().dayOfMonth.coerceAtLeast(1)
                        Text(
                            "About ${formatCurrency(spentMonth / day, cur)}/day this month" +
                                (typicalMonth?.let { " \u2022 ~${formatCurrency(it * 12, cur)}/yr at a typical month" } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = quiet
                        )
                    }
                }
            }
        }

        // Neutral stat tiles
        item {
            val tileBg = MaterialTheme.colorScheme.surface
            val tileFg = MaterialTheme.colorScheme.onSurface
            val showTcoPerKm = periodSummary.depreciation > 0
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Fuel", formatCurrency(fuelTotal, cur), tileBg, tileFg, Modifier.weight(1f)) { tab = 1 }
                StatTile("Service & other", formatCurrency(otherTotal, cur), tileBg, tileFg, Modifier.weight(1f)) { tab = 0 }
                if (showTcoPerKm) {
                    StatTile(VehicleCostStandard.TCO_PER_KM, formatPerKm(periodSummary.tcoPerKm, cur), tileBg, tileFg, Modifier.weight(1f)) { tab = 2 }
                } else {
                    StatTile(VehicleCostStandard.RUNNING_COST_PER_KM, formatPerKm(periodSummary.runningCostPerKm, cur), tileBg, tileFg, Modifier.weight(1f)) { tab = 2 }
                }
            }
        }

        item {
            CostSummaryCommandCard(
                summary = periodSummary,
                rangeLabel = range.label,
                currency = cur,
                onOpenOwnership = { tab = 2 }
            )
        }

        item {
            val rawFuel = remember(state.fuelLogs) { state.fuelLogs.map { it.log } }
            val fCostKm = remember(rawFuel) { fuelCostPerKm(rawFuel) }
            val totalTripDist = remember(tripSummaries) { tripSummaries.sumOf { it.distanceKm ?: 0 } }
            val totalTripCost = remember(tripSummaries) { tripSummaries.sumOf { it.totalCost } }
            AdaptiveTwoColumn(
                useTwoColumns = useTwoColumns,
                left = {
                    FuelSummaryCommandCard(
                        latestEconomy = stats.latestFuelEconomyKmPerL,
                        avgEconomy = stats.averageFuelEconomyKmPerL,
                        fuelSpend = stats.totalFuelCost,
                        fuelCostPerKm = fCostKm,
                        currency = cur,
                        onOpenFuel = onOpenFuel
                    )
                },
                right = {
                    TripSummaryCommandCard(
                        tripCount = tripSummaries.size,
                        totalDistanceKm = totalTripDist,
                        tripExpenditure = totalTripCost,
                        currency = cur,
                        onOpenTrips = onOpenTrips
                    )
                }
            )
        }

        if (recentActivity.isNotEmpty()) {
            item { RecentActivityCard(items = recentActivity, dateFormat = dateFormat) }
        }

        // Needs attention: reminders, service due, document expiries and insurance in one list
        if (attention.isNotEmpty()) {
            item { NeedsAttentionCard(items = attention, onOpen = onOpenAttention) }
        }

        // Ongoing trip
        ongoingTrip?.let { t ->
            item {
                OngoingTripCard(
                    tripName = t.trip.name,
                    totalCost = t.totalCost,
                    currency = cur,
                    autoAdd = autoTripId == t.trip.id,
                    onAutoAddChange = { on -> onSetAutoTrip(if (on) t.trip.id else 0L) },
                    onOpen = onOpenTrips
                )
            }
        }

        // Everything secondary sits behind one quiet row so Home stays short
        val showChecklist = showSetupCard && setup.any { !it.done }
        item {
            InsightsToggle(
                count = trends.size + (if (showChecklist) 1 else 0) + (if (monthlyBudget <= 0.0) 1 else 0),
                open = insightsOpen,
                onToggle = { insightsOpen = !insightsOpen }
            )
        }
        if (insightsOpen) {
            // Budget detail (the hero shows the short version once a budget is set)
            item {
                BudgetCard(
                    budget = monthlyBudget,
                    spentThisMonth = spentMonth,
                    projectedMonth = projectMonthSpend(spentMonth),
                    typicalMonth = typicalMonth,
                    currency = cur,
                    onEdit = { showBudgetDialog = true }
                )
            }
            if (trends.isNotEmpty()) {
                item { FuelInsightsCard(insights = trends, currency = cur) }
            }
            if (showChecklist) {
                item { SetupChecklistCard(items = setup, onStep = onSetupStep, onDismiss = onDismissSetupCard) }
            }
        }

        // Segmented tabs
        item {
            SegmentedTabs(titles = TAB_TITLES, selectedIndex = tab, onSelect = { tab = it })
        }

        when (tab) {
            0 -> {
                val months = stats.monthlyBreakdown.take(12).reversed()
                if (months.isNotEmpty()) item { MonthlyChart(months, cur) }
                item { CategoryCard(slices, periodTotal, range, cur, dateFormat) }
                if (stats.yearlyBreakdown.isNotEmpty()) {
                    item {
                        ExpandCard("Yearly summary", "${stats.yearlyBreakdown.size} year(s) of spending") {
                            stats.yearlyBreakdown.forEach { y ->
                                KeyValue(
                                    "${y.year}  (fuel ${formatCurrency(y.fuelCost, cur)} + other ${formatCurrency(y.otherCost, cur)})",
                                    formatCurrency(y.totalCost, cur),
                                    bold = true
                                )
                            }
                        }
                    }
                }
            }

            1 -> {
                val points = state.fuelLogs.mapNotNull { item ->
                    item.economyKmPerLiter?.let { EconPoint(item.log.date, it, item.fillsInSpan) }
                }.take(20).reversed()
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val bg = MaterialTheme.colorScheme.surfaceVariant
                        val fg = MaterialTheme.colorScheme.onSurfaceVariant
                        StatTile("Avg economy", if (stats.averageFuelEconomyKmPerL > 0) formatEconomy(stats.averageFuelEconomyKmPerL, 1) else "--", bg, fg, Modifier.weight(1f))
                        StatTile("Latest tank", stats.latestFuelEconomyKmPerL?.let { formatEconomy(it, 1) } ?: "--", bg, fg, Modifier.weight(1f))
                        StatTile("Avg price$priceUnitSuffix", if (stats.avgPricePerLiter > 0) formatCurrencyDecimal(stats.avgPricePerLiter, cur) else "--", bg, fg, Modifier.weight(1f))
                    }
                }
                run {
                    val rawFuel = state.fuelLogs.map { it.log }
                    val costPerKm = fuelCostPerKm(rawFuel)
                    val monthly = monthlyFuelSpend(rawFuel).takeLast(12)
                    val prices = priceTrend(rawFuel).takeLast(30)
                    val missingOdo = fillsWithoutOdometer(rawFuel)
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val bg = MaterialTheme.colorScheme.surfaceVariant
                            val fg = MaterialTheme.colorScheme.onSurfaceVariant
                            StatTile("Cost / km", costPerKm?.let { formatCurrencyDecimal(it, cur) } ?: "--", bg, fg, Modifier.weight(1f))
                            StatTile(
                                "Avg / month",
                                if (monthly.isNotEmpty()) formatCurrency(monthly.map { it.cost }.average(), cur) else "--",
                                bg, fg, Modifier.weight(1f)
                            )
                        }
                    }
                    if (missingOdo > 0) {
                        item {
                            Text(
                                "$missingOdo fill-up(s) have no odometer reading and are left out of mileage and cost per km.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                    if (monthly.size >= 2) item { MonthlyFuelChart(monthly, cur) }
                    if (prices.size >= 2) item { FuelPriceChart(prices, cur, dateFormat) }
                    if (state.vehicleFuelSummaries.size > 1) item { VehicleFuelComparison(state.vehicleFuelSummaries, cur) }
                }
                if (points.size >= 2) {
                    item { EconomyChart(points, dateFormat) }
                } else {
                    item {
                        Text(
                            "Log at least two full-tank fill-ups to see your mileage trend.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                item {
                    ExpandCard("Fuel totals", "${state.fuelLogs.size} fill-ups • ${formatQuantity(stats.totalFuelLiters, 0)}") {
                        KeyValue("Total fuel spent", formatCurrency(stats.totalFuelCost, cur), bold = true)
                        KeyValue("Total ${DisplayUnits.fuelType.quantityUnit}", formatQuantity(stats.totalFuelLiters, 1))
                        KeyValue("Fuel cost / km", formatCurrencyDecimal(stats.fuelCostPerKm, cur))
                        if (state.fuelLogs.isNotEmpty()) {
                            KeyValue("Average per fill-up", formatCurrency(stats.totalFuelCost / state.fuelLogs.size, cur))
                        }
                        if (points.isNotEmpty()) {
                            KeyValue("Best tank", formatEconomy(points.maxOf { it.value }, 1))
                            KeyValue("Worst tank", formatEconomy(points.minOf { it.value }, 1))
                        }
                        stats.latestPricePerLiter?.let { KeyValue("Latest price $priceUnitSuffix", formatCurrencyDecimal(it, cur)) }
                    }
                }
                if (state.fuelLogs.isNotEmpty()) {
                    item {
                        ExpandCard("Recent fill-ups", "Last ${minOf(5, state.fuelLogs.size)}") {
                            state.fuelLogs.take(5).forEach { f ->
                                KeyValue(
                                    "${formatDate(f.log.date, dateFormat)} • ${formatQuantity(f.log.liters, 1)}" +
                                        (f.economyKmPerLiter?.let { " • ${formatEconomy(it)}" } ?: ""),
                                    formatCurrency(f.log.totalCost, cur)
                                )
                            }
                        }
                    }
                }
            }

            else -> {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val bg = MaterialTheme.colorScheme.surfaceVariant
                        val fg = MaterialTheme.colorScheme.onSurfaceVariant
                        StatTile(VehicleCostStandard.RUNNING_COST, formatCurrency(periodSummary.runningCost, cur), bg, fg, Modifier.weight(1f))
                        StatTile(VehicleCostStandard.TCO_SHORT, formatCurrency(periodSummary.tco, cur), bg, fg, Modifier.weight(1f))
                        StatTile(VehicleCostStandard.NET_OWNERSHIP_COST, formatCurrency(periodSummary.netOwnershipCost, cur), bg, fg, Modifier.weight(1f))
                    }
                }
                item {
                    ExpandCard(VehicleCostStandard.TCO, formatCurrency(periodSummary.tco, cur), startExpanded = true) {
                        val purchaseParts = listOf(
                            "Ex-showroom price" to profile.exShowroomPrice,
                            "Registration & tax" to profile.registrationAndTax,
                            "Initial insurance" to profile.initialInsurance,
                            "Accessories" to profile.accessoriesCost
                        ).filter { it.second > 0 }
                        KeyValue("Purchase cost (reference)", formatCurrency(periodSummary.purchaseCost, cur), bold = true)
                        if (purchaseParts.size > 1 || (purchaseParts.size == 1 && purchaseParts[0].second != periodSummary.purchaseCost)) {
                            purchaseParts.forEach { (label, amount) -> KeyValue("   $label", formatCurrency(amount, cur)) }
                        }
                        KeyValue(VehicleCostStandard.RUNNING_COST, formatCurrency(periodSummary.runningCost, cur), bold = true)
                        KeyValue("Depreciation", formatCurrency(periodSummary.depreciation, cur))
                        if (periodSummary.loanInterest > 0) KeyValue("Loan interest", formatCurrency(periodSummary.loanInterest, cur))
                        if (periodSummary.insuranceCost > 0) KeyValue("Insurance", formatCurrency(periodSummary.insuranceCost, cur))
                        if (periodSummary.roadTaxAndOtherCost > 0) KeyValue("Road Tax / Other", formatCurrency(periodSummary.roadTaxAndOtherCost, cur))
                        if (periodSummary.accessoriesCost > 0) KeyValue("Accessories", formatCurrency(periodSummary.accessoriesCost, cur))
                        if (periodSummary.otherOwnershipExpenses > 0) KeyValue("Fines / Other ownership", formatCurrency(periodSummary.otherOwnershipExpenses, cur))
                        if (periodSummary.recoveryIncome > 0) KeyValue("Income / recoveries (offset)", "-${formatCurrency(periodSummary.recoveryIncome, cur)}")
                        HorizontalDivider()
                        KeyValue(VehicleCostStandard.NET_OWNERSHIP_COST, formatCurrency(periodSummary.netOwnershipCost, cur), bold = true)
                        KeyValue(VehicleCostStandard.TCO, formatCurrency(periodSummary.tco, cur), bold = true)
                        if (stats.totalInsuranceBenefit > 0) {
                            HorizontalDivider()
                            KeyValue("Insurance benefit (paid by insurer, not in the costs above)", formatCurrency(stats.totalInsuranceBenefit, cur), bold = true)
                            KeyValue("Total bills incl. insurer's share", formatCurrency(periodSummary.tco + stats.totalInsuranceBenefit, cur))
                        }
                    }
                }
                item {
                    ExpandCard("Per-KM Cost Breakdown", "${VehicleCostStandard.RUNNING_COST_PER_KM}: ${formatPerKm(periodSummary.runningCostPerKm, cur)}", startExpanded = true) {
                        val rKm = periodSummary.runningCostPerKm ?: 0.0
                        val nKm = periodSummary.netOwnershipCostPerKm ?: 0.0
                        val tKm = periodSummary.tcoPerKm ?: 0.0
                        val maxV = maxOf(rKm, nKm, tKm, 0.0001)
                        CostBar(VehicleCostStandard.RUNNING_COST_PER_KM, rKm, maxV, TealSecondary, cur)
                        CostBar(VehicleCostStandard.NET_OWNERSHIP_COST_PER_KM, nKm, maxV, MaterialTheme.colorScheme.secondary, cur)
                        CostBar(VehicleCostStandard.TCO_PER_KM, tKm, maxV, MaterialTheme.colorScheme.primary, cur)
                        KeyValue("Distance (${range.label})", if (periodSummary.distanceKm > 0) formatKm(periodSummary.distanceKm) else "N/A")
                    }
                }
                if (profile.loanPrincipal > 0) {
                    item {
                        val total = profile.emiMonthsTotal.coerceAtLeast(1)
                        val frac = (profile.emiMonthsPaid.toFloat() / total).coerceIn(0f, 1f)
                        ExpandCard("Loan & EMI", "${profile.emiMonthsPaid}/${profile.emiMonthsTotal} EMIs paid \u2022 ${formatCurrency(stats.remainingLoanBalance, cur)} left", startExpanded = true) {
                            LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth().height(8.dp))
                            KeyValue("Remaining loan balance", formatCurrency(stats.remainingLoanBalance, cur), bold = true)
                            KeyValue("Monthly EMI", formatCurrency(profile.effectiveMonthlyEmi, cur))
                            KeyValue("EMIs paid so far", formatCurrency(profile.effectiveMonthlyEmi * profile.emiMonthsPaid, cur))
                            KeyValue("Interest paid so far", formatCurrency(stats.totalEmiInterestCost, cur))
                        }
                    }
                }
                item {
                    val effectiveResale = stats.estimatedResaleValue
                    if (effectiveResale > 0) {
                        val cash = effectiveResale - stats.remainingLoanBalance
                        val suffix = if (profile.estimatedResaleValue > 0) "" else " (model estimate)"
                        ExpandCard("If you sold today", "Cash after closing loan ${formatCurrency(cash, cur)}") {
                            KeyValue("Estimated resale value$suffix", formatCurrency(effectiveResale, cur))
                            if (stats.remainingLoanBalance > 0) KeyValue("Loan to close", formatCurrency(stats.remainingLoanBalance, cur))
                            KeyValue("Cash in hand", formatCurrency(cash, cur), bold = true)
                            KeyValue("Depreciation so far", formatCurrency(stats.estimatedDepreciation, cur))
                            KeyValue(VehicleCostStandard.NET_OWNERSHIP_COST, formatCurrency(stats.netOwnershipCost, cur), bold = true)
                        }
                    } else {
                        Text(
                            "Add an estimated resale value in Garage → Vehicle (Purchase & loan) to see depreciation and sell-today numbers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (profile.insuranceNextDueDate.isNotBlank()) {
                    item {
                        val days = runCatching { ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(profile.insuranceNextDueDate)) }.getOrNull()
                        val summary = when {
                            days == null -> "Due ${formatDate(profile.insuranceNextDueDate, dateFormat)}"
                            days < 0 -> "Expired ${-days} days ago"
                            else -> "Renews in $days days"
                        }
                        ExpandCard("Insurance", summary) {
                            KeyValue("Provider", profile.insuranceProvider.ifBlank { "--" })
                            KeyValue("Term", profile.insuranceTermLabel)
                            KeyValue("Next due", formatDate(profile.insuranceNextDueDate, dateFormat), bold = true)
                            if (profile.insurancePremium > 0) KeyValue("Premium", formatCurrency(profile.insurancePremium, cur))
                        }
                    }
                }
            }
        }
    }
}

// ---------- data helpers ----------

private fun categoryColor(cat: ExpenseCategory): Color = CategoryColors.of(cat)

private fun buildSlices(
    fuelEntries: List<EntryLine>,
    expenses: List<com.carcoststats.app.data.ExpenseLog>
): List<Slice> {
    val out = mutableListOf<Slice>()
    val fuelSum = fuelEntries.sumOf { it.amount }
    if (fuelSum > 0) out.add(Slice("Fuel", fuelSum, TealSecondary, fuelEntries.sortedByDescending { it.date }))
    ExpenseCategory.entries.forEach { cat ->
        val items = expenses.filter { it.category == cat }
        val sum = items.sumOf { it.cost }
        if (sum > 0) {
            out.add(
                Slice(
                    cat.label, sum, categoryColor(cat),
                    items.sortedByDescending { it.date }.map { EntryLine(it.date, it.title.ifBlank { cat.label }, it.cost) }
                )
            )
        }
    }
    return out.sortedByDescending { it.amount }
}

private fun monthLabel(key: String): String = runCatching {
    val ym = YearMonth.parse(key)
    "${ym.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())} ${ym.year % 100}"
}.getOrDefault(key)

// ---------- small building blocks ----------

@Composable
private fun StatTile(
    label: String,
    value: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun KeyValue(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(end = 8.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun ExpandCard(
    title: String,
    summary: String? = null,
    startExpanded: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    var expanded by rememberSaveable(title) { mutableStateOf(startExpanded) }
    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().animateContentSize()) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (summary != null && !expanded) {
                        Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = if (expanded) "Collapse" else "Expand")
            }
            if (expanded) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = content
                )
            }
        }
    }
}

@Composable
private fun CostBar(label: String, value: Double, maxValue: Double, color: Color, cur: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text("${formatCurrencyDecimal(value, cur)} / km", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        }
        Box(modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth((value / maxValue).toFloat().coerceIn(0.02f, 1f))
                    .background(color, RoundedCornerShape(4.dp))
            )
        }
    }
}

// ---------- interactive charts ----------

@Composable
private fun MonthlyChart(months: List<MonthlyCostSummary>, cur: String) {
    var selected by remember(months) { mutableIntStateOf(-1) }
    val maxTotal = months.maxOf { it.totalCost }.coerceAtLeast(1.0)
    val chartHeight = 130f

    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Monthly spend", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            val sel = months.getOrNull(selected)
            if (sel != null) {
                Text(
                    "${monthLabel(sel.monthKey)}: ${formatCurrency(sel.totalCost, cur)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "Fuel ${formatCurrency(sel.fuelCost, cur)} • Service & other ${formatCurrency(sel.maintenanceCost, cur)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text("Tap a bar for details • last ${months.size} months", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val gridColor = MaterialTheme.colorScheme.outlineVariant
            Box(modifier = Modifier.fillMaxWidth().height(chartHeight.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                        val y = size.height * frac
                        drawLine(gridColor.copy(alpha = 0.6f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    }
                }
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    months.forEachIndexed { i, m ->
                        val a = if (selected == -1 || selected == i) 1f else 0.35f
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable { selected = if (selected == i) -1 else i },
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            if (m.maintenanceCost > 0) {
                                val h = maxOf(chartHeight * (m.maintenanceCost / maxTotal).toFloat(), 2f)
                                Box(modifier = Modifier.fillMaxWidth().height(h.dp).alpha(a).background(AmberAccent))
                            }
                            if (m.fuelCost > 0) {
                                val h = maxOf(chartHeight * (m.fuelCost / maxTotal).toFloat(), 2f)
                                Box(modifier = Modifier.fillMaxWidth().height(h.dp).alpha(a).background(TealSecondary))
                            }
                        }
                    }
                }
            }
            val crossesYears = months.map { it.monthKey.take(4) }.distinct().size > 1
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                months.forEachIndexed { idx, m ->
                    val lbl = runCatching {
                        val ym = YearMonth.parse(m.monthKey)
                        val shortMon = ym.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                        if (crossesYears && (idx == 0 || ym.monthValue == 1)) "$shortMon '${ym.year % 100}" else shortMon
                    }.getOrDefault(m.monthKey.takeLast(2))
                    Text(lbl, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Clip)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Mid ${formatCurrency(maxTotal / 2, cur)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Max ${formatCurrency(maxTotal, cur)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendDot(TealSecondary, "Fuel")
                LegendDot(AmberAccent, "Service & other")
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(10.dp).background(color, RoundedCornerShape(3.dp)))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun EconomyChart(points: List<EconPoint>, dateFormat: DateFormatOption) {
    var selected by remember(points) { mutableIntStateOf(points.size - 1) }
    val lineColor = TealSecondary
    val n = points.size
    val minV = points.minOf { it.value }
    val maxV = points.maxOf { it.value }
    val range = (maxV - minV).let { if (it < 0.0001) 1.0 else it }

    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Mileage trend ($economyUnitLabel)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            val p = points[selected.coerceIn(0, n - 1)]
            Text(
                "${formatDate(p.date, dateFormat)} • ${formatEconomy(p.value)}" +
                    if (p.fills > 1) " (avg of ${p.fills} fills)" else "",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            val gridColor = MaterialTheme.colorScheme.outlineVariant
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Min ${formatEconomy(minV)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Max ${formatEconomy(maxV)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .pointerInput(n) {
                        detectTapGestures { o ->
                            selected = ((o.x / (size.width.toFloat() / (n - 1))).roundToInt()).coerceIn(0, n - 1)
                        }
                    }
                    .pointerInput(n) {
                        detectHorizontalDragGestures { change, _ ->
                            selected = ((change.position.x / (size.width.toFloat() / (n - 1))).roundToInt()).coerceIn(0, n - 1)
                        }
                    }
            ) {
                val stepX = size.width / (n - 1)
                fun yFor(v: Double): Float = size.height * (0.9f - 0.8f * ((v - minV) / range).toFloat())
                listOf(0.1f, 0.5f, 0.9f).forEach { frac ->
                    val y = size.height * frac
                    drawLine(gridColor.copy(alpha = 0.55f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                }
                val path = Path()
                points.forEachIndexed { i, pt ->
                    val x = stepX * i
                    if (i == 0) path.moveTo(x, yFor(pt.value)) else path.lineTo(x, yFor(pt.value))
                }
                drawPath(path = path, color = lineColor, style = Stroke(width = 3.dp.toPx()))
                points.forEachIndexed { i, pt ->
                    drawCircle(color = lineColor, radius = 3.dp.toPx(), center = Offset(stepX * i, yFor(pt.value)))
                }
                val si = selected.coerceIn(0, n - 1)
                val sx = stepX * si
                drawLine(
                    color = lineColor.copy(alpha = 0.4f),
                    start = Offset(sx, 0f),
                    end = Offset(sx, size.height),
                    strokeWidth = 1.dp.toPx()
                )
                drawCircle(color = lineColor, radius = 8.dp.toPx(), center = Offset(sx, yFor(points[si].value)))
                drawCircle(color = Color.White, radius = 3.dp.toPx(), center = Offset(sx, yFor(points[si].value)))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDate(points.first().date, dateFormat), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatDate(points.last().date, dateFormat), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("Tap or drag along the line to inspect each tank", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CategoryCard(
    slices: List<Slice>,
    total: Double,
    range: DateRange,
    cur: String,
    dateFormat: DateFormatOption
) {
    var selected by remember(slices) { mutableStateOf<String?>(null) }
    val sliceTotal = slices.sumOf { it.amount }

    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().animateContentSize()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Where the money went • ${range.label}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (slices.isEmpty() || sliceTotal <= 0.0) {
                Text("No spending logged in this period.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                return@Column
            }
            val sel = slices.firstOrNull { it.label == selected }

            Box(modifier = Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
                Canvas(
                    modifier = Modifier
                        .size(150.dp)
                        .pointerInput(slices) {
                            detectTapGestures { o ->
                                val dx = o.x - size.width / 2f
                                val dy = o.y - size.height / 2f
                                var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 90.0
                                if (deg < 0) deg += 360.0
                                var acc = 0.0
                                val hit = slices.firstOrNull { sl ->
                                    acc += sl.amount / sliceTotal * 360.0
                                    deg <= acc
                                }
                                selected = if (hit == null || hit.label == selected) null else hit.label
                            }
                        }
                ) {
                    val stroke = 26.dp.toPx()
                    val pad = (stroke + 6.dp.toPx()) / 2f
                    var start = -90f
                    slices.forEach { sl ->
                        val sweep = (sl.amount / sliceTotal * 360.0).toFloat()
                        val isSel = sl.label == selected
                        val dim = selected != null && !isSel
                        drawArc(
                            color = sl.color.copy(alpha = if (dim) 0.35f else 1f),
                            startAngle = start,
                            sweepAngle = (sweep - 1f).coerceAtLeast(0.5f),
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = Size(size.width - 2 * pad, size.height - 2 * pad),
                            style = Stroke(width = if (isSel) stroke + 6.dp.toPx() else stroke)
                        )
                        start += sweep
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(sel?.label ?: "Total", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        formatCurrency(sel?.amount ?: total, cur),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (sel != null) {
                        Text("${(sel.amount / sliceTotal * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            slices.forEach { sl ->
                val isSel = sl.label == selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSel) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .clickable { selected = if (isSel) null else sl.label }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(10.dp).background(sl.color, RoundedCornerShape(3.dp)))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(sl.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(
                        "${formatCurrency(sl.amount, cur)}  ${(sl.amount / sliceTotal * 100).roundToInt()}%",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (sel != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                if (sel.entries.isEmpty()) {
                    Text(sel.note ?: "No individual entries.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text("Latest ${sel.label.lowercase()} entries", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    sel.entries.take(6).forEach { e ->
                        KeyValue("${formatDate(e.date, dateFormat)} • ${e.title}", formatCurrency(e.amount, cur))
                    }
                    if (sel.entries.size > 6) {
                        Text(
                            "+${sel.entries.size - 6} more in the ${if (sel.label == "Fuel") "Fuel" else "Service"} tab",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
