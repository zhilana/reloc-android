package com.music.bitchord.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppFont

// Reloc darkroom monochrome accent (replaces Apple Music red on badges).
val AccentRed = Color(0xFFE6E6E6)

private val DarkColors = darkColorScheme(
    primary = RelocPalette.White,
    onPrimary = RelocPalette.Void,
    primaryContainer = Color(0xFF202020),
    onPrimaryContainer = RelocPalette.White,
    inversePrimary = RelocPalette.Void,
    secondary = RelocPalette.Silver,
    onSecondary = RelocPalette.Void,
    secondaryContainer = RelocPalette.Elevated,
    onSecondaryContainer = RelocPalette.Ink,
    tertiary = RelocPalette.Ink,
    onTertiary = RelocPalette.Void,
    tertiaryContainer = RelocPalette.Elevated,
    onTertiaryContainer = RelocPalette.Ink,
    background = RelocPalette.Void,
    onBackground = RelocPalette.Ink,
    surface = RelocPalette.Surface,
    onSurface = RelocPalette.Ink,
    surfaceVariant = RelocPalette.Well,
    onSurfaceVariant = RelocPalette.Dim,
    surfaceTint = RelocPalette.Void,
    inverseSurface = RelocPalette.White,
    inverseOnSurface = RelocPalette.Void,
    error = Color(0xFFD8D8D8),
    onError = RelocPalette.Void,
    errorContainer = Color(0xFF242424),
    onErrorContainer = RelocPalette.White,
    surfaceContainerLowest = RelocPalette.Void,
    surfaceContainerLow = RelocPalette.Surface,
    surfaceContainer = RelocPalette.Well,
    surfaceContainerHigh = RelocPalette.Elevated,
    surfaceContainerHighest = Color(0xFF222222),
    outline = RelocPalette.Hairline,
    outlineVariant = Color(0xFF1C1C1C),
    scrim = Color(0xFF000000),
)

private val LightColors = lightColorScheme(
    primary = RelocPalette.Void,
    onPrimary = RelocPalette.White,
    primaryContainer = Color(0xFFE4E4E4),
    onPrimaryContainer = RelocPalette.Void,
    inversePrimary = RelocPalette.White,
    secondary = Color(0xFF3A3A3A),
    onSecondary = RelocPalette.White,
    secondaryContainer = Color(0xFFE8E8E8),
    onSecondaryContainer = RelocPalette.Void,
    tertiary = Color(0xFF262626),
    onTertiary = RelocPalette.White,
    tertiaryContainer = Color(0xFFE8E8E8),
    onTertiaryContainer = RelocPalette.Void,
    background = Color(0xFFF8F8F8),
    onBackground = RelocPalette.Void,
    surface = Color(0xFFF2F2F2),
    onSurface = RelocPalette.Void,
    surfaceVariant = Color(0xFFE8E8E8),
    onSurfaceVariant = Color(0xFF666666),
    surfaceTint = Color(0xFFF2F2F2),
    inverseSurface = RelocPalette.Void,
    inverseOnSurface = RelocPalette.White,
    error = Color(0xFF222222),
    onError = RelocPalette.White,
    errorContainer = Color(0xFFE0E0E0),
    onErrorContainer = RelocPalette.Void,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F5F5),
    surfaceContainer = Color(0xFFEEEEEE),
    surfaceContainerHigh = Color(0xFFE6E6E6),
    surfaceContainerHighest = Color(0xFFDFDFDF),
    outline = Color(0xFFD0D0D0),
    outlineVariant = Color(0xFFE0E0E0),
    scrim = Color(0xFF000000),
)

/** Sharp ASCII terminal corners across every Material3 sheet, card, chip, and dialog. */
private val RelocShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(2.dp),
    medium = RoundedCornerShape(2.dp),
    large = RoundedCornerShape(4.dp),
    extraLarge = RoundedCornerShape(4.dp),
)

/**
 * Reloc terminal monospace family (Hack Regular + Bold) used across every display,
 * title, body, and label style so the entire app reads as one cohesive ASCII deck.
 */
val RelocMono = FontFamily(
    Font(R.font.reloc_mono_regular, FontWeight.W400),
    Font(R.font.reloc_mono_regular, FontWeight.W500),
    Font(R.font.reloc_mono_bold, FontWeight.W600),
    Font(R.font.reloc_mono_bold, FontWeight.W700),
    Font(R.font.reloc_mono_bold, FontWeight.W800),
    Font(R.font.reloc_mono_bold, FontWeight.W900),
)

/** Secondary dense monospace family (DejaVu Sans Mono) for [AppFont.LEGACY]. */
val RelocDenseMono = FontFamily(
    Font(R.font.reloc_dense_regular, FontWeight.W400),
    Font(R.font.reloc_dense_regular, FontWeight.W500),
    Font(R.font.reloc_dense_bold, FontWeight.W600),
    Font(R.font.reloc_dense_bold, FontWeight.W700),
    Font(R.font.reloc_dense_bold, FontWeight.W800),
    Font(R.font.reloc_dense_bold, FontWeight.W900),
)

private val RelocTypography = Typography(
    displayLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.5).sp),
    displayMedium = TextStyle(fontWeight = FontWeight.W800, fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.3).sp),
    displaySmall = TextStyle(fontWeight = FontWeight.W700, fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.2).sp),
    headlineLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.3).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.W700, fontSize = 19.sp, lineHeight = 24.sp, letterSpacing = (-0.2).sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.W700, fontSize = 17.sp, lineHeight = 22.sp, letterSpacing = 0.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.W700, fontSize = 17.sp, lineHeight = 22.sp, letterSpacing = 0.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.W700, fontSize = 14.5.sp, lineHeight = 19.sp, letterSpacing = 0.1.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.W700, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.2.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.W400, fontSize = 14.5.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.W400, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.15.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.W400, fontSize = 11.5.sp, lineHeight = 16.sp, letterSpacing = 0.2.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.W700, fontSize = 12.5.sp, lineHeight = 16.sp, letterSpacing = 0.6.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.W700, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.8.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.W700, fontSize = 10.sp, lineHeight = 13.sp, letterSpacing = 1.0.sp),
).withFamily(RelocMono)

private val RelocDenseTypography = Typography(
    displayLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.6).sp),
    displayMedium = TextStyle(fontWeight = FontWeight.W800, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.4).sp),
    displaySmall = TextStyle(fontWeight = FontWeight.W700, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.2).sp),
    headlineLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 23.sp, lineHeight = 29.sp, letterSpacing = (-0.4).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.W700, fontSize = 18.sp, lineHeight = 23.sp, letterSpacing = (-0.2).sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.W700, fontSize = 16.sp, lineHeight = 21.sp, letterSpacing = (-0.1).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.W700, fontSize = 16.sp, lineHeight = 21.sp, letterSpacing = (-0.1).sp),
    titleMedium = TextStyle(fontWeight = FontWeight.W700, fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = 0.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.W700, fontSize = 12.5.sp, lineHeight = 17.sp, letterSpacing = 0.1.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.W400, fontSize = 14.sp, lineHeight = 19.sp, letterSpacing = 0.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.W400, fontSize = 12.5.sp, lineHeight = 17.sp, letterSpacing = 0.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.W400, fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 0.1.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.W700, fontSize = 12.sp, lineHeight = 15.sp, letterSpacing = 0.5.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.W700, fontSize = 10.5.sp, lineHeight = 14.sp, letterSpacing = 0.7.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.W700, fontSize = 9.5.sp, lineHeight = 12.sp, letterSpacing = 0.9.sp),
).withFamily(RelocDenseMono)

/** Applies [family] to display/title/body styles and [labelFamily] to technical labels. */
private fun Typography.withFamily(
    family: FontFamily,
    labelFamily: FontFamily = family,
) = Typography(
    displayLarge = displayLarge.copy(fontFamily = family),
    displayMedium = displayMedium.copy(fontFamily = family),
    displaySmall = displaySmall.copy(fontFamily = family),
    headlineLarge = headlineLarge.copy(fontFamily = family),
    headlineMedium = headlineMedium.copy(fontFamily = family),
    headlineSmall = headlineSmall.copy(fontFamily = family),
    titleLarge = titleLarge.copy(fontFamily = family),
    titleMedium = titleMedium.copy(fontFamily = family),
    titleSmall = titleSmall.copy(fontFamily = family),
    bodyLarge = bodyLarge.copy(fontFamily = family),
    bodyMedium = bodyMedium.copy(fontFamily = family),
    bodySmall = bodySmall.copy(fontFamily = family),
    labelLarge = labelLarge.copy(fontFamily = labelFamily),
    labelMedium = labelMedium.copy(fontFamily = labelFamily),
    labelSmall = labelSmall.copy(fontFamily = labelFamily),
)

@Composable
fun BitChordTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    font: AppFont = AppFont.DEFAULT,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalRelocDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = when (font) {
                AppFont.DEFAULT -> RelocTypography
                AppFont.LEGACY -> RelocDenseTypography
            },
            shapes = RelocShapes,
            content = content,
        )
    }
}

/**
 * Draws the status and navigation bar glyphs dark or light.
 *
 * `enableEdgeToEdge()` decides this from the *system* dark-mode setting, which
 * is the wrong input the moment the in-app theme disagrees with it: Light theme
 * on a phone in dark mode left white icons on a white bar, invisible. The bars
 * have to follow the content the app is actually painting. The player supplies
 * its own stable light-icon value and paints contrast behind it; every other
 * surface follows the theme. Hence a parameter rather than reading it here.
 */
@Composable
fun SystemBarIcons(dark: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val window = findWindow(view) ?: return
    SideEffect {
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = dark
            isAppearanceLightNavigationBars = dark
        }
    }
}

