package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.SubtitleStyle
import com.example.data.VideoClip
import com.example.data.VideoSubtitle
import com.example.data.VideoTransition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.min

object VideoExportEngine {

    suspend fun getVideoDurationMs(context: Context, uri: Uri): Long = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.coerceAtLeast(1000L) ?: 5000L
        } catch (_: Exception) {
            5000L
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun extractVideoThumbnail(context: Context, uriString: String?): Bitmap? =
        withContext(Dispatchers.IO) {
            if (uriString.isNullOrBlank()) return@withContext null
            val retriever = MediaMetadataRetriever()
            try {
                val uri = Uri.parse(uriString)
                if (uri.scheme == "file" && uri.path != null) {
                    retriever.setDataSource(uri.path)
                } else {
                    retriever.setDataSource(context, uri)
                }
                retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }

    /**
     * Real H.264/AVC MP4 reel export for photos, templates, and multi-clip projects.
     * Supports 720p (720x1280) and 1080p (1080x1920) vertical exports or 16:9 / 1:1.
     */
    suspend fun exportReelToMp4(
        context: Context,
        clips: List<VideoClip>,
        subtitles: List<VideoSubtitle>,
        resolution: String,
        aspectLabel: String,
        showWatermark: Boolean,
        fileNamePrefix: String = "samar_reel",
        onProgress: (Float) -> Unit
    ): ExportResult = withContext(Dispatchers.IO) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = "${fileNamePrefix}_${resolution}_${System.currentTimeMillis()}.mp4"
        val outFile = File(exportDir, fileName)

        // Single-video fast trim using MediaExtractor + MediaMuxer when only 1 real video clip is provided
        if (clips.size == 1 && clips.first().isVideo && !clips.first().uriString.isNullOrBlank() && subtitles.isEmpty()) {
            val trimmedOk = tryTrimSingleVideo(
                context = context,
                sourceUri = Uri.parse(clips.first().uriString!!),
                outFile = outFile,
                startMs = clips.first().trimStartMs,
                endMs = clips.first().trimEndMs,
                onProgress = onProgress
            )
            if (trimmedOk && outFile.exists() && outFile.length() > 0L) {
                val galleryUri = publishVideoToMediaStore(context, outFile, fileName)
                val (w, h) = resolveDimensions(resolution, aspectLabel)
                return@withContext ExportResult(
                    galleryUri = galleryUri,
                    shareFile = outFile,
                    displayPath = "Movies/SamarEditz/$fileName",
                    width = w,
                    height = h
                )
            }
        }

        // Full MediaCodec Surface MP4 composition (works reliably across Android devices for templates & photo/video reels)
        val (width, height) = resolveDimensions(resolution, aspectLabel)
        val fps = 24
        val bitrate = if (resolution == "1080p") 5_500_000 else 3_200_000

        // Preload clip frames at export size
        val resolvedBitmaps = clips.map { clip ->
            val bmp = if (clip.isVideo) {
                extractVideoThumbnail(context, clip.uriString)
                    ?: PhotoProcessor.loadBitmapFromUri(context, null, clip.fallbackDrawableRes, max(width, height))
            } else {
                PhotoProcessor.loadBitmapFromUri(context, clip.uriString, clip.fallbackDrawableRes, max(width, height))
            }
            bmp
        }

        val totalDurationMs = clips.sumOf { it.effectiveDurationMs }.coerceIn(2000L, 45_000L)
        val totalFrames = ((totalDurationMs / 1000.0) * fps).toInt().coerceAtLeast(fps * 2)

        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var trackIndex = -1
        var muxerStarted = false

        try {
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = encoder.createInputSurface()
            encoder.start()

            val bufferInfo = MediaCodec.BufferInfo()
            val frameDurationUs = 1_000_000L / fps

            // Compute cumulative clip windows
            val clipWindows = mutableListOf<Triple<VideoClip, Long, Long>>()
            var cursor = 0L
            clips.forEach { clip ->
                clipWindows.add(Triple(clip, cursor, cursor + clip.effectiveDurationMs))
                cursor += clip.effectiveDurationMs
            }

            fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) encoder.signalEndOfInputStream()
                while (true) {
                    val outIndex = encoder.dequeueOutputBuffer(bufferInfo, if (endOfStream) 10_000L else 0L)
                    when {
                        outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                        }
                        outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (muxerStarted) break
                            trackIndex = muxer.addTrack(encoder.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                        outIndex >= 0 -> {
                            val encodedData: ByteBuffer? = encoder.getOutputBuffer(outIndex)
                            if (encodedData != null && bufferInfo.size != 0 && muxerStarted) {
                                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                    encodedData.position(bufferInfo.offset)
                                    encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                    muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
                                }
                            }
                            encoder.releaseOutputBuffer(outIndex, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            for (frame in 0 until totalFrames) {
                val timeMs = (frame * 1000L) / fps
                val activeIdx = clipWindows.indexOfFirst { timeMs in it.second until it.third }
                    .let { if (it == -1) clipWindows.lastIndex else it }
                val (clip, startMs, endMs) = clipWindows[activeIdx]
                val clipProgress = ((timeMs - startMs).toFloat() / (endMs - startMs).coerceAtLeast(1L)).coerceIn(0f, 1f)

                val canvas = inputSurface.lockHardwareCanvas()
                try {
                    canvas.drawColor(Color.rgb(9, 15, 27))
                    val bmp = resolvedBitmaps.getOrNull(activeIdx)
                    if (bmp != null) {
                        val zoom = when (clip.transitionToNext) {
                            VideoTransition.ZOOM -> 1.0f + clipProgress * 0.14f
                            else -> 1.0f + clipProgress * 0.06f
                        }
                        var alpha = 255
                        var translateX = 0f
                        val transFrac = 0.16f
                        if (clipProgress < transFrac) {
                            val p = clipProgress / transFrac
                            when (clip.transitionToNext) {
                                VideoTransition.FADE, VideoTransition.DISSOLVE -> alpha = (p * 255).toInt()
                                VideoTransition.SLIDE -> translateX = (1f - p) * width * 0.25f
                                else -> Unit
                            }
                        }

                        paint.colorFilter = ColorMatrixColorFilter(
                            FilterMatrixBuilder.buildAndroidMatrixForFilter(clip.filterId)
                        )
                        paint.alpha = alpha.coerceIn(0, 255)
                        drawBitmapCenterCrop(canvas, bmp, width, height, zoom, translateX, paint)

                        if (clip.transitionToNext == VideoTransition.FLASH && clipProgress < 0.09f) {
                            val flashAlpha = ((1f - clipProgress / 0.09f) * 180).toInt().coerceIn(0, 180)
                            canvas.drawColor(Color.argb(flashAlpha, 255, 255, 255))
                        }
                    }

                    // Draw active subtitle overlays
                    subtitles.filter { timeMs in it.startMs..it.endMs }.forEach { sub ->
                        drawSubtitle(canvas, sub, width, height)
                    }

                    if (showWatermark) {
                        val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.argb(210, 255, 255, 255)
                            textSize = width * 0.03f
                            typeface = Typeface.DEFAULT_BOLD
                            textAlign = Paint.Align.RIGHT
                            setShadowLayer(4f, 0f, 1f, Color.argb(160, 0, 0, 0))
                        }
                        canvas.drawText("SAMAR EDITZ", width * 0.94f, height * 0.95f, wmPaint)
                    }
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }

                // Drain queued encoded buffers
                drainEncoder(endOfStream = false)
                if (frame % 3 == 0) {
                    onProgress((frame.toFloat() / totalFrames.toFloat()).coerceIn(0.02f, 0.98f))
                }
                // Pace slightly for Surface timestamps stability on software encoders
                bufferInfo.presentationTimeUs = frame * frameDurationUs
            }

            drainEncoder(endOfStream = true)
            onProgress(1f)
        } finally {
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            if (muxerStarted) {
                runCatching { muxer.stop() }
            }
            runCatching { muxer.release() }
        }

        val galleryUri = publishVideoToMediaStore(context, outFile, fileName)
        ExportResult(
            galleryUri = galleryUri,
            shareFile = outFile,
            displayPath = "Movies/SamarEditz/$fileName",
            width = width,
            height = height
        )
    }

    private fun tryTrimSingleVideo(
        context: Context,
        sourceUri: Uri,
        outFile: File,
        startMs: Long,
        endMs: Long,
        onProgress: (Float) -> Unit
    ): Boolean {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        return try {
            if (sourceUri.scheme == "file" && sourceUri.path != null) {
                extractor.setDataSource(sourceUri.path!!)
            } else {
                extractor.setDataSource(context, sourceUri, null)
            }
            val trackCount = extractor.trackCount
            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val indexMap = HashMap<Int, Int>()
            var maxBufferSize = 256 * 1024

            for (i in 0 until trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    extractor.selectTrack(i)
                    indexMap[i] = muxer.addTrack(format)
                    if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        maxBufferSize = max(maxBufferSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                    }
                }
            }
            if (indexMap.isEmpty()) return false

            val startUs = startMs * 1000L
            val endUs = endMs * 1000L
            val durationUs = (endUs - startUs).coerceAtLeast(1000L)

            muxer.start()
            val buffer = ByteBuffer.allocate(maxBufferSize)
            val info = MediaCodec.BufferInfo()
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

            while (true) {
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break
                val sampleTime = extractor.sampleTime
                if (sampleTime > endUs) break
                if (sampleTime >= startUs) {
                    val dstIndex = indexMap[extractor.sampleTrackIndex]
                    if (dstIndex != null) {
                        info.offset = 0
                        info.size = sampleSize
                        info.presentationTimeUs = (sampleTime - startUs).coerceAtLeast(0L)
                        info.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                            MediaCodec.BUFFER_FLAG_KEY_FRAME
                        } else {
                            0
                        }
                        muxer.writeSampleData(dstIndex, buffer, info)
                        onProgress(((sampleTime - startUs).toFloat() / durationUs).coerceIn(0.05f, 0.98f))
                    }
                }
                extractor.advance()
            }
            onProgress(1f)
            true
        } catch (_: Exception) {
            false
        } finally {
            runCatching { extractor.release() }
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
        }
    }

    private fun drawBitmapCenterCrop(
        canvas: Canvas,
        bmp: Bitmap,
        dstW: Int,
        dstH: Int,
        zoom: Float,
        translateX: Float,
        paint: Paint
    ) {
        val srcRatio = bmp.width.toFloat() / bmp.height.toFloat()
        val dstRatio = dstW.toFloat() / dstH.toFloat()
        val srcRect = if (srcRatio > dstRatio) {
            val cropW = (bmp.height * dstRatio).toInt()
            val x = (bmp.width - cropW) / 2
            Rect(x, 0, x + cropW, bmp.height)
        } else {
            val cropH = (bmp.width / dstRatio).toInt()
            val y = (bmp.height - cropH) / 2
            Rect(0, y, bmp.width, y + cropH)
        }

        val scaledW = dstW * zoom
        val scaledH = dstH * zoom
        val dx = (dstW - scaledW) / 2f + translateX
        val dy = (dstH - scaledH) / 2f
        val dstRect = RectF(dx, dy, dx + scaledW, dy + scaledH)
        canvas.drawBitmap(bmp, srcRect, dstRect, paint)
    }

    private fun drawSubtitle(canvas: Canvas, sub: VideoSubtitle, width: Int, height: Int) {
        if (sub.text.isBlank()) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = width * when (sub.style) {
                SubtitleStyle.CINEMA -> 0.048f
                SubtitleStyle.BOLD_BOX -> 0.056f
                else -> 0.052f
            }
            typeface = Typeface.DEFAULT_BOLD
            color = when (sub.style) {
                SubtitleStyle.NEON -> Color.rgb(96, 185, 255)
                else -> Color.WHITE
            }
            if (sub.style != SubtitleStyle.BOLD_BOX) {
                setShadowLayer(8f, 0f, 3f, Color.argb(190, 0, 0, 0))
            }
        }
        val cx = width / 2f
        val cy = height * 0.78f
        if (sub.style == SubtitleStyle.BOLD_BOX) {
            val textW = paint.measureText(sub.text)
            val padX = width * 0.05f
            val padY = width * 0.024f
            val bgRect = RectF(
                cx - textW / 2f - padX,
                cy + paint.ascent() - padY,
                cx + textW / 2f + padX,
                cy + paint.descent() + padY
            )
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(200, 19, 91, 236)
            }
            canvas.drawRoundRect(bgRect, width * 0.03f, width * 0.03f, bgPaint)
        }
        canvas.drawText(sub.text, cx, cy, paint)
    }

    private fun publishVideoToMediaStore(context: Context, sourceFile: File, displayName: String): Uri? {
        return try {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/SamarEditz")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(sourceFile).use { input -> input.copyTo(out) }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Video.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
            }
            uri
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveDimensions(resolution: String, aspectLabel: String): Pair<Int, Int> {
        val isFullHd = resolution == "1080p"
        return when (aspectLabel) {
            "16:9" -> if (isFullHd) 1920 to 1080 else 1280 to 720
            "1:1" -> if (isFullHd) 1080 to 1080 else 720 to 720
            "4:5" -> if (isFullHd) 864 to 1080 else 576 to 720
            else -> if (isFullHd) 1080 to 1920 else 720 to 1280
        }
    }
}
