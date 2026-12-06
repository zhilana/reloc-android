package com.music.bitchord.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * Reloc darkroom monochrome palette tokens (`r == g == b` across every surface).
 * Shared across `sharedUi` and `app` so backdrops, shells, and monochrome covers
 * stay completely free of chromatic tint — reserving color strictly for the
 * syntax tokens inside `Coding` lyrics mode.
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

/** Architectural darkroom corner radii used across cards, artwork, and inputs. */
val RelocCornerXs: Dp = 2.dp
val RelocCornerSm: Dp = 4.dp
val RelocCornerMd: Dp = 6.dp
val RelocCornerLg: Dp = 8.dp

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
val RelocMonochromeColorFilter: ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix().apply { setToSaturation(0f) },
)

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
    val radiusDp: Float,
    val baseAlpha: Float,
    val peakAlpha: Float,
    val phaseRad: Double,
    val cycles: Int,
    val isGlint: Boolean,
)

private fun buildRelocStars(count: Int): List<RelocStar> {
    var seed = 1384729157L
    fun nextFloat(): Float {
        seed = (seed * 1664525L + 1013904223L) and 2147483647L
        return seed.toFloat() / 2147483647f
    }
    return List(count) { index ->
        val isGlint = index % 7 == 2
        val base = if (isGlint) 0.14f + nextFloat() * 0.12f else 0.07f + nextFloat() * 0.16f
        val peak = (base + 0.18f + nextFloat() * 0.34f).coerceAtMost(0.72f)
        RelocStar(
            xFrac = 0.03f + nextFloat() * 0.94f,
            yFrac = 0.03f + nextFloat() * 0.94f,
            radiusDp = if (isGlint) 1.0f + nextFloat() * 0.45f else 0.55f + nextFloat() * 0.65f,
            baseAlpha = base,
            peakAlpha = peak,
            phaseRad = nextFloat().toDouble() * 2.0 * PI,
            cycles = 1 + (index % 3),
            isGlint = isGlint,
        )
    }
}

/**
 * Sparse, subtle pure-white darkroom stardust dots and occasional faint 4-point
 * cross glints (`✦`). Uses deterministic seeded coordinates and wraps smoothly
 * when [active] is `true`; renders static dim dust when [active] is `false`.
 */
@Composable
fun RelocStardustOverlay(
    modifier: Modifier = Modifier,
    count: Int = 28,
    active: Boolean = true,
) {
    if (count <= 0) return
    val stars = remember(count) { buildRelocStars(count) }
    val progress = if (active) {
        val transition = rememberInfiniteTransition(label = "relocStardust")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "relocStardustPhase",
        )
        value
    } else {
        0f
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        for (star in stars) {
            val alpha = if (active) {
                val wave = 0.5f + 0.5f * sin(progress.toDouble() * star.cycles * 2.0 * PI + star.phaseRad).toFloat()
                star.baseAlpha + (star.peakAlpha - star.baseAlpha) * wave * wave
            } else {
                star.baseAlpha
            }
            val cx = star.xFrac * w
            val cy = star.yFrac * h
            val r = star.radiusDp.dp.toPx()
            if (star.isGlint) {
                val arm = r * 3.1f
                val stroke = (r * 0.55f).coerceAtLeast(0.8f)
                val glintColor = RelocPalette.White.copy(alpha = alpha * 0.72f)
                drawLine(
                    color = glintColor,
                    start = Offset(cx - arm, cy),
                    end = Offset(cx + arm, cy),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = glintColor,
                    start = Offset(cx, cy - arm),
                    end = Offset(cx, cy + arm),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawCircle(
                    color = RelocPalette.White.copy(alpha = alpha),
                    radius = r * 0.72f,
                    center = Offset(cx, cy),
                )
            } else {
                drawCircle(
                    color = RelocPalette.White.copy(alpha = alpha),
                    radius = r,
                    center = Offset(cx, cy),
                )
            }
        }
    }
}
