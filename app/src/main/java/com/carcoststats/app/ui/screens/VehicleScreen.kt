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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.carcoststats.app.data.CarProfile
import com.carcoststats.app.data.InsuranceCycle
import java.time.LocalDate

@Composable
fun VehicleScreen(
    vehicles: List<CarProfile>,
    activeVehicleId: Long,
    profile: CarProfile,
    backupStatus: String?,
    onSwitchVehicle: (Long) -> Unit,
    onAddVehicle: (String) -> Unit,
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

    val createBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let(onExportBackupUri) }

    val openBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(onRestoreBackupUri) }

    val openCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(onImportCsvUri) }

    // Collapsible folder states
    var expandVehicleFolder by remember { mutableStateOf(true) }
    var expandPurchaseFolder by remember { mutableStateOf(false) }
    var expandEmiFolder by remember { mutableStateOf(false) }
    var expandInsuranceFolder by remember { mutableStateOf(false) }
    var expandBackupFolder by remember { mutableStateOf(true) }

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

    // Insurance Renewal state
    var insProvider by remember(profile) { mutableStateOf(profile.insuranceProvider) }
    var insCycle by remember(profile) { mutableStateOf(profile.insuranceCycle) }
    var insLastDate by remember(profile) { mutableStateOf(profile.insuranceLastDate) }
    var insNextDate by remember(profile) { mutableStateOf(profile.insuranceNextDueDate) }
    var insPremium by remember(profile) { mutableStateOf(if (profile.insurancePremium > 0) profile.insurancePremium.toLong().toString() else "") }

    var savedBanner by remember { mutableStateOf(false) }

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
        insuranceCycle = insCycle,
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
            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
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

        // Folder 1: Vehicle Details
        item {
            FolderCard(
                title = "Vehicle Details",
                subtitle = "${liveProfile.name} • Odo: ${formatKm(liveProfile.initialOdometerKm)}",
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = regNo,
                        onValueChange = { regNo = it; savedBanner = false },
                        label = { Text("Registration No.") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = currency,
                        onValueChange = { currency = it.ifBlank { "₹" }; savedBanner = false },
                        label = { Text("Currency") },
                        singleLine = true,
                        modifier = Modifier.width(96.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = purchaseDate,
                        onValueChange = { purchaseDate = it; savedBanner = false },
                        label = { Text("Purchase Date") },
                        singleLine = true,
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

        // Folder 3: Reworked Loan & EMI Panel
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
                Button(
                    onClick = { onSaveProfile(buildCurrentProfile()); savedBanner = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Save Loan & EMI") }
            }
        }

        // Folder 4: Insurance Renewal
        item {
            FolderCard(
                title = "Insurance Renewal",
                subtitle = "${insCycle.label} • Due: ${insNextDate.ifBlank { "Not set" }}",
                expanded = expandInsuranceFolder,
                onToggle = { expandInsuranceFolder = !expandInsuranceFolder }
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InsuranceCycle.entries.forEach { c ->
                        FilterChip(
                            selected = insCycle == c,
                            onClick = {
                                insCycle = c
                                runCatching {
                                    if (insLastDate.isNotBlank()) {
                                        insNextDate = LocalDate.parse(insLastDate).plusMonths(c.months).toString()
                                    }
                                }
                                savedBanner = false
                            },
                            label = { Text(c.label) }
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
                    OutlinedTextField(
                        value = insLastDate,
                        onValueChange = { v ->
                            insLastDate = v
                            runCatching {
                                if (v.length == 10) insNextDate = LocalDate.parse(v).plusMonths(insCycle.months).toString()
                            }
                            savedBanner = false
                        },
                        label = { Text("Last Renewal") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = insNextDate,
                        onValueChange = { insNextDate = it; savedBanner = false },
                        label = { Text("Next Due Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Button(
                    onClick = { onSaveProfile(buildCurrentProfile()); savedBanner = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Save Insurance") }
            }
        }

        if (savedBanner) {
            item {
                Text("Saved!", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
            }
        }

        // Folder 5: Backup, CSV Import & Data
        item {
            FolderCard(
                title = "Backup, CSV Import & Data",
                subtitle = "Android OS Backup + JSON & CSV Import/Export",
                expanded = expandBackupFolder,
                onToggle = { expandBackupFolder = !expandBackupFolder }
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { createBackupLauncher.launch("my_car_companion_backup.json") },
                        modifier = Modifier.weight(1f)
                    ) { Text("Save Backup") }
                    OutlinedButton(
                        onClick = { openBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Restore JSON") }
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
                backupStatus?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                OutlinedButton(onClick = onClearAllLogs, modifier = Modifier.fillMaxWidth()) {
                    Text("Clear All Logs")
                }
            }
        }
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
    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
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
