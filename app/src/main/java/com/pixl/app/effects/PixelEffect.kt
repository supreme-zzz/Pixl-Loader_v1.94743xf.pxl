package com.pixl.app.effects

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.exifinterface.media.ExifInterface
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class CropAspect(val label: String, val ratio: Float?) {
    FREE("Free", null),
    SQUARE("1:1", 1f),
    FOUR_THREE("4:3", 4f / 3f),
    SIXTEEN_NINE("16:9", 16f / 9f),
    NINE_SIXTEEN("9:16", 9f / 16f)
}

data class NormalizedRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
) {
    fun sanitized(): NormalizedRect {
        val l = left.coerceIn(0f, 0.9f)
        val t = top.coerceIn(0f, 0.9f)
        val r = right.coerceIn(l + 0.08f, 1f)
        val b = bottom.coerceIn(t + 0.08f, 1f)
        return NormalizedRect(l, t, r, b)
    }
}

data class EditParams(
    val cropAspect: CropAspect = CropAspect.FREE,
    val freeCropRect: NormalizedRect = NormalizedRect(),
    val rotationDegrees: Int = 0, // 0, 90, 180, 270
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val blockSize: Int = 8,       // 4..64 px
    val presetId: String = "neon_city",
    val paletteSize: Int = 12,    // 4..32 colors
    val ditherMode: DitherMode = DitherMode.BAYER_8,
    val outline: Boolean = true,
    val boostContrastSaturation: Boolean = true,
    val neonGlow: Boolean = true,
    val scanlines: Boolean = false
)

object PixelEffect {

    private const val MAX_DECODE_EDGE = 4096

    /**
     * Decodes any supported Android image URI (JPEG, PNG, WebP, GIF first frame, BMP,
     * HEIC/HEIF on Android 9+, AVIF on Android 12+, DNG/RAW where system decoder supports),
     * honors EXIF orientation, and caps the longest edge at 4096 px. Never crashes.
     */
    fun decodeUriSafely(context: Context, uri: Uri): Result<Bitmap> = runCatching {
        val resolver = context.contentResolver

        // 1. Read bounds first to calculate safe power-of-two inSampleSize
        val boundsOpts = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
            Unit
        } ?: error("Could not open image file.")

        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
            error("This image format could not be decoded on your device.")
        }

        var sampleSize = 1
        while (max(boundsOpts.outWidth / sampleSize, boundsOpts.outHeight / sampleSize) > MAX_DECODE_EDGE * 2) {
            sampleSize *= 2
        }

        // 2. Read EXIF orientation if present
        val exifOrientation = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        // 3. Decode ARGB_8888 mutable/software-accessible bitmap
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val rawBitmap = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: error("Unable to read image data.")

        // 4. Apply EXIF orientation + cap longest edge to 4096 px
        val matrix = Matrix()
        when (exifOrientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
        }

        val oriented = if (!matrix.isIdentity) {
            val rotated = Bitmap.createBitmap(
                rawBitmap,
                0,
                0,
                rawBitmap.width,
                rawBitmap.height,
                matrix,
                true
            )
            if (rotated !== rawBitmap) rawBitmap.recycle()
            rotated
        } else {
            rawBitmap
        }

        val longEdge = max(oriented.width, oriented.height)
        val capped = if (longEdge > MAX_DECODE_EDGE) {
            val scale = MAX_DECODE_EDGE.toFloat() / longEdge.toFloat()
            val tw = (oriented.width * scale).roundToInt().coerceAtLeast(1)
            val th = (oriented.height * scale).roundToInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(oriented, tw, th, true)
            if (scaled !== oriented) oriented.recycle()
            scaled
        } else {
            oriented
        }

        if (capped.config != Bitmap.Config.ARGB_8888) {
            val converted = capped.copy(Bitmap.Config.ARGB_8888, false)
            capped.recycle()
            converted
        } else {
            capped
        }
    }

    /**
     * Applies user rotation (90-degree increments), flip, and crop aspect/bounds.
     */
    fun applyGeometry(source: Bitmap, params: EditParams, maxEdgeCap: Int? = null): Bitmap {
        val m = Matrix()
        val rot = ((params.rotationDegrees % 360) + 360) % 360
        if (rot != 0) {
            m.postRotate(rot.toFloat())
        }
        val sx = if (params.flipHorizontal) -1f else 1f
        val sy = if (params.flipVertical) -1f else 1f
        if (sx != 1f || sy != 1f) {
            m.postScale(sx, sy)
        }

        val transformed = if (!m.isIdentity) {
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, m, false)
        } else {
            source
        }

        val tw = transformed.width
        val th = transformed.height

        val cropRect = if (params.cropAspect == CropAspect.FREE) {
            val r = params.freeCropRect.sanitized()
            val left = (r.left * tw).roundToInt().coerceIn(0, tw - 1)
            val top = (r.top * th).roundToInt().coerceIn(0, th - 1)
            val right = (r.right * tw).roundToInt().coerceIn(left + 1, tw)
            val bottom = (r.bottom * th).roundToInt().coerceIn(top + 1, th)
            intArrayOf(left, top, right - left, bottom - top)
        } else {
            val targetRatio = params.cropAspect.ratio ?: 1f
            val currentRatio = tw.toFloat() / th.toFloat()
            if (currentRatio > targetRatio) {
                val cw = (th * targetRatio).roundToInt().coerceIn(1, tw)
                val left = (tw - cw) / 2
                intArrayOf(left, 0, cw, th)
            } else {
                val ch = (tw / targetRatio).roundToInt().coerceIn(1, th)
                val top = (th - ch) / 2
                intArrayOf(0, top, tw, ch)
            }
        }

        val cropped = if (cropRect[0] == 0 && cropRect[1] == 0 && cropRect[2] == tw && cropRect[3] == th) {
            transformed
        } else {
            val sub = Bitmap.createBitmap(transformed, cropRect[0], cropRect[1], cropRect[2], cropRect[3])
            if (transformed !== source && sub !== transformed) {
                transformed.recycle()
            }
            sub
        }

        if (maxEdgeCap != null && max(cropped.width, cropped.height) > maxEdgeCap) {
            val scale = maxEdgeCap.toFloat() / max(cropped.width, cropped.height).toFloat()
            val nw = (cropped.width * scale).roundToInt().coerceAtLeast(1)
            val nh = (cropped.height * scale).roundToInt().coerceAtLeast(1)
            val reduced = Bitmap.createScaledBitmap(cropped, nw, nh, true)
            if (cropped !== source && reduced !== cropped) {
                cropped.recycle()
            }
            return reduced
        }

        return cropped
    }

    /**
     * Renders the one-pass pixel effect using AGSL RuntimeShader on Android 13+ (API 33+)
     * with an identical CPU block-sampling fallback for Android 8-12 (API 26-32).
     */
    fun render(
        croppedSource: Bitmap,
        params: EditParams,
        activePalette: IntArray
    ): Bitmap {
        val safePalette = if (activePalette.isNotEmpty()) {
            activePalette
        } else {
            Palettes.NEON_CITY.colors.toIntArray()
        }

        val block = params.blockSize.coerceIn(4, 64)
        val gridW = max(1, croppedSource.width / block)
        val gridH = max(1, croppedSource.height / block)

        // Step 1: Compute exact average color per square block across the grid
        val blockAvgBitmap = averageBlocks(croppedSource, gridW, gridH, block)

        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                renderAgsl(blockAvgBitmap, gridW, gridH, block, params, safePalette)
            }.getOrElse {
                renderCpu(blockAvgBitmap, gridW, gridH, block, params, safePalette)
            }
        } else {
            renderCpu(blockAvgBitmap, gridW, gridH, block, params, safePalette)
        }

        blockAvgBitmap.recycle()
        return result
    }

    private fun averageBlocks(source: Bitmap, gridW: Int, gridH: Int, block: Int): Bitmap {
        val sw = source.width
        val sh = source.height
        val srcPixels = IntArray(sw * sh)
        source.getPixels(srcPixels, 0, sw, 0, 0, sw, sh)

        val avgGrid = IntArray(gridW * gridH)
        for (gy in 0 until gridH) {
            val yStart = gy * block
            val yEnd = min(sh, yStart + block)
            for (gx in 0 until gridW) {
                val xStart = gx * block
                val xEnd = min(sw, xStart + block)
                var rSum = 0L
                var gSum = 0L
                var bSum = 0L
                var count = 0
                for (py in yStart until yEnd) {
                    val rowOffset = py * sw
                    for (px in xStart until xEnd) {
                        val c = srcPixels[rowOffset + px]
                        rSum += (c shr 16) and 0xFF
                        gSum += (c shr 8) and 0xFF
                        bSum += c and 0xFF
                        count++
                    }
                }
                val denom = count.coerceAtLeast(1)
                val r = (rSum / denom).toInt()
                val g = (gSum / denom).toInt()
                val b = (bSum / denom).toInt()
                avgGrid[gy * gridW + gx] = Color.rgb(r, g, b)
            }
        }

        return Bitmap.createBitmap(avgGrid, gridW, gridH, Bitmap.Config.ARGB_8888)
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun renderAgsl(
        blockBitmap: Bitmap,
        gridW: Int,
        gridH: Int,
        blockSize: Int,
        params: EditParams,
        palette: IntArray
    ): Bitmap {
        val outW = gridW * blockSize
        val outH = gridH * blockSize
        val shader = RuntimeShader(AGSL_PIXEL_SHADER)

        val inputShader = BitmapShader(blockBitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        shader.setInputShader("gridShader", inputShader)
        shader.setFloatUniform("gridSize", gridW.toFloat(), gridH.toFloat())
        shader.setFloatUniform("blockSize", blockSize.toFloat())
        shader.setIntUniform("ditherMode", params.ditherMode.shaderCode)
        shader.setIntUniform("paletteCount", palette.size.coerceIn(1, 32))
        shader.setIntUniform("enableOutline", if (params.outline) 1 else 0)
        shader.setIntUniform("enableBoost", if (params.boostContrastSaturation) 1 else 0)
        shader.setIntUniform("enableGlow", if (params.neonGlow) 1 else 0)
        shader.setIntUniform("enableScanlines", if (params.scanlines) 1 else 0)

        val flatPalette = FloatArray(32 * 4)
        for (i in 0 until min(32, palette.size)) {
            val c = palette[i]
            flatPalette[i * 4] = Color.red(c) / 255f
            flatPalette[i * 4 + 1] = Color.green(c) / 255f
            flatPalette[i * 4 + 2] = Color.blue(c) / 255f
            flatPalette[i * 4 + 3] = 1f
        }
        shader.setFloatUniform("palette", flatPalette)

        val outBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outBitmap)
        val paint = Paint().apply {
            isAntiAlias = false
            isFilterBitmap = false
            this.shader = shader
        }
        canvas.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), paint)
        return outBitmap
    }

    private fun renderCpu(
        blockBitmap: Bitmap,
        gridW: Int,
        gridH: Int,
        blockSize: Int,
        params: EditParams,
        palette: IntArray
    ): Bitmap {
        val gridPixels = IntArray(gridW * gridH)
        blockBitmap.getPixels(gridPixels, 0, gridW, 0, 0, gridW, gridH)

        val palSize = min(32, palette.size)
        val palR = IntArray(palSize) { Color.red(palette[it]) }
        val palG = IntArray(palSize) { Color.green(palette[it]) }
        val palB = IntArray(palSize) { Color.blue(palette[it]) }

        val mappedGrid = IntArray(gridW * gridH)
        val lumGrid = FloatArray(gridW * gridH)
        val neonMask = FloatArray(gridW * gridH)

        val ditherStrength = 38f

        // Core pass per grid cell: boost -> Bayer ordered dither -> nearest palette color
        for (gy in 0 until gridH) {
            for (gx in 0 until gridW) {
                val idx = gy * gridW + gx
                val src = gridPixels[idx]
                var rf = Color.red(src).toFloat()
                var gf = Color.green(src).toFloat()
                var bf = Color.blue(src).toFloat()

                if (params.boostContrastSaturation) {
                    // Contrast boost around midpoint + saturation boost
                    rf = (rf - 128f) * 1.16f + 128f
                    gf = (gf - 128f) * 1.16f + 128f
                    bf = (bf - 128f) * 1.16f + 128f
                    val gray = rf * 0.299f + gf * 0.587f + bf * 0.114f
                    rf = gray + (rf - gray) * 1.24f
                    gf = gray + (gf - gray) * 1.24f
                    bf = gray + (bf - gray) * 1.24f
                }

                val dOffset = Dither.sampleOffset(params.ditherMode, gx, gy) * ditherStrength
                val dr = (rf + dOffset).coerceIn(0f, 255f)
                val dg = (gf + dOffset).coerceIn(0f, 255f)
                val db = (bf + dOffset).coerceIn(0f, 255f)

                var bestIdx = 0
                var bestDist = Float.MAX_VALUE
                for (p in 0 until palSize) {
                    val rr = dr - palR[p]
                    val gg = dg - palG[p]
                    val bb = db - palB[p]
                    val dist = rr * rr * 0.30f + gg * gg * 0.59f + bb * bb * 0.11f
                    if (dist < bestDist) {
                        bestDist = dist
                        bestIdx = p
                    }
                }

                val mr = palR[bestIdx]
                val mg = palG[bestIdx]
                val mb = palB[bestIdx]
                mappedGrid[idx] = Color.rgb(mr, mg, mb)
                val lum = (mr * 0.299f + mg * 0.587f + mb * 0.114f) / 255f
                lumGrid[idx] = lum

                // Detect bright cyan or magenta/pink accent blocks for neon glow
                val isCyan = mg > 165 && mb > 180 && (mb - mr) > 45
                val isPink = mr > 180 && mb > 110 && (mr - mg) > 55
                neonMask[idx] = if ((isCyan || isPink) && lum > 0.45f) 1f else 0f
            }
        }

        // Optional 1-grid-unit dark outline + neon glow on grid
        val finalGrid = IntArray(gridW * gridH)
        for (gy in 0 until gridH) {
            for (gx in 0 until gridW) {
                val idx = gy * gridW + gx
                val baseColor = mappedGrid[idx]
                var r = Color.red(baseColor).toFloat()
                var g = Color.green(baseColor).toFloat()
                var b = Color.blue(baseColor).toFloat()

                if (params.outline) {
                    val lumHere = lumGrid[idx]
                    val lumRight = lumGrid[gy * gridW + min(gridW - 1, gx + 1)]
                    val lumDown = lumGrid[min(gridH - 1, gy + 1) * gridW + gx]
                    val edgeDiff = max(lumRight - lumHere, lumDown - lumHere)
                    if (edgeDiff > 0.22f) {
                        r *= 0.32f
                        g *= 0.28f
                        b *= 0.38f
                    }
                }

                if (params.neonGlow) {
                    var neighborNeon = 0f
                    var glowR = 0f
                    var glowG = 0f
                    var glowB = 0f
                    for (ny in max(0, gy - 1)..min(gridH - 1, gy + 1)) {
                        for (nx in max(0, gx - 1)..min(gridW - 1, gx + 1)) {
                            val nIdx = ny * gridW + nx
                            val w = neonMask[nIdx]
                            if (w > 0f) {
                                neighborNeon += w
                                val nc = mappedGrid[nIdx]
                                glowR += Color.red(nc)
                                glowG += Color.green(nc)
                                glowB += Color.blue(nc)
                            }
                        }
                    }
                    if (neighborNeon > 0f) {
                        val inv = 1f / neighborNeon
                        val strength = min(0.32f, neighborNeon * 0.065f)
                        r = (r + (glowR * inv) * strength).coerceAtMost(255f)
                        g = (g + (glowG * inv) * strength).coerceAtMost(255f)
                        b = (b + (glowB * inv) * strength).coerceAtMost(255f)
                    }
                }

                finalGrid[idx] = Color.rgb(
                    r.roundToInt().coerceIn(0, 255),
                    g.roundToInt().coerceIn(0, 255),
                    b.roundToInt().coerceIn(0, 255)
                )
            }
        }

        // Expand nearest-neighbor chunky blocks + optional crisp scanlines
        val outW = gridW * blockSize
        val outH = gridH * blockSize
        val outPixels = IntArray(outW * outH)

        for (py in 0 until outH) {
            val gy = min(gridH - 1, py / blockSize)
            val scanFactor = if (params.scanlines && (py % 2 == 1)) 0.80f else 1f
            val outRow = py * outW
            val gridRow = gy * gridW

            for (px in 0 until outW) {
                val gx = min(gridW - 1, px / blockSize)
                val c = finalGrid[gridRow + gx]
                if (scanFactor < 1f) {
                    val sr = (Color.red(c) * scanFactor).roundToInt()
                    val sg = (Color.green(c) * scanFactor).roundToInt()
                    val sb = (Color.blue(c) * scanFactor).roundToInt()
                    outPixels[outRow + px] = Color.rgb(sr, sg, sb)
                } else {
                    outPixels[outRow + px] = c
                }
            }
        }

        return Bitmap.createBitmap(outPixels, outW, outH, Bitmap.Config.ARGB_8888)
    }

    private const val AGSL_PIXEL_SHADER = """
        uniform shader gridShader;
        uniform float2 gridSize;
        uniform float blockSize;
        uniform int ditherMode;
        uniform int paletteCount;
        uniform int enableOutline;
        uniform int enableBoost;
        uniform int enableGlow;
        uniform int enableScanlines;
        uniform float4 palette[32];

        float bayer2(float2 p) {
            float x = mod(floor(p.x), 2.0);
            float y = mod(floor(p.y), 2.0);
            return mod(2.0 * x + 3.0 * y, 4.0);
        }

        float bayerOffset(float2 cell, int mode) {
            if (mode == 0) return 0.0;
            if (mode == 1) {
                float v = 4.0 * bayer2(cell) + bayer2(floor(cell / 2.0));
                return (v + 0.5) / 16.0 - 0.5;
            }
            float v = 16.0 * bayer2(cell) + 4.0 * bayer2(floor(cell / 2.0)) + bayer2(floor(cell / 4.0));
            return (v + 0.5) / 64.0 - 0.5;
        }

        float3 boostColor(float3 c, int doBoost) {
            if (doBoost == 0) return c;
            float3 contrasted = (c - 0.5) * 1.16 + 0.5;
            float gray = dot(contrasted, float3(0.299, 0.587, 0.114));
            return clamp(mix(float3(gray), contrasted, 1.24), 0.0, 1.0);
        }

        float3 quantizeCell(float2 cell) {
            float2 clamped = clamp(cell, float2(0.0), gridSize - float2(1.0));
            float3 raw = gridShader.eval(clamped + float2(0.5)).rgb;
            float3 boosted = boostColor(raw, enableBoost);
            float d = bayerOffset(clamped, ditherMode) * (38.0 / 255.0);
            float3 target = clamp(boosted + float3(d), 0.0, 1.0);

            float3 best = palette[0].rgb;
            float bestDist = 999.0;
            for (int i = 0; i < 32; i++) {
                if (i >= paletteCount) break;
                float3 pc = palette[i].rgb;
                float3 diff = target - pc;
                float dist = diff.r * diff.r * 0.30 + diff.g * diff.g * 0.59 + diff.b * diff.b * 0.11;
                if (dist < bestDist) {
                    bestDist = dist;
                    best = pc;
                }
            }
            return best;
        }

        half4 main(float2 fragCoord) {
            float2 cell = floor(fragCoord / blockSize);
            float3 col = quantizeCell(cell);

            if (enableOutline == 1) {
                float lumHere = dot(col, float3(0.299, 0.587, 0.114));
                float lumRight = dot(quantizeCell(cell + float2(1.0, 0.0)), float3(0.299, 0.587, 0.114));
                float lumDown = dot(quantizeCell(cell + float2(0.0, 1.0)), float3(0.299, 0.587, 0.114));
                if (max(lumRight - lumHere, lumDown - lumHere) > 0.22) {
                    col *= float3(0.32, 0.28, 0.38);
                }
            }

            if (enableGlow == 1) {
                float3 glowAcc = float3(0.0);
                float count = 0.0;
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        float3 nc = quantizeCell(cell + float2(float(dx), float(dy)));
                        float lum = dot(nc, float3(0.299, 0.587, 0.114));
                        bool cyan = nc.g > 0.64 && nc.b > 0.70 && (nc.b - nc.r) > 0.17;
                        bool pink = nc.r > 0.70 && nc.b > 0.43 && (nc.r - nc.g) > 0.21;
                        if ((cyan || pink) && lum > 0.45) {
                            glowAcc += nc;
                            count += 1.0;
                        }
                    }
                }
                if (count > 0.0) {
                    float strength = min(0.32, count * 0.065);
                    col = clamp(col + (glowAcc / count) * strength, 0.0, 1.0);
                }
            }

            if (enableScanlines == 1 && mod(floor(fragCoord.y), 2.0) >= 1.0) {
                col *= 0.80;
            }

            return half4(half3(col), 1.0);
        }
    """
}
