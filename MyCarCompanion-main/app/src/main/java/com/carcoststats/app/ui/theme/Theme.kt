package com.carcoststats.app.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carcoststats.app.data.model.AppColorScheme
import com.carcoststats.app.data.model.AppTextSize
import com.carcoststats.app.data.model.ExpenseCategory

// ---- Brand colours (names kept so existing screens keep compiling) ----
val SlatePrimary = Color(0xFF1D4ED8)
val SlateOnPrimary = Color(0xFFFFFFFF)
val TealSecondary = Color(0xFF0F766E)
val AmberAccent = Color(0xFFD97706)
val CoralRepair = Color(0xFFDC2626)
val IndigoSpares = Color(0xFF4F46E5)
val SurfaceLight = Color(0xFFF3F6FA)
val CardLight = Color(0xFFFFFFFF)

/** Consistent layout spacing and corner radius tokens across the app. */
object AppSpacing {
    val ScreenHorizontal = 16.dp
    val CardSpacing = 12.dp
    val SectionSpacing = 20.dp
    val CardPadding = 16.dp
    val CompactPadding = 12.dp
}

object AppRadius {
    val Input = 12.dp
    val Button = 14.dp
    val Card = 16.dp
    val LargeCard = 20.dp
}

/** Semantic status colours, independently tuned for light and dark modes. */
@Immutable
data class AppSemanticColors(
    val healthy: Color,
    val healthyContainer: Color,
    val onHealthyContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val critical: Color,
    val criticalContainer: Color,
    val onCriticalContainer: Color,
    val neutralContainer: Color,
    val onNeutralContainer: Color,
    val isDark: Boolean
)

private val LightSemanticColors = AppSemanticColors(
    healthy = Color(0xFF15803D),
    healthyContainer = Color(0xFFDCFCE7),
    onHealthyContainer = Color(0xFF14532D),
    warning = Color(0xFFB45309),
    warningContainer = Color(0xFFFEF3C7),
    onWarningContainer = Color(0xFF78350F),
    critical = Color(0xFFDC2626),
    criticalContainer = Color(0xFFFEE2E2),
    onCriticalContainer = Color(0xFF7F1D1D),
    neutralContainer = Color(0xFFEEF2F7),
    onNeutralContainer = Color(0xFF334155),
    isDark = false
)

private val DarkSemanticColors = AppSemanticColors(
    healthy = Color(0xFF4ADE80),
    healthyContainer = Color(0xFF132E21),
    onHealthyContainer = Color(0xFFBBF7D0),
    warning = Color(0xFFFBBF24),
    warningContainer = Color(0xFF332510),
    onWarningContainer = Color(0xFFFDE68A),
    critical = Color(0xFFF87171),
    criticalContainer = Color(0xFF3B181C),
    onCriticalContainer = Color(0xFFFECACA),
    neutralContainer = Color(0xFF1E293B),
    onNeutralContainer = Color(0xFFCBD5E1),
    isDark = true
)

val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }

val MaterialTheme.semanticColors: AppSemanticColors
    @Composable
    get() = LocalSemanticColors.current

/** Single source of truth for expense-category colours (soft, evenly spaced palette). */
object CategoryColors {
    val Service = Color(0xFF2563EB)
    val Maintenance = Color(0xFF0891B2)
    val Spares = Color(0xFF4F46E5)
    val Repair = Color(0xFFDC2626)
    val Accessories = Color(0xFF7C3AED)
    val Insurance = Color(0xFF0D9488)
    val Toll = Color(0xFFD97706)
    val Parking = Color(0xFF65A30D)
    val Fines = Color(0xFFDB2777)
    val Food = Color(0xFFEA580C)
    val Accommodation = Color(0xFF0284C7)
    val Other = Color(0xFF64748B)
    val EmiInterest = Color(0xFF475569)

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
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = TealSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF115E59),
    tertiary = AmberAccent,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    background = SurfaceLight,
    onBackground = Color(0xFF0F172A),
    surface = CardLight,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFEEF2F7),
    surfaceContainerHigh = Color(0xFFE4EAF2),
    surfaceContainerHighest = Color(0xFFD9E2EC),
    surfaceVariant = Color(0xFFEDF1F7),
    onSurface = Color(0xFF111827),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFF64748B),
    outlineVariant = Color(0xFFDCE3EE),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF93C5FD),
    onPrimary = Color(0xFF0F2557),
    primaryContainer = Color(0xFF1E3A6E),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF5EEAD4),
    onSecondary = Color(0xFF064E49),
    secondaryContainer = Color(0xFF134E4A),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF451A03),
    tertiaryContainer = Color(0xFF452A0D),
    onTertiaryContainer = Color(0xFFFEF3C7),
    background = Color(0xFF0B1220),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF131C2E),
    surfaceContainerLowest = Color(0xFF0B1220),
    surfaceContainerLow = Color(0xFF162033),
    surfaceContainer = Color(0xFF1A253B),
    surfaceContainerHigh = Color(0xFF212E47),
    surfaceContainerHighest = Color(0xFF2B3A57),
    surfaceVariant = Color(0xFF1F2C44),
    onSurface = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFFB4C0D0),
    outline = Color(0xFF64748B),
    outlineVariant = Color(0xFF2A3956),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF451A1E),
    onErrorContainer = Color(0xFFFECACA)
)

private fun appTypography(textSize: AppTextSize): Typography {
    val s = textSize.scale
    return Typography(
        headlineLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = (30f * s).sp, lineHeight = (38f * s).sp, letterSpacing = (-0.5).sp, fontFeatureSettings = "tnum"),
        headlineMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = (24f * s).sp, lineHeight = (32f * s).sp, letterSpacing = (-0.3).sp, fontFeatureSettings = "tnum"),
        headlineSmall = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = (20f * s).sp, lineHeight = (26f * s).sp, letterSpacing = (-0.2).sp, fontFeatureSettings = "tnum"),
        titleLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = (20f * s).sp, lineHeight = (26f * s).sp),
        titleMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = (17f * s).sp, lineHeight = (23f * s).sp, letterSpacing = 0.1.sp),
        titleSmall = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = (15f * s).sp, lineHeight = (21f * s).sp, letterSpacing = 0.1.sp, fontFeatureSettings = "tnum"),
        bodyLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal, fontSize = (15.5f * s).sp, lineHeight = (22f * s).sp),
        bodyMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal, fontSize = (14.5f * s).sp, lineHeight = (21f * s).sp, fontFeatureSettings = "tnum"),
        bodySmall = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal, fontSize = (13f * s).sp, lineHeight = (18f * s).sp, fontFeatureSettings = "tnum"),
        labelLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = (14f * s).sp, lineHeight = (20f * s).sp),
        labelMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = (12.5f * s).sp, lineHeight = (17f * s).sp, letterSpacing = 0.25.sp),
        labelSmall = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = (11.5f * s).sp, lineHeight = (15f * s).sp, letterSpacing = 0.25.sp, fontFeatureSettings = "tnum")
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(AppRadius.Input),
    medium = RoundedCornerShape(AppRadius.Card),
    large = RoundedCornerShape(AppRadius.LargeCard),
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
    val semantics = if (darkTheme) DarkSemanticColors else LightSemanticColors
    CompositionLocalProvider(LocalSemanticColors provides semantics) {
        MaterialTheme(
            colorScheme = resolvedScheme,
            typography = appTypography(textSize),
            shapes = AppShapes,
            content = content
        )
    }
}
