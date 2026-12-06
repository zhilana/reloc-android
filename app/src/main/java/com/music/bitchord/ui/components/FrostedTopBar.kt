package com.music.bitchord.ui.components

import com.music.bitchord.ui.icons.BitChordIcons

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.model.Account
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.theme.relocCoverColorFilter
import com.music.bitchord.ui.theme.stableStatusBarInsets
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * The bar's own height, above whatever inset it is sitting under.
 *
 * Single source of truth for page content padding, top backdrops, and fixed
 * headers sitting directly beneath the Reloc top header bar.
 */
val TopBarContentHeight = 52.dp

/** Breathing room between the bar's bottom edge and the first item under it. */
val TopBarContentGap = 12.dp

private val BackInset = 54.dp
private val ActionsInset = 64.dp
private val PushedTrailingReserve = 104.dp
private val ACCESSORY_GAP = 8.dp
private val CONTROL_SHAPE = RoundedCornerShape(6.dp)
private val BADGE_SHAPE = RoundedCornerShape(2.dp)
private val AVATAR_SHAPE = RoundedCornerShape(4.dp)

/** How far down the window the bar actually ends: status bar inset plus [TopBarContentHeight]. */
@Composable
fun topBarHeight(): Dp =
    stableStatusBarInsets().asPaddingValues().calculateTopPadding() + TopBarContentHeight

/** Where page content should start: clear of the bar, plus [TopBarContentGap]. */
@Composable
fun topBarContentPadding(): Dp = topBarHeight() + TopBarContentGap

/**
 * Reloc CLI-inspired darkroom top header bar.
 *
 * - Primary root tabs (`onBack == null && accessory == null`): displays the
 *   compact inverted **`RELOC`** monospace badge chip alongside a quiet tracked
 *   uppercase page label over an obsidian `#060606`/`#0C0C0C` darkroom band.
 * - Pushed routes (`onBack != null`): sharp `6.dp` architectural back button
 *   and tracked monospace breadcrumb title fading in once scrolled.
 * - Bottom `1.dp` `#242424` hairline rule frames the bar cleanly when scrolled
 *   or bounded (or on the Search accessory bar).
 */
@Composable
fun FrostedTopBar(
    title: String,
    scrolled: () -> Boolean,
    modifier: Modifier = Modifier,
    transparentBackdrop: Boolean = false,
    artworkPageChrome: Boolean = false,
    backButtonHazeState: HazeState? = null,
    trailingTitle: String? = null,
    onBack: (() -> Unit)? = null,
    refreshing: Boolean = false,
    pullFraction: () -> Float = { 0f },
    accessory: (@Composable () -> Unit)? = null,
    actions: @Composable () -> Unit = {},
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val currentScrolled by rememberUpdatedState(scrolled)
    val isScrolled by remember { derivedStateOf { currentScrolled() } }
    val useFloatingChrome = artworkPageChrome ||
        (LocalLiquidGlassEnabled.current && isGlassSupported())

    val barBase = if (dark) Color(0xFF060606) else Color(0xFFF6F6F6)
    val barScrolled = if (dark) Color(0xFF0C0C0C) else Color(0xFFF2F2F2)
    val hairlineBase = if (dark) Color(0xFF242424) else Color(0xFFD4D4D4)
    val inkColor = if (dark) Color(0xFFEEEEEE) else Color(0xFF0C0C0C)
    val mutedColor = if (dark) Color(0xFF848484) else Color(0xFF5A5A5A)
    val sepColor = if (dark) Color(0xFF484848) else Color(0xFFA0A0A0)

    val showSolidBand = !transparentBackdrop || isScrolled || accessory != null
    val backdropColor by animateColorAsState(
        targetValue = when {
            !transparentBackdrop -> barScrolled
            isScrolled || accessory != null -> barScrolled.copy(alpha = 0.95f)
            else -> Color.Transparent
        },
        animationSpec = tween(200),
        label = "relocTopBarBg",
    )
    val dividerColor by animateColorAsState(
        targetValue = when {
            showSolidBand -> hairlineBase
            else -> Color.Transparent
        },
        animationSpec = tween(200),
        label = "relocTopBarDivider",
    )
    val titleAlpha by animateFloatAsState(
        targetValue = if (isScrolled || trailingTitle != null) 1f else 0f,
        animationSpec = tween(200),
        label = "topBarTitleAlpha",
    )

    val restRootGradient = remember(barBase) {
        Brush.verticalGradient(
            0f to barBase.copy(alpha = 0.96f),
            0.70f to barBase.copy(alpha = 0.80f),
            1f to Color.Transparent,
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (transparentBackdrop && !showSolidBand && onBack == null) {
                    Modifier.background(restRootGradient)
                } else {
                    Modifier.background(backdropColor)
                },
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(stableStatusBarInsets())
                .height(TopBarContentHeight),
        ) {
            // Root tabs carry the crisp inverted RELOC monospace badge + section label.
            if (onBack == null && accessory == null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = BAR_GUTTER, end = ActionsInset + BAR_GUTTER),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(BADGE_SHAPE)
                            .background(if (dark) Color(0xFFFFFFFF) else Color(0xFF060606))
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = "RELOC",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp,
                            letterSpacing = 1.8.sp,
                            color = if (dark) Color(0xFF060606) else Color(0xFFFFFFFF),
                            maxLines = 1,
                        )
                    }
                    if (title.isNotBlank()) {
                        Text(
                            text = "·",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = sepColor,
                            maxLines = 1,
                        )
                        Text(
                            text = title.uppercase(),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            letterSpacing = 1.2.sp,
                            color = if (isScrolled) inkColor else mutedColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Pushed pages show a sharp monochrome back button + subtle monospace path label.
            if (onBack != null) {
                if (useFloatingChrome) {
                    ArtworkPageBackButton(
                        onClick = onBack,
                        hazeState = backButtonHazeState,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = BAR_GUTTER),
                    )
                } else {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.align(Alignment.CenterStart).padding(start = 4.dp),
                    ) {
                        Icon(
                            SfIcons.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            tint = inkColor,
                        )
                    }
                }

                if (title.isNotBlank() && accessory == null) {
                    AnimatedContent(
                        targetState = trailingTitle,
                        transitionSpec = {
                            (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { it / 4 }) togetherWith
                                (fadeOut(tween(160)) + slideOutHorizontally(tween(160)) { -it / 4 })
                        },
                        label = "relocTopBarTitle",
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(
                                start = BAR_GUTTER + BackInset,
                                end = BAR_GUTTER + PushedTrailingReserve,
                            )
                            .graphicsLayer { alpha = titleAlpha },
                    ) { trailing ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "/",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = sepColor,
                                maxLines = 1,
                            )
                            Text(
                                text = (trailing ?: title).uppercase(),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                letterSpacing = 1.1.sp,
                                color = inkColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Accessory (Search field) + trailing action controls.
            val edge = if (useFloatingChrome) BAR_GUTTER else 4.dp
            Row(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .then(if (accessory != null) Modifier.fillMaxWidth().padding(start = edge) else Modifier)
                    .padding(end = edge),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (accessory != null) {
                    Box(Modifier.weight(1f)) {
                        AccessoryPill(content = accessory)
                    }
                    Spacer(Modifier.width(ACCESSORY_GAP))
                }
                if (useFloatingChrome) {
                    ArtworkPageActions(hazeState = backButtonHazeState, content = actions)
                } else {
                    actions()
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = dividerColor)
        RefreshPuck(refreshing = refreshing, pullFraction = pullFraction)
    }
}

/** Sharp architectural darkroom back affordance (`6.dp` corner + `1.dp` hairline). */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
private fun ArtworkPageBackButton(
    onClick: () -> Unit,
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val contentColor = if (dark) Color(0xFFEEEEEE) else Color(0xFF0C0C0C)

    IconButton(
        onClick = onClick,
        modifier = modifier
            .size(TOP_CONTROL_SIZE)
            .then(artworkPageSurface(shape = CONTROL_SHAPE, hazeState = hazeState)),
    ) {
        Icon(
            SfIcons.ArrowBack,
            contentDescription = stringResource(R.string.back),
            tint = contentColor,
        )
    }
}

/** Shared architectural container for trailing top-bar action buttons. */
@Composable
private fun ArtworkPageActions(
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    ActionsRow(
        modifier = modifier
            .then(artworkPageSurface(shape = CONTROL_SHAPE, hazeState = hazeState))
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
            .artworkActionEdgePadding(),
    ) {
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides TOP_CONTROL_SIZE) {
            content()
        }
    }
}

@Composable
private fun ActionsRow(modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val target = TOP_CONTROL_SIZE.roundToPx()
        val gap = ACTION_GAP.toPx()
        val gaps = placeables.mapIndexed { index, placeable ->
            if (index == 0) 0 else (gap * (placeable.width.toFloat() / target).coerceIn(0f, 1f)).roundToInt()
        }
        val width = placeables.sumOf { it.width } + gaps.sum()
        val height = placeables.maxOfOrNull { it.height } ?: 0
        layout(width, height) {
            var x = 0
            placeables.forEachIndexed { index, placeable ->
                x += gaps[index]
                placeable.placeRelative(x, (height - placeable.height) / 2)
                x += placeable.width
            }
        }
    }
}

/** Sharp monochrome darkroom search-field container inside the top bar. */
@Composable
private fun AccessoryPill(content: @Composable () -> Unit) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val fill = if (dark) Color(0xFF0C0C0C) else Color(0xFFF0F0F0)
    val rim = if (dark) Color(0xFF2E2E2E) else Color(0xFFCCCCCC)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(TOP_CONTROL_SIZE)
            .clip(CONTROL_SHAPE)
            .background(fill)
            .border(1.dp, rim, CONTROL_SHAPE),
    ) {
        CompositionLocalProvider(LocalSearchFieldOnSurface provides true, content = content)
    }
}

private fun Modifier.artworkActionEdgePadding(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0))
    val oneActionWidth = TOP_CONTROL_SIZE.roundToPx()
    val extraActionFraction = ((placeable.width - oneActionWidth).toFloat() / oneActionWidth)
        .coerceIn(0f, 1f)
    val edgePadding = (ACTION_EDGE_INSET.roundToPx() * extraActionFraction).roundToInt()
    val width = (placeable.width + edgePadding * 2).coerceIn(constraints.minWidth, constraints.maxWidth)

    layout(width, placeable.height) {
        placeable.placeRelative(edgePadding, 0)
    }
}

/** Pure monochrome obsidian darkroom surface for top-bar control frames. */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
private fun artworkPageSurface(
    shape: CornerBasedShape,
    hazeState: HazeState?,
): Modifier {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val container = if (dark) Color(0xFF0C0C0C) else Color(0xFFF0F0F0)
    val rim = if (dark) Color(0xFF282828) else Color(0xFFD0D0D0)
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()

    return Modifier
        .clip(shape)
        .then(
            if (reduceDynamicBlur || hazeState == null) {
                Modifier.background(container)
            } else {
                Modifier
                    .optimizedHazeEffect(
                        state = hazeState,
                        style = HazeMaterials.regular(container),
                    )
                    .background(container.copy(alpha = 0.84f))
            },
        )
        .border(1.dp, rim, shape)
}

/**
 * The account affordance at the right end of the bar.
 * Framed in a sharp `4.dp` monochrome container with `1.dp` hairline border;
 * vertical drag switches between YouTube channels.
 */
@Composable
fun TopBarAccountButton(
    account: Account?,
    onClick: () -> Unit,
    onSwipeProfile: ((forward: Boolean) -> Boolean)? = null,
    modifier: Modifier = Modifier,
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val rim = if (dark) Color(0xFF343434) else Color(0xFFC8C8C8)
    val fallbackBg = if (dark) Color(0xFF141414) else Color(0xFFE6E6E6)
    val fallbackTint = if (dark) Color(0xFFC0C0C0) else Color(0xFF3A3A3A)
    val translation = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    IconButton(
        onClick = onClick,
        modifier = modifier
            .graphicsLayer { translationY = translation.value }
            .pointerInput(onSwipeProfile) {
                if (onSwipeProfile == null) return@pointerInput
                var drag = 0f
                detectVerticalDragGestures(
                    onVerticalDrag = { change, amount -> change.consume(); drag += amount },
                    onDragEnd = {
                        if (kotlin.math.abs(drag) < 28f) return@detectVerticalDragGestures
                        if (!onSwipeProfile.invoke(drag > 0f)) scope.launch {
                            translation.snapTo(if (drag > 0f) 9f else -9f)
                            translation.animateTo(0f, spring())
                        }
                    },
                )
            },
    ) {
        val photo = account?.thumbnailUrl
        if (photo != null) {
            AsyncImage(
                model = photo,
                contentDescription = stringResource(R.string.switch_account),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(AVATAR_SIZE)
                    .clip(AVATAR_SHAPE)
                    .border(1.dp, rim, AVATAR_SHAPE),
                colorFilter = relocCoverColorFilter(),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(AVATAR_SIZE)
                    .clip(AVATAR_SHAPE)
                    .background(fallbackBg)
                    .border(1.dp, rim, AVATAR_SHAPE),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    BitChordIcons.Person,
                    contentDescription = stringResource(R.string.switch_account),
                    tint = fallbackTint,
                    modifier = Modifier.size(17.dp),
                )
            }
        }
    }
}

/** Pull-to-refresh indicator styled as a sharp monochrome darkroom square puck. */
@Composable
private fun RefreshPuck(refreshing: Boolean, pullFraction: () -> Float, modifier: Modifier = Modifier) {
    val currentFraction by rememberUpdatedState(pullFraction)
    val pulling by remember { derivedStateOf { currentFraction() > 0f } }
    if (!refreshing && !pulling) return

    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val puckBg = if (dark) Color(0xFF0C0C0C) else Color(0xFFF4F4F4)
    val puckBorder = if (dark) Color(0xFF2E2E2E) else Color(0xFFCCCCCC)
    val puckInk = if (dark) Color(0xFFFFFFFF) else Color(0xFF060606)
    val travel = with(LocalDensity.current) { (PUCK_REST + PUCK_SIZE).toPx() }
    Box(
        modifier = modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minHeight = 0))
                layout(placeable.width, 0) { placeable.place(0, 0) }
            }
            .fillMaxWidth()
            .height(PUCK_REST + PUCK_SIZE + PUCK_OVERSHOOT + 12.dp)
            .clipToBounds(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    val f = currentFraction().coerceIn(0f, 2f)
                    val eased = if (f <= 1f) f else 1f + (f - 1f) * 0.35f
                    translationY = travel * eased - PUCK_SIZE.toPx()
                    alpha = (f * 3f).coerceAtMost(1f)
                }
                .shadow(6.dp, CONTROL_SHAPE)
                .size(PUCK_SIZE)
                .clip(CONTROL_SHAPE)
                .background(puckBg, CONTROL_SHAPE)
                .border(1.dp, puckBorder, CONTROL_SHAPE),
            contentAlignment = Alignment.Center,
        ) {
            val indicatorModifier = Modifier.size(20.dp)
            if (refreshing) {
                CircularProgressIndicator(
                    modifier = indicatorModifier,
                    color = puckInk,
                    strokeWidth = 2.dp,
                    strokeCap = StrokeCap.Square,
                )
            } else {
                CircularProgressIndicator(
                    progress = { (currentFraction() * 0.8f).coerceIn(0f, 0.8f) },
                    modifier = indicatorModifier.graphicsLayer {
                        rotationZ = currentFraction().coerceIn(0f, 2f) * 180f
                    },
                    color = puckInk,
                    trackColor = Color.Transparent,
                    strokeWidth = 2.dp,
                    strokeCap = StrokeCap.Square,
                    gapSize = 0.dp,
                )
            }
        }
    }
}

private val PUCK_SIZE = 38.dp
private val TOP_CONTROL_SIZE = 40.dp
private val ACTION_GAP = 6.dp
private val ACTION_EDGE_INSET = 2.dp
private val PUCK_REST = 16.dp
private val PUCK_OVERSHOOT = 20.dp
private val AVATAR_SIZE = 26.dp
