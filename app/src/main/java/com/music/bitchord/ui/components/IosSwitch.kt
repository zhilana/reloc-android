package com.music.bitchord.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics

/**
 * Reloc darkroom monochrome switch (keeps the `IosSwitch` symbol and M3
 * `Switch` parameter shape so every settings row adopts it seamlessly).
 *
 * Checked: crisp inverted white track `#FFFFFF` with obsidian thumb `#060606`
 * in dark mode (and `#060606` track with `#FFFFFF` thumb in light mode).
 * Unchecked: `#262626` track with `1.dp` `#3A3A3A` outline and `#888888` thumb
 * in dark mode (strict neutral grayscale `r == g == b` in both themes).
 */
@Composable
fun IosSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") thumbContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    @Suppress("UNUSED_PARAMETER") colors: SwitchColors? = null,
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val position by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 760f),
        label = "relocSwitchThumb",
    )
    val stretch by animateFloatAsState(
        targetValue = if (pressed) 1.14f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 920f),
        label = "relocSwitchStretch",
    )
    val track by animateColorAsState(
        targetValue = when {
            checked && dark -> Color(0xFFFFFFFF)
            checked -> Color(0xFF060606)
            dark -> Color(0xFF262626)
            else -> Color(0xFFE2E2E2)
        },
        animationSpec = tween(150),
        label = "relocSwitchTrack",
    )
    val trackBorder by animateColorAsState(
        targetValue = when {
            checked && dark -> Color(0xFFFFFFFF)
            checked -> Color(0xFF060606)
            dark -> Color(0xFF3A3A3A)
            else -> Color(0xFFBDBDBD)
        },
        animationSpec = tween(150),
        label = "relocSwitchBorder",
    )
    val thumb by animateColorAsState(
        targetValue = when {
            checked && dark -> Color(0xFF060606)
            checked -> Color(0xFFFFFFFF)
            dark -> Color(0xFF888888)
            else -> Color(0xFF666666)
        },
        animationSpec = tween(150),
        label = "relocSwitchThumbColor",
    )
    val ltr = LocalLayoutDirection.current == LayoutDirection.Ltr

    val haptics = rememberHaptics()
    // Skips the first run, so a switch scrolling into view stays quiet.
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(checked) {
        if (settled) haptics.play(if (checked) Haptic.ToggleOn else Haptic.ToggleOff)
        settled = true
    }

    Box(
        modifier = modifier
            .graphicsLayer { alpha = if (enabled) 1f else 0.40f }
            .then(
                if (onCheckedChange != null) {
                    Modifier.minimumInteractiveComponentSize().toggleable(
                        value = checked,
                        enabled = enabled,
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Switch,
                        onValueChange = onCheckedChange,
                    )
                } else {
                    Modifier
                },
            )
            .size(TrackWidth, TrackHeight)
            .clip(TrackShape)
            .background(track)
            .border(1.dp, trackBorder, TrackShape),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .graphicsLayer {
                    val travel = (TrackWidth - ThumbWidth - ThumbPadding * 2).toPx()
                    val x = ThumbPadding.toPx() + travel * position
                    translationX = if (ltr) x else -x
                    transformOrigin = TransformOrigin(if (checked == ltr) 1f else 0f, 0.5f)
                    scaleX = stretch
                }
                .size(ThumbWidth, ThumbHeight)
                .clip(ThumbShape)
                .background(thumb),
        )
    }
}

private val TrackWidth = 54.dp
private val TrackHeight = 26.dp
private val ThumbWidth = 24.dp
private val ThumbHeight = 18.dp
private val ThumbPadding = 4.dp
private val TrackShape = RoundedCornerShape(5.dp)
private val ThumbShape = RoundedCornerShape(3.dp)
