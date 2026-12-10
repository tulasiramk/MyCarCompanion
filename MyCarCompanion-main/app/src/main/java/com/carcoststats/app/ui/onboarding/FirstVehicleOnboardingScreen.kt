package com.carcoststats.app.ui.onboarding

import com.carcoststats.app.ui.common.localizedLabel
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.carcoststats.app.ui.theme.FlatCard
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.carcoststats.app.R
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.FuelType
import com.carcoststats.app.ui.fuel.PasteHistoryDialog
import com.carcoststats.app.data.model.DateFormatOption
import java.time.LocalDate
import com.carcoststats.app.ui.common.DatePickerField

/** Like OpenDocument, but also asks for lasting write access so the chosen file can be used for auto-backup. */
private class OpenBackupDocument : ActivityResultContracts.OpenDocument() {
    override fun createIntent(context: android.content.Context, input: Array<String>): android.content.Intent =
        super.createIntent(context, input).addFlags(
            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                android.content.Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
        )
}

@Composable
fun FirstVehicleOnboardingScreen(
    dateFormat: DateFormatOption = DateFormatOption.deviceDefault(),
    backupStatus: String?,
    onCreateVehicle: (CarProfile, List<FuelLog>) -> Unit,
    onRestoreBackupUri: (Uri) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val openBackupLauncher = rememberLauncherForActivityResult(
        OpenBackupDocument()
    ) { uri -> uri?.let(onRestoreBackupUri) }

    var name by remember { mutableStateOf("") }
    var regNo by remember { mutableStateOf("") }
    var make by remember { mutableStateOf("") }
    var fuelType by remember { mutableStateOf(FuelType.PETROL) }
    var purchaseDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var initialOdo by remember { mutableStateOf("0") }
    var showPurchaseCosts by remember { mutableStateOf(false) }
    var exShowroom by remember { mutableStateOf("") }
    var regTax by remember { mutableStateOf("") }
    var insurance by remember { mutableStateOf("") }
    var accessories by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var pendingHistoryLogs by remember { mutableStateOf<List<FuelLog>>(emptyList()) }
    var showPasteHistory by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.DirectionsCar,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(stringResource(R.string.onboarding_welcome_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.onboarding_welcome_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.onboarding_restore_card_title),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { openBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.onboarding_restore_backup), maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { showPasteHistory = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                if (pendingHistoryLogs.isEmpty()) stringResource(R.string.onboarding_paste_history)
                                else pluralStringResource(R.plurals.onboarding_history_ready, pendingHistoryLogs.size, pendingHistoryLogs.size),
                                maxLines = 1
                            )
                        }
                    }
                    backupStatus?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        item {
            FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.onboarding_vehicle_details), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; errorMsg = null },
                        label = { Text(stringResource(R.string.onboarding_car_name_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    com.carcoststats.app.ui.common.MakePicker(make = make, vehicleName = name, onMakeChange = { make = it })
                    Text(stringResource(R.string.onboarding_fuel_type_label), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FuelType.entries.forEach { ft ->
                            FilterChip(
                                selected = fuelType == ft,
                                onClick = { fuelType = ft },
                                label = { Text(ft.localizedLabel()) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = regNo,
                        onValueChange = { regNo = it },
                        label = { Text(stringResource(R.string.onboarding_reg_no_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DatePickerField(
                            value = purchaseDate,
                            onValueChange = { purchaseDate = it },
                            label = stringResource(R.string.onboarding_purchase_date_label),
                            dateFormat = dateFormat,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = initialOdo,
                            onValueChange = { initialOdo = it },
                            label = { Text(stringResource(R.string.onboarding_initial_odo_label)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    TextButton(
                        onClick = { showPurchaseCosts = !showPurchaseCosts },
                        contentPadding = PaddingValues(horizontal = 0.dp)
                    ) {
                        Text(
                            stringResource(
                                if (showPurchaseCosts) R.string.onboarding_hide_purchase_optional
                                else R.string.onboarding_add_purchase_optional
                            )
                        )
                    }
                    AnimatedVisibility(visible = showPurchaseCosts) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(stringResource(R.string.onboarding_purchase_cost_optional), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = exShowroom,
                                    onValueChange = { exShowroom = it },
                                    label = { Text(stringResource(R.string.onboarding_ex_showroom_label)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = regTax,
                                    onValueChange = { regTax = it },
                                    label = { Text(stringResource(R.string.onboarding_reg_tax_label)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = insurance,
                                    onValueChange = { insurance = it },
                                    label = { Text(stringResource(R.string.onboarding_initial_insurance_label)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = accessories,
                                    onValueChange = { accessories = it },
                                    label = { Text(stringResource(R.string.onboarding_accessories_label)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

                    Button(
                        onClick = {
                            if (name.isBlank()) {
                                errorMsg = context.getString(R.string.onboarding_name_required)
                            } else {
                                onCreateVehicle(
                                    CarProfile(
                                        name = name.trim(),
                                        registrationNumber = regNo.trim(),
                                        make = make,
                                        fuelType = fuelType,
                                        purchaseDate = purchaseDate.trim(),
                                        initialOdometerKm = initialOdo.toIntOrNull() ?: 0,
                                        exShowroomPrice = exShowroom.toDoubleOrNull() ?: 0.0,
                                        registrationAndTax = regTax.toDoubleOrNull() ?: 0.0,
                                        initialInsurance = insurance.toDoubleOrNull() ?: 0.0,
                                        accessoriesCost = accessories.toDoubleOrNull() ?: 0.0
                                    ),
                                    pendingHistoryLogs
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.onboarding_add_vehicle_continue))
                    }
                }
            }
        }

        item {
            Text(
                stringResource(R.string.onboarding_restore_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showPasteHistory) {
        PasteHistoryDialog(
            fuelType = fuelType,
            existingLogs = emptyList(),
            avgPrice = 0.0,
            currencySymbol = com.carcoststats.app.data.model.DisplayUnits.currency,
            onDismiss = { showPasteHistory = false },
            onImport = { validLogs, _, _ ->
                pendingHistoryLogs = validLogs
                showPasteHistory = false
            }
        )
    }
}