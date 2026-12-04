package com.pixl.app.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.pixl.app.data.ExportFormat
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import kotlin.math.max

object Exporter {

    private const val MAX_SAFE_EXPORT_EDGE = 8192

    /**
     * Nearest-neighbor integer upscaling (1x, 2x, 4x, 8x) so pixel edges stay razor-sharp.
     */
    fun upscaleNearestNeighbor(bitmap: Bitmap, upscaleFactor: Int): Bitmap {
        val factor = upscaleFactor.coerceIn(1, 8)
        if (factor == 1) return bitmap

        val maxSide = max(bitmap.width, bitmap.height)
        val safeFactor = if (maxSide * factor > MAX_SAFE_EXPORT_EDGE) {
            max(1, MAX_SAFE_EXPORT_EDGE / maxSide)
        } else {
            factor
        }
        if (safeFactor <= 1) return bitmap

        return Bitmap.createScaledBitmap(
            bitmap,
            bitmap.width * safeFactor,
            bitmap.height * safeFactor,
            false // filter = false strictly enforces nearest-neighbor sampling
        )
    }

    @Suppress("DEPRECATION")
    private fun compressBitmap(bitmap: Bitmap, format: ExportFormat, out: OutputStream) {
        val compressFormat = when (format) {
            ExportFormat.PNG -> Bitmap.CompressFormat.PNG
            ExportFormat.JPEG -> Bitmap.CompressFormat.JPEG
            ExportFormat.WEBP -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSLESS
                } else {
                    Bitmap.CompressFormat.WEBP
                }
            }
        }
        val quality = if (format == ExportFormat.JPEG) 95 else 100
        bitmap.compress(compressFormat, quality, out)
    }

    /**
     * Saves directly into Pictures/Pixl via MediaStore without requiring any storage permission.
     */
    fun saveToGallery(
        context: Context,
        pixelBitmap: Bitmap,
        format: ExportFormat,
        upscale: Int
    ): Result<Uri> = runCatching {
        val upscaled = upscaleNearestNeighbor(pixelBitmap, upscale)
        try {
            val fileName = "Pixl_${System.currentTimeMillis()}.${format.extension}"
            val resolver = context.contentResolver

            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/Pixl"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }

            val itemUri = resolver.insert(collection, values)
                ?: error("Could not create MediaStore entry in Pictures/Pixl.")

            resolver.openOutputStream(itemUri)?.use { stream ->
                compressBitmap(upscaled, format, stream)
            } ?: error("Could not write image stream.")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val completeValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(itemUri, completeValues, null, null)
            }

            itemUri
        } finally {
            if (upscaled !== pixelBitmap) {
                upscaled.recycle()
            }
        }
    }

    /**
     * Writes to app cache and launches the Android Share sheet via FileProvider.
     */
    fun shareImage(
        context: Context,
        pixelBitmap: Bitmap,
        format: ExportFormat,
        upscale: Int
    ): Result<Unit> = runCatching {
        val upscaled = upscaleNearestNeighbor(pixelBitmap, upscale)
        try {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val outFile = File(dir, "Pixl_${System.currentTimeMillis()}.${format.extension}")

            FileOutputStream(outFile).use { stream ->
                compressBitmap(upscaled, format, stream)
            }

            val shareUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = format.mimeType
                putExtra(Intent.EXTRA_STREAM, shareUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(shareIntent, "Share Pixel Art").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } finally {
            if (upscaled !== pixelBitmap) {
                upscaled.recycle()
            }
        }
    }
}
