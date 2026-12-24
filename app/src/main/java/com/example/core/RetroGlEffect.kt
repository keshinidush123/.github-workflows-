package com.example.core

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import com.example.model.RetroEditParams

@UnstableApi
class RetroGlEffect(
    private val params: RetroEditParams,
    private val outputWidth: Int,
    private val outputHeight: Int,
    private val clipDurationSec: Float,
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return RetroShaderProgram(params, outputWidth, outputHeight, clipDurationSec, useHdr)
    }
}

@UnstableApi
private class RetroShaderProgram(
    private val params: RetroEditParams,
    private val outputWidth: Int,
    private val outputHeight: Int,
    private val clipDurationSec: Float,
    useHdr: Boolean,
) : BaseGlShaderProgram(useHdr, /* inputTexturePoolCapacity = */ 1) {

    private var glProgram: GlProgram? = null
    private var inputAspect: Float = 1f
    private var outputAspect: Float = (outputWidth.toFloat() / outputHeight.coerceAtLeast(1).toFloat())

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        inputAspect = inputWidth.toFloat() / inputHeight.coerceAtLeast(1).toFloat()
        val outW = outputWidth.coerceAtLeast(2)
        val outH = outputHeight.coerceAtLeast(2)
        outputAspect = outW.toFloat() / outH.toFloat()

        if (glProgram == null) {
            try {
                glProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER).apply {
                    setBufferAttribute(
                        "aFramePosition",
                        GlUtil.getNormalizedCoordinateBounds(),
                        GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
                    )
                }
            } catch (e: Exception) {
                throw VideoFrameProcessingException("Failed to compile video editor GL shader", e)
            }
        }
        return Size(outW, outH)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val program = glProgram ?: return
        try {
            val timeSec = (presentationTimeUs / 1_000_000f).coerceAtLeast(0f)
            val durationSafe = clipDurationSec.coerceAtLeast(0.25f)
            val progress01 = (timeSec / durationSafe).coerceIn(0f, 1f)
            val slide = RetroEditParams.computeSlideSample(
                motion = params.slideMotion,
                intensity = params.slideIntensity,
                progress01 = progress01,
            )

            program.use()
            program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            program.setFloatUniform("uTimeSec", timeSec)
            program.setFloatUniform("uInputAspect", inputAspect)
            program.setFloatUniform("uOutputAspect", outputAspect)

            // Transform (Rotate, Flip, Zoom, Pan + Slide Motion)
            program.setFloatUniform(
                "uRotationRad",
                Math.toRadians(params.rotationDegrees.toDouble()).toFloat(),
            )
            program.setFloatUniform("uFlipX", if (params.flipHorizontal) -1f else 1f)
            program.setFloatUniform("uFlipY", if (params.flipVertical) -1f else 1f)
            program.setFloatUniform("uZoom", (params.zoomScale * slide.scale).coerceIn(0.35f, 4.5f))
            // GL Y axis points upward, so invert Y offset relative to screen coordinates
            program.setFloatUniform("uPanX", params.panX + slide.offsetX)
            program.setFloatUniform("uPanY", -(params.panY + slide.offsetY))

            // Color & Analog FX
            program.setFloatUniform("uRgbSplit", params.rgbSplit)
            program.setFloatUniform("uBloom", params.bloom)
            program.setFloatUniform("uSoftBlur", params.softBlur)
            program.setFloatUniform("uGrain", params.grain)
            program.setFloatUniform("uScanlines", params.scanlines)
            program.setFloatUniform("uGhostOpacity", params.ghostOpacity)
            program.setFloatUniform("uGhostSpread", params.ghostSpread)
            program.setFloatUniform(
                "uTwirlRad",
                Math.toRadians(params.twirlDegrees.toDouble() * 1.65).toFloat(),
            )
            program.setFloatUniform("uSaturation", params.saturation)
            program.setFloatUniform("uContrast", params.contrast)
            program.setFloatUniform("uBrightness", params.brightness)
            program.setFloatUniform("uWarmth", params.warmth)
            program.setFloatUniform("uVignette", params.vignette)
            program.setFloatUniform("uDuotoneTint", params.duotoneTint)
            program.setFloatUniform("uWarmGlow", params.warmCornerGlow)
            program.setFloatUniform("uRainbowFlare", params.rainbowTopFlare)
            program.bindAttributesAndUniforms()

            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (e: Exception) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        try {
            glProgram?.delete()
        } catch (e: Exception) {
            throw VideoFrameProcessingException(e)
        } finally {
            glProgram = null
        }
    }

    companion object {
        private const val VERTEX_SHADER = """
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
              gl_Position = aFramePosition;
              vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexSampler;
            varying vec2 vTexSamplingCoord;

            uniform float uTimeSec;
            uniform float uInputAspect;
            uniform float uOutputAspect;
            uniform float uRotationRad;
            uniform float uFlipX;
            uniform float uFlipY;
            uniform float uZoom;
            uniform float uPanX;
            uniform float uPanY;

            uniform float uRgbSplit;
            uniform float uBloom;
            uniform float uSoftBlur;
            uniform float uGrain;
            uniform float uScanlines;
            uniform float uGhostOpacity;
            uniform float uGhostSpread;
            uniform float uTwirlRad;
            uniform float uSaturation;
            uniform float uContrast;
            uniform float uBrightness;
            uniform float uWarmth;
            uniform float uVignette;
            uniform float uDuotoneTint;
            uniform float uWarmGlow;
            uniform float uRainbowFlare;

            float rand(vec2 co) {
              return fract(sin(dot(co.xy, vec2(12.9898, 78.233))) * 43758.5453);
            }

            vec2 applyTransform(vec2 outUv) {
              // Convert output UV to centered physical coordinates (height = 1.0, width = outputAspect)
              vec2 p = outUv - vec2(0.5);
              p.x *= uOutputAspect;

              // Pan (move) in physical normalized units
              p.x -= uPanX * uOutputAspect * 0.5;
              p.y -= uPanY * 0.5;

              // Inverse rotate in isotropic physical space so video never skews
              float c = cos(-uRotationRad);
              float s = sin(-uRotationRad);
              p = vec2(p.x * c - p.y * s, p.x * s + p.y * c);

              // Zoom scale (cover/fit relative to base input frame inside output frame)
              float baseScale = max(uOutputAspect / max(uInputAspect, 0.01), 1.0);
              float effZoom = max(uZoom, 0.1) * baseScale;
              p /= effZoom;

              // Flip horizontal / vertical
              p.x *= uFlipX;
              p.y *= uFlipY;

              // Map back to input UV
              p.x /= max(uInputAspect, 0.01);
              return p + vec2(0.5);
            }

            vec2 applyTwirl(vec2 uv) {
              if (uTwirlRad < 0.01) return uv;
              vec2 center = vec2(0.62, 0.50);
              vec2 tc = uv - center;
              float dist = length(tc);
              float radius = 0.68;
              if (dist < radius) {
                float pct = (radius - dist) / radius;
                float theta = pct * pct * uTwirlRad;
                float s = sin(theta);
                float c = cos(theta);
                tc = vec2(dot(tc, vec2(c, -s)), dot(tc, vec2(s, c)));
              }
              return tc + center;
            }

            vec3 sampleSafe(vec2 uv) {
              if (uv.x < 0.0 || uv.x > 1.0 || uv.y < 0.0 || uv.y > 1.0) {
                return vec3(0.0);
              }
              return texture2D(uTexSampler, uv).rgb;
            }

            void main() {
              vec2 baseUv = applyTwirl(applyTransform(vTexSamplingCoord));

              // Outside canvas after rotate/pan/zoom-out -> crisp black background
              if (baseUv.x < 0.0 || baseUv.x > 1.0 || baseUv.y < 0.0 || baseUv.y > 1.0) {
                gl_FragColor = vec4(0.0, 0.0, 0.0, 1.0);
                return;
              }

              // Subtle VHS tracking wobble
              if (uScanlines > 0.05) {
                float bandY = fract(uTimeSec * 0.16);
                float distBand = abs(baseUv.y - bandY);
                if (distBand < 0.025) {
                  float wave = sin(baseUv.y * 190.0 + uTimeSec * 25.0);
                  baseUv.x = clamp(baseUv.x + wave * 0.012 * uScanlines * (1.0 - distBand / 0.025), 0.0, 1.0);
                }
              }

              // Chromatic Aberration / RGB split
              float splitOff = 0.014 * uRgbSplit;
              float r = sampleSafe(baseUv + vec2(splitOff, 0.0)).r;
              float g = sampleSafe(baseUv).g;
              float b = sampleSafe(baseUv - vec2(splitOff, 0.0)).b;
              vec3 col = vec3(r, g, b);

              // Soft Focus & Highlight Bloom (only sample when needed for GPU speed)
              if (uSoftBlur > 0.02 || uBloom > 0.02) {
                float bRad = 0.004 + 0.011 * uSoftBlur + 0.006 * uBloom;
                vec3 blurSum = sampleSafe(baseUv + vec2(bRad, bRad))
                             + sampleSafe(baseUv + vec2(-bRad, bRad))
                             + sampleSafe(baseUv + vec2(bRad, -bRad))
                             + sampleSafe(baseUv + vec2(-bRad, -bRad));
                vec3 blurAvg = blurSum * 0.25;
                col = mix(col, blurAvg, clamp(uSoftBlur * 0.62, 0.0, 0.68));
                float lumaBlur = dot(blurAvg, vec3(0.299, 0.587, 0.114));
                col += blurAvg * smoothstep(0.42, 1.0, lumaBlur) * (uBloom * 0.95);
              }

              // Ghost Double Exposure Echoes
              if (uGhostOpacity > 0.01) {
                float sx = 0.085 * uGhostSpread;
                float sy = 0.045 * uGhostSpread;
                if (uTwirlRad > 0.2) {
                  vec3 gLeft = sampleSafe(baseUv - vec2(sx, 0.0));
                  vec3 gRight = sampleSafe(baseUv + vec2(sx, 0.0));
                  col = 1.0 - (1.0 - col) * (1.0 - (gLeft * 0.55 + gRight * 0.55) * uGhostOpacity);
                } else {
                  vec3 g1 = sampleSafe(baseUv + vec2(-sx, sy));
                  vec3 g2 = sampleSafe(baseUv + vec2(sx * 0.35, -sy * 0.25));
                  col = 1.0 - (1.0 - col) * (1.0 - (g1 * 0.72 + g2 * 0.35) * uGhostOpacity);
                }
              }

              // Brightness, Saturation, Contrast, Warmth
              col += vec3(uBrightness);
              float luma = dot(col, vec3(0.299, 0.587, 0.114));
              col = mix(vec3(luma), col, uSaturation);
              col = (col - 0.5) * uContrast + 0.5;
              if (abs(uWarmth) > 0.01) {
                col.r += uWarmth * 0.12;
                col.g += uWarmth * 0.03;
                col.b -= uWarmth * 0.12;
              }

              // Duotone wash (deep blue/cyan left, hot pink/red right)
              if (uDuotoneTint > 0.02) {
                vec3 leftCool = vec3(0.0, 0.65, 1.0);
                vec3 rightWarm = vec3(1.0, 0.14, 0.50);
                vec3 tint = mix(leftCool, rightWarm, baseUv.x);
                col = mix(col, col * tint * 1.45 + tint * 0.16, uDuotoneTint * 0.55);
              }

              // Warm red-orange glow lower right
              if (uWarmGlow > 0.02) {
                float d = distance(baseUv, vec2(0.92, 0.14));
                float falloff = smoothstep(0.75, 0.0, d);
                col += vec3(1.0, 0.36, 0.12) * falloff * uWarmGlow * 0.52;
              }

              // Rainbow lens flare smear across the top edge (GL y=1.0 is top)
              if (uRainbowFlare > 0.02) {
                float topMask = smoothstep(0.72, 1.0, vTexSamplingCoord.y);
                float x = vTexSamplingCoord.x;
                vec3 rainbow = vec3(
                  0.5 + 0.5 * sin(x * 6.28 + 0.0),
                  0.5 + 0.5 * sin(x * 6.28 + 2.09),
                  0.5 + 0.5 * sin(x * 6.28 + 4.18)
                );
                float streak = 0.65 + 0.35 * sin(x * 48.0 + uTimeSec * 0.6);
                col += rainbow * topMask * streak * uRainbowFlare * 0.42;
              }

              // VHS Scanlines
              if (uScanlines > 0.02) {
                float scan = sin(vTexSamplingCoord.y * 540.0) * 0.5 + 0.5;
                col *= 1.0 - (scan * 0.22 * uScanlines);
              }

              // Animated Film Grain
              if (uGrain > 0.02) {
                float n = rand(vTexSamplingCoord * 512.0 + fract(uTimeSec * 13.7)) - 0.5;
                col += n * (0.20 * uGrain);
              }

              // Cinematic Vignette
              if (uVignette > 0.02) {
                float distC = distance(vTexSamplingCoord, vec2(0.5));
                float vig = smoothstep(0.32, 0.86, distC);
                col *= 1.0 - vig * uVignette * 0.82;
              }

              gl_FragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
            }
        """
    }
}
