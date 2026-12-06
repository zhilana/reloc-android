package com.music.bitchord.ui.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.settings.RelocCodeLang
import com.music.bitchord.data.settings.RelocLyricStyle
import com.music.bitchord.ui.theme.RelocDarkColors
import com.music.bitchord.ui.theme.RelocLightColors
import com.music.bitchord.ui.theme.relocColors
import com.music.bitchord.ui.theme.rememberAsciiTick
import kotlinx.coroutines.launch
import kotlin.math.pow
import kotlin.math.roundToInt

// Pure neutral monochrome chrome tokens (Coding view is completely borderless & background-free).
private val CodeFgDark = Color(0xFFEDEDED)
private val CodeFgLight = Color(0xFF0A0A0A)
private val CodeMutedDark = Color(0xFF7A7A7A)
private val CodeMutedLight = Color(0xFF646464)

/** Exposed for unit tests verifying every surface/chrome color stays strictly neutral grayscale. */
internal fun relocCodingSurfaceColors(): List<Pair<String, Color>> = listOf(
    "CodeBg" to Color.Transparent,
    "CodeFgDark" to CodeFgDark,
    "CodeFgLight" to CodeFgLight,
    "CodeMutedDark" to CodeMutedDark,
    "CodeMutedLight" to CodeMutedLight,
    "DarkVoid" to RelocDarkColors.void,
    "DarkInk" to RelocDarkColors.ink,
    "LightVoid" to RelocLightColors.void,
    "LightInk" to RelocLightColors.ink,
)

// One Dark Pro syntax text colors (Darkroom — pure floating text, zero backgrounds).
private val SynPurpleDark = Color(0xFFC678DD)
private val SynBlueDark = Color(0xFF61AFEF)
private val SynCyanDark = Color(0xFF56B6C2)
private val SynCoralDark = Color(0xFFE06C75)
private val SynGoldDark = Color(0xFFE5C07B)
private val SynOrangeDark = Color(0xFFD19A66)
private val SynGreenDark = Color(0xFF9EDA86)
private val SynGreenPlainDark = Color(0xFF90CA7C)
private val SynGreenSoftDark = Color(0xFF7AAC6C)
private val SynSlateDark = Color(0xFF909090)
private val SynCommentDark = Color(0xFF707070)

// High-contrast ink syntax text colors (Paper light theme — crisp on #F5F5F5).
private val SynPurpleLight = Color(0xFF7A28A1)
private val SynBlueLight = Color(0xFF1456B0)
private val SynCyanLight = Color(0xFF0E6C7A)
private val SynCoralLight = Color(0xFFB3202A)
private val SynGoldLight = Color(0xFF8C5A00)
private val SynOrangeLight = Color(0xFFA04C08)
private val SynGreenLight = Color(0xFF1B6E2E)
private val SynGreenPlainLight = Color(0xFF227435)
private val SynGreenSoftLight = Color(0xFF3E784B)
private val SynSlateLight = Color(0xFF585858)
private val SynCommentLight = Color(0xFF6E6E6E)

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
    val seekMs: Long?,
    val tone: CodeRowTone,
    val text: AnnotatedString,
)

private val ReservedWords = setOf(
    "fn", "let", "mut", "if", "else", "match", "loop", "for", "in", "while",
    "return", "async", "await", "type", "struct", "enum", "impl", "pub", "mod", "use",
    "self", "super", "true", "false", "def", "class", "yield", "from", "import", "none",
    "pass", "with", "as", "and", "or", "not", "is", "try", "except", "lambda",
    "const", "var", "function", "new", "this", "null", "switch", "case", "break", "continue",
    "default", "export", "typeof", "void", "do",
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
        val comment = if (lang == RelocCodeLang.PYTHON) "  # ..." else "  // ..."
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

private fun spanStyleFor(
    tok: CodeTok,
    tone: CodeRowTone,
    isDark: Boolean,
    flash: Boolean,
): SpanStyle {
    val baseFg = if (isDark) {
        when (tok) {
            CodeTok.Kw -> SynPurpleDark
            CodeTok.Fn -> SynBlueDark
            CodeTok.Macro -> SynCyanDark
            CodeTok.Var -> SynCoralDark
            CodeTok.Special -> SynOrangeDark
            CodeTok.Type -> SynGoldDark
            CodeTok.Op -> SynCyanDark
            CodeTok.Punct -> SynSlateDark
            CodeTok.Br0 -> SynGoldDark
            CodeTok.Br1 -> SynPurpleDark
            CodeTok.Br2 -> SynCyanDark
            CodeTok.Quote -> SynOrangeDark
            CodeTok.Escape -> SynCyanDark
            CodeTok.Str -> when (tone) {
                CodeRowTone.Active -> SynGreenDark
                CodeRowTone.PlainDoc -> SynGreenPlainDark
                CodeRowTone.Past, CodeRowTone.Header -> SynGreenSoftDark
            }
            CodeTok.Comment -> SynCommentDark
            CodeTok.Plain -> CodeFgDark
        }
    } else {
        when (tok) {
            CodeTok.Kw -> SynPurpleLight
            CodeTok.Fn -> SynBlueLight
            CodeTok.Macro -> SynCyanLight
            CodeTok.Var -> SynCoralLight
            CodeTok.Special -> SynOrangeLight
            CodeTok.Type -> SynGoldLight
            CodeTok.Op -> SynCyanLight
            CodeTok.Punct -> SynSlateLight
            CodeTok.Br0 -> SynGoldLight
            CodeTok.Br1 -> SynPurpleLight
            CodeTok.Br2 -> SynCyanLight
            CodeTok.Quote -> SynOrangeLight
            CodeTok.Escape -> SynCyanLight
            CodeTok.Str -> when (tone) {
                CodeRowTone.Active -> SynGreenLight
                CodeRowTone.PlainDoc -> SynGreenPlainLight
                CodeRowTone.Past, CodeRowTone.Header -> SynGreenSoftLight
            }
            CodeTok.Comment -> SynCommentLight
            CodeTok.Plain -> CodeFgLight
        }
    }
    val alpha = when (tone) {
        CodeRowTone.Active -> 1f
        CodeRowTone.PlainDoc -> 0.92f
        CodeRowTone.Header -> 0.44f
        CodeRowTone.Past -> if (tok == CodeTok.Str) 0.56f else 0.42f
    }
    val weight = when {
        tone == CodeRowTone.Active -> FontWeight.ExtraBold
        tone == CodeRowTone.PlainDoc -> FontWeight.ExtraBold
        tok == CodeTok.Kw || tok == CodeTok.Str -> FontWeight.Bold
        else -> FontWeight.SemiBold
    }
    val style = if (tok == CodeTok.Type || tok == CodeTok.Comment) FontStyle.Italic else FontStyle.Normal
    val fg = if (flash) {
        if (isDark) Color.White else Color.Black
    } else {
        baseFg.copy(alpha = alpha)
    }
    // Pure text only — zero highlight background rects anywhere.
    return SpanStyle(
        color = fg,
        fontWeight = weight,
        fontStyle = style,
    )
}

private fun buildCodeAnnotated(
    chars: List<FlatCodeChar>,
    tone: CodeRowTone,
    isDark: Boolean,
    visibleLimit: Int = chars.size,
    flashTail: Int = 0,
    showCursor: Boolean = false,
    cursorVisible: Boolean = true,
): AnnotatedString {
    val shown = visibleLimit.coerceIn(0, chars.size)
    val cursorColor = if (isDark) Color.White else Color(0xFF060606)
    val cursorDim = if (isDark) CodeMutedDark else CodeMutedLight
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
            addStyle(spanStyleFor(c.tok, tone, isDark, flash), start, length)
            i = j
        }
        if (showCursor) {
            val start = length
            if (cursorVisible) {
                append("█")
                addStyle(SpanStyle(color = cursorColor, fontWeight = FontWeight.Black), start, length)
            } else {
                append("_")
                addStyle(SpanStyle(color = cursorDim, fontWeight = FontWeight.Bold), start, length)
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

/**
 * Raw ASCII borderless mode selector at the top of `LyricsPanel`:
 * `[ORIGINAL]  CODING  WORD` · (`[RS] PY JS` when Coding is active).
 * Zero pill boxes, zero borders — plain clickable monospace text.
 */
@Composable
internal fun RelocLyricModeBar(
    style: RelocLyricStyle,
    lang: RelocCodeLang,
    onSelectStyle: (RelocLyricStyle) -> Unit,
    onSelectLang: (RelocCodeLang) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = relocColors()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RelocLyricStyle.entries.forEach { option ->
            AsciiModeTab(
                text = option.label.uppercase(),
                selected = option == style,
                onClick = { onSelectStyle(option) },
            )
        }
        if (style == RelocLyricStyle.CODING) {
            Text(
                text = "|",
                color = colors.hairlineStrong,
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
            )
            RelocCodeLang.entries.forEach { codeLang ->
                AsciiModeTab(
                    text = codeLang.shortLabel.uppercase(),
                    selected = codeLang == lang,
                    onClick = { onSelectLang(codeLang) },
                )
            }
        }
    }
}

@Composable
private fun AsciiModeTab(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = relocColors()
    Text(
        text = if (selected) "[$text]" else text,
        color = if (selected) colors.white else colors.ash,
        fontSize = 11.5.sp,
        fontFamily = FontFamily.Monospace,
        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
        letterSpacing = 0.7.sp,
        maxLines = 1,
        modifier = Modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(vertical = 3.dp),
    )
}

/**
 * Large, borderless, background-free floating Coding lyrics view — matching
 * Original lyrics in scale (`30–32sp` ExtraBold) with zero cards, zero IDE
 * frames, zero status bars, and stepped ASCII blinking block cursor typing.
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
    val colors = relocColors()
    val isDark = colors.isDark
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

    // Discrete stepped 4-FPS cursor blink (authentic choppy ASCII block blink).
    val blinkTick = rememberAsciiTick(fps = 4, active = !reduceMotion)
    val listState = rememberLazyListState()
    val keepScroll = remember(listState) { keepScrollInList(listState) }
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
    val cursorOn = isTyping || (blinkTick % 2 == 0)
    val isSongDone = isSynced && lines.isNotEmpty() && activeIdx == lines.lastIndex && activeDone

    val rows = ArrayList<RenderedCodeRow>(
        if (!isSynced) lines.size + 4 else (activeIdx.coerceAtLeast(0) + 5),
    )
    headerFlat.forEachIndexed { hi, chars ->
        rows += RenderedCodeRow(
            key = "hdr-$hi",
            seekMs = null,
            tone = CodeRowTone.Header,
            text = buildCodeAnnotated(chars, CodeRowTone.Header, isDark),
        )
    }

    if (!isSynced) {
        lines.forEachIndexed { idx, line ->
            val annotated = if (line.text.isBlank()) {
                AnnotatedString("")
            } else {
                buildCodeAnnotated(bodyFlat[idx], CodeRowTone.PlainDoc, isDark)
            }
            rows += RenderedCodeRow(
                key = "plain-$idx",
                seekMs = null,
                tone = CodeRowTone.PlainDoc,
                text = annotated,
            )
        }
        rows += RenderedCodeRow(
            key = "plain-close",
            seekMs = null,
            tone = CodeRowTone.Header,
            text = buildCodeAnnotated(footerFlat, CodeRowTone.Header, isDark),
        )
    } else if (activeIdx < 0) {
        // Blank intro — zero upcoming lyric spoilers, just a big blinking block cursor.
        val indent = listOf(FlatCodeChar(' ', CodeTok.Plain), FlatCodeChar(' ', CodeTok.Plain))
        rows += RenderedCodeRow(
            key = "intro-blank",
            seekMs = null,
            tone = CodeRowTone.Active,
            text = buildCodeAnnotated(
                chars = indent,
                tone = CodeRowTone.Active,
                isDark = isDark,
                showCursor = true,
                cursorVisible = cursorOn,
            ),
        )
    } else {
        // Only completed past lines + active typing line — never spoil upcoming lyrics.
        for (ci in 0 until activeIdx) {
            rows += RenderedCodeRow(
                key = "past-$ci",
                seekMs = lines[ci].timeMs,
                tone = CodeRowTone.Past,
                text = buildCodeAnnotated(bodyFlat[ci], CodeRowTone.Past, isDark),
            )
        }
        val activeTone = if (isSongDone) CodeRowTone.Past else CodeRowTone.Active
        rows += RenderedCodeRow(
            key = "active-$activeIdx",
            seekMs = lines[activeIdx].timeMs,
            tone = activeTone,
            text = buildCodeAnnotated(
                chars = bodyFlat[activeIdx],
                tone = activeTone,
                isDark = isDark,
                visibleLimit = activeVisible,
                flashTail = if (isTyping) 2 else 0,
                showCursor = !isSongDone,
                cursorVisible = cursorOn,
            ),
        )

        if (isSongDone) {
            rows += RenderedCodeRow(
                key = "sync-close",
                seekMs = null,
                tone = CodeRowTone.Header,
                text = buildCodeAnnotated(
                    chars = footerFlat,
                    tone = CodeRowTone.Header,
                    isDark = isDark,
                    showCursor = true,
                    cursorVisible = cursorOn,
                ),
            )
        }
    }

    val typedLineCount = rows.size
    LaunchedEffect(isSynced, activeIdx, isSongDone, followLive, typedLineCount) {
        if (isSynced && followLive && typedLineCount > 0) {
            listState.animateScrollToItem((typedLineCount - 1).coerceAtLeast(0))
        }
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
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            items(rows, key = { it.key }) { row ->
                val isHeader = row.tone == CodeRowTone.Header
                val fontSize = when {
                    isHeader -> 20.sp
                    row.tone == CodeRowTone.PlainDoc -> 28.sp
                    else -> 31.sp
                }
                val lineHeight = when {
                    isHeader -> 26.sp
                    row.tone == CodeRowTone.PlainDoc -> 36.sp
                    else -> 39.sp
                }
                val clickMod = if (row.seekMs != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        followLive = true
                        onSeekToLine(row.seekMs)
                    }
                } else {
                    Modifier
                }
                Text(
                    text = row.text,
                    fontSize = fontSize,
                    lineHeight = lineHeight,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = (-0.4).sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(clickMod),
                )
            }
        }

        if (isSynced && !followLive) {
            Text(
                text = "[↓ LIVE]",
                color = colors.white,
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 10.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        followLive = true
                        scope.launch {
                            if (typedLineCount > 0) {
                                listState.animateScrollToItem(typedLineCount - 1)
                            }
                        }
                    }
                    .padding(horizontal = 4.dp, vertical = 4.dp),
            )
        }
    }
}
