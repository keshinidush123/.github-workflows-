package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.os.Build
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.NeonFrameStyle
import com.example.model.RetroEditParams
import com.example.model.SubtitlePosition
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

object RetroFramePainter {

    private const val CYAN_NEON = 0xFF00F0FF.toInt()
    private const val SUBLINE_BLUE = 0xFF6CCBFF.toInt()

    @Volatile
    private var cachedDevanagariTypeface: Typeface? = null

    fun getDevanagariTypeface(context: Context): Typeface {
        cachedDevanagariTypeface?.let { return it }
        val loaded = runCatching {
            val base = ResourcesCompat.getFont(context, R.font.noto_sans_devanagari)
            if (base != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    Typeface.create(base, 800, false)
                } else {
                    Typeface.create(base, Typeface.BOLD)
                }
            } else {
                Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
        }.getOrElse { Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        cachedDevanagariTypeface = loaded
        return loaded
    }

    /**
     * Generates a crisp transparent ARGB overlay containing:
     * 1) Optional tilted Cyan or Rainbow Neon CRT border with dark outer vignette
     * 2) Bold HarfBuzz-shaped Devanagari/Gujarati/Latin subtitle with customizable color,
     *    highlight keyword, outline thickness, scale, and vertical Y position.
     */
    fun renderOverlayBitmap(
        context: Context,
        width: Int,
        height: Int,
        params: RetroEditParams,
    ): Bitmap {
        val safeW = width.coerceAtLeast(64)
        val safeH = height.coerceAtLeast(64)
        val bitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        if (params.frameStyle != NeonFrameStyle.NONE) {
            drawNeonCrtFrame(canvas, safeW, safeH, params)
        }

        if (params.subtitleEnabled && params.subtitleText.isNotBlank()) {
            drawDevanagariSubtitle(context, canvas, safeW, safeH, params)
        }

        return bitmap
    }

    private fun drawNeonCrtFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        params: RetroEditParams,
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val minDim = min(w, h)

        val insetX = w * 0.085f
        val insetY = h * 0.105f
        val rect = RectF(insetX, insetY, w - insetX, h - insetY)
        val cornerRadius = minDim * 0.032f

        val isRainbow = params.frameStyle == NeonFrameStyle.RAINBOW
        val outerColor = if (isRainbow) 0xCC11131A.toInt() else 0xEE04060A.toInt()

        val maskPath = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            addRect(0f, 0f, w, h, Path.Direction.CW)
        }
        val framePath = Path().apply {
            addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW)
        }
        val rotateMatrix = Matrix().apply {
            setRotate(params.frameTiltDegrees, w * 0.5f, h * 0.5f)
        }
        framePath.transform(rotateMatrix)
        maskPath.addPath(framePath)

        val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = outerColor
            style = Paint.Style.FILL
        }
        canvas.drawPath(maskPath, outerPaint)

        val glowShader: Shader = if (isRainbow) {
            SweepGradient(
                w * 0.5f,
                h * 0.5f,
                intArrayOf(
                    0xFFFF2E97.toInt(),
                    0xFF35FF8B.toInt(),
                    0xFF00E5FF.toInt(),
                    0xFFD946EF.toInt(),
                    0xFFFF2E97.toInt(),
                ),
                floatArrayOf(0f, 0.25f, 0.5f, 0.78f, 1f),
            )
        } else {
            LinearGradient(
                rect.left,
                rect.top,
                rect.right,
                rect.bottom,
                intArrayOf(CYAN_NEON, 0xFF5AF5FF.toInt(), 0xFF00C8FF.toInt()),
                null,
                Shader.TileMode.CLAMP,
            )
        }

        val wideGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = minDim * 0.055f
            alpha = 115
            shader = glowShader
            maskFilter = BlurMaskFilter(minDim * 0.045f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawPath(framePath, wideGlowPaint)

        val midGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = minDim * 0.024f
            alpha = 205
            shader = glowShader
            maskFilter = BlurMaskFilter(minDim * 0.018f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawPath(framePath, midGlowPaint)

        val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = minDim * 0.010f
            color = if (isRainbow) Color.WHITE else 0xFFE6FFFF.toInt()
            shader = if (isRainbow) glowShader else null
        }
        canvas.drawPath(framePath, corePaint)

        val tubeHighlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (minDim * 0.0038f).coerceAtLeast(1.5f)
            color = Color.argb(215, 255, 255, 255)
        }
        canvas.drawPath(framePath, tubeHighlight)
    }

    private fun drawDevanagariSubtitle(
        context: Context,
        canvas: Canvas,
        width: Int,
        height: Int,
        params: RetroEditParams,
    ) {
        val typeface = getDevanagariTypeface(context)
        val minDim = min(width, height).toFloat()
        val fontSize = (minDim * 0.088f * params.subtitleScale.coerceIn(0.6f, 1.8f)).coerceIn(18f, 148f)
        val mainStrokeWidth = (fontSize * 0.16f * params.subtitleStrokeScale).coerceAtLeast(2.2f)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            setTypeface(typeface)
            textSize = fontSize
            style = Paint.Style.FILL
            color = params.subtitleColorArgb
            isFakeBoldText = true
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            setTypeface(typeface)
            textSize = fontSize
            style = Paint.Style.STROKE
            strokeWidth = mainStrokeWidth
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            color = Color.BLACK
            isFakeBoldText = true
        }

        val text = params.subtitleText.trim()
        val keyword = params.subtitleHighlight.trim()
        val totalWidth = fillPaint.measureText(text)
        val hasSubline = params.subtitleSubline.isNotBlank()

        val marginX = width * 0.075f
        val startX = when (params.subtitlePosition) {
            SubtitlePosition.BOTTOM_LEFT -> marginX
            SubtitlePosition.BOTTOM_CENTER -> ((width - totalWidth) * 0.5f).coerceAtLeast(marginX * 0.5f)
        }
        val anchorY = if (hasSubline) 0.855f else 0.905f
        val baseY = (height * (anchorY + params.subtitleOffsetY).coerceIn(0.12f, 0.95f))

        val segments = splitByHighlight(text, keyword)

        var cursorX = startX
        for ((seg, _) in segments) {
            canvas.drawText(seg, cursorX, baseY, strokePaint)
            cursorX += strokePaint.measureText(seg)
        }

        cursorX = startX
        for ((seg, isHighlighted) in segments) {
            fillPaint.color = if (isHighlighted) params.subtitleHighlightArgb else params.subtitleColorArgb
            canvas.drawText(seg, cursorX, baseY, fillPaint)
            cursorX += fillPaint.measureText(seg)
        }

        if (hasSubline) {
            val subSize = (fontSize * 0.42f).coerceIn(11f, 52f)
            val subStrokeWidth = (subSize * 0.22f).coerceAtLeast(1.8f)
            val subText = params.subtitleSubline.trim()
            val subFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                setTypeface(typeface)
                textSize = subSize
                style = Paint.Style.FILL
                color = SUBLINE_BLUE
            }
            val subOutline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                setTypeface(typeface)
                textSize = subSize
                style = Paint.Style.STROKE
                strokeWidth = subStrokeWidth
                strokeJoin = Paint.Join.ROUND
                color = Color.BLACK
            }
            val subW = subFill.measureText(subText)
            val subX = when (params.subtitlePosition) {
                SubtitlePosition.BOTTOM_LEFT -> marginX
                SubtitlePosition.BOTTOM_CENTER -> ((width - subW) * 0.5f).coerceAtLeast(marginX * 0.5f)
            }
            val subY = baseY + subSize * 1.25f
            canvas.drawText(subText, subX, subY, subOutline)
            canvas.drawText(subText, subX, subY, subFill)
        }
    }

    internal fun splitByHighlight(fullText: String, keyword: String): List<Pair<String, Boolean>> {
        if (keyword.isEmpty() || !fullText.contains(keyword)) {
            return listOf(fullText to false)
        }
        val parts = mutableListOf<Pair<String, Boolean>>()
        var start = 0
        while (start < fullText.length) {
            val idx = fullText.indexOf(keyword, startIndex = start)
            if (idx < 0) {
                parts.add(fullText.substring(start) to false)
                break
            }
            if (idx > start) {
                parts.add(fullText.substring(start, idx) to false)
            }
            parts.add(keyword to true)
            start = idx + keyword.length
        }
        return parts
    }

    /**
     * Fast offline CPU preview renderer matching our Media3 GLSL shader:
     * Transform (Rotate, Flip H/V, Zoom, Pan), Slide Motion sample, Aspect Format crop,
     * Brightness / Contrast / Saturation / Warmth / Vignette, Retro VHS FX, Neon Frame, and Subtitle.
     */
    fun renderPreviewFrame(
        context: Context,
        source: Bitmap,
        params: RetroEditParams,
        progress01: Float = 0.5f,
    ): Bitmap {
        val targetMax = 560
        val (outW, outH) = computePreviewCanvasSize(source.width, source.height, params, targetMax)
        val result = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        canvas.drawColor(Color.BLACK)

        // Step 1: Build transformed frame buffer matching GLSL transform math
        val transformed = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val tCanvas = Canvas(transformed)
        tCanvas.drawColor(Color.BLACK)

        val slide = RetroEditParams.computeSlideSample(
            motion = params.slideMotion,
            intensity = params.slideIntensity,
            progress01 = progress01,
        )
        val srcW = source.width.toFloat()
        val srcH = source.height.toFloat()
        val baseFitScale = max(outW.toFloat() / srcW, outH.toFloat() / srcH)
        val effectiveScale = baseFitScale * params.zoomScale.coerceIn(0.4f, 4.0f) * slide.scale
        val flipX = if (params.flipHorizontal) -1f else 1f
        val flipY = if (params.flipVertical) -1f else 1f
        val translateX = (params.panX + slide.offsetX) * outW * 0.5f
        val translateY = (params.panY + slide.offsetY) * outH * 0.5f

        val matrix = Matrix().apply {
            postTranslate(-srcW * 0.5f, -srcH * 0.5f)
            postScale(effectiveScale * flipX, effectiveScale * flipY)
            postRotate(params.rotationDegrees)
            postTranslate(outW * 0.5f + translateX, outH * 0.5f + translateY)
        }
        val filterPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        tCanvas.drawBitmap(source, matrix, filterPaint)

        // Step 2: Twirl warp if enabled (Variant C)
        val warped = if (params.twirlDegrees > 1f) {
            applyTwirlWarp(transformed, params.twirlDegrees)
        } else {
            transformed
        }

        // Step 3: Color grading matrix (brightness, saturation, contrast, warmth)
        val cm = buildColorGradeMatrix(
            saturation = params.saturation,
            contrast = params.contrast,
            brightness = params.brightness,
            warmth = params.warmth,
        )
        val basePaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }

        if (params.softBlur > 0.05f) {
            val blurScale = (1f - params.softBlur * 0.58f).coerceIn(0.32f, 0.95f)
            val small = Bitmap.createScaledBitmap(
                warped,
                (outW * blurScale).toInt().coerceAtLeast(16),
                (outH * blurScale).toInt().coerceAtLeast(16),
                true,
            )
            canvas.drawBitmap(small, null, RectF(0f, 0f, outW.toFloat(), outH.toFloat()), basePaint)
            basePaint.alpha = ((1f - params.softBlur * 0.55f) * 255).toInt().coerceIn(80, 255)
            canvas.drawBitmap(warped, 0f, 0f, basePaint)
            basePaint.alpha = 255
            small.recycle()
        } else {
            canvas.drawBitmap(warped, 0f, 0f, basePaint)
        }

        // Step 4: Ghost Double Exposure Echoes
        if (params.ghostOpacity > 0.01f) {
            val ghostPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(cm)
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            }
            val spreadX = outW * 0.085f * params.ghostSpread
            val spreadY = outH * 0.045f * params.ghostSpread
            if (params.twirlDegrees > 8f) {
                ghostPaint.alpha = (params.ghostOpacity * 220).toInt().coerceIn(0, 160)
                canvas.drawBitmap(warped, -spreadX, 0f, ghostPaint)
                canvas.drawBitmap(warped, spreadX, 0f, ghostPaint)
            } else {
                ghostPaint.alpha = (params.ghostOpacity * 235).toInt().coerceIn(0, 165)
                canvas.drawBitmap(warped, -spreadX, -spreadY, ghostPaint)
                ghostPaint.alpha = (params.ghostOpacity * 120).toInt().coerceIn(0, 95)
                canvas.drawBitmap(warped, spreadX * 0.4f, spreadY * 0.25f, ghostPaint)
            }
        }

        // Step 5: Chromatic Aberration / RGB Split
        if (params.rgbSplit > 0.04f) {
            val offset = outW * 0.018f * params.rgbSplit
            val redTint = ColorMatrix(
                floatArrayOf(
                    1f, 0f, 0f, 0f, 0f,
                    0f, 0f, 0f, 0f, 0f,
                    0f, 0f, 0f, 0f, 0f,
                    0f, 0f, 0f, 0.34f * params.rgbSplit, 0f,
                ),
            )
            val cyanTint = ColorMatrix(
                floatArrayOf(
                    0f, 0f, 0f, 0f, 0f,
                    0f, 1f, 0f, 0f, 0f,
                    0f, 0f, 1f, 0f, 0f,
                    0f, 0f, 0f, 0.32f * params.rgbSplit, 0f,
                ),
            )
            val splitPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            }
            splitPaint.colorFilter = ColorMatrixColorFilter(redTint)
            canvas.drawBitmap(warped, offset, 0f, splitPaint)
            splitPaint.colorFilter = ColorMatrixColorFilter(cyanTint)
            canvas.drawBitmap(warped, -offset, 0f, splitPaint)
        }

        // Step 6: Duotone color wash
        if (params.duotoneTint > 0.02f) {
            val duoPaint = Paint().apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
                shader = LinearGradient(
                    0f,
                    0f,
                    outW.toFloat(),
                    outH.toFloat(),
                    Color.argb((params.duotoneTint * 145).toInt(), 0, 175, 255),
                    Color.argb((params.duotoneTint * 155).toInt(), 255, 38, 128),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), duoPaint)
        }

        // Step 7: Warm red-orange glow lower right
        if (params.warmCornerGlow > 0.02f) {
            val warmPaint = Paint().apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                shader = RadialGradient(
                    outW * 0.92f,
                    outH * 0.88f,
                    outW * 0.65f,
                    Color.argb((params.warmCornerGlow * 150).toInt(), 255, 92, 34),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), warmPaint)
        }

        // Step 8: Rainbow top lens flare smear
        if (params.rainbowTopFlare > 0.02f) {
            val alpha = (params.rainbowTopFlare * 135).toInt().coerceIn(0, 170)
            val flarePaint = Paint().apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                shader = LinearGradient(
                    0f,
                    0f,
                    outW.toFloat(),
                    0f,
                    intArrayOf(
                        Color.argb(alpha, 255, 45, 110),
                        Color.argb(alpha, 255, 210, 45),
                        Color.argb(alpha, 45, 255, 155),
                        Color.argb(alpha, 0, 210, 255),
                        Color.argb(alpha, 210, 60, 255),
                    ),
                    null,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, outW.toFloat(), outH * 0.24f, flarePaint)
            val streakPaint = Paint().apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    outH * 0.45f,
                    Color.argb((params.rainbowTopFlare * 75).toInt(), 255, 245, 230),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, outW.toFloat(), outH * 0.45f, streakPaint)
        }

        // Step 9: Bloom white glow wash
        if (params.bloom > 0.03f) {
            val bloomPaint = Paint().apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                color = Color.argb((params.bloom * 65).toInt(), 255, 248, 240)
            }
            canvas.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), bloomPaint)
        }

        // Step 10: VHS Scanlines & subtle tracking bar
        if (params.scanlines > 0.02f) {
            val linePaint = Paint().apply {
                color = Color.argb((params.scanlines * 78).toInt(), 0, 0, 0)
                strokeWidth = 1.5f
            }
            var y = 0f
            while (y < outH) {
                canvas.drawLine(0f, y, outW.toFloat(), y, linePaint)
                y += 4f
            }
            val trackingPaint = Paint().apply {
                color = Color.argb((params.scanlines * 42).toInt(), 240, 250, 255)
            }
            canvas.drawRect(0f, outH * 0.72f, outW.toFloat(), outH * 0.732f, trackingPaint)
        }

        // Step 11: Film Grain specks
        if (params.grain > 0.03f) {
            val rnd = Random(42)
            val grainCount = (params.grain * 700).toInt()
            val gPaint = Paint()
            for (i in 0 until grainCount) {
                val x = rnd.nextFloat() * outW
                val y = rnd.nextFloat() * outH
                gPaint.color = if (rnd.nextBoolean()) {
                    Color.argb((params.grain * 45).toInt(), 255, 255, 255)
                } else {
                    Color.argb((params.grain * 40).toInt(), 0, 0, 0)
                }
                canvas.drawPoint(x, y, gPaint)
            }
        }

        // Step 12: Cinematic Vignette
        if (params.vignette > 0.02f) {
            val vigPaint = Paint().apply {
                shader = RadialGradient(
                    outW * 0.5f,
                    outH * 0.5f,
                    max(outW, outH) * 0.68f,
                    intArrayOf(
                        Color.TRANSPARENT,
                        Color.argb((params.vignette * 210).toInt().coerceIn(0, 230), 0, 0, 0),
                    ),
                    floatArrayOf(0.42f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), vigPaint)
        }

        // Step 13: Composite Neon CRT Frame + Subtitle Overlay
        if (params.frameStyle != NeonFrameStyle.NONE || (params.subtitleEnabled && params.subtitleText.isNotBlank())) {
            val overlay = renderOverlayBitmap(context, outW, outH, params)
            canvas.drawBitmap(overlay, 0f, 0f, null)
            overlay.recycle()
        }

        if (warped !== transformed) warped.recycle()
        transformed.recycle()
        return result
    }

    private fun computePreviewCanvasSize(
        srcW: Int,
        srcH: Int,
        params: RetroEditParams,
        maxSide: Int,
    ): Pair<Int, Int> {
        val ratio = params.aspectFormat.ratio ?: (srcW.toFloat() / srcH.coerceAtLeast(1).toFloat())
        return if (ratio >= 1f) {
            val w = maxSide
            val h = (maxSide / ratio).toInt().coerceIn(120, maxSide)
            w to h
        } else {
            val h = maxSide
            val w = (maxSide * ratio).toInt().coerceIn(120, maxSide)
            w to h
        }
    }

    private fun applyTwirlWarp(source: Bitmap, degrees: Float): Bitmap {
        val w = source.width
        val h = source.height
        val srcPixels = IntArray(w * h)
        val dstPixels = IntArray(w * h)
        source.getPixels(srcPixels, 0, w, 0, 0, w, h)

        val cx = w * 0.62f
        val cy = h * 0.50f
        val radius = min(w, h) * 0.68f
        val maxRad = Math.toRadians(degrees.toDouble() * 1.65).toFloat()

        for (y in 0 until h) {
            val dy = y - cy
            for (x in 0 until w) {
                val dx = x - cx
                val dist = sqrt(dx * dx + dy * dy)
                val sx: Int
                val sy: Int
                if (dist < radius) {
                    val t = 1f - (dist / radius)
                    val angle = t * t * maxRad
                    val s = sin(angle)
                    val c = cos(angle)
                    sx = (cx + dx * c - dy * s).toInt().coerceIn(0, w - 1)
                    sy = (cy + dx * s + dy * c).toInt().coerceIn(0, h - 1)
                } else {
                    sx = x
                    sy = y
                }
                dstPixels[y * w + x] = srcPixels[sy * w + sx]
            }
        }
        return Bitmap.createBitmap(dstPixels, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun buildColorGradeMatrix(
        saturation: Float,
        contrast: Float,
        brightness: Float,
        warmth: Float,
    ): ColorMatrix {
        val result = ColorMatrix()
        val sat = ColorMatrix().apply { setSaturation(saturation) }
        val brightShift = brightness * 255f
        val warmR = if (abs(warmth) > 0.01f) warmth * 30f else 0f
        val warmG = if (abs(warmth) > 0.01f) warmth * 8f else 0f
        val warmB = if (abs(warmth) > 0.01f) -warmth * 30f else 0f
        val conTranslate = (-0.5f * contrast + 0.5f) * 255f
        val combined = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, conTranslate + brightShift + warmR,
                0f, contrast, 0f, 0f, conTranslate + brightShift + warmG,
                0f, 0f, contrast, 0f, conTranslate + brightShift + warmB,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        result.postConcat(sat)
        result.postConcat(combined)
        return result
    }
}
