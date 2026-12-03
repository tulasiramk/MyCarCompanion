package com.carcoststats.app.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import com.carcoststats.app.data.monthlyInsuranceValue
import com.carcoststats.app.data.DateFormatOption
import com.carcoststats.app.data.DateRange
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.carcoststats.app.data.InsuranceTermUnit
import com.carcoststats.app.data.ValuationBasis
import java.time.LocalDate

private val CURRENCY_OPTIONS = listOf("₹", "$", "€", "£", "¥", "A$", "C$", "AED", "S$")

@Composable
fun VehicleScreen(
    activeVehicleId: Long,
    profile: CarProfile,
    dateFormat: DateFormatOption,
    onAddVehicle: (String) -> Unit,
    onSaveProfile: (CarProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showAddVehicleDialog by remember { mutableStateOf(false) }
    // Collapsible folder states (all closed by default)
    var expandVehicleFolder by remember { mutableStateOf(false) }
    var expandPurchaseFolder by remember { mutableStateOf(false) }
    var expandEmiFolder by remember { mutableStateOf(false) }
    var expandInsuranceFolder by remember { mutableStateOf(false) }

    // Vehicle Details state
    var name by remember(profile) { mutableStateOf(profile.name) }
    var regNo by remember(profile) { mutableStateOf(profile.registrationNumber) }
    var purchaseDate by remember(profile) { mutableStateOf(profile.purchaseDate) }
    var mfgYear by remember(profile) { mutableStateOf(if (profile.manufacturingYear > 0) profile.manufacturingYear.toString() else "") }
    var mfgMonth by remember(profile) { mutableStateOf(if (profile.manufacturingMonth > 0) profile.manufacturingMonth.toString() else "") }
    var regDate by remember(profile) { mutableStateOf(profile.registrationDate) }
    var isUsedPurchase by remember(profile) { mutableStateOf(profile.isUsedPurchase) }
    var previousOwners by remember(profile) { mutableStateOf(if (profile.previousOwnersCount > 0) profile.previousOwnersCount.toString() else "") }
    var origPurchaseDate by remember(profile) { mutableStateOf(profile.originalPurchaseDate) }
    var origPurchasePrice by remember(profile) { mutableStateOf(if (profile.originalPurchasePrice > 0) profile.originalPurchasePrice.toLong().toString() else "") }
    var valuationBasis by remember(profile) { mutableStateOf(profile.valuationBasis) }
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
    var fuelType by remember(profile) { mutableStateOf(profile.fuelType) }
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
        insurancePremium = insPremium.toDoubleOrNull() ?: 0.0,
        isArchived = profile.isArchived,
        fuelType = fuelType,
        manufacturingYear = mfgYear.toIntOrNull()?.coerceIn(1950, 2100) ?: 0,
        manufacturingMonth = mfgMonth.toIntOrNull()?.coerceIn(1, 12) ?: 0,
        registrationDate = regDate.trim(),
        isUsedPurchase = isUsedPurchase,
        previousOwnersCount = if (isUsedPurchase) (previousOwners.toIntOrNull() ?: 0).coerceAtLeast(0) else 0,
        originalPurchaseDate = if (isUsedPurchase) origPurchaseDate.trim() else "",
        originalPurchasePrice = if (isUsedPurchase) (origPurchasePrice.toDoubleOrNull() ?: 0.0) else 0.0,
        valuationBasis = valuationBasis
    )

    val liveProfile = buildCurrentProfile()
    val cur = liveProfile.currencySymbol

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // At a glance: the key facts, so the folders below only need opening to edit
        item {
            FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        liveProfile.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    val facts = buildList {
                        if (liveProfile.registrationNumber.isNotBlank()) add("Registration" to liveProfile.registrationNumber)
                        if (liveProfile.purchaseDate.isNotBlank()) add("Purchased" to formatDate(liveProfile.purchaseDate, dateFormat))
                        if (liveProfile.totalPurchaseCost > 0) add("On-road cost" to formatCurrency(liveProfile.totalPurchaseCost, cur))
                        val insPerMonth = monthlyInsuranceValue(liveProfile)
                        if (insPerMonth > 0) {
                            add("Insurance / month" to formatCurrencyDecimal(insPerMonth, cur))
                        }
                        if (liveProfile.insuranceNextDueDate.isNotBlank()) {
                            add("Insurance due" to formatDate(liveProfile.insuranceNextDueDate, dateFormat))
                        }
                        if (liveProfile.loanPrincipal > 0 && liveProfile.emiMonthsTotal > 0) {
                            add("Loan" to "${liveProfile.emiMonthsPaid} of ${liveProfile.emiMonthsTotal} EMIs paid")
                        }
                    }
                    facts.forEach { (label, value) ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Text(
                        "Open a folder below to edit. App settings and backup live under the gear icon.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Add Vehicle action (vehicle switching lives in the top bar)
        item {
            OutlinedButton(
                onClick = { showAddVehicleDialog = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("+ Add Vehicle")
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
                Text("Fuel type", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    com.carcoststats.app.data.FuelType.entries.forEach { type ->
                        FilterChip(
                            selected = fuelType == type,
                            onClick = { fuelType = type; savedBanner = false },
                            label = { Text(type.label) }
                        )
                    }
                }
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
                Text("Ownership status", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isUsedPurchase,
                        onClick = { isUsedPurchase = false; savedBanner = false },
                        label = { Text("Purchased new") }
                    )
                    FilterChip(
                        selected = isUsedPurchase,
                        onClick = { isUsedPurchase = true; savedBanner = false },
                        label = { Text("Purchased used") }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = mfgYear,
                        onValueChange = { mfgYear = it.filter(Char::isDigit).take(4); savedBanner = false },
                        label = { Text("Mfg year") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = mfgMonth,
                        onValueChange = { mfgMonth = it.filter(Char::isDigit).take(2); savedBanner = false },
                        label = { Text("Mfg month (1-12)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                DatePickerField(
                    value = regDate,
                    onValueChange = { regDate = it; savedBanner = false },
                    label = "Registration date (optional)",
                    dateFormat = dateFormat,
                    modifier = Modifier.fillMaxWidth()
                )
                if (isUsedPurchase) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = previousOwners,
                            onValueChange = { previousOwners = it.filter(Char::isDigit); savedBanner = false },
                            label = { Text("Previous owners") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = origPurchasePrice,
                            onValueChange = { origPurchasePrice = it; savedBanner = false },
                            label = { Text("Orig. price ($currency)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    DatePickerField(
                        value = origPurchaseDate,
                        onValueChange = { origPurchaseDate = it; savedBanner = false },
                        label = "Original purchase date (if known)",
                        dateFormat = dateFormat,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Depreciation basis", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ValuationBasis.entries.forEach { basis ->
                            FilterChip(
                                selected = valuationBasis == basis,
                                onClick = { valuationBasis = basis; savedBanner = false },
                                label = { Text(basis.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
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
                    onClick = {
                        onSaveProfile(buildCurrentProfile())
                        savedBanner = true
                        Toast.makeText(context, "Vehicle details saved", Toast.LENGTH_SHORT).show()
                    },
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
                    fontWeight = FontWeight.SemiBold
                )
                Button(
                    onClick = {
                        onSaveProfile(buildCurrentProfile())
                        savedBanner = true
                        Toast.makeText(context, "Purchase cost saved", Toast.LENGTH_SHORT).show()
                    },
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
                subtitle = "Remaining: ${formatCurrency(remBalance, cur)} \u2022 Interest paid: ${formatCurrency(interestPaid, cur)}",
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
                            "EMI Interest Paid (${liveProfile.emiMonthsPaid} EMIs): ${formatCurrency(interestPaid, cur)} • Counted in total ownership cost only",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "Remaining Loan Balance: ${formatCurrency(remBalance, cur)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Button(
                    onClick = {
                        onSaveProfile(buildCurrentProfile())
                        savedBanner = true
                        Toast.makeText(context, "Loan & EMI saved", Toast.LENGTH_SHORT).show()
                    },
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
                    onClick = {
                        onSaveProfile(buildCurrentProfile())
                        savedBanner = true
                        Toast.makeText(context, "Insurance details saved", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Save Insurance") }
            }
        }

        if (savedBanner) {
            item {
                Text("Saved!", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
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
internal fun FolderCard(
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
                        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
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
