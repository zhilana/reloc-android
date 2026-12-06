package com.music.bitchord.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.ic_google_g
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.theme.RelocPalette
import com.music.bitchord.ui.theme.RelocStardustOverlay
import org.jetbrains.compose.resources.painterResource

/**
 * The two Reloc darkroom welcome gates: a listener handle for Listen Together,
 * then the YouTube Music account connection.
 *
 * Always rendered in pure obsidian monochrome (`#060606` void, `#0C0C0C` plate,
 * `#242424` hairline rules, crisp white inverted accents) so first launch
 * immediately establishes Reloc's darkroom vinyl identity.
 */
@Composable
fun OnboardingScreen(
    signedIn: Boolean,
    initialName: String,
    /** Saves the party name. Called on Next, before the second page. */
    onNameChosen: (String) -> Unit,
    /** Opens the Google sign-in. The caller finishes onboarding once it lands. */
    onSignIn: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var page by rememberSaveable { mutableIntStateOf(PAGE_NAME) }
    var name by rememberSaveable { mutableStateOf(initialName) }
    val focusManager = LocalFocusManager.current
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val motionActive = !reduceAnimation

    BackHandler(enabled = page == PAGE_CONNECT) { page = PAGE_NAME }
    // "Sign in with Google" goes through the app's own sign-in WebView, raised
    // over this page; the account landing is what ends the welcome.
    LaunchedEffect(signedIn, page) {
        if (signedIn && page == PAGE_CONNECT) onFinish()
    }

    val spinAngle = if (motionActive) {
        val transition = rememberInfiniteTransition(label = "relocOnboardingSpin")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "relocVinylAngle",
        )
        value
    } else {
        28f
    }

    val totalSteps = if (signedIn) 1 else 2

    Box(
        modifier
            .fillMaxSize()
            .background(RelocVoid)
            // Swallows every touch the pages don't, so nothing reaches the app
            // laid out underneath — and a tap on the backdrop dismisses the keyboard.
            .pointerInput(Unit) { detectTapGestures { focusManager.clearFocus() } },
    ) {
        // Subtle architectural darkroom hairline grid + radial obsidian falloff.
        DarkroomBackdropGrid(Modifier.fillMaxSize())
        RelocStardustOverlay(
            modifier = Modifier.fillMaxSize(),
            count = 24,
            active = motionActive,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            DarkroomStatusStrip(
                step = if (page == PAGE_NAME) 1 else totalSteps,
                totalSteps = totalSteps,
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
            )
            HorizontalDivider(
                thickness = 1.dp,
                color = RelocHairline,
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
            )

            AnimatedContent(
                targetState = page,
                transitionSpec = {
                    val forward = targetState > initialState
                    val slide = tween<IntOffset>(360)
                    (slideInHorizontally(slide) { if (forward) it / 4 else -it / 4 } + fadeIn(tween(260, 80)))
                        .togetherWith(
                            slideOutHorizontally(slide) { if (forward) -it / 4 else it / 4 } + fadeOut(tween(180)),
                        )
                },
                label = "onboardingPage",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { shown ->
                OnboardingPage {
                    when (shown) {
                        PAGE_NAME -> NamePage(
                            name = name,
                            spinAngle = spinAngle,
                            onNameChange = { name = it.take(NAME_LIMIT) },
                            onNext = next@{
                                val chosen = name.trim()
                                if (chosen.isEmpty()) return@next
                                focusManager.clearFocus()
                                onNameChosen(chosen)
                                if (signedIn) onFinish() else page = PAGE_CONNECT
                            },
                        )
                        else -> ConnectPage(
                            spinAngle = spinAngle,
                            onBack = { page = PAGE_NAME },
                            onSignIn = onSignIn,
                            onSkip = onFinish,
                        )
                    }
                }
            }
        }
    }
}

/** Faint technical hairline grid and corner registration ticks over the obsidian void. */
@Composable
private fun DarkroomBackdropGrid(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Very soft monochrome darkroom top vignette lift so the void feels physical.
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF141414), RelocVoid),
                center = Offset(w * 0.5f, h * 0.24f),
                radius = maxOf(w, h) * 0.65f,
            ),
        )

        val step = 48.dp.toPx()
        val gridStroke = 0.6.dp.toPx()
        val gridColor = Color(0xFF121212)
        var x = step
        while (x < w) {
            drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = gridStroke)
            x += step
        }
        var y = step
        while (y < h) {
            drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = gridStroke)
            y += step
        }

        // Subtle darkroom bottom grounding gradient behind the action dock.
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Transparent,
                0.65f to Color.Transparent,
                1f to RelocVoid.copy(alpha = 0.92f),
            ),
        )
    }
}

/** Top Reloc CLI-style status bar: inverted RELOC badge + YouTube Music + step index. */
@Composable
private fun DarkroomStatusStrip(
    step: Int,
    totalSteps: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(2.dp))
                    .background(RelocWhite)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = "RELOC",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 11.sp,
                    letterSpacing = 2.sp,
                    color = RelocVoid,
                    maxLines = 1,
                )
            }
            Text(
                text = "YOUTUBE MUSIC",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                letterSpacing = 1.2.sp,
                color = RelocDim,
                maxLines = 1,
            )
        }
        Text(
            text = "0$step / 0$totalSteps",
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            letterSpacing = 1.sp,
            color = RelocSilver,
            maxLines = 1,
        )
    }
}

/** The column every page is laid out in, capped so a tablet doesn't stretch it. */
@Composable
private fun OnboardingPage(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .padding(horizontal = 24.dp),
            content = content,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.NamePage(
    name: String,
    spinAngle: Float,
    onNameChange: (String) -> Unit,
    onNext: () -> Unit,
) {
    // Collapse the turntable showcase while the IME is raised so the title,
    // prompt, input well and CTA always have crisp room above the keyboard.
    val keyboardUp = WindowInsets.isImeVisible
    AnimatedVisibility(
        visible = !keyboardUp,
        enter = fadeIn(tween(220)) + expandVertically(),
        exit = fadeOut(tween(140)) + shrinkVertically(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 20.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            RelocTurntableShowcase(
                spinAngle = spinAngle,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(20.dp))
            Text(
                text = "RELOC",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 38.sp,
                lineHeight = 40.sp,
                letterSpacing = 11.sp,
                color = RelocWhite,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(3.dp))
                    .background(RelocSurface)
                    .border(1.dp, RelocHairline, RoundedCornerShape(3.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "[ DARKROOM · MONO · YT MUSIC ]",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    fontSize = 10.sp,
                    letterSpacing = 1.4.sp,
                    color = RelocDim,
                    maxLines = 1,
                )
            }
        }
    }

    Spacer(Modifier.height(if (keyboardUp) 20.dp else 18.dp))
    OnboardingTitle(
        text = stringResource(R.string.onboarding_title),
        centered = !keyboardUp,
    )

    Spacer(Modifier.weight(1f))

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(bottom = 10.dp),
    ) {
        Box(
            Modifier
                .size(width = 6.dp, height = 6.dp)
                .background(RelocWhite),
        )
        Text(
            text = stringResource(R.string.onboarding_name_prompt).uppercase(),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            letterSpacing = 1.2.sp,
            color = RelocSilver,
        )
    }
    NameField(value = name, onValueChange = onNameChange, onDone = onNext)
    Spacer(Modifier.height(10.dp))
    Text(
        text = stringResource(R.string.onboarding_name_footer),
        style = MaterialTheme.typography.bodySmall.copy(
            fontSize = 12.sp,
            lineHeight = 17.sp,
        ),
        color = RelocDim,
    )
    Spacer(Modifier.height(22.dp))
    RelocActionButton(
        label = stringResource(R.string.onboarding_next),
        onClick = onNext,
        enabled = name.isNotBlank(),
        primary = true,
    )
    Spacer(Modifier.height(16.dp))
}

@Composable
private fun ColumnScope.ConnectPage(
    spinAngle: Float,
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    onSkip: () -> Unit,
) {
    Spacer(Modifier.height(16.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        BackButton(onBack)
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(3.dp))
                .background(RelocSurface)
                .border(1.dp, RelocHairline, RoundedCornerShape(3.dp))
                .padding(horizontal = 9.dp, vertical = 4.dp),
        ) {
            Text(
                text = "GATE · SIGN-IN",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                fontSize = 10.sp,
                letterSpacing = 1.4.sp,
                color = RelocDim,
            )
        }
    }

    Spacer(Modifier.height(22.dp))

    // Compact darkroom turntable header card connecting step 2 visually to step 1.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(RelocSurface)
            .border(1.dp, RelocHairline, RoundedCornerShape(6.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RelocVinylDisc(
            spinAngle = spinAngle,
            size = 64.dp,
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .background(RelocWhite)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "OAUTH",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        letterSpacing = 1.2.sp,
                        color = RelocVoid,
                    )
                }
                Text(
                    text = "RELOC DECK",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    letterSpacing = 1.6.sp,
                    color = RelocInk,
                )
            }
            Text(
                text = "LIBRARY · MIXES · LYRICS · RADIO",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                letterSpacing = 0.8.sp,
                color = RelocDim,
            )
        }
    }

    Spacer(Modifier.height(24.dp))
    OnboardingTitle(
        text = stringResource(R.string.onboarding_connect_title),
        centered = false,
    )
    Spacer(Modifier.height(12.dp))
    Text(
        text = stringResource(R.string.onboarding_connect_body),
        style = MaterialTheme.typography.bodyLarge.copy(
            fontSize = 15.sp,
            lineHeight = 22.sp,
        ),
        color = RelocSilver,
    )

    Spacer(Modifier.height(20.dp))
    HorizontalDivider(thickness = 1.dp, color = RelocHairline)
    Spacer(Modifier.height(14.dp))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SpecRow(code = "01", label = "DARKROOM MONOCHROME VINYL STAGE")
        SpecRow(code = "02", label = "ORIGINAL · CODING · WORD LYRICS")
        SpecRow(code = "03", label = "SYNCED LIBRARY & SMART RADIO QUEUE")
    }

    Spacer(Modifier.weight(1f))

    RelocActionButton(
        label = stringResource(R.string.onboarding_sign_in_google),
        onClick = onSignIn,
        primary = true,
        leading = {
            Image(
                painter = painterResource(Res.drawable.ic_google_g),
                contentDescription = null,
                colorFilter = ColorFilter.tint(RelocVoid),
                modifier = Modifier.size(18.dp),
            )
        },
    )
    Spacer(Modifier.height(10.dp))
    RelocActionButton(
        label = stringResource(R.string.onboarding_skip_sign_in),
        onClick = onSkip,
        primary = false,
    )
    Spacer(Modifier.height(16.dp))
}

@Composable
private fun SpecRow(code: String, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = code,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            letterSpacing = 0.8.sp,
            color = RelocAsh,
        )
        Box(
            Modifier
                .width(12.dp)
                .height(1.dp)
                .background(RelocHairlineStrong),
        )
        Text(
            text = label,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            letterSpacing = 1.sp,
            color = RelocDim,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Framed Reloc darkroom turntable deck: spinning monochrome vinyl disc with
 * micro-grooves, twin silver sheen arcs, white label ring, hollow spindle hole,
 * and angled geometric tonearm inside a crisp `1.dp` hairline chassis.
 */
@Composable
private fun RelocTurntableShowcase(
    spinAngle: Float,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(166.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(RelocSurface)
            .border(1.dp, RelocHairline, RoundedCornerShape(6.dp)),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            // Inner hairline deck frame + corner ticks (echoes the ASCII chassis in Reloc CLI).
            val inset = 9.dp.toPx()
            val frameColor = Color(0xFF1D1D1D)
            val tickColor = Color(0xFF444444)
            val tickLen = 7.dp.toPx()
            drawRect(
                color = frameColor,
                topLeft = Offset(inset, inset),
                size = Size(w - inset * 2f, h - inset * 2f),
                style = Stroke(width = 0.8.dp.toPx()),
            )
            val corners = listOf(
                Triple(Offset(inset, inset), 1f, 1f),
                Triple(Offset(w - inset, inset), -1f, 1f),
                Triple(Offset(inset, h - inset), 1f, -1f),
                Triple(Offset(w - inset, h - inset), -1f, -1f),
            )
            val tickStroke = 1.2.dp.toPx()
            for ((pt, dx, dy) in corners) {
                drawLine(tickColor, pt, Offset(pt.x + dx * tickLen, pt.y), tickStroke)
                drawLine(tickColor, pt, Offset(pt.x, pt.y + dy * tickLen), tickStroke)
            }

            // Vinyl platter positioned slightly left of center to balance the tonearm.
            val discRadius = (h * 0.38f).coerceAtMost(w * 0.30f)
            val discCenter = Offset(w * 0.44f, h * 0.50f)
            drawMonochromeVinyl(
                center = discCenter,
                radius = discRadius,
                spinAngle = spinAngle,
            )

            // Geometric tonearm on the right side of the platter.
            val pivot = Offset(
                x = (discCenter.x + discRadius * 1.48f).coerceAtMost(w - inset - 20.dp.toPx()),
                y = discCenter.y - discRadius * 0.58f,
            )
            val stylus = Offset(
                x = discCenter.x + discRadius * 0.68f,
                y = discCenter.y + discRadius * 0.42f,
            )
            val elbow = Offset(
                x = pivot.x - (pivot.x - stylus.x) * 0.18f,
                y = pivot.y + (stylus.y - pivot.y) * 0.62f,
            )
            // Pivot housing ring
            drawCircle(Color(0xFF1A1A1A), radius = 12.dp.toPx(), center = pivot)
            drawCircle(
                Color(0xFF3E3E3E),
                radius = 12.dp.toPx(),
                center = pivot,
                style = Stroke(width = 1.dp.toPx()),
            )
            drawCircle(Color(0xFFC8C8C8), radius = 4.5.dp.toPx(), center = pivot)
            drawCircle(RelocVoid, radius = 1.8.dp.toPx(), center = pivot)

            // Tonearm shaft + headshell
            drawLine(
                color = Color(0xFF2A2A2A),
                start = pivot + Offset(1.5.dp.toPx(), 2.dp.toPx()),
                end = elbow + Offset(1.5.dp.toPx(), 2.dp.toPx()),
                strokeWidth = 2.4.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color(0xFF9E9E9E),
                start = pivot,
                end = elbow,
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color(0xFFD6D6D6),
                start = elbow,
                end = stylus,
                strokeWidth = 1.8.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawCircle(RelocWhite, radius = 2.4.dp.toPx(), center = stylus)

            // Pitch/strobe indicator dot bottom-right
            val strobeCenter = Offset(w - inset - 14.dp.toPx(), h - inset - 12.dp.toPx())
            drawCircle(RelocWhite.copy(alpha = 0.22f), radius = 4.5.dp.toPx(), center = strobeCenter)
            drawCircle(RelocWhite, radius = 1.8.dp.toPx(), center = strobeCenter)
        }

        Text(
            text = "33⅓ RPM",
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            fontSize = 9.sp,
            letterSpacing = 1.2.sp,
            color = RelocAsh,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 18.dp, top = 14.dp),
        )
        Text(
            text = "DECK A · MONO",
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            fontSize = 9.sp,
            letterSpacing = 1.2.sp,
            color = RelocAsh,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 18.dp, bottom = 14.dp),
        )
    }
}

/** Standalone spinning monochrome vinyl disc emblem. */
@Composable
private fun RelocVinylDisc(
    spinAngle: Float,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val radius = minOf(this.size.width, this.size.height) * 0.48f
        drawMonochromeVinyl(
            center = center,
            radius = radius,
            spinAngle = spinAngle,
        )
    }
}

/**
 * Draws a strictly grayscale vinyl record: platter lip, concentric micro-grooves,
 * twin diagonal silver sheen arcs, white label ring with rotating marks, and
 * hollow obsidian spindle hole.
 */
private fun DrawScope.drawMonochromeVinyl(
    center: Offset,
    radius: Float,
    spinAngle: Float,
) {
    if (radius <= 0f) return

    // Soft platter drop ring
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF000000), Color(0xFF0A0A0A), Color.Transparent),
            center = center,
            radius = radius * 1.12f,
        ),
        radius = radius * 1.12f,
        center = center,
    )

    // Base obsidian vinyl body
    drawCircle(
        color = Color(0xFF0D0D0D),
        radius = radius,
        center = center,
    )

    // Outer bevel rim
    drawCircle(
        color = Color(0xFF3A3A3A),
        radius = radius,
        center = center,
        style = Stroke(width = (radius * 0.025f).coerceAtLeast(1f)),
    )

    // Concentric micro-grooves between outer edge and run-out band
    val grooveCount = 16
    val outerGroove = radius * 0.94f
    val innerGroove = radius * 0.40f
    val grooveStroke = (radius * 0.011f).coerceAtLeast(0.65f)
    for (i in 0 until grooveCount) {
        val t = i / (grooveCount - 1f)
        val r = innerGroove + (outerGroove - innerGroove) * t
        val shade = when (i % 4) {
            0 -> Color(0xFF222222)
            1 -> Color(0xFF161616)
            2 -> Color(0xFF1E1E1E)
            else -> Color(0xFF121212)
        }
        drawCircle(
            color = shade,
            radius = r,
            center = center,
            style = Stroke(width = grooveStroke),
        )
    }

    // Twin silver specular sheen arcs rotating smoothly around the grooves
    rotate(degrees = spinAngle * 0.35f, pivot = center) {
        val sheenBands = listOf(
            Triple(0.84f, 0.14f, 0.16f),
            Triple(0.71f, 0.22f, 0.26f),
            Triple(0.58f, 0.12f, 0.18f),
        )
        for ((frac, widthFrac, alpha) in sheenBands) {
            val r = radius * frac
            val topLeft = Offset(center.x - r, center.y - r)
            val arcSize = Size(r * 2f, r * 2f)
            val stroke = Stroke(width = radius * widthFrac, cap = StrokeCap.Butt)
            drawArc(
                color = RelocWhite.copy(alpha = alpha),
                startAngle = -52f,
                sweepAngle = 38f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = stroke,
            )
            drawArc(
                color = RelocWhite.copy(alpha = alpha * 0.85f),
                startAngle = 128f,
                sweepAngle = 38f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = stroke,
            )
        }
    }

    // Fine rotating groove highlights + crisp white center label
    rotate(degrees = spinAngle, pivot = center) {
        val runoutR = radius * 0.37f
        drawCircle(
            color = Color(0xFF343434),
            radius = runoutR,
            center = center,
            style = Stroke(width = (radius * 0.014f).coerceAtLeast(0.8f)),
        )

        // Small specular glint notch on the disc so revolution speed reads immediately
        val glintR = radius * 0.78f
        drawArc(
            color = Color(0xFFDADADA).copy(alpha = 0.55f),
            startAngle = -14f,
            sweepAngle = 14f,
            useCenter = false,
            topLeft = Offset(center.x - glintR, center.y - glintR),
            size = Size(glintR * 2f, glintR * 2f),
            style = Stroke(width = (radius * 0.018f).coerceAtLeast(1f), cap = StrokeCap.Round),
        )
        drawArc(
            color = Color(0xFFDADADA).copy(alpha = 0.40f),
            startAngle = 166f,
            sweepAngle = 14f,
            useCenter = false,
            topLeft = Offset(center.x - glintR, center.y - glintR),
            size = Size(glintR * 2f, glintR * 2f),
            style = Stroke(width = (radius * 0.018f).coerceAtLeast(1f), cap = StrokeCap.Round),
        )

        // Center white monochrome label disc
        val labelR = radius * 0.31f
        drawCircle(color = Color(0xFFEDEDED), radius = labelR, center = center)
        drawCircle(
            color = RelocWhite,
            radius = labelR,
            center = center,
            style = Stroke(width = (radius * 0.024f).coerceAtLeast(1f)),
        )
        // Dark label inner ring & micro index bar
        drawCircle(
            color = Color(0xFF1A1A1A),
            radius = labelR * 0.72f,
            center = center,
            style = Stroke(width = (radius * 0.012f).coerceAtLeast(0.75f)),
        )
        drawLine(
            color = Color(0xFF121212),
            start = Offset(center.x - labelR * 0.42f, center.y - labelR * 0.44f),
            end = Offset(center.x + labelR * 0.42f, center.y - labelR * 0.44f),
            strokeWidth = (radius * 0.026f).coerceAtLeast(1.2f),
            cap = StrokeCap.Square,
        )
        drawLine(
            color = Color(0xFF5A5A5A),
            start = Offset(center.x - labelR * 0.28f, center.y + labelR * 0.44f),
            end = Offset(center.x + labelR * 0.28f, center.y + labelR * 0.44f),
            strokeWidth = (radius * 0.02f).coerceAtLeast(1f),
            cap = StrokeCap.Square,
        )
    }

    // Hollow obsidian spindle hole + machined metallic collar
    val spindleR = (radius * 0.085f).coerceAtLeast(2.8f)
    drawCircle(color = RelocVoid, radius = spindleR, center = center)
    drawCircle(
        color = Color(0xFF555555),
        radius = spindleR,
        center = center,
        style = Stroke(width = (radius * 0.014f).coerceAtLeast(0.8f)),
    )
}

@Composable
private fun OnboardingTitle(
    text: String,
    centered: Boolean,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineMedium.copy(
            fontSize = if (centered) 22.sp else 28.sp,
            lineHeight = if (centered) 28.sp else 33.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.5).sp,
        ),
        color = RelocInk,
        textAlign = if (centered) TextAlign.Center else TextAlign.Start,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Terminal-inspired monochrome text well with `>` prompt and sharp border highlight. */
@Composable
private fun NameField(
    value: String,
    onValueChange: (String) -> Unit,
    onDone: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val borderColor by animateColorAsState(
        targetValue = when {
            focused -> RelocWhite
            value.isNotBlank() -> Color(0xFF4A4A4A)
            else -> RelocHairlineStrong
        },
        animationSpec = tween(160),
        label = "nameFieldBorder",
    )
    val style = MaterialTheme.typography.titleLarge.copy(
        fontFamily = FontFamily.Monospace,
        fontSize = 20.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.4.sp,
        color = RelocWhite,
    )
    val shape = RoundedCornerShape(6.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(shape)
            .background(RelocSurface)
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = ">",
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = if (focused || value.isNotBlank()) RelocWhite else RelocAsh,
            modifier = Modifier.padding(end = 12.dp),
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(
                    text = stringResource(R.string.onboarding_name_hint),
                    style = style,
                    color = RelocAsh,
                    maxLines = 1,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = style,
                cursorBrush = SolidColor(RelocWhite),
                interactionSource = interaction,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Next,
                ),
                keyboardActions = KeyboardActions(onNext = { onDone() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * Sharp minimalist Reloc monochrome CTA button.
 * Primary: pure inverted `#FFFFFF` fill + `#060606` bold monospace text.
 * Secondary: `#0C0C0C` fill + `1.dp` `#2E2E2E` hairline border + `#EEEEEE` text.
 */
@Composable
private fun RelocActionButton(
    label: String,
    onClick: () -> Unit,
    primary: Boolean,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.985f else 1f,
        animationSpec = spring(stiffness = 1000f),
        label = "relocBtnScale",
    )
    val shape = RoundedCornerShape(6.dp)
    val bgColor = when {
        primary && enabled && pressed -> Color(0xFFDCDCDC)
        primary && enabled -> RelocWhite
        primary -> Color(0xFF181818)
        pressed -> Color(0xFF1A1A1A)
        else -> RelocSurface
    }
    val borderColor = when {
        primary && enabled -> RelocWhite
        primary -> Color(0xFF2A2A2A)
        else -> RelocHairlineStrong
    }
    val textColor = when {
        primary && enabled -> RelocVoid
        primary -> Color(0xFF555555)
        enabled -> RelocInk
        else -> Color(0xFF555555)
    }

    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = label.uppercase(),
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp,
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BackButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        Modifier
            .size(38.dp)
            .clip(shape)
            .background(RelocSurface)
            .border(1.dp, RelocHairlineStrong, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = BitChordIcons.ChevronRight,
            contentDescription = stringResource(R.string.onboarding_back),
            tint = RelocInk,
            modifier = Modifier
                .size(16.dp)
                .graphicsLayer { scaleX = -1f },
        )
    }
}

private const val PAGE_NAME = 0
private const val PAGE_CONNECT = 1

/** Long enough for a full name; the party server keeps the first 80. */
private const val NAME_LIMIT = 40

private val RelocVoid = RelocPalette.Void
private val RelocSurface = RelocPalette.Surface
private val RelocHairline = RelocPalette.Hairline
private val RelocHairlineStrong = Color(0xFF2E2E2E)
private val RelocAsh = RelocPalette.Ash
private val RelocDim = RelocPalette.Dim
private val RelocSilver = RelocPalette.Silver
private val RelocInk = RelocPalette.Ink
private val RelocWhite = RelocPalette.White
