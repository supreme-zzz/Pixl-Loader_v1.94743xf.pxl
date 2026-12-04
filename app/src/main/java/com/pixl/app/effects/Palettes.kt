package com.pixl.app.effects

import android.graphics.Color
import com.pixl.app.data.CustomPalette
import kotlin.math.roundToInt

data class PixelPreset(
    val id: String,
    val name: String,
    val colors: List<Int>,
    val defaultBlockSize: Int = 8,
    val defaultDither: DitherMode = DitherMode.BAYER_8,
    val defaultOutline: Boolean = true,
    val defaultGlow: Boolean = false,
    val defaultScanlines: Boolean = false,
    val defaultPaletteSize: Int = 12,
    val isAuto: Boolean = false
)

object Palettes {
    private fun hex(value: String): Int = Color.parseColor(value)

    val NEON_CITY = PixelPreset(
        id = "neon_city",
        name = "Neon City",
        colors = listOf(
            hex("#120A24"),
            hex("#2A1650"),
            hex("#4B2A7B"),
            hex("#8A2F8F"),
            hex("#C2307F"),
            hex("#FF5FA2"),
            hex("#FF9A3C"),
            hex("#FFD97A"),
            hex("#FFB3C7"),
            hex("#1F6F8B"),
            hex("#4CF0E8"),
            hex("#E8FFFB")
        ),
        defaultBlockSize = 8,
        defaultDither = DitherMode.BAYER_8,
        defaultOutline = true,
        defaultGlow = true,
        defaultScanlines = false,
        defaultPaletteSize = 12
    )

    val GAMEBOY = PixelPreset(
        id = "gameboy",
        name = "Gameboy",
        colors = listOf(
            hex("#0F380F"),
            hex("#306230"),
            hex("#8BAC0F"),
            hex("#9BBC0F")
        ),
        defaultBlockSize = 8,
        defaultDither = DitherMode.BAYER_4,
        defaultOutline = true,
        defaultGlow = false,
        defaultScanlines = false,
        defaultPaletteSize = 4
    )

    val CGA = PixelPreset(
        id = "cga",
        name = "CGA",
        colors = listOf(
            hex("#000000"),
            hex("#55FFFF"),
            hex("#FF55FF"),
            hex("#FFFFFF")
        ),
        defaultBlockSize = 8,
        defaultDither = DitherMode.BAYER_8,
        defaultOutline = true,
        defaultGlow = true,
        defaultScanlines = true,
        defaultPaletteSize = 4
    )

    val SUNSET = PixelPreset(
        id = "sunset",
        name = "Sunset",
        colors = listOf(
            hex("#140C1C"),
            hex("#301A4B"),
            hex("#5D275D"),
            hex("#8F2D56"),
            hex("#C83E4D"),
            hex("#F26430"),
            hex("#FF9F1C"),
            hex("#FFD166"),
            hex("#FFF3B0"),
            hex("#264653")
        ),
        defaultBlockSize = 8,
        defaultDither = DitherMode.BAYER_8,
        defaultOutline = true,
        defaultGlow = false,
        defaultScanlines = false,
        defaultPaletteSize = 10
    )

    val MONO = PixelPreset(
        id = "mono",
        name = "Mono",
        colors = listOf(
            hex("#08080A"),
            hex("#2B2D38"),
            hex("#5D6275"),
            hex("#9BA2B8"),
            hex("#D5DBE8"),
            hex("#F7FAFF")
        ),
        defaultBlockSize = 8,
        defaultDither = DitherMode.BAYER_8,
        defaultOutline = false,
        defaultGlow = false,
        defaultScanlines = false,
        defaultPaletteSize = 6
    )

    val VAPORWAVE = PixelPreset(
        id = "vaporwave",
        name = "Vaporwave",
        colors = listOf(
            hex("#110726"),
            hex("#2B0F54"),
            hex("#561D8C"),
            hex("#9B36B8"),
            hex("#FF47A3"),
            hex("#FF85C8"),
            hex("#058ED9"),
            hex("#01CDF9"),
            hex("#5CF2D6"),
            hex("#B9FBE7"),
            hex("#FFE699"),
            hex("#FFF9F5")
        ),
        defaultBlockSize = 8,
        defaultDither = DitherMode.BAYER_8,
        defaultOutline = true,
        defaultGlow = true,
        defaultScanlines = true,
        defaultPaletteSize = 12
    )

    val AUTO = PixelPreset(
        id = "auto",
        name = "Auto",
        colors = emptyList(),
        defaultBlockSize = 8,
        defaultDither = DitherMode.BAYER_8,
        defaultOutline = true,
        defaultGlow = false,
        defaultScanlines = false,
        defaultPaletteSize = 16,
        isAuto = true
    )

    val BUILT_IN: List<PixelPreset> = listOf(
        NEON_CITY,
        GAMEBOY,
        CGA,
        SUNSET,
        MONO,
        VAPORWAVE,
        AUTO
    )

    fun allPresets(customPalettes: List<CustomPalette>): List<PixelPreset> {
        val customMapped = customPalettes.map { cp ->
            PixelPreset(
                id = cp.id,
                name = cp.name,
                colors = cp.colors,
                defaultBlockSize = 8,
                defaultDither = DitherMode.BAYER_8,
                defaultOutline = true,
                defaultGlow = false,
                defaultScanlines = false,
                defaultPaletteSize = cp.colors.size.coerceIn(4, 32)
            )
        }
        return BUILT_IN + customMapped
    }

    /**
     * Resamples a fixed palette to targetSize (4..32) so the user's Palette Size slider
     * either subsets or smoothly interpolates intermediate ramps while keeping endpoints crisp.
     */
    fun resizePalette(baseColors: List<Int>, targetSize: Int): IntArray {
        val clamped = targetSize.coerceIn(4, 32)
        if (baseColors.isEmpty()) return IntArray(0)
        if (baseColors.size == clamped) return baseColors.toIntArray()

        if (clamped < baseColors.size) {
            return IntArray(clamped) { i ->
                val idx = ((i.toFloat() / (clamped - 1).coerceAtLeast(1)) * (baseColors.size - 1))
                    .roundToInt()
                    .coerceIn(0, baseColors.size - 1)
                baseColors[idx]
            }
        }

        // Expand palette via piecewise linear interpolation across color stops
        return IntArray(clamped) { i ->
            val pos = (i.toFloat() / (clamped - 1).coerceAtLeast(1)) * (baseColors.size - 1)
            val low = pos.toInt().coerceIn(0, baseColors.size - 1)
            val high = (low + 1).coerceAtMost(baseColors.size - 1)
            val frac = pos - low
            val c0 = baseColors[low]
            val c1 = baseColors[high]
            val r = (Color.red(c0) + ((Color.red(c1) - Color.red(c0)) * frac)).roundToInt().coerceIn(0, 255)
            val g = (Color.green(c0) + ((Color.green(c1) - Color.green(c0)) * frac)).roundToInt().coerceIn(0, 255)
            val b = (Color.blue(c0) + ((Color.blue(c1) - Color.blue(c0)) * frac)).roundToInt().coerceIn(0, 255)
            Color.rgb(r, g, b)
        }
    }
}
