package com.pixl.app.effects

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.roundToInt

/**
 * Deterministic k-means color quantizer computed once per source image on a compact sample
 * grid so switching palette size or sliding controls remains instantaneous.
 */
object AutoPalette {

    fun extract(bitmap: Bitmap, kColors: Int, maxIterations: Int = 14): IntArray {
        val k = kColors.coerceIn(4, 32)
        val sampleMax = 96
        val scale = minOf(1f, sampleMax.toFloat() / maxOf(bitmap.width, bitmap.height).coerceAtLeast(1))
        val sw = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
        val sh = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
        val sampled = if (sw == bitmap.width && sh == bitmap.height) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, sw, sh, true)
        }

        val total = sw * sh
        val pixels = IntArray(total)
        sampled.getPixels(pixels, 0, sw, 0, 0, sw, sh)
        if (sampled !== bitmap) {
            sampled.recycle()
        }

        if (total == 0) {
            return Palettes.NEON_CITY.colors.toIntArray()
        }

        val rSamples = FloatArray(total)
        val gSamples = FloatArray(total)
        val bSamples = FloatArray(total)
        for (i in 0 until total) {
            val c = pixels[i]
            rSamples[i] = Color.red(c).toFloat()
            gSamples[i] = Color.green(c).toFloat()
            bSamples[i] = Color.blue(c).toFloat()
        }

        // Deterministic k-means++ style spread initialization
        val cR = FloatArray(k)
        val cG = FloatArray(k)
        val cB = FloatArray(k)

        cR[0] = rSamples[total / 2]
        cG[0] = gSamples[total / 2]
        cB[0] = bSamples[total / 2]

        val minDistSq = FloatArray(total) { Float.MAX_VALUE }
        for (cIdx in 1 until k) {
            var farthestIdx = 0
            var farthestDist = -1f
            val prevR = cR[cIdx - 1]
            val prevG = cG[cIdx - 1]
            val prevB = cB[cIdx - 1]

            for (i in 0 until total) {
                val dr = rSamples[i] - prevR
                val dg = gSamples[i] - prevG
                val db = bSamples[i] - prevB
                val d = dr * dr * 0.30f + dg * dg * 0.59f + db * db * 0.11f
                if (d < minDistSq[i]) {
                    minDistSq[i] = d
                }
                if (minDistSq[i] > farthestDist) {
                    farthestDist = minDistSq[i]
                    farthestIdx = i
                }
            }
            cR[cIdx] = rSamples[farthestIdx]
            cG[cIdx] = gSamples[farthestIdx]
            cB[cIdx] = bSamples[farthestIdx]
        }

        val sumR = FloatArray(k)
        val sumG = FloatArray(k)
        val sumB = FloatArray(k)
        val counts = IntArray(k)

        repeat(maxIterations) {
            sumR.fill(0f)
            sumG.fill(0f)
            sumB.fill(0f)
            counts.fill(0)

            var moved = false
            for (i in 0 until total) {
                val pr = rSamples[i]
                val pg = gSamples[i]
                val pb = bSamples[i]

                var bestCluster = 0
                var bestDist = Float.MAX_VALUE
                for (cIdx in 0 until k) {
                    val dr = pr - cR[cIdx]
                    val dg = pg - cG[cIdx]
                    val db = pb - cB[cIdx]
                    val dist = dr * dr * 0.30f + dg * dg * 0.59f + db * db * 0.11f
                    if (dist < bestDist) {
                        bestDist = dist
                        bestCluster = cIdx
                    }
                }
                sumR[bestCluster] += pr
                sumG[bestCluster] += pg
                sumB[bestCluster] += pb
                counts[bestCluster]++
            }

            for (cIdx in 0 until k) {
                val cnt = counts[cIdx]
                if (cnt > 0) {
                    val nr = sumR[cIdx] / cnt
                    val ng = sumG[cIdx] / cnt
                    val nb = sumB[cIdx] / cnt
                    if (kotlin.math.abs(nr - cR[cIdx]) > 0.5f ||
                        kotlin.math.abs(ng - cG[cIdx]) > 0.5f ||
                        kotlin.math.abs(nb - cB[cIdx]) > 0.5f
                    ) {
                        moved = true
                    }
                    cR[cIdx] = nr
                    cG[cIdx] = ng
                    cB[cIdx] = nb
                }
            }
            if (!moved) return@repeat
        }

        // Sort extracted colors from dark to bright for clean UI display
        val colors = List(k) { idx ->
            Color.rgb(
                cR[idx].roundToInt().coerceIn(0, 255),
                cG[idx].roundToInt().coerceIn(0, 255),
                cB[idx].roundToInt().coerceIn(0, 255)
            )
        }.sortedBy { c ->
            Color.red(c) * 0.299f + Color.green(c) * 0.587f + Color.blue(c) * 0.114f
        }

        return colors.toIntArray()
    }
}
