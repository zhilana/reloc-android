package com.music.bitchord.ui.components

import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.theme.LocalRelocMonochromeCovers
import com.music.bitchord.ui.theme.RelocAsciiCover

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.playback.MusicOnlyPlayback
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.player.AndroidMusicVideo
import com.music.bitchord.ui.player.PlayerDock
import com.music.bitchord.ui.player.PlayerPlayPauseGlyph
import com.music.bitchord.ui.player.PlayerSkipGlyph
import com.music.bitchord.ui.player.PlayerSkipMotion
import com.music.bitchord.ui.player.rememberPlayerPlayPauseMotion
import com.music.bitchord.ui.player.rememberPlayerSkipMotion
import com.music.bitchord.ui.theme.relocCoverColorFilter
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sqrt

/** Touch target for each transport control button inside the dock. */
private val GLYPH_SLOT = 38.dp

/** Visible sharp-square cap inside each transport slot. */
private val TRANSPORT_CAP_SIZE = 34.dp

/** Play/pause glyph inside the inverted square cap. */
private val PLAY_GLYPH_SIZE = 22.dp

/** Loading spinner centered inside the inverted play/pause square cap. */
private val SPINNER_SIZE = 16.dp

/** Gap between the play/pause square and skip-next cap. */
private val TRANSPORT_GAP = 6.dp

/** Vertical padding around the 40dp cover art inside the transport dock. */
private val ROW_PADDING_VERTICAL = 7.dp

/** Horizontal padding inside the transport dock. */
private val ROW_PADDING_HORIZONTAL = 10.dp

/** Sharp architectural Reloc corner radius for the transport dock container. */
private val DOCK_CORNER = 6.dp

/** Sharp architectural corner radius for the monochrome artwork thumbnail. */
private val ART_CORNER = 3.dp

/** Sharp corner radius for the inverted play/pause and skip caps. */
private val CONTROL_CAP_CORNER = 4.dp

/** Razor-thin progress bar hugging the top edge of the dock. */
private val PROGRESS_HEIGHT = 1.5.dp

/** Distance that makes a horizontal drag an intentional track change. */
private val TRACK_SWIPE_THRESHOLD = 72.dp

/** Steeper than ~34 degrees above horizontal counts as pulling up into the player. */
private const val PULL_BIAS = 1.5f

private val PULL_LIFT_EASE = 72.dp
private const val PULL_LIFT_RATE = 0.5f

private fun pullLift(pulled: Float, ease: Float): Float =
    if (pulled <= 0f || ease <= 0f) {
        0f
    } else {
        PULL_LIFT_RATE * 2f * ease * (sqrt(1f + pulled / ease) - 1f)
    }

/**
 * Pulling the mini player up into the full player, implemented by the host
 * owning the player sheet.
 */
interface MiniPlayerPull {
    /** The finger moved this far, in pixels — negative is upwards. */
    fun drag(delta: Float)

    /** The finger lifted, moving this fast in pixels a second. */
    fun release(velocity: Float)
}

/**
 * Both gestures for the mini player: horizontal swipe through the queue
 * (left = next, right = previous) and upward pull into the full player.
 */
@Composable
internal fun Modifier.miniPlayerGestures(
    pull: MiniPlayerPull?,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    /** Listening in a party whose host holds the controls. Swipes say so instead of skipping. */
    locked: Boolean = false,
    onBlocked: () -> Unit = {},
): Modifier {
    val currentPull by rememberUpdatedState(pull)
    val currentOnNext by rememberUpdatedState(onNext)
    val currentOnPrevious by rememberUpdatedState(onPrevious)
    val currentLocked by rememberUpdatedState(locked)
    val currentOnBlocked by rememberUpdatedState(onBlocked)
    val scope = rememberCoroutineScope()
    val lift = remember { mutableFloatStateOf(0f) }
    val settle = remember { arrayOfNulls<Job>(1) }
    return pointerInput(Unit) {
        val trackThreshold = TRACK_SWIPE_THRESHOLD.toPx()
        val liftEase = PULL_LIFT_EASE.toPx()
        val maxVelocity = viewConfiguration.maximumFlingVelocity
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val pointer = down.id
            var start: PointerInputChange? = null
            var vertical = false
            while (start == null) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == pointer }
                    ?: return@awaitEachGesture
                if (!change.pressed || change.isConsumed) return@awaitEachGesture
                val moved = change.position - down.position
                if (moved.getDistance() < viewConfiguration.touchSlop) continue
                vertical = moved.y < 0f && abs(moved.x) < -moved.y * PULL_BIAS
                if (!vertical && abs(moved.x) < abs(moved.y)) return@awaitEachGesture
                if (vertical && currentPull == null) return@awaitEachGesture
                change.consume()
                start = change
            }
            val slopped = start ?: return@awaitEachGesture

            if (!vertical) {
                var dragged = slopped.position.x - down.position.x
                val finished = drag(pointer) { change ->
                    dragged += change.positionChange().x
                    change.consume()
                }
                if (!finished) return@awaitEachGesture
                val crossed = dragged <= -trackThreshold || dragged >= trackThreshold
                when {
                    currentLocked -> if (crossed) currentOnBlocked()
                    dragged <= -trackThreshold -> currentOnNext()
                    dragged >= trackThreshold -> currentOnPrevious()
                }
                return@awaitEachGesture
            }

            val target = currentPull ?: return@awaitEachGesture
            settle[0]?.cancel()
            val tracker = VelocityTracker()
            tracker.addPointerInputChange(down)
            tracker.addPointerInputChange(slopped)
            target.drag(slopped.position.y - down.position.y)
            var pulled = 0f
            val finished = drag(pointer) { change ->
                val delta = change.positionChange().y
                change.consume()
                tracker.addPointerInputChange(change)
                pulled -= delta
                target.drag(delta)
                lift.floatValue = pullLift(pulled, liftEase)
            }
            target.release(
                if (finished) tracker.calculateVelocity().y.coerceIn(-maxVelocity, maxVelocity) else 0f,
            )
            val from = lift.floatValue
            settle[0] = scope.launch {
                animate(
                    initialValue = from,
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = 0.65f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                ) { value, _ -> lift.floatValue = value }
            }
        }
    }.graphicsLayer { translationY = -lift.floatValue }
}

/** The mini player's cover as one end of the player opening/closing transition. */
@Composable
internal fun Modifier.playerDockArt(dock: PlayerDock?, corner: Dp): Modifier {
    if (dock == null) return this
    val placed = remember { arrayOfNulls<LayoutCoordinates>(1) }
    DisposableEffect(dock) {
        onDispose { placed[0]?.let(dock::releaseMiniArt) }
    }
    return this
        .onPlaced { coordinates ->
            placed[0] = coordinates
            dock.reportMiniArt(coordinates, corner)
        }
        .graphicsLayer { alpha = if (dock.coversMiniArt) 0f else 1f }
}

/** The mini player's cover for a music video: 16:9 at the cover's 40dp height. */
private val VIDEO_ART_WIDTH = 71.dp

/**
 * Reloc's signature darkroom transport dock sitting above the bottom navigation bar.
 *
 * Flat `#0C0C0C` obsidian surface with crisp `1.dp` `#282828` hairline border,
 * `6.dp` architectural corner radius, razor-thin `1.5.dp` pure white top-edge
 * progress bar, sharp `3.dp` monochrome cover art, monospace artist/status line,
 * and inverted `#FFFFFF`/`#060606` sharp-square play/pause control.
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun MiniPlayer(
    song: Song,
    isPlaying: Boolean,
    isLoading: Boolean,
    hazeState: HazeState,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onExpand: () -> Unit,
    /** @see com.music.bitchord.data.listentogether.ListenTogether.State.controlsLocked */
    controlsLocked: Boolean = false,
    onBlockedControl: () -> Unit = {},
    /** Where the player's artwork lands when it closes into this bar. */
    dock: PlayerDock? = null,
    /** Dragging the bar up into the player. */
    pull: MiniPlayerPull? = null,
    /** False while the expanded player covers this bar. */
    animationsActive: Boolean = true,
    modifier: Modifier = Modifier,
    autoMixArtwork: (@Composable (String?, Modifier) -> Unit)? = null,
    /** Normalized playback progress (`0f..1f`), read only during the progress bar's draw pass. */
    progress: () -> Float = { 0f },
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val dockFill = if (dark) Color(0xFF0C0C0C) else Color(0xFFF6F6F6)
    val dockBorder = if (dark) Color(0xFF282828) else Color(0xFFCCCCCC)
    val progressTrack = if (dark) Color(0xFF1D1D1D) else Color(0xFFE0E0E0)
    val progressFill = if (dark) Color(0xFFFFFFFF) else Color(0xFF060606)
    val artBg = if (dark) Color(0xFF141414) else Color(0xFFE6E6E6)
    val artBorder = if (dark) Color(0xFF2C2C2C) else Color(0xFFC8C8C8)
    val titleColor = if (dark) Color(0xFFEEEEEE) else Color(0xFF0C0C0C)
    val subColor = if (dark) Color(0xFF848484) else Color(0xFF5A5A5A)
    val playBg = if (dark) Color(0xFFFFFFFF) else Color(0xFF060606)
    val playFg = if (dark) Color(0xFF060606) else Color(0xFFFFFFFF)
    val skipBg = if (dark) Color(0xFF141414) else Color(0xFFEBEBEB)
    val skipBorder = if (dark) Color(0xFF282828) else Color(0xFFD0D0D0)
    val skipFg = if (dark) Color(0xFFEEEEEE) else Color(0xFF0C0C0C)

    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val currentProgress by rememberUpdatedState(progress)
    val nextMotion = rememberPlayerSkipMotion(active = animationsActive, reduceMotion = reduceAnimation)
    val playPauseMotion = rememberPlayerPlayPauseMotion(
        isPlaying = isPlaying,
        active = animationsActive && !isLoading,
        reduceMotion = reduceAnimation,
    )

    val shape = RoundedCornerShape(DOCK_CORNER)
    val artShape = RoundedCornerShape(ART_CORNER)
    val capShape = RoundedCornerShape(CONTROL_CAP_CORNER)

    Box(
        modifier = modifier
            .padding(horizontal = 10.dp)
            .miniPlayerGestures(
                pull = pull,
                onNext = {
                    haptics.play(Haptic.SkipNext)
                    onNext()
                },
                onPrevious = {
                    haptics.play(Haptic.SkipPrevious)
                    onPrevious()
                },
                locked = controlsLocked,
                onBlocked = onBlockedControl,
            )
            .clip(shape)
            .then(
                if (reduceDynamicBlur) {
                    Modifier.background(dockFill)
                } else {
                    Modifier
                        .optimizedHazeEffect(
                            state = hazeState,
                            style = HazeMaterials.thin(dockFill),
                        )
                        .background(dockFill.copy(alpha = 0.94f))
                },
            )
            .border(1.dp, dockBorder, shape)
            .clickable(onClick = onExpand),
    ) {
        Column(Modifier.fillMaxWidth()) {
            // Razor-thin 1.5dp progress bar hugging the very top edge (draw-phase only).
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(PROGRESS_HEIGHT),
            ) {
                val frac = currentProgress().coerceIn(0f, 1f)
                drawRect(color = progressTrack, size = size)
                if (frac > 0f) {
                    drawRect(
                        color = progressFill,
                        topLeft = Offset.Zero,
                        size = Size(width = size.width * frac, height = size.height),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = ROW_PADDING_HORIZONTAL,
                        vertical = ROW_PADDING_VERTICAL,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val showsPicture = song.isVideo && MusicOnlyPlayback.showsPicture(song.videoId)
                val artWidth by animateDpAsState(
                    targetValue = if (showsPicture && !VideoThumbnails.square) VIDEO_ART_WIDTH else 40.dp,
                    label = "miniArtWidth",
                )
                Box(
                    modifier = Modifier
                        .size(width = artWidth, height = 40.dp)
                        .playerDockArt(dock, ART_CORNER)
                        .clip(artShape)
                        .background(artBg)
                        .border(1.dp, artBorder, artShape),
                ) {
                    MiniPlayerArtwork(song, autoMixArtwork)
                    if (showsPicture) {
                        AndroidMusicVideo(
                            videoId = song.videoId,
                            fit = false,
                            onRenderedChanged = {},
                            modifier = Modifier.fillMaxSize(),
                            priority = 0,
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    ExplicitSongTitle(
                        song = song,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.1).sp,
                        ),
                        color = titleColor,
                        badgeColor = subColor,
                        fadeOverflow = true,
                    )
                    Spacer(Modifier.height(1.dp))
                    val statusGlyph = when {
                        isLoading -> "◌ "
                        isPlaying -> "▸ "
                        else -> "▪ "
                    }
                    FadingLine(
                        text = statusGlyph + song.artist.ifBlank { "RELOC" },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            letterSpacing = 0.25.sp,
                        ),
                        color = subColor,
                    )
                }
                Spacer(Modifier.width(8.dp))
                // Inverted white-on-black sharp-square play/pause control.
                if (isLoading) {
                    Box(Modifier.size(GLYPH_SLOT), contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(TRANSPORT_CAP_SIZE)
                                .clip(capShape)
                                .background(playBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                color = playFg,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(SPINNER_SIZE),
                            )
                        }
                    }
                } else {
                    IconButton(
                        onClick = {
                            haptics.play(if (isPlaying) Haptic.Pause else Haptic.Resume)
                            playPauseMotion.onTap()
                            onPlayPause()
                        },
                        modifier = Modifier.size(GLYPH_SLOT),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(TRANSPORT_CAP_SIZE)
                                .clip(capShape)
                                .background(playBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            PlayerPlayPauseGlyph(
                                motion = playPauseMotion,
                                play = BitChordIcons.Play,
                                pause = BitChordIcons.Pause,
                                playPainter = rememberVectorPainter(BitChordIcons.Play),
                                pausePainter = rememberVectorPainter(BitChordIcons.Pause),
                                contentDescription = stringResource(if (isPlaying) R.string.pause else R.string.play),
                                tint = playFg,
                                modifier = Modifier.size(PLAY_GLYPH_SIZE),
                            )
                        }
                    }
                }
                Spacer(Modifier.width(TRANSPORT_GAP))
                // Sharp bordered skip-next control.
                IconButton(
                    onClick = {
                        haptics.play(Haptic.SkipNext)
                        nextMotion.onTap()
                        onNext()
                    },
                    enabled = !controlsLocked,
                    modifier = Modifier.size(GLYPH_SLOT),
                ) {
                    Box(
                        modifier = Modifier
                            .size(TRANSPORT_CAP_SIZE)
                            .clip(capShape)
                            .background(skipBg)
                            .border(1.dp, skipBorder, capShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        MiniPlayerNextGlyph(
                            motion = nextMotion,
                            tint = skipFg.copy(alpha = if (controlsLocked) 0.3f else 1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun MiniPlayerArtwork(song: Song, autoMixArtwork: (@Composable (String?, Modifier) -> Unit)?) {
    val model = rememberRemoteArtworkUrl(song)?.artworkAt(ROW_ART_PX)
    val modifier = Modifier.fillMaxSize()
    if (LocalRelocMonochromeCovers.current) {
        RelocAsciiCover(
            url = model,
            cols = 10,
            rows = 8,
            modifier = modifier,
        )
    } else if (autoMixArtwork != null) {
        autoMixArtwork(model, modifier)
    } else {
        AsyncImage(
            model = model,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier,
            colorFilter = relocCoverColorFilter(),
        )
    }
}

/**
 * The full player's skip-forward glyph, at the mini player's scale.
 * Shared with the docked bar player.
 */
@Composable
internal fun MiniPlayerNextGlyph(tint: Color, motion: PlayerSkipMotion) {
    PlayerSkipGlyph(
        motion = motion,
        contentDescription = stringResource(R.string.widget_next),
        tint = tint,
        modifier = Modifier
            .size(NEXT_GLYPH_SIZE)
            .graphicsLayer { scaleY = 0.85f },
    )
}

private val NEXT_GLYPH_SIZE = 20.dp
