package com.carcoststats.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carcoststats.app.data.ExpenseCategory

// ---- Brand colours (names kept so existing screens keep compiling) ----
val SlatePrimary = Color(0xFF1E4FA3)
val SlateOnPrimary = Color(0xFFFFFFFF)
val TealSecondary = Color(0xFF0D9488)
val AmberAccent = Color(0xFFF59E0B)
val CoralRepair = Color(0xFFEF4444)
val IndigoSpares = Color(0xFF6366F1)
val SurfaceLight = Color(0xFFF6F8FB)
val CardLight = Color(0xFFFFFFFF)

/** Single source of truth for expense-category colours (soft, evenly spaced palette). */
object CategoryColors {
    val Service = Color(0xFF3B82F6)
    val Maintenance = Color(0xFF06B6D4)
    val Spares = Color(0xFF6366F1)
    val Repair = Color(0xFFEF4444)
    val Accessories = Color(0xFF8B5CF6)
    val Insurance = Color(0xFF14B8A6)
    val Toll = Color(0xFFF59E0B)
    val Parking = Color(0xFF84CC16)
    val Fines = Color(0xFFDB2777)
    val Food = Color(0xFFF97316)
    val Accommodation = Color(0xFF0EA5E9)
    val Other = Color(0xFF94A3B8)
    val EmiInterest = Color(0xFF64748B)

    fun of(cat: ExpenseCategory): Color = when (cat) {
        ExpenseCategory.SERVICE -> Service
        ExpenseCategory.MAINTENANCE -> Maintenance
        ExpenseCategory.SPARES -> Spares
        ExpenseCategory.REPAIR -> Repair
        ExpenseCategory.ACCESSORIES -> Accessories
        ExpenseCategory.INSURANCE -> Insurance
        ExpenseCategory.TOLL -> Toll
        ExpenseCategory.PARKING -> Parking
        ExpenseCategory.FINES -> Fines
        ExpenseCategory.FOOD -> Food
        ExpenseCategory.ACCOMMODATION -> Accommodation
        ExpenseCategory.OTHER -> Other
    }
}

private val LightColors = lightColorScheme(
    primary = SlatePrimary,
    onPrimary = SlateOnPrimary,
    primaryContainer = Color(0xFFE3ECFA),
    onPrimaryContainer = Color(0xFF0F2B57),
    secondary = TealSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD9F5F1),
    onSecondaryContainer = Color(0xFF064E49),
    tertiary = AmberAccent,
    background = SurfaceLight,
    onBackground = Color(0xFF0F172A),
    surface = CardLight,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF1F5F9),
    surfaceContainerHigh = Color(0xFFE9EEF4),
    surfaceContainerHighest = Color(0xFFE2E8F0),
    surfaceVariant = Color(0xFFEEF2F7),
    onSurface = Color(0xFF111827),
    onSurfaceVariant = Color(0xFF5B6778),
    outline = Color(0xFF94A3B8),
    outlineVariant = Color(0xFFE2E8F0)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8DB4F5),
    onPrimary = Color(0xFF0B2250),
    primaryContainer = Color(0xFF1B3A6B),
    onPrimaryContainer = Color(0xFFDCE8FB),
    secondary = Color(0xFF5EEAD4),
    onSecondary = Color(0xFF064E49),
    tertiary = Color(0xFFFBBF24),
    background = Color(0xFF0B1220),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF131C2E),
    surfaceContainerLowest = Color(0xFF0B1220),
    surfaceContainerLow = Color(0xFF131C2E),
    surfaceContainer = Color(0xFF172236),
    surfaceContainerHigh = Color(0xFF1F2C44),
    surfaceContainerHighest = Color(0xFF2A3956),
    surfaceVariant = Color(0xFF1F2C44),
    onSurface = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFFB4C0D0),
    outline = Color(0xFF64748B),
    outlineVariant = Color(0xFF2A3956)
)

private val AppTypography = Typography(
    headlineLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 40.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, lineHeight = 34.sp, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = 0.1.sp),
    titleSmall = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.3.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.3.sp)
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CarCostStatsTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
