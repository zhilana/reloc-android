package com.music.bitchord.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix

/**
 * Reloc darkroom monochrome palette tokens (`r == g == b` across every surface).
 * Shared across `sharedUi` and `app` so backdrops, shells, and monochrome covers
 * stay completely free of chromatic tint — reserving color strictly for the
 * syntax tokens inside `Coding` lyrics mode.
 */
object RelocPalette {
    val Void = Color(0xFF060606)
    val Surface = Color(0xFF0C0C0C)
    val Well = Color(0xFF141414)
    val Elevated = Color(0xFF1A1A1A)
    val Hairline = Color(0xFF242424)
    val Ash = Color(0xFF4E4E4E)
    val Dim = Color(0xFF848484)
    val Silver = Color(0xFFC0C0C0)
    val Ink = Color(0xFFEEEEEE)
    val White = Color(0xFFFFFFFF)
}

/** GPU color-matrix filter that desaturates artwork to crisp silver-gelatin monochrome. */
val RelocMonochromeColorFilter: ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix().apply { setToSaturation(0f) },
)

/**
 * Controls whether album/track/artist artwork renders in Reloc monochrome (`true`)
 * or original full color (`false`). Toggling updates every visible cover on the next frame.
 */
val LocalRelocMonochromeCovers = compositionLocalOf { true }

/** Returns [RelocMonochromeColorFilter] when monochrome cover art is active, else `null`. */
@Composable
fun relocCoverColorFilter(): ColorFilter? =
    if (LocalRelocMonochromeCovers.current) RelocMonochromeColorFilter else null
