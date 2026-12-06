package com.music.bitchord.ui.player

import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.settings.RelocCodeLang
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
}
