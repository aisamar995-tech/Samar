package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.DrawableRes
import com.example.data.PhotoAdjustments
import com.example.data.StickerOverlay
import com.example.data.TextOverlay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.min

data class ExportResult(
    val galleryUri: Uri?,
    val shareFile: File,
    val displayPath: String,
    val width: Int,
    val height: Int
)

object PhotoProcessor {

    suspend fun copyUriToPrivateMedia(
        context: Context,
        uri: Uri,
        extension: String = "jpg"
    ): String? = withContext(Dispatchers.IO) {
        try {
            val mediaDir = File(context.filesDir, "media").apply { mkdirs() }
            val dest = File(mediaDir, "samar_${UUID.randomUUID()}.$extension")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null
            Uri.fromFile(dest).toString()
        } catch (_: Exception) {
            null
        }
    }

    suspend fun loadBitmapFromUri(
        context: Context,
        uriString: String?,
        @DrawableRes fallbackResId: Int? = null,
        maxDimension: Int = 1600
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            if (!uriString.isNullOrBlank()) {
                val uri = Uri.parse(uriString)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                openStreamForUri(context, uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val decoded = openStreamForUri(context, uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
                if (decoded != null) {
                    return@withContext applyExifOrientation(context, uri, decoded)
                }
            }
            if (fallbackResId != null) {
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val bmp = BitmapFactory.decodeResource(context.resources, fallbackResId, opts)
                if (bmp != null) {
                    return@withContext scaleDown(bmp, maxDimension)
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    fun renderEditedBitmap(
        source: Bitmap,
        adjustments: PhotoAdjustments,
        textOverlays: List<TextOverlay> = emptyList(),
        stickers: List<StickerOverlay> = emptyList(),
        showWatermark: Boolean = false
    ): Bitmap {
        // 1. Rotate & flip
        val transform = Matrix().apply {
            if (adjustments.rotationDegrees != 0) {
                postRotate(adjustments.rotationDegrees.toFloat())
            }
            val sx = if (adjustments.flipHorizontal) -1f else 1f
            val sy = if (adjustments.flipVertical) -1f else 1f
            if (sx != 1f || sy != 1f) {
                postScale(sx, sy)
            }
        }
        val oriented = if (!transform.isIdentity) {
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, transform, true)
        } else {
            source
        }

        // 2. Crop to selected aspect ratio
        val cropped = adjustments.cropAspect.ratio?.let { targetRatio ->
            cropCenterToRatio(oriented, targetRatio)
        } ?: oriented

        // 3. Apply ColorMatrix (filter + brightness + contrast + saturation)
        val colored = Bitmap.createBitmap(cropped.width, cropped.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(colored)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(FilterMatrixBuilder.buildAndroidMatrix(adjustments))
        }
        canvas.drawBitmap(cropped, 0f, 0f, paint)

        // 4. Optional sharpening pass
        val finalBase = if (adjustments.sharpness > 0.08f) {
            applyFastSharpen(colored, adjustments.sharpness)
        } else {
            colored
        }

        // 5. Render text & sticker overlays directly onto final canvas
        val out = finalBase.copy(Bitmap.Config.ARGB_8888, true)
        val outCanvas = Canvas(out)
        val baseScale = min(out.width, out.height) / 400f

        stickers.forEach { sticker ->
            val spPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = (36f * sticker.scale * baseScale).coerceAtLeast(18f)
                textAlign = Paint.Align.CENTER
            }
            val cx = out.width * sticker.xFrac
            val cy = out.height * sticker.yFrac - (spPaint.descent() + spPaint.ascent()) / 2f
            outCanvas.drawText(sticker.emoji, cx, cy, spPaint)
        }

        textOverlays.forEach { overlay ->
            if (overlay.text.isBlank()) return@forEach
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = overlay.colorArgb.toInt()
                textSize = (overlay.fontSizeSp * baseScale).coerceAtLeast(16f)
                textAlign = Paint.Align.CENTER
                typeface = if (overlay.isBold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                if (!overlay.hasBackground) {
                    setShadowLayer(6f * baseScale, 0f, 2f * baseScale, Color.argb(170, 0, 0, 0))
                }
            }
            val cx = out.width * overlay.xFrac
            val cy = out.height * overlay.yFrac
            val lines = overlay.text.split("\n")
            val lineHeight = textPaint.fontSpacing
            val startY = cy - ((lines.size - 1) * lineHeight) / 2f

            if (overlay.hasBackground) {
                val maxWidth = lines.maxOfOrNull { textPaint.measureText(it) } ?: 0f
                val padH = 16f * baseScale
                val padV = 10f * baseScale
                val rect = RectF(
                    cx - maxWidth / 2f - padH,
                    startY + textPaint.ascent() - padV,
                    cx + maxWidth / 2f + padH,
                    startY + (lines.size - 1) * lineHeight + textPaint.descent() + padV
                )
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(175, 10, 22, 48)
                }
                outCanvas.drawRoundRect(rect, 12f * baseScale, 12f * baseScale, bgPaint)
            }

            lines.forEachIndexed { idx, line ->
                outCanvas.drawText(line, cx, startY + idx * lineHeight, textPaint)
            }
        }

        if (showWatermark) {
            val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(200, 255, 255, 255)
                textSize = (12f * baseScale).coerceAtLeast(14f)
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.RIGHT
                setShadowLayer(4f, 0f, 1f, Color.argb(160, 0, 0, 0))
            }
            outCanvas.drawText(
                "SAMAR EDITZ",
                out.width - 18f * baseScale,
                out.height - 16f * baseScale,
                wmPaint
            )
        }

        return out
    }

    suspend fun saveBitmapToGalleryAndCache(
        context: Context,
        bitmap: Bitmap,
        fileNamePrefix: String = "samar_edit"
    ): ExportResult = withContext(Dispatchers.IO) {
        val timestamp = System.currentTimeMillis()
        val fileName = "${fileNamePrefix}_$timestamp.jpg"

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val shareFile = File(exportDir, fileName)
        FileOutputStream(shareFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, fos)
        }

        val galleryUri: Uri? = try {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/SamarEditz")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
            }
            uri
        } catch (_: Exception) {
            null
        }

        ExportResult(
            galleryUri = galleryUri,
            shareFile = shareFile,
            displayPath = "Pictures/SamarEditz/$fileName",
            width = bitmap.width,
            height = bitmap.height
        )
    }

    suspend fun saveThumbnailToCache(context: Context, bitmap: Bitmap): String? =
        withContext(Dispatchers.IO) {
            try {
                val thumbsDir = File(context.filesDir, "media").apply { mkdirs() }
                val file = File(thumbsDir, "thumb_${UUID.randomUUID()}.jpg")
                val small = scaleDown(bitmap, 480)
                FileOutputStream(file).use { out ->
                    small.compress(Bitmap.CompressFormat.JPEG, 82, out)
                }
                Uri.fromFile(file).toString()
            } catch (_: Exception) {
                null
            }
        }

    private fun openStreamForUri(context: Context, uri: Uri) =
        if (uri.scheme == "file" && uri.path != null) {
            File(uri.path!!).takeIf(File::exists)?.inputStream()
        } else {
            context.contentResolver.openInputStream(uri)
        }

    private fun applyExifOrientation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        return try {
            val orientation = openStreamForUri(context, uri)?.use {
                ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL

            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
                else -> return bitmap
            }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (_: Exception) {
            bitmap
        }
    }

    private fun cropCenterToRatio(source: Bitmap, targetRatio: Float): Bitmap {
        val w = source.width.toFloat()
        val h = source.height.toFloat()
        val currentRatio = w / h
        return if (currentRatio > targetRatio) {
            val newW = (h * targetRatio).toInt().coerceIn(1, source.width)
            val x = ((source.width - newW) / 2).coerceAtLeast(0)
            Bitmap.createBitmap(source, x, 0, newW, source.height)
        } else {
            val newH = (w / targetRatio).toInt().coerceIn(1, source.height)
            val y = ((source.height - newH) / 2).coerceAtLeast(0)
            Bitmap.createBitmap(source, 0, y, source.width, newH)
        }
    }

    private fun applyFastSharpen(src: Bitmap, amount: Float): Bitmap {
        // Fast unsharp-mask blend via downscaled blur approximation for reliable mobile performance
        val strength = amount.coerceIn(0f, 1f) * 0.55f
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        // Copy border
        System.arraycopy(pixels, 0, out, 0, pixels.size)

        val step = if (w * h > 1_200_000) 1 else 1
        for (y in 1 until h - 1 step step) {
            val rowOffset = y * w
            for (x in 1 until w - 1 step step) {
                val idx = rowOffset + x
                val c = pixels[idx]
                val l = pixels[idx - 1]
                val r = pixels[idx + 1]
                val u = pixels[idx - w]
                val d = pixels[idx + w]

                val cr = (c shr 16) and 0xFF
                val cg = (c shr 8) and 0xFF
                val cb = c and 0xFF

                val avgR = (((l shr 16) and 0xFF) + ((r shr 16) and 0xFF) + ((u shr 16) and 0xFF) + ((d shr 16) and 0xFF)) / 4
                val avgG = (((l shr 8) and 0xFF) + ((r shr 8) and 0xFF) + ((u shr 8) and 0xFF) + ((d shr 8) and 0xFF)) / 4
                val avgB = ((l and 0xFF) + (r and 0xFF) + (u and 0xFF) + (d and 0xFF)) / 4

                val nr = (cr + ((cr - avgR) * strength)).toInt().coerceIn(0, 255)
                val ng = (cg + ((cg - avgG) * strength)).toInt().coerceIn(0, 255)
                val nb = (cb + ((cb - avgB) * strength)).toInt().coerceIn(0, 255)

                out[idx] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        val largest = maxOf(width, height)
        while (largest / inSampleSize > maxDim * 1.5) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun scaleDown(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = maxOf(bitmap.width, bitmap.height)
        if (largest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * ratio).toInt().coerceAtLeast(1),
            (bitmap.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }
}
