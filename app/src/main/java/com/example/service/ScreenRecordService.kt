package com.example.service

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.view.Display
import android.view.WindowManager
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.util.UnstableApi
import com.example.MainActivity
import com.example.R
import com.example.core.ClipStorage
import com.example.core.VideoCompressorEngine
import com.example.core.VideoMath
import com.example.core.VideoMetadataHelper
import com.example.model.ClipKind
import com.example.model.EncodingSpeed
import com.example.model.QualityPreset
import com.example.model.RecordStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ScreenRecordService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var mediaRecorder: MediaRecorder? = null
    private var timerJob: Job? = null

    private var currentOutputFile: File? = null
    private var isTempRawFile: Boolean = false
    private var currentPreset: QualityPreset = QualityPreset.P720
    private var currentFps: Int = 24
    private var recordAudioActive: Boolean = false
    private var smallFileHevc: Boolean = false
    private var compressAfterStop: Boolean = false
    private var compressTargetMb: Double = 5.0
    private var keepOriginalRaw: Boolean = false
    private var startElapsedRealtime: Long = 0L
    private var accumulatedPausedMs: Long = 0L
    private var pausedAtRealtime: Long = 0L
    private var isPaused: Boolean = false
    private var isStopping: Boolean = false

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            if (!isStopping) {
                RecorderStateHolder.appendLog("Screen capture ended by system or status bar chip.")
                stopRecordingAndFinalize()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStart(intent)
            ACTION_STOP -> stopRecordingAndFinalize()
            ACTION_CANCEL -> cancelAndDiscardRecording()
            ACTION_PAUSE -> handlePause()
            ACTION_RESUME -> handleResume()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        timerJob?.cancel()
        cleanupMediaObjects()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun handleStart(intent: Intent) {
        if (mediaRecorder != null || isStopping) return

        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
        val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_RESULT_DATA)
        }

        if (resultCode != Activity.RESULT_OK || resultData == null) {
            val msg = "Screen capture permission was not granted."
            RecorderStateHolder.appendLog(msg, isError = true)
            RecorderStateHolder.setError(msg)
            stopSelf()
            return
        }

        currentPreset = QualityPreset.fromId(intent.getStringExtra(EXTRA_PRESET_ID))
        currentFps = intent.getIntExtra(EXTRA_FPS, currentPreset.defaultFps).coerceIn(15, 60)
        val wantAudio = intent.getBooleanExtra(EXTRA_RECORD_AUDIO, false)
        val micGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        recordAudioActive = wantAudio && micGranted
        smallFileHevc = intent.getBooleanExtra(EXTRA_SMALL_FILE_HEVC, false)
        compressAfterStop = intent.getBooleanExtra(EXTRA_COMPRESS_AFTER_STOP, false)
        compressTargetMb = intent.getDoubleExtra(EXTRA_COMPRESS_TARGET_MB, 5.0).coerceIn(1.0, 50.0)
        keepOriginalRaw = intent.getBooleanExtra(EXTRA_KEEP_ORIGINAL_RAW, false)

        if (wantAudio && !micGranted) {
            RecorderStateHolder.appendLog("Microphone permission missing — recording video only.")
        }

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            var mask = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            if (recordAudioActive) {
                mask = mask or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
            mask
        } else {
            0
        }

        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(isPaused = false),
                fgsType,
            )
        } catch (t: Throwable) {
            val msg = "Could not start foreground recording service: ${t.message}"
            RecorderStateHolder.appendLog(msg, isError = true)
            RecorderStateHolder.setError(msg)
            stopSelf()
            return
        }

        try {
            val mpManager = getSystemService(MediaProjectionManager::class.java)
            val projection = mpManager.getMediaProjection(resultCode, resultData)
                ?: error("MediaProjection returned null.")
            mediaProjection = projection
            projection.registerCallback(projectionCallback, mainHandler)

            val (displayW, displayH, densityDpi) = getDisplayMetrics()
            val (outW, outH) = VideoMath.computeEvenScaledDimensions(
                displayW,
                displayH,
                currentPreset.maxShortSide,
            )
            val videoBitrateBps = currentPreset.recordVideoKbps * 1000
            val audioBitrateBps = currentPreset.compressAudioKbps * 1000

            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val needsPostProcess = smallFileHevc || compressAfterStop
            isTempRawFile = needsPostProcess && !keepOriginalRaw
            val outputFile = if (isTempRawFile) {
                ClipStorage.createTempMp4(this, "raw_${stamp}")
            } else {
                ClipStorage.createUniqueOutputFile(this, "Screen_${stamp}_${currentPreset.id}.mp4")
            }
            currentOutputFile = outputFile

            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(this)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            recorder.apply {
                if (recordAudioActive) {
                    setAudioSource(MediaRecorder.AudioSource.MIC)
                }
                setVideoSource(MediaRecorder.VideoSource.SURFACE)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setOutputFile(outputFile.absolutePath)
                setVideoEncoder(MediaRecorder.VideoEncoder.H264)
                setVideoSize(outW, outH)
                setVideoFrameRate(currentFps)
                setVideoEncodingBitRate(videoBitrateBps)
                if (recordAudioActive) {
                    setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                    setAudioEncodingBitRate(audioBitrateBps)
                    setAudioSamplingRate(44100)
                }
                prepare()
            }
            mediaRecorder = recorder

            val vd = projection.createVirtualDisplay(
                "ClipShrinkCapture",
                outW,
                outH,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                recorder.surface,
                null,
                mainHandler,
            )
            virtualDisplay = vd

            recorder.start()
            isPaused = false
            isStopping = false
            startElapsedRealtime = SystemClock.elapsedRealtime()
            accumulatedPausedMs = 0L

            val specLabel = "${outW}×${outH} · $currentFps fps · ${if (recordAudioActive) "AAC" else "No audio"}"
            RecorderStateHolder.updateStatus(RecordStatus.RECORDING, specLabel)
            RecorderStateHolder.updateElapsed(0L)
            RecorderStateHolder.appendLog(
                "Started recording: $specLabel (${currentPreset.shortLabel} preset, ${currentPreset.recordVideoKbps} kbps)"
            )
            startTimer()
        } catch (t: Throwable) {
            val msg = "Recording failed to start: ${t.message ?: t::class.java.simpleName}"
            RecorderStateHolder.appendLog(msg, isError = true)
            RecorderStateHolder.setError(msg)
            currentOutputFile?.delete()
            cleanupMediaObjects()
            RecorderStateHolder.updateStatus(RecordStatus.IDLE, "")
            stopForegroundCompat()
            stopSelf()
        }
    }

    private fun handlePause() {
        if (isPaused || mediaRecorder == null || isStopping) return
        runCatching {
            mediaRecorder?.pause()
            isPaused = true
            pausedAtRealtime = SystemClock.elapsedRealtime()
            RecorderStateHolder.updateStatus(RecordStatus.PAUSED)
            RecorderStateHolder.appendLog("Recording paused.")
            updateNotification(isPaused = true)
        }.onFailure {
            RecorderStateHolder.appendLog("Pause not supported: ${it.message}", isError = true)
        }
    }

    private fun handleResume() {
        if (!isPaused || mediaRecorder == null || isStopping) return
        runCatching {
            mediaRecorder?.resume()
            accumulatedPausedMs += (SystemClock.elapsedRealtime() - pausedAtRealtime)
            isPaused = false
            RecorderStateHolder.updateStatus(RecordStatus.RECORDING)
            RecorderStateHolder.appendLog("Recording resumed.")
            updateNotification(isPaused = false)
        }.onFailure {
            RecorderStateHolder.appendLog("Resume failed: ${it.message}", isError = true)
        }
    }

    private fun cancelAndDiscardRecording() {
        if (isStopping) return
        isStopping = true
        timerJob?.cancel()

        val rawFile = currentOutputFile
        runCatching { mediaRecorder?.stop() }
        cleanupMediaObjects()
        runCatching { rawFile?.delete() }
        currentOutputFile = null

        RecorderStateHolder.appendLog("Recording cancelled and discarded.")
        RecorderStateHolder.updateElapsed(0L)
        RecorderStateHolder.updateStatus(RecordStatus.IDLE, "")
        isStopping = false
        stopForegroundCompat()
        stopSelf()
    }

    private fun stopRecordingAndFinalize() {
        if (isStopping) return
        isStopping = true
        timerJob?.cancel()

        val rawFile = currentOutputFile
        val wasValidStart = mediaRecorder != null

        try {
            mediaRecorder?.stop()
        } catch (t: Throwable) {
            RecorderStateHolder.appendLog(
                "Note: recording stopped early (${t.message ?: "short clip"}).",
                isError = rawFile == null || !rawFile.exists() || rawFile.length() == 0L,
            )
        }
        cleanupMediaObjects()

        if (!wasValidStart || rawFile == null || !rawFile.exists() || rawFile.length() < 1024L) {
            rawFile?.delete()
            RecorderStateHolder.appendLog("Recording discarded (too short or empty).", isError = true)
            RecorderStateHolder.updateStatus(RecordStatus.IDLE, "")
            stopForegroundCompat()
            stopSelf()
            return
        }

        RecorderStateHolder.appendLog("Finalized MP4: ${rawFile.name} (${VideoMath.formatSizeMb(rawFile.length())})")

        serviceScope.launch {
            runPostProcessingAndFinish(rawFile)
        }
    }

    @OptIn(UnstableApi::class)
    private suspend fun runPostProcessingAndFinish(rawFile: File) {
        try {
            val finalFile: File
            val finalKind: ClipKind

            when {
                compressAfterStop -> {
                    val engine = VideoCompressorEngine(applicationContext)
                    val meta = VideoMetadataHelper.extractMetadata(applicationContext, Uri.fromFile(rawFile)).getOrThrow()
                    val plan = VideoMath.buildTargetSizePlan(meta, compressTargetMb, EncodingSpeed.MEDIUM)
                    if (!plan.isValid) {
                        RecorderStateHolder.appendLog(
                            plan.errorMessage ?: "Target size too small; keeping raw recording.",
                            isError = true,
                        )
                        val kept = ensureInClipsDir(rawFile)
                        finalFile = kept
                        finalKind = ClipKind.RECORDED
                    } else {
                        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                        val out = ClipStorage.createUniqueOutputFile(
                            applicationContext,
                            "Screen_${stamp}_compressed.mp4",
                        )
                        RecorderStateHolder.updatePostProcess(0.02f, "Shrinking to ${"%.1f".format(compressTargetMb)} MB…")
                        RecorderStateHolder.appendLog(
                            "Post-recording target compression → ${"%.1f".format(compressTargetMb)} MB (${plan.summaryLabel})"
                        )
                        val res = engine.compress(
                            inputUri = Uri.fromFile(rawFile),
                            metadata = meta,
                            initialPlan = plan,
                            outputFile = out,
                            speed = EncodingSpeed.MEDIUM,
                            onProgress = { pct, label -> RecorderStateHolder.updatePostProcess(pct, label) },
                            onLog = { line -> RecorderStateHolder.appendLog(line) },
                        ).getOrThrow()
                        RecorderStateHolder.appendLog(
                            "Done! ${VideoMath.formatSizeMb(res.originalBytes)} → ${VideoMath.formatSizeMb(res.finalBytes)} (${res.savedPercent}% saved)"
                        )
                        if (!keepOriginalRaw) {
                            rawFile.delete()
                            RecorderStateHolder.appendLog("Deleted temporary raw recording.")
                        } else {
                            ensureInClipsDir(rawFile)
                        }
                        finalFile = out
                        finalKind = ClipKind.COMPRESSED
                    }
                }

                smallFileHevc -> {
                    val engine = VideoCompressorEngine(applicationContext)
                    val meta = VideoMetadataHelper.extractMetadata(applicationContext, Uri.fromFile(rawFile)).getOrThrow()
                    val hevcOk = VideoMetadataHelper.isHevcEncoderAvailable()
                    val plan = VideoMath.buildOriginalLookPlan(meta, hevcOk)
                    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                    val out = ClipStorage.createUniqueOutputFile(
                        applicationContext,
                        "Screen_${stamp}_${if (hevcOk) "hevc" else "h264"}.mp4",
                    )
                    RecorderStateHolder.updatePostProcess(0.02f, "Optimizing (${plan.codecLabel})…")
                    RecorderStateHolder.appendLog(
                        "Post-recording original-look shrink (${plan.codecLabel}, keeping ${plan.outputWidth}×${plan.outputHeight} @ ${plan.targetFps} fps)"
                    )
                    val res = engine.compress(
                        inputUri = Uri.fromFile(rawFile),
                        metadata = meta,
                        initialPlan = plan,
                        outputFile = out,
                        speed = EncodingSpeed.MEDIUM,
                        onProgress = { pct, label -> RecorderStateHolder.updatePostProcess(pct, label) },
                        onLog = { line -> RecorderStateHolder.appendLog(line) },
                    ).getOrThrow()
                    RecorderStateHolder.appendLog(
                        "Optimized! ${VideoMath.formatSizeMb(res.originalBytes)} → ${VideoMath.formatSizeMb(res.finalBytes)} (${res.savedPercent}% saved)"
                    )
                    rawFile.delete()
                    finalFile = out
                    finalKind = ClipKind.COMPRESSED
                }

                else -> {
                    finalFile = rawFile
                    finalKind = ClipKind.RECORDED
                }
            }

            val clip = ClipStorage.inspectClipFile(applicationContext, finalFile, finalKind)
            if (clip != null) {
                RecorderStateHolder.setCompletedClip(clip)
            } else {
                RecorderStateHolder.updateStatus(RecordStatus.IDLE, "")
            }
        } catch (t: Throwable) {
            val msg = "Post-processing failed: ${t.message ?: t::class.java.simpleName}"
            RecorderStateHolder.appendLog(msg, isError = true)
            RecorderStateHolder.setError(msg)
            if (rawFile.exists()) {
                val rescued = ensureInClipsDir(rawFile)
                ClipStorage.inspectClipFile(applicationContext, rescued, ClipKind.RECORDED)?.let {
                    RecorderStateHolder.setCompletedClip(it)
                }
            } else {
                RecorderStateHolder.updateStatus(RecordStatus.IDLE, "")
            }
        } finally {
            isStopping = false
            currentOutputFile = null
            stopForegroundCompat()
            stopSelf()
        }
    }

    private fun ensureInClipsDir(file: File): File {
        val clipsDir = ClipStorage.getClipsDir(applicationContext)
        if (file.parentFile?.absolutePath == clipsDir.absolutePath) return file
        val dest = ClipStorage.createUniqueOutputFile(applicationContext, file.name)
        file.copyTo(dest, overwrite = true)
        file.delete()
        return dest
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (isActive && !isStopping) {
                if (!isPaused) {
                    val elapsed = SystemClock.elapsedRealtime() - startElapsedRealtime - accumulatedPausedMs
                    RecorderStateHolder.updateElapsed(elapsed.coerceAtLeast(0L))
                }
                delay(250L)
            }
        }
    }

    private fun cleanupMediaObjects() {
        runCatching { mediaRecorder?.reset() }
        runCatching { mediaRecorder?.release() }
        mediaRecorder = null

        runCatching { virtualDisplay?.release() }
        virtualDisplay = null

        runCatching { mediaProjection?.unregisterCallback(projectionCallback) }
        runCatching { mediaProjection?.stop() }
        mediaProjection = null
    }

    private fun getDisplayMetrics(): Triple<Int, Int, Int> {
        val wm = getSystemService(WindowManager::class.java)
        val dm = getSystemService(DisplayManager::class.java)
        val densityDpi = resources.displayMetrics.densityDpi
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.maximumWindowMetrics.bounds
            Triple(bounds.width().coerceAtLeast(2), bounds.height().coerceAtLeast(2), densityDpi)
        } else {
            val display = dm.getDisplay(Display.DEFAULT_DISPLAY)
            val metrics = android.util.DisplayMetrics()
            @Suppress("DEPRECATION")
            display?.getMetrics(metrics)
            val w = metrics.widthPixels.coerceAtLeast(720)
            val h = metrics.heightPixels.coerceAtLeast(1280)
            Triple(w, h, densityDpi)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.record_notification_channel),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Active screen recording controls"
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(isPaused: Boolean): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val pauseAction = if (isPaused) ACTION_RESUME else ACTION_PAUSE
        val pauseLabel = if (isPaused) {
            getString(R.string.record_resume)
        } else {
            getString(R.string.record_pause)
        }
        val pauseIcon = if (isPaused) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause
        val pausePi = PendingIntent.getService(
            this,
            2,
            Intent(this, ScreenRecordService::class.java).apply { action = pauseAction },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val stopIntent = Intent(this, ScreenRecordService::class.java).apply { action = ACTION_STOP }
        val stopPi = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val cancelIntent = Intent(this, ScreenRecordService::class.java).apply { action = ACTION_CANCEL }
        val cancelPi = PendingIntent.getService(
            this,
            3,
            cancelIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val statusText = if (isPaused) {
            getString(R.string.record_status_paused)
        } else {
            getString(R.string.record_notification_text, currentPreset.shortLabel, currentFps)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.record_notification_title))
            .setContentText(statusText)
            .setContentIntent(contentPi)
            .setOngoing(true)
            .setUsesChronometer(!isPaused)
            .addAction(pauseIcon, pauseLabel, pausePi)
            .addAction(android.R.drawable.ic_menu_save, getString(R.string.record_notification_stop), stopPi)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, getString(R.string.record_cancel), cancelPi)
            .build()
    }

    private fun updateNotification(isPaused: Boolean) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildNotification(isPaused))
    }

    private fun stopForegroundCompat() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    companion object {
        const val CHANNEL_ID = "clipshrink_recording_channel"
        const val NOTIFICATION_ID = 4201

        const val ACTION_START = "com.example.clipshrink.ACTION_START_RECORD"
        const val ACTION_STOP = "com.example.clipshrink.ACTION_STOP_RECORD"
        const val ACTION_CANCEL = "com.example.clipshrink.ACTION_CANCEL_RECORD"
        const val ACTION_PAUSE = "com.example.clipshrink.ACTION_PAUSE_RECORD"
        const val ACTION_RESUME = "com.example.clipshrink.ACTION_RESUME_RECORD"

        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"
        const val EXTRA_PRESET_ID = "extra_preset_id"
        const val EXTRA_FPS = "extra_fps"
        const val EXTRA_RECORD_AUDIO = "extra_record_audio"
        const val EXTRA_SMALL_FILE_HEVC = "extra_small_file_hevc"
        const val EXTRA_COMPRESS_AFTER_STOP = "extra_compress_after_stop"
        const val EXTRA_COMPRESS_TARGET_MB = "extra_compress_target_mb"
        const val EXTRA_KEEP_ORIGINAL_RAW = "extra_keep_original_raw"

        fun createStartIntent(
            context: Context,
            resultCode: Int,
            data: Intent,
            preset: QualityPreset,
            fps: Int,
            recordAudio: Boolean,
            smallFileHevc: Boolean,
            compressAfterStop: Boolean,
            compressTargetMb: Double,
            keepOriginalRaw: Boolean,
        ): Intent = Intent(context, ScreenRecordService::class.java).apply {
            action = ACTION_START
            putExtra(EXTRA_RESULT_CODE, resultCode)
            putExtra(EXTRA_RESULT_DATA, data)
            putExtra(EXTRA_PRESET_ID, preset.id)
            putExtra(EXTRA_FPS, fps)
            putExtra(EXTRA_RECORD_AUDIO, recordAudio)
            putExtra(EXTRA_SMALL_FILE_HEVC, smallFileHevc)
            putExtra(EXTRA_COMPRESS_AFTER_STOP, compressAfterStop)
            putExtra(EXTRA_COMPRESS_TARGET_MB, compressTargetMb)
            putExtra(EXTRA_KEEP_ORIGINAL_RAW, keepOriginalRaw)
        }

        fun sendAction(context: Context, action: String) {
            val intent = Intent(context, ScreenRecordService::class.java).apply {
                this.action = action
            }
            context.startService(intent)
        }
    }
}
