package com.carcoststats.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.unit.dp
import com.carcoststats.app.data.CarProfile
import com.carcoststats.app.data.DateFormatOption
import java.time.LocalDate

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
    onCreateVehicle: (CarProfile) -> Unit,
    onRestoreBackupUri: (Uri) -> Unit,
    modifier: Modifier = Modifier
) {
    val openBackupLauncher = rememberLauncherForActivityResult(
        OpenBackupDocument()
    ) { uri -> uri?.let(onRestoreBackupUri) }

    var name by remember { mutableStateOf("") }
    var regNo by remember { mutableStateOf("") }
    var purchaseDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var currency by remember { mutableStateOf("₹") }
    var initialOdo by remember { mutableStateOf("0") }
    var exShowroom by remember { mutableStateOf("") }
    var regTax by remember { mutableStateOf("") }
    var insurance by remember { mutableStateOf("") }
    var accessories by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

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
                Text("Welcome to My Car Companion", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "Add your first vehicle to start tracking fuel, service, spares, repairs, loan EMIs, and insurance.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Vehicle Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; errorMsg = null },
                        label = { Text("Car Name / Model *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = regNo,
                            onValueChange = { regNo = it },
                            label = { Text("Registration No.") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = currency,
                            onValueChange = { currency = it.ifBlank { "₹" } },
                            label = { Text("Currency") },
                            singleLine = true,
                            modifier = Modifier.width(96.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DatePickerField(
                            value = purchaseDate,
                            onValueChange = { purchaseDate = it },
                            label = "Purchase Date",
                            dateFormat = dateFormat,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = initialOdo,
                            onValueChange = { initialOdo = it },
                            label = { Text("Initial Odo (km)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Purchase Cost (Optional)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = exShowroom,
                            onValueChange = { exShowroom = it },
                            label = { Text("Ex-Showroom") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = regTax,
                            onValueChange = { regTax = it },
                            label = { Text("Reg & Tax") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = insurance,
                            onValueChange = { insurance = it },
                            label = { Text("Initial Insurance") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = accessories,
                            onValueChange = { accessories = it },
                            label = { Text("Accessories") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

                    Button(
                        onClick = {
                            if (name.isBlank()) {
                                errorMsg = "Please enter your vehicle name."
                            } else {
                                onCreateVehicle(
                                    CarProfile(
                                        name = name.trim(),
                                        registrationNumber = regNo.trim(),
                                        purchaseDate = purchaseDate.trim(),
                                        initialOdometerKm = initialOdo.toIntOrNull() ?: 0,
                                        currencySymbol = currency.ifBlank { "₹" },
                                        exShowroomPrice = exShowroom.toDoubleOrNull() ?: 0.0,
                                        registrationAndTax = regTax.toDoubleOrNull() ?: 0.0,
                                        initialInsurance = insurance.toDoubleOrNull() ?: 0.0,
                                        accessoriesCost = accessories.toDoubleOrNull() ?: 0.0
                                    )
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Add Vehicle & Continue")
                    }
                }
            }
        }

        item {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
                onClick = { openBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Or Restore Existing Backup File")
            }
            Text(
                "The file you pick (e.g. from Google Drive) is also set up as your automatic backup file.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            backupStatus?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
          }
        }
    }
}
