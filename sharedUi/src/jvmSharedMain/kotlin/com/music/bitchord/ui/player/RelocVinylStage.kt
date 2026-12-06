package com.music.bitchord.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.theme.RelocStardustOverlay
import com.music.bitchord.ui.theme.buildAsciiVinylLines
import com.music.bitchord.ui.theme.quantizeAsciiAngle
import com.music.bitchord.ui.theme.quantizeAsciiLevel
import com.music.bitchord.ui.theme.relocColors
import com.music.bitchord.ui.theme.rememberAsciiTick
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// Sharp ASCII sleeve geometry constants.
internal val RelocSleeveCorner: Dp = 2.dp
internal const val RelocVinylDiameterFraction = 0.92f
internal const val RelocVinylPeekFraction = 0.38f
internal const val RelocVinylWidthRatio = RelocVinylDiameterFraction * RelocVinylPeekFraction

private const val VINYL_TAP_SEEK_MS = 10_000L
private const val VINYL_DEGREES_PER_STEP = 15f
private const val VINYL_MS_PER_REVOLUTION = 30_000f
private const val VINYL_ASCII_GRID = 23

/**
 * Signed angular step in degrees between two polar angles in radians,
 * wrapped cleanly across the `-π / +π` branch cut so continuous circular
 * finger spinning never glitches.
 */
internal fun normalizeAngleDeltaDeg(prevRad: Float, currRad: Float): Float {
    var diff = currRad - prevRad
    val twoPi = (2.0 * PI).toFloat()
    val pi = PI.toFloat()
    while (diff > pi) diff -= twoPi
    while (diff < -pi) diff += twoPi
    return diff * (180f / pi)
}

/** Converts accumulated circular vinyl spin in degrees to a seek delta in ms (`360° = 30s`). */
internal fun computeRotarySeekDeltaMs(accumulatedDegrees: Float): Long {
    if (!accumulatedDegrees.isFinite()) return 0L
    val rawMs = (accumulatedDegrees / 360f) * VINYL_MS_PER_REVOLUTION
    return rawMs.roundToInt().toLong()
}

/** Formats a signed seek offset into a raw ASCII readout like `[+12s]` or `[-05s]`. */
internal fun formatAsciiScrubHud(deltaMs: Long): String {
    val secs = (deltaMs / 1000L)
    val sign = if (secs >= 0L) "+" else "-"
    val absSecs = abs(secs).toString().padStart(2, '0')
    return "[${sign}${absSecs}s]"
}

/**
 * Interactive **full ASCII vinyl disc** tucked behind the album sleeve:
 * - Rendered purely with crisp monospace ASCII characters (`@`, `#`, `%`, `=`, `*`, `:`, `-`, `.`, `o`)
 * - Intentionally stepped **10 FPS choppy ASCII rotation** while playing (`15°` stops)
 * - **Circular finger spin-scrub (`putar`)**: spin the disc clockwise/counter-clockwise
 *   with your finger to scrub forward/backward with stepped tick haptics & `[+XXs]` ASCII HUD
 * - **Pull-out drag**: drag right to slide the disc out from behind the jacket, with stepped ASCII snap-back
 * - **Tap**: quick tap seeks `+10s` with a stepped spin kick
 * - Supports both **Darkroom** and **Paper** Reloc themes
 */
@Composable
fun RelocPeekingVinylDisc(
    isPlaying: Boolean,
    reduceAnimation: Boolean,
    modifier: Modifier = Modifier,
    onSeekDeltaMs: ((Long) -> Unit)? = null,
) {
    val colors = relocColors()
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val latestSeekDelta = rememberUpdatedState(onSeekDeltaMs)
    val latestReduceAnim = rememberUpdatedState(reduceAnimation)

    var autoAngle by remember { mutableFloatStateOf(24f) }
    var manualSpinAngle by remember { mutableFloatStateOf(0f) }
    var pullX by remember { mutableFloatStateOf(0f) }
    var pullY by remember { mutableFloatStateOf(0f) }
    var grabbed by remember { mutableStateOf(false) }
    var scrubHud by remember { mutableStateOf<String?>(null) }

    var snapJob by remember { mutableStateOf<Job?>(null) }
    var hudClearJob by remember { mutableStateOf<Job?>(null) }

    // Stepped ~10 FPS ASCII spin clock while playing and not held by the user.
    val spinTick = rememberAsciiTick(fps = 10, active = isPlaying && !reduceAnimation && !grabbed)
    LaunchedEffect(spinTick) {
        if (isPlaying && !reduceAnimation && !grabbed) {
            autoAngle = (autoAngle + VINYL_DEGREES_PER_STEP) % 360f
        }
    }

    val effectiveAngle = quantizeAsciiAngle(autoAngle + manualSpinAngle, steps = 24)
    val asciiLines = remember(effectiveAngle, grabbed) {
        buildAsciiVinylLines(
            cols = VINYL_ASCII_GRID,
            rows = VINYL_ASCII_GRID,
            angleDeg = effectiveAngle,
            grabbed = grabbed,
        )
    }

    val measurer = rememberTextMeasurer()
    val glyphStyle = remember {
        TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            lineHeight = 10.sp,
        )
    }
    val glyphAtlas = remember(measurer, glyphStyle) {
        val chars = "@#%*=:-.o".toSet()
        chars.associateWith { ch -> measurer.measure(ch.toString(), glyphStyle) }
    }

    fun steppedReturnPull() {
        snapJob?.cancel()
        snapJob = scope.launch {
            val startX = pullX
            val startY = pullY
            if (latestReduceAnim.value) {
                pullX = 0f
                pullY = 0f
                return@launch
            }
            // Choppy 5-frame stepped ASCII spring-back (~10 FPS cadence).
            val steps = floatArrayOf(0.68f, 0.34f, -0.08f, 0.04f, 0f)
            for (frac in steps) {
                delay(55L)
                pullX = startX * frac
                pullY = startY * frac
            }
        }
    }

    fun flashHud(label: String) {
        scrubHud = label
        hudClearJob?.cancel()
        hudClearJob = scope.launch {
            delay(950L)
            if (!grabbed) scrubHud = null
        }
    }

    Box(
        modifier = modifier
            .semantics {
                if (onSeekDeltaMs != null) {
                    contentDescription = "ASCII vinyl disc, spin to scrub, drag to pull out, or tap to seek forward 10 seconds"
                    role = Role.Button
                }
            }
            .pointerInput(Unit) {
                var dragX = 0f
                var dragY = 0f
                var lastAngleRad = 0f
                var spinAccumDeg = 0f
                var lastTickSec = 0L

                detectDragGestures(
                    onDragStart = { startOffset ->
                        snapJob?.cancel()
                        hudClearJob?.cancel()
                        grabbed = true
                        dragX = pullX
                        dragY = pullY
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        lastAngleRad = atan2(startOffset.y - cy, startOffset.x - cx)
                        spinAccumDeg = 0f
                        lastTickSec = 0L
                        haptics.play(Haptic.Tap)
                    },
                    onDragEnd = {
                        grabbed = false
                        val commitMs = computeRotarySeekDeltaMs(spinAccumDeg)
                        if (abs(commitMs) >= 1_000L) {
                            latestSeekDelta.value?.invoke(commitMs)
                            flashHud(formatAsciiScrubHud(commitMs))
                        } else {
                            hudClearJob?.cancel()
                            scrubHud = null
                        }
                        steppedReturnPull()
                    },
                    onDragCancel = {
                        grabbed = false
                        hudClearJob?.cancel()
                        scrubHud = null
                        steppedReturnPull()
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        val radius = min(size.width, size.height) * 0.5f

                        // 1. Rotary circular finger spin around disc center (just like Reloc PC).
                        val dx = change.position.x - cx
                        val dy = change.position.y - cy
                        val distFromCenter = kotlin.math.hypot(dx, dy)
                        if (distFromCenter > radius * 0.14f) {
                            val currAngleRad = atan2(dy, dx)
                            val deltaDeg = normalizeAngleDeltaDeg(lastAngleRad, currAngleRad)
                            lastAngleRad = currAngleRad
                            if (abs(deltaDeg) < 60f) {
                                manualSpinAngle = (manualSpinAngle + deltaDeg) % 360f
                                spinAccumDeg += deltaDeg
                                val previewMs = computeRotarySeekDeltaMs(spinAccumDeg)
                                val previewSec = previewMs / 1000L
                                if (previewSec != lastTickSec) {
                                    lastTickSec = previewSec
                                    haptics.play(Haptic.Tick)
                                }
                                if (abs(previewMs) >= 1_000L) {
                                    scrubHud = formatAsciiScrubHud(previewMs)
                                }
                            }
                        }

                        // 2. Elastic pull-out from behind the sleeve so the user can inspect & spin freely.
                        val maxRight = (radius * 0.72f).coerceAtLeast(40f)
                        val maxLeft = (radius * 0.14f).coerceAtLeast(10f)
                        val maxVert = (radius * 0.24f).coerceAtLeast(16f)
                        dragX = (dragX + dragAmount.x * 0.65f).coerceIn(-maxLeft, maxRight)
                        dragY = (dragY + dragAmount.y * 0.35f).coerceIn(-maxVert, maxVert)
                        // Quantize pull slightly to crisp 3px terminal steps.
                        pullX = (dragX / 3f).roundToInt() * 3f
                        pullY = (dragY / 3f).roundToInt() * 3f
                    },
                )
            }
            .pointerInput(onSeekDeltaMs != null) {
                if (onSeekDeltaMs == null) return@pointerInput
                detectTapGestures(
                    onTap = { tapOffset ->
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        val r = min(size.width, size.height) * 0.5f
                        val dx = tapOffset.x - cx
                        val dy = tapOffset.y - cy
                        if (dx * dx + dy * dy <= r * r * 1.18f) {
                            haptics.play(Haptic.Select)
                            latestSeekDelta.value?.invoke(VINYL_TAP_SEEK_MS)
                            flashHud(formatAsciiScrubHud(VINYL_TAP_SEEK_MS))
                            if (!latestReduceAnim.value) {
                                scope.launch {
                                    // Choppy 3-step ASCII spin kick.
                                    repeat(3) {
                                        manualSpinAngle = (manualSpinAngle + VINYL_DEGREES_PER_STEP) % 360f
                                        delay(55L)
                                    }
                                }
                            }
                        }
                    },
                )
            },
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = pullX
                    translationY = pullY
                },
        ) {
            val side = min(size.width, size.height)
            if (side <= 8f) return@Canvas
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val discRadius = side * 0.485f

            // Solid circular theme backing so ASCII characters read sharply over backdrop.
            drawCircle(
                color = colors.void,
                radius = discRadius,
                center = Offset(cx, cy),
            )
            // Outer stepped hairline rim
            drawCircle(
                color = if (grabbed) colors.white else colors.hairlineStrong,
                radius = discRadius,
                center = Offset(cx, cy),
                style = Stroke(width = 1.dp.toPx()),
            )

            // Draw true ASCII vinyl matrix cell by cell.
            val gridLeft = cx - discRadius
            val gridTop = cy - discRadius
            val cellSize = (discRadius * 2f) / VINYL_ASCII_GRID.toFloat()
            for (r in 0 until VINYL_ASCII_GRID) {
                val line = asciiLines[r]
                val py = gridTop + r * cellSize
                for (c in 0 until VINYL_ASCII_GRID) {
                    val ch = line[c]
                    if (ch == ' ') continue
                    val layout = glyphAtlas[ch] ?: continue
                    val charColor = when (ch) {
                        '@' -> colors.white
                        '*' -> colors.white
                        '#' -> if (grabbed) colors.white else colors.ink
                        '%' -> colors.silver
                        '=' -> colors.silver.copy(alpha = 0.80f)
                        'o' -> colors.silver
                        ':' -> colors.dim
                        '-' -> colors.dim.copy(alpha = 0.85f)
                        else -> colors.ash
                    }
                    drawText(
                        textLayoutResult = layout,
                        color = charColor,
                        topLeft = Offset(
                            x = gridLeft + c * cellSize + (cellSize - layout.size.width) * 0.5f,
                            y = py + (cellSize - layout.size.height) * 0.5f,
                        ),
                    )
                }
            }
        }

        // Raw ASCII scrub badge (`[+12s]` / `[-05s]`) shown only while spinning or tapping.
        val hud = scrubHud
        if (hud != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp)
                    .background(colors.white, RoundedCornerShape(0.dp))
                    .border(1.dp, colors.void, RoundedCornerShape(0.dp))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            ) {
                Text(
                    text = hud,
                    color = colors.void,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 10.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

private val ASCII_BAR_GLYPHS = arrayOf(" ", "▁", "▂", "▃", "▄", "▅", "▆", "▇", "█")

/**
 * Stepped 10-FPS monochrome ASCII equalizer bar (`▁▂▃▄▅▆▇█`) that snaps between
 * discrete block heights like a live terminal spectrum. Adapts to Darkroom & Paper.
 */
@Composable
fun RelocMiniSpectrum(
    isPlaying: Boolean,
    reduceAnimation: Boolean,
    modifier: Modifier = Modifier,
    barCount: Int = 24,
) {
    val colors = relocColors()
    val count = barCount.coerceIn(8, 40)
    val tick = rememberAsciiTick(fps = 10, active = isPlaying && !reduceAnimation)
    val measurer = rememberTextMeasurer()
    val barStyle = remember {
        TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            lineHeight = 13.sp,
        )
    }
    val layouts = remember(measurer, barStyle) {
        ASCII_BAR_GLYPHS.associateWith { measurer.measure(it, barStyle) }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Baseline ASCII hairline
        drawLine(
            color = colors.hairline,
            start = Offset(0f, h - 0.5.dp.toPx()),
            end = Offset(w, h - 0.5.dp.toPx()),
            strokeWidth = 1.dp.toPx(),
        )

        val phase = tick * 0.48f
        val colW = w / count.toFloat()
        for (i in 0 until count) {
            val norm = if (count <= 1) 0.5f else i / (count - 1f)
            val envelope = 0.42f + 0.58f * sin(norm * PI).toFloat()
            val rawLevel = when {
                !isPlaying -> 0.12f + 0.08f * ((i * 3) % 3) / 2f
                reduceAnimation -> 0.25f + 0.45f * envelope
                else -> {
                    val w1 = sin(phase + i * 0.62f) * 0.5f + 0.5f
                    val w2 = sin(phase * 1.65f - i * 1.18f + 1.1f) * 0.5f + 0.5f
                    val w3 = sin(phase * 0.72f + i * 0.35f + 2.4f) * 0.5f + 0.5f
                    (0.14f + (w1 * 0.46f + w2 * 0.34f + w3 * 0.20f) * envelope * 0.86f)
                }
            }
            val snapped = quantizeAsciiLevel(rawLevel, levels = 8)
            val levelIdx = (snapped * 8f).roundToInt().coerceIn(1, 8)
            val glyph = ASCII_BAR_GLYPHS[levelIdx]
            val layout = layouts[glyph] ?: continue
            val barColor = when {
                !isPlaying -> colors.ash
                levelIdx >= 7 -> colors.white
                levelIdx >= 4 -> colors.silver
                else -> colors.dim
            }
            drawText(
                textLayoutResult = layout,
                color = barColor,
                topLeft = Offset(
                    x = i * colW + (colW - layout.size.width) * 0.5f,
                    y = (h - layout.size.height - 1.dp.toPx()).coerceAtLeast(0f),
                ),
            )
        }
    }
}

/**
 * Sharp ASCII sleeve frame pairing a crisp `1.dp` bordered album jacket with
 * the interactive spinning [RelocPeekingVinylDisc] tucked behind its right edge.
 */
@Composable
fun RelocSleeveFrame(
    isPlaying: Boolean,
    reduceAnimation: Boolean,
    modifier: Modifier = Modifier,
    showVinyl: Boolean = true,
    cornerRadius: Dp = RelocSleeveCorner,
    onSeekDeltaMs: ((Long) -> Unit)? = null,
    sleeveScale: () -> Float = { 1f },
    sleeveTranslationX: () -> Float = { 0f },
    frameAlpha: () -> Float = { 1f },
    content: @Composable BoxScope.() -> Unit,
) {
    val sleeveShape = RoundedCornerShape(cornerRadius)
    val playExtend = if (isPlaying) 1f else 0.84f

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        if (!showVinyl) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = sleeveScale()
                        scaleX = s
                        scaleY = s
                        translationX = sleeveTranslationX()
                        shape = sleeveShape
                        clip = true
                    }
                    .relocSleeveHairline(cornerRadius = { cornerRadius }, alpha = frameAlpha),
                content = content,
            )
        } else {
            val maxSleeveByWidth = maxWidth / (1f + RelocVinylWidthRatio)
            val sleeveSide = minOf(maxSleeveByWidth, maxHeight)
            val discSide = sleeveSide * RelocVinylDiameterFraction
            val peek = discSide * RelocVinylPeekFraction
            val totalWidth = sleeveSide + peek
            val groupStart = ((maxWidth - totalWidth) * 0.5f).coerceAtLeast(0.dp)
            val groupTop = ((maxHeight - sleeveSide) * 0.5f).coerceAtLeast(0.dp)

            Box(Modifier.fillMaxSize()) {
                RelocPeekingVinylDisc(
                    isPlaying = isPlaying,
                    reduceAnimation = reduceAnimation,
                    onSeekDeltaMs = onSeekDeltaMs,
                    modifier = Modifier
                        .size(discSide)
                        .offset {
                            val activePeek = peek.toPx() * playExtend
                            IntOffset(
                                x = (groupStart.toPx() + sleeveSide.toPx() - discSide.toPx() + activePeek).roundToInt(),
                                y = (groupTop.toPx() + (sleeveSide.toPx() - discSide.toPx()) * 0.5f).roundToInt(),
                            )
                        }
                        .graphicsLayer {
                            val s = sleeveScale()
                            scaleX = s
                            scaleY = s
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            translationX = sleeveTranslationX()
                            alpha = frameAlpha().coerceIn(0f, 1f)
                        },
                )
                Box(
                    modifier = Modifier
                        .size(sleeveSide)
                        .offset { IntOffset(groupStart.roundToPx(), groupTop.roundToPx()) }
                        .graphicsLayer {
                            val s = sleeveScale()
                            scaleX = s
                            scaleY = s
                            translationX = sleeveTranslationX()
                            shape = sleeveShape
                            clip = true
                        }
                        .relocSleeveHairline(cornerRadius = { cornerRadius }, alpha = frameAlpha),
                    content = content,
                )
            }
        }
    }
}

/**
 * Portrait Now Playing peeking ASCII vinyl layer positioned behind the sleeve rect.
 */
@Composable
internal fun RelocPortraitVinylLayer(
    visible: Boolean,
    isPlaying: Boolean,
    reduceAnimation: Boolean,
    rtl: Boolean,
    cardRect: () -> Rect,
    collapseProgress: () -> Float,
    bannerShare: () -> Float,
    cardScale: () -> Float,
    dockFade: () -> Float,
    swipeTranslationX: () -> Float,
    onSeekDeltaMs: ((Long) -> Unit)?,
) {
    if (!visible) return
    val playExtend = if (isPlaying) 1f else 0.86f
    Box(
        modifier = Modifier
            .layout { measurable, constraints ->
                val card = cardRect()
                val discSide = (card.width * RelocVinylDiameterFraction).roundToInt().coerceAtLeast(0)
                val peek = discSide * RelocVinylPeekFraction * playExtend
                val tuck = (collapseProgress() * 1.4f + bannerShare() * 1.4f).coerceIn(0f, 1f)
                val exposed = peek * (1f - tuck)
                val x = if (rtl) {
                    (card.left - exposed).roundToInt()
                } else {
                    (card.right - discSide + exposed).roundToInt()
                }
                val y = (card.top + (card.height - discSide) * 0.5f).roundToInt()
                val placeable = measurable.measure(Constraints.fixed(discSide, discSide))
                val layoutW = if (constraints.hasBoundedWidth) constraints.maxWidth else discSide
                val layoutH = if (constraints.hasBoundedHeight) constraints.maxHeight else discSide
                layout(layoutW, layoutH) {
                    placeable.place(x, y)
                }
            }
            .graphicsLayer {
                val p = collapseProgress()
                val share = bannerShare()
                val scale = cardScale()
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(if (rtl) 1f else 0f, 0.5f)
                val scalePull = (if (rtl) 1f else -1f) * size.width * (1f - scale) * 0.5f
                translationX = swipeTranslationX() * (1f - p) * (1f - share) + scalePull
                alpha = ((1f - p * 2.4f) * (1f - share * 2f) * dockFade()).coerceIn(0f, 1f)
            },
    ) {
        RelocPeekingVinylDisc(
            isPlaying = isPlaying,
            reduceAnimation = reduceAnimation,
            onSeekDeltaMs = onSeekDeltaMs,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/**
 * Clean theme-aware monochrome scrim laid over the player backdrop so both
 * **Darkroom** (`#060606`) and **Paper** (`#F5F5F5`) themes stay pure & high-contrast.
 */
@Composable
internal fun RelocDarkroomBackdropDim(
    modifier: Modifier = Modifier,
    dimAlpha: Float = 0.88f,
) {
    val colors = relocColors()
    val alpha = if (colors.isDark) dimAlpha.coerceIn(0f, 1f) else (dimAlpha + 0.10f).coerceIn(0f, 0.98f)
    Box(
        modifier = modifier.drawBehind {
            drawRect(colors.void.copy(alpha = alpha))
        },
    )
}

/** Stepped ASCII stardust overlay kept outside `hazeSource`. */
@Composable
internal fun RelocDarkroomStardustLayer(
    isPlaying: Boolean,
    reduceAnimation: Boolean,
    visible: Boolean,
    alpha: () -> Float = { 1f },
    modifier: Modifier = Modifier,
) {
    if (!visible) return
    RelocStardustOverlay(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha() * 0.72f },
        count = 20,
        active = isPlaying && !reduceAnimation,
    )
}

/** Minimal raw ASCII header line (`RELOC // NOW PLAYING`) without bloated pills. */
@Composable
internal fun RelocTopHeaderTag(
    modifier: Modifier = Modifier,
    subtitle: String = "NOW PLAYING",
) {
    val colors = relocColors()
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "RELOC // $subtitle",
            color = colors.dim,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            letterSpacing = 1.4.sp,
            maxLines = 1,
        )
    }
}

/** Crisp `1.dp` hairline border painted over a square ASCII sleeve. */
internal fun Modifier.relocSleeveHairline(
    cornerRadius: () -> Dp,
    alpha: () -> Float = { 1f },
): Modifier = drawWithContent {
    drawContent()
    val a = alpha().coerceIn(0f, 1f)
    if (a <= 0.01f) return@drawWithContent
    val stroke = 1.dp.toPx()
    val half = stroke * 0.5f
    val r = cornerRadius().toPx().coerceAtLeast(0f)
    val rectSize = Size((size.width - stroke).coerceAtLeast(0f), (size.height - stroke).coerceAtLeast(0f))
    drawRoundRect(
        color = Color(0xFF4A4A4A).copy(alpha = a),
        topLeft = Offset(half, half),
        size = rectSize,
        cornerRadius = CornerRadius(r, r),
        style = Stroke(width = stroke),
    )
}
