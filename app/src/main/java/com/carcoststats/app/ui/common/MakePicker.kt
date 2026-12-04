package com.carcoststats.app.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.carcoststats.app.R
import com.carcoststats.app.data.model.VehicleBrands

/**
 * "Make" chooser with a live logo preview. An empty [make] means "detect from the vehicle name",
 * and the field then shows what was detected so the person can see the logo that will be used.
 */
@Composable
fun MakePicker(
    make: String,
    vehicleName: String,
    onMakeChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var open by remember { mutableStateOf(false) }
    val detected = VehicleBrands.resolve(make, vehicleName)
    val shown = when {
        make.isNotBlank() -> detected?.display ?: make
        detected != null -> stringResource(R.string.common_make_auto, detected.display)
        else -> stringResource(R.string.common_make_auto_detect)
    }
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        BrandLogo(vehicleName = vehicleName, make = make, size = 40.dp)
        Box(modifier = Modifier.weight(1f)) {
            OutlinedTextField(
                value = shown,
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                label = { Text(stringResource(R.string.common_make_label)) },
                trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = stringResource(R.string.common_choose_make), modifier = Modifier.size(24.dp)) },
                modifier = Modifier.fillMaxWidth()
            )
            // Transparent layer so a tap anywhere on the read-only field opens the menu
            Box(modifier = Modifier.matchParentSize().clickable { open = true })
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.common_make_auto_detect)) },
                    onClick = { open = false; onMakeChange("") }
                )
                HorizontalDivider()
                VehicleBrands.all.forEach { b ->
                    DropdownMenuItem(
                        text = { Text(b.display) },
                        leadingIcon = { BrandLogo(vehicleName = b.display, make = b.display, size = 24.dp) },
                        onClick = { open = false; onMakeChange(b.display) }
                    )
                }
            }
        }
    }
}
