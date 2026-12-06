package com.music.bitchord.ui.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.lyrics.isGeniusSectionHeader
import com.music.bitchord.ui.theme.RelocDarkColors
import com.music.bitchord.ui.theme.RelocLightColors
import com.music.bitchord.ui.theme.relocColors
import com.music.bitchord.ui.theme.rememberAsciiTick
import kotlinx.coroutines.delay
import kotlin.math.pow

// 100% pure neutral monochrome tokens (Word lyrics float borderless with zero card background).
private val WordHeroDark = Color(0xFFFFFFFF)
private val WordSungDark = Color(0xFFB8B8B8)
private val WordUnsungDark = Color(0xFF565656)
private val WordHeroLight = Color(0xFF060606)
private val WordSungLight = Color(0xFF424242)
private val WordUnsungLight = Color(0xFF969696)

/** Exposed for unit tests verifying every surface/text tone in Word mode stays strictly monochrome. */
internal fun relocWordSurfaceColors(): List<Pair<String, Color>> = listOf(
    "WordBg" to Color.Transparent,
    "WordHeroDark" to WordHeroDark,
    "WordSungDark" to WordSungDark,
    "WordUnsungDark" to WordUnsungDark,
    "WordHeroLight" to WordHeroLight,
    "WordSungLight" to WordSungLight,
    "WordUnsungLight" to WordUnsungLight,
    "DarkVoid" to RelocDarkColors.void,
    "LightVoid" to RelocLightColors.void,
)

internal data class ActiveWordState(
    val words: List<String>,
    val activeIndex: Int,
    val wordProgress: Float,
    val lineProgress: Float,
    val usesWordTimestamps: Boolean,
)

private data class HeroTypography(
    val fontSize: TextUnit,
    val lineHeight: TextUnit,
    val letterSpacing: TextUnit,
    val maxLines: Int,
)

private fun splitWords(text: String): List<String> {
    val out = mutableListOf<String>()
    val cur = StringBuilder()
    for (ch in text) {
        if (ch.isWhitespace()) {
            if (cur.isNotEmpty()) {
                out += cur.toString()
                cur.setLength(0)
            }
        } else {
            cur.append(ch)
        }
    }
    if (cur.isNotEmpty()) out += cur.toString()
    return out
}

/**
 * Picks the active word index and local `0f..1f` progress inside a lyric cue weighted by each
 * word's character length (with a mild floor so short words like "I" remain legible, plus small
 * trailing-punctuation pause weights), mirroring Reloc CLI's `pick_active_word`.
 */
internal fun pickWeightedWord(words: List<String>, progress: Float): Pair<Int, Float> {
    if (words.isEmpty()) return 0 to 0f
    val clamped = if (progress.isNaN()) 0f else progress.coerceIn(0f, 1f)
    if (words.size == 1) return 0 to clamped
    if (clamped <= 0f) return 0 to 0f
    if (clamped >= 1f) return words.lastIndex to 1f

    val weights = DoubleArray(words.size)
    var total = 0.0
    for (i in words.indices) {
        val w = words[i]
        val core = w.count { it.isLetterOrDigit() }.coerceAtLeast(1).toDouble()
        val pause = when (w.lastOrNull()) {
            '.', '!', '?' -> 0.85
            ',', ';', ':', '—' -> 0.50
            else -> 0.0
        }
        val weight = core.pow(0.68) + 0.85 + pause
        weights[i] = weight
        total += weight
    }

    val target = clamped.toDouble() * total
    var acc = 0.0
    for (i in weights.indices) {
        val w = weights[i]
        if (target < acc + w || i == weights.lastIndex) {
            val local = ((target - acc) / w.coerceAtLeast(0.001)).coerceIn(0.0, 1.0).toFloat()
            return i to local
        }
        acc += w
    }
    return words.lastIndex to 1f
}

/**
 * Resolves the active word for [line] at [posMs]. Prefers real [LyricLine.words] timestamps when
 * available (`line.isWordSynced`); otherwise paces words via [pickWeightedWord] across the cue's
 * real timestamp span. Returns `null` on blank instrumental gaps.
 */
internal fun resolveActiveWord(
    line: LyricLine,
    posMs: Long,
    nextStartMs: Long?,
    durationMs: Long,
    cachedTokens: List<String>? = null,
): ActiveWordState? {
    if (line.text.isBlank()) return null

    if (line.isWordSynced) {
        val synced = line.words.filter { it.text.isNotBlank() }
        if (synced.isNotEmpty()) {
            val labels = synced.map { it.text.trim() }
            val firstStart = minOf(line.timeMs, synced.first().startMs)
            val lastEnd = maxOf(firstStart + 1L, synced.last().endMs)
            val lineProgress = ((posMs - firstStart).toDouble() / (lastEnd - firstStart).toDouble())
                .coerceIn(0.0, 1.0)
                .toFloat()

            val (activeIdx, wordProg) = when {
                posMs <= synced.first().startMs -> 0 to 0f
                posMs >= synced.last().endMs -> synced.lastIndex to 1f
                else -> {
                    var foundIdx = synced.lastIndex
                    var foundProg = 1f
                    for (i in synced.indices) {
                        val word = synced[i]
                        if (posMs < word.startMs) {
                            foundIdx = (i - 1).coerceAtLeast(0)
                            foundProg = 1f
                            break
                        }
                        if (posMs < word.endMs) {
                            foundIdx = i
                            foundProg = if (word.syllables.isNotEmpty() && word.text.isNotEmpty()) {
                                (word.charsSungAt(posMs) / word.text.length.toFloat()).coerceIn(0f, 1f)
                            } else {
                                val span = (word.endMs - word.startMs).coerceAtLeast(1L)
                                ((posMs - word.startMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
                            }
                            break
                        }
                    }
                    foundIdx to foundProg
                }
            }
            return ActiveWordState(
                words = labels,
                activeIndex = activeIdx,
                wordProgress = wordProg,
                lineProgress = lineProgress,
                usesWordTimestamps = true,
            )
        }
    }

    val tokens = cachedTokens ?: splitWords(line.text)
    if (tokens.isEmpty()) return null

    val explicitEnd = line.sungUntilMs?.takeIf { it > line.timeMs }
    val validNext = nextStartMs?.takeIf { it > line.timeMs }
    val effectiveSpanMs = when {
        explicitEnd != null && validNext != null ->
            (minOf(explicitEnd, validNext) - line.timeMs).coerceIn(600L, 14_000L).toDouble()
        validNext != null ->
            ((validNext - line.timeMs).coerceIn(900L, 14_000L) * 0.90).coerceAtLeast(600.0)
        explicitEnd != null ->
            (explicitEnd - line.timeMs).coerceIn(600L, 6_000L).toDouble()
        durationMs > line.timeMs ->
            ((durationMs - line.timeMs).coerceIn(900L, 6_000L) * 0.90).coerceAtLeast(600.0)
        else -> 4_050.0
    }
    val lineProgress = ((posMs - line.timeMs).coerceAtLeast(0L).toDouble() / effectiveSpanMs)
        .coerceIn(0.0, 1.0)
        .toFloat()
    val (activeIdx, wordProg) = pickWeightedWord(tokens, lineProgress)
    return ActiveWordState(
        words = tokens,
        activeIndex = activeIdx,
        wordProgress = wordProg,
        lineProgress = lineProgress,
        usesWordTimestamps = false,
    )
}

private fun approxDisplayWidth(word: String): Int {
    var width = 0
    for (ch in word) {
        width += if (ch.code >= 0x1100) 2 else 1
    }
    return width
}

/**
 * Large floating hero word sizing: always at least as big as Original lyrics (`34.sp`),
 * scaling up to `54.sp` for punchy short words.
 */
private fun heroTypographyFor(word: String): HeroTypography {
    val w = approxDisplayWidth(word)
    return when {
        w <= 6 -> HeroTypography(54.sp, 58.sp, 1.4.sp, maxLines = 1)
        w <= 9 -> HeroTypography(46.sp, 51.sp, 0.8.sp, maxLines = 1)
        w <= 12 -> HeroTypography(40.sp, 46.sp, 0.4.sp, maxLines = 1)
        w <= 16 -> HeroTypography(36.sp, 42.sp, 0.0.sp, maxLines = 1)
        else -> HeroTypography(34.sp, 40.sp, (-0.3).sp, maxLines = 2)
    }
}

private fun buildActiveLineAnnotated(
    words: List<String>,
    activeIndex: Int,
    heroColor: Color,
    sungColor: Color,
    unsungColor: Color,
): AnnotatedString =
    buildAnnotatedString {
        words.forEachIndexed { idx, word ->
            if (idx > 0) append(" ")
            val start = length
            append(word)
            val style = when {
                idx < activeIndex -> SpanStyle(
                    color = sungColor,
                    fontWeight = FontWeight.Bold,
                )
                idx == activeIndex -> SpanStyle(
                    color = heroColor,
                    fontWeight = FontWeight.ExtraBold,
                )
                else -> SpanStyle(
                    color = unsungColor,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            addStyle(style, start, length)
        }
    }

/**
 * Large, borderless, background-free floating Word ("per-kata") lyrics view:
 * - Zero cards, zero borders, zero footer chrome, zero progress boxes, zero AI-slop badges
 * - Giant monospace active word (`34–54sp` ExtraBold/Black) with discrete 3-step ASCII snap-in
 * - Large floating current line (`28sp` ExtraBold) + previous/next context (`24sp` Bold)
 * - Raw stepped ASCII dots (`.  ..  ...`) during intros and instrumental breaks
 * - Adapts seamlessly to both Darkroom and Paper monochrome themes
 */
@Composable
internal fun RelocWordLyricsPanel(
    lines: List<LyricLine>,
    isSynced: Boolean,
    trackKey: String,
    trackDurationText: String?,
    clock: MutableLongState,
    isPlaying: Boolean,
    reduceMotion: Boolean,
    onSeekToLine: (Long) -> Unit,
    controlsOpen: Boolean,
    onRevealControls: () -> Unit,
    onScrollingChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!isSynced) {
        RelocPlainWordFallback(
            lines = lines,
            controlsOpen = controlsOpen,
            onRevealControls = onRevealControls,
            onScrollingChange = onScrollingChange,
            modifier = modifier,
        )
        return
    }

    LaunchedEffect(trackKey, isSynced) {
        onScrollingChange(false)
    }

    val colors = relocColors()
    val heroColor = if (colors.isDark) WordHeroDark else WordHeroLight
    val sungColor = if (colors.isDark) WordSungDark else WordSungLight
    val unsungColor = if (colors.isDark) WordUnsungDark else WordUnsungLight

    val durationMs = remember(trackDurationText) { parseDurationTextMs(trackDurationText) }
    val splitCache = remember(lines) { lines.map { splitWords(it.text) } }
    val posMs = clock.longValue
    val activeIdx = activeCueIndex(lines, posMs)

    val currentLine = lines.getOrNull(activeIdx)
    val nextCueStartMs = lines.getOrNull(activeIdx + 1)?.timeMs
    val wordState = if (currentLine != null) {
        resolveActiveWord(
            line = currentLine,
            posMs = posMs,
            nextStartMs = nextCueStartMs,
            durationMs = durationMs,
            cachedTokens = splitCache.getOrNull(activeIdx),
        )
    } else {
        null
    }

    val prevLine = remember(lines, activeIdx) {
        if (activeIdx <= 0) {
            null
        } else {
            val idx = (activeIdx - 1 downTo 0).firstOrNull { lines[it].text.isNotBlank() }
            idx?.let { lines[it] }
        }
    }
    val nextLine = remember(lines, activeIdx) {
        val start = if (activeIdx < 0) 0 else activeIdx + 1
        (start until lines.size).firstOrNull { lines[it].text.isNotBlank() }?.let { lines[it] }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = !controlsOpen,
                onClick = onRevealControls,
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 24.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.Center,
        ) {
            when {
                activeIdx < 0 || wordState == null -> {
                    if (prevLine != null) {
                        FloatingContextLine(
                            text = prevLine.text,
                            color = unsungColor.copy(alpha = 0.55f),
                            onClick = { onSeekToLine(prevLine.timeMs) },
                        )
                        Spacer(Modifier.height(26.dp))
                    }
                    SteppedAsciiDots(
                        active = isPlaying && !reduceMotion,
                        color = heroColor,
                    )
                    if (nextLine != null) {
                        Spacer(Modifier.height(26.dp))
                        FloatingContextLine(
                            text = nextLine.text,
                            color = unsungColor.copy(alpha = 0.65f),
                            onClick = { onSeekToLine(nextLine.timeMs) },
                        )
                    }
                }

                else -> {
                    val activeWord = wordState.words[wordState.activeIndex]
                    val heroText = activeWord.uppercase()
                    val heroType = heroTypographyFor(heroText)

                    // Discrete 3-step choppy ASCII snap-in when the active word switches.
                    var snapStep by remember { mutableIntStateOf(2) }
                    LaunchedEffect(trackKey, activeIdx, wordState.activeIndex, reduceMotion) {
                        if (reduceMotion) {
                            snapStep = 2
                        } else {
                            snapStep = 0
                            delay(48L)
                            snapStep = 1
                            delay(48L)
                            snapStep = 2
                        }
                    }

                    if (prevLine != null) {
                        FloatingContextLine(
                            text = prevLine.text,
                            color = unsungColor.copy(alpha = 0.55f),
                            onClick = { onSeekToLine(prevLine.timeMs) },
                        )
                        Spacer(Modifier.height(22.dp))
                    }

                    // Giant floating hero word (zero card, zero border, zero progress box).
                    Text(
                        text = heroText,
                        color = heroColor,
                        fontSize = heroType.fontSize,
                        lineHeight = heroType.lineHeight,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        letterSpacing = heroType.letterSpacing,
                        textAlign = TextAlign.Start,
                        maxLines = heroType.maxLines,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                when (snapStep) {
                                    0 -> {
                                        translationY = 10f
                                        alpha = 0.55f
                                    }
                                    1 -> {
                                        translationY = 4f
                                        alpha = 0.85f
                                    }
                                    else -> {
                                        translationY = 0f
                                        alpha = 1f
                                    }
                                }
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                currentLine?.let { onSeekToLine(it.timeMs) }
                            },
                    )

                    Spacer(Modifier.height(18.dp))

                    // Full active lyric line at large Original-class scale (`28.sp` ExtraBold).
                    val lineAnnotated = remember(
                        wordState.words,
                        wordState.activeIndex,
                        heroColor,
                        sungColor,
                        unsungColor,
                    ) {
                        buildActiveLineAnnotated(
                            words = wordState.words,
                            activeIndex = wordState.activeIndex,
                            heroColor = heroColor,
                            sungColor = sungColor,
                            unsungColor = unsungColor,
                        )
                    }
                    Text(
                        text = lineAnnotated,
                        fontSize = 28.sp,
                        lineHeight = 36.sp,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Start,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                currentLine?.let { onSeekToLine(it.timeMs) }
                            },
                    )

                    if (nextLine != null) {
                        Spacer(Modifier.height(22.dp))
                        FloatingContextLine(
                            text = nextLine.text,
                            color = unsungColor.copy(alpha = 0.65f),
                            onClick = { onSeekToLine(nextLine.timeMs) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RelocPlainWordFallback(
    lines: List<LyricLine>,
    controlsOpen: Boolean,
    onRevealControls: () -> Unit,
    onScrollingChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = relocColors()
    val listState = rememberLazyListState()
    val keepScroll = remember(listState) { keepScrollInList(listState) }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect(onScrollingChange)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = !controlsOpen,
                onClick = onRevealControls,
            ),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .bleedHorizontally(PLAYER_GUTTER)
                .nestedScroll(keepScroll)
                .fadingEdges(),
            contentPadding = PaddingValues(
                top = 24.dp,
                bottom = 220.dp,
                start = PLAYER_GUTTER,
                end = PLAYER_GUTTER,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            itemsIndexed(lines, key = { idx, _ -> "plain-word-$idx" }) { idx, line ->
                val trimmed = line.text.trim()
                when {
                    trimmed.isEmpty() -> Spacer(Modifier.height(10.dp))
                    isGeniusSectionHeader(trimmed) -> {
                        val title = trimmed.removePrefix("[").removeSuffix("]").trim().uppercase()
                        Text(
                            text = "[$title]",
                            color = colors.dim,
                            fontSize = 14.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp,
                            modifier = Modifier.padding(top = if (idx == 0) 0.dp else 14.dp),
                        )
                    }
                    else -> Text(
                        text = trimmed,
                        color = colors.white.copy(alpha = 0.94f),
                        fontSize = 30.sp,
                        lineHeight = 38.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingContextLine(
    text: String,
    color: Color,
    onClick: () -> Unit,
) {
    Text(
        text = text.trim(),
        color = color,
        fontSize = 24.sp,
        lineHeight = 31.sp,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Start,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
    )
}

@Composable
private fun SteppedAsciiDots(
    active: Boolean,
    color: Color,
) {
    val tick = rememberAsciiTick(fps = 4, active = active)
    val frame = when (if (active) tick % 4 else 2) {
        0 -> "."
        1 -> ". ."
        2 -> ". . ."
        else -> "  . ."
    }
    Text(
        text = frame,
        color = color,
        fontSize = 38.sp,
        lineHeight = 44.sp,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Black,
        letterSpacing = 2.sp,
        maxLines = 1,
    )
}
