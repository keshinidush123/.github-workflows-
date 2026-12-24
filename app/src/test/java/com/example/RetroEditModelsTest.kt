package com.example

import com.example.core.RetroFramePainter
import com.example.model.AspectFormat
import com.example.model.NeonFrameStyle
import com.example.model.RetroEditParams
import com.example.model.RetroPreset
import com.example.model.SlideMotion
import com.example.model.SubtitlePosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RetroEditModelsTest {

    @Test
    fun `variant A configures double exposure ghost and Lok Kalyan caption`() {
        val p = RetroPreset.VARIANT_A_GHOST.defaultParams()
        assertEquals("लोक कल्याण", p.subtitleText)
        assertEquals("कल्याण", p.subtitleHighlight)
        assertEquals(SubtitlePosition.BOTTOM_LEFT, p.subtitlePosition)
        assertTrue(p.ghostOpacity >= 0.30f)
        assertTrue(p.rainbowTopFlare >= 0.70f)
    }

    @Test
    fun `variant B uses tilted cyan neon frame and blue subline`() {
        val p = RetroPreset.VARIANT_B_CYAN_FRAME.defaultParams()
        assertEquals(NeonFrameStyle.CYAN, p.frameStyle)
        assertTrue(p.frameTiltDegrees != 0f)
        assertTrue(p.subtitleSubline.isNotBlank())
    }

    @Test
    fun `variant C configures radial twirl and Rach To Diya caption`() {
        val p = RetroPreset.VARIANT_C_TWIRL.defaultParams()
        assertTrue(p.twirlDegrees in 20f..40f)
        assertTrue(p.duotoneTint >= 0.80f)
        assertEquals("रच तो दिया", p.subtitleText)
    }

    @Test
    fun `variant D uses skewed rainbow neon frame`() {
        val p = RetroPreset.VARIANT_D_RAINBOW_FRAME.defaultParams()
        assertEquals(NeonFrameStyle.RAINBOW, p.frameStyle)
        assertTrue(p.frameTiltDegrees != 0f)
    }

    @Test
    fun `devanagari keyword splitting highlights exact target word`() {
        val parts = RetroFramePainter.splitByHighlight("लोक कल्याण", "कल्याण")
        assertEquals(
            listOf("लोक " to false, "कल्याण" to true),
            parts,
        )
    }

    @Test
    fun `wrapAngleDegrees keeps angles within -180 to 180`() {
        assertEquals(-90f, RetroEditParams.wrapAngleDegrees(270f), 0.01f)
        assertEquals(90f, RetroEditParams.wrapAngleDegrees(-270f), 0.01f)
        assertEquals(180f, RetroEditParams.wrapAngleDegrees(180f), 0.01f)
    }

    @Test
    fun `slide motion interpolates pan offset and zoom margin cleanly`() {
        val start = RetroEditParams.computeSlideSample(SlideMotion.SLIDE_LEFT, 1f, 0f)
        val end = RetroEditParams.computeSlideSample(SlideMotion.SLIDE_LEFT, 1f, 1f)
        assertTrue(start.offsetX > end.offsetX)
        assertTrue(start.scale > 1.1f)

        val zoomStart = RetroEditParams.computeSlideSample(SlideMotion.ZOOM_IN, 0.8f, 0f)
        val zoomEnd = RetroEditParams.computeSlideSample(SlideMotion.ZOOM_IN, 0.8f, 1f)
        assertTrue(zoomEnd.scale > zoomStart.scale)
    }

    @Test
    fun `output dimensions enforce even values and respect aspect format and 480p cap`() {
        val (sqW, sqH) = RetroEditParams.computeOutputDimensions(1920, 1080, AspectFormat.SQUARE_1_1, cap480p = false)
        assertEquals(sqW, sqH)
        assertEquals(0, sqW % 2)

        val (capW, capH) = RetroEditParams.computeOutputDimensions(1920, 1080, AspectFormat.LANDSCAPE_16_9, cap480p = true)
        assertEquals(480, minOf(capW, capH))
        assertEquals(0, capW % 2)
        assertEquals(0, capH % 2)
    }

    @Test
    fun `preset switch preserves transform and trim while resetTransform clears geometry`() {
        val edited = RetroPreset.MASTER_VHS.defaultParams().copy(
            rotationDegrees = 90f,
            flipHorizontal = true,
            zoomScale = 1.5f,
            panX = 0.25f,
            slideMotion = SlideMotion.ZOOM_IN,
            trimStartRatio = 0.2f,
            trimEndRatio = 0.8f,
            muteAudio = true,
        )
        assertTrue(edited.hasTransform())
        assertTrue(edited.hasTrim())
        assertEquals(6000L, edited.effectiveDurationMs(10_000L))

        val switched = RetroPreset.VARIANT_B_CYAN_FRAME.defaultParams().keepingTransformAndTrimFrom(edited)
        assertEquals(90f, switched.rotationDegrees, 0.01f)
        assertTrue(switched.flipHorizontal)
        assertEquals(SlideMotion.ZOOM_IN, switched.slideMotion)
        assertTrue(switched.muteAudio)

        val cleared = switched.resetTransform()
        assertFalse(cleared.hasTransform())
    }
}
