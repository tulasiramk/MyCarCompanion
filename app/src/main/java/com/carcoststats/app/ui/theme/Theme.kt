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
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.platform.LocalContext
import com.carcoststats.app.data.AppColorScheme
import com.carcoststats.app.data.AppTextSize
import com.carcoststats.app.data.ExpenseCategory

// ---- Brand colours (names kept so existing screens keep compiling) ----
val SlatePrimary = Color(0xFF263B59)
val SlateOnPrimary = Color(0xFFFFFFFF)
val TealSecondary = Color(0xFF167C78)
val AmberAccent = Color(0xFFD6A64B)
val CoralRepair = Color(0xFFEF4444)
val IndigoSpares = Color(0xFF6366F1)
val SurfaceLight = Color(0xFFF4F5F7)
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
    primaryContainer = Color(0xFFE6EAF0),
    onPrimaryContainer = Color(0xFF1C2D45),
    secondary = TealSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCEFEB),
    onSecondaryContainer = Color(0xFF104B48),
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
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFF94A3B8),
    outlineVariant = Color(0xFFE2E8F0)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFE2BD72),
    onPrimary = Color(0xFF30230B),
    primaryContainer = Color(0xFF4B3B20),
    onPrimaryContainer = Color(0xFFF5E6C6),
    secondary = Color(0xFF75C8BB),
    onSecondary = Color(0xFF064E49),
    tertiary = Color(0xFFE2BD72),
    background = Color(0xFF0D1420),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF151F2D),
    surfaceContainerLowest = Color(0xFF0D1420),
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

private fun appTypography(textSize: AppTextSize): Typography {
    val s = textSize.scale
    return Typography(
        headlineLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = (32f * s).sp, lineHeight = (40f * s).sp, letterSpacing = (-0.5).sp, fontFeatureSettings = "tnum"),
        headlineMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = (26f * s).sp, lineHeight = (34f * s).sp, letterSpacing = (-0.3).sp, fontFeatureSettings = "tnum"),
        titleLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = (22f * s).sp, lineHeight = (28f * s).sp),
        titleMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = (18f * s).sp, lineHeight = (24f * s).sp, letterSpacing = 0.1.sp),
        titleSmall = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = (16f * s).sp, lineHeight = (22f * s).sp, letterSpacing = 0.1.sp, fontFeatureSettings = "tnum"),
        bodyLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal, fontSize = (16f * s).sp, lineHeight = (24f * s).sp),
        bodyMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal, fontSize = (15f * s).sp, lineHeight = (22f * s).sp, fontFeatureSettings = "tnum"),
        bodySmall = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal, fontSize = (13f * s).sp, lineHeight = (19f * s).sp, fontFeatureSettings = "tnum"),
        labelLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = (14f * s).sp, lineHeight = (20f * s).sp),
        labelMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = (13f * s).sp, lineHeight = (18f * s).sp, letterSpacing = 0.3.sp),
        labelSmall = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = (12f * s).sp, lineHeight = (16f * s).sp, letterSpacing = 0.3.sp)
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

fun swatchColorFor(scheme: AppColorScheme): Color = when (scheme) {
    AppColorScheme.SLATE_BLUE -> SlatePrimary
    AppColorScheme.EMERALD -> Color(0xFF059669)
    AppColorScheme.INDIGO -> Color(0xFF4F46E5)
    AppColorScheme.AMBER -> Color(0xFFD97706)
    AppColorScheme.ROSE -> Color(0xFFE11D48)
    AppColorScheme.DYNAMIC -> Color(0xFF64748B)
}

private fun colorSchemeFor(scheme: AppColorScheme, darkTheme: Boolean): ColorScheme {
    val base = if (darkTheme) DarkColors else LightColors
    return when (scheme) {
        AppColorScheme.SLATE_BLUE, AppColorScheme.DYNAMIC -> base
        AppColorScheme.EMERALD -> if (darkTheme) {
            base.copy(
                primary = Color(0xFF6EE7B7),
                onPrimary = Color(0xFF064E3B),
                primaryContainer = Color(0xFF065F46),
                onPrimaryContainer = Color(0xFFD1FAE5),
                secondary = Color(0xFF5EEAD4)
            )
        } else {
            base.copy(
                primary = Color(0xFF059669),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFD1FAE5),
                onPrimaryContainer = Color(0xFF064E3B),
                secondary = Color(0xFF0284C7)
            )
        }
        AppColorScheme.INDIGO -> if (darkTheme) {
            base.copy(
                primary = Color(0xFFA5B4FC),
                onPrimary = Color(0xFF1E1B4B),
                primaryContainer = Color(0xFF312E81),
                onPrimaryContainer = Color(0xFFE0E7FF),
                secondary = Color(0xFF67E8F9)
            )
        } else {
            base.copy(
                primary = Color(0xFF4F46E5),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFE0E7FF),
                onPrimaryContainer = Color(0xFF1E1B4B),
                secondary = Color(0xFF0D9488)
            )
        }
        AppColorScheme.AMBER -> if (darkTheme) {
            base.copy(
                primary = Color(0xFFFCD34D),
                onPrimary = Color(0xFF451A03),
                primaryContainer = Color(0xFF78350F),
                onPrimaryContainer = Color(0xFFFEF3C7),
                secondary = Color(0xFF5EEAD4)
            )
        } else {
            base.copy(
                primary = Color(0xFFB45309),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFEF3C7),
                onPrimaryContainer = Color(0xFF451A03),
                secondary = Color(0xFF0D9488)
            )
        }
        AppColorScheme.ROSE -> if (darkTheme) {
            base.copy(
                primary = Color(0xFFFDA4AF),
                onPrimary = Color(0xFF4C0519),
                primaryContainer = Color(0xFF881337),
                onPrimaryContainer = Color(0xFFFFE4E6),
                secondary = Color(0xFF5EEAD4)
            )
        } else {
            base.copy(
                primary = Color(0xFFE11D48),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFFE4E6),
                onPrimaryContainer = Color(0xFF4C0519),
                secondary = Color(0xFF0D9488)
            )
        }
    }
}

@Composable
fun CarCostStatsTheme(
    darkTheme: Boolean = false,
    colorScheme: AppColorScheme = AppColorScheme.SLATE_BLUE,
    textSize: AppTextSize = AppTextSize.STANDARD,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val resolvedScheme = if (colorScheme == AppColorScheme.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        colorSchemeFor(colorScheme, darkTheme)
    }
    MaterialTheme(
        colorScheme = resolvedScheme,
        typography = appTypography(textSize),
        shapes = AppShapes,
        content = content
    )
}
