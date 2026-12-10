package com.carcoststats.app.ui.home

import com.carcoststats.app.ui.common.LocalFuelWords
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.FilledTonalButton
import androidx.compose.foundation.layout.PaddingValues as BtnPaddingValues
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.carcoststats.app.R
import com.carcoststats.app.domain.costs.AttentionKind
import com.carcoststats.app.data.db.CarCostDataState
import com.carcoststats.app.domain.costs.SetupStep
import com.carcoststats.app.domain.costs.attentionItems
import com.carcoststats.app.domain.costs.fuelTrendInsights
import com.carcoststats.app.domain.costs.inPreviousPeriod
import com.carcoststats.app.domain.costs.percentChange
import com.carcoststats.app.domain.costs.setupChecklist
import com.carcoststats.app.domain.costs.spentThisMonth
import com.carcoststats.app.domain.trips.summarizeAllTrips
import com.carcoststats.app.data.model.DateFormatOption
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.MonthlyCostSummary
import com.carcoststats.app.data.reminders.ReminderStage
import com.carcoststats.app.domain.fuel.fillsWithoutOdometer
import com.carcoststats.app.data.catalogue.AccountingClassification
import com.carcoststats.app.domain.costs.VehicleCostCalculator
import com.carcoststats.app.domain.costs.VehicleCostOptions
import com.carcoststats.app.domain.costs.VehicleCostStandard
import com.carcoststats.app.domain.costs.prepareYearOverYearComparison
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.carcoststats.app.domain.costs.computeCategoryBudgets
import com.carcoststats.app.ui.common.formatCurrencyMasked as formatCurrency
import com.carcoststats.app.ui.common.maskAmount
import com.carcoststats.app.ui.common.formatCurrencyDecimalMasked as formatCurrencyDecimal
import com.carcoststats.app.ui.common.formatDate
import com.carcoststats.app.ui.common.formatKm
import com.carcoststats.app.ui.common.formatPerKmMasked as formatPerKm
import com.carcoststats.app.ui.fuel.FuelPriceChart
import com.carcoststats.app.ui.fuel.MonthlyFuelChart
import com.carcoststats.app.ui.fuel.VehicleFuelComparison

// Fuel first, then everything else spent, then the ownership picture
@Composable
private fun tabTitles(): List<String> = listOf(
    stringResource(if (DisplayUnits.fuelType.isElectric) R.string.home_tab_charge else R.string.home_tab_fuel),
    stringResource(R.string.home_tab_spending),
    stringResource(R.string.home_tab_ownership)
)

@Composable
fun DashboardScreen(
    state: CarCostDataState,
    dateFormat: DateFormatOption,
    range: DateRange,
    onRangeChange: (DateRange) -> Unit,
    backupWarning: String? = null,
    monthlyBudget: Double = 0.0,
    onSetMonthlyBudget: (Double) -> Unit = {},
    categoryBudgets: Map<ExpenseCategory, Double> = emptyMap(),
    onSetCategoryBudget: (ExpenseCategory, Double) -> Unit = { _, _ -> },
    hideAmounts: Boolean = false,
    onToggleHideAmounts: () -> Unit = {},
    autoTripId: Long = 0L,
    onSetAutoTrip: (Long) -> Unit = {},
    autoBackupOn: Boolean = false,
    showSetupCard: Boolean = true,
    onDismissSetupCard: () -> Unit = {},
    onOpenAttention: (AttentionKind) -> Unit = {},
    onOpenTrips: () -> Unit = {},
    onSetupStep: (SetupStep) -> Unit = {},
    onOpenBackupSettings: () -> Unit = {},
    onOpenFuelTab: (() -> Unit)? = null,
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
    val reportableExpenses = remember(state.expenseLogs, costOptions) {
        state.expenseLogs.filter {
            val cls = VehicleCostCalculator.classifyExpense(it, costOptions)
            cls == AccountingClassification.RUNNING_COST || cls == AccountingClassification.OWNERSHIP_COST
        }
    }
    val periodExpenses = remember(reportableExpenses, range) {
        reportableExpenses.filter { inDateRange(it.date, range) }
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

    val fuelWords = LocalFuelWords.current
    val slices = remember(periodFuel, periodExpenses, fuelWords) {
        buildSlices(periodFuel.map { EntryLine(it.date, it.station.ifBlank { fuelWords.fillName }, it.totalCost) }, periodExpenses, fuelLabel = fuelWords.tabLabel)
    }

    val previousTotal = remember(state.fuelLogs, reportableExpenses, range) {
        state.fuelLogs.filter { inPreviousPeriod(it.log.date, range) }.sumOf { it.log.totalCost } +
            reportableExpenses.filter { inPreviousPeriod(it.date, range) }.sumOf { it.cost }
    }
    val periodChange = if (range == DateRange.ALL) null else percentChange(periodTotal, previousTotal)

    val attention = remember(state) { state.attentionItems() }
    val spentMonth = remember(state.fuelLogs, reportableExpenses) {
        spentThisMonth(state.fuelLogs.map { it.log.date to it.log.totalCost } + reportableExpenses.map { it.date to it.cost })
    }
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
    var showCategoryBudgetDialog by remember { mutableStateOf(false) }
    if (showBudgetDialog) {
        BudgetDialog(
            current = monthlyBudget,
            currency = cur,
            onSave = { onSetMonthlyBudget(it); showBudgetDialog = false },
            onDismiss = { showBudgetDialog = false }
        )
    }
    if (showCategoryBudgetDialog) {
        var drafts by remember(categoryBudgets) {
            mutableStateOf(ExpenseCategory.entries.associateWith { cat ->
                categoryBudgets[cat]?.takeIf { it > 0.0 }?.toLong()?.toString().orEmpty()
            })
        }
        AlertDialog(
            onDismissRequest = { showCategoryBudgetDialog = false },
            title = { Text(stringResource(R.string.budget_per_category_title)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExpenseCategory.entries.forEach { cat ->
                        OutlinedTextField(
                            value = drafts[cat].orEmpty(),
                            onValueChange = { v ->
                                val clean = v.filter { it.isDigit() || it == '.' }
                                drafts = drafts + (cat to clean)
                            },
                            label = { Text("${cat.label} ($cur)") },
                            placeholder = { Text(stringResource(R.string.budget_none_placeholder)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.Button(onClick = {
                    ExpenseCategory.entries.forEach { cat ->
                        val amt = drafts[cat]?.toDoubleOrNull() ?: 0.0
                        onSetCategoryBudget(cat, amt)
                    }
                    showCategoryBudgetDialog = false
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showCategoryBudgetDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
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
                            Text(stringResource(R.string.home_vehicle_summary), style = MaterialTheme.typography.labelLarge, color = quiet)
                            when {
                                overdueCount > 0 -> StatusBadge(
                                    text = stringResource(R.string.home_overdue_count, overdueCount),
                                    tone = SemanticTone.CRITICAL,
                                    modifier = Modifier.clip(RoundedCornerShape(50)).clickable {
                                        onOpenAttention(attention.firstOrNull { it.severity == AttentionSeverity.OVERDUE }?.kind ?: attention.first().kind)
                                    }
                                )
                                dueSoonCount > 0 -> StatusBadge(
                                    text = stringResource(R.string.home_due_soon_count, dueSoonCount),
                                    tone = SemanticTone.WARNING,
                                    modifier = Modifier.clip(RoundedCornerShape(50)).clickable {
                                        onOpenAttention(attention.firstOrNull { it.severity == AttentionSeverity.DUE_SOON }?.kind ?: attention.first().kind)
                                    }
                                )
                                else -> StatusBadge(text = stringResource(R.string.home_up_to_date), tone = SemanticTone.HEALTHY)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.IconButton(onClick = onToggleHideAmounts) {
                                Icon(
                                    if (hideAmounts) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = stringResource(if (hideAmounts) R.string.home_show_amounts else R.string.home_hide_amounts),
                                    tint = quiet
                                )
                            }
                            Box {
                                androidx.compose.material3.TextButton(onClick = { menuOpen = true }) {
                                    Text(range.label, style = MaterialTheme.typography.labelMedium)
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Icon(Icons.Default.ExpandMore, contentDescription = stringResource(R.string.home_change_period), modifier = Modifier.size(18.dp))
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
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(maskAmount(formatCurrency(periodTotal, cur), hideAmounts), style = MaterialTheme.typography.headlineLarge, color = fg)
                            if (periodChange != null) {
                                val up = periodChange >= 0
                                Text(
                                    stringResource(R.string.home_vs_previous, if (up) "\u25B2" else "\u25BC", String.format("%.0f", kotlin.math.abs(periodChange))),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = if (up) sem.critical else sem.healthy
                                )
                            }
                        }
                        Text(
                            pluralStringResource(R.plurals.home_entries_count, entryCount, entryCount),
                            style = MaterialTheme.typography.labelMedium,
                            color = quiet
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Tap to set or change the monthly budget. Once a budget exists the spend reads "spent / budget" + compact pacing bar.
                        Column(modifier = Modifier.weight(1f).clickable { showBudgetDialog = true }) {
                            Text(stringResource(R.string.home_this_month), style = MaterialTheme.typography.labelSmall, color = quiet)
                            Text(
                                buildAnnotatedString {
                                    append(formatCurrency(spentMonth, cur))
                                    if (monthlyBudget > 0.0) {
                                        withStyle(SpanStyle(color = quiet.copy(alpha = 0.6f), fontWeight = FontWeight.Normal)) {
                                            append(" / " + formatCurrency(monthlyBudget, cur))
                                        }
                                    }
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = fg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (monthlyBudget > 0.0) {
                                val pct = (spentMonth / monthlyBudget).toFloat().coerceIn(0f, 1f)
                                val barColor = when {
                                    spentMonth >= monthlyBudget -> sem.critical
                                    spentMonth >= monthlyBudget * 0.8 -> sem.warning
                                    else -> MaterialTheme.colorScheme.primary
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.85f)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(pct.coerceAtLeast(0.03f))
                                            .background(barColor, RoundedCornerShape(2.dp))
                                    )
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(stringResource(R.string.home_latest_odo), style = MaterialTheme.typography.labelSmall, color = quiet)
                            Text(formatKm(state.odometerKm), style = MaterialTheme.typography.titleSmall, color = fg)
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text(stringResource(R.string.home_avg_economy), style = MaterialTheme.typography.labelSmall, color = quiet)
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

        state.allVehiclesTotals?.let { allTotals ->
            item {
                FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(R.string.home_all_vehicles_title, allTotals.vehicleCount),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.home_all_vehicles_fuel), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(maskAmount(formatCurrency(allTotals.totalFuelCost, cur), hideAmounts), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            }
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(stringResource(R.string.home_all_vehicles_other), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(maskAmount(formatCurrency(allTotals.totalExpenseCost, cur), hideAmounts), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            }
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                Text(stringResource(R.string.home_all_vehicles_total), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(maskAmount(formatCurrency(allTotals.totalSpend, cur), hideAmounts), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                            }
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
                StatTile(LocalFuelWords.current.tabLabel, formatCurrency(fuelTotal, cur), tileBg, tileFg, Modifier.weight(1f)) {
                    if (onOpenFuelTab != null) onOpenFuelTab() else tab = 0
                }
                StatTile(stringResource(R.string.home_service_and_other), formatCurrency(otherTotal, cur), tileBg, tileFg, Modifier.weight(1f)) { tab = 1 }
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
        if (trends.isNotEmpty() || showChecklist) {
            item {
                InsightsToggle(
                    count = trends.size + (if (showChecklist) 1 else 0),
                    open = insightsOpen,
                    onToggle = { insightsOpen = !insightsOpen }
                )
            }
        }
        if (insightsOpen) {
            if (trends.isNotEmpty()) {
                item { FuelInsightsCard(insights = trends, currency = cur) }
            }
            if (showChecklist) {
                item { SetupChecklistCard(items = setup, onStep = onSetupStep, onDismiss = onDismissSetupCard) }
            }
        }

        // Segmented tabs
        item {
            SegmentedTabs(titles = tabTitles(), selectedIndex = tab, onSelect = { tab = it })
        }

        // The three blocks below are written in the order Spending, Fuel, Ownership; the tabs show Fuel, Spending, Ownership
        val statsBlock = when (tab) { 0 -> 1; 1 -> 0; else -> 2 }
        when (statsBlock) {
            0 -> {
                val months = stats.monthlyBreakdown.take(12).reversed()
                if (months.isNotEmpty()) item {
                    val yoy = remember(state.fuelLogs, state.expenseLogs, range) {
                        prepareYearOverYearComparison(state.fuelLogs.map { it.log }, state.expenseLogs, range)
                    }
                    MonthlyChart(months, cur, yoy)
                }
                item { CategoryCard(slices, periodTotal, range, cur, dateFormat) }
                if (stats.yearlyBreakdown.isNotEmpty()) {
                    item {
                        ExpandCard(stringResource(R.string.home_yearly_summary), pluralStringResource(R.plurals.home_years_of_spending, stats.yearlyBreakdown.size, stats.yearlyBreakdown.size)) {
                            stats.yearlyBreakdown.forEach { y ->
                                KeyValue(
                                    stringResource(R.string.home_yearly_line, y.year, LocalFuelWords.current.tabLabel.lowercase(), formatCurrency(y.fuelCost, cur), formatCurrency(y.otherCost, cur)),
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
                        StatTile(stringResource(if (DisplayUnits.fuelType.isElectric) R.string.home_avg_efficiency else R.string.home_avg_economy), if (stats.averageFuelEconomyKmPerL > 0) formatEconomy(stats.averageFuelEconomyKmPerL, 1) else "--", bg, fg, Modifier.weight(1f))
                        StatTile(stringResource(if (DisplayUnits.fuelType.isElectric) R.string.home_latest_charge else R.string.home_latest_tank), stats.latestFuelEconomyKmPerL?.let { formatEconomy(it, 1) } ?: "--", bg, fg, Modifier.weight(1f))
                        StatTile(stringResource(R.string.home_avg_price_unit, priceUnitSuffix), if (stats.avgPricePerLiter > 0) formatCurrencyDecimal(stats.avgPricePerLiter, cur) else "--", bg, fg, Modifier.weight(1f))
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
                            StatTile(stringResource(R.string.home_cost_per_km), costPerKm?.let { formatCurrencyDecimal(it, cur) } ?: "--", bg, fg, Modifier.weight(1f))
                            StatTile(
                                stringResource(R.string.home_avg_per_month),
                                if (monthly.isNotEmpty()) formatCurrency(monthly.map { it.cost }.average(), cur) else "--",
                                bg, fg, Modifier.weight(1f)
                            )
                        }
                    }
                    if (missingOdo > 0) {
                        item {
                            Text(
                                pluralStringResource(if (DisplayUnits.fuelType.isElectric) R.plurals.home_missing_odo_charges else R.plurals.home_missing_odo_fills, missingOdo, missingOdo),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                    if (monthly.size >= 2) item { MonthlyFuelChart(monthly, cur, rawFuel, maskAmounts = hideAmounts) }
                    if (prices.size >= 2) item { FuelPriceChart(prices, cur, dateFormat, maskAmounts = hideAmounts) }
                    if (state.vehicleFuelSummaries.size > 1) item { VehicleFuelComparison(state.vehicleFuelSummaries, cur, maskAmounts = hideAmounts) }
                }
                if (points.size >= 2) {
                    item { EconomyChart(points, dateFormat) }
                } else {
                    item {
                        Text(
                            stringResource(if (DisplayUnits.fuelType.isElectric) R.string.home_need_two_charges else R.string.home_need_two_fills),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                item {
                    val fuelCountLabel = pluralStringResource(if (DisplayUnits.fuelType.isElectric) R.plurals.fuel_chart_charges_count else R.plurals.fuel_chart_fills_count, state.fuelLogs.size, state.fuelLogs.size)
                    ExpandCard(stringResource(if (DisplayUnits.fuelType.isElectric) R.string.home_charging_totals else R.string.home_fuel_totals), "$fuelCountLabel • ${formatQuantity(stats.totalFuelLiters, 0)}") {
                        KeyValue(stringResource(if (DisplayUnits.fuelType.isElectric) R.string.home_total_charging_spent else R.string.home_total_fuel_spent), formatCurrency(stats.totalFuelCost, cur), bold = true)
                        KeyValue(stringResource(R.string.home_total_unit, DisplayUnits.fuelType.quantityUnit), formatQuantity(stats.totalFuelLiters, 1))
                        KeyValue(stringResource(if (DisplayUnits.fuelType.isElectric) R.string.home_energy_cost_per_km else R.string.home_fuel_cost_per_km), formatCurrencyDecimal(stats.fuelCostPerKm, cur))
                        Text(
                            stringResource(R.string.home_cost_per_km_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (state.fuelLogs.isNotEmpty()) {
                            KeyValue(stringResource(R.string.home_avg_per_entry, LocalFuelWords.current.fillName.lowercase()), formatCurrency(stats.totalFuelCost / state.fuelLogs.size, cur))
                        }
                        if (points.isNotEmpty()) {
                            KeyValue(stringResource(if (DisplayUnits.fuelType.isElectric) R.string.home_best_charge else R.string.home_best_tank), formatEconomy(points.maxOf { it.value }, 1))
                            KeyValue(stringResource(if (DisplayUnits.fuelType.isElectric) R.string.home_worst_charge else R.string.home_worst_tank), formatEconomy(points.minOf { it.value }, 1))
                        }
                        stats.latestPricePerLiter?.let { KeyValue(stringResource(R.string.home_latest_price_unit, priceUnitSuffix), formatCurrencyDecimal(it, cur)) }
                    }
                }
                val healthIssues = remember(state.fuelLogs, state.expenseLogs) {
                    com.carcoststats.app.domain.health.analyzeDataHealth(
                        state.fuelLogs.map { it.log }, state.expenseLogs, java.time.LocalDate.now()
                    )
                }
                if (healthIssues.isNotEmpty()) {
                    item {
                        ExpandCard(
                            stringResource(R.string.health_title),
                            stringResource(R.string.health_summary, healthIssues.sumOf { it.count })
                        ) {
                            healthIssues.forEach { issue ->
                                val text = stringResource(
                                    when (issue.kind) {
                                        com.carcoststats.app.domain.health.HealthIssueKind.BAD_DATE -> R.string.health_BAD_DATE
                                        com.carcoststats.app.domain.health.HealthIssueKind.FUTURE_DATE -> R.string.health_FUTURE_DATE
                                        com.carcoststats.app.domain.health.HealthIssueKind.FUEL_NO_ODOMETER -> R.string.health_FUEL_NO_ODOMETER
                                        com.carcoststats.app.domain.health.HealthIssueKind.ODOMETER_WENT_BACKWARDS -> R.string.health_ODOMETER_WENT_BACKWARDS
                                        com.carcoststats.app.domain.health.HealthIssueKind.ODOMETER_BIG_JUMP -> R.string.health_ODOMETER_BIG_JUMP
                                        com.carcoststats.app.domain.health.HealthIssueKind.FUEL_ZERO_AMOUNT -> R.string.health_FUEL_ZERO_AMOUNT
                                        com.carcoststats.app.domain.health.HealthIssueKind.DUPLICATE_FUEL -> R.string.health_DUPLICATE_FUEL
                                        com.carcoststats.app.domain.health.HealthIssueKind.DUPLICATE_EXPENSE -> R.string.health_DUPLICATE_EXPENSE
                                    },
                                    issue.count
                                )
                                Text(text, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    stringResource(R.string.health_examples, issue.examples.joinToString("; ")),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                if (state.fuelLogs.isNotEmpty()) {
                    item {
                        ExpandCard(stringResource(if (DisplayUnits.fuelType.isElectric) R.string.home_recent_charges else R.string.home_recent_fills), stringResource(R.string.home_last_n, minOf(5, state.fuelLogs.size))) {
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
                            stringResource(R.string.home_ex_showroom_price) to profile.exShowroomPrice,
                            stringResource(R.string.home_reg_and_tax) to profile.registrationAndTax,
                            stringResource(R.string.home_initial_insurance) to profile.initialInsurance,
                            stringResource(R.string.home_accessories) to profile.accessoriesCost
                        ).filter { it.second > 0 }
                        KeyValue(stringResource(R.string.home_purchase_cost_ref), formatCurrency(periodSummary.purchaseCost, cur), bold = true)
                        if (purchaseParts.size > 1 || (purchaseParts.size == 1 && purchaseParts[0].second != periodSummary.purchaseCost)) {
                            purchaseParts.forEach { (label, amount) -> KeyValue("   $label", formatCurrency(amount, cur)) }
                        }
                        KeyValue(VehicleCostStandard.RUNNING_COST, formatCurrency(periodSummary.runningCost, cur), bold = true)
                        KeyValue(stringResource(R.string.home_depreciation), formatCurrency(periodSummary.depreciation, cur))
                        if (periodSummary.loanInterest > 0) KeyValue(stringResource(R.string.home_loan_interest), formatCurrency(periodSummary.loanInterest, cur))
                        if (periodSummary.insuranceCost > 0) KeyValue(stringResource(R.string.home_insurance), formatCurrency(periodSummary.insuranceCost, cur))
                        if (periodSummary.roadTaxAndOtherCost > 0) KeyValue(stringResource(R.string.home_road_tax_other), formatCurrency(periodSummary.roadTaxAndOtherCost, cur))
                        if (periodSummary.accessoriesCost > 0) KeyValue(stringResource(R.string.home_accessories), formatCurrency(periodSummary.accessoriesCost, cur))
                        if (periodSummary.otherOwnershipExpenses > 0) KeyValue(stringResource(R.string.home_fines_other_own), formatCurrency(periodSummary.otherOwnershipExpenses, cur))
                        if (periodSummary.recoveryIncome > 0) KeyValue(stringResource(R.string.home_recoveries_offset), "-${formatCurrency(periodSummary.recoveryIncome, cur)}")
                        HorizontalDivider()
                        KeyValue(VehicleCostStandard.NET_OWNERSHIP_COST, formatCurrency(periodSummary.netOwnershipCost, cur), bold = true)
                        KeyValue(VehicleCostStandard.TCO, formatCurrency(periodSummary.tco, cur), bold = true)
                        if (stats.totalInsuranceBenefit > 0) {
                            HorizontalDivider()
                            KeyValue(stringResource(R.string.home_insurance_benefit), formatCurrency(stats.totalInsuranceBenefit, cur), bold = true)
                            KeyValue(stringResource(R.string.home_total_bills_incl_insurer), formatCurrency(periodSummary.tco + stats.totalInsuranceBenefit, cur))
                        }
                    }
                }
                item {
                    ExpandCard(stringResource(R.string.home_per_km_breakdown), "${VehicleCostStandard.RUNNING_COST_PER_KM}: ${formatPerKm(periodSummary.runningCostPerKm, cur)}", startExpanded = true) {
                        val rKm = periodSummary.runningCostPerKm ?: 0.0
                        val nKm = periodSummary.netOwnershipCostPerKm ?: 0.0
                        val tKm = periodSummary.tcoPerKm ?: 0.0
                        val maxV = maxOf(rKm, nKm, tKm, 0.0001)
                        CostBar(VehicleCostStandard.RUNNING_COST_PER_KM, rKm, maxV, TealSecondary, cur)
                        CostBar(VehicleCostStandard.NET_OWNERSHIP_COST_PER_KM, nKm, maxV, MaterialTheme.colorScheme.secondary, cur)
                        CostBar(VehicleCostStandard.TCO_PER_KM, tKm, maxV, MaterialTheme.colorScheme.primary, cur)
                        KeyValue(stringResource(R.string.home_distance_range, range.label), if (periodSummary.distanceKm > 0) formatKm(periodSummary.distanceKm) else stringResource(R.string.home_na))
                    }
                }
                if (profile.loanPrincipal > 0) {
                    item {
                        val total = profile.emiMonthsTotal.coerceAtLeast(1)
                        val frac = (profile.effectiveEmisPaid.toFloat() / total).coerceIn(0f, 1f)
                        ExpandCard(stringResource(R.string.home_loan_emi), stringResource(R.string.home_loan_emi_summary, profile.effectiveEmisPaid, profile.emiMonthsTotal, formatCurrency(stats.remainingLoanBalance, cur)), startExpanded = true) {
                            LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth().height(8.dp))
                            KeyValue(stringResource(R.string.home_remaining_loan_balance), formatCurrency(stats.remainingLoanBalance, cur), bold = true)
                            KeyValue(stringResource(R.string.home_monthly_emi), formatCurrency(profile.effectiveMonthlyEmi, cur))
                            KeyValue(stringResource(R.string.home_emis_paid_so_far), formatCurrency(profile.effectiveMonthlyEmi * profile.effectiveEmisPaid, cur))
                            KeyValue(stringResource(R.string.home_interest_paid_so_far), formatCurrency(stats.totalEmiInterestCost, cur))
                        }
                    }
                }
                item {
                    val effectiveResale = stats.estimatedResaleValue
                    if (effectiveResale > 0) {
                        val cash = effectiveResale - stats.remainingLoanBalance
                        val suffix = if (profile.estimatedResaleValue > 0) "" else stringResource(R.string.home_model_estimate_suffix)
                        ExpandCard(stringResource(R.string.home_if_sold_today), stringResource(R.string.home_cash_after_loan, formatCurrency(cash, cur))) {
                            KeyValue(stringResource(R.string.home_est_resale_val, suffix), formatCurrency(effectiveResale, cur))
                            if (stats.remainingLoanBalance > 0) KeyValue(stringResource(R.string.home_loan_to_close), formatCurrency(stats.remainingLoanBalance, cur))
                            KeyValue(stringResource(R.string.home_cash_in_hand), formatCurrency(cash, cur), bold = true)
                            KeyValue(stringResource(R.string.home_depreciation_so_far), formatCurrency(stats.estimatedDepreciation, cur))
                            KeyValue(VehicleCostStandard.NET_OWNERSHIP_COST, formatCurrency(stats.netOwnershipCost, cur), bold = true)
                        }
                    } else {
                        Text(
                            stringResource(R.string.home_add_resale_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (profile.insuranceNextDueDate.isNotBlank()) {
                    item {
                        val days = runCatching { ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(profile.insuranceNextDueDate)) }.getOrNull()
                        val summary = when {
                            days == null -> stringResource(R.string.home_ins_due, formatDate(profile.insuranceNextDueDate, dateFormat))
                            days < 0 -> pluralStringResource(R.plurals.home_ins_expired_days, (-days).toInt(), (-days).toInt())
                            else -> pluralStringResource(R.plurals.home_ins_renews_in_days, days.toInt(), days.toInt())
                        }
                        ExpandCard(stringResource(R.string.home_insurance), summary) {
                            KeyValue(stringResource(R.string.home_provider), profile.insuranceProvider.ifBlank { "--" })
                            KeyValue(stringResource(R.string.home_term), profile.insuranceTermLabel)
                            KeyValue(stringResource(R.string.home_next_due), formatDate(profile.insuranceNextDueDate, dateFormat), bold = true)
                            if (profile.insurancePremium > 0) KeyValue(stringResource(R.string.home_premium), formatCurrency(profile.insurancePremium, cur))
                        }
                    }
                }
            }
        }
    }
}

// ---------- data helpers ----------

