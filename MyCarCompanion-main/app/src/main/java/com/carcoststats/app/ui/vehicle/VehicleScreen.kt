package com.carcoststats.app.ui.vehicle

import com.carcoststats.app.ui.common.localizedLabel
import com.carcoststats.app.R
import androidx.compose.ui.res.stringResource

import com.carcoststats.app.ui.vehicle.components.*

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import com.carcoststats.app.data.model.AppThemeMode
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.domain.depreciation.monthlyInsuranceValue
import com.carcoststats.app.data.model.DateFormatOption
import com.carcoststats.app.data.model.DateRange
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.carcoststats.app.data.model.InsuranceTermUnit
import com.carcoststats.app.data.model.ValuationBasis
import java.time.LocalDate
import com.carcoststats.app.ui.common.DatePickerField
import com.carcoststats.app.ui.common.formatCurrency
import com.carcoststats.app.ui.common.formatCurrencyDecimal
import com.carcoststats.app.ui.common.formatDate
import com.carcoststats.app.ui.common.formatKm

@Composable
fun VehicleScreen(
    activeVehicleId: Long,
    profile: CarProfile,
    vehicles: List<CarProfile>,
    dateFormat: DateFormatOption,
    onAddVehicle: (String) -> Unit,
    onSaveProfile: (CarProfile) -> Unit,
    onSetVehicleArchived: (Long, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showAddVehicleDialog by remember { mutableStateOf(false) }
    var showArchiveConfirm by remember { mutableStateOf(false) }
    // Collapsible folder states (all closed by default)
    var expandVehicleFolder by remember { mutableStateOf(false) }
    var expandPurchaseFolder by remember { mutableStateOf(false) }
    var expandEmiFolder by remember { mutableStateOf(false) }
    var expandInsuranceFolder by remember { mutableStateOf(false) }

    // Vehicle Details state
    var name by remember(profile) { mutableStateOf(profile.name) }
    var regNo by remember(profile) { mutableStateOf(profile.registrationNumber) }
    var make by remember(profile) { mutableStateOf(profile.make) }
    var purchaseDate by remember(profile) { mutableStateOf(profile.purchaseDate) }
    var mfgYear by remember(profile) { mutableStateOf(if (profile.manufacturingYear > 0) profile.manufacturingYear.toString() else "") }
    var mfgMonth by remember(profile) { mutableStateOf(if (profile.manufacturingMonth > 0) profile.manufacturingMonth.toString() else "") }
    var regDate by remember(profile) { mutableStateOf(profile.registrationDate) }
    var isUsedPurchase by remember(profile) { mutableStateOf(profile.isUsedPurchase) }
    var previousOwners by remember(profile) { mutableStateOf(if (profile.previousOwnersCount > 0) profile.previousOwnersCount.toString() else "") }
    var origPurchaseDate by remember(profile) { mutableStateOf(profile.originalPurchaseDate) }
    var origPurchasePrice by remember(profile) { mutableStateOf(if (profile.originalPurchasePrice > 0) profile.originalPurchasePrice.toLong().toString() else "") }
    var valuationBasis by remember(profile) { mutableStateOf(profile.valuationBasis) }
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
    var emiAutoTrack by remember(profile) { mutableStateOf(profile.emiAutoTrack) }
    var emiFirstDate by remember(profile) { mutableStateOf(profile.emiFirstDate) }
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
        name = name.ifBlank { context.getString(R.string.vehicle_default_name) },
        registrationNumber = regNo.trim(),
        make = make,
        purchaseDate = purchaseDate.trim(),
        exShowroomPrice = exShowroom.toDoubleOrNull() ?: 0.0,
        registrationAndTax = regTax.toDoubleOrNull() ?: 0.0,
        initialInsurance = insurance.toDoubleOrNull() ?: 0.0,
        accessoriesCost = accessories.toDoubleOrNull() ?: 0.0,
        initialOdometerKm = initialOdo.toIntOrNull() ?: 0,
        currencySymbol = profile.currencySymbol, // app-wide currency (Settings → General)
        downPayment = downPayment.toDoubleOrNull() ?: 0.0,
        loanPrincipal = loanPrincipal.toDoubleOrNull() ?: 0.0,
        annualInterestRate = interestRate.toDoubleOrNull() ?: 0.0,
        monthlyEmi = monthlyEmi.toDoubleOrNull() ?: 0.0,
        emiMonthsTotal = emiMonthsTotal.toIntOrNull() ?: 0,
        emiMonthsPaid = emiMonthsPaid.toIntOrNull() ?: 0,
        emiAutoTrack = emiAutoTrack,
        emiFirstDate = emiFirstDate.trim(),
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
    val hasUnsavedChanges = liveProfile != profile.copy(
        name = profile.name.ifBlank { context.getString(R.string.vehicle_default_name) },
        insuranceTermValue = profile.insuranceTermValue.coerceAtLeast(1)
    )

    Box(modifier = modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = if (hasUnsavedChanges) 88.dp else 24.dp),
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
                        if (liveProfile.registrationNumber.isNotBlank()) add(stringResource(R.string.vehicle_registration) to liveProfile.registrationNumber)
                        if (liveProfile.purchaseDate.isNotBlank()) add(stringResource(R.string.vehicle_purchased) to formatDate(liveProfile.purchaseDate, dateFormat))
                        if (liveProfile.totalPurchaseCost > 0) add(stringResource(R.string.vehicle_on_road_cost) to formatCurrency(liveProfile.totalPurchaseCost, cur))
                        val insPerMonth = monthlyInsuranceValue(liveProfile)
                        if (insPerMonth > 0) {
                            add(stringResource(R.string.vehicle_insurance_per_month) to formatCurrencyDecimal(insPerMonth, cur))
                        }
                        if (liveProfile.insuranceNextDueDate.isNotBlank()) {
                            add(stringResource(R.string.vehicle_insurance_due) to formatDate(liveProfile.insuranceNextDueDate, dateFormat))
                        }
                        if (liveProfile.loanPrincipal > 0 && liveProfile.emiMonthsTotal > 0) {
                            add(stringResource(R.string.vehicle_loan) to stringResource(R.string.vehicle_emis_paid_of, liveProfile.effectiveEmisPaid, liveProfile.emiMonthsTotal))
                        }
                    }
                    facts.forEach { (label, value) ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Text(
                        stringResource(R.string.vehicle_folders_hint),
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
                Text(stringResource(R.string.vehicle_add_btn))
            }
        }

        // Folder 1: Vehicle Details (currency is an app-wide setting)
        item {
            FolderCard(
                title = stringResource(R.string.onboarding_vehicle_details),
                subtitle = stringResource(R.string.vehicle_details_subtitle, liveProfile.name, cur, formatKm(liveProfile.initialOdometerKm)),
                expanded = expandVehicleFolder,
                onToggle = { expandVehicleFolder = !expandVehicleFolder }
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; savedBanner = false },
                    label = { Text(stringResource(R.string.garage_car_name_model)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                com.carcoststats.app.ui.common.MakePicker(
                    make = make,
                    vehicleName = name,
                    onMakeChange = { make = it; savedBanner = false }
                )
                OutlinedTextField(
                    value = regNo,
                    onValueChange = { regNo = it; savedBanner = false },
                    label = { Text(stringResource(R.string.onboarding_reg_no_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(stringResource(R.string.garage_fuel_type), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    com.carcoststats.app.data.model.FuelType.entries.forEach { type ->
                        FilterChip(
                            selected = fuelType == type,
                            onClick = { fuelType = type; savedBanner = false },
                            label = { Text(type.localizedLabel()) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DatePickerField(
                        value = purchaseDate,
                        onValueChange = { purchaseDate = it; savedBanner = false },
                        label = stringResource(R.string.onboarding_purchase_date_label),
                        dateFormat = dateFormat,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = initialOdo,
                        onValueChange = { initialOdo = it; savedBanner = false },
                        label = { Text(stringResource(R.string.onboarding_initial_odo_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(stringResource(R.string.garage_ownership_status), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isUsedPurchase,
                        onClick = { isUsedPurchase = false; savedBanner = false },
                        label = { Text(stringResource(R.string.garage_purchased_new)) }
                    )
                    FilterChip(
                        selected = isUsedPurchase,
                        onClick = { isUsedPurchase = true; savedBanner = false },
                        label = { Text(stringResource(R.string.garage_purchased_used)) }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = mfgYear,
                        onValueChange = { mfgYear = it.filter(Char::isDigit).take(4); savedBanner = false },
                        label = { Text(stringResource(R.string.garage_mfg_year)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = mfgMonth,
                        onValueChange = { mfgMonth = it.filter(Char::isDigit).take(2); savedBanner = false },
                        label = { Text(stringResource(R.string.garage_mfg_month_1_12)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                DatePickerField(
                    value = regDate,
                    onValueChange = { regDate = it; savedBanner = false },
                    label = stringResource(R.string.garage_registration_date_optional),
                    dateFormat = dateFormat,
                    modifier = Modifier.fillMaxWidth()
                )
                if (isUsedPurchase) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = previousOwners,
                            onValueChange = { previousOwners = it.filter(Char::isDigit); savedBanner = false },
                            label = { Text(stringResource(R.string.garage_previous_owners)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = origPurchasePrice,
                            onValueChange = { origPurchasePrice = it; savedBanner = false },
                            label = { Text(stringResource(R.string.vehicle_orig_price_label, cur)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    DatePickerField(
                        value = origPurchaseDate,
                        onValueChange = { origPurchaseDate = it; savedBanner = false },
                        label = stringResource(R.string.garage_original_purchase_date_if_known),
                        dateFormat = dateFormat,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(stringResource(R.string.garage_depreciation_basis), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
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
                Button(
                    onClick = {
                        onSaveProfile(buildCurrentProfile())
                        savedBanner = true
                        Toast.makeText(context, context.getString(R.string.vehicle_details_saved), Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.garage_save_vehicle_details)) }
            }
        }

        // Folder 2: Purchase Cost
        item {
            FolderCard(
                title = stringResource(R.string.garage_purchase_cost),
                subtitle = stringResource(R.string.vehicle_on_road_subtitle, formatCurrency(liveProfile.totalPurchaseCost, cur)),
                expanded = expandPurchaseFolder,
                onToggle = { expandPurchaseFolder = !expandPurchaseFolder }
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = exShowroom,
                        onValueChange = { exShowroom = it; savedBanner = false },
                        label = { Text(stringResource(R.string.onboarding_ex_showroom_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = regTax,
                        onValueChange = { regTax = it; savedBanner = false },
                        label = { Text(stringResource(R.string.onboarding_reg_tax_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = insurance,
                        onValueChange = { insurance = it; savedBanner = false },
                        label = { Text(stringResource(R.string.onboarding_initial_insurance_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = accessories,
                        onValueChange = { accessories = it; savedBanner = false },
                        label = { Text(stringResource(R.string.home_accessories)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = resaleValue,
                    onValueChange = { resaleValue = it; savedBanner = false },
                    label = { Text(stringResource(R.string.garage_estimated_resale_value_for_depreciation)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    stringResource(R.string.vehicle_total_on_road, formatCurrency(liveProfile.totalPurchaseCost, cur)),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Button(
                    onClick = {
                        onSaveProfile(buildCurrentProfile())
                        savedBanner = true
                        Toast.makeText(context, context.getString(R.string.vehicle_purchase_saved), Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.garage_save_purchase_cost)) }
            }
        }

        // Folder 3: Loan & EMI
        item {
            val interestPaid = liveProfile.calculateEmiInterestPaid()
            val remBalance = liveProfile.calculateRemainingLoanBalance()
            val autoEmiActive = liveProfile.emiFirstDueDate != null
            FolderCard(
                title = stringResource(R.string.home_loan_emi),
                subtitle = stringResource(R.string.vehicle_loan_subtitle, formatCurrency(remBalance, cur), formatCurrency(interestPaid, cur)),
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
                        label = { Text(stringResource(R.string.garage_down_payment)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = loanPrincipal,
                        onValueChange = { loanPrincipal = it; savedBanner = false },
                        label = { Text(stringResource(R.string.garage_loan_principal)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = interestRate,
                        onValueChange = { interestRate = it; savedBanner = false },
                        label = { Text(stringResource(R.string.garage_rate_p_a)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = emiMonthsTotal,
                        onValueChange = { emiMonthsTotal = it; savedBanner = false },
                        label = { Text(stringResource(R.string.garage_tenure_mo)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = if (autoEmiActive) liveProfile.effectiveEmisPaid.toString() else emiMonthsPaid,
                        onValueChange = { emiMonthsPaid = it.filter(Char::isDigit); savedBanner = false },
                        label = { Text(if (autoEmiActive) stringResource(R.string.vehicle_emis_paid_auto) else stringResource(R.string.vehicle_emis_paid)) },
                        readOnly = autoEmiActive,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.garage_auto_count_emis_paid), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            stringResource(R.string.vehicle_emi_auto_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = emiAutoTrack, onCheckedChange = { emiAutoTrack = it; savedBanner = false })
                }
                if (emiAutoTrack) {
                    DatePickerField(
                        value = emiFirstDate,
                        onValueChange = { emiFirstDate = it; savedBanner = false },
                        label = stringResource(R.string.garage_first_emi_due_date),
                        dateFormat = dateFormat,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        if (autoEmiActive) {
                            val next = liveProfile.nextEmiDueDate()
                            stringResource(R.string.vehicle_emi_due_day, liveProfile.emiFirstDueDate?.dayOfMonth ?: 1) + " " +
                                if (next != null) stringResource(R.string.vehicle_emi_next, formatDate(next.toString(), dateFormat)) else stringResource(R.string.vehicle_emi_all_paid)
                        } else stringResource(R.string.vehicle_emi_pick_first),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedTextField(
                    value = monthlyEmi,
                    onValueChange = { monthlyEmi = it; savedBanner = false },
                    label = { Text(stringResource(R.string.garage_monthly_emi_leave_blank_to_auto_calc)) },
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
                            stringResource(R.string.vehicle_effective_emi, formatCurrency(liveProfile.effectiveMonthlyEmi, cur)),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            stringResource(R.string.vehicle_emi_interest_paid, liveProfile.effectiveEmisPaid, formatCurrency(interestPaid, cur)),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            stringResource(R.string.vehicle_remaining_loan, formatCurrency(remBalance, cur)),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Button(
                    onClick = {
                        onSaveProfile(buildCurrentProfile())
                        savedBanner = true
                        Toast.makeText(context, context.getString(R.string.vehicle_loan_saved), Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.garage_save_loan_emi)) }
            }
        }

        // Folder 4: Insurance Renewal (Flexible Months / Years + Auto Due Date)
        item {
            FolderCard(
                title = stringResource(R.string.garage_insurance_renewal),
                subtitle = stringResource(R.string.vehicle_insurance_subtitle, liveProfile.insuranceTermLabel, formatDate(insNextDate, dateFormat)),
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
                        label = { Text(stringResource(R.string.home_term)) },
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
                        label = { Text(stringResource(R.string.garage_insurer)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = insPremium,
                        onValueChange = { insPremium = it; savedBanner = false },
                        label = { Text(stringResource(R.string.home_premium)) },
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
                        label = stringResource(R.string.garage_last_date),
                        dateFormat = dateFormat,
                        modifier = Modifier.weight(1f)
                    )
                    DatePickerField(
                        value = insNextDate,
                        onValueChange = { insNextDate = it; savedBanner = false },
                        label = stringResource(R.string.garage_next_due),
                        dateFormat = dateFormat,
                        modifier = Modifier.weight(1f)
                    )
                }
                Button(
                    onClick = {
                        onSaveProfile(buildCurrentProfile())
                        savedBanner = true
                        Toast.makeText(context, context.getString(R.string.vehicle_insurance_saved), Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.garage_save_insurance)) }
            }
        }

        // Archive / restore vehicles (moved here from Settings: it is per-vehicle)
        // Archived Vehicles (restore any archived vehicle)
        val archivedVehicles = vehicles.filter { it.isArchived }
        if (archivedVehicles.isNotEmpty()) {
            item {
                var expandArchived by remember { mutableStateOf(false) }
                FolderCard(
                    title = stringResource(R.string.vehicle_archived_count, archivedVehicles.size),
                    subtitle = stringResource(R.string.garage_hidden_from_switcher_all_history_preserved),
                    expanded = expandArchived,
                    onToggle = { expandArchived = !expandArchived }
                ) {
                    archivedVehicles.forEach { v ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(v.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                if (v.registrationNumber.isNotBlank()) {
                                    Text(v.registrationNumber, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            OutlinedButton(onClick = { onSetVehicleArchived(v.id, false) }) {
                                Text(stringResource(R.string.settings_restore_btn))
                            }
                        }
                    }
                }
            }
        }

        val canArchive = vehicles.count { !it.isArchived } > 1 && !profile.isArchived
        if (canArchive) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(R.string.vehicle_archive_btn),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            stringResource(R.string.vehicle_archive_hint, profile.name),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { showArchiveConfirm = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.garage_archive_vehicle))
                        }
                    }
                }
            }
        }

        if (savedBanner) {
            item {
                Text(stringResource(R.string.garage_saved), color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
            }
        }

    }

    AnimatedVisibility(
        visible = hasUnsavedChanges,
        modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            tonalElevation = 4.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.garage_unsaved_hint),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Button(
                    onClick = {
                        onSaveProfile(liveProfile)
                        savedBanner = true
                        Toast.makeText(context, context.getString(R.string.vehicle_details_saved), Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text(stringResource(R.string.garage_save_all_changes))
                }
            }
        }
    }
    }

    if (showAddVehicleDialog) {
        var newName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddVehicleDialog = false },
            title = { Text(stringResource(R.string.garage_add_new_vehicle)) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text(stringResource(R.string.garage_vehicle_name_e_g_creta_sx)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onAddVehicle(newName.trim())
                    showAddVehicleDialog = false
                }) { Text(stringResource(R.string.garage_add)) }
            },
            dismissButton = {
                TextButton(onClick = { showAddVehicleDialog = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    if (showArchiveConfirm) {
        AlertDialog(
            onDismissRequest = { showArchiveConfirm = false },
            title = { Text(stringResource(R.string.vehicle_archive_dialog_title, profile.name)) },
            text = {
                Text(stringResource(R.string.vehicle_archive_dialog_body, profile.name))
            },
            confirmButton = {
                Button(onClick = {
                    showArchiveConfirm = false
                    onSetVehicleArchived(activeVehicleId, true)
                }) { Text(stringResource(R.string.garage_archive)) }
            },
            dismissButton = {
                TextButton(onClick = { showArchiveConfirm = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

