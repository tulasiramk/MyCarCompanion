package com.carcoststats.app.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import com.carcoststats.app.ui.common.BrandLogo
import com.carcoststats.app.ui.common.formatKm
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.carcoststats.app.R

/**
 * Primary card container with crisp light-mode separation (elevated white surface + subtle hairline border
 * against the soft neutral canvas) and clean dark-mode tonal surface.
 * Optional [accent] draws a thin coloured edge on the left (used for reminder urgency).
 */
@Composable
fun FlatCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(AppRadius.Card),
    accent: Color = Color.Unspecified,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = MaterialTheme.semanticColors.isDark
    Card(
        modifier = modifier,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 0.5.dp),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.45f else 0.75f)
        )
    ) {
        Column(
            modifier = if (accent != Color.Unspecified) {
                Modifier.drawBehind { drawRect(accent, size = Size(4.dp.toPx(), size.height)) }
            } else Modifier,
            content = content
        )
    }
}

/** Soft tinted summary card shared by the Fuel, Service and Reminders screens. */
@Composable
fun SummaryCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(AppRadius.LargeCard),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        ),
        content = content
    )
}

/** Compact pill-style segmented control with consistent input-track surface. */
@Composable
fun SegmentedTabs(
    titles: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        titles.forEachIndexed { i, title ->
            val selected = i == selectedIndex
            Surface(
                onClick = { onSelect(i) },
                shape = RoundedCornerShape(10.dp),
                color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                border = if (selected) {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                } else null,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier.padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

enum class SemanticTone { NEUTRAL, HEALTHY, WARNING, CRITICAL, ACCENT }

/** Compact status pill that pairs clear text and optional icon with semantic container colours. */
@Composable
fun StatusBadge(
    text: String,
    tone: SemanticTone = SemanticTone.NEUTRAL,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    val sem = MaterialTheme.semanticColors
    val (bg, fg) = when (tone) {
        SemanticTone.NEUTRAL -> sem.neutralContainer to sem.onNeutralContainer
        SemanticTone.HEALTHY -> sem.healthyContainer to sem.onHealthyContainer
        SemanticTone.WARNING -> sem.warningContainer to sem.onWarningContainer
        SemanticTone.CRITICAL -> sem.criticalContainer to sem.onCriticalContainer
        SemanticTone.ACCENT -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(13.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Consistent section header with optional right-aligned action. */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** Consistent clickable attachment icon button used across Fuel, Costs, and Timeline cards. */
@Composable
fun AttachmentActionButton(
    onClick: () -> Unit,
    contentDescription: String = stringResource(R.string.common_open_attachment),
    modifier: Modifier = Modifier
) {
    IconButton(onClick = onClick, modifier = modifier.size(48.dp)) {
        Icon(
            imageVector = Icons.Default.AttachFile,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
    }
}

/** Optional per-vehicle summary shown inside the vehicle switcher dropdown. */
data class VehicleSwitcherMeta(
    val odometerKm: Int = 0,
    val overdueCount: Int = 0
)

/** Widest a screen's content grows before it is centred (keeps tablets / foldables readable). */
val MaxContentWidth = 720.dp

/**
 * Compact active-vehicle picker: supports both the Home capsule (showing registration number,
 * vehicle name, and dropdown arrow) and the compact top-bar button.
 */
@Composable
fun VehicleSwitcher(
    vehicles: List<com.carcoststats.app.data.model.CarProfile>,
    activeVehicleId: Long,
    onSwitch: (Long) -> Unit,
    modifier: Modifier = Modifier,
    onManage: (() -> Unit)? = null,
    capsuleMode: Boolean = false,
    vehicleMeta: Map<Long, VehicleSwitcherMeta> = emptyMap()
) {
    var open by remember { mutableStateOf(false) }
    val active = vehicles.firstOrNull { it.id == activeVehicleId } ?: vehicles.firstOrNull()
    Box(modifier = modifier) {
        if (capsuleMode) {
            Surface(
                onClick = { open = true },
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BrandLogo(vehicleName = active?.name.orEmpty(), make = active?.make.orEmpty(), size = 24.dp)
                    Column(modifier = Modifier.widthIn(max = 220.dp)) {
                        val reg = active?.registrationNumber?.trim().orEmpty()
                        val name = active?.name?.ifBlank { stringResource(R.string.auto_default_car_name) } ?: stringResource(R.string.fuel_default_vehicle)
                        Text(
                            if (reg.isNotBlank()) reg else name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val odo = active?.let { vehicleMeta[it.id]?.odometerKm }?.takeIf { it > 0 }
                        val second = listOfNotNull(name.takeIf { reg.isNotBlank() }, odo?.let { formatKm(it) }).joinToString(" \u2022 ")
                        if (second.isNotBlank()) {
                            Text(
                                second,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        Icons.Default.ArrowDropDown,
                        contentDescription = stringResource(R.string.common_switch_vehicle),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            TextButton(onClick = { open = true }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                BrandLogo(vehicleName = active?.name.orEmpty(), make = active?.make.orEmpty(), size = 22.dp)
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.widthIn(max = 120.dp)) {
                    Text(
                        active?.name?.ifBlank { stringResource(R.string.auto_default_car_name) } ?: stringResource(R.string.fuel_default_vehicle),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge
                    )
                    val odo = active?.let { vehicleMeta[it.id]?.odometerKm }?.takeIf { it > 0 }
                    if (odo != null) {
                        Text(
                            formatKm(odo),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(Icons.Default.ArrowDropDown, contentDescription = stringResource(R.string.common_switch_vehicle))
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            vehicles.forEach { v ->
                val meta = vehicleMeta[v.id]
                DropdownMenuItem(
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(v.name.ifBlank { stringResource(R.string.auto_default_car_name) }, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            val subParts = buildList {
                                if (v.registrationNumber.isNotBlank()) add(v.registrationNumber)
                                if (meta != null && meta.odometerKm > 0) add(formatKm(meta.odometerKm))
                                if (meta != null && meta.overdueCount > 0) add(stringResource(R.string.home_overdue_count, meta.overdueCount))
                            }
                            if (subParts.isNotEmpty()) {
                                Text(
                                    subParts.joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (meta != null && meta.overdueCount > 0) MaterialTheme.semanticColors.critical
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    leadingIcon = { BrandLogo(vehicleName = v.name, make = v.make, size = 24.dp) },
                    trailingIcon = {
                        if (v.id == activeVehicleId) Icon(Icons.Default.Check, contentDescription = stringResource(R.string.common_active))
                    },
                    onClick = {
                        open = false
                        if (v.id != activeVehicleId) onSwitch(v.id)
                    }
                )
            }
            if (onManage != null) {
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.common_manage_vehicles)) },
                    onClick = { open = false; onManage() }
                )
            }
        }
    }
}

/**
 * Swipe a row left to ask for it to be deleted. The row always springs back: the caller shows its usual
 * confirmation dialog (and the existing undo), so a stray swipe can never delete anything by itself.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeToDeleteRow(
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) onRequestDelete()
            false
        }
    )
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 2.dp)
                    .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(14.dp))
                    .padding(end = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = stringResource(R.string.common_delete),
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    ) { content() }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
        }
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Button(onClick = onAction) { Text(actionLabel) }
        }
        if (secondaryActionLabel != null && onSecondaryAction != null) {
            OutlinedButton(onClick = onSecondaryAction) { Text(secondaryActionLabel) }
        }
    }
}
