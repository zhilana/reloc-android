package com.music.bitchord.ui.player

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.DragInteraction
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.settings.RelocCodeLang
import com.music.bitchord.data.settings.RelocLyricStyle
import kotlinx.coroutines.launch
import kotlin.math.pow
import kotlin.math.roundToInt

// Strictly neutral darkroom surfaces (`r == g == b`) — zero blue or chromatic tint on any box.
private val CodeBg = Color(0xFF070707)
private val CodeActiveBg = Color(0xFF131313)
private val CodeFlashBg = Color(0xFF262626)
private val CodeOutputBg = Color(0xFF0A0A0A)
private val CodeOutHeadBg = Color(0xFF111111)
private val CodeStatusBg = Color(0xFF0D0D0D)
private val CodeBadgeBg = Color(0xFF1A1A1A)
private val CodeBorder = Color(0xFF262626)
private val CodeRule = Color(0xFF262626)
private val CodeGutterActive = Color(0xFF7A7A7A)
private val CodeGutterNum = Color(0xFF565656)
private val CodeTilde = Color(0xFF2C2C2C)
private val CodeFg = Color(0xFFDCDCDC)
private val CodeMuted = Color(0xFF8C8C8C)
private val CodeChipBg = Color(0xFF0C0C0C)
private val CodeChipBorder = Color(0xFF2E2E2E)

/** Exposed for unit tests verifying every surface/chrome color stays strictly neutral grayscale. */
internal fun relocCodingSurfaceColors(): List<Pair<String, Color>> = listOf(
    "CodeBg" to CodeBg,
    "CodeActiveBg" to CodeActiveBg,
    "CodeFlashBg" to CodeFlashBg,
    "CodeOutputBg" to CodeOutputBg,
    "CodeOutHeadBg" to CodeOutHeadBg,
    "CodeStatusBg" to CodeStatusBg,
    "CodeBadgeBg" to CodeBadgeBg,
    "CodeBorder" to CodeBorder,
    "CodeRule" to CodeRule,
    "CodeGutterActive" to CodeGutterActive,
    "CodeGutterNum" to CodeGutterNum,
    "CodeTilde" to CodeTilde,
    "CodeFg" to CodeFg,
    "CodeMuted" to CodeMuted,
    "CodeChipBg" to CodeChipBg,
    "CodeChipBorder" to CodeChipBorder,
)

// Prettier / One Dark Pro syntax text colors (applied strictly to code tokens only).
private val SynPurple = Color(0xFFC678DD)
private val SynBlue = Color(0xFF61AFEF)
private val SynCyan = Color(0xFF56B6C2)
private val SynCoral = Color(0xFFE06C75)
private val SynGold = Color(0xFFE5C07B)
private val SynOrange = Color(0xFFD19A66)
private val SynGreen = Color(0xFF9EDA86)
private val SynGreenPlain = Color(0xFF90CA7C)
private val SynGreenSoft = Color(0xFF7AAC6C)
private val SynGreenDone = Color(0xFF7DDA8E)
private val SynSlate = Color(0xFF8A8A8A)
private val SynComment = Color(0xFF6E7681)

internal enum class CodeTok {
    Kw,
    Fn,
    Macro,
    Var,
    Special,
    Type,
    Op,
    Punct,
    Br0,
    Br1,
    Br2,
    Quote,
    Escape,
    Str,
    Comment,
    Plain,
}

internal enum class CodeRowTone {
    Header,
    Past,
    Active,
    PlainDoc,
}

internal data class CodeSegment(val tok: CodeTok, val text: String)

internal data class FlatCodeChar(val ch: Char, val tok: CodeTok)

private data class RenderedCodeRow(
    val key: String,
    val lineNo: Int,
    val seekMs: Long?,
    val tone: CodeRowTone,
    val text: AnnotatedString,
)

private enum class CodeBadge(val label: String, val fg: Color) {
    Insert("INSERT", SynGreen),
    Done("DONE", SynGreenDone),
    Normal("NORMAL", Color.White),
    Paused("PAUSED", SynGold),
    Ready("READY", Color(0xFFC0C0C0)),
    ReadOnly("READONLY", Color(0xFFA4A4A4)),
}

private val ReservedWords = setOf(
    "fn", "let", "mut", "if", "else", "match", "loop", "for", "in", "while",
    "return", "async", "await", "type", "struct", "enum", "impl", "pub", "mod", "use",
    "self", "super", "true", "false", "def", "class", "yield", "from", "import", "none",
    "pass", "with", "as", "and", "or", "not", "is", "try", "except", "lambda",
    "const", "var", "function", "new", "this", "null", "switch", "case", "break", "continue",
    "default", "export", "typeof", "void", "do",
)

private fun scaleRgb(color: Color, factor: Float): Color = Color(
    red = (color.red * factor).coerceIn(0f, 1f),
    green = (color.green * factor).coerceIn(0f, 1f),
    blue = (color.blue * factor).coerceIn(0f, 1f),
    alpha = color.alpha,
)

private fun bracketTok(depth: Int): CodeTok = when (depth % 3) {
    0 -> CodeTok.Br0
    1 -> CodeTok.Br1
    else -> CodeTok.Br2
}

internal fun bodyBracketDepth(lang: RelocCodeLang): Int = when (lang) {
    RelocCodeLang.RUST, RelocCodeLang.JAVASCRIPT -> 1
    RelocCodeLang.PYTHON -> 0
}

private fun asciiWords(text: String): List<String> {
    val out = mutableListOf<String>()
    val cur = StringBuilder()
    for (ch in text) {
        when {
            ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' -> cur.append(ch.lowercaseChar())
            ch == '\'' || ch == '’' -> Unit // join contractions ("don't" -> "dont")
            cur.isNotEmpty() -> {
                out += cur.toString()
                cur.setLength(0)
            }
        }
    }
    if (cur.isNotEmpty()) out += cur.toString()
    return out
}

internal fun snakeIdent(text: String, maxWords: Int, fallback: String): String {
    val words = asciiWords(text).filter { it.isNotEmpty() }.take(maxWords)
    if (words.isEmpty()) return fallback
    var joined = words.joinToString("_")
    if (joined.length > 16) joined = joined.substring(0, 16).trimEnd('_')
    return if (joined.isEmpty() || joined[0].isDigit() || joined in ReservedWords) {
        "v_$joined"
    } else {
        joined
    }
}

internal fun camelIdent(text: String, maxWords: Int, fallback: String): String {
    val words = asciiWords(text).filter { it.isNotEmpty() }.take(maxWords)
    if (words.isEmpty()) return fallback
    val sb = StringBuilder()
    words.forEachIndexed { idx, w ->
        if (idx == 0) {
            sb.append(w)
        } else if (w.isNotEmpty()) {
            sb.append(w[0].uppercaseChar()).append(w.substring(1))
        }
    }
    var out = sb.toString()
    if (out.length > 16) out = out.substring(0, 16)
    return if (out.isEmpty() || out[0].isDigit() || out in ReservedWords) "v$out" else out
}

private fun escapeDouble(s: String): String = buildString(s.length) {
    for (ch in s) {
        when (ch) {
            '\\' -> append("\\\\")
            '"' -> append("\\\"")
            else -> append(ch)
        }
    }
}

private fun escapeBacktick(s: String): String = buildString(s.length) {
    for (ch in s) {
        when (ch) {
            '\\' -> append("\\\\")
            '`' -> append("\\`")
            '$' -> append("\\$")
            else -> append(ch)
        }
    }
}

internal fun trackFilename(title: String, lang: RelocCodeLang): String =
    "${snakeIdent(title.ifBlank { "track" }, 3, "track")}.${lang.ext}"

private fun MutableList<CodeSegment>.addTok(tok: CodeTok, s: String) {
    if (s.isNotEmpty()) add(CodeSegment(tok, s))
}

private fun MutableList<CodeSegment>.addQuoted(quote: String, escapedBody: String) {
    addTok(CodeTok.Quote, quote)
    val seg = StringBuilder()
    var i = 0
    while (i < escapedBody.length) {
        val ch = escapedBody[i]
        if (ch == '\\' && i + 1 < escapedBody.length) {
            if (seg.isNotEmpty()) {
                addTok(CodeTok.Str, seg.toString())
                seg.setLength(0)
            }
            addTok(CodeTok.Escape, "\\${escapedBody[i + 1]}")
            i += 2
            continue
        }
        seg.append(ch)
        i++
    }
    if (seg.isNotEmpty()) addTok(CodeTok.Str, seg.toString())
    addTok(CodeTok.Quote, quote)
}

internal fun headerSegments(title: String, artist: String, lang: RelocCodeLang): List<List<CodeSegment>> {
    val cleanTitle = title.ifBlank { "track" }
    val who = if (artist.isBlank()) cleanTitle else "$cleanTitle — $artist"
    val l1 = mutableListOf<CodeSegment>()
    val l2 = mutableListOf<CodeSegment>()
    when (lang) {
        RelocCodeLang.RUST -> {
            l1.addTok(CodeTok.Comment, "// $who")
            l2.addTok(CodeTok.Kw, "fn ")
            l2.addTok(CodeTok.Fn, snakeIdent(cleanTitle, 2, "play"))
            l2.addTok(CodeTok.Punct, "(")
            l2.addTok(CodeTok.Var, "mood")
            l2.addTok(CodeTok.Punct, ": ")
            l2.addTok(CodeTok.Type, "&str")
            l2.addTok(CodeTok.Punct, ") {")
        }
        RelocCodeLang.PYTHON -> {
            l1.addTok(CodeTok.Comment, "# $who")
            l2.addTok(CodeTok.Kw, "def ")
            l2.addTok(CodeTok.Fn, snakeIdent(cleanTitle, 2, "play"))
            l2.addTok(CodeTok.Punct, "(")
            l2.addTok(CodeTok.Var, "mood")
            l2.addTok(CodeTok.Punct, ": ")
            l2.addTok(CodeTok.Type, "str")
            l2.addTok(CodeTok.Punct, ")")
            l2.addTok(CodeTok.Op, " -> ")
            l2.addTok(CodeTok.Type, "None")
            l2.addTok(CodeTok.Punct, ":")
        }
        RelocCodeLang.JAVASCRIPT -> {
            l1.addTok(CodeTok.Comment, "// $who")
            l2.addTok(CodeTok.Kw, "async function ")
            l2.addTok(CodeTok.Fn, camelIdent(cleanTitle, 2, "play"))
            l2.addTok(CodeTok.Punct, "(")
            l2.addTok(CodeTok.Var, "mood")
            l2.addTok(CodeTok.Punct, ") {")
        }
    }
    return listOf(l1, l2)
}

internal fun footerSegments(title: String, lang: RelocCodeLang): Pair<List<CodeSegment>, Int> {
    val cleanTitle = title.ifBlank { "track" }
    val t = mutableListOf<CodeSegment>()
    return when (lang) {
        RelocCodeLang.RUST, RelocCodeLang.JAVASCRIPT -> {
            t.addTok(CodeTok.Punct, "}")
            t to 1
        }
        RelocCodeLang.PYTHON -> {
            t.addTok(CodeTok.Fn, snakeIdent(cleanTitle, 2, "play"))
            t.addTok(CodeTok.Punct, "(")
            t.addQuoted("\"", "live")
            t.addTok(CodeTok.Punct, ")")
            t to 0
        }
    }
}

internal fun codeSegmentsForLyric(text: String, idx: Int, lang: RelocCodeLang): List<CodeSegment> {
    val trimmed = text.trim()
    val t = mutableListOf<CodeSegment>()
    if (trimmed.isEmpty()) {
        val comment = if (lang == RelocCodeLang.PYTHON) "  # ... instrumental ..." else "  // ... instrumental ..."
        t.addTok(CodeTok.Comment, comment)
        return t
    }

    val escaped = escapeDouble(trimmed)
    val fallback = "line_${(idx + 1).toString().padStart(2, '0')}"
    val variant = idx % 8

    when (lang) {
        RelocCodeLang.RUST -> {
            val id = snakeIdent(trimmed, 2, fallback)
            when (variant) {
                0 -> {
                    t.addTok(CodeTok.Plain, "  ")
                    t.addTok(CodeTok.Kw, "fn ")
                    t.addTok(CodeTok.Fn, id)
                    t.addTok(CodeTok.Punct, "()")
                    t.addTok(CodeTok.Op, " -> ")
                    t.addTok(CodeTok.Type, "&str")
                    t.addTok(CodeTok.Punct, " { ")
                    t.addQuoted("\"", escaped)
                    t.addTok(CodeTok.Punct, " }")
                }
                1 -> {
                    t.addTok(CodeTok.Plain, "  ")
                    t.addTok(CodeTok.Kw, "let ")
                    t.addTok(CodeTok.Var, id)
                    t.addTok(CodeTok.Op, " = ")
                    t.addQuoted("\"", escaped)
                    t.addTok(CodeTok.Punct, ";")
                }
                2 -> {
                    t.addTok(CodeTok.Plain, "  ")
                    t.addTok(CodeTok.Macro, "println!")
                    t.addTok(CodeTok.Punct, "(")
                    t.addQuoted("\"", escaped)
                    t.addTok(CodeTok.Punct, ");")
                }
                3 -> {
                    t.addTok(CodeTok.Plain, "  ")
                    t.addTok(CodeTok.Fn, "emit")
                    t.addTok(CodeTok.Punct, "(")
                    t.addQuoted("\"", escaped)
                    t.addTok(CodeTok.Punct, ");")
                }
                4 -> {
                    t.addTok(CodeTok.Plain, "  ")
                    t.addTok(CodeTok.Kw, "if ")
                    t.addTok(CodeTok.Var, "playing")
                    t.addTok(CodeTok.Punct, " { ")
                    t.addTok(CodeTok.Fn, "sing")
                    t.addTok(CodeTok.Punct, "(")
                    t.addQuoted("\"", escaped)
                    t.addTok(CodeTok.Punct, "); }")
                }
                5 -> {
                    t.addTok(CodeTok.Plain, "  ")
                    t.addTok(CodeTok.Kw, "match ")
                    t.addTok(CodeTok.Var, "mood")
                    t.addTok(CodeTok.Punct, " { ")
                    t.addTok(CodeTok.Special, "_")
                    t.addTok(CodeTok.Op, " => ")
                    t.addQuoted("\"", escaped)
                    t.addTok(CodeTok.Punct, " };")
                }
                6 -> {
                    t.addTok(CodeTok.Plain, "  ")
                    t.addTok(CodeTok.Var, "verse")
                    t.addTok(CodeTok.Punct, ".")
                    t.addTok(CodeTok.Fn, "push")
                    t.addTok(CodeTok.Punct, "(")
                    t.addQuoted("\"", escaped)
                    t.addTok(CodeTok.Punct, ");")
                }
                else -> {
                    t.addTok(CodeTok.Plain, "  ")
                    t.addTok(CodeTok.Fn, "echo")
                    t.addTok(CodeTok.Punct, "(")
                    t.addQuoted("\"", escaped)
                    t.addTok(CodeTok.Punct, ").")
                    t.addTok(CodeTok.Kw, "await")
                    t.addTok(CodeTok.Punct, ";")
                }
            }
        }
        RelocCodeLang.PYTHON -> {
            val id = snakeIdent(trimmed, 2, fallback)
            when (variant) {
                0 -> {
                    t.addTok(CodeTok.Plain, "  ")
                    t.addTok(CodeTok.Kw, "def ")
                    t.addTok(CodeTok.Fn, id)
                    t.addTok(CodeTok.Punct, "(): ")
                    t.addTok(CodeTok.Kw, "return ")
                    t.addQuoted("\"", escaped)
                }
                1 -> {
                    t.addTok(CodeTok.Plain, "  ")
                    t.addTok(CodeTok.Var, id)
                    t.addTok(CodeTok.Op, " = ")
                    t.addQuoted("\"", escaped)
                }
                2 -> {
                    t.addTok(CodeTok.Plain, "  ")
                    t.addTok(CodeTok.Macro, "print")
                    t.addTok(CodeTok.Punct, "(")
                    t.addQuoted("\"", escaped)
                    t.addTok(CodeTok.Punct, ")")
                }
                3 -> {
                    t.addTok(CodeTok.Plain, "  ")
                    t.addTok(CodeTok.Kw, "yield ")
                    t.addQuoted("\"", escaped)
                }
                4 -> {
                    t.addTok(CodeTok.Plain, "  ")
                    t.addTok(CodeTok.Kw, "if ")
                    t.addTok(CodeTok.Var, "playing")
                    t.addTok(CodeTok.Punct, ": ")
                    t.addTok(CodeTok.Fn, "sing")
                    t.addTok(CodeTok.Punct, "(")
                    t.addQuoted("\"", escaped)
                    t.addTok(CodeTok.Punct, ")")
                }
                5 -> {
                    t.addTok(CodeTok.Plain, "  ")
                    t.addTok(CodeTok.Kw, "await ")
                    t.addTok(CodeTok.Fn, "emit")
                    t.addTok(CodeTok.Punct, "(")
                    t.addQuoted("\"", escaped)
                    t.addTok(CodeTok.Punct, ")")
                }
                6 -> {
                    t.addTok(CodeTok.Plain, "  ")
                    t.addTok(CodeTok.Var, "verse")
                    t.addTok(CodeTok.Punct, ".")
                    t.addTok(CodeTok.Fn, "append")
                    t.addTok(CodeTok.Punct, "(")
                    t.addQuoted("\"", escaped)
                    t.addTok(CodeTok.Punct, ")")
                }
                else -> {
                    t.addTok(CodeTok.Plain, "  ")
                    t.addTok(CodeTok.Kw, "return ")
                    t.addTok(CodeTok.Special, "f")
                    t.addQuoted("\"", escaped)
                }
            }
        }
        RelocCodeLang.JAVASCRIPT -> {
            val id = camelIdent(trimmed, 2, fallback)
            when (variant) {
                0 -> {
                    t.addTok(CodeTok.Plain, "  ")
                    t.addTok(CodeTok.Kw, "const ")
                    t.addTok(CodeTok.Fn, id)
                    t.addTok(CodeTok.Op, " = ")
                    t.addTok(CodeTok.Punct, "()")
                    t.addTok(CodeTok.Op, " => ")
                    t.addQuoted("\"", escaped)
                    t.addTok(CodeTok.Punct, ";")
                }
                1 -> {
                    t.addTok(CodeTok.Plain, "  ")
                    t.addTok(CodeTok.Kw, "const ")
                    t.addTok(CodeTok.Var, id)
                    t.addTok(CodeTok.Op, " = ")
                    t.addQuoted("\"", escaped)
                    t.addTok(CodeTok.Punct, ";")
                }
                2 -> {
                    t.addTok(CodeTok.Plain, "  ")
                    t.addTok(CodeTok.Special, "console")
                    t.addTok(CodeTok.Punct, ".")
                    t.addTok(CodeTok.Fn, "log")
                    t.addTok(CodeTok.Punct, "(")
                    t.addQuoted("\"", escaped)
                    t.addTok(CodeTok.Punct, ");")
                }
                3 -> {
                    t.addTok(CodeTok.Plain, "  ")
                    t.addTok(CodeTok.Kw, "await ")
                    t.addTok(CodeTok.Fn, "emit")
                    t.addTok(CodeTok.Punct, "(")
                    t.addQuoted("\"", escaped)
                    t.addTok(CodeTok.Punct, ");")
                }
                4 -> {
                    t.addTok(CodeTok.Plain, "  ")
                    t.addTok(CodeTok.Kw, "if ")
                    t.addTok(CodeTok.Punct, "(")
                    t.addTok(CodeTok.Var, "playing")
                    t.addTok(CodeTok.Punct, ") ")
                    t.addTok(CodeTok.Fn, "sing")
                    t.addTok(CodeTok.Punct, "(")
                    t.addQuoted("\"", escaped)
                    t.addTok(CodeTok.Punct, ");")
                }
                5 -> {
                    t.addTok(CodeTok.Plain, "  ")
                    t.addTok(CodeTok.Kw, "return ")
                    t.addQuoted("`", escapeBacktick(trimmed))
                    t.addTok(CodeTok.Punct, ";")
                }
                6 -> {
                    t.addTok(CodeTok.Plain, "  ")
                    t.addTok(CodeTok.Kw, "function ")
                    t.addTok(CodeTok.Fn, id)
                    t.addTok(CodeTok.Punct, "() { ")
                    t.addTok(CodeTok.Kw, "return ")
                    t.addQuoted("\"", escaped)
                    t.addTok(CodeTok.Punct, "; }")
                }
                else -> {
                    t.addTok(CodeTok.Plain, "  ")
                    t.addTok(CodeTok.Var, "verse")
                    t.addTok(CodeTok.Punct, ".")
                    t.addTok(CodeTok.Fn, "push")
                    t.addTok(CodeTok.Punct, "(")
                    t.addQuoted("\"", escaped)
                    t.addTok(CodeTok.Punct, ");")
                }
            }
        }
    }
    return t
}

internal fun flattenCodeSegments(segments: List<CodeSegment>, initialDepth: Int): List<FlatCodeChar> {
    val out = ArrayList<FlatCodeChar>(segments.sumOf { it.text.length })
    var depth = initialDepth
    for ((tok, s) in segments) {
        for (ch in s) {
            val mapped = if (tok == CodeTok.Punct) {
                when (ch) {
                    '(', '[', '{' -> bracketTok(depth).also { depth++ }
                    ')', ']', '}' -> {
                        depth = (depth - 1).coerceAtLeast(0)
                        bracketTok(depth)
                    }
                    else -> tok
                }
            } else {
                tok
            }
            out += FlatCodeChar(ch, mapped)
        }
    }
    return out
}

private fun spanStyleFor(tok: CodeTok, tone: CodeRowTone, flash: Boolean): SpanStyle {
    val baseFg = when (tok) {
        CodeTok.Kw -> SynPurple
        CodeTok.Fn -> SynBlue
        CodeTok.Macro -> SynCyan
        CodeTok.Var -> SynCoral
        CodeTok.Special -> SynOrange
        CodeTok.Type -> SynGold
        CodeTok.Op -> SynCyan
        CodeTok.Punct -> SynSlate
        CodeTok.Br0 -> SynGold
        CodeTok.Br1 -> SynPurple
        CodeTok.Br2 -> SynCyan
        CodeTok.Quote -> SynOrange
        CodeTok.Escape -> SynCyan
        CodeTok.Str -> when (tone) {
            CodeRowTone.Active -> SynGreen
            CodeRowTone.PlainDoc -> SynGreenPlain
            CodeRowTone.Past, CodeRowTone.Header -> SynGreenSoft
        }
        CodeTok.Comment -> SynComment
        CodeTok.Plain -> CodeFg
    }
    val weight = when {
        tok == CodeTok.Kw -> FontWeight.Bold
        tok == CodeTok.Str && tone == CodeRowTone.Active -> FontWeight.Bold
        else -> FontWeight.Normal
    }
    val style = if (tok == CodeTok.Type || tok == CodeTok.Comment) FontStyle.Italic else FontStyle.Normal
    val shaded = when (tone) {
        CodeRowTone.Active -> if (flash) scaleRgb(baseFg, 1.12f) else baseFg
        CodeRowTone.PlainDoc -> if (tok == CodeTok.Str) baseFg else scaleRgb(baseFg, 0.90f)
        CodeRowTone.Header -> scaleRgb(baseFg, 0.80f)
        CodeRowTone.Past -> if (tok == CodeTok.Str) baseFg else scaleRgb(baseFg, 0.74f)
    }
    return SpanStyle(
        color = shaded,
        background = if (flash) CodeFlashBg else Color.Unspecified,
        fontWeight = weight,
        fontStyle = style,
    )
}

private fun buildCodeAnnotated(
    chars: List<FlatCodeChar>,
    tone: CodeRowTone,
    visibleLimit: Int = chars.size,
    flashTail: Int = 0,
    showCursor: Boolean = false,
    cursorVisible: Boolean = true,
): AnnotatedString {
    val shown = visibleLimit.coerceIn(0, chars.size)
    return buildAnnotatedString {
        var i = 0
        while (i < shown) {
            val c = chars[i]
            val flash = flashTail > 0 && i + flashTail >= shown && c.ch != ' '
            var j = i + 1
            while (j < shown) {
                val next = chars[j]
                val nextFlash = flashTail > 0 && j + flashTail >= shown && next.ch != ' '
                if (next.tok != c.tok || nextFlash != flash) break
                j++
            }
            val start = length
            for (k in i until j) append(chars[k].ch)
            addStyle(spanStyleFor(c.tok, tone, flash), start, length)
            i = j
        }
        if (showCursor) {
            val start = length
            if (cursorVisible) {
                append("█")
                addStyle(SpanStyle(color = Color.White), start, length)
            } else {
                append("▏")
                addStyle(SpanStyle(color = CodeGutterActive), start, length)
            }
        }
    }
}

internal fun activeCueIndex(lines: List<LyricLine>, posMs: Long): Int {
    if (lines.isEmpty() || posMs < lines[0].timeMs) return -1
    var lo = 0
    var hi = lines.lastIndex
    var ans = -1
    while (lo <= hi) {
        val mid = (lo + hi) ushr 1
        if (lines[mid].timeMs <= posMs) {
            ans = mid
            lo = mid + 1
        } else {
            hi = mid - 1
        }
    }
    return ans
}

internal fun visibleCharCount(
    totalChars: Int,
    posMs: Long,
    startMs: Long,
    nextStartMs: Long?,
    knownEndMs: Long?,
    isLast: Boolean,
    durationMs: Long,
    reduceMotion: Boolean,
): Int {
    if (totalChars <= 0) return 0
    if (reduceMotion) return totalChars
    if (posMs <= startMs) return 0
    val spanMs = if (!isLast && nextStartMs != null) {
        (nextStartMs - startMs).coerceIn(900L, 13_000L)
    } else {
        when {
            knownEndMs != null && knownEndMs > startMs -> (knownEndMs - startMs).coerceIn(900L, 5_200L)
            durationMs > startMs -> (durationMs - startMs).coerceIn(900L, 5_200L)
            else -> 4_200L
        }
    }
    val raw = ((posMs - startMs).toDouble() / (spanMs * 0.76).coerceAtLeast(650.0)).coerceIn(0.0, 1.0)
    val eased = raw * 0.86 + (1.0 - (1.0 - raw).pow(2)) * 0.14
    return (eased * totalChars).roundToInt().coerceIn(0, totalChars)
}

internal fun parseDurationTextMs(durationText: String?): Long {
    val parts = durationText?.trim()?.split(":")?.mapNotNull { it.toLongOrNull() } ?: return 0L
    return when (parts.size) {
        2 -> (parts[0] * 60 + parts[1]) * 1000L
        3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000L
        else -> 0L
    }
}

private fun formatClockMs(ms: Long): String {
    val totalSecs = (ms.coerceAtLeast(0L)) / 1000L
    val mins = totalSecs / 60L
    val secs = totalSecs % 60L
    return "$mins:${secs.toString().padStart(2, '0')}"
}

private fun runCommandParts(lang: RelocCodeLang, filename: String): Pair<String, String> = when (lang) {
    RelocCodeLang.RUST -> "cargo" to "run -q -- $filename"
    RelocCodeLang.PYTHON -> "python3" to filename
    RelocCodeLang.JAVASCRIPT -> "node" to filename
}

private fun langAccentColor(lang: RelocCodeLang): Color = when (lang) {
    RelocCodeLang.RUST -> SynOrange
    RelocCodeLang.PYTHON -> SynBlue
    RelocCodeLang.JAVASCRIPT -> SynGold
}

/**
 * Compact pure-monochrome mode bar at the top of `LyricsPanel`:
 * `Original` | `Coding` | `Word`  ·  (`Rust` | `Py` | `JS` when `Coding` is selected).
 */
@Composable
internal fun RelocLyricModeBar(
    style: RelocLyricStyle,
    lang: RelocCodeLang,
    onSelectStyle: (RelocLyricStyle) -> Unit,
    onSelectLang: (RelocCodeLang) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RelocLyricStyle.entries.forEach { option ->
            val selected = option == style
            ModeChip(
                text = option.label,
                selected = selected,
                onClick = { onSelectStyle(option) },
            )
        }
        if (style == RelocLyricStyle.CODING) {
            Text(
                text = "│",
                color = Color(0xFF4E4E4E),
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
            RelocCodeLang.entries.forEach { codeLang ->
                ModeChip(
                    text = codeLang.shortLabel,
                    selected = codeLang == lang,
                    onClick = { onSelectLang(codeLang) },
                )
            }
        }
    }
}

@Composable
private fun ModeChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) Color.White else CodeChipBg)
            .border(1.dp, if (selected) Color.White else CodeChipBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (selected) Color(0xFF060606) else Color(0xFFC0C0C0),
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            letterSpacing = 0.4.sp,
            maxLines = 1,
        )
    }
}

/**
 * Reloc Prettier / One Dark Pro live-coding lyrics view:
 * - Pure neutral obsidian/charcoal backgrounds (`r == g == b`, ZERO blue tint)
 * - Starts blank with zero upcoming lyric spoilers (including while paused)
 * - Crisp line-numbered gutter (` 1 │`, ` 2 │`, …) with gold bold active number
 * - Live `OUTPUT · stdout` drawer while playing and expanded `OUTPUT · 0 errors`
 *   + `exit code 0` summary when the final line finishes typing
 * - Honest `READONLY · plain · no timing` view for untimed lyrics
 */
@Composable
internal fun RelocCodingLyricsPanel(
    lines: List<LyricLine>,
    isSynced: Boolean,
    trackKey: String,
    trackTitle: String,
    trackArtist: String,
    trackDurationText: String?,
    clock: MutableLongState,
    isPlaying: Boolean,
    reduceMotion: Boolean,
    lang: RelocCodeLang,
    onSeekToLine: (Long) -> Unit,
    controlsOpen: Boolean,
    onRevealControls: () -> Unit,
    onScrollingChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val filename = remember(trackTitle, lang) { trackFilename(trackTitle, lang) }
    val durationMs = remember(trackDurationText) { parseDurationTextMs(trackDurationText) }
    val bodyDepth = remember(lang) { bodyBracketDepth(lang) }
    val headerFlat = remember(trackTitle, trackArtist, lang) {
        headerSegments(trackTitle, trackArtist, lang).map { flattenCodeSegments(it, 0) }
    }
    val footerFlat = remember(trackTitle, lang) {
        val (segs, depth) = footerSegments(trackTitle, lang)
        flattenCodeSegments(segs, depth)
    }
    val bodyFlat = remember(lines, lang) {
        lines.mapIndexed { idx, line ->
            flattenCodeSegments(codeSegmentsForLyric(line.text, idx, lang), bodyDepth)
        }
    }
    val gutterDigits = remember(lines.size) {
        (2 + lines.size + 1).coerceAtLeast(10).toString().length.coerceAtLeast(2)
    }

    val blinkTransition = rememberInfiniteTransition(label = "relocCursorBlink")
    val blinkPhase by blinkTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 520, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "relocCursorPhase",
    )

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var followLive by remember(trackKey, lang, isSynced) { mutableStateOf(true) }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect(onScrollingChange)
    }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                followLive = false
            }
        }
    }

    val posMs = if (isSynced) clock.longValue else 0L
    val activeIdx = if (isSynced) activeCueIndex(lines, posMs) else -1

    var isTyping = false
    var activeDone = false
    var activeVisible = 0
    if (isSynced && activeIdx >= 0) {
        val cue = lines[activeIdx]
        val total = bodyFlat[activeIdx].size
        val nextMs = lines.getOrNull(activeIdx + 1)?.timeMs
        val knownEnd = if (cue.hasKnownEnd) cue.endMs else null
        activeVisible = visibleCharCount(
            totalChars = total,
            posMs = posMs,
            startMs = cue.timeMs,
            nextStartMs = nextMs,
            knownEndMs = knownEnd,
            isLast = activeIdx == lines.lastIndex,
            durationMs = durationMs,
            reduceMotion = reduceMotion,
        )
        val stillTyping = activeVisible < total
        isTyping = isPlaying && stillTyping
        activeDone = !stillTyping
    }
    val cursorOn = isTyping || blinkPhase >= 0.42f
    val isSongDone = isSynced && lines.isNotEmpty() && activeIdx == lines.lastIndex && activeDone

    val completedStdout: List<String> = remember(lines, isSynced, activeIdx, activeDone) {
        if (!isSynced || activeIdx < 0) {
            emptyList()
        } else {
            val out = ArrayList<String>(activeIdx + 1)
            for (i in 0 until activeIdx) {
                val t = lines[i].text.trim()
                if (t.isNotEmpty()) out += t
            }
            if (activeDone) {
                val t = lines[activeIdx].text.trim()
                if (t.isNotEmpty()) out += t
            }
            out
        }
    }

    val rows = ArrayList<RenderedCodeRow>(
        if (!isSynced) lines.size + 4 else (activeIdx.coerceAtLeast(0) + 5),
    )
    headerFlat.forEachIndexed { hi, chars ->
        rows += RenderedCodeRow(
            key = "hdr-$hi",
            lineNo = hi + 1,
            seekMs = null,
            tone = CodeRowTone.Header,
            text = buildCodeAnnotated(chars, CodeRowTone.Header),
        )
    }

    var cursorLn = 3
    var cursorCol = 1
    if (!isSynced) {
        lines.forEachIndexed { idx, line ->
            val annotated = if (line.text.isBlank()) {
                AnnotatedString("")
            } else {
                buildCodeAnnotated(bodyFlat[idx], CodeRowTone.PlainDoc)
            }
            rows += RenderedCodeRow(
                key = "plain-$idx",
                lineNo = idx + 3,
                seekMs = null,
                tone = CodeRowTone.PlainDoc,
                text = annotated,
            )
        }
        rows += RenderedCodeRow(
            key = "plain-close",
            lineNo = lines.size + 3,
            seekMs = null,
            tone = CodeRowTone.Header,
            text = buildCodeAnnotated(footerFlat, CodeRowTone.Header),
        )
        cursorLn = 1
        cursorCol = 1
    } else if (activeIdx < 0) {
        // Completely blank intro — zero upcoming lyric spoilers!
        val indent = listOf(FlatCodeChar(' ', CodeTok.Plain), FlatCodeChar(' ', CodeTok.Plain))
        rows += RenderedCodeRow(
            key = "intro-blank",
            lineNo = 3,
            seekMs = null,
            tone = CodeRowTone.Active,
            text = buildCodeAnnotated(
                chars = indent,
                tone = CodeRowTone.Active,
                showCursor = true,
                cursorVisible = cursorOn,
            ),
        )
        cursorLn = 3
        cursorCol = 3
    } else {
        // Only completed past lines (0 until activeIdx) — NEVER render upcoming lines!
        for (ci in 0 until activeIdx) {
            rows += RenderedCodeRow(
                key = "past-$ci",
                lineNo = ci + 3,
                seekMs = lines[ci].timeMs,
                tone = CodeRowTone.Past,
                text = buildCodeAnnotated(bodyFlat[ci], CodeRowTone.Past),
            )
        }
        val activeTone = if (isSongDone) CodeRowTone.Past else CodeRowTone.Active
        rows += RenderedCodeRow(
            key = "active-$activeIdx",
            lineNo = activeIdx + 3,
            seekMs = lines[activeIdx].timeMs,
            tone = activeTone,
            text = buildCodeAnnotated(
                chars = bodyFlat[activeIdx],
                tone = activeTone,
                visibleLimit = activeVisible,
                flashTail = if (isTyping) 2 else 0,
                showCursor = !isSongDone,
                cursorVisible = cursorOn,
            ),
        )
        cursorLn = activeIdx + 3
        cursorCol = activeVisible + 1

        if (isSongDone) {
            val closeLine = activeIdx + 4
            rows += RenderedCodeRow(
                key = "sync-close",
                lineNo = closeLine,
                seekMs = null,
                tone = CodeRowTone.Active,
                text = buildCodeAnnotated(
                    chars = footerFlat,
                    tone = CodeRowTone.Active,
                    showCursor = true,
                    cursorVisible = cursorOn,
                ),
            )
            cursorLn = closeLine
            cursorCol = footerFlat.size + 1
        }
    }

    val typedLineCount = rows.size
    LaunchedEffect(isSynced, activeIdx, isSongDone, followLive, typedLineCount) {
        if (isSynced && followLive && typedLineCount > 0) {
            listState.animateScrollToItem((typedLineCount - 1).coerceAtLeast(0))
        }
    }

    val badge = when {
        !isSynced -> CodeBadge.ReadOnly
        activeIdx < 0 -> CodeBadge.Ready
        isSongDone -> CodeBadge.Done
        !isPlaying -> CodeBadge.Paused
        isTyping -> CodeBadge.Insert
        else -> CodeBadge.Normal
    }

    val cardShape = RoundedCornerShape(6.dp)
    Column(
        modifier = modifier
            .clip(cardShape)
            .background(CodeBg)
            .border(1.dp, CodeBorder, cardShape),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(CodeBg)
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
                contentPadding = PaddingValues(top = 8.dp, bottom = 10.dp),
            ) {
                items(rows, key = { it.key }) { row ->
                    val isActiveRow = row.tone == CodeRowTone.Active
                    val rowBg = if (isActiveRow) CodeActiveBg else CodeBg
                    val rowMod = if (row.seekMs != null) {
                        Modifier
                            .fillMaxWidth()
                            .background(rowBg)
                            .clickable {
                                followLive = true
                                onSeekToLine(row.seekMs)
                            }
                            .padding(horizontal = 8.dp, vertical = 2.5.dp)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .background(rowBg)
                            .padding(horizontal = 8.dp, vertical = 2.5.dp)
                    }
                    Row(
                        modifier = rowMod,
                        verticalAlignment = Alignment.Top,
                    ) {
                        val numText = row.lineNo.toString().padStart(gutterDigits, ' ')
                        Text(
                            text = "$numText ",
                            color = if (isActiveRow) SynGold else CodeGutterNum,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = if (isActiveRow) FontWeight.Bold else FontWeight.Normal,
                        )
                        Text(
                            text = "│ ",
                            color = if (isActiveRow) CodeGutterActive else CodeRule,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                        Text(
                            text = row.text,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                // Subtle Vim-style `~` empty buffer lines below short/intro code.
                if (rows.size < 8) {
                    val pad = " ".repeat((gutterDigits - 1).coerceAtLeast(0))
                    items((rows.size until 8).toList(), key = { "tilde-$it" }) {
                        Text(
                            text = "$pad~",
                            color = CodeTilde,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            if (isSynced && !followLive) {
                val followShape = RoundedCornerShape(4.dp)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(followShape)
                        .background(CodeBadgeBg)
                        .border(1.dp, CodeChipBorder, followShape)
                        .clickable {
                            followLive = true
                            scope.launch {
                                if (typedLineCount > 0) {
                                    listState.animateScrollToItem(typedLineCount - 1)
                                }
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "↓ Follow",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // Terminal OUTPUT drawer: hidden during intro; compact while singing; expanded at song end.
        if (isSynced && (completedStdout.isNotEmpty() || isSongDone)) {
            val summaryMs = if (durationMs > 0L) durationMs else (lines.lastOrNull()?.endMs ?: posMs)
            RelocOutputDrawer(
                lang = lang,
                filename = filename,
                completed = completedStdout,
                isDone = isSongDone,
                durationMs = summaryMs,
            )
        }

        // Bottom IDE status line (strictly neutral dark charcoal background).
        RelocEditorStatusBar(
            badge = badge,
            filename = filename,
            lineNo = cursorLn,
            totalLines = typedLineCount,
            col = cursorCol,
            lang = lang,
            extra = if (!isSynced) "plain · no timing" else null,
        )
    }
}

@Composable
private fun RelocOutputDrawer(
    lang: RelocCodeLang,
    filename: String,
    completed: List<String>,
    isDone: Boolean,
    durationMs: Long,
) {
    val dotColor = if (isDone) SynGreen else SynCyan
    val statusLabel = if (isDone) "0 errors" else "stdout"
    val (runner, args) = remember(lang, filename) { runCommandParts(lang, filename) }
    val maxLines = if (isDone) 5 else 2
    val tail = if (completed.size > maxLines) completed.takeLast(maxLines) else completed

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CodeOutputBg),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(CodeBorder),
        )
        // Lifted neutral header strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CodeOutHeadBg)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "● ",
                color = dotColor,
                fontSize = 10.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "OUTPUT",
                color = CodeFg,
                fontSize = 10.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = " · ",
                color = CodeMuted,
                fontSize = 10.5.sp,
                fontFamily = FontFamily.Monospace,
            )
            Text(
                text = statusLabel,
                color = dotColor,
                fontSize = 10.5.sp,
                fontFamily = FontFamily.Monospace,
            )
            Spacer(Modifier.weight(1f))
            if (isDone) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(CodeBadgeBg)
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = "exit 0",
                        color = SynGreen,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                    )
                }
            } else {
                Text(
                    text = "${completed.size} out",
                    color = CodeMuted,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = buildAnnotatedString {
                    pushStyle(SpanStyle(color = SynPurple, fontWeight = FontWeight.Bold))
                    append("$ ")
                    pop()
                    pushStyle(SpanStyle(color = SynBlue))
                    append(runner)
                    pop()
                    pushStyle(SpanStyle(color = CodeMuted))
                    append(" $args")
                    pop()
                },
                fontSize = 11.sp,
                lineHeight = 15.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            tail.forEachIndexed { idx, line ->
                val isLatest = idx == tail.lastIndex && !isDone
                val arrowColor = when {
                    isLatest -> SynCyan
                    isDone -> SynGreenSoft
                    else -> CodeMuted
                }
                val textColor = when {
                    isLatest -> CodeFg
                    isDone -> Color(0xFFC4C4C4)
                    else -> Color(0xFF969696)
                }
                Text(
                    text = buildAnnotatedString {
                        pushStyle(
                            SpanStyle(
                                color = arrowColor,
                                fontWeight = if (isLatest) FontWeight.Bold else FontWeight.Normal,
                            ),
                        )
                        append("› ")
                        pop()
                        pushStyle(SpanStyle(color = textColor))
                        append(line)
                        pop()
                    },
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isDone) {
                val noun = if (completed.size == 1) "line" else "lines"
                val clockStr = formatClockMs(durationMs)
                Text(
                    text = buildAnnotatedString {
                        pushStyle(SpanStyle(color = SynGreen, fontWeight = FontWeight.Bold))
                        append("✓ Finished")
                        pop()
                        pushStyle(SpanStyle(color = CodeMuted))
                        append(" · ")
                        pop()
                        pushStyle(SpanStyle(color = SynGold))
                        append("${completed.size} $noun")
                        pop()
                        pushStyle(SpanStyle(color = CodeMuted))
                        append(" · ")
                        pop()
                        pushStyle(SpanStyle(color = SynGreen))
                        append("exit code 0")
                        pop()
                        pushStyle(SpanStyle(color = CodeMuted))
                        append(" ($clockStr)")
                        pop()
                    },
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun RelocEditorStatusBar(
    badge: CodeBadge,
    filename: String,
    lineNo: Int,
    totalLines: Int,
    col: Int,
    lang: RelocCodeLang,
    extra: String?,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(CodeBorder),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CodeStatusBg)
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(CodeBadgeBg)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = badge.label,
                    color = badge.fg,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
            Text(
                text = filename,
                color = CodeFg,
                fontSize = 10.5.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = extra ?: "Ln $lineNo/$totalLines, Col $col",
                color = CodeMuted,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
            )
            Text(
                text = lang.statusName,
                color = langAccentColor(lang),
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}
