package com.carcoststats.app.ui.home

import com.carcoststats.app.ui.home.components.*

import com.carcoststats.app.data.model.priceUnitSuffix
import com.carcoststats.app.data.model.formatQuantity
import com.carcoststats.app.data.model.DisplayUnits
import com.carcoststats.app.data.model.economyUnitLabel
import com.carcoststats.app.data.model.formatEconomy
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
import com.carcoststats.app.domain.costs.AttentionSeverity
import com.carcoststats.app.ui.theme.AppRadius
import com.carcoststats.app.ui.theme.AppSpacing
import com.carcoststats.app.ui.theme.SegmentedTabs
import com.carcoststats.app.ui.theme.SemanticTone
import com.carcoststats.app.ui.theme.StatusBadge
import com.carcoststats.app.ui.theme.FlatCard
import com.carcoststats.app.ui.theme.semanticColors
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
import com.carcoststats.app.domain.costs.AttentionKind
import com.carcoststats.app.data.db.CarCostDataState
import com.carcoststats.app.domain.costs.SetupStep
import com.carcoststats.app.domain.costs.attentionItems
import com.carcoststats.app.domain.costs.fuelTrendInsights
import com.carcoststats.app.domain.costs.inPreviousPeriod
import com.carcoststats.app.domain.costs.percentChange
import com.carcoststats.app.domain.costs.projectMonthSpend
import com.carcoststats.app.domain.costs.setupChecklist
import com.carcoststats.app.domain.costs.spentThisMonth
import com.carcoststats.app.domain.trips.summarizeAllTrips
import com.carcoststats.app.domain.costs.typicalMonthlySpend
import com.carcoststats.app.data.model.DateFormatOption
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.MonthlyCostSummary
import com.carcoststats.app.data.reminders.ReminderStage
import com.carcoststats.app.domain.fuel.fillsWithoutOdometer
import com.carcoststats.app.domain.costs.VehicleCostCalculator
import com.carcoststats.app.domain.costs.VehicleCostOptions
import com.carcoststats.app.domain.costs.VehicleCostStandard
import com.carcoststats.app.domain.fuel.fuelCostPerKm
import com.carcoststats.app.domain.fuel.monthlyFuelSpend
import com.carcoststats.app.domain.fuel.priceTrend
import com.carcoststats.app.data.reminders.reminderStageLabel
import com.carcoststats.app.data.reminders.upcomingReminders
import com.carcoststats.app.data.model.inDateRange
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.CoralRepair
import com.carcoststats.app.ui.theme.IndigoSpares
import com.carcoststats.app.ui.theme.TealSecondary
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.roundToInt
import com.carcoststats.app.ui.common.formatCurrency
import com.carcoststats.app.ui.common.formatCurrencyDecimal
import com.carcoststats.app.ui.common.formatDate
import com.carcoststats.app.ui.common.formatKm
import com.carcoststats.app.ui.common.formatPerKm
import com.carcoststats.app.ui.fuel.FuelPriceChart
import com.carcoststats.app.ui.fuel.MonthlyFuelChart
import com.carcoststats.app.ui.fuel.VehicleFuelComparison

// Fuel first, then everything else spent, then the ownership picture
private val TAB_TITLES = listOf("Fuel", "Spending", "Ownership")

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
    val periodExpenses = remember(state.expenseLogs, range) {
        state.expenseLogs.filter { inDateRange(it.date, range) }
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
            state.expenseLogs.filter { inPreviousPeriod(it.date, range) }.sumOf { it.cost }
    }
    val periodChange = if (range == DateRange.ALL) null else percentChange(periodTotal, previousTotal)

    val attention = remember(state) { state.attentionItems() }
    val spentMonth = remember(state.fuelLogs, state.expenseLogs) {
        spentThisMonth(state.fuelLogs.map { it.log.date to it.log.totalCost } + state.expenseLogs.map { it.date to it.cost })
    }
    val typicalMonth = remember(stats.monthlyBreakdown) { typicalMonthlySpend(stats.monthlyBreakdown) }
    val ongoingTrip = remember(state.trips, state.tripLinks, state.fuelLogs, state.expenseLogs) {
        summarizeAllTrips(state.trips, state.tripLinks, state.fuelLogs.map { it.log }, state.expenseLogs)
            .firstOrNull { it.isOngoing }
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

    val overdueCount = remember(attention) { attention.count { it.severity == AttentionSeverity.OVERDUE } }
    val dueSoonCount = remember(attention) { attention.count { it.severity == AttentionSeverity.DUE_SOON } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = AppSpacing.ScreenHorizontal, top = AppSpacing.CardSpacing, end = AppSpacing.ScreenHorizontal, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.CardSpacing)
    ) {
        backupWarningItem(backupWarning, onClick = onOpenBackupSettings)

        // Compact Vehicle Summary Card: period spend, odometer, current-month cost, economy, and overdue status
        item {
            FlatCard(
                shape = RoundedCornerShape(AppRadius.LargeCard),
                modifier = Modifier.fillMaxWidth()
            ) {
                val fg = MaterialTheme.colorScheme.onSurface
                val quiet = MaterialTheme.colorScheme.onSurfaceVariant
                val sem = MaterialTheme.semanticColors
                var menuOpen by remember { mutableStateOf(false) }
                Column(
                    modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Vehicle summary", style = MaterialTheme.typography.labelLarge, color = quiet)
                            when {
                                overdueCount > 0 -> StatusBadge(
                                    text = "$overdueCount overdue",
                                    tone = SemanticTone.CRITICAL,
                                    modifier = Modifier.clickable { onOpenAttention(attention.first().kind) }
                                )
                                dueSoonCount > 0 -> StatusBadge(
                                    text = "$dueSoonCount due soon",
                                    tone = SemanticTone.WARNING,
                                    modifier = Modifier.clickable { onOpenAttention(attention.first().kind) }
                                )
                                else -> StatusBadge(text = "Up to date", tone = SemanticTone.HEALTHY)
                            }
                        }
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(formatCurrency(periodTotal, cur), style = MaterialTheme.typography.headlineLarge, color = fg)
                            if (periodChange != null) {
                                val up = periodChange >= 0
                                Text(
                                    "${if (up) "\u25B2" else "\u25BC"} ${String.format("%.0f", kotlin.math.abs(periodChange))}% vs previous",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = if (up) sem.critical else sem.healthy
                                )
                            }
                        }
                        Text(
                            "$entryCount entries",
                            style = MaterialTheme.typography.labelMedium,
                            color = quiet
                        )
                    }

                    HeroBudgetLine(budget = monthlyBudget, spentThisMonth = spentMonth, currency = cur, onEdit = { showBudgetDialog = true })

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("This month", style = MaterialTheme.typography.labelSmall, color = quiet)
                            Text(formatCurrency(spentMonth, cur), style = MaterialTheme.typography.titleSmall, color = fg)
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Latest odo", style = MaterialTheme.typography.labelSmall, color = quiet)
                            Text(formatKm(state.odometerKm), style = MaterialTheme.typography.titleSmall, color = fg)
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text("Avg economy", style = MaterialTheme.typography.labelSmall, color = quiet)
                            Text(
                                if (stats.averageFuelEconomyKmPerL > 0) formatEconomy(stats.averageFuelEconomyKmPerL, 1) else "--",
                                style = MaterialTheme.typography.titleSmall,
                                color = fg
                            )
                        }
                    }
                }
            }
        }

        // Compact metric tiles
        item {
            val tileBg = MaterialTheme.colorScheme.surface
            val tileFg = MaterialTheme.colorScheme.onSurface
            val showTcoPerKm = periodSummary.depreciation > 0
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Fuel", formatCurrency(fuelTotal, cur), tileBg, tileFg, Modifier.weight(1f)) { tab = 0 }
                StatTile("Service & other", formatCurrency(otherTotal, cur), tileBg, tileFg, Modifier.weight(1f)) { tab = 1 }
                if (showTcoPerKm) {
                    StatTile(VehicleCostStandard.TCO_PER_KM, formatPerKm(periodSummary.tcoPerKm, cur), tileBg, tileFg, Modifier.weight(1f)) { tab = 2 }
                } else {
                    StatTile(VehicleCostStandard.RUNNING_COST_PER_KM, formatPerKm(periodSummary.runningCostPerKm, cur), tileBg, tileFg, Modifier.weight(1f)) { tab = 2 }
                }
            }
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

        // The three blocks below are written in the order Spending, Fuel, Ownership; the tabs show Fuel, Spending, Ownership
        val statsBlock = when (tab) { 0 -> 1; 1 -> 0; else -> 2 }
        when (statsBlock) {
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
                        val frac = (profile.effectiveEmisPaid.toFloat() / total).coerceIn(0f, 1f)
                        ExpandCard("Loan & EMI", "${profile.effectiveEmisPaid}/${profile.emiMonthsTotal} EMIs paid \u2022 ${formatCurrency(stats.remainingLoanBalance, cur)} left", startExpanded = true) {
                            LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth().height(8.dp))
                            KeyValue("Remaining loan balance", formatCurrency(stats.remainingLoanBalance, cur), bold = true)
                            KeyValue("Monthly EMI", formatCurrency(profile.effectiveMonthlyEmi, cur))
                            KeyValue("EMIs paid so far", formatCurrency(profile.effectiveMonthlyEmi * profile.effectiveEmisPaid, cur))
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
                            "Add an estimated resale value in Garage (Purchase cost) to see depreciation and sell-today numbers.",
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

