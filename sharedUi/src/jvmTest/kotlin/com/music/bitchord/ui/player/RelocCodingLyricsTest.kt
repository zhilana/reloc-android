package com.music.bitchord.ui.player

import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.lyrics.LyricWord
import com.music.bitchord.data.settings.RelocCodeLang
import com.music.bitchord.data.settings.RelocLyricStyle
import com.music.bitchord.ui.theme.RelocDarkColors
import com.music.bitchord.ui.theme.RelocLightColors
import com.music.bitchord.ui.theme.buildAsciiVinylLines
import com.music.bitchord.ui.theme.pixelsToAsciiGrid
import com.music.bitchord.ui.theme.quantizeAsciiAngle
import com.music.bitchord.ui.theme.quantizeAsciiLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

class RelocCodingLyricsTest {
    @Test
    fun generatesPrettierTokensWithEscapesForAllLanguages() {
        for (lang in RelocCodeLang.entries) {
            for (idx in 0 until 8) {
                val segs = codeSegmentsForLyric("I'm saying \"hello\" `now`", idx, lang)
                val joined = segs.joinToString("") { it.text }
                assertTrue("missing text for $lang/$idx: $joined", joined.contains("hello"))
                assertTrue("missing Quote token for $lang/$idx", segs.any { it.tok == CodeTok.Quote })
                assertTrue("missing Escape token for $lang/$idx", segs.any { it.tok == CodeTok.Escape })
            }
            val gap = codeSegmentsForLyric("   ", 0, lang)
            assertEquals(CodeTok.Comment, gap.first().tok)
        }
        assertEquals("v_return", snakeIdent("return home now", 1, "x"))
        assertEquals("everyQuiet", camelIdent("every quiet note", 2, "x"))
        assertEquals("midnight_groove.rs", trackFilename("Midnight Groove", RelocCodeLang.RUST))
        assertEquals("midnight_groove.py", trackFilename("Midnight Groove", RelocCodeLang.PYTHON))
        assertEquals("midnight_groove.js", trackFilename("Midnight Groove", RelocCodeLang.JAVASCRIPT))
    }

    @Test
    fun rainbowBracketsMatchDepthAndIgnoreStringParens() {
        val nested = codeSegmentsForLyric("hi (ok)", 4, RelocCodeLang.RUST)
        val flat = flattenCodeSegments(nested, bodyBracketDepth(RelocCodeLang.RUST))
        val brackets = flat.filter { it.ch in setOf('{', '}', '(', ')') }.map { it.ch to it.tok }
        assertEquals(
            listOf(
                '{' to CodeTok.Br1,
                '(' to CodeTok.Br2,
                '(' to CodeTok.Str,
                ')' to CodeTok.Str,
                ')' to CodeTok.Br2,
                '}' to CodeTok.Br1,
            ),
            brackets,
        )
        val (closeRust, depthRust) = footerSegments("Midnight Groove", RelocCodeLang.RUST)
        assertEquals(CodeTok.Br0, flattenCodeSegments(closeRust, depthRust).first().tok)
        val (closePy, _) = footerSegments("Midnight Groove", RelocCodeLang.PYTHON)
        assertEquals("midnight_groove(\"live\")", closePy.joinToString("") { it.text })
    }

    @Test
    fun activeCueAndTypingStartAtZeroWithNoFutureSpoilers() {
        val cues = listOf(
            LyricLine(timeMs = 60_000L, text = "Shadows drift"),
            LyricLine(timeMs = 66_000L, text = "Needle drops"),
            LyricLine(timeMs = 90_000L, text = "Stillness remains"),
        )
        assertEquals(-1, activeCueIndex(cues, 10_000L))
        assertEquals(0, activeCueIndex(cues, 60_000L))
        assertEquals(1, activeCueIndex(cues, 75_000L))
        assertEquals(2, activeCueIndex(cues, 94_500L))

        // Exact cue start reveals 0 chars
        assertEquals(
            0,
            visibleCharCount(
                totalChars = 40,
                posMs = 60_000L,
                startMs = 60_000L,
                nextStartMs = 66_000L,
                knownEndMs = null,
                isLast = false,
                durationMs = 180_000L,
                reduceMotion = false,
            ),
        )
        // Final cue completes promptly during a long outro (~4.5s after 90s)
        assertEquals(
            40,
            visibleCharCount(
                totalChars = 40,
                posMs = 94_500L,
                startMs = 90_000L,
                nextStartMs = null,
                knownEndMs = null,
                isLast = true,
                durationMs = 180_000L,
                reduceMotion = false,
            ),
        )
        assertEquals(185_000L, parseDurationTextMs("3:05"))
        assertEquals(3_723_000L, parseDurationTextMs("1:02:03"))
    }

    @Test
    fun pickWeightedWordGivesLongerWordsMoreTimeAndClampsBounds() {
        val words = listOf("I", "remember", "everything")
        assertEquals(0 to 0f, pickWeightedWord(words, -0.5f))
        assertEquals(0 to 0f, pickWeightedWord(words, 0f))
        assertEquals(0 to 0f, pickWeightedWord(words, Float.NaN))
        // Short word "I" finishes well before 1/3 (0.33).
        assertEquals(1, pickWeightedWord(words, 0.25f).first)
        assertEquals(1, pickWeightedWord(words, 0.45f).first)
        assertEquals(2, pickWeightedWord(words, 0.90f).first)
        assertEquals(2 to 1f, pickWeightedWord(words, 1f))
        assertEquals(2 to 1f, pickWeightedWord(words, 1.5f))

        // Estimate proportional share across 1000 samples: len("everything") > len("remember") > len("I").
        val counts = IntArray(3)
        for (step in 0 until 1_000) {
            val p = (step + 0.5f) / 1_000f
            val (idx, local) = pickWeightedWord(words, p)
            assertTrue("local progress out of bounds: $local", local in 0f..1f)
            counts[idx]++
        }
        assertTrue(
            "expected increasing time share (counts=${counts.toList()})",
            counts[0] < counts[1] && counts[1] < counts[2],
        )

        // Trailing punctuation pause grants extra share over identical unpunctuated word.
        val punctuated = listOf("stop.", "stop")
        assertEquals(0, pickWeightedWord(punctuated, 0.52f).first)

        // Single-word and empty-list edge cases.
        assertEquals(0 to 0f, pickWeightedWord(emptyList(), 0.5f))
        assertEquals(0 to 0.4f, pickWeightedWord(listOf("echo"), 0.4f))
        assertEquals(0 to 1f, pickWeightedWord(listOf("echo"), 2f))
    }

    @Test
    fun resolveActiveWordPrefersRealWordTimestampsAndHandlesGaps() {
        val wordSynced = LyricLine(
            timeMs = 1_000L,
            text = "I stayed forever",
            words = listOf(
                LyricWord(startMs = 1_000L, endMs = 3_000L, text = "I"),
                LyricWord(startMs = 3_500L, endMs = 4_000L, text = "stayed"),
                LyricWord(startMs = 4_000L, endMs = 5_000L, text = "forever"),
            ),
        )
        // Even halfway through the line (2.5s), short word "I" is still active because of real word timing.
        val heldFirst = resolveActiveWord(wordSynced, posMs = 2_500L, nextStartMs = 6_000L, durationMs = 60_000L)
        assertNotNull(heldFirst)
        assertTrue(heldFirst!!.usesWordTimestamps)
        assertEquals(0, heldFirst.activeIndex)
        assertEquals(0.75f, heldFirst.wordProgress, 0.001f)

        // Inter-word pause (3.25s between 3.0s and 3.5s) holds on completed previous word without jumping early.
        val pauseHold = resolveActiveWord(wordSynced, posMs = 3_250L, nextStartMs = 6_000L, durationMs = 60_000L)
        assertEquals(0, pauseHold!!.activeIndex)
        assertEquals(1f, pauseHold.wordProgress, 0.001f)

        // Exact boundary 4.0s transitions directly to word 2 ("forever").
        val boundary = resolveActiveWord(wordSynced, posMs = 4_000L, nextStartMs = 6_000L, durationMs = 60_000L)
        assertEquals(2, boundary!!.activeIndex)
        assertEquals(0f, boundary.wordProgress, 0.001f)

        // Line-synced cue uses weighted fallback.
        val lineSynced = LyricLine(timeMs = 10_000L, text = "I remember everything")
        val weighted = resolveActiveWord(lineSynced, posMs = 12_500L, nextStartMs = 20_000L, durationMs = 60_000L)
        assertNotNull(weighted)
        assertFalse(weighted!!.usesWordTimestamps)
        assertEquals(1, weighted.activeIndex)

        // Blank instrumental cue returns null.
        assertNull(resolveActiveWord(LyricLine(timeMs = 20_000L, text = "   "), 21_000L, 25_000L, 60_000L))
    }

    @Test
    fun relocLyricStyleIncludesOriginalCodingAndWord() {
        assertEquals(
            listOf(RelocLyricStyle.ORIGINAL, RelocLyricStyle.CODING, RelocLyricStyle.WORD),
            RelocLyricStyle.entries,
        )
        assertEquals(
            listOf("Original", "Coding", "Word"),
            RelocLyricStyle.entries.map { it.label },
        )
    }

    @Test
    fun codingAndWordSurfacesAreStrictlyNeutralGrayscale() {
        val codingSurfaces = relocCodingSurfaceColors()
        assertTrue(codingSurfaces.isNotEmpty())
        for ((name, color) in codingSurfaces) {
            assertTrue(
                "Coding surface $name has chromatic tint (r=${color.red}, g=${color.green}, b=${color.blue})",
                color.red == color.green && color.green == color.blue,
            )
        }
        val wordColors = relocWordSurfaceColors()
        assertTrue(wordColors.isNotEmpty())
        for ((name, color) in wordColors) {
            assertTrue(
                "Word palette color $name has chromatic tint (r=${color.red}, g=${color.green}, b=${color.blue})",
                color.red == color.green && color.green == color.blue,
            )
        }
    }

    @Test
    fun darkroomAndPaperThemesAreStrictlyMonochrome() {
        val allThemeColors = listOf(
            "dark.void" to RelocDarkColors.void,
            "dark.surface" to RelocDarkColors.surface,
            "dark.surfaceElevated" to RelocDarkColors.surfaceElevated,
            "dark.well" to RelocDarkColors.well,
            "dark.hairline" to RelocDarkColors.hairline,
            "dark.hairlineStrong" to RelocDarkColors.hairlineStrong,
            "dark.ash" to RelocDarkColors.ash,
            "dark.dim" to RelocDarkColors.dim,
            "dark.silver" to RelocDarkColors.silver,
            "dark.ink" to RelocDarkColors.ink,
            "dark.white" to RelocDarkColors.white,
            "light.void" to RelocLightColors.void,
            "light.surface" to RelocLightColors.surface,
            "light.surfaceElevated" to RelocLightColors.surfaceElevated,
            "light.well" to RelocLightColors.well,
            "light.hairline" to RelocLightColors.hairline,
            "light.hairlineStrong" to RelocLightColors.hairlineStrong,
            "light.ash" to RelocLightColors.ash,
            "light.dim" to RelocLightColors.dim,
            "light.silver" to RelocLightColors.silver,
            "light.ink" to RelocLightColors.ink,
            "light.white" to RelocLightColors.white,
        )
        for ((name, color) in allThemeColors) {
            assertTrue(
                "Theme token $name must be pure grayscale (r=${color.red}, g=${color.green}, b=${color.blue})",
                color.red == color.green && color.green == color.blue,
            )
        }
        assertTrue(RelocDarkColors.isDark)
        assertFalse(RelocLightColors.isDark)
        // Darkroom has dark void & bright ink; Paper has bright void & dark ink.
        assertTrue(RelocDarkColors.void.red < RelocDarkColors.white.red)
        assertTrue(RelocLightColors.void.red > RelocLightColors.white.red)
    }

    @Test
    fun asciiCoverGridAndSteppedQuantizersAreDeterministic() {
        // Horizontal gradient: left half black, right half white.
        val w = 8
        val h = 8
        val pixels = IntArray(w * h) { idx ->
            val x = idx % w
            if (x < 4) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        }
        val grid = pixelsToAsciiGrid(pixels, w, h, cols = 8, rows = 6)
        assertEquals(8, grid.cols)
        assertEquals(6, grid.rows)
        assertEquals(48, grid.shades.size)
        for (s in grid.shades) {
            assertTrue("shade out of 0..9: $s", s in 0..9)
        }
        // Left column darker than right column.
        assertTrue(grid.shades[0] < grid.shades[7])

        // Quantized angle wraps cleanly into discrete 15-degree steps.
        assertEquals(0f, quantizeAsciiAngle(2f, steps = 24), 0.001f)
        assertEquals(15f, quantizeAsciiAngle(14f, steps = 24), 0.001f)
        assertEquals(345f, quantizeAsciiAngle(-14f, steps = 24), 0.001f)
        // Quantized level clamps to [0, 1] and snaps to discrete notches.
        assertEquals(0f, quantizeAsciiLevel(-0.2f, levels = 4), 0.001f)
        assertEquals(0.5f, quantizeAsciiLevel(0.48f, levels = 4), 0.001f)
        assertEquals(1f, quantizeAsciiLevel(1.3f, levels = 4), 0.001f)
    }

    @Test
    fun asciiVinylMatrixAndRotarySpinScrubMathWorkCleanly() {
        val frame0 = buildAsciiVinylLines(cols = 23, rows = 23, angleDeg = 0f, grabbed = false)
        val frame90 = buildAsciiVinylLines(cols = 23, rows = 23, angleDeg = 90f, grabbed = false)
        assertEquals(23, frame0.size)
        assertTrue(frame0.all { it.length == 23 })
        // Pure printable 7-bit ASCII characters only.
        assertTrue(frame0.all { row -> row.all { ch -> ch.code in 32..126 } })
        // Center spindle hole stays hollow space.
        assertEquals(' ', frame0[11][11])
        // Rotating by 90 degrees changes the ASCII disc frame.
        assertNotEquals(frame0, frame90)

        // Branch-cut wrapping across +pi -> -pi stays a tiny positive delta, not ~-350 deg.
        val crossRight = normalizeAngleDeltaDeg(
            prevRad = (PI - 0.1).toFloat(),
            currRad = (-PI + 0.1).toFloat(),
        )
        assertEquals(0.2f * (180f / PI.toFloat()), crossRight, 0.2f)

        val crossLeft = normalizeAngleDeltaDeg(
            prevRad = (-PI + 0.1).toFloat(),
            currRad = (PI - 0.1).toFloat(),
        )
        assertEquals(-0.2f * (180f / PI.toFloat()), crossLeft, 0.2f)

        // Full 360-degree clockwise turn scrubs +30 seconds; counter-clockwise scrubs -30 seconds.
        assertEquals(30_000L, computeRotarySeekDeltaMs(360f))
        assertEquals(-15_000L, computeRotarySeekDeltaMs(-180f))
        assertEquals(0L, computeRotarySeekDeltaMs(Float.NaN))
        assertEquals("[+12s]", formatAsciiScrubHud(12_400L))
        assertEquals("[-05s]", formatAsciiScrubHud(-5_200L))
    }
}
