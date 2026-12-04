package com.pixl.app.effects

enum class DitherMode(val label: String, val shaderCode: Int) {
    OFF("Off", 0),
    BAYER_4("Bayer 4", 1),
    BAYER_8("Bayer 8", 2)
}

object Dither {
    // Normalized [-0.5f, +0.5f] ordered Bayer 4x4 matrix
    private val BAYER_4X4_RAW = intArrayOf(
         0,  8,  2, 10,
        12,  4, 14,  6,
         3, 11,  1,  9,
        15,  7, 13,  5
    )

    // Normalized [-0.5f, +0.5f] ordered Bayer 8x8 matrix
    private val BAYER_8X8_RAW = intArrayOf(
         0, 32,  8, 40,  2, 34, 10, 42,
        48, 16, 56, 24, 50, 18, 58, 26,
        12, 44,  4, 36, 14, 46,  6, 38,
        60, 28, 52, 20, 62, 30, 54, 22,
         3, 35, 11, 43,  1, 33,  9, 41,
        51, 19, 59, 27, 49, 17, 57, 25,
        15, 47,  7, 39, 13, 45,  5, 37,
        63, 31, 55, 23, 61, 29, 53, 21
    )

    val BAYER_4X4: FloatArray = FloatArray(16) { i ->
        (BAYER_4X4_RAW[i] + 0.5f) / 16f - 0.5f
    }

    val BAYER_8X8: FloatArray = FloatArray(64) { i ->
        (BAYER_8X8_RAW[i] + 0.5f) / 64f - 0.5f
    }

    fun sampleOffset(mode: DitherMode, gridX: Int, gridY: Int): Float {
        return when (mode) {
            DitherMode.OFF -> 0f
            DitherMode.BAYER_4 -> {
                val x = gridX and 3
                val y = gridY and 3
                BAYER_4X4[(y shl 2) + x]
            }
            DitherMode.BAYER_8 -> {
                val x = gridX and 7
                val y = gridY and 7
                BAYER_8X8[(y shl 3) + x]
            }
        }
    }
}
