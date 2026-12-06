package com.music.bitchord.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.music.bitchord.ui.graphics.argbPixels
import com.music.bitchord.ui.graphics.forPixelAccess
import com.music.bitchord.ui.graphics.toImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/** Ten-step luminance ramp for Darkroom (obsidian bg -> bright white characters). */
const val RELOC_ASCII_RAMP_DARK = " .:-=+*#%@"

/** Ten-step luminance ramp for Paper (light bg -> dense black characters). */
const val RELOC_ASCII_RAMP_LIGHT = "@%#*+=-:. "

/** Four-step ASCII spinner cycle (`| / - \`). */
val RELOC_ASCII_SPINNER = charArrayOf('|', '/', '-', '\\')

/** Precomputed monochrome ASCII tone grid (`shades[r * cols + c]` in `0..9`). */
class AsciiArtGrid(
    val cols: Int,
    val rows: Int,
    val shades: ByteArray,
)

/**
 * Stepped low-FPS ASCII clock (~6..12 FPS). Drives intentionally choppy,
 * discrete terminal-style animation steps instead of smooth 60/120fps springs.
 */
@Composable
fun rememberAsciiTick(fps: Int = 9, active: Boolean = true): Int {
    var tick by remember { mutableIntStateOf(0) }
    val intervalMs = (1000L / fps.coerceIn(1, 24)).coerceAtLeast(40L)
    LaunchedEffect(active, intervalMs) {
        if (!active) return@LaunchedEffect
        while (true) {
            delay(intervalMs)
            tick = (tick + 1) and 0x7FFF_FFFF
        }
    }
    return tick
}

/** Quantizes a continuous angle in degrees onto [steps] discrete ASCII stops. */
fun quantizeAsciiAngle(degrees: Float, steps: Int = 24): Float {
    val safeSteps = steps.coerceAtLeast(4)
    val stepDeg = 360f / safeSteps
    val snapped = floor((degrees / stepDeg) + 0.5f) * stepDeg
    val mod = snapped % 360f
    return if (mod < 0f) mod + 360f else mod
}

/** Quantizes a normalized `[0, 1]` scalar onto [levels] discrete stepped notches. */
fun quantizeAsciiLevel(value: Float, levels: Int = 8): Float {
    val safe = levels.coerceAtLeast(2)
    val clamped = value.coerceIn(0f, 1f)
    return floor(clamped * safe + 0.5f) / safe.toFloat()
}

/**
 * Downsamples packed ARGB [pixels] into a contrast-stretched [cols]×[rows]
 * ASCII tone grid (`0..9`), preserving clear subject silhouette on every cover.
 */
fun pixelsToAsciiGrid(
    pixels: IntArray,
    srcWidth: Int,
    srcHeight: Int,
    cols: Int,
    rows: Int,
): AsciiArtGrid {
    val safeCols = cols.coerceAtLeast(4)
    val safeRows = rows.coerceAtLeast(4)
    val out = ByteArray(safeCols * safeRows)
    if (pixels.isEmpty() || srcWidth <= 0 || srcHeight <= 0) {
        return AsciiArtGrid(safeCols, safeRows, out)
    }

    val lums = FloatArray(safeCols * safeRows)
    var minLum = 1f
    var maxLum = 0f

    for (r in 0 until safeRows) {
        val y0 = (r * srcHeight) / safeRows
        val y1 = (((r + 1) * srcHeight) / safeRows).coerceAtLeast(y0 + 1).coerceAtMost(srcHeight)
        for (c in 0 until safeCols) {
            val x0 = (c * srcWidth) / safeCols
            val x1 = (((c + 1) * srcWidth) / safeCols).coerceAtLeast(x0 + 1).coerceAtMost(srcWidth)
            var sum = 0f
            var count = 0
            for (y in y0 until y1) {
                val rowOff = y * srcWidth
                for (x in x0 until x1) {
                    val px = pixels[rowOff + x]
                    val red = ((px ushr 16) and 0xFF) / 255f
                    val green = ((px ushr 8) and 0xFF) / 255f
                    val blue = (px and 0xFF) / 255f
                    sum += 0.299f * red + 0.587f * green + 0.114f * blue
                    count++
                }
            }
            val lum = if (count > 0) sum / count else 0f
            lums[r * safeCols + c] = lum
            if (lum < minLum) minLum = lum
            if (lum > maxLum) maxLum = lum
        }
    }

    // Mild percentile-like stretch so dark/low-contrast sleeves stay crisp in ASCII.
    val span = (maxLum - minLum).coerceAtLeast(0.18f)
    for (i in lums.indices) {
        val stretched = ((lums[i] - minLum) / span).coerceIn(0f, 1f)
        // Slight S-curve gamma punch for strong monochrome ASCII contrast.
        val contrasted = sqrt(stretched).coerceIn(0f, 1f)
        out[i] = (contrasted * 9f + 0.5f).toInt().coerceIn(0, 9).toByte()
    }
    return AsciiArtGrid(safeCols, safeRows, out)
}

/**
 * Generates an ASCII character matrix for a spinning vinyl record at quantized
 * [angleDeg]. Returns [rows] strings of length [cols], pure ASCII characters.
 */
fun buildAsciiVinylLines(
    cols: Int,
    rows: Int,
    angleDeg: Float,
    grabbed: Boolean = false,
): List<String> {
    val safeCols = cols.coerceAtLeast(9)
    val safeRows = rows.coerceAtLeast(9)
    val cx = (safeCols - 1) * 0.5f
    val cy = (safeRows - 1) * 0.5f
    val radX = safeCols * 0.48f
    val radY = safeRows * 0.48f
    val snapped = quantizeAsciiAngle(angleDeg, steps = 24)
    val spinRad = snapped * (PI.toFloat() / 180f)
    val sheenRad = spinRad * 0.5f
    val sheenCos = cos(sheenRad)
    val sheenSin = sin(sheenRad)

    return List(safeRows) { y ->
        val sb = StringBuilder(safeCols)
        val ny = (y - cy) / radY
        for (x in 0 until safeCols) {
            val nx = (x - cx) / radX
            val dist = hypot(nx, ny)
            val ch = when {
                dist > 1.0f -> ' '
                dist < 0.11f -> ' ' // Hollow center spindle hole
                dist < 0.17f -> 'o' // Spindle collar
                dist < 0.34f -> {
                    // Rotating white center label with spinning index notch
                    val theta = atan2(ny, nx) - spinRad
                    val notch = abs(sin(theta)) < 0.24f && cos(theta) > 0f
                    when {
                        dist > 0.30f -> '@'
                        notch -> '-'
                        else -> '#'
                    }
                }
                dist > 0.92f -> if (grabbed) '@' else '#'
                else -> {
                    // Rotating vinyl grooves + twin diagonal specular sheen bands
                    val rotX = nx * sheenCos - ny * sheenSin
                    val rotY = nx * sheenSin + ny * sheenCos
                    val diag = abs(rotX + rotY) / (dist + 0.001f)
                    val grooveIdx = (dist * 18f).toInt()
                    val glintTheta = atan2(ny, nx) - spinRad
                    val onGlint = abs(sin(glintTheta)) < 0.14f && dist > 0.62f && dist < 0.84f
                    when {
                        onGlint -> '*'
                        diag < 0.28f -> if (grabbed) '@' else '%'
                        diag < 0.52f -> '='
                        grooveIdx % 3 == 0 -> ':'
                        grooveIdx % 3 == 1 -> '-'
                        else -> '.'
                    }
                }
            }
            sb.append(ch)
        }
        sb.toString()
    }
}

private object AsciiCoverCache {
    private const val MAX_ENTRIES = 160
    private val map = object : LinkedHashMap<String, AsciiArtGrid>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, AsciiArtGrid>?): Boolean =
            size > MAX_ENTRIES
    }

    @Synchronized
    fun get(key: String): AsciiArtGrid? = map[key]

    @Synchronized
    fun put(key: String, grid: AsciiArtGrid) {
        map[key] = grid
    }
}

/**
 * Renders any artwork [url] as real-time, crisp monochrome ASCII character art
 * (` .:-=+*#%@` in Darkroom, inverted in Paper) drawn directly on Compose [Canvas].
 * Uses an LRU cache and stepped 8-FPS ASCII loading placeholder when idle/loading.
 */
@Composable
fun RelocAsciiCover(
    url: String?,
    modifier: Modifier = Modifier,
    cols: Int = 34,
    rows: Int = 24,
    activeLoadingMotion: Boolean = true,
) {
    val colors = relocColors()
    val context = LocalPlatformContext.current
    val cacheKey = if (url.isNullOrBlank()) null else "$url|$cols|$rows"
    var grid by remember(cacheKey) {
        mutableStateOf(cacheKey?.let { AsciiCoverCache.get(it) })
    }

    LaunchedEffect(cacheKey) {
        if (cacheKey == null || url.isNullOrBlank()) {
            grid = null
            return@LaunchedEffect
        }
        AsciiCoverCache.get(cacheKey)?.let {
            grid = it
            return@LaunchedEffect
        }
        val decoded = withContext(Dispatchers.Default) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(url)
                    .size(cols * 2, rows * 2)
                    .forPixelAccess()
                    .build()
                val result = SingletonImageLoader.get(context).execute(request)
                val success = result as? SuccessResult ?: return@runCatching null
                val bitmap = success.image.toImageBitmap()
                val pixels = bitmap.argbPixels()
                pixelsToAsciiGrid(
                    pixels = pixels,
                    srcWidth = bitmap.width,
                    srcHeight = bitmap.height,
                    cols = cols,
                    rows = rows,
                )
            }.getOrNull()
        }
        if (decoded != null) {
            AsciiCoverCache.put(cacheKey, decoded)
            grid = decoded
        }
    }

    val spinTick = rememberAsciiTick(fps = 7, active = grid == null && activeLoadingMotion)
    val measurer = rememberTextMeasurer()
    val ramp = if (colors.isDark) RELOC_ASCII_RAMP_DARK else RELOC_ASCII_RAMP_LIGHT
    val sampleStyle = remember(cols) {
        val sz = when {
            cols >= 30 -> 9.sp
            cols >= 16 -> 7.sp
            else -> 6.sp
        }
        TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = sz,
            lineHeight = sz,
        )
    }
    val glyphAtlas = remember(measurer, sampleStyle) {
        val chars = (RELOC_ASCII_RAMP_DARK + "|/-\\+").toSet()
        chars.associateWith { ch -> measurer.measure(ch.toString(), sampleStyle) }
    }

    Canvas(
        modifier = modifier.background(colors.void),
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val current = grid
        if (current == null) {
            // Crisp stepped ASCII placeholder frame while artwork loads or is absent.
            val spinChar = RELOC_ASCII_SPINNER[spinTick % RELOC_ASCII_SPINNER.size]
            val layout = glyphAtlas[spinChar] ?: return@Canvas
            drawText(
                textLayoutResult = layout,
                color = colors.dim,
                topLeft = Offset(
                    (w - layout.size.width) * 0.5f,
                    (h - layout.size.height) * 0.5f,
                ),
            )
            return@Canvas
        }

        val cellW = w / current.cols.toFloat()
        val cellH = h / current.rows.toFloat()
        val shades = current.shades
        for (r in 0 until current.rows) {
            val rowOff = r * current.cols
            val py = r * cellH
            for (c in 0 until current.cols) {
                val tone = shades[rowOff + c].toInt().coerceIn(0, 9)
                val ch = ramp[tone]
                if (ch == ' ') continue
                val layout = glyphAtlas[ch] ?: continue
                // Darkroom lights bright tones; Paper inks dark tones.
                val intensity = if (colors.isDark) {
                    (tone / 9f)
                } else {
                    ((9 - tone) / 9f)
                }
                val alpha = (0.28f + intensity * 0.72f).coerceIn(0.28f, 1f)
                val px = c * cellW + (cellW - layout.size.width) * 0.5f
                val ty = py + (cellH - layout.size.height) * 0.5f
                drawText(
                    textLayoutResult = layout,
                    color = colors.white.copy(alpha = alpha),
                    topLeft = Offset(px, ty),
                )
            }
        }
    }
}
