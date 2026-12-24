package com.example.core

import com.example.model.CompressionMode
import com.example.model.CompressionPlan
import com.example.model.EncodingSpeed
import com.example.model.QualityPreset
import com.example.model.VideoMetadata
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object VideoMath {

    private const val CONTAINER_SAFETY_FACTOR = 0.95
    const val MIN_VIDEO_KBPS = 40

    fun computeEvenScaledDimensions(
        sourceWidth: Int,
        sourceHeight: Int,
        maxShortSide: Int?,
    ): Pair<Int, Int> {
        val safeW = max(sourceWidth, 2)
        val safeH = max(sourceHeight, 2)
        val sourceShort = min(safeW, safeH)

        if (maxShortSide == null || sourceShort <= maxShortSide) {
            return makeEven(safeW) to makeEven(safeH)
        }

        val scale = maxShortSide.toDouble() / sourceShort.toDouble()
        val outW = makeEven((safeW * scale).toInt())
        val outH = makeEven((safeH * scale).toInt())
        return outW to outH
    }

    fun makeEven(value: Int): Int {
        val even = (value / 2) * 2
        return max(even, 2)
    }

    fun chooseAudioKbps(totalBudgetKbps: Double, hasAudio: Boolean): Int {
        if (!hasAudio) return 0
        return when {
            totalBudgetKbps < 250.0 -> 48
            totalBudgetKbps < 500.0 -> 64
            totalBudgetKbps < 1000.0 -> 96
            else -> 128
        }
    }

    fun chooseAutoMaxShortSide(videoKbps: Int): Int? = when {
        videoKbps < 75 -> 140
        videoKbps < 120 -> 240
        videoKbps < 250 -> 360
        videoKbps < 500 -> 480
        videoKbps < 900 -> 720
        videoKbps < 2000 -> 1080
        else -> null
    }

    fun chooseAutoFpsCap(videoKbps: Int, sourceFps: Int): Int {
        val cap = when {
            videoKbps < 150 -> 15
            videoKbps < 300 -> 24
            else -> 30
        }
        val validSource = if (sourceFps > 0) sourceFps else 30
        return min(cap, validSource)
    }

    fun calculateMinimumPracticalMb(durationSeconds: Double, hasAudio: Boolean): Double {
        if (durationSeconds <= 0.0) return 1.0
        val minAudio = if (hasAudio) 48.0 else 0.0
        val minTotalKbps = MIN_VIDEO_KBPS + minAudio + 4.0
        val bytes = (minTotalKbps * 1000.0 * durationSeconds) / (8.0 * CONTAINER_SAFETY_FACTOR)
        val mb = bytes / (1024.0 * 1024.0)
        return max(0.5, ceil(mb * 10.0) / 10.0)
    }

    fun buildTargetSizePlan(
        metadata: VideoMetadata,
        targetMb: Double,
        speed: EncodingSpeed = EncodingSpeed.MEDIUM,
        bitrateMultiplier: Double = 1.0,
    ): CompressionPlan {
        val durationSec = max(metadata.durationMs / 1000.0, 0.5)
        val totalKbpsDouble =
            (targetMb * 1024.0 * 1024.0 * 8.0 * CONTAINER_SAFETY_FACTOR) / durationSec / 1000.0
        val audioKbps = chooseAudioKbps(totalKbpsDouble, metadata.hasAudio)
        val rawVideoKbps = (totalKbpsDouble - audioKbps) * bitrateMultiplier * speed.bitrateScale
        val videoKbps = floor(rawVideoKbps).toInt()

        if (videoKbps < MIN_VIDEO_KBPS) {
            val minSuggested = calculateMinimumPracticalMb(durationSec, metadata.hasAudio)
            return CompressionPlan(
                mode = CompressionMode.TARGET_SIZE,
                targetMb = targetMb,
                totalKbps = totalKbpsDouble.roundToInt(),
                videoKbps = max(videoKbps, 0),
                audioKbps = audioKbps,
                outputWidth = makeEven(metadata.effectiveWidth),
                outputHeight = makeEven(metadata.effectiveHeight),
                targetShortSide = 240,
                targetFps = min(15, metadata.fps.coerceAtLeast(1)),
                useHevc = false,
                isValid = false,
                errorMessage =
                    "Video bitrate would drop below $MIN_VIDEO_KBPS kbps (${videoKbps.coerceAtLeast(0)} kbps). " +
                        "Minimum practical size for this video is about ${"%.1f".format(minSuggested)} MB.",
                minSuggestedMb = minSuggested,
                codecLabel = "H.264",
                summaryLabel = "Target too small — raise to ${"%.1f".format(minSuggested)} MB+",
            )
        }

        val maxShort = chooseAutoMaxShortSide(videoKbps)
        val (outW, outH) = computeEvenScaledDimensions(
            metadata.effectiveWidth,
            metadata.effectiveHeight,
            maxShort,
        )
        val targetFps = chooseAutoFpsCap(videoKbps, metadata.fps)
        val scaleTag = maxShort?.let { "${it}p max" } ?: "Source"

        return CompressionPlan(
            mode = CompressionMode.TARGET_SIZE,
            targetMb = targetMb,
            totalKbps = totalKbpsDouble.roundToInt(),
            videoKbps = videoKbps,
            audioKbps = audioKbps,
            outputWidth = outW,
            outputHeight = outH,
            targetShortSide = maxShort,
            targetFps = targetFps,
            useHevc = false,
            isValid = true,
            codecLabel = "H.264",
            summaryLabel = "${outW}×${outH} · $targetFps fps · $videoKbps kbps ($scaleTag)",
        )
    }

    fun buildOriginalLookPlan(
        metadata: VideoMetadata,
        hevcSupported: Boolean,
    ): CompressionPlan {
        val durationSec = max(metadata.durationMs / 1000.0, 0.5)
        val inferredSourceVideoKbps = if (metadata.sourceBitrateBps > 0) {
            (metadata.sourceBitrateBps / 1000.0).roundToInt()
        } else {
            val fileKbps = ((metadata.sizeBytes * 8.0) / durationSec / 1000.0).roundToInt()
            max(fileKbps - (if (metadata.hasAudio) 128 else 0), 300)
        }

        // Target ~38% of original video bitrate for HEVC (or ~48% for H.264 fallback) to stay visually identical
        val ratio = if (hevcSupported) 0.38 else 0.48
        val pixels = metadata.effectiveWidth.toLong() * metadata.effectiveHeight.toLong()
        val floorKbps = when {
            pixels >= 1920L * 1080L -> 1200
            pixels >= 1280L * 720L -> 700
            pixels >= 854L * 480L -> 400
            else -> 220
        }
        val capKbps = when {
            pixels >= 1920L * 1080L -> 3500
            pixels >= 1280L * 720L -> 1800
            pixels >= 854L * 480L -> 950
            else -> 500
        }
        val targetVideoKbps = (inferredSourceVideoKbps * ratio)
            .roundToInt()
            .coerceIn(floorKbps, capKbps)
        val audioKbps = if (metadata.hasAudio) 96 else 0
        val estimatedMb =
            ((targetVideoKbps + audioKbps) * 1000.0 * durationSec) / (8.0 * CONTAINER_SAFETY_FACTOR) / (1024.0 * 1024.0)
        val (outW, outH) = makeEven(metadata.effectiveWidth) to makeEven(metadata.effectiveHeight)
        val codec = if (hevcSupported) "HEVC" else "H.264"

        return CompressionPlan(
            mode = CompressionMode.ORIGINAL_SMALL,
            targetMb = estimatedMb,
            totalKbps = targetVideoKbps + audioKbps,
            videoKbps = targetVideoKbps,
            audioKbps = audioKbps,
            outputWidth = outW,
            outputHeight = outH,
            targetShortSide = null,
            targetFps = metadata.fps.coerceAtLeast(15),
            useHevc = hevcSupported,
            isValid = true,
            codecLabel = codec,
            summaryLabel = "${outW}×${outH} · ${metadata.fps.coerceAtLeast(15)} fps · $codec · ~$targetVideoKbps kbps",
        )
    }

    fun buildQualityPresetPlan(
        metadata: VideoMetadata,
        preset: QualityPreset,
    ): CompressionPlan {
        val (outW, outH) = computeEvenScaledDimensions(
            metadata.effectiveWidth,
            metadata.effectiveHeight,
            preset.maxShortSide,
        )
        val targetFps = min(preset.defaultFps, metadata.fps.coerceAtLeast(15))
        val videoKbps = preset.recordVideoKbps
        val audioKbps = if (metadata.hasAudio) preset.compressAudioKbps else 0
        val durationSec = max(metadata.durationMs / 1000.0, 0.5)
        val estMb =
            ((videoKbps + audioKbps) * 1000.0 * durationSec) / (8.0 * CONTAINER_SAFETY_FACTOR) / (1024.0 * 1024.0)

        return CompressionPlan(
            mode = CompressionMode.QUALITY_PRESET,
            targetMb = estMb,
            totalKbps = videoKbps + audioKbps,
            videoKbps = videoKbps,
            audioKbps = audioKbps,
            outputWidth = outW,
            outputHeight = outH,
            targetShortSide = preset.maxShortSide,
            targetFps = targetFps,
            useHevc = false,
            isValid = true,
            codecLabel = "H.264",
            summaryLabel = "${outW}×${outH} · $targetFps fps · H.264 · ~$videoKbps kbps",
        )
    }

    fun formatDuration(durationMs: Long): String {
        val totalSec = max(0L, durationMs / 1000L)
        val hours = totalSec / 3600L
        val minutes = (totalSec % 3600L) / 60L
        val seconds = totalSec % 60L
        return if (hours > 0) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%02d:%02d".format(minutes, seconds)
        }
    }

    fun formatSizeMb(bytes: Long): String {
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return if (mb >= 100.0) {
            "%.0f MB".format(mb)
        } else if (mb >= 10.0) {
            "%.1f MB".format(mb)
        } else {
            "%.2f MB".format(mb)
        }
    }

    fun savedPercentage(beforeBytes: Long, afterBytes: Long): Int {
        if (beforeBytes <= 0L) return 0
        val ratio = 1.0 - (afterBytes.toDouble() / beforeBytes.toDouble())
        return (ratio * 100.0).roundToInt()
    }

    fun sanitizeUnicodeFileName(raw: String, ensureMp4: Boolean = true): String {
        // Keep spaces and Unicode (e.g. Gujarati) while stripping filesystem-reserved characters.
        val cleaned = raw
            .replace(Regex("[/\\\\:*?\"<>|\\x00-\\x1F]"), "_")
            .trim()
            .trimEnd('.')
        val base = if (cleaned.isEmpty()) "clip_compressed" else cleaned
        return if (ensureMp4 && !base.lowercase().endsWith(".mp4")) {
            "$base.mp4"
        } else {
            base
        }
    }

    fun defaultCompressedFileName(inputName: String): String {
        val withoutExt = inputName.substringBeforeLast('.', missingDelimiterValue = inputName)
        return sanitizeUnicodeFileName("${withoutExt}_compressed.mp4", ensureMp4 = true)
    }
}
