package com.example.model

enum class AppTab {
    RECORD,
    EDIT,
    COMPRESS,
    LIBRARY,
}

enum class QualityPreset(
    val id: String,
    val shortLabel: String,
    val descriptor: String,
    val maxShortSide: Int?,
    val defaultFps: Int,
    val crfEquivalent: Int,
    val recordVideoKbps: Int,
    val compressAudioKbps: Int,
) {
    P140("140p", "140p", "Ultra Low", 140, 12, 35, 160, 48),
    P240("240p", "240p", "Smallest", 240, 15, 32, 320, 48),
    P360("360p", "360p", "Very Low", 360, 15, 30, 520, 64),
    P480("480p", "480p", "Low", 480, 15, 30, 900, 64),
    P720("720p", "720p", "Medium", 720, 24, 26, 2200, 96),
    P1080("1080p", "1080p", "High", 1080, 30, 22, 4800, 128),
    ORIGINAL("original", "Original", "Source", null, 30, 20, 8500, 128);

    companion object {
        fun fromId(id: String?): QualityPreset = entries.firstOrNull { it.id == id } ?: P720
    }
}

enum class CompressionMode(val label: String) {
    TARGET_SIZE("Target MB"),
    ORIGINAL_SMALL("Original Look"),
    QUALITY_PRESET("Quality Preset"),
}

enum class EncodingSpeed(val label: String, val bitrateScale: Float, val preferQuality: Boolean) {
    FAST("Fast", 1.0f, false),
    MEDIUM("Medium", 0.96f, false),
    SLOW("Slow", 0.90f, true),
}

enum class ClipKind {
    RECORDED,
    EDITED,
    COMPRESSED,
}

enum class LibraryFilter(val label: String) {
    ALL("All"),
    RECORDED("Recorded"),
    EDITED("Edited"),
    COMPRESSED("Compressed"),
}

enum class RecordStatus {
    IDLE,
    RECORDING,
    PAUSED,
    POST_PROCESSING,
}

data class VideoMetadata(
    val uriString: String,
    val displayName: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val fps: Int,
    val hasAudio: Boolean,
    val mimeType: String,
    val sizeBytes: Long,
    val rotation: Int = 0,
    val sourceBitrateBps: Int = 0,
) {
    val effectiveWidth: Int
        get() = if (rotation == 90 || rotation == 270) height else width

    val effectiveHeight: Int
        get() = if (rotation == 90 || rotation == 270) width else height

    val shortSide: Int
        get() = minOf(effectiveWidth, effectiveHeight).coerceAtLeast(1)
}

data class CompressionPlan(
    val mode: CompressionMode,
    val targetMb: Double?,
    val totalKbps: Int,
    val videoKbps: Int,
    val audioKbps: Int,
    val outputWidth: Int,
    val outputHeight: Int,
    val targetShortSide: Int?,
    val targetFps: Int,
    val useHevc: Boolean,
    val isValid: Boolean,
    val errorMessage: String? = null,
    val minSuggestedMb: Double? = null,
    val codecLabel: String,
    val summaryLabel: String,
)

data class ClipItem(
    val id: String,
    val name: String,
    val absolutePath: String,
    val uriString: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val fps: Int,
    val hasAudio: Boolean,
    val codec: String,
    val createdAtMs: Long,
    val kind: ClipKind,
)

data class LogEntry(
    val id: Long,
    val timeLabel: String,
    val message: String,
    val isError: Boolean = false,
)

data class CompressionResultSummary(
    val outputClip: ClipItem,
    val originalBytes: Long,
    val finalBytes: Long,
    val savedPercent: Int,
    val codecUsed: String,
    val attempts: Int,
)

data class RecorderConfig(
    val qualityPreset: QualityPreset = QualityPreset.P720,
    val fps: Int = 24,
    val recordAudio: Boolean = true,
    val smallFileOriginalLook: Boolean = false,
    val compressAfterRecording: Boolean = false,
    val compressTargetMb: Double = 5.0,
    val keepOriginalAfterCompress: Boolean = false,
)
