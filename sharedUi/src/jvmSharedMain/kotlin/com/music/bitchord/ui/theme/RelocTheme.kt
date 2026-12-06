package com.music.bitchord.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * Semantic Reloc monochrome theme tokens (`r == g == b` across every surface).
 * Reloc ships with two crisp ASCII/darkroom themes:
 * - [RelocDarkColors] (Darkroom Obsidian: `#060606` void, `#FFFFFF` ink)
 * - [RelocLightColors] (Paper Ink: `#F5F5F5` paper, `#060606` ink)
 */
data class RelocColors(
    val void: Color,
    val surface: Color,
    val well: Color,
    val elevated: Color,
    val hairline: Color,
    val hairlineStrong: Color,
    val ash: Color,
    val dim: Color,
    val silver: Color,
    val ink: Color,
    val white: Color,
    val isDark: Boolean,
)

val RelocDarkColors = RelocColors(
    void = Color(0xFF060606),
    surface = Color(0xFF0C0C0C),
    well = Color(0xFF141414),
    elevated = Color(0xFF1A1A1A),
    hairline = Color(0xFF242424),
    hairlineStrong = Color(0xFF343434),
    ash = Color(0xFF4E4E4E),
    dim = Color(0xFF848484),
    silver = Color(0xFFC0C0C0),
    ink = Color(0xFFEEEEEE),
    white = Color(0xFFFFFFFF),
    isDark = true,
)

val RelocLightColors = RelocColors(
    void = Color(0xFFF5F5F5),
    surface = Color(0xFFFFFFFF),
    well = Color(0xFFEBEBEB),
    elevated = Color(0xFFE0E0E0),
    hairline = Color(0xFFCCCCCC),
    hairlineStrong = Color(0xFF9E9E9E),
    ash = Color(0xFFA8A8A8),
    dim = Color(0xFF6B6B6B),
    silver = Color(0xFF3A3A3A),
    ink = Color(0xFF141414),
    white = Color(0xFF060606),
    isDark = false,
)

/** Active Reloc theme polarity (`true` = Darkroom Obsidian, `false` = Paper Ink). */
val LocalRelocDarkTheme = compositionLocalOf { true }

/** Returns the active Reloc theme color tokens for either Darkroom or Paper mode. */
@Composable
fun relocColors(): RelocColors =
    if (LocalRelocDarkTheme.current) RelocDarkColors else RelocLightColors

/**
 * Legacy static alias for Reloc darkroom monochrome palette tokens (`r == g == b`).
 */
object RelocPalette {
    val Void = Color(0xFF060606)
    val Surface = Color(0xFF0C0C0C)
    val Well = Color(0xFF141414)
    val Elevated = Color(0xFF1A1A1A)
    val Hairline = Color(0xFF242424)
    val HairlineStrong = Color(0xFF2E2E2E)
    val Ash = Color(0xFF4E4E4E)
    val Dim = Color(0xFF848484)
    val Silver = Color(0xFFC0C0C0)
    val Ink = Color(0xFFEEEEEE)
    val White = Color(0xFFFFFFFF)
}

/** Sharp ASCII/terminal corner radii used across cards, artwork, and inputs. */
val RelocCornerXs: Dp = 0.dp
val RelocCornerSm: Dp = 2.dp
val RelocCornerMd: Dp = 2.dp
val RelocCornerLg: Dp = 4.dp

/** Clips, fills, and outlines a surface with a crisp Reloc 1dp darkroom hairline. */
fun Modifier.relocCard(
    cornerRadius: Dp = RelocCornerMd,
    background: Color = RelocPalette.Surface,
    borderColor: Color = RelocPalette.Hairline,
    borderWidth: Dp = 1.dp,
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    return this
        .clip(shape)
        .background(background, shape)
        .border(borderWidth, borderColor, shape)
}

/** GPU color-matrix filter that desaturates artwork to crisp silver-gelatin monochrome. */
val RelocMonochromeColorFilter: ColorFilter by lazy {
    ColorFilter.colorMatrix(
        ColorMatrix().apply { setToSaturation(0f) },
    )
}

/**
 * Controls whether album/track/artist artwork renders in Reloc monochrome (`true`)
 * or original full color (`false`). Toggling updates every visible cover on the next frame.
 */
val LocalRelocMonochromeCovers = compositionLocalOf { true }

/** Returns [RelocMonochromeColorFilter] when monochrome cover art is active, else `null`. */
@Composable
fun relocCoverColorFilter(): ColorFilter? =
    if (LocalRelocMonochromeCovers.current) RelocMonochromeColorFilter else null

private data class RelocStar(
    val xFrac: Float,
    val yFrac: Float,
    val phaseStep: Int,
    val period: Int,
    val isBright: Boolean,
)

private val ASCII_STAR_FRAMES = arrayOf(".", ".", "+", "*", "+", ".")

private fun buildRelocStars(count: Int): List<RelocStar> {
    var seed = 1384729157L
    fun nextFloat(): Float {
        seed = (seed * 1664525L + 1013904223L) and 2147483647L
        return seed.toFloat() / 2147483647f
    }
    return List(count) { index ->
        RelocStar(
            xFrac = 0.04f + nextFloat() * 0.92f,
            yFrac = 0.04f + nextFloat() * 0.92f,
            phaseStep = (nextFloat() * 24f).toInt(),
            period = 4 + (index % 5),
            isBright = index % 5 == 0,
        )
    }
}

/**
 * Stepped low-FPS (~6 FPS) ASCII stardust (`.`, `+`, `*`) drawn with crisp
 * monospace characters that snap frame-by-frame instead of smooth fades.
 * Automatically adapts to Darkroom and Paper themes.
 */
@Composable
fun RelocStardustOverlay(
    modifier: Modifier = Modifier,
    count: Int = 22,
    active: Boolean = true,
) {
    if (count <= 0) return
    val colors = relocColors()
    val stars = remember(count) { buildRelocStars(count) }
    val measurer = rememberTextMeasurer()
    val glyphStyle = remember {
        TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            lineHeight = 11.sp,
        )
    }
    val layouts = remember(measurer, glyphStyle) {
        mapOf(
            "." to measurer.measure(".", glyphStyle),
            "+" to measurer.measure("+", glyphStyle),
            "*" to measurer.measure("*", glyphStyle),
        )
    }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        while (true) {
            delay(170L) // ~6 FPS choppy ASCII twinkle cadence
            tick = (tick + 1) and 0x7FFF
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        for (star in stars) {
            val frameIdx = if (active) {
                ((tick / star.period) + star.phaseStep) % ASCII_STAR_FRAMES.size
            } else {
                star.phaseStep % 2
            }
            val ch = ASCII_STAR_FRAMES[frameIdx]
            val layout = layouts[ch] ?: continue
            val alpha = when {
                !active -> 0.16f
                ch == "*" -> if (star.isBright) 0.56f else 0.36f
                ch == "+" -> if (star.isBright) 0.34f else 0.24f
                else -> 0.14f
            }
            drawText(
                textLayoutResult = layout,
                color = colors.white.copy(alpha = alpha),
                topLeft = Offset(
                    x = (star.xFrac * w - layout.size.width * 0.5f).coerceIn(0f, (w - layout.size.width).coerceAtLeast(0f)),
                    y = (star.yFrac * h - layout.size.height * 0.5f).coerceIn(0f, (h - layout.size.height).coerceAtLeast(0f)),
                ),
            )
        }
    }
}
