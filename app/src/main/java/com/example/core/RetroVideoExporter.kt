package com.example.core

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.example.model.ClipItem
import com.example.model.ClipKind
import com.example.model.NeonFrameStyle
import com.example.model.RetroEditParams
import com.example.model.VideoMetadata
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@UnstableApi
class RetroVideoExporter(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile
    private var activeTransformer: Transformer? = null
    @Volatile
    private var activeOutputFile: File? = null
    @Volatile
    private var cancelled: Boolean = false

    fun cancel() {
        cancelled = true
        mainHandler.post {
            runCatching { activeTransformer?.cancel() }
            activeTransformer = null
            activeOutputFile?.let { file ->
                if (file.exists()) file.delete()
            }
            activeOutputFile = null
        }
    }

    suspend fun export(
        inputUri: Uri,
        metadata: VideoMetadata,
        params: RetroEditParams,
        outputFile: File,
        onProgress: (Float, String) -> Unit,
        onLog: (String) -> Unit,
    ): Result<ClipItem> = runCatching {
        cancelled = false
        if (outputFile.exists()) outputFile.delete()

        val (outW, outH) = RetroEditParams.computeOutputDimensions(
            sourceWidth = metadata.effectiveWidth,
            sourceHeight = metadata.effectiveHeight,
            format = params.aspectFormat,
            cap480p = params.vhs480pSoftness,
        )
        val (trimStartMs, trimEndMs) = params.effectiveTrimRangeMs(metadata.durationMs)
        val clipDurationSec = ((trimEndMs - trimStartMs).coerceAtLeast(250L)) / 1000f

        onLog(
            "Rendering ${params.preset.title} (${outW}×${outH}, ${params.aspectFormat.label}) · " +
                "rot=${params.rotationDegrees.toInt()}°, zoom=${"%.2f".format(params.zoomScale)}×, " +
                "slide=${params.slideMotion.label}, trim=${VideoMath.formatDuration(trimStartMs)}–${VideoMath.formatDuration(trimEndMs)}"
        )
        if (params.muteAudio) {
            onLog("Audio track muted by editor settings.")
        }
        if (params.subtitleEnabled && params.subtitleText.isNotBlank()) {
            onLog("Subtitle overlay: \"${params.subtitleText}\" (highlight: \"${params.subtitleHighlight}\")")
        }

        val overlayBitmap = if (
            params.frameStyle != NeonFrameStyle.NONE ||
            (params.subtitleEnabled && params.subtitleText.isNotBlank())
        ) {
            RetroFramePainter.renderOverlayBitmap(context, outW, outH, params)
        } else {
            null
        }

        try {
            runTransform(
                inputUri = inputUri,
                metadata = metadata,
                params = params,
                overlayBitmap = overlayBitmap,
                outputFile = outputFile,
                outW = outW,
                outH = outH,
                trimStartMs = trimStartMs,
                trimEndMs = trimEndMs,
                clipDurationSec = clipDurationSec,
                onProgress = onProgress,
            )
        } finally {
            overlayBitmap?.recycle()
        }

        if (cancelled) {
            if (outputFile.exists()) outputFile.delete()
            throw InterruptedException("Export cancelled by user.")
        }

        require(outputFile.exists() && outputFile.length() > 0L) {
            "Video export finished without creating an output file."
        }

        onProgress(1f, "Done · ${VideoMath.formatSizeMb(outputFile.length())}")
        ClipStorage.inspectClipFile(context, outputFile, ClipKind.EDITED)
            ?: error("Could not inspect exported video.")
    }

    private suspend fun runTransform(
        inputUri: Uri,
        metadata: VideoMetadata,
        params: RetroEditParams,
        overlayBitmap: android.graphics.Bitmap?,
        outputFile: File,
        outW: Int,
        outH: Int,
        trimStartMs: Long,
        trimEndMs: Long,
        clipDurationSec: Float,
        onProgress: (Float, String) -> Unit,
    ): ExportResult = suspendCancellableCoroutine { cont ->
        mainHandler.post {
            if (cancelled) {
                cont.resumeWithException(InterruptedException("Export cancelled."))
                return@post
            }

            try {
                val videoEffects = mutableListOf<Effect>()
                videoEffects.add(
                    RetroGlEffect(
                        params = params,
                        outputWidth = outW,
                        outputHeight = outH,
                        clipDurationSec = clipDurationSec,
                    ),
                )
                if (overlayBitmap != null) {
                    val bitmapOverlay = BitmapOverlay.createStaticBitmapOverlay(overlayBitmap)
                    videoEffects.add(OverlayEffect(listOf(bitmapOverlay)))
                }

                val mediaItemBuilder = MediaItem.Builder().setUri(inputUri)
                if (params.hasTrim()) {
                    mediaItemBuilder.setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(trimStartMs)
                            .setEndPositionMs(trimEndMs)
                            .build(),
                    )
                }

                val editedMediaItem = EditedMediaItem.Builder(mediaItemBuilder.build())
                    .setRemoveAudio(params.muteAudio || !metadata.hasAudio)
                    .setEffects(Effects(emptyList(), videoEffects))
                    .build()

                val autoBitrateKbps = when {
                    outW * outH <= 854 * 480 -> 1500
                    outW * outH <= 1280 * 720 -> 2800
                    else -> 4800
                }
                val targetBitrateKbps = if (params.exportBitrateKbps > 0) {
                    params.exportBitrateKbps
                } else {
                    autoBitrateKbps
                }
                val encoderSettings = VideoEncoderSettings.Builder()
                    .setBitrate(targetBitrateKbps * 1000)
                    .build()
                val encoderFactory = DefaultEncoderFactory.Builder(context)
                    .setRequestedVideoEncoderSettings(encoderSettings)
                    .setEnableFallback(true)
                    .build()

                val progressHolder = ProgressHolder()
                var pollRunnable: Runnable? = null

                val listener = object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        pollRunnable?.let { mainHandler.removeCallbacks(it) }
                        activeTransformer = null
                        activeOutputFile = null
                        if (cont.isActive) {
                            onProgress(1f, "Finalized MP4")
                            cont.resume(exportResult)
                        }
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException,
                    ) {
                        pollRunnable?.let { mainHandler.removeCallbacks(it) }
                        activeTransformer = null
                        activeOutputFile = null
                        if (cont.isActive) {
                            cont.resumeWithException(exportException)
                        }
                    }
                }

                val transformer = Transformer.Builder(context)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .setEncoderFactory(encoderFactory)
                    .addListener(listener)
                    .build()

                activeTransformer = transformer
                activeOutputFile = outputFile
                transformer.start(editedMediaItem, outputFile.absolutePath)

                pollRunnable = object : Runnable {
                    override fun run() {
                        val current = activeTransformer ?: return
                        val state = current.getProgress(progressHolder)
                        if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                            val pct = (progressHolder.progress / 100f).coerceIn(0f, 1f)
                            onProgress(pct, "Rendering · ${progressHolder.progress}%")
                        }
                        if (state != Transformer.PROGRESS_STATE_NOT_STARTED && !cancelled) {
                            mainHandler.postDelayed(this, 250L)
                        }
                    }
                }
                mainHandler.postDelayed(pollRunnable, 150L)

                cont.invokeOnCancellation {
                    pollRunnable.let { mainHandler.removeCallbacks(it) }
                    cancel()
                }
            } catch (t: Throwable) {
                activeTransformer = null
                activeOutputFile = null
                if (cont.isActive) {
                    cont.resumeWithException(t)
                }
            }
        }
    }
}
