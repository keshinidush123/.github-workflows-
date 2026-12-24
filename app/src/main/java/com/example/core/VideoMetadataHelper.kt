package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.LruCache
import com.example.model.VideoMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt

object VideoMetadataHelper {

    private val thumbCache = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun clearThumbnailCache() {
        thumbCache.evictAll()
    }

    fun isHevcEncoderAvailable(): Boolean {
        return try {
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            list.codecInfos.any { info ->
                info.isEncoder && info.supportedTypes.any { it.equals("video/hevc", ignoreCase = true) }
            }
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun extractMetadata(context: Context, uri: Uri): Result<VideoMetadata> =
        withContext(Dispatchers.IO) {
            runCatching {
                val (displayName, reportedSize) = queryDisplayNameAndSize(context, uri)
                val mimeType = context.contentResolver.getType(uri)
                    ?: if (displayName.lowercase().endsWith(".mkv")) "video/x-matroska" else "video/mp4"

                val retriever = MediaMetadataRetriever()
                var width = 0
                var height = 0
                var durationMs = 0L
                var rotation = 0
                var hasAudio = false
                var bitrate = 0
                var frameCount = 0

                try {
                    if (uri.scheme == "file" && uri.path != null) {
                        retriever.setDataSource(uri.path)
                    } else {
                        retriever.setDataSource(context, uri)
                    }

                    durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 0L
                    width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                        ?.toIntOrNull() ?: 0
                    height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                        ?.toIntOrNull() ?: 0
                    rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                        ?.toIntOrNull() ?: 0
                    hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)
                        ?.equals("yes", ignoreCase = true) == true
                    bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                        ?.toIntOrNull() ?: 0
                    frameCount = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)
                        ?.toIntOrNull() ?: 0
                } finally {
                    runCatching { retriever.release() }
                }

                var fps = 0
                val extractor = MediaExtractor()
                try {
                    if (uri.scheme == "file" && uri.path != null) {
                        extractor.setDataSource(uri.path!!)
                    } else {
                        extractor.setDataSource(context, uri, null)
                    }
                    for (i in 0 until extractor.trackCount) {
                        val format = extractor.getTrackFormat(i)
                        val trackMime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                        if (trackMime.startsWith("video/")) {
                            if (width <= 0 && format.containsKey(MediaFormat.KEY_WIDTH)) {
                                width = format.getInteger(MediaFormat.KEY_WIDTH)
                            }
                            if (height <= 0 && format.containsKey(MediaFormat.KEY_HEIGHT)) {
                                height = format.getInteger(MediaFormat.KEY_HEIGHT)
                            }
                            if (fps <= 0 && format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                                fps = format.getInteger(MediaFormat.KEY_FRAME_RATE)
                            }
                        } else if (trackMime.startsWith("audio/")) {
                            hasAudio = true
                        }
                    }
                } catch (_: Throwable) {
                    // Fallback values from MediaMetadataRetriever already captured
                } finally {
                    runCatching { extractor.release() }
                }

                if (fps <= 0 && frameCount > 0 && durationMs > 0) {
                    fps = (frameCount / (durationMs / 1000.0)).roundToInt().coerceIn(1, 120)
                }
                if (fps <= 0) fps = 30

                val finalSize = if (reportedSize > 0L) {
                    reportedSize
                } else if (uri.scheme == "file" && uri.path != null) {
                    File(uri.path!!).length()
                } else {
                    runCatching {
                        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
                    }.getOrDefault(0L)
                }

                require(width > 0 && height > 0) { "Could not read video dimensions from this file." }
                require(durationMs > 0L) { "Could not read video duration from this file." }

                VideoMetadata(
                    uriString = uri.toString(),
                    displayName = displayName,
                    durationMs = durationMs,
                    width = width,
                    height = height,
                    fps = fps,
                    hasAudio = hasAudio,
                    mimeType = mimeType,
                    sizeBytes = finalSize,
                    rotation = rotation,
                    sourceBitrateBps = bitrate,
                )
            }
        }

    fun detectCodecLabel(path: String): String {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(path)
            var label = "H.264"
            for (i in 0 until extractor.trackCount) {
                val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.equals("video/hevc", ignoreCase = true)) {
                    label = "HEVC"
                    break
                } else if (mime.equals("video/avc", ignoreCase = true)) {
                    label = "H.264"
                    break
                } else if (mime.startsWith("video/")) {
                    label = mime.removePrefix("video/").uppercase()
                }
            }
            label
        } catch (_: Throwable) {
            "H.264"
        } finally {
            runCatching { extractor.release() }
        }
    }

    suspend fun loadThumbnail(
        context: Context,
        uri: Uri,
        timeUs: Long = 500_000L,
        maxDimension: Int = 640,
        useCache: Boolean = true,
    ): Bitmap? =
        withContext(Dispatchers.IO) {
            val cacheKey = "${uri}#${timeUs / 100_000L}#${maxDimension}"
            if (useCache) {
                thumbCache.get(cacheKey)?.takeIf { !it.isRecycled }?.let { return@withContext it }
            }
            val retriever = MediaMetadataRetriever()
            try {
                if (uri.scheme == "file" && uri.path != null) {
                    retriever.setDataSource(uri.path)
                } else {
                    retriever.setDataSource(context, uri)
                }
                val raw = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.getFrameAtTime(0L)
                    ?: return@withContext null

                val maxSide = maxOf(raw.width, raw.height)
                val finalBmp = if (maxSide > maxDimension && maxSide > 0) {
                    val scale = min(1f, maxDimension.toFloat() / maxSide.toFloat())
                    val dstW = (raw.width * scale).toInt().coerceAtLeast(32)
                    val dstH = (raw.height * scale).toInt().coerceAtLeast(32)
                    val scaled = Bitmap.createScaledBitmap(raw, dstW, dstH, true)
                    if (scaled !== raw) raw.recycle()
                    scaled
                } else {
                    raw
                }
                if (useCache && !finalBmp.isRecycled) {
                    thumbCache.put(cacheKey, finalBmp)
                }
                finalBmp
            } catch (_: Throwable) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }

    private fun queryDisplayNameAndSize(context: Context, uri: Uri): Pair<String, Long> {
        if (uri.scheme == "file" && uri.path != null) {
            val file = File(uri.path!!)
            return file.name to file.length()
        }
        var name = "video.mp4"
        var size = -1L
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        name = cursor.getString(nameIdx)
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        size = cursor.getLong(sizeIdx)
                    }
                }
            }
        }
        return name to size
    }
}
