package com.music.bitchord.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import kotlin.math.pow

// 100% pure monochrome darkroom palette (`r == g == b` on every single color — zero chroma).
private val WordCardBg = Color(0xFF060606)
private val WordCardBorder = Color(0xFF222222)
private val WordBarBg = Color(0xFF0C0C0C)
private val WordBadgeBg = Color(0xFF1A1A1A)
private val WordBadgeBorder = Color(0xFF2E2E2E)
private val WordBadgeFg = Color(0xFFDCDCDC)
private val WordPrevText = Color(0xFF4E4E4E)
private val WordHeroText = Color(0xFFFFFFFF)
private val WordTrackBg = Color(0xFF242424)
private val WordSungText = Color(0xFFC0C0C0)
private val WordUnsungText = Color(0xFF525252)
private val WordNextText = Color(0xFF6A6A6A)
private val WordNextFarText = Color(0xFF383838)
private val WordMutedText = Color(0xFF7A7A7A)
private val WordOrbDim = Color(0xFF3A3A3A)
private val WordPlainText = Color(0xFFD0D0D0)
private val WordSectionBg = Color(0xFF161616)
private val WordSectionBorder = Color(0xFF2C2C2C)

/** Exposed for unit tests verifying every surface/text tone in Word mode stays strictly monochrome. */
internal fun relocWordSurfaceColors(): List<Pair<String, Color>> = listOf(
    "WordCardBg" to WordCardBg,
    "WordCardBorder" to WordCardBorder,
    "WordBarBg" to WordBarBg,
    "WordBadgeBg" to WordBadgeBg,
    "WordBadgeBorder" to WordBadgeBorder,
    "WordBadgeFg" to WordBadgeFg,
    "WordPrevText" to WordPrevText,
    "WordHeroText" to WordHeroText,
    "WordTrackBg" to WordTrackBg,
    "WordSungText" to WordSungText,
    "WordUnsungText" to WordUnsungText,
    "WordNextText" to WordNextText,
    "WordNextFarText" to WordNextFarText,
    "WordMutedText" to WordMutedText,
    "WordOrbDim" to WordOrbDim,
    "WordPlainText" to WordPlainText,
    "WordSectionBg" to WordSectionBg,
    "WordSectionBorder" to WordSectionBorder,
)

internal data class ActiveWordState(
    val words: List<String>,
    val activeIndex: Int,
    val wordProgress: Float,
    val lineProgress: Float,
    val usesWordTimestamps: Boolean,
)

private enum class OrbitalMode {
    Orbit,
    Pulse,
}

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

private fun heroTypographyFor(word: String): HeroTypography {
    val w = approxDisplayWidth(word)
    return when {
        w <= 6 -> HeroTypography(44.sp, 50.sp, 2.0.sp, maxLines = 1)
        w <= 9 -> HeroTypography(41.sp, 47.sp, 1.4.sp, maxLines = 1)
        w <= 12 -> HeroTypography(38.sp, 44.sp, 0.8.sp, maxLines = 1)
        w <= 16 -> HeroTypography(30.sp, 36.sp, 0.4.sp, maxLines = 1)
        else -> HeroTypography(24.sp, 30.sp, 0.2.sp, maxLines = 2)
    }
}

private fun buildActiveLineAnnotated(words: List<String>, activeIndex: Int): AnnotatedString =
    buildAnnotatedString {
        words.forEachIndexed { idx, word ->
            if (idx > 0) append(" ")
            val start = length
            append(word)
            val style = when {
                idx < activeIndex -> SpanStyle(
                    color = WordSungText,
                    fontWeight = FontWeight.Medium,
                )
                idx == activeIndex -> SpanStyle(
                    color = WordHeroText,
                    fontWeight = FontWeight.Bold,
                )
                else -> SpanStyle(
                    color = WordUnsungText,
                    fontWeight = FontWeight.Normal,
                )
            }
            addStyle(style, start, length)
        }
    }

private fun monochromeGray(fraction: Float): Color {
    val g = fraction.coerceIn(0f, 1f)
    return Color(red = g, green = g, blue = g, alpha = 1f)
}

/**
 * Reloc pure-monochrome per-word ("per-kata") spotlight lyrics view:
 * - 100% pure neutral grayscale (`r == g == b`, zero color)
 * - Uses real [LyricLine.words] timestamps when present, falling back to [pickWeightedWord]
 * - Centered oversized uppercase monospace hero word with precision progress hairline underneath
 * - Intro orbital (`●  ·  ·` + `WAITING FOR VOCALS`) and instrumental (`·  ●  ·` + `INSTRUMENTAL`)
 * - Honest scrollable `PLAIN · NO TIMING` view for untimed lyrics (zero fake timing, zero seek)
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
    val cardShape = RoundedCornerShape(6.dp)
    if (!isSynced) {
        RelocPlainWordFallback(
            lines = lines,
            controlsOpen = controlsOpen,
            onRevealControls = onRevealControls,
            onScrollingChange = onScrollingChange,
            cardShape = cardShape,
            modifier = modifier,
        )
        return
    }

    LaunchedEffect(trackKey, isSynced) {
        onScrollingChange(false)
    }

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
    val upcomingLines = remember(lines, activeIdx) {
        val start = if (activeIdx < 0) 0 else activeIdx + 1
        val out = ArrayList<LyricLine>(2)
        for (i in start until lines.size) {
            if (lines[i].text.isNotBlank()) {
                out += lines[i]
                if (out.size == 2) break
            }
        }
        out
    }

    val footerStatus = when {
        activeIdx < 0 -> "INTRO"
        wordState == null -> "INSTRUMENTAL"
        !isPlaying -> "PAUSED"
        wordState.usesWordTimestamps -> "WORD SYNC"
        else -> "WEIGHTED"
    }
    val footerMeta = when {
        activeIdx < 0 -> "0/${lines.size}"
        wordState == null -> "Ln ${activeIdx + 1}/${lines.size}"
        else -> "Ln ${activeIdx + 1}/${lines.size} · ${wordState.activeIndex + 1}/${wordState.words.size}"
    }

    Column(
        modifier = modifier
            .clip(cardShape)
            .background(WordCardBg)
            .border(1.dp, WordCardBorder, cardShape),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(WordCardBg)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = !controlsOpen,
                    onClick = onRevealControls,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                when {
                    activeIdx < 0 -> {
                        MonochromeOrbitalDots(
                            mode = OrbitalMode.Orbit,
                            animate = isPlaying && !reduceMotion,
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "WAITING FOR VOCALS",
                            color = WordMutedText,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.8.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                        val firstVocal = upcomingLines.firstOrNull()
                        if (firstVocal != null) {
                            Spacer(Modifier.height(28.dp))
                            SeekableContextLine(
                                text = firstVocal.text,
                                color = WordPrevText,
                                fontSize = 13.5.sp,
                                onClick = { onSeekToLine(firstVocal.timeMs) },
                            )
                        }
                    }

                    wordState == null -> {
                        if (prevLine != null) {
                            SeekableContextLine(
                                text = prevLine.text,
                                color = WordPrevText,
                                fontSize = 13.5.sp,
                                onClick = { onSeekToLine(prevLine.timeMs) },
                            )
                            Spacer(Modifier.height(26.dp))
                        }
                        MonochromeOrbitalDots(
                            mode = OrbitalMode.Pulse,
                            animate = isPlaying && !reduceMotion,
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "INSTRUMENTAL",
                            color = WordMutedText,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.8.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                        if (upcomingLines.isNotEmpty()) {
                            Spacer(Modifier.height(26.dp))
                            UpcomingContextLines(
                                lines = upcomingLines,
                                onSeekToLine = onSeekToLine,
                            )
                        }
                    }

                    else -> {
                        val activeWord = wordState.words[wordState.activeIndex]
                        val heroText = activeWord.uppercase()
                        val heroType = heroTypographyFor(heroText)
                        val popAnim = remember { Animatable(1f) }
                        LaunchedEffect(trackKey, activeIdx, wordState.activeIndex, reduceMotion) {
                            if (reduceMotion) {
                                popAnim.snapTo(1f)
                            } else {
                                popAnim.snapTo(0f)
                                popAnim.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(
                                        durationMillis = 155,
                                        easing = FastOutSlowInEasing,
                                    ),
                                )
                            }
                        }

                        if (prevLine != null) {
                            SeekableContextLine(
                                text = prevLine.text,
                                color = WordPrevText,
                                fontSize = 13.5.sp,
                                onClick = { onSeekToLine(prevLine.timeMs) },
                            )
                            Spacer(Modifier.height(22.dp))
                        }

                        // Hero centered oversized bold uppercase active word.
                        Text(
                            text = heroText,
                            color = WordHeroText,
                            fontSize = heroType.fontSize,
                            lineHeight = heroType.lineHeight,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            letterSpacing = heroType.letterSpacing,
                            textAlign = TextAlign.Center,
                            maxLines = heroType.maxLines,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    val p = popAnim.value
                                    val s = if (reduceMotion) 1f else 0.93f + 0.07f * p
                                    scaleX = s
                                    scaleY = s
                                    alpha = if (reduceMotion) 1f else 0.58f + 0.42f * p
                                    translationY = if (reduceMotion) 0f else (1f - p) * 4f
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) {
                                    currentLine?.let { onSeekToLine(it.timeMs) }
                                },
                        )

                        Spacer(Modifier.height(12.dp))

                        // Thin precision progress hairline directly underneath the active word.
                        val fillFraction = (
                            if (reduceMotion) wordState.lineProgress else wordState.wordProgress
                            ).let { if (it.isNaN()) 0f else it.coerceIn(0f, 1f) }
                        Box(
                            modifier = Modifier
                                .widthIn(max = 360.dp)
                                .fillMaxWidth(0.62f)
                                .height(2.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(WordTrackBg),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fillFraction)
                                    .height(2.dp)
                                    .background(WordHeroText),
                            )
                        }

                        Spacer(Modifier.height(18.dp))

                        // Full active lyric line with sung / active / unsung monochrome contrast.
                        val lineAnnotated = remember(wordState.words, wordState.activeIndex) {
                            buildActiveLineAnnotated(wordState.words, wordState.activeIndex)
                        }
                        Text(
                            text = lineAnnotated,
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) {
                                    currentLine?.let { onSeekToLine(it.timeMs) }
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        )

                        if (upcomingLines.isNotEmpty()) {
                            Spacer(Modifier.height(20.dp))
                            UpcomingContextLines(
                                lines = upcomingLines,
                                onSeekToLine = onSeekToLine,
                            )
                        }
                    }
                }
            }
        }

        RelocWordFooterBar(
            badge = "WORD",
            status = footerStatus,
            meta = footerMeta,
        )
    }
}

@Composable
private fun RelocPlainWordFallback(
    lines: List<LyricLine>,
    controlsOpen: Boolean,
    onRevealControls: () -> Unit,
    onScrollingChange: (Boolean) -> Unit,
    cardShape: RoundedCornerShape,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect(onScrollingChange)
    }
    val nonBlankCount = remember(lines) { lines.count { it.text.isNotBlank() } }
    val noun = if (nonBlankCount == 1) "line" else "lines"

    Column(
        modifier = modifier
            .clip(cardShape)
            .background(WordCardBg)
            .border(1.dp, WordCardBorder, cardShape),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(WordCardBg)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = !controlsOpen,
                    onClick = onRevealControls,
                ),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(lines, key = { idx, _ -> "plain-word-$idx" }) { idx, line ->
                    val trimmed = line.text.trim()
                    when {
                        trimmed.isEmpty() -> Spacer(Modifier.height(10.dp))
                        isGeniusSectionHeader(trimmed) -> {
                            val title = trimmed.removePrefix("[").removeSuffix("]").trim().uppercase()
                            val chipShape = RoundedCornerShape(4.dp)
                            Box(
                                modifier = Modifier
                                    .padding(top = if (idx == 0) 0.dp else 10.dp, bottom = 2.dp)
                                    .clip(chipShape)
                                    .background(WordSectionBg)
                                    .border(1.dp, WordSectionBorder, chipShape)
                                    .padding(horizontal = 10.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = title,
                                    color = WordMutedText,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.4.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        else -> Text(
                            text = trimmed,
                            color = WordPlainText,
                            fontSize = 15.5.sp,
                            lineHeight = 23.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        RelocWordFooterBar(
            badge = null,
            status = "PLAIN · NO TIMING",
            meta = "$nonBlankCount $noun",
        )
    }
}

@Composable
private fun SeekableContextLine(
    text: String,
    color: Color,
    fontSize: TextUnit,
    onClick: () -> Unit,
) {
    Text(
        text = text.trim(),
        color = color,
        fontSize = fontSize,
        lineHeight = (fontSize.value + 6f).sp,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
private fun UpcomingContextLines(
    lines: List<LyricLine>,
    onSeekToLine: (Long) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        lines.forEachIndexed { step, line ->
            SeekableContextLine(
                text = line.text,
                color = if (step == 0) WordNextText else WordNextFarText,
                fontSize = if (step == 0) 14.sp else 13.sp,
                onClick = { onSeekToLine(line.timeMs) },
            )
        }
    }
}

@Composable
private fun MonochromeOrbitalDots(
    mode: OrbitalMode,
    animate: Boolean,
) {
    val phase = if (animate) {
        val transition = rememberInfiniteTransition(label = "relocWordOrbital")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = if (mode == OrbitalMode.Orbit) 1_140 else 920,
                    easing = LinearEasing,
                ),
                repeatMode = if (mode == OrbitalMode.Orbit) RepeatMode.Restart else RepeatMode.Reverse,
            ),
            label = "relocWordOrbitalPhase",
        )
        value
    } else {
        0f
    }

    val activeSlot = when (mode) {
        OrbitalMode.Orbit -> if (animate) ((phase * 3f).toInt() % 3) else 0
        OrbitalMode.Pulse -> 1
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (slot in 0 until 3) {
            val isLit = slot == activeSlot
            val dotColor = when (mode) {
                OrbitalMode.Orbit -> if (isLit) {
                    WordHeroText
                } else if (animate && slot == (activeSlot + 2) % 3) {
                    WordMutedText
                } else {
                    WordOrbDim
                }
                OrbitalMode.Pulse -> if (isLit) {
                    if (animate) monochromeGray(0.55f + 0.45f * phase) else WordHeroText
                } else {
                    if (animate) monochromeGray(0.24f + 0.24f * (1f - phase)) else WordOrbDim
                }
            }
            Text(
                text = if (isLit) "●" else "·",
                color = dotColor,
                fontSize = 18.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun RelocWordFooterBar(
    badge: String?,
    status: String,
    meta: String,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(WordCardBorder),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(WordBarBg)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (badge != null) {
                val badgeShape = RoundedCornerShape(4.dp)
                Box(
                    modifier = Modifier
                        .clip(badgeShape)
                        .background(WordBadgeBg)
                        .border(1.dp, WordBadgeBorder, badgeShape)
                        .padding(horizontal = 6.dp, vertical = 1.5.dp),
                ) {
                    Text(
                        text = badge,
                        color = WordBadgeFg,
                        fontSize = 9.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        maxLines = 1,
                    )
                }
            }
            Text(
                text = status,
                color = WordMutedText,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.8.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = meta,
                color = WordMutedText,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
            )
        }
    }
}
