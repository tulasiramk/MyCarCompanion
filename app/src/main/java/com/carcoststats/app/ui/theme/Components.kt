package com.carcoststats.app.ui.theme

import androidx.compose.material.icons.filled.Delete
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Flat card used everywhere instead of ElevatedCard: no shadow and no outline, separated from the
 * page only by its surface colour and whitespace (the minimalist look).
 * Optional [accent] draws a thin coloured edge on the left (used for reminder urgency).
 */
@Composable
fun FlatCard(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(16.dp),
    accent: Color = Color.Unspecified,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = null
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
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        content = content
    )
}

/** Compact pill-style segmented control (replaces the underlined TabRow). */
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
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        titles.forEachIndexed { i, title ->
            val selected = i == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
                    .clickable { onSelect(i) }
                    .padding(vertical = 9.dp),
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

/** Widest a screen's content grows before it is centred (keeps tablets / foldables readable). */
val MaxContentWidth = 720.dp

/**
 * Compact active-vehicle picker for the top bar: the current vehicle's name with a drop-down arrow.
 * The menu lists every vehicle (picking one switches the whole app to it) and, when [onManage] is given,
 * ends with a "Manage vehicles" entry. It is shown even with a single vehicle so the way to manage them is always there.
 */
@Composable
fun VehicleSwitcher(
    vehicles: List<com.carcoststats.app.data.CarProfile>,
    activeVehicleId: Long,
    onSwitch: (Long) -> Unit,
    modifier: Modifier = Modifier,
    onManage: (() -> Unit)? = null,
    capsuleMode: Boolean = false
) {
    var open by remember { mutableStateOf(false) }
    val active = vehicles.firstOrNull { it.id == activeVehicleId } ?: vehicles.firstOrNull()
    Box(modifier = modifier) {
        if (capsuleMode) {
            Surface(
                onClick = { open = true },
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Default.DirectionsCar,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Column(modifier = Modifier.widthIn(max = 160.dp)) {
                        Text(
                            active?.name?.ifBlank { "My Car" } ?: "Vehicle",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        val reg = active?.registrationNumber?.trim().orEmpty()
                        if (reg.isNotBlank()) {
                            Text(
                                reg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        Icons.Default.ArrowDropDown,
                        contentDescription = "Switch vehicle",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            TextButton(onClick = { open = true }) {
                Text(
                    active?.name?.ifBlank { "My Car" } ?: "Vehicle",
                    modifier = Modifier.widthIn(max = 104.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge
                )
                Icon(Icons.Default.ArrowDropDown, contentDescription = "Switch vehicle")
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            vehicles.forEach { v ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(v.name.ifBlank { "My Car" }, style = MaterialTheme.typography.bodyLarge)
                            if (v.registrationNumber.isNotBlank()) {
                                Text(
                                    v.registrationNumber,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    leadingIcon = { Icon(Icons.Default.DirectionsCar, contentDescription = null) },
                    trailingIcon = {
                        if (v.id == activeVehicleId) Icon(Icons.Default.Check, contentDescription = "Active")
                    },
                    onClick = {
                        open = false
                        if (v.id != activeVehicleId) onSwitch(v.id)
                    }
                )
            }
            if (onManage != null) {
                androidx.compose.material3.HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("Manage vehicles") },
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
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SwipeToDeleteRow(
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val state = androidx.compose.material3.rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == androidx.compose.material3.SwipeToDismissBoxValue.EndToStart) onRequestDelete()
            false
        }
    )
    androidx.compose.material3.SwipeToDismissBox(
        state = state,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 2.dp)
                    .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(14.dp))
                    .padding(end = 20.dp),
                contentAlignment = androidx.compose.ui.Alignment.CenterEnd
            ) {
                androidx.compose.material3.Icon(
                    androidx.compose.material.icons.Icons.Default.Delete,
                    contentDescription = "Delete",
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    ) { content() }
}
