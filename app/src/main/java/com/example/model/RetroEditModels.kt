package com.example.model

import kotlin.math.abs

enum class NeonFrameStyle(val label: String) {
    NONE("None"),
    CYAN("Cyan Neon"),
    RAINBOW("Rainbow Neon"),
}

enum class SubtitlePosition(val label: String) {
    BOTTOM_LEFT("Bottom Left"),
    BOTTOM_CENTER("Bottom Center"),
}

enum class SlideMotion(val label: String, val modeIndex: Int) {
    NONE("None", 0),
    SLIDE_LEFT("Slide ←", 1),
    SLIDE_RIGHT("Slide →", 2),
    SLIDE_UP("Slide ↑", 3),
    SLIDE_DOWN("Slide ↓", 4),
    ZOOM_IN("Zoom In", 5),
    ZOOM_OUT("Zoom Out", 6),
}

enum class AspectFormat(val label: String, val ratio: Float?) {
    ORIGINAL("Original", null),
    LANDSCAPE_16_9("16:9", 16f / 9f),
    PORTRAIT_9_16("9:16", 9f / 16f),
    SQUARE_1_1("1:1", 1f),
    SOCIAL_4_5("4:5", 4f / 5f),
}

enum class EditorToolTab(val label: String) {
    PRESETS("Presets"),
    TRANSFORM("Transform"),
    MOTION("Slide & Trim"),
    COLOR("Color & FX"),
    TEXT("Text"),
    EXPORT("Export"),
}

enum class RetroPreset(
    val id: String,
    val title: String,
    val subtitle: String,
) {
    CLEAN(
        id = "clean",
        title = "Clean",
        subtitle = "No Retro FX",
    ),
    MASTER_VHS(
        id = "master_vhs",
        title = "Master VHS",
        subtitle = "1990s Doordarshan",
    ),
    VARIANT_A_GHOST(
        id = "variant_a",
        title = "A · Double Ghost",
        subtitle = "Dreamy Echo + Flare",
    ),
    VARIANT_B_CYAN_FRAME(
        id = "variant_b",
        title = "B · Cyan Neon",
        subtitle = "Tilted Window + Halo",
    ),
    VARIANT_C_TWIRL(
        id = "variant_c",
        title = "C · Radial Twirl",
        subtitle = "Swirl + Duotone",
    ),
    VARIANT_D_RAINBOW_FRAME(
        id = "variant_d",
        title = "D · Rainbow Neon",
        subtitle = "Skewed CRT Border",
    ),
    CUSTOM(
        id = "custom",
        title = "Custom",
        subtitle = "Manual FX Mix",
    );

    fun defaultParams(): RetroEditParams = when (this) {
        CLEAN -> RetroEditParams(
            preset = this,
            frameStyle = NeonFrameStyle.NONE,
            frameTiltDegrees = 0f,
            rgbSplit = 0f,
            bloom = 0f,
            softBlur = 0f,
            grain = 0f,
            scanlines = 0f,
            ghostOpacity = 0f,
            ghostSpread = 0f,
            twirlDegrees = 0f,
            saturation = 1f,
            contrast = 1f,
            duotoneTint = 0f,
            warmCornerGlow = 0f,
            rainbowTopFlare = 0f,
            vhs480pSoftness = false,
            subtitleEnabled = false,
            subtitleText = "लोक कल्याण",
            subtitleHighlight = "कल्याण",
            subtitleSubline = "",
            subtitlePosition = SubtitlePosition.BOTTOM_CENTER,
            subtitleStrokeScale = 1.15f,
        )

        MASTER_VHS -> RetroEditParams(
            preset = this,
            frameStyle = NeonFrameStyle.NONE,
            frameTiltDegrees = 0f,
            rgbSplit = 0.55f,
            bloom = 0.52f,
            softBlur = 0.28f,
            grain = 0.45f,
            scanlines = 0.55f,
            ghostOpacity = 0.24f,
            ghostSpread = 0.45f,
            twirlDegrees = 0f,
            saturation = 1.28f,
            contrast = 0.90f,
            duotoneTint = 0.25f,
            warmCornerGlow = 0.22f,
            rainbowTopFlare = 0.60f,
            vhs480pSoftness = true,
            subtitleEnabled = true,
            subtitleText = "लोक कल्याण",
            subtitleHighlight = "कल्याण",
            subtitleSubline = "",
            subtitlePosition = SubtitlePosition.BOTTOM_CENTER,
            subtitleStrokeScale = 1.15f,
        )

        VARIANT_A_GHOST -> RetroEditParams(
            preset = this,
            frameStyle = NeonFrameStyle.NONE,
            frameTiltDegrees = 0f,
            rgbSplit = 0.62f,
            bloom = 0.72f,
            softBlur = 0.42f,
            grain = 0.36f,
            scanlines = 0.40f,
            ghostOpacity = 0.35f,
            ghostSpread = 0.78f,
            twirlDegrees = 0f,
            saturation = 1.32f,
            contrast = 0.86f,
            duotoneTint = 0.28f,
            warmCornerGlow = 0.65f,
            rainbowTopFlare = 0.82f,
            vhs480pSoftness = true,
            subtitleEnabled = true,
            subtitleText = "लोक कल्याण",
            subtitleHighlight = "कल्याण",
            subtitleSubline = "",
            subtitlePosition = SubtitlePosition.BOTTOM_LEFT,
            subtitleStrokeScale = 1.2f,
        )

        VARIANT_B_CYAN_FRAME -> RetroEditParams(
            preset = this,
            frameStyle = NeonFrameStyle.CYAN,
            frameTiltDegrees = -3.2f,
            rgbSplit = 0.22f,
            bloom = 0.38f,
            softBlur = 0.16f,
            grain = 0.25f,
            scanlines = 0.22f,
            ghostOpacity = 0.08f,
            ghostSpread = 0.20f,
            twirlDegrees = 0f,
            saturation = 0.88f,
            contrast = 0.84f,
            duotoneTint = 0.22f,
            warmCornerGlow = 0f,
            rainbowTopFlare = 0.10f,
            vhs480pSoftness = false,
            subtitleEnabled = true,
            subtitleText = "लोक कल्याण",
            subtitleHighlight = "कल्याण",
            subtitleSubline = "दूरदर्शन · 1990",
            subtitlePosition = SubtitlePosition.BOTTOM_CENTER,
            subtitleStrokeScale = 1.15f,
        )

        VARIANT_C_TWIRL -> RetroEditParams(
            preset = this,
            frameStyle = NeonFrameStyle.NONE,
            frameTiltDegrees = 0f,
            rgbSplit = 0.78f,
            bloom = 0.68f,
            softBlur = 0.25f,
            grain = 0.32f,
            scanlines = 0.30f,
            ghostOpacity = 0.30f,
            ghostSpread = 0.85f,
            twirlDegrees = 32f,
            saturation = 1.38f,
            contrast = 0.96f,
            duotoneTint = 0.88f,
            warmCornerGlow = 0.35f,
            rainbowTopFlare = 0.35f,
            vhs480pSoftness = false,
            subtitleEnabled = true,
            subtitleText = "रच तो दिया",
            subtitleHighlight = "दिया",
            subtitleSubline = "",
            subtitlePosition = SubtitlePosition.BOTTOM_LEFT,
            subtitleStrokeScale = 1.2f,
        )

        VARIANT_D_RAINBOW_FRAME -> RetroEditParams(
            preset = this,
            frameStyle = NeonFrameStyle.RAINBOW,
            frameTiltDegrees = 2.8f,
            rgbSplit = 0.28f,
            bloom = 0.44f,
            softBlur = 0.18f,
            grain = 0.30f,
            scanlines = 0.28f,
            ghostOpacity = 0.10f,
            ghostSpread = 0.24f,
            twirlDegrees = 0f,
            saturation = 0.92f,
            contrast = 0.82f,
            duotoneTint = 0.18f,
            warmCornerGlow = 0.15f,
            rainbowTopFlare = 0.25f,
            vhs480pSoftness = false,
            subtitleEnabled = true,
            subtitleText = "लोक कल्याण",
            subtitleHighlight = "कल्याण",
            subtitleSubline = "",
            subtitlePosition = SubtitlePosition.BOTTOM_CENTER,
            subtitleStrokeScale = 1.2f,
        )

        CUSTOM -> MASTER_VHS.defaultParams().copy(preset = CUSTOM)
    }

    companion object {
        val selectablePresets: List<RetroPreset> = listOf(
            CLEAN,
            MASTER_VHS,
            VARIANT_A_GHOST,
            VARIANT_B_CYAN_FRAME,
            VARIANT_C_TWIRL,
            VARIANT_D_RAINBOW_FRAME,
        )
    }
}

data class SlideSample(
    val offsetX: Float,
    val offsetY: Float,
    val scale: Float,
)

data class RetroEditParams(
    val preset: RetroPreset = RetroPreset.MASTER_VHS,
    val frameStyle: NeonFrameStyle = NeonFrameStyle.NONE,
    val frameTiltDegrees: Float = 0f,
    val rgbSplit: Float = 0.55f,
    val bloom: Float = 0.52f,
    val softBlur: Float = 0.28f,
    val grain: Float = 0.45f,
    val scanlines: Float = 0.55f,
    val ghostOpacity: Float = 0.24f,
    val ghostSpread: Float = 0.45f,
    val twirlDegrees: Float = 0f,
    val saturation: Float = 1.28f,
    val contrast: Float = 0.90f,
    val brightness: Float = 0f,
    val warmth: Float = 0f,
    val vignette: Float = 0f,
    val duotoneTint: Float = 0.25f,
    val warmCornerGlow: Float = 0.22f,
    val rainbowTopFlare: Float = 0.60f,
    val vhs480pSoftness: Boolean = true,
    // Transform & Geometry
    val rotationDegrees: Float = 0f,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val zoomScale: Float = 1f,
    val panX: Float = 0f,
    val panY: Float = 0f,
    val aspectFormat: AspectFormat = AspectFormat.ORIGINAL,
    // Slide / Motion / Trim / Audio
    val slideMotion: SlideMotion = SlideMotion.NONE,
    val slideIntensity: Float = 0.55f,
    val trimStartRatio: Float = 0f,
    val trimEndRatio: Float = 1f,
    val muteAudio: Boolean = false,
    val exportBitrateKbps: Int = 0, // 0 = auto
    // Subtitle Customization
    val subtitleEnabled: Boolean = true,
    val subtitleText: String = "लोक कल्याण",
    val subtitleHighlight: String = "कल्याण",
    val subtitleSubline: String = "",
    val subtitlePosition: SubtitlePosition = SubtitlePosition.BOTTOM_CENTER,
    val subtitleStrokeScale: Float = 1.15f,
    val subtitleScale: Float = 1f,
    val subtitleOffsetY: Float = 0f,
    val subtitleColorArgb: Int = 0xFFFFFFFF.toInt(),
    val subtitleHighlightArgb: Int = 0xFFFFE600.toInt(),
) {
    fun hasTransform(): Boolean =
        abs(rotationDegrees) > 0.1f ||
            flipHorizontal ||
            flipVertical ||
            abs(zoomScale - 1f) > 0.01f ||
            abs(panX) > 0.005f ||
            abs(panY) > 0.005f ||
            aspectFormat != AspectFormat.ORIGINAL

    fun hasTrim(): Boolean = trimStartRatio > 0.005f || trimEndRatio < 0.995f

    fun resetTransform(): RetroEditParams = copy(
        rotationDegrees = 0f,
        flipHorizontal = false,
        flipVertical = false,
        zoomScale = 1f,
        panX = 0f,
        panY = 0f,
        aspectFormat = AspectFormat.ORIGINAL,
    )

    fun keepingTransformAndTrimFrom(other: RetroEditParams): RetroEditParams = copy(
        rotationDegrees = other.rotationDegrees,
        flipHorizontal = other.flipHorizontal,
        flipVertical = other.flipVertical,
        zoomScale = other.zoomScale,
        panX = other.panX,
        panY = other.panY,
        aspectFormat = other.aspectFormat,
        slideMotion = other.slideMotion,
        slideIntensity = other.slideIntensity,
        trimStartRatio = other.trimStartRatio,
        trimEndRatio = other.trimEndRatio,
        muteAudio = other.muteAudio,
        exportBitrateKbps = other.exportBitrateKbps,
    )

    fun effectiveTrimRangeMs(totalDurationMs: Long): Pair<Long, Long> {
        val safeTotal = totalDurationMs.coerceAtLeast(100L)
        val startMs = (safeTotal * trimStartRatio.coerceIn(0f, 0.95f)).toLong()
        val endMs = (safeTotal * trimEndRatio.coerceIn(0.05f, 1f)).toLong()
            .coerceAtLeast((startMs + 250L).coerceAtMost(safeTotal))
        return startMs to endMs
    }

    fun effectiveDurationMs(totalDurationMs: Long): Long {
        val (s, e) = effectiveTrimRangeMs(totalDurationMs)
        return (e - s).coerceAtLeast(100L)
    }

    companion object {
        fun wrapAngleDegrees(angle: Float): Float {
            var a = angle % 360f
            if (a > 180f) a -= 360f
            if (a < -180f) a += 360f
            return a
        }

        /**
         * Computes smooth normalized slide pan offset (in [-0.35..0.35]) and scale multiplier
         * for a given progress01 in [0..1]. Mirrors our GLSL shader math identically.
         */
        fun computeSlideSample(
            motion: SlideMotion,
            intensity: Float,
            progress01: Float,
        ): SlideSample {
            val t = progress01.coerceIn(0f, 1f)
            val amt = intensity.coerceIn(0f, 1f)
            if (motion == SlideMotion.NONE || amt <= 0.001f) {
                return SlideSample(0f, 0f, 1f)
            }
            val centered = t - 0.5f // -0.5 .. +0.5
            val panRange = 0.30f * amt
            val zoomMargin = 1f + 0.32f * amt
            return when (motion) {
                SlideMotion.NONE -> SlideSample(0f, 0f, 1f)
                SlideMotion.SLIDE_LEFT -> SlideSample(offsetX = -centered * panRange, offsetY = 0f, scale = zoomMargin)
                SlideMotion.SLIDE_RIGHT -> SlideSample(offsetX = centered * panRange, offsetY = 0f, scale = zoomMargin)
                SlideMotion.SLIDE_UP -> SlideSample(offsetX = 0f, offsetY = -centered * panRange, scale = zoomMargin)
                SlideMotion.SLIDE_DOWN -> SlideSample(offsetX = 0f, offsetY = centered * panRange, scale = zoomMargin)
                SlideMotion.ZOOM_IN -> SlideSample(offsetX = 0f, offsetY = 0f, scale = 1f + t * 0.42f * amt)
                SlideMotion.ZOOM_OUT -> SlideSample(offsetX = 0f, offsetY = 0f, scale = 1f + (1f - t) * 0.42f * amt)
            }
        }

        fun computeOutputDimensions(
            sourceWidth: Int,
            sourceHeight: Int,
            format: AspectFormat,
            cap480p: Boolean,
        ): Pair<Int, Int> {
            val baseW = sourceWidth.coerceAtLeast(2)
            val baseH = sourceHeight.coerceAtLeast(2)
            val targetRatio = format.ratio
            val rawW: Int
            val rawH: Int
            if (targetRatio == null) {
                rawW = baseW
                rawH = baseH
            } else {
                val srcShort = minOf(baseW, baseH).coerceAtLeast(64)
                if (targetRatio >= 1f) {
                    rawH = srcShort
                    rawW = (srcShort * targetRatio).toInt()
                } else {
                    rawW = srcShort
                    rawH = (srcShort / targetRatio).toInt()
                }
            }
            val finalShort = minOf(rawW, rawH)
            val scale = if (cap480p && finalShort > 480) 480f / finalShort.toFloat() else 1f
            val evenW = (((rawW * scale).toInt() / 2) * 2).coerceAtLeast(2)
            val evenH = (((rawH * scale).toInt() / 2) * 2).coerceAtLeast(2)
            return evenW to evenH
        }
    }
}
