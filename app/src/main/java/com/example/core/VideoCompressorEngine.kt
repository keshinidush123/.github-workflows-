package com.example.core

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.example.model.ClipKind
import com.example.model.CompressionMode
import com.example.model.CompressionPlan
import com.example.model.CompressionResultSummary
import com.example.model.EncodingSpeed
import com.example.model.VideoMetadata
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@UnstableApi
class VideoCompressorEngine(private val context: Context) {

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
                if (file.exists()) {
                    file.delete()
                }
            }
            activeOutputFile = null
        }
    }

    suspend fun compress(
        inputUri: Uri,
        metadata: VideoMetadata,
        initialPlan: CompressionPlan,
        outputFile: File,
        speed: EncodingSpeed,
        onProgress: (Float, String) -> Unit,
        onLog: (String) -> Unit,
    ): Result<CompressionResultSummary> = runCatching {
        cancelled = false
        require(initialPlan.isValid) {
            initialPlan.errorMessage ?: "Invalid compression parameters."
        }

        val maxAttempts = if (initialPlan.mode == CompressionMode.TARGET_SIZE) 3 else 1
        val targetBytes = initialPlan.targetMb?.let { (it * 1024.0 * 1024.0).toLong() }
        var currentPlan = initialPlan
        var bitrateMultiplier = 1.0
        var finalBytes = 0L
        var actualCodec = initialPlan.codecLabel
        var completedAttempts = 0

        for (attempt in 1..maxAttempts) {
            if (cancelled) {
                outputFile.delete()
                throw InterruptedException("Compression cancelled by user.")
            }

            if (outputFile.exists()) outputFile.delete()
            completedAttempts = attempt

            val attemptLabel = if (maxAttempts > 1 && attempt > 1) {
                "Retry pass $attempt/$maxAttempts (${currentPlan.videoKbps} kbps)"
            } else if (currentPlan.useHevc) {
                "Encoding ${currentPlan.codecLabel} · ${currentPlan.outputWidth}×${currentPlan.outputHeight}"
            } else {
                "Encoding ${currentPlan.codecLabel} · ${currentPlan.videoKbps} kbps"
            }

            onLog(
                "[Attempt $attempt/$maxAttempts] ${currentPlan.codecLabel} · " +
                    "${currentPlan.outputWidth}×${currentPlan.outputHeight} · ${currentPlan.targetFps} fps · " +
                    "video=${currentPlan.videoKbps}k · audio=${currentPlan.audioKbps}k"
            )

            try {
                runSinglePass(
                    inputUri = inputUri,
                    metadata = metadata,
                    plan = currentPlan,
                    speed = speed,
                    outputFile = outputFile,
                    onProgress = { pct ->
                        val clamped = pct.coerceIn(0f, 1f)
                        onProgress(clamped, "$attemptLabel · ${(clamped * 100).toInt()}%")
                    },
                )
            } catch (e: ExportException) {
                // If HEVC fails on this hardware/emulator, fall back automatically to H.264!
                if (currentPlan.useHevc && !cancelled) {
                    onLog("HEVC unavailable on device (${e.errorCodeName}). Falling back to H.264…")
                    currentPlan = currentPlan.copy(
                        useHevc = false,
                        codecLabel = "H.264",
                        videoKbps = (currentPlan.videoKbps * 1.15).toInt().coerceAtLeast(120),
                    )
                    actualCodec = "H.264"
                    if (outputFile.exists()) outputFile.delete()
                    runSinglePass(
                        inputUri = inputUri,
                        metadata = metadata,
                        plan = currentPlan,
                        speed = speed,
                        outputFile = outputFile,
                        onProgress = { pct ->
                            val clamped = pct.coerceIn(0f, 1f)
                            onProgress(clamped, "H.264 fallback · ${(clamped * 100).toInt()}%")
                        },
                    )
                } else {
                    if (outputFile.exists()) outputFile.delete()
                    throw e
                }
            }

            if (cancelled) {
                if (outputFile.exists()) outputFile.delete()
                throw InterruptedException("Compression cancelled by user.")
            }

            finalBytes = outputFile.length()
            val savedPct = VideoMath.savedPercentage(metadata.sizeBytes, finalBytes)
            onLog("Pass $attempt output: ${VideoMath.formatSizeMb(finalBytes)} ($savedPct% vs source)")

            // For target-size mode, retry with proportionally reduced bitrate if output exceeded target
            if (
                currentPlan.mode == CompressionMode.TARGET_SIZE &&
                targetBytes != null &&
                finalBytes > targetBytes &&
                attempt < maxAttempts
            ) {
                val ratio = (targetBytes.toDouble() / finalBytes.toDouble()) * 0.92
                bitrateMultiplier *= ratio.coerceIn(0.45, 0.92)
                val retryPlan = VideoMath.buildTargetSizePlan(
                    metadata = metadata,
                    targetMb = initialPlan.targetMb!!,
                    speed = speed,
                    bitrateMultiplier = bitrateMultiplier,
                )
                if (!retryPlan.isValid) {
                    onLog("Cannot reduce bitrate below ${VideoMath.MIN_VIDEO_KBPS} kbps; keeping current file.")
                    break
                }
                onLog(
                    "Output exceeded ${"%.1f".format(initialPlan.targetMb)} MB target. " +
                        "Re-encoding at ${retryPlan.videoKbps} kbps…"
                )
                currentPlan = retryPlan
            } else {
                break
            }
        }

        require(outputFile.exists() && outputFile.length() > 0L) {
            "Transcoder finished without producing an output file."
        }

        onProgress(1f, "Done · ${VideoMath.formatSizeMb(finalBytes)}")
        val clip = ClipStorage.inspectClipFile(context, outputFile, ClipKind.COMPRESSED)
            ?: error("Could not inspect compressed output file.")
        val savedPct = VideoMath.savedPercentage(metadata.sizeBytes, finalBytes)

        CompressionResultSummary(
            outputClip = clip,
            originalBytes = metadata.sizeBytes,
            finalBytes = finalBytes,
            savedPercent = savedPct,
            codecUsed = actualCodec,
            attempts = completedAttempts,
        )
    }

    private suspend fun runSinglePass(
        inputUri: Uri,
        metadata: VideoMetadata,
        plan: CompressionPlan,
        speed: EncodingSpeed,
        outputFile: File,
        onProgress: (Float) -> Unit,
    ): ExportResult = suspendCancellableCoroutine { cont ->
        mainHandler.post {
            if (cancelled) {
                cont.resumeWithException(InterruptedException("Compression cancelled."))
                return@post
            }

            try {
                val mediaItem = MediaItem.fromUri(inputUri)
                val videoEffects = mutableListOf<Effect>()

                // Never upscale: only scale when target short side is smaller than source short side
                val maxShort = plan.targetShortSide
                if (maxShort != null && metadata.shortSide > maxShort) {
                    videoEffects.add(Presentation.createForShortSide(maxShort))
                }

                // Cap FPS only when target FPS is lower than source FPS
                if (plan.targetFps > 0 && plan.targetFps < metadata.fps) {
                    videoEffects.add(FrameDropEffect.createDefaultFrameDropEffect(plan.targetFps.toFloat()))
                }

                val editedMediaItem = EditedMediaItem.Builder(mediaItem)
                    .setRemoveAudio(!metadata.hasAudio || plan.audioKbps <= 0)
                    .setEffects(Effects(emptyList(), videoEffects))
                    .build()

                val videoEncoderSettings = VideoEncoderSettings.Builder()
                    .setBitrate((plan.videoKbps.coerceAtLeast(VideoMath.MIN_VIDEO_KBPS)) * 1000)
                    .build()

                val encoderFactory = DefaultEncoderFactory.Builder(context)
                    .setRequestedVideoEncoderSettings(videoEncoderSettings)
                    .setEnableFallback(true)
                    .build()

                val outputMime = if (plan.useHevc) MimeTypes.VIDEO_H265 else MimeTypes.VIDEO_H264

                val progressHolder = ProgressHolder()
                var pollRunnable: Runnable? = null

                val listener = object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        pollRunnable?.let { mainHandler.removeCallbacks(it) }
                        activeTransformer = null
                        activeOutputFile = null
                        if (cont.isActive) {
                            onProgress(1f)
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
                    .setVideoMimeType(outputMime)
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
                            onProgress(progressHolder.progress / 100f)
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
