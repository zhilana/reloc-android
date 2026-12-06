package com.music.bitchord.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.theme.RelocPalette
import com.music.bitchord.ui.theme.RelocStardustOverlay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// Pure neutral monochrome darkroom vinyl tokens (`r == g == b` on every color).
internal val RelocSleeveCorner: Dp = 4.dp
internal const val RelocVinylDiameterFraction = 0.92f
internal const val RelocVinylPeekFraction = 0.34f
internal const val RelocVinylWidthRatio = RelocVinylDiameterFraction * RelocVinylPeekFraction

private val VinylBodyBase = Color(0xFF090909)
private val VinylBodyMid = Color(0xFF121212)
private val VinylBodyEdge = Color(0xFF060606)
private val VinylOuterBevel = Color(0xFF181818)
private val VinylOuterRim = Color(0xFF4A4A4A)
private val VinylOuterRimGrabbed = Color(0xFF7A7A7A)
private val VinylGrooveDark = Color(0xFF1A1A1A)
private val VinylGrooveMid = Color(0xFF212121)
private val VinylGrooveLight = Color(0xFF282828)
private val VinylDeadWax = Color(0xFF111111)
private val VinylDeadWaxRing = Color(0xFF323232)
private val VinylLabelOuter = Color(0xFFE0E0E0)
private val VinylLabelShade = Color(0xFFC8C8C8)
private val VinylLabelInner = Color(0xFF181818)
private val VinylLabelRule = Color(0xFF363636)
private val VinylSpindleHole = Color(0xFF060606)
private val VinylSpindleRim = Color(0xFF5A5A5A)
private val SleeveBorderHairline = Color(0xFF303030)
private val SleeveBorderTopGlint = Color(0xFF4A4A4A)
private val SpectrumBaseline = Color(0xFF242424)
private val SpectrumBarPeak = Color(0xFFFFFFFF)
private val SpectrumBarMid = Color(0xFF9E9E9E)
private val SpectrumBarLow = Color(0xFF4E4E4E)

private const val VINYL_SPIN_DURATION_MS = 5_400
private const val VINYL_GROOVE_COUNT = 26
private const val VINYL_TAP_SEEK_MS = 10_000L

/** Non-snapshot angle carrier so pausing/resuming never snaps back or triggers recomposition. */
private class VinylAngleState(var base: Float = 24f, var last: Float = 24f)

/**
 * Realistic darkroom monochrome 3D-lit vinyl record designed to peek from behind
 * an album sleeve. Supports continuous smooth rotation while playing, tactile
 * drag-out pull physics with elastic spring-back and dynamic cast shadow, and
 * tap-to-seek (`+10s`) when [onSeekDeltaMs] is provided.
 */
@Composable
fun RelocPeekingVinylDisc(
    isPlaying: Boolean,
    reduceAnimation: Boolean,
    modifier: Modifier = Modifier,
    onSeekDeltaMs: ((Long) -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val latestSeekDelta = rememberUpdatedState(onSeekDeltaMs)
    val latestReduceAnim = rememberUpdatedState(reduceAnimation)

    val angleState = remember { VinylAngleState() }
    val spinPhase = if (isPlaying && !reduceAnimation) {
        rememberInfiniteTransition(label = "relocVinylSpin").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = VINYL_SPIN_DURATION_MS, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "relocVinylSpinAngle",
        )
    } else {
        null
    }
    LaunchedEffect(isPlaying, reduceAnimation) {
        if (!isPlaying || reduceAnimation) {
            angleState.base = angleState.last
        }
    }

    val pullX = remember { Animatable(0f) }
    val pullY = remember { Animatable(0f) }
    val kickAngle = remember { Animatable(0f) }
    val grabFactor = remember { Animatable(0f) }

    val returnSpring = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        )
    }

    Box(
        modifier = modifier
            .semantics {
                if (onSeekDeltaMs != null) {
                    contentDescription = "Vinyl record, tap to seek forward 10 seconds or drag to pull"
                    role = Role.Button
                }
            }
            // Pointer handlers sit outside the pull graphicsLayer so dragging never
            // shifts the pointer coordinate frame under the user's finger.
            .pointerInput(Unit) {
                var dragX = 0f
                var dragY = 0f
                detectDragGestures(
                    onDragStart = {
                        dragX = pullX.value
                        dragY = pullY.value
                        haptics.play(Haptic.Tap)
                        scope.launch { grabFactor.animateTo(1f, tween(140)) }
                    },
                    onDragEnd = {
                        scope.launch { pullX.animateTo(0f, returnSpring) }
                        scope.launch { pullY.animateTo(0f, returnSpring) }
                        scope.launch { grabFactor.animateTo(0f, tween(220)) }
                    },
                    onDragCancel = {
                        scope.launch { pullX.animateTo(0f, returnSpring) }
                        scope.launch { pullY.animateTo(0f, returnSpring) }
                        scope.launch { grabFactor.animateTo(0f, tween(220)) }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val radius = min(size.width, size.height) * 0.5f
                        val maxRight = (radius * 0.68f).coerceAtLeast(36f)
                        val maxLeft = (radius * 0.14f).coerceAtLeast(10f)
                        val maxVert = (radius * 0.24f).coerceAtLeast(16f)
                        dragX = (dragX + dragAmount.x * 0.72f).coerceIn(-maxLeft, maxRight)
                        dragY = (dragY + dragAmount.y * 0.42f).coerceIn(-maxVert, maxVert)
                        val snapX = dragX
                        val snapY = dragY
                        scope.launch {
                            pullX.snapTo(snapX)
                            pullY.snapTo(snapY)
                        }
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
                        if (dx * dx + dy * dy <= r * r * 1.15f) {
                            haptics.play(Haptic.Select)
                            latestSeekDelta.value?.invoke(VINYL_TAP_SEEK_MS)
                            if (!latestReduceAnim.value) {
                                scope.launch {
                                    kickAngle.animateTo(
                                        targetValue = kickAngle.value + 52f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMediumLow,
                                        ),
                                    )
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
                    val grab = grabFactor.value
                    translationX = pullX.value
                    translationY = pullY.value
                    val liftScale = 1f + grab * 0.025f
                    scaleX = liftScale
                    scaleY = liftScale
                },
        ) {
            val radius = min(size.width, size.height) * 0.5f
            if (radius <= 2f) return@Canvas
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            val grab = grabFactor.value
            val dragSpin = pullX.value * 0.42f
            val baseSpin = if (spinPhase != null) {
                (angleState.base + spinPhase.value) % 360f
            } else {
                angleState.base
            }
            angleState.last = baseSpin
            val totalAngle = (baseSpin + kickAngle.value + dragSpin) % 360f

            drawRelocVinylDisc(
                center = center,
                radius = radius,
                angleDeg = totalAngle,
                grab = grab,
                pullRatio = (abs(pullX.value) / radius.coerceAtLeast(1f)).coerceIn(0f, 1f),
            )
        }
    }
}

private fun DrawScope.drawRelocVinylDisc(
    center: Offset,
    radius: Float,
    angleDeg: Float,
    grab: Float,
    pullRatio: Float,
) {
    // 1. Soft dynamic cast shadow expanding as the vinyl is pulled out of the jacket.
    val lift = (grab * 0.65f + pullRatio * 0.55f).coerceIn(0f, 1f)
    val shadowOffset = Offset(
        x = radius * (0.045f + lift * 0.08f),
        y = radius * (0.055f + lift * 0.09f),
    )
    val shadowRadius = radius * (1.07f + lift * 0.11f)
    if (shadowRadius > 0f) {
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to Color.Black.copy(alpha = 0.62f + lift * 0.18f),
                0.76f to Color.Black.copy(alpha = 0.46f + lift * 0.14f),
                0.92f to Color.Black.copy(alpha = 0.18f + lift * 0.08f),
                1.0f to Color.Transparent,
                center = center + shadowOffset,
                radius = shadowRadius,
            ),
            radius = shadowRadius,
            center = center + shadowOffset,
        )
    }

    // 2. Pure obsidian vinyl slab with gentle studio falloff.
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to VinylBodyBase,
            0.48f to VinylBodyMid,
            0.84f to VinylBodyBase,
            1.0f to VinylBodyEdge,
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )

    // 3. Lead-in outer bevel band.
    val bevelStroke = (radius * 0.055f).coerceAtLeast(1.5f)
    drawCircle(
        color = VinylOuterBevel,
        radius = radius - bevelStroke * 0.5f,
        center = center,
        style = Stroke(width = bevelStroke),
    )

    // 4. Concentric micro-grooves with authentic quiet track-separator bands.
    val grooveInner = radius * 0.39f
    val grooveOuter = radius * 0.935f
    val grooveSpan = grooveOuter - grooveInner
    val hairlinePx = (0.75.dp.toPx()).coerceAtLeast(0.6f)
    for (i in 0 until VINYL_GROOVE_COUNT) {
        val t = i.toFloat() / (VINYL_GROOVE_COUNT - 1).toFloat()
        val rFrac = 0.39f + t * 0.545f
        val isTrackGap = abs(rFrac - 0.57f) < 0.017f || abs(rFrac - 0.785f) < 0.016f
        val grooveR = grooveInner + t * grooveSpan
        val grooveColor = when {
            isTrackGap -> VinylDeadWax
            i % 4 == 0 -> VinylGrooveLight
            i % 2 == 0 -> VinylGrooveMid
            else -> VinylGrooveDark
        }
        drawCircle(
            color = grooveColor,
            radius = grooveR,
            center = center,
            style = Stroke(width = if (isTrackGap) hairlinePx * 2.2f else hairlinePx),
        )
    }

    // 5. Twin angled anisotropic specular sheen across the groove annulus.
    // Subtle ±3.5° shimmer tied to spin angle gives authentic satin darkroom gleam.
    val shimmerDeg = sin(angleDeg * PI / 180.0 * 2.0).toFloat() * 3.5f
    val sheenBoost = 1f + grab * 0.22f
    val annulusWidth = (grooveOuter - radius * 0.355f).coerceAtLeast(1f)
    val annulusMidR = radius * 0.355f + annulusWidth * 0.5f
    rotate(degrees = -34f + shimmerDeg, pivot = center) {
        drawCircle(
            brush = Brush.sweepGradient(
                0.00f to Color.Transparent,
                0.05f to Color.White.copy(alpha = (0.07f * sheenBoost).coerceAtMost(0.36f)),
                0.10f to Color.White.copy(alpha = (0.25f * sheenBoost).coerceAtMost(0.42f)),
                0.15f to Color.White.copy(alpha = (0.08f * sheenBoost).coerceAtMost(0.30f)),
                0.22f to Color.Transparent,
                0.31f to Color.Transparent,
                0.36f to Color.White.copy(alpha = (0.09f * sheenBoost).coerceAtMost(0.24f)),
                0.41f to Color.Transparent,
                0.50f to Color.Transparent,
                0.55f to Color.White.copy(alpha = (0.07f * sheenBoost).coerceAtMost(0.36f)),
                0.60f to Color.White.copy(alpha = (0.23f * sheenBoost).coerceAtMost(0.40f)),
                0.65f to Color.White.copy(alpha = (0.07f * sheenBoost).coerceAtMost(0.28f)),
                0.72f to Color.Transparent,
                0.81f to Color.Transparent,
                0.86f to Color.White.copy(alpha = (0.09f * sheenBoost).coerceAtMost(0.24f)),
                0.91f to Color.Transparent,
                1.00f to Color.Transparent,
                center = center,
            ),
            radius = annulusMidR,
            center = center,
            style = Stroke(width = annulusWidth),
        )
    }

    // 6. Rotating subtle groove glints so spinning reads unmistakably even on the exposed crescent.
    rotate(degrees = angleDeg, pivot = center) {
        val glintR1 = radius * 0.84f
        val glintR2 = radius * 0.67f
        val glintR3 = radius * 0.50f
        drawArc(
            color = Color.White.copy(alpha = 0.14f),
            startAngle = -18f,
            sweepAngle = 30f,
            useCenter = false,
            topLeft = Offset(center.x - glintR1, center.y - glintR1),
            size = Size(glintR1 * 2f, glintR1 * 2f),
            style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round),
        )
        drawArc(
            color = Color.White.copy(alpha = 0.11f),
            startAngle = 152f,
            sweepAngle = 28f,
            useCenter = false,
            topLeft = Offset(center.x - glintR1, center.y - glintR1),
            size = Size(glintR1 * 2f, glintR1 * 2f),
            style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round),
        )
        drawArc(
            color = Color.White.copy(alpha = 0.12f),
            startAngle = 64f,
            sweepAngle = 22f,
            useCenter = false,
            topLeft = Offset(center.x - glintR2, center.y - glintR2),
            size = Size(glintR2 * 2f, glintR2 * 2f),
            style = Stroke(width = 0.9.dp.toPx(), cap = StrokeCap.Round),
        )
        drawArc(
            color = Color.White.copy(alpha = 0.10f),
            startAngle = 246f,
            sweepAngle = 24f,
            useCenter = false,
            topLeft = Offset(center.x - glintR3, center.y - glintR3),
            size = Size(glintR3 * 2f, glintR3 * 2f),
            style = Stroke(width = 0.9.dp.toPx(), cap = StrokeCap.Round),
        )
    }

    // 7. Glossy run-out dead-wax collar surrounding the center label.
    val labelRadius = radius * 0.34f
    drawCircle(
        color = VinylDeadWax,
        radius = radius * 0.382f,
        center = center,
        style = Stroke(width = radius * 0.042f),
    )
    drawCircle(
        color = VinylDeadWaxRing,
        radius = radius * 0.362f,
        center = center,
        style = Stroke(width = hairlinePx),
    )

    // 8. Rotating high-contrast silver/charcoal center label with editorial rules & index tick dot.
    rotate(degrees = angleDeg, pivot = center) {
        drawCircle(
            brush = Brush.verticalGradient(
                0f to VinylLabelOuter,
                0.52f to VinylLabelOuter,
                0.53f to VinylLabelShade,
                1f to VinylLabelShade,
                startY = center.y - labelRadius,
                endY = center.y + labelRadius,
            ),
            radius = labelRadius,
            center = center,
        )
        // Dark inner architectural ring for Reloc darkroom press contrast.
        drawCircle(
            color = VinylLabelInner,
            radius = labelRadius * 0.62f,
            center = center,
        )
        drawCircle(
            color = VinylLabelOuter.copy(alpha = 0.72f),
            radius = labelRadius * 0.44f,
            center = center,
            style = Stroke(width = hairlinePx),
        )
        // Outer silver collar notch arcs & editorial rule lines.
        val ruleY1 = center.y - labelRadius * 0.76f
        val ruleY2 = center.y + labelRadius * 0.76f
        val ruleHalf = labelRadius * 0.38f
        drawLine(
            color = VinylLabelRule,
            start = Offset(center.x - ruleHalf, ruleY1),
            end = Offset(center.x + ruleHalf, ruleY1),
            strokeWidth = 0.9.dp.toPx(),
        )
        drawLine(
            color = VinylLabelRule,
            start = Offset(center.x - ruleHalf, ruleY2),
            end = Offset(center.x + ruleHalf, ruleY2),
            strokeWidth = 0.9.dp.toPx(),
        )
        // Rotating index tick dot on the outer silver band (also visible on partial peek!).
        val dotOrbit = labelRadius * 0.80f
        drawCircle(
            color = VinylLabelInner,
            radius = (labelRadius * 0.11f).coerceAtLeast(2.dp.toPx()),
            center = Offset(center.x + dotOrbit, center.y),
        )
        drawCircle(
            color = RelocPalette.White,
            radius = (labelRadius * 0.08f).coerceAtLeast(1.5.dp.toPx()),
            center = Offset(center.x - dotOrbit * 0.56f, center.y),
        )
        // Subtle inner rim ring separating silver label from dead-wax.
        drawCircle(
            color = RelocPalette.White.copy(alpha = 0.55f),
            radius = labelRadius,
            center = center,
            style = Stroke(width = hairlinePx),
        )
    }

    // 9. Punched hollow spindle pinhole.
    val spindleRadius = (radius * 0.056f).coerceAtLeast(2.5.dp.toPx())
    drawCircle(
        color = VinylSpindleHole,
        radius = spindleRadius,
        center = center,
    )
    drawCircle(
        color = VinylSpindleRim,
        radius = spindleRadius,
        center = center,
        style = Stroke(width = 0.9.dp.toPx()),
    )

    // 10. Crisp 1dp silver outer rim + directional studio edge glint.
    val rimWidth = 1.dp.toPx()
    drawCircle(
        color = if (grab > 0.2f) VinylOuterRimGrabbed else VinylOuterRim,
        radius = radius - rimWidth * 0.5f,
        center = center,
        style = Stroke(width = rimWidth),
    )
    val rimRectSize = Size((radius - rimWidth * 0.5f) * 2f, (radius - rimWidth * 0.5f) * 2f)
    val rimTopLeft = Offset(center.x - radius + rimWidth * 0.5f, center.y - radius + rimWidth * 0.5f)
    drawArc(
        color = RelocPalette.White.copy(alpha = 0.42f + grab * 0.24f),
        startAngle = -56f,
        sweepAngle = 52f,
        useCenter = false,
        topLeft = rimTopLeft,
        size = rimRectSize,
        style = Stroke(width = rimWidth * 1.1f, cap = StrokeCap.Round),
    )
}

/**
 * Minimalist monochrome vertical bar spectrum visualizer inspired by Reloc's
 * centered darkroom wave. Uses 24 slim 2dp bars over a `#242424` hairline baseline;
 * requires zero audio permissions and zero per-frame recompositions.
 */
@Composable
fun RelocMiniSpectrum(
    isPlaying: Boolean,
    reduceAnimation: Boolean,
    modifier: Modifier = Modifier,
    barCount: Int = 24,
) {
    val activity = animateFloatAsState(
        targetValue = when {
            isPlaying && !reduceAnimation -> 1f
            isPlaying && reduceAnimation -> 0.34f
            else -> 0f
        },
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "relocSpectrumActivity",
    )
    val phase = if (isPlaying && !reduceAnimation) {
        rememberInfiniteTransition(label = "relocSpectrum").animateFloat(
            initialValue = 0f,
            targetValue = (PI * 12.0).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 7_200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "relocSpectrumPhase",
        )
    } else {
        null
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(18.dp),
    ) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val count = barCount.coerceAtLeast(4)
        val baselineY = size.height - 1.dp.toPx()
        // Subtle horizontal baseline rule.
        drawLine(
            color = SpectrumBaseline,
            start = Offset(0f, baselineY),
            end = Offset(size.width, baselineY),
            strokeWidth = 1.dp.toPx(),
        )

        val barWidthPx = 2.dp.toPx().coerceAtMost(size.width / (count * 2f))
        val step = if (count > 1) (size.width - barWidthPx) / (count - 1).toFloat() else 0f
        val maxBarHeight = (baselineY - 1.5.dp.toPx()).coerceAtLeast(2f)
        val minBarHeight = 1.5.dp.toPx()
        val p = phase?.value ?: 1.1f
        val act = activity.value
        val corner = CornerRadius(barWidthPx * 0.45f, barWidthPx * 0.45f)

        for (i in 0 until count) {
            val norm = (i.toFloat() / (count - 1).toFloat()) * 2f - 1f // -1..1
            // Center-weighted symmetric arch envelope mirroring Reloc's studio wave.
            val dist = abs(norm)
            val envelope = (1f - dist * dist * 0.76f).coerceIn(0.18f, 1f)
            val idx = i.toDouble()
            val w1 = sin(p * 0.50 + idx * 0.58)
            val w2 = sin(p * 0.8333 - idx * 0.97 + 1.3)
            val w3 = sin(p * 1.1667 + abs(norm) * 5.2 + 0.6)
            val rawWave = ((w1 * 0.46 + w2 * 0.32 + w3 * 0.22 + 1.0) * 0.5).toFloat().coerceIn(0f, 1f)
            val energy = (rawWave * envelope * (0.28f + 0.72f * rawWave)).coerceIn(0f, 1f)
            val h = minBarHeight + (maxBarHeight - minBarHeight) * energy * act
            val barColor = when {
                act < 0.04f -> SpectrumBarLow.copy(alpha = 0.55f)
                energy * act > 0.56f -> SpectrumBarPeak
                energy * act > 0.28f -> SpectrumBarMid
                else -> SpectrumBarLow
            }
            val x = i * step
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, baselineY - h),
                size = Size(barWidthPx, h),
                cornerRadius = corner,
            )
        }
    }
}

/**
 * Architectural darkroom sleeve frame pairing a sharp-cornered album jacket
 * (`4.dp`, `1.dp` `#303030` silver hairline border, deep drop shadow) with an
 * optional interactive [RelocPeekingVinylDisc] tucked behind its right edge.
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
    val playExtend by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.86f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "relocSleeveVinylExtend",
    )
    val sleeveShape = RoundedCornerShape(cornerRadius)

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
                        shadowElevation = 14.dp.toPx() * frameAlpha().coerceIn(0f, 1f)
                        shape = sleeveShape
                        clip = true
                    }
                    .relocSleeveHairline(cornerRadius = { cornerRadius }, alpha = frameAlpha),
                content = content,
            )
        } else {
            // Fit square jacket + right peeking vinyl cleanly inside the caller's slot.
            val maxSleeveByWidth = maxWidth / (1f + RelocVinylWidthRatio)
            val sleeveSide = minOf(maxSleeveByWidth, maxHeight)
            val discSide = sleeveSide * RelocVinylDiameterFraction
            val peek = discSide * RelocVinylPeekFraction
            val totalWidth = sleeveSide + peek
            val groupStart = ((maxWidth - totalWidth) * 0.5f).coerceAtLeast(0.dp)
            val groupTop = ((maxHeight - sleeveSide) * 0.5f).coerceAtLeast(0.dp)

            Box(Modifier.fillMaxSize()) {
                // Vinyl disc tucked behind the right edge of the album jacket.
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
                // Framed album jacket sitting cleanly above the vinyl with a soft cast shadow.
                Box(
                    modifier = Modifier
                        .size(sleeveSide)
                        .offset { IntOffset(groupStart.roundToPx(), groupTop.roundToPx()) }
                        .graphicsLayer {
                            val s = sleeveScale()
                            scaleX = s
                            scaleY = s
                            translationX = sleeveTranslationX()
                            shadowElevation = 16.dp.toPx() * frameAlpha().coerceIn(0f, 1f)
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
 * Draws the portrait Now Playing screen's peeking vinyl directly behind the
 * layout-phase sleeve rect, smoothly sliding the record back into the jacket
 * when lyrics/queue collapse, when a full-screen banner appears, or while docking.
 *
 * Extracted out of [NowPlayingScreen] to keep its register/bytecode count lean.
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
    val playExtend = animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.86f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "relocPortraitVinylExtend",
    )
    Box(
        modifier = Modifier
            .layout { measurable, constraints ->
                val card = cardRect()
                val discSide = (card.width * RelocVinylDiameterFraction).roundToInt().coerceAtLeast(0)
                val peek = discSide * RelocVinylPeekFraction * playExtend.value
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
 * Deep pure-obsidian darkroom scrim laid over the desaturated backdrop blur/mesh
 * so Now Playing stays unmistakably rooted in Reloc's `#060606` studio void while
 * preserving faint atmospheric depth.
 */
@Composable
internal fun RelocDarkroomBackdropDim(
    modifier: Modifier = Modifier,
    dimAlpha: Float = 0.80f,
) {
    Box(
        modifier = modifier.drawBehind {
            val base = dimAlpha.coerceIn(0f, 1f)
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to RelocPalette.Void.copy(alpha = (base + 0.12f).coerceAtMost(0.98f)),
                    0.42f to RelocPalette.Void.copy(alpha = base),
                    0.78f to RelocPalette.Void.copy(alpha = (base + 0.10f).coerceAtMost(0.98f)),
                    1.0f to RelocPalette.Void.copy(alpha = (base + 0.16f).coerceAtMost(0.99f)),
                ),
            )
            val vigRadius = maxOf(size.width, size.height) * 0.78f
            if (vigRadius > 0f) {
                drawRect(
                    brush = Brush.radialGradient(
                        0.30f to Color.Transparent,
                        1.0f to RelocPalette.Void.copy(alpha = (base * 0.45f).coerceAtMost(0.55f)),
                        center = Offset(size.width * 0.5f, size.height * 0.36f),
                        radius = vigRadius,
                    ),
                )
            }
        },
    )
}

/**
 * Thin wrapper around [RelocStardustOverlay] kept outside `hazeSource` so gentle
 * star twinkles stay razor-sharp and never force live blur re-recording per frame.
 */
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
            .graphicsLayer { this.alpha = alpha() * 0.75f },
        count = 26,
        active = isPlaying && !reduceAnimation,
    )
}

/**
 * Compact Reloc monospace header tag (`RELOC · NOW PLAYING`) seated cleanly
 * above the darkroom vinyl stage.
 */
@Composable
internal fun RelocTopHeaderTag(
    modifier: Modifier = Modifier,
    subtitle: String = "NOW PLAYING",
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "RELOC",
            color = RelocPalette.Void,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 8.5.sp,
            letterSpacing = 1.2.sp,
            modifier = Modifier
                .background(RelocPalette.Ink, RoundedCornerShape(2.dp))
                .padding(horizontal = 4.dp, vertical = 0.5.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "· $subtitle",
            color = RelocPalette.Dim,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            fontSize = 9.sp,
            letterSpacing = 1.3.sp,
            maxLines = 1,
        )
    }
}

/**
 * Crisp `1.dp` `#303030` silver hairline border plus faint top edge glint painted
 * over a sleeve so dark monochrome covers remain distinctly framed in `#060606`.
 */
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
        brush = Brush.verticalGradient(
            0f to SleeveBorderTopGlint.copy(alpha = a),
            0.25f to SleeveBorderHairline.copy(alpha = a),
            1f to SleeveBorderHairline.copy(alpha = a * 0.85f),
        ),
        topLeft = Offset(half, half),
        size = rectSize,
        cornerRadius = CornerRadius(r, r),
        style = Stroke(width = stroke),
    )
}
