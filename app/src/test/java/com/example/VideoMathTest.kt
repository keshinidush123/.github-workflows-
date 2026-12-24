package com.example

import com.example.core.VideoMath
import com.example.model.EncodingSpeed
import com.example.model.QualityPreset
import com.example.model.VideoMetadata
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoMathTest {

    private fun sampleMeta(
        durationMs: Long = 60_000L,
        width: Int = 1280,
        height: Int = 720,
        fps: Int = 30,
        hasAudio: Boolean = true,
        sizeBytes: Long = 20L * 1024L * 1024L,
    ) = VideoMetadata(
        uriString = "file:///tmp/sample.mp4",
        displayName = "sample.mp4",
        durationMs = durationMs,
        width = width,
        height = height,
        fps = fps,
        hasAudio = hasAudio,
        mimeType = "video/mp4",
        sizeBytes = sizeBytes,
    )

    @Test
    fun `never upscales smaller source dimensions and keeps even numbers`() {
        val (w, h) = VideoMath.computeEvenScaledDimensions(641, 359, 720)
        assertEquals(640, w)
        assertEquals(358, h)
    }

    @Test
    fun `downscales portrait video by short side with even dimensions`() {
        val (w, h) = VideoMath.computeEvenScaledDimensions(1080, 1920, 720)
        assertEquals(720, w)
        assertEquals(1280, h)
    }

    @Test
    fun `60 second 720p video compressed to 5 MB fits budget`() {
        val plan = VideoMath.buildTargetSizePlan(sampleMeta(durationMs = 60_000L), 5.0, EncodingSpeed.MEDIUM)
        assertTrue(plan.isValid)
        assertEquals(96, plan.audioKbps)
        assertTrue(plan.videoKbps in 500..600)
        assertEquals(720, plan.targetShortSide)
    }

    @Test
    fun `10 minute video to 1 MB returns clear minimum size error`() {
        val plan = VideoMath.buildTargetSizePlan(sampleMeta(durationMs = 600_000L), 1.0, EncodingSpeed.MEDIUM)
        assertFalse(plan.isValid)
        assertTrue(plan.errorMessage!!.contains("40 kbps"))
        assertTrue((plan.minSuggestedMb ?: 0.0) > 5.0)
    }

    @Test
    fun `10 minute video to 50 MB succeeds with valid bitrate plan`() {
        val plan = VideoMath.buildTargetSizePlan(sampleMeta(durationMs = 600_000L), 50.0, EncodingSpeed.MEDIUM)
        assertTrue(plan.isValid)
        assertTrue(plan.videoKbps >= 450)
    }

    @Test
    fun `preserves spaces and Gujarati unicode characters in output filename`() {
        val out = VideoMath.defaultCompressedFileName("મારો વિડિયો test.mov")
        assertEquals("મારો વિડિયો test_compressed.mp4", out)
    }

    @Test
    fun `original look plan preserves source resolution and fps`() {
        val plan = VideoMath.buildOriginalLookPlan(
            sampleMeta(width = 1920, height = 1080, fps = 30, sizeBytes = 80L * 1024L * 1024L),
            hevcSupported = true,
        )
        assertTrue(plan.isValid)
        assertEquals(1920, plan.outputWidth)
        assertEquals(1080, plan.outputHeight)
        assertEquals(30, plan.targetFps)
        assertEquals("HEVC", plan.codecLabel)
    }

    @Test
    fun `140p 240p and 360p presets scale properly`() {
        val meta = sampleMeta(width = 1280, height = 720, fps = 30)
        val p140 = VideoMath.buildQualityPresetPlan(meta, QualityPreset.P140)
        val p240 = VideoMath.buildQualityPresetPlan(meta, QualityPreset.P240)
        val p360 = VideoMath.buildQualityPresetPlan(meta, QualityPreset.P360)
        assertEquals(140, p140.outputHeight)
        assertEquals(240, p240.outputHeight)
        assertEquals(360, p360.outputHeight)
        assertTrue(p140.videoKbps < p240.videoKbps)
        assertTrue(p240.videoKbps < p360.videoKbps)
    }
}
