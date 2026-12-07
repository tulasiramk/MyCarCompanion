package com.carcoststats.app.ui.settings

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.platform.LocalContext
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.text.input.KeyboardType
import com.carcoststats.app.R
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.domain.costs.NewVehicleBudgetPlan
import com.carcoststats.app.domain.costs.computeBudgetOverview
import com.carcoststats.app.domain.costs.planNewVehicleBudget
import com.carcoststats.app.ui.common.formatCurrency
import com.carcoststats.app.data.model.AppColorScheme
import com.carcoststats.app.data.model.AppTextSize
import com.carcoststats.app.data.model.AppThemeMode
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.data.model.DisplayUnits
import com.carcoststats.app.data.model.EconomyUnit
import com.carcoststats.app.data.model.NumberStyle
import com.carcoststats.app.domain.depreciation.GlobalDepreciationSettings
import com.carcoststats.app.ui.common.ScenarioAdjustFields
import com.carcoststats.app.ui.common.formatSignedPercent
import com.carcoststats.app.ui.common.parseScenarioAdjustments
import com.carcoststats.app.ui.theme.swatchColorFor
import com.carcoststats.app.ui.vehicle.components.FolderCard

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GeneralSettingsSection(
    expanded: Boolean,
    onToggle: () -> Unit,
    onSetCurrency: (String) -> Unit,
    onSetEconomyUnit: (EconomyUnit) -> Unit,
    onSetNumberStyle: (NumberStyle) -> Unit
) {
            FolderCard(
                title = stringResource(R.string.settings_general),
                subtitle = stringResource(R.string.settings_general_subtitle, DisplayUnits.currency, DisplayUnits.economy.label, DisplayUnits.numberStyle.label),
                expanded = expanded,
                onToggle = onToggle
            ) {
                Text(stringResource(R.string.settings_currency_all_vehicles), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.carcoststats.app.data.model.CURRENCY_OPTIONS.forEach { sym ->
                        FilterChip(
                            selected = com.carcoststats.app.data.model.DisplayUnits.currency == sym,
                            onClick = { onSetCurrency(sym) },
                            label = { Text(sym) }
                        )
                    }
                }
                Text(stringResource(R.string.settings_mileage_shown_as), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.carcoststats.app.data.model.EconomyUnit.entries.forEach { unit ->
                        FilterChip(
                            selected = com.carcoststats.app.data.model.DisplayUnits.economy == unit,
                            onClick = { onSetEconomyUnit(unit) },
                            label = { Text(unit.label) }
                        )
                    }
                }
                Text(stringResource(R.string.settings_number_grouping), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.carcoststats.app.data.model.NumberStyle.entries.forEach { style ->
                        FilterChip(
                            selected = com.carcoststats.app.data.model.DisplayUnits.numberStyle == style,
                            onClick = { onSetNumberStyle(style) },
                            label = { Text("${style.label} (${style.example})") }
                        )
                    }
                }
            }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppearanceSettingsSection(
    expanded: Boolean,
    onToggle: () -> Unit,
    themeMode: AppThemeMode,
    colorScheme: AppColorScheme,
    textSize: AppTextSize,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetColorScheme: (AppColorScheme) -> Unit,
    onSetTextSize: (AppTextSize) -> Unit
) {
            FolderCard(
                title = stringResource(R.string.settings_app_appearance),
                subtitle = "${themeMode.label} • ${colorScheme.label} • ${textSize.label}",
                expanded = expanded,
                onToggle = onToggle
            ) {
                Text(stringResource(R.string.settings_app_theme), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
                Text(stringResource(R.string.settings_colour_scheme), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppColorScheme.entries.filter { it != AppColorScheme.DYNAMIC || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S }.forEach { scheme ->
                        FilterChip(
                            selected = colorScheme == scheme,
                            onClick = { onSetColorScheme(scheme) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(swatchColorFor(scheme))
                                )
                            },
                            label = { Text(scheme.label) }
                        )
                    }
                }
                Text(stringResource(R.string.settings_text_size), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTextSize.entries.forEach { sizeOption ->
                        FilterChip(
                            selected = textSize == sizeOption,
                            onClick = { onSetTextSize(sizeOption) },
                            label = { Text(sizeOption.label) }
                        )
                    }
                }
            }
}

@Composable
internal fun DepreciationDefaultsSection(
    globalDepreciation: GlobalDepreciationSettings,
    onSaveGlobalDepreciation: (GlobalDepreciationSettings) -> Unit
) {
    val context = LocalContext.current
            var expandDep by remember { mutableStateOf(false) }
            var confirmRestoreProfile by remember { mutableStateOf<com.carcoststats.app.domain.depreciation.DepreciationProfile?>(null) }
            fun fmtNum(v: Double) = if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()
            var scCons by remember(globalDepreciation.conservativeAdjustPercent) { mutableStateOf(fmtNum(globalDepreciation.conservativeAdjustPercent)) }
            var scAvg by remember(globalDepreciation.averageAdjustPercent) { mutableStateOf(fmtNum(globalDepreciation.averageAdjustPercent)) }
            var scOpt by remember(globalDepreciation.optimisticAdjustPercent) { mutableStateOf(fmtNum(globalDepreciation.optimisticAdjustPercent)) }
            var scError by remember { mutableStateOf<String?>(null) }
            FolderCard(
                title = stringResource(R.string.settings_depreciation_defaults),
                subtitle = stringResource(R.string.settings_dep_subtitle, globalDepreciation.defaultProfile.label.substringBefore(" –").substringBefore(" Schedule"), formatSignedPercent(globalDepreciation.conservativeAdjustPercent), formatSignedPercent(globalDepreciation.averageAdjustPercent), formatSignedPercent(globalDepreciation.optimisticAdjustPercent)),
                expanded = expandDep,
                onToggle = { expandDep = !expandDep }
            ) {
                Text(stringResource(R.string.settings_global_default_profile), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                com.carcoststats.app.domain.depreciation.DepreciationProfile.entries.forEach { prof ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable {
                            onSaveGlobalDepreciation(globalDepreciation.copy(defaultProfile = prof))
                        }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        androidx.compose.material3.RadioButton(
                            selected = globalDepreciation.defaultProfile == prof,
                            onClick = { onSaveGlobalDepreciation(globalDepreciation.copy(defaultProfile = prof)) }
                        )
                        Text(prof.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Text(stringResource(R.string.settings_default_for_new_vehicles), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    com.carcoststats.app.domain.depreciation.DepreciationProfile.entries.forEach { prof ->
                        FilterChip(
                            selected = globalDepreciation.newVehicleProfile == prof,
                            onClick = { onSaveGlobalDepreciation(globalDepreciation.copy(newVehicleProfile = prof)) },
                            label = { Text(prof.label.substringBefore(" –").substringBefore(" Schedule")) }
                        )
                    }
                }
                Text(stringResource(R.string.settings_default_for_used_vehicles), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    com.carcoststats.app.domain.depreciation.DepreciationProfile.entries.forEach { prof ->
                        FilterChip(
                            selected = globalDepreciation.usedVehicleProfile == prof,
                            onClick = { onSaveGlobalDepreciation(globalDepreciation.copy(usedVehicleProfile = prof)) },
                            label = { Text(prof.label.substringBefore(" –").substringBefore(" Schedule")) }
                        )
                    }
                }
                Text(stringResource(R.string.garage_resale_scenarios_vs_estimated_value), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                ScenarioAdjustFields(
                    conservative = scCons, average = scAvg, optimistic = scOpt,
                    onConservative = { scCons = it; scError = null },
                    onAverage = { scAvg = it; scError = null },
                    onOptimistic = { scOpt = it; scError = null }
                )
                scError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val parsed = parseScenarioAdjustments(scCons, scAvg, scOpt)
                            val v = parsed.values
                            if (v == null) {
                                scError = parsed.error
                            } else {
                                scError = null
                                onSaveGlobalDepreciation(
                                    globalDepreciation.copy(
                                        conservativeAdjustPercent = v.first,
                                        averageAdjustPercent = v.second,
                                        optimisticAdjustPercent = v.third
                                    )
                                )
                                Toast.makeText(context, context.getString(R.string.settings_resale_saved), Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.settings_save_scenarios)) }
                    OutlinedButton(
                        onClick = {
                            scError = null
                            onSaveGlobalDepreciation(
                                globalDepreciation.copy(
                                    conservativeAdjustPercent = com.carcoststats.app.domain.depreciation.DEFAULT_CONSERVATIVE_ADJUST,
                                    averageAdjustPercent = com.carcoststats.app.domain.depreciation.DEFAULT_AVERAGE_ADJUST,
                                    optimisticAdjustPercent = com.carcoststats.app.domain.depreciation.DEFAULT_OPTIMISTIC_ADJUST
                                )
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.settings_reset_5_0_5)) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { confirmRestoreProfile = com.carcoststats.app.domain.depreciation.DepreciationProfile.STANDARD_15_YEAR },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.garage_restore_standard)) }
                    OutlinedButton(
                        onClick = { confirmRestoreProfile = com.carcoststats.app.domain.depreciation.DepreciationProfile.MARKET_BASED },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.garage_restore_market)) }
                }
                Text(
                    stringResource(R.string.settings_dep_override_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            confirmRestoreProfile?.let { target ->
                AlertDialog(
                    onDismissRequest = { confirmRestoreProfile = null },
                    title = { Text(stringResource(R.string.settings_restore_global_schedule)) },
                    text = { Text(stringResource(R.string.settings_dep_reset_confirm, target.label)) },
                    confirmButton = {
                        Button(onClick = {
                            val rates = if (target == com.carcoststats.app.domain.depreciation.DepreciationProfile.MARKET_BASED) {
                                com.carcoststats.app.domain.depreciation.MARKET_BASED_15_YEAR_RATES
                            } else {
                                com.carcoststats.app.domain.depreciation.STANDARD_15_YEAR_RATES
                            }
                            onSaveGlobalDepreciation(
                                globalDepreciation.copy(
                                    defaultProfile = target,
                                    newVehicleProfile = target,
                                    usedVehicleProfile = target,
                                    customRates = rates
                                )
                            )
                            confirmRestoreProfile = null
                        }) { Text(stringResource(R.string.settings_restore_btn)) }
                    },
                    dismissButton = {
                        TextButton(onClick = { confirmRestoreProfile = null }) { Text(stringResource(R.string.common_cancel)) }
                    }
                )
            }
}

@Composable
internal fun DataBackupSettingsSection(
    expanded: Boolean,
    onToggle: () -> Unit,
    context: Context,
    profile: CarProfile,
    autoBackupEnabled: Boolean,
    autoBackupUri: String?,
    backupStatus: String?,
    lastBackupMs: Long,
    lastBackupError: String?,
    onSetAutoBackupEnabled: (Boolean) -> Unit,
    onLaunchAutoBackupPicker: () -> Unit,
    onShowEncryptPrompt: () -> Unit,
    onLaunchRestorePicker: () -> Unit,
    onLaunchCsvImportPicker: () -> Unit,
    onGetCsvExport: () -> String,
    onShowPdfRangeDialog: () -> Unit,
    autoBackupPassphraseSet: Boolean = false,
    onSetAutoBackupPassphrase: (String?) -> Unit = {}
) {
    var showAutoPassDialog by remember { mutableStateOf(false) }
            FolderCard(
                title = stringResource(R.string.settings_auto_backup_csv_import_data),
                subtitle = stringResource(if (autoBackupEnabled && autoBackupUri != null) R.string.settings_autobackup_on else R.string.settings_autobackup_off_sub),
                expanded = expanded,
                onToggle = onToggle
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_auto_backup_on_every_change), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            stringResource(if (autoBackupUri != null) R.string.settings_autobackup_linked else R.string.settings_autobackup_pick_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoBackupEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && autoBackupUri == null) {
                                onLaunchAutoBackupPicker()
                            } else {
                                onSetAutoBackupEnabled(enabled)
                            }
                        }
                    )
                }
                if (autoBackupEnabled && autoBackupUri != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { showAutoPassDialog = true }.padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.settings_auto_encrypt_title), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                stringResource(if (autoBackupPassphraseSet) R.string.settings_auto_encrypt_on else R.string.settings_auto_encrypt_off),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { showAutoPassDialog = true }) {
                            Text(stringResource(R.string.common_edit))
                        }
                    }
                }
                OutlinedButton(
                    onClick = { onLaunchAutoBackupPicker() },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(if (autoBackupUri == null) R.string.settings_choose_backup_file else R.string.settings_change_backup_file)) }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onShowEncryptPrompt() },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.settings_save_backup)) }
                    OutlinedButton(
                        onClick = { onLaunchRestorePicker() },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.settings_restore_backup)) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onLaunchCsvImportPicker() },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.settings_import_csv)) }
                    OutlinedButton(
                        onClick = {
                            val csv = onGetCsvExport()
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.settings_csv_subject, profile.name))
                                putExtra(Intent.EXTRA_TEXT, csv)
                            }
                            context.startActivity(Intent.createChooser(intent, context.getString(R.string.settings_csv_chooser)))
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.settings_export_csv)) }
                }
                Text(
                    stringResource(R.string.settings_backup_tip),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (autoBackupEnabled && autoBackupUri != null) {
                    val lastText = if (lastBackupMs > 0L) {
                        stringResource(R.string.settings_last_autobackup, java.text.DateFormat.getDateTimeInstance().format(java.util.Date(lastBackupMs)))
                    } else stringResource(R.string.settings_no_autobackup_yet)
                    Text(lastText, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    lastBackupError?.let {
                        Text(
                            stringResource(R.string.settings_autobackup_failed, it),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                backupStatus?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                OutlinedButton(
                    onClick = { onShowPdfRangeDialog() },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.settings_export_pdf_report)) }
            }
    if (showAutoPassDialog) {
        var pass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAutoPassDialog = false },
            title = { Text(stringResource(R.string.settings_auto_encrypt_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.settings_auto_encrypt_hint), style = MaterialTheme.typography.bodySmall)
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
                    onSetAutoBackupPassphrase(pass.takeIf { it.isNotEmpty() })
                    showAutoPassDialog = false
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showAutoPassDialog = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SecuritySettingsSection(
    expanded: Boolean,
    onToggle: () -> Unit,
    context: Context,
    appLockEnabled: Boolean,
    onSetAppLockEnabled: (Boolean) -> Unit
) {
    FolderCard(
        title = stringResource(R.string.settings_security),
        subtitle = if (appLockEnabled) stringResource(R.string.settings_app_lock) else stringResource(R.string.lock_grace_none),
        expanded = expanded,
        onToggle = onToggle
    ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_app_lock), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            stringResource(R.string.settings_app_lock_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = appLockEnabled, onCheckedChange = onSetAppLockEnabled)
                }
                if (appLockEnabled) {
                    var graceMs by remember { mutableStateOf(com.carcoststats.app.platform.security.AppLock.graceMs(context)) }
                    Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                        Text(stringResource(R.string.lock_grace_title), style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                0L to R.string.lock_grace_none,
                                30_000L to R.string.lock_grace_30s,
                                120_000L to R.string.lock_grace_2m,
                                300_000L to R.string.lock_grace_5m
                            ).forEach { (ms, label) ->
                                FilterChip(
                                    selected = graceMs == ms,
                                    onClick = {
                                        graceMs = ms
                                        com.carcoststats.app.platform.security.AppLock.setGraceMs(context, ms)
                                    },
                                    label = { Text(stringResource(label)) }
                                )
                            }
                        }
                    }
                }
            }
}

@Composable
internal fun AndroidAutoSettingsSection(
    expanded: Boolean,
    onToggle: () -> Unit,
    context: Context
) {
            FolderCard(
                title = stringResource(R.string.settings_android_auto_help),
                subtitle = stringResource(R.string.settings_app_not_showing_on_the_car_screen),
                expanded = expanded,
                onToggle = onToggle
            ) {
                val steps = listOf(
                    stringResource(R.string.settings_auto_step_1),
                    stringResource(R.string.settings_auto_step_2),
                    stringResource(R.string.settings_auto_step_3),
                    stringResource(R.string.settings_auto_step_4),
                    stringResource(R.string.settings_auto_step_5),
                    stringResource(R.string.settings_auto_step_6),
                    stringResource(R.string.settings_auto_step_7),
                    stringResource(R.string.settings_auto_step_8),
                    stringResource(R.string.settings_auto_readonly_note)
                )
                steps.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }

                val autoVersion = remember { com.carcoststats.app.platform.auto.AutoCompat.androidAutoVersion(context) }
                Text(
                    if (autoVersion != null) stringResource(R.string.auto_status_found, autoVersion)
                    else stringResource(R.string.auto_status_not_found),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                var allowAllHosts by remember { mutableStateOf(com.carcoststats.app.platform.auto.AutoCompat.allowAllHosts(context)) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.auto_allow_any_host), style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(R.string.auto_allow_any_host_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = allowAllHosts,
                        onCheckedChange = {
                            allowAllHosts = it
                            com.carcoststats.app.platform.auto.AutoCompat.setAllowAllHosts(context, it)
                        }
                    )
                }
                OutlinedButton(
                    onClick = {
                        val pkg = com.carcoststats.app.platform.auto.AutoCompat.ANDROID_AUTO_PACKAGE
                        val pm = context.packageManager
                        val candidates = listOfNotNull(
                            pm.getLaunchIntentForPackage(pkg),
                            android.content.Intent("com.google.android.projection.gearhead.SETTINGS").setPackage(pkg)
                                .takeIf { it.resolveActivity(pm) != null },
                            if (autoVersion != null) {
                                android.content.Intent(
                                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    android.net.Uri.fromParts("package", pkg, null)
                                )
                            } else null,
                            android.content.Intent(android.provider.Settings.ACTION_SETTINGS)
                        )
                        candidates.firstOrNull()?.let { intent ->
                            runCatching { context.startActivity(intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.auto_open_android_auto)) }
            }
}

@Composable
internal fun BudgetSettingsSection(
    expanded: Boolean,
    onToggle: () -> Unit,
    context: Context,
    currencySymbol: String,
    fuelLogs: List<FuelLog>,
    expenseLogs: List<ExpenseLog>,
    monthlyBudget: Double,
    fuelBudget: Double,
    expensesBudget: Double,
    subcategoryBudgets: Map<ExpenseCategory, Double>,
    onSaveMonthlyBudget: (Double) -> Unit,
    onSaveFuelBudget: (Double) -> Unit,
    onSaveExpensesBudget: (Double) -> Unit,
    onSaveSubcategoryBudget: (ExpenseCategory, Double) -> Unit,
    newVehiclePlan: NewVehicleBudgetPlan,
    onSaveNewVehiclePlan: (NewVehicleBudgetPlan) -> Unit
) {
    val thisMonth = remember { java.time.YearMonth.now().toString() }
    val overview = remember(fuelLogs, expenseLogs, monthlyBudget, fuelBudget, expensesBudget, subcategoryBudgets, thisMonth) {
        computeBudgetOverview(fuelLogs, expenseLogs, monthlyBudget, fuelBudget, expensesBudget, subcategoryBudgets, thisMonth)
    }
    fun fmt(v: Double) = if (v > 0.0) (if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()) else ""

    var totalText by remember(monthlyBudget) { mutableStateOf(fmt(monthlyBudget)) }
    var fuelText by remember(fuelBudget) { mutableStateOf(fmt(fuelBudget)) }
    var expText by remember(expensesBudget) { mutableStateOf(fmt(expensesBudget)) }
    var subDrafts by remember(subcategoryBudgets) {
        mutableStateOf(ExpenseCategory.entries.associateWith { fmt(subcategoryBudgets[it] ?: 0.0) })
    }
    var expandSubcategories by remember { mutableStateOf(false) }

    var nvEnabled by remember(newVehiclePlan.enabled) { mutableStateOf(newVehiclePlan.enabled) }
    var nvPrice by remember(newVehiclePlan.vehiclePrice) { mutableStateOf(fmt(newVehiclePlan.vehiclePrice)) }
    var nvDown by remember(newVehiclePlan.downPayment) { mutableStateOf(fmt(newVehiclePlan.downPayment)) }
    var nvEmi by remember(newVehiclePlan.monthlyEmi) { mutableStateOf(fmt(newVehiclePlan.monthlyEmi)) }
    var nvFuel by remember(newVehiclePlan.monthlyFuel) { mutableStateOf(fmt(newVehiclePlan.monthlyFuel)) }
    var nvExp by remember(newVehiclePlan.monthlyExpenses) { mutableStateOf(fmt(newVehiclePlan.monthlyExpenses)) }
    var nvMonths by remember(newVehiclePlan.horizonMonths) { mutableStateOf(newVehiclePlan.horizonMonths.toString()) }

    FolderCard(
        title = stringResource(R.string.budget_settings_title),
        subtitle = stringResource(R.string.budget_settings_subtitle),
        expanded = expanded,
        onToggle = onToggle
    ) {
        OutlinedTextField(
            value = totalText,
            onValueChange = { totalText = it.filter { c -> c.isDigit() || c == '.' } },
            label = { Text(stringResource(R.string.budget_monthly_total_label, currencySymbol)) },
            placeholder = { Text(stringResource(R.string.budget_none_placeholder)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = fuelText,
            onValueChange = { fuelText = it.filter { c -> c.isDigit() || c == '.' } },
            label = { Text(stringResource(R.string.budget_fuel_label, currencySymbol)) },
            placeholder = { Text(stringResource(R.string.budget_none_placeholder)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        if (overview.fuelBudget > 0.0) {
            Text(
                stringResource(R.string.budget_category_spent, formatCurrency(overview.fuelSpent, currencySymbol), formatCurrency(overview.fuelBudget, currencySymbol)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LinearProgressIndicator(
                progress = { overview.fuelFraction.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(5.dp)
            )
        }

        OutlinedTextField(
            value = expText,
            onValueChange = { expText = it.filter { c -> c.isDigit() || c == '.' } },
            label = { Text(stringResource(R.string.budget_expenses_label, currencySymbol)) },
            placeholder = { Text(stringResource(R.string.budget_none_placeholder)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        if (overview.expensesBudget > 0.0) {
            Text(
                stringResource(R.string.budget_category_spent, formatCurrency(overview.expensesSpent, currencySymbol), formatCurrency(overview.expensesBudget, currencySymbol)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LinearProgressIndicator(
                progress = { overview.expensesFraction.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(5.dp)
            )
        }

        TextButton(onClick = { expandSubcategories = !expandSubcategories }) {
            Text(stringResource(R.string.budget_expense_subcategories) + if (expandSubcategories) " ▲" else " ▼")
        }
        if (expandSubcategories) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                overview.subcategoryStatuses.forEach { st ->
                    OutlinedTextField(
                        value = subDrafts[st.category].orEmpty(),
                        onValueChange = { v -> subDrafts = subDrafts + (st.category to v.filter { c -> c.isDigit() || c == '.' }) },
                        label = { Text("${st.category.label} ($currencySymbol) • ${formatCurrency(st.spent, currencySymbol)}") },
                        placeholder = { Text(stringResource(R.string.budget_none_placeholder)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Button(
            onClick = {
                onSaveMonthlyBudget(totalText.toDoubleOrNull() ?: 0.0)
                onSaveFuelBudget(fuelText.toDoubleOrNull() ?: 0.0)
                onSaveExpensesBudget(expText.toDoubleOrNull() ?: 0.0)
                ExpenseCategory.entries.forEach { cat ->
                    onSaveSubcategoryBudget(cat, subDrafts[cat]?.toDoubleOrNull() ?: 0.0)
                }
                Toast.makeText(context, context.getString(R.string.budget_saved_toast), Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.common_save)) }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.budget_new_vehicle_toggle), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.budget_new_vehicle_sub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = nvEnabled, onCheckedChange = { nvEnabled = it })
        }

        if (nvEnabled) {
            val draftPlan = NewVehicleBudgetPlan(
                enabled = true,
                vehiclePrice = nvPrice.toDoubleOrNull() ?: 0.0,
                downPayment = nvDown.toDoubleOrNull() ?: 0.0,
                monthlyEmi = nvEmi.toDoubleOrNull() ?: 0.0,
                monthlyFuel = nvFuel.toDoubleOrNull() ?: 0.0,
                monthlyExpenses = nvExp.toDoubleOrNull() ?: 0.0,
                horizonMonths = (nvMonths.toIntOrNull() ?: 12).coerceAtLeast(1)
            )
            val summary = planNewVehicleBudget(draftPlan)
            OutlinedTextField(
                value = nvPrice,
                onValueChange = { nvPrice = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text(stringResource(R.string.budget_nv_price, currencySymbol)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = nvDown,
                onValueChange = { nvDown = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text(stringResource(R.string.budget_nv_down_payment, currencySymbol)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = nvEmi,
                onValueChange = { nvEmi = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text(stringResource(R.string.budget_nv_emi, currencySymbol)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = nvFuel,
                    onValueChange = { nvFuel = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text(stringResource(R.string.budget_nv_fuel, currencySymbol)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = nvExp,
                    onValueChange = { nvExp = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text(stringResource(R.string.budget_nv_expenses, currencySymbol)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = nvMonths,
                onValueChange = { nvMonths = it.filter(Char::isDigit) },
                label = { Text(stringResource(R.string.budget_nv_horizon_months)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.budget_nv_monthly_ownership, formatCurrency(summary.monthlyOwnershipSpend, currencySymbol)), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.budget_nv_monthly_savings, formatCurrency(summary.monthlySavingsForDownPayment, currencySymbol)), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.budget_nv_total_target, formatCurrency(summary.totalMonthlyTarget, currencySymbol)), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
            }
            OutlinedButton(
                onClick = {
                    onSaveNewVehiclePlan(draftPlan)
                    Toast.makeText(context, context.getString(R.string.budget_nv_saved_toast), Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.common_save)) }
        } else if (newVehiclePlan.enabled) {
            OutlinedButton(
                onClick = { onSaveNewVehiclePlan(newVehiclePlan.copy(enabled = false)) },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.common_save)) }
        }
    }
}
