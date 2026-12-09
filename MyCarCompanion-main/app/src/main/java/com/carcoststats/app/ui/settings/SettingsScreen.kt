package com.carcoststats.app.ui.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.carcoststats.app.R
import com.carcoststats.app.data.model.AppColorScheme
import com.carcoststats.app.data.model.AppTextSize
import com.carcoststats.app.data.model.AppThemeMode
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.data.model.EconomyUnit
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.NumberStyle
import com.carcoststats.app.domain.costs.NewVehicleBudgetPlan
import com.carcoststats.app.domain.depreciation.GlobalDepreciationSettings

/**
 * App-wide settings: General, Appearance, Depreciation defaults, Data and backup, Security, and Android Auto.
 * Opened from the gear icon in the top bar. Anything that differs per car lives in Garage.
 */
@Composable
fun SettingsScreen(
    profile: CarProfile,
    themeMode: AppThemeMode,
    colorScheme: AppColorScheme,
    textSize: AppTextSize,
    autoBackupEnabled: Boolean,
    autoBackupUri: String?,
    backupStatus: String?,
    lastBackupMs: Long,
    lastBackupError: String?,
    appLockEnabled: Boolean,
    onSetAppLockEnabled: (Boolean) -> Unit,
    onExportPdf: (DateRange, (Uri?) -> Unit) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetColorScheme: (AppColorScheme) -> Unit,
    onSetTextSize: (AppTextSize) -> Unit,
    onSetCurrency: (String) -> Unit,
    onSetEconomyUnit: (EconomyUnit) -> Unit,
    onSetNumberStyle: (NumberStyle) -> Unit,
    globalDepreciation: GlobalDepreciationSettings = GlobalDepreciationSettings(),
    onSaveGlobalDepreciation: (GlobalDepreciationSettings) -> Unit = {},
    onSetAutoBackupEnabled: (Boolean) -> Unit,
    onRegisterAutoBackupUri: (Uri) -> Unit,
    onExportBackupUri: (Uri, String?) -> Unit,
    onRestoreBackupUri: (Uri) -> Unit,
    onImportCsvUri: (Uri) -> Unit,
    onGetCsvExport: () -> String,
    autoBackupPassphraseSet: Boolean = false,
    onSetAutoBackupPassphrase: (String?) -> Unit = {},
    fuelLogs: List<FuelLog> = emptyList(),
    expenseLogs: List<ExpenseLog> = emptyList(),
    monthlyBudget: Double = 0.0,
    fuelBudget: Double = 0.0,
    expensesBudget: Double = 0.0,
    subcategoryBudgets: Map<ExpenseCategory, Double> = emptyMap(),
    onSaveMonthlyBudget: (Double) -> Unit = {},
    onSaveFuelBudget: (Double) -> Unit = {},
    onSaveExpensesBudget: (Double) -> Unit = {},
    onSaveSubcategoryBudget: (ExpenseCategory, Double) -> Unit = { _, _ -> },
    newVehiclePlan: NewVehicleBudgetPlan = NewVehicleBudgetPlan(),
    onSaveNewVehiclePlan: (NewVehicleBudgetPlan) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showPdfRangeDialog by remember { mutableStateOf(false) }
    var showEncryptPrompt by remember { mutableStateOf(false) }
    var backupPassphrase by remember { mutableStateOf<String?>(null) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            onExportBackupUri(uri, backupPassphrase)
        }
        backupPassphrase = null
    }

    val selectAutoBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> uri?.let(onRegisterAutoBackupUri) }

    val openBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(onRestoreBackupUri) }

    val openCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(onImportCsvUri) }

    var expandGeneral by remember { mutableStateOf(true) }
    var expandBudget by remember { mutableStateOf(false) }
    var expandAppearance by remember { mutableStateOf(false) }
    var expandBackup by remember { mutableStateOf(false) }
    var expandSecurity by remember { mutableStateOf(false) }
    var expandAutoHelp by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GeneralSettingsSection(
                expanded = expandGeneral,
                onToggle = { expandGeneral = !expandGeneral },
                onSetCurrency = onSetCurrency,
                onSetEconomyUnit = onSetEconomyUnit,
                onSetNumberStyle = onSetNumberStyle
            )
        }
        item {
            BudgetSettingsSection(
                expanded = expandBudget,
                onToggle = { expandBudget = !expandBudget },
                context = context,
                currencySymbol = profile.currencySymbol,
                fuelLogs = fuelLogs,
                expenseLogs = expenseLogs,
                monthlyBudget = monthlyBudget,
                fuelBudget = fuelBudget,
                expensesBudget = expensesBudget,
                subcategoryBudgets = subcategoryBudgets,
                onSaveMonthlyBudget = onSaveMonthlyBudget,
                onSaveFuelBudget = onSaveFuelBudget,
                onSaveExpensesBudget = onSaveExpensesBudget,
                onSaveSubcategoryBudget = onSaveSubcategoryBudget,
                newVehiclePlan = newVehiclePlan,
                onSaveNewVehiclePlan = onSaveNewVehiclePlan
            )
        }
        item {
            AppearanceSettingsSection(
                expanded = expandAppearance,
                onToggle = { expandAppearance = !expandAppearance },
                themeMode = themeMode,
                colorScheme = colorScheme,
                textSize = textSize,
                onSetThemeMode = onSetThemeMode,
                onSetColorScheme = onSetColorScheme,
                onSetTextSize = onSetTextSize
            )
        }
        item {
            DepreciationDefaultsSection(
                globalDepreciation = globalDepreciation,
                onSaveGlobalDepreciation = onSaveGlobalDepreciation
            )
        }
        item {
            DataBackupSettingsSection(
                expanded = expandBackup,
                onToggle = { expandBackup = !expandBackup },
                context = context,
                profile = profile,
                autoBackupEnabled = autoBackupEnabled,
                autoBackupUri = autoBackupUri,
                backupStatus = backupStatus,
                lastBackupMs = lastBackupMs,
                lastBackupError = lastBackupError,
                onSetAutoBackupEnabled = onSetAutoBackupEnabled,
                onLaunchAutoBackupPicker = { selectAutoBackupLauncher.launch("my_car_companion_autobackup.zip") },
                onShowEncryptPrompt = { showEncryptPrompt = true },
                onLaunchRestorePicker = { openBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                onLaunchCsvImportPicker = { openCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "*/*")) },
                onGetCsvExport = onGetCsvExport,
                onShowPdfRangeDialog = { showPdfRangeDialog = true },
                autoBackupPassphraseSet = autoBackupPassphraseSet,
                onSetAutoBackupPassphrase = onSetAutoBackupPassphrase
            )
        }
        item {
            SecuritySettingsSection(
                expanded = expandSecurity,
                onToggle = { expandSecurity = !expandSecurity },
                context = context,
                appLockEnabled = appLockEnabled,
                onSetAppLockEnabled = onSetAppLockEnabled
            )
        }
        item {
            AndroidAutoSettingsSection(
                expanded = expandAutoHelp,
                onToggle = { expandAutoHelp = !expandAutoHelp },
                context = context
            )
        }
    }

    if (showPdfRangeDialog) {
        var selectedRange by remember { mutableStateOf(DateRange.ALL) }
        AlertDialog(
            onDismissRequest = { showPdfRangeDialog = false },
            title = { Text(stringResource(R.string.settings_export_pdf_report)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.settings_choose_the_period_to_include), style = MaterialTheme.typography.bodySmall)
                    DateRange.entries.forEach { r ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedRange = r }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selectedRange == r, onClick = { selectedRange = r })
                            Text(r.label, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showPdfRangeDialog = false
                    onExportPdf(selectedRange) { uri ->
                        if (uri == null) {
                            Toast.makeText(context, context.getString(R.string.settings_pdf_error), Toast.LENGTH_SHORT).show()
                        } else {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "application/pdf"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(send, context.getString(R.string.settings_share_report)))
                        }
                    }
                }) { Text(stringResource(R.string.settings_export)) }
            },
            dismissButton = {
                TextButton(onClick = { showPdfRangeDialog = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    if (showEncryptPrompt) {
        var pass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showEncryptPrompt = false },
            title = { Text(stringResource(R.string.settings_save_backup)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.settings_encrypt_prompt_hint),
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = pass,
                        onValueChange = { pass = it },
                        label = { Text(stringResource(R.string.settings_passphrase_optional)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    backupPassphrase = pass.takeIf { it.isNotEmpty() }
                    showEncryptPrompt = false
                    val ext = if (backupPassphrase != null) "mccbackup" else "zip"
                    createBackupLauncher.launch("my_car_companion_backup.$ext")
                }) { Text(stringResource(if (pass.isNotEmpty()) R.string.settings_save_encrypted else R.string.settings_save_zip)) }
            },
            dismissButton = {
                TextButton(onClick = { showEncryptPrompt = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

}
