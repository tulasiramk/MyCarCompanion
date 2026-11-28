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
val SurfaceLight = Color(0xFFEEF2F6)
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
    onBackground = Color(0xFF0F172A),
    surface = CardLight,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = CardLight,
    surfaceContainer = Color(0xFFF8FAFC),
    surfaceContainerHigh = Color(0xFFE2E8F0),
    surfaceContainerHighest = Color(0xFFE2E8F0),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurface = Color(0xFF111827),
    onSurfaceVariant = Color(0xFF475569),
    outlineVariant = Color(0xFFCBD5E1)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF93C5FD),
    onPrimary = Color(0xFF0D213B),
    primaryContainer = Color(0xFF1E3A5F),
    onPrimaryContainer = Color(0xFFD6E4F5),
    secondary = Color(0xFF5EEAD4),
    onSecondary = Color(0xFF064E49),
    tertiary = Color(0xFFFBBF24),
    background = Color(0xFF090E1A),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF1A253B),
    surfaceContainerLowest = Color(0xFF0F172A),
    surfaceContainerLow = Color(0xFF1A253B),
    surfaceContainer = Color(0xFF1E293B),
    surfaceContainerHigh = Color(0xFF28354D),
    surfaceContainerHighest = Color(0xFF334155),
    surfaceVariant = Color(0xFF28354D),
    onSurface = Color(0xFFF8FAFC),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFF334155)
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
