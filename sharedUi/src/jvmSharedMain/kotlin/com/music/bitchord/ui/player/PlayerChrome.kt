package com.music.bitchord.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import com.music.bitchord.ui.theme.LocalRelocDarkTheme
import com.music.bitchord.ui.theme.RelocDarkColors
import com.music.bitchord.ui.theme.RelocLightColors

/**
 * Whether the player's glyphs and secondary text are blended into the backdrop
 * rather than laid over it. Off wherever it isn't provided, and while a music
 * video fills the landscape player: the video is free to go bright under the controls.
 */
internal val LocalPlayerChrome = compositionLocalOf { false }

/**
 * Whether the boosted chrome (the bottom row, the bars, the timestamps) is
 * dodged a touch less: over the mesh backdrops, which are already lit with
 * the cover's own colours, the full boost read as too bright. The blurred
 * cover and a Spotify Canvas, darker under the controls, keep it whole.
 */
internal val LocalChromeSoftened = compositionLocalOf { false }

/**
 * How strong a control's "full" white is while the blend is on. Solid white comes
 * out of [additiveChrome] as solid white, with none of the backdrop in it.
 */
internal const val CHROME_FULL_ALPHA = 0.73f

/** How far below its plain strength blended content is drawn, so more of the backdrop comes through. */
private const val CHROME_ALPHA_DROP = 0.15f

/** Active theme foreground ink at [alpha] (pure white in Darkroom, pitch black in Paper). */
@Composable
@ReadOnlyComposable
internal fun chromeWhite(alpha: Float): Color {
    val isDark = LocalRelocDarkTheme.current
    val base = if (isDark) RelocDarkColors.white else RelocLightColors.white
    val useBlend = isDark && LocalPlayerChrome.current
    return base.copy(
        alpha = (if (useBlend) alpha - CHROME_ALPHA_DROP else alpha).coerceIn(0f, 1f),
    )
}

/**
 * What [vibrantChrome] content is drawn in: a neutral ink, so the hue is all the backdrop's.
 * Its grey sets the dodge's gain, 1 / (1 - grey): 0x99 is about 2.5x. At 0xB4 (3.4x) an
 * already bright or saturated patch of artwork clipped to a flat, loud colour.
 */
internal val VibrantChromeInk = Color(0xFFB8B8B8).copy(alpha = 1f - CHROME_ALPHA_DROP)

/**
 * Adds the content onto the backdrop with `BlendMode.Plus`. Over Reloc's
 * `#060606` obsidian darkroom surface, solid white stays solid white and
 * secondary greys remain crisp neutral monochrome.
 */
fun Modifier.additiveChrome(enabled: Boolean): Modifier =
    if (!enabled) {
        this
    } else {
        drawWithCache {
            val layer = obtainGraphicsLayer().apply { blendMode = BlendMode.Plus }
            onDrawWithContent {
                layer.record { this@onDrawWithContent.drawContent() }
                drawLayer(layer)
            }
        }
    }

/**
 * On Reloc's deep obsidian `#060606` darkroom backdrop, `ColorDodge` collapses
 * mid-grey glyphs nearly to black. Route through [additiveChrome] so monochrome
 * chrome glyphs remain razor-sharp and purely neutral grayscale.
 */
internal fun Modifier.vibrantChrome(enabled: Boolean): Modifier =
    additiveChrome(enabled)
