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

/** Tight architectural Reloc corners across every Material3 sheet, card, chip, and dialog. */
private val RelocShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(10.dp),
)

/**
 * SF Pro Display, the face Apple Music itself is set in, drawn one weight
 * lighter than it is asked for.
 *
 * Measured against Apple Music's own screens, every weight here came out a
 * cut heavier than the same text there: its titles are Semibold where these
 * asked for Bold, its metadata Medium where these asked for Semibold. The
 * shift is made once, in the family, so it reaches the type scale and every
 * weight set in place alike and keeps the steps between them: Heavy draws
 * Bold, Bold draws Semibold, Semibold draws Medium, Medium draws Regular.
 * Regular stays Regular — no lighter cut is bundled, and Apple's body text is
 * Regular too. A FontWeight in this app therefore names the step it sits at in
 * the scale, not the cut it draws.
 *
 * Compose synthesises nothing, so a weight outside these falls back to the
 * nearest one listed.
 */
val SFProDisplay = FontFamily(
    Font(R.font.sf_pro_display_regular, FontWeight.W400),
    Font(R.font.sf_pro_display_regular, FontWeight.W500),
    Font(R.font.sf_pro_display_medium, FontWeight.W600),
    Font(R.font.sf_pro_display_semibold, FontWeight.W700),
    Font(R.font.sf_pro_display_bold, FontWeight.W800),
)

/*
 * Letter spacing measured off Apple Music's own screens: the spacing the
 * bundled Display cut needs, at the weight it draws, to set a line to the
 * width Apple sets it. Apple sets text under 20pt in SF Pro Text, which is
 * spaced looser than Display, so the small sizes open up — about +0.25 to
 * +0.4 at 12 to 14 — and the spacing closes as the size grows, to just under
 * nothing for semibold titles at 18 to 24. The large titles had nothing to
 * measure against and follow the same trend.
 */
private val BitChordTypography = Typography(
    displayLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 34.sp, letterSpacing = (-0.7).sp),
    headlineLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 28.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.W700, fontSize = 21.sp, letterSpacing = (-0.35).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.W700, fontSize = 19.sp, letterSpacing = (-0.25).sp),
    titleMedium = TextStyle(fontWeight = FontWeight.W600, fontSize = 15.5.sp, letterSpacing = 0.05.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.W400, fontSize = 16.sp, letterSpacing = 0.15.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.W400, fontSize = 14.sp, letterSpacing = 0.2.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.W600, fontSize = 13.sp, letterSpacing = 0.6.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.W600, fontSize = 11.5.sp, letterSpacing = 0.85.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.W600, fontSize = 10.5.sp, letterSpacing = 1.05.sp),
).withFamily(SFProDisplay, labelFamily = FontFamily.Monospace)

/**
 * SF Pro Display as the app first shipped it, before [SFProDisplay] moved every
 * weight a cut lighter: each weight draws its own cut, Heavy included. Kept for
 * [AppFont.LEGACY].
 */
val SFProDisplayLegacy = FontFamily(
    Font(R.font.sf_pro_display_regular, FontWeight.W400),
    Font(R.font.sf_pro_display_medium, FontWeight.W500),
    Font(R.font.sf_pro_display_semibold, FontWeight.W600),
    Font(R.font.sf_pro_display_bold, FontWeight.W700),
    Font(R.font.sf_pro_display_heavy, FontWeight.W800),
)

// Heavy, tight typography — the original scale [AppFont.LEGACY] restores, with Reloc monospace labels.
private val LegacyTypography = Typography(
    displayLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 34.sp, letterSpacing = (-0.8).sp),
    headlineLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 30.sp, letterSpacing = (-0.7).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.W700, fontSize = 22.sp, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.W700, fontSize = 20.sp, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontWeight = FontWeight.W600, fontSize = 16.sp, letterSpacing = (-0.2).sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.W400, fontSize = 16.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.W400, fontSize = 14.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.W600, fontSize = 13.sp, letterSpacing = 0.6.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.W600, fontSize = 11.5.sp, letterSpacing = 0.8.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.W600, fontSize = 10.5.sp, letterSpacing = 1.0.sp),
).withFamily(SFProDisplayLegacy, labelFamily = FontFamily.Monospace)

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
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = when (font) {
            AppFont.DEFAULT -> BitChordTypography
            AppFont.LEGACY -> LegacyTypography
        },
        shapes = RelocShapes,
        content = content,
    )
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

