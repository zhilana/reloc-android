package com.music.bitchord.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.ic_google_g
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.theme.RelocStardustOverlay
import com.music.bitchord.ui.theme.buildAsciiVinylLines
import com.music.bitchord.ui.theme.relocColors
import com.music.bitchord.ui.theme.rememberAsciiTick
import org.jetbrains.compose.resources.painterResource

/**
 * First-launch Reloc setup: choose a listener handle, then connect YouTube Music.
 *
 * Uses raw ASCII vinyl art with discrete stepped motion (~8 FPS), adapts cleanly
 * to both Darkroom and Paper monochrome themes, and keeps the name input docked
 * continuously above [imePadding] with zero competing AnimatedVisibility jumps.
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
    val colors = relocColors()
    var page by rememberSaveable { mutableIntStateOf(PAGE_NAME) }
    var name by rememberSaveable { mutableStateOf(initialName) }
    val focusManager = LocalFocusManager.current
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val motionActive = !reduceAnimation

    BackHandler(enabled = page == PAGE_CONNECT) { page = PAGE_NAME }
    LaunchedEffect(signedIn, page) {
        if (signedIn && page == PAGE_CONNECT) onFinish()
    }

    // Stepped 8-FPS ASCII vinyl rotation (15 deg per discrete stop).
    val spinTick = rememberAsciiTick(fps = 8, active = motionActive)
    val spinAngle = if (motionActive) (spinTick * 15f) % 360f else 30f
    val totalSteps = if (signedIn) 1 else 2

    Box(
        modifier
            .fillMaxSize()
            .background(colors.void)
            .pointerInput(Unit) { detectTapGestures { focusManager.clearFocus() } },
    ) {
        RelocStardustOverlay(
            modifier = Modifier.fillMaxSize(),
            count = 18,
            active = motionActive,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            OnboardingHeaderBar(
                step = if (page == PAGE_NAME) 1 else totalSteps,
                totalSteps = totalSteps,
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
            )
            HorizontalDivider(
                thickness = 1.dp,
                color = colors.hairline,
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
            )

            AnimatedContent(
                targetState = page,
                transitionSpec = {
                    fadeIn(snap()) togetherWith fadeOut(snap())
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

@Composable
private fun OnboardingHeaderBar(
    step: Int,
    totalSteps: Int,
    modifier: Modifier = Modifier,
) {
    val colors = relocColors()
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "RELOC",
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Black,
            fontSize = 13.sp,
            letterSpacing = 2.6.sp,
            color = colors.white,
            maxLines = 1,
        )
        Text(
            text = "0$step/0$totalSteps",
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            letterSpacing = 1.sp,
            color = colors.dim,
            maxLines = 1,
        )
    }
}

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

/**
 * First step: pick a name.
 *
 * The upper hero lives inside a single flexible [BoxWithConstraints] (`weight(1f)`),
 * while the prompt, [NameField], helper line, and Next button sit continuously pinned
 * below it. When the keyboard rises, [imePadding] smoothly compresses the upper box
 * 1:1 with the IME animation — zero boolean `isImeVisible` flips, zero competing
 * `AnimatedVisibility(shrinkVertically)`, and zero layout jumps on the text bar.
 */
@Composable
private fun ColumnScope.NamePage(
    name: String,
    spinAngle: Float,
    onNameChange: (String) -> Unit,
    onNext: () -> Unit,
) {
    val colors = relocColors()

    BoxWithConstraints(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .clipToBounds(),
    ) {
        val availableDp = maxHeight.value
        val discFade = ((availableDp - 150f) / 110f).coerceIn(0f, 1f)
        if (discFade > 0.01f) {
            AsciiOnboardingVinyl(
                spinAngle = spinAngle,
                cols = 23,
                rows = 11,
                fontSizeSp = 10.5f,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 56.dp)
                    .graphicsLayer {
                        alpha = discFade
                        val s = 0.82f + 0.18f * discFade
                        scaleX = s
                        scaleY = s
                    },
            )
        }
        Text(
            text = stringResource(R.string.onboarding_title),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 21.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
            ),
            color = colors.ink,
            textAlign = TextAlign.Start,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(bottom = 18.dp),
        )
    }

    Text(
        text = stringResource(R.string.onboarding_name_prompt).uppercase(),
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        letterSpacing = 1.1.sp,
        color = colors.silver,
        modifier = Modifier.padding(bottom = 8.dp),
    )
    NameField(value = name, onValueChange = onNameChange, onDone = onNext)
    Spacer(Modifier.height(8.dp))
    Text(
        text = stringResource(R.string.onboarding_name_footer),
        style = MaterialTheme.typography.bodySmall.copy(
            fontFamily = FontFamily.Monospace,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
        ),
        color = colors.dim,
    )
    Spacer(Modifier.height(18.dp))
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
    val colors = relocColors()
    Spacer(Modifier.height(16.dp))
    BackButton(onBack)

    Spacer(Modifier.weight(1f))

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AsciiOnboardingVinyl(
            spinAngle = spinAngle,
            cols = 19,
            rows = 9,
            fontSizeSp = 10f,
        )
        Spacer(Modifier.height(22.dp))
        Text(
            text = stringResource(R.string.onboarding_connect_title),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 22.sp,
                lineHeight = 29.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
            ),
            color = colors.ink,
            textAlign = TextAlign.Start,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.onboarding_connect_body),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                lineHeight = 20.sp,
            ),
            color = colors.silver,
            modifier = Modifier.fillMaxWidth(),
        )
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
                colorFilter = ColorFilter.tint(colors.void),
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

/** Pure ASCII spinning vinyl disc rendered in crisp monospace text. */
@Composable
private fun AsciiOnboardingVinyl(
    spinAngle: Float,
    cols: Int,
    rows: Int,
    fontSizeSp: Float,
    modifier: Modifier = Modifier,
) {
    val colors = relocColors()
    val lines = remember(cols, rows, spinAngle) {
        buildAsciiVinylLines(cols = cols, rows = rows, angleDeg = spinAngle, grabbed = false)
    }
    Text(
        text = lines.joinToString("\n"),
        color = colors.ink,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = fontSizeSp.sp,
        lineHeight = (fontSizeSp * 1.15f).sp,
        letterSpacing = 0.6.sp,
        textAlign = TextAlign.Center,
        softWrap = false,
        modifier = modifier,
    )
}

/** Terminal-style text input with `>` prompt and sharp border highlight. */
@Composable
private fun NameField(
    value: String,
    onValueChange: (String) -> Unit,
    onDone: () -> Unit,
) {
    val colors = relocColors()
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val borderColor = when {
        focused -> colors.white
        value.isNotBlank() -> colors.dim
        else -> colors.hairlineStrong
    }
    val style = MaterialTheme.typography.titleLarge.copy(
        fontFamily = FontFamily.Monospace,
        fontSize = 19.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.3.sp,
        color = colors.white,
    )
    val shape = RoundedCornerShape(2.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = ">",
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Black,
            fontSize = 18.sp,
            color = if (focused || value.isNotBlank()) colors.white else colors.ash,
            modifier = Modifier.padding(end = 10.dp),
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(
                    text = stringResource(R.string.onboarding_name_hint),
                    style = style,
                    color = colors.ash,
                    maxLines = 1,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = style,
                cursorBrush = SolidColor(colors.white),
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

@Composable
private fun RelocActionButton(
    label: String,
    onClick: () -> Unit,
    primary: Boolean,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
) {
    val colors = relocColors()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(2.dp)
    val bgColor = when {
        primary && enabled && pressed -> colors.silver
        primary && enabled -> colors.white
        primary -> colors.well
        pressed -> colors.surfaceElevated
        else -> colors.surface
    }
    val borderColor = when {
        primary && enabled -> colors.white
        primary -> colors.hairline
        else -> colors.hairlineStrong
    }
    val textColor = when {
        primary && enabled -> colors.void
        primary -> colors.ash
        enabled -> colors.ink
        else -> colors.ash
    }

    Row(
        Modifier
            .fillMaxWidth()
            .height(50.dp)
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
            letterSpacing = 1.3.sp,
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BackButton(onClick: () -> Unit) {
    val colors = relocColors()
    val shape = RoundedCornerShape(2.dp)
    Box(
        Modifier
            .size(38.dp)
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.hairlineStrong, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = BitChordIcons.ArrowBack,
            contentDescription = stringResource(R.string.onboarding_back),
            tint = colors.ink,
            modifier = Modifier.size(16.dp),
        )
    }
}

private const val PAGE_NAME = 0
private const val PAGE_CONNECT = 1

/** Long enough for a full name; the party server keeps the first 80. */
private const val NAME_LIMIT = 40
