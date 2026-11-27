package com.carcoststats.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val SlatePrimary = Color(0xFF1E3A5F)
val SlateOnPrimary = Color(0xFFFFFFFF)
val TealSecondary = Color(0xFF0F766E)
val AmberAccent = Color(0xFFD97706)
val CoralRepair = Color(0xFFDC2626)
val IndigoSpares = Color(0xFF4F46E5)
val SurfaceLight = Color(0xFFF6F8FA)
val CardLight = Color(0xFFFFFFFF)

private val LightColors = lightColorScheme(
    primary = SlatePrimary,
    onPrimary = SlateOnPrimary,
    primaryContainer = Color(0xFFD6E4F5),
    onPrimaryContainer = Color(0xFF0D213B),
    secondary = TealSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF064E49),
    tertiary = AmberAccent,
    background = SurfaceLight,
    surface = CardLight,
    surfaceVariant = Color(0xFFE9EEF4),
    onSurface = Color(0xFF111827),
    onSurfaceVariant = Color(0xFF4B5563)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF93C5FD),
    onPrimary = Color(0xFF0D213B),
    primaryContainer = Color(0xFF1E3A5F),
    onPrimaryContainer = Color(0xFFD6E4F5),
    secondary = Color(0xFF5EEAD4),
    onSecondary = Color(0xFF064E49),
    tertiary = Color(0xFFFBBF24),
    background = Color(0xFF0F172A),
    surface = Color(0xFF1E293B),
    surfaceVariant = Color(0xFF334155),
    onSurface = Color(0xFFF8FAFC),
    onSurfaceVariant = Color(0xFFCBD5E1)
)

@Composable
fun CarCostStatsTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
