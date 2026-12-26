package com.faresblur.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.faresblur.app.settings.ThemeVariant

/**
 * BLACK + ELECTRIC BLUE cybersecurity identity.
 *
 * Values come straight from the product specification; [FaresPalette] exposes
 * them to components so the palette can never drift between screens.
 */
data class FaresPalette(
    val background: Color,
    val backgroundElevated: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val accent: Color,
    val accentSecondary: Color,
    val accentSoft: Color,
    val accentDeep: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val border: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
)

// Palette sampled from the FARES BLUR logo artwork
// (assets/brand/logo-source.jpg): the glowing winged "F" is electric blue
// (#2693FF core, #54C8FF sky edge, #A5DCFF ice highlight, #0A44B8 deep navy)
// on a pure-black void with deep-navy smoke. Keep in sync with the website
// tokens in index.html and with res/values/colors.xml.
val OledPalette = FaresPalette(
    background = Color(0xFF000000),
    backgroundElevated = Color(0xFF030B1D),
    surface = Color(0xFF06142C),
    surfaceHigh = Color(0xFF0A1E40),
    accent = Color(0xFF2693FF),
    accentSecondary = Color(0xFF54C8FF),
    accentSoft = Color(0xFFA5DCFF),
    accentDeep = Color(0xFF0A44B8),
    textPrimary = Color(0xFFF4F7FC),
    textSecondary = Color(0xFF97A2B6),
    border = Color(0xFF16305E),
    success = Color(0xFF2BD9A0),
    warning = Color(0xFFF5BC4C),
    danger = Color(0xFFFF5F72),
)

val MidnightPalette = OledPalette.copy(
    background = Color(0xFF01040F),
    backgroundElevated = Color(0xFF050E24),
    surface = Color(0xFF081A36),
    surfaceHigh = Color(0xFF0D2547),
)

val LocalFaresPalette = staticCompositionLocalOf { OledPalette }

private val FaresTypography = Typography(
    displayMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 47.sp,
        letterSpacing = (-0.6).sp,
    ),
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.3).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 23.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.2).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 19.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 25.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.5.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.5.sp,
    ),
)

private val FaresShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun FaresTheme(
    variant: ThemeVariant = ThemeVariant.OLED,
    rtl: Boolean = true,
    content: @Composable () -> Unit,
) {
    val palette = if (variant == ThemeVariant.OLED) OledPalette else MidnightPalette
    val scheme = darkColorScheme(
        primary = palette.accent,
        onPrimary = Color.White,
        primaryContainer = palette.accent.copy(alpha = 0.18f),
        onPrimaryContainer = palette.textPrimary,
        secondary = palette.accentSecondary,
        onSecondary = palette.background,
        tertiary = palette.accentSoft,
        tertiaryContainer = palette.accent.copy(alpha = 0.14f),
        background = palette.background,
        onBackground = palette.textPrimary,
        surface = palette.surface,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.surfaceHigh,
        onSurfaceVariant = palette.textSecondary,
        surfaceContainer = palette.surface,
        surfaceContainerHigh = palette.surfaceHigh,
        surfaceContainerHighest = palette.surfaceHigh.copy(alpha = 0.92f),
        outline = palette.border,
        outlineVariant = palette.border.copy(alpha = 0.7f),
        error = palette.danger,
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.setDecorFitsSystemWindows(window, false)
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            // Light icons: the bars float over our dark surfaces, so the
            // default dark glyphs would be invisible against the background.
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = false
            insetsController.isAppearanceLightNavigationBars = false
        }
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
        LocalFaresPalette provides palette,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = FaresTypography,
            shapes = FaresShapes,
            content = content,
        )
    }
}

/** Convenience accessor used by every screen. */
val faresPalette: FaresPalette
    @Composable get() = LocalFaresPalette.current
