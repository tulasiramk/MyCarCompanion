package com.carcoststats.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.carcoststats.app.ui.theme.FlatCard
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.carcoststats.app.data.AppThemeMode
import com.carcoststats.app.data.CarProfile
import com.carcoststats.app.data.DateFormatOption
import com.carcoststats.app.data.InsuranceTermUnit
import java.time.LocalDate

private val CURRENCY_OPTIONS = listOf("₹", "$", "€", "£", "¥", "A$", "C$", "AED", "S$")

@Composable
fun VehicleScreen(
    vehicles: List<CarProfile>,
    activeVehicleId: Long,
    profile: CarProfile,
    themeMode: AppThemeMode,
    dateFormat: DateFormatOption,
    includeEmiInterest: Boolean,
    onSetIncludeEmiInterest: (Boolean) -> Unit,
    autoBackupEnabled: Boolean,
    autoBackupUri: String?,
    backupStatus: String?,
    lastBackupMs: Long,
    lastBackupError: String?,
    appLockEnabled: Boolean,
    onSetAppLockEnabled: (Boolean) -> Unit,
    onExportPdf: ((Uri?) -> Unit) -> Unit,
    onSwitchVehicle: (Long) -> Unit,
    onAddVehicle: (String) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetDateFormat: (DateFormatOption) -> Unit,
    onSetAutoBackupEnabled: (Boolean) -> Unit,
    onRegisterAutoBackupUri: (Uri) -> Unit,
    onSaveProfile: (CarProfile) -> Unit,
    onExportBackupUri: (Uri) -> Unit,
    onRestoreBackupUri: (Uri) -> Unit,
    onImportCsvUri: (Uri) -> Unit,
    onClearAllLogs: () -> Unit,
    onGetCsvExport: () -> String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showAddVehicleDialog by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> uri?.let(onExportBackupUri) }

    val selectAutoBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> uri?.let(onRegisterAutoBackupUri) }

    val openBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(onRestoreBackupUri) }

    val openCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(onImportCsvUri) }

    // Collapsible folder states (all closed by default)
    var expandVehicleFolder by remember { mutableStateOf(false) }
    var expandPurchaseFolder by remember { mutableStateOf(false) }
    var expandEmiFolder by remember { mutableStateOf(false) }
    var expandInsuranceFolder by remember { mutableStateOf(false) }
    var expandAppearanceFolder by remember { mutableStateOf(false) }
    var expandBackupFolder by remember { mutableStateOf(false) }

    // Vehicle Details state
    var name by remember(profile) { mutableStateOf(profile.name) }
    var regNo by remember(profile) { mutableStateOf(profile.registrationNumber) }
    var purchaseDate by remember(profile) { mutableStateOf(profile.purchaseDate) }
    var currency by remember(profile) { mutableStateOf(profile.currencySymbol) }
    var initialOdo by remember(profile) { mutableStateOf(profile.initialOdometerKm.toString()) }

    // Purchase Cost state
    var exShowroom by remember(profile) { mutableStateOf(if (profile.exShowroomPrice > 0) profile.exShowroomPrice.toLong().toString() else "") }
    var regTax by remember(profile) { mutableStateOf(if (profile.registrationAndTax > 0) profile.registrationAndTax.toLong().toString() else "") }
    var insurance by remember(profile) { mutableStateOf(if (profile.initialInsurance > 0) profile.initialInsurance.toLong().toString() else "") }
    var accessories by remember(profile) { mutableStateOf(if (profile.accessoriesCost > 0) profile.accessoriesCost.toLong().toString() else "") }

    // Reworked Loan & EMI state
    var downPayment by remember(profile) { mutableStateOf(if (profile.downPayment > 0) profile.downPayment.toLong().toString() else "") }
    var loanPrincipal by remember(profile) { mutableStateOf(if (profile.loanPrincipal > 0) profile.loanPrincipal.toLong().toString() else "") }
    var interestRate by remember(profile) { mutableStateOf(if (profile.annualInterestRate > 0) profile.annualInterestRate.toString() else "") }
    var monthlyEmi by remember(profile) { mutableStateOf(if (profile.monthlyEmi > 0) profile.monthlyEmi.toLong().toString() else "") }
    var emiMonthsTotal by remember(profile) { mutableStateOf(if (profile.emiMonthsTotal > 0) profile.emiMonthsTotal.toString() else "") }
    var emiMonthsPaid by remember(profile) { mutableStateOf(if (profile.emiMonthsPaid > 0) profile.emiMonthsPaid.toString() else "") }
    var resaleValue by remember(profile) { mutableStateOf(if (profile.estimatedResaleValue > 0) profile.estimatedResaleValue.toLong().toString() else "") }

    // Flexible Insurance Renewal state (Months / Years)
    var insProvider by remember(profile) { mutableStateOf(profile.insuranceProvider) }
    var insTermValue by remember(profile) { mutableStateOf(profile.insuranceTermValue.toString()) }
    var insTermUnit by remember(profile) { mutableStateOf(profile.insuranceTermUnit) }
    var insLastDate by remember(profile) { mutableStateOf(profile.insuranceLastDate) }
    var insNextDate by remember(profile) { mutableStateOf(profile.insuranceNextDueDate) }
    var insPremium by remember(profile) { mutableStateOf(if (profile.insurancePremium > 0) profile.insurancePremium.toLong().toString() else "") }

    var savedBanner by remember { mutableStateOf(false) }

    fun recomputeNextInsDue(last: String, termValStr: String, unit: InsuranceTermUnit) {
        val termVal = termValStr.toLongOrNull() ?: return
        if (termVal <= 0 || last.length != 10) return
        runCatching {
            val d = LocalDate.parse(last)
            insNextDate = if (unit == InsuranceTermUnit.YEARS) d.plusYears(termVal).toString()
            else d.plusMonths(termVal).toString()
        }
    }

    fun buildCurrentProfile(): CarProfile = CarProfile(
        id = activeVehicleId,
        name = name.ifBlank { "My Car" },
        registrationNumber = regNo.trim(),
        purchaseDate = purchaseDate.trim(),
        exShowroomPrice = exShowroom.toDoubleOrNull() ?: 0.0,
        registrationAndTax = regTax.toDoubleOrNull() ?: 0.0,
        initialInsurance = insurance.toDoubleOrNull() ?: 0.0,
        accessoriesCost = accessories.toDoubleOrNull() ?: 0.0,
        initialOdometerKm = initialOdo.toIntOrNull() ?: 0,
        currencySymbol = currency.ifBlank { "₹" },
        downPayment = downPayment.toDoubleOrNull() ?: 0.0,
        loanPrincipal = loanPrincipal.toDoubleOrNull() ?: 0.0,
        annualInterestRate = interestRate.toDoubleOrNull() ?: 0.0,
        monthlyEmi = monthlyEmi.toDoubleOrNull() ?: 0.0,
        emiMonthsTotal = emiMonthsTotal.toIntOrNull() ?: 0,
        emiMonthsPaid = emiMonthsPaid.toIntOrNull() ?: 0,
        estimatedResaleValue = resaleValue.toDoubleOrNull() ?: 0.0,
        insuranceProvider = insProvider.trim(),
        insuranceTermValue = (insTermValue.toIntOrNull() ?: 1).coerceAtLeast(1),
        insuranceTermUnit = insTermUnit,
        insuranceLastDate = insLastDate.trim(),
        insuranceNextDueDate = insNextDate.trim(),
        insurancePremium = insPremium.toDoubleOrNull() ?: 0.0
    )

    val liveProfile = buildCurrentProfile()
    val cur = liveProfile.currencySymbol

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Multi-Vehicle Switcher
        item {
            FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Active Vehicle", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { showAddVehicleDialog = true }) { Text("+ Add Vehicle") }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        vehicles.forEach { v ->
                            FilterChip(
                                selected = v.id == activeVehicleId,
                                onClick = { onSwitchVehicle(v.id) },
                                label = { Text(v.name) }
                            )
                        }
                    }
                }
            }
        }

        // Folder 1: Vehicle Details + Multiple Currency Options
        item {
            FolderCard(
                title = "Vehicle Details",
                subtitle = "${liveProfile.name} • $cur • Odo: ${formatKm(liveProfile.initialOdometerKm)}",
                expanded = expandVehicleFolder,
                onToggle = { expandVehicleFolder = !expandVehicleFolder }
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; savedBanner = false },
                    label = { Text("Car Name / Model") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = regNo,
                    onValueChange = { regNo = it; savedBanner = false },
                    label = { Text("Registration No.") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DatePickerField(
                        value = purchaseDate,
                        onValueChange = { purchaseDate = it; savedBanner = false },
                        label = "Purchase Date",
                        dateFormat = dateFormat,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = initialOdo,
                        onValueChange = { initialOdo = it; savedBanner = false },
                        label = { Text("Initial Odo (km)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Currency", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CURRENCY_OPTIONS.forEach { sym ->
                        FilterChip(
                            selected = currency == sym,
                            onClick = { currency = sym; savedBanner = false },
                            label = { Text(sym) }
                        )
                    }
                }
                Button(
                    onClick = { onSaveProfile(buildCurrentProfile()); savedBanner = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Save Vehicle Details") }
            }
        }

        // Folder 2: Purchase Cost
        item {
            FolderCard(
                title = "Purchase Cost",
                subtitle = "On-Road: ${formatCurrency(liveProfile.totalPurchaseCost, cur)}",
                expanded = expandPurchaseFolder,
                onToggle = { expandPurchaseFolder = !expandPurchaseFolder }
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = exShowroom,
                        onValueChange = { exShowroom = it; savedBanner = false },
                        label = { Text("Ex-Showroom") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = regTax,
                        onValueChange = { regTax = it; savedBanner = false },
                        label = { Text("Reg & Tax") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = insurance,
                        onValueChange = { insurance = it; savedBanner = false },
                        label = { Text("Initial Insurance") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = accessories,
                        onValueChange = { accessories = it; savedBanner = false },
                        label = { Text("Accessories") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = resaleValue,
                    onValueChange = { resaleValue = it; savedBanner = false },
                    label = { Text("Estimated Resale Value (for Depreciation)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Total On-Road Purchase: ${formatCurrency(liveProfile.totalPurchaseCost, cur)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Button(
                    onClick = { onSaveProfile(buildCurrentProfile()); savedBanner = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Save Purchase Cost") }
            }
        }

        // Folder 3: Loan & EMI
        item {
            val interestPaid = liveProfile.calculateEmiInterestPaid()
            val remBalance = liveProfile.calculateRemainingLoanBalance()
            FolderCard(
                title = "Loan & EMI",
                subtitle = "Interest Paid: ${formatCurrency(interestPaid, cur)} (added to Expenses)",
                expanded = expandEmiFolder,
                onToggle = { expandEmiFolder = !expandEmiFolder }
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = downPayment,
                        onValueChange = { v ->
                            downPayment = v
                            val dp = v.toDoubleOrNull() ?: 0.0
                            if (liveProfile.totalPurchaseCost > dp && loanPrincipal.isBlank()) {
                                loanPrincipal = (liveProfile.totalPurchaseCost - dp).toLong().toString()
                            }
                            savedBanner = false
                        },
                        label = { Text("Down Payment") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = loanPrincipal,
                        onValueChange = { loanPrincipal = it; savedBanner = false },
                        label = { Text("Loan Principal") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = interestRate,
                        onValueChange = { interestRate = it; savedBanner = false },
                        label = { Text("Rate (% p.a.)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = emiMonthsTotal,
                        onValueChange = { emiMonthsTotal = it; savedBanner = false },
                        label = { Text("Tenure (Mo)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = emiMonthsPaid,
                        onValueChange = { emiMonthsPaid = it; savedBanner = false },
                        label = { Text("EMIs Paid") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = monthlyEmi,
                    onValueChange = { monthlyEmi = it; savedBanner = false },
                    label = { Text("Monthly EMI (leave blank to auto-calc)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Effective EMI: ${formatCurrency(liveProfile.effectiveMonthlyEmi, cur)} / month",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "EMI Interest Paid (${liveProfile.emiMonthsPaid} EMIs): ${formatCurrency(interestPaid, cur)} • Added to Total Expense",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "Remaining Loan Principal: ${formatCurrency(remBalance, cur)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Include EMI interest in running cost", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(checked = includeEmiInterest, onCheckedChange = onSetIncludeEmiInterest)
                }
                Button(
                    onClick = { onSaveProfile(buildCurrentProfile()); savedBanner = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Save Loan & EMI") }
            }
        }

        // Folder 4: Insurance Renewal (Flexible Months / Years + Auto Due Date)
        item {
            FolderCard(
                title = "Insurance Renewal",
                subtitle = "${liveProfile.insuranceTermLabel} • Due: ${formatDate(insNextDate, dateFormat)}",
                expanded = expandInsuranceFolder,
                onToggle = { expandInsuranceFolder = !expandInsuranceFolder }
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = insTermValue,
                        onValueChange = { v ->
                            insTermValue = v
                            recomputeNextInsDue(insLastDate, v, insTermUnit)
                            savedBanner = false
                        },
                        label = { Text("Term") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.width(90.dp)
                    )
                    InsuranceTermUnit.entries.forEach { u ->
                        FilterChip(
                            selected = insTermUnit == u,
                            onClick = {
                                insTermUnit = u
                                recomputeNextInsDue(insLastDate, insTermValue, u)
                                savedBanner = false
                            },
                            label = { Text(u.label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = insProvider,
                        onValueChange = { insProvider = it; savedBanner = false },
                        label = { Text("Insurer") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = insPremium,
                        onValueChange = { insPremium = it; savedBanner = false },
                        label = { Text("Premium") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DatePickerField(
                        value = insLastDate,
                        onValueChange = { v ->
                            insLastDate = v
                            recomputeNextInsDue(v, insTermValue, insTermUnit)
                            savedBanner = false
                        },
                        label = "Last Date",
                        dateFormat = dateFormat,
                        modifier = Modifier.weight(1f)
                    )
                    DatePickerField(
                        value = insNextDate,
                        onValueChange = { insNextDate = it; savedBanner = false },
                        label = "Next Due",
                        dateFormat = dateFormat,
                        modifier = Modifier.weight(1f)
                    )
                }
                Button(
                    onClick = { onSaveProfile(buildCurrentProfile()); savedBanner = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Save Insurance") }
            }
        }

        // Folder 5: App Appearance & Date Format
        item {
            FolderCard(
                title = "App Appearance & Date Format",
                subtitle = "${themeMode.label} Theme • ${dateFormat.label}",
                expanded = expandAppearanceFolder,
                onToggle = { expandAppearanceFolder = !expandAppearanceFolder }
            ) {
                Text("App Theme", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
                Text("Date Format", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DateFormatOption.entries.forEach { opt ->
                        FilterChip(
                            selected = dateFormat == opt,
                            onClick = { onSetDateFormat(opt) },
                            label = { Text(opt.label) }
                        )
                    }
                }
            }
        }

        if (savedBanner) {
            item {
                Text("Saved!", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
            }
        }

        // Folder 6: Auto-Backup, CSV Import & Data
        item {
            FolderCard(
                title = "Auto-Backup, CSV Import & Data",
                subtitle = if (autoBackupEnabled && autoBackupUri != null) "Auto-backup ON" else "Android OS Backup + JSON/CSV",
                expanded = expandBackupFolder,
                onToggle = { expandBackupFolder = !expandBackupFolder }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-backup on every change", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (autoBackupUri != null) "Linked to backup file" else "Pick a file to enable auto-overwrite",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoBackupEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && autoBackupUri == null) {
                                selectAutoBackupLauncher.launch("my_car_companion_autobackup.zip")
                            } else {
                                onSetAutoBackupEnabled(enabled)
                            }
                        }
                    )
                }
                OutlinedButton(
                    onClick = { selectAutoBackupLauncher.launch("my_car_companion_autobackup.zip") },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (autoBackupUri == null) "Choose Backup File (pick Google Drive)" else "Change Backup File") }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { createBackupLauncher.launch("my_car_companion_backup.zip") },
                        modifier = Modifier.weight(1f)
                    ) { Text("Save Backup") }
                    OutlinedButton(
                        onClick = { openBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Restore Backup") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { openCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "*/*")) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Import CSV") }
                    OutlinedButton(
                        onClick = {
                            val csv = onGetCsvExport()
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(Intent.EXTRA_SUBJECT, "${profile.name} Cost Stats CSV")
                                putExtra(Intent.EXTRA_TEXT, csv)
                            }
                            context.startActivity(Intent.createChooser(intent, "Export Car Cost CSV"))
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Export CSV") }
                }
                Text(
                    "Tip: in the file picker choose Drive > My Drive. Every change is then uploaded in the background (waits for internet if offline). Backups include all vehicles and receipts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (autoBackupEnabled && autoBackupUri != null) {
                    val lastText = if (lastBackupMs > 0L) {
                        "Last auto-backup: " + java.text.DateFormat.getDateTimeInstance().format(java.util.Date(lastBackupMs))
                    } else "No auto-backup completed yet."
                    Text(lastText, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    lastBackupError?.let {
                        Text(
                            "Last attempt failed: $it (will retry automatically)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                backupStatus?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                OutlinedButton(
                    onClick = {
                        onExportPdf { uri ->
                            if (uri == null) {
                                android.widget.Toast.makeText(context, "Could not create the PDF", android.widget.Toast.LENGTH_SHORT).show()
                            } else {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(send, "Share cost report"))
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Export PDF Report") }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("App lock", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Ask for fingerprint / screen lock when opening the app",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = appLockEnabled, onCheckedChange = onSetAppLockEnabled)
                }
                OutlinedButton(onClick = { showClearConfirm = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Clear All Logs")
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear all logs?") },
            text = {
                Text(
                    "This permanently deletes this vehicle's fuel, expense and reminder entries. " +
                        "Service history is kept, and trips stay but lose their linked entries. Consider making a backup first."
                )
            },
            confirmButton = {
                TextButton(onClick = { showClearConfirm = false; onClearAllLogs() }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") } }
        )
    }

    if (showAddVehicleDialog) {
        var newName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddVehicleDialog = false },
            title = { Text("Add New Vehicle") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Vehicle Name (e.g. Creta SX)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onAddVehicle(newName.trim())
                    showAddVehicleDialog = false
                }) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddVehicleDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun FolderCard(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle() },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand"
                )
            }
            if (expanded) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                content()
            }
        }
    }
}
