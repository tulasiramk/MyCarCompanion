package com.carcoststats.app.ui.vehicle.components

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
