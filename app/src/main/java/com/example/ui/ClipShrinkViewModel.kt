package com.example.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.example.core.ClipStorage
import com.example.core.RetroFramePainter
import com.example.core.RetroVideoExporter
import com.example.core.VideoCompressorEngine
import com.example.core.VideoMath
import com.example.core.VideoMetadataHelper
import com.example.model.AppTab
import com.example.model.ClipItem
import com.example.model.ClipKind
import com.example.model.CompressionMode
import com.example.model.CompressionPlan
import com.example.model.CompressionResultSummary
import com.example.model.EncodingSpeed
import com.example.model.LibraryFilter
import com.example.model.LogEntry
import com.example.model.QualityPreset
import com.example.model.RecorderConfig
import com.example.model.RetroEditParams
import com.example.model.RetroPreset
import com.example.model.VideoMetadata
import com.example.service.LiveRecorderState
import com.example.service.RecorderStateHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

data class CompressorUiState(
    val selectedVideo: VideoMetadata? = null,
    val isLoadingMetadata: Boolean = false,
    val mode: CompressionMode = CompressionMode.TARGET_SIZE,
    val targetMb: Double = 5.0,
    val targetMbInput: String = "5",
    val qualityPreset: QualityPreset = QualityPreset.P720,
    val encodingSpeed: EncodingSpeed = EncodingSpeed.MEDIUM,
    val outputFileName: String = "",
    val hevcSupported: Boolean = false,
    val plan: CompressionPlan? = null,
    val isCompressing: Boolean = false,
    val progress: Float = 0f,
    val statusLabel: String = "",
    val resultSummary: CompressionResultSummary? = null,
    val logs: List<LogEntry> = emptyList(),
)

data class RetroEditUiState(
    val selectedVideo: VideoMetadata? = null,
    val isLoadingMetadata: Boolean = false,
    val sourceFrame: Bitmap? = null,
    val previewFrame: Bitmap? = null,
    val params: RetroEditParams = RetroPreset.MASTER_VHS.defaultParams(),
    val scrubRatio: Float = 0f,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isPreviewRendering: Boolean = false,
    val outputFileName: String = "",
    val isExporting: Boolean = false,
    val progress: Float = 0f,
    val statusLabel: String = "",
    val exportedClip: ClipItem? = null,
    val logs: List<LogEntry> = emptyList(),
)

data class AppUiState(
    val activeTab: AppTab = AppTab.RECORD,
    val darkTheme: Boolean = true,
    val recorderConfig: RecorderConfig = RecorderConfig(),
    val recorderLive: LiveRecorderState = LiveRecorderState(),
    val retroEdit: RetroEditUiState = RetroEditUiState(),
    val compressor: CompressorUiState = CompressorUiState(),
    val clips: List<ClipItem> = emptyList(),
    val libraryFilter: LibraryFilter = LibraryFilter.ALL,
    val isLoadingClips: Boolean = false,
    val playingClip: ClipItem? = null,
    val errorDialogMessage: String? = null,
    val snackbarMessage: String? = null,
)

@OptIn(UnstableApi::class)
class ClipShrinkViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("clipshrink_prefs", Context.MODE_PRIVATE)
    private val compressorEngine = VideoCompressorEngine(application)
    private val retroExporter = RetroVideoExporter(application)
    private val logIdGen = AtomicLong(1L)
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    private var compressJob: Job? = null
    private var retroExportJob: Job? = null
    private var previewRenderJob: Job? = null
    private var scrubLoadJob: Job? = null
    private var lastSeenCompletedId: String? = null
    private val undoStack = ArrayDeque<RetroEditParams>()
    private val redoStack = ArrayDeque<RetroEditParams>()
    private var lastHistoryPushMs: Long = 0L

    private val _uiState = MutableStateFlow(
        AppUiState(
            darkTheme = prefs.getBoolean(KEY_DARK_THEME, true),
            recorderConfig = loadRecorderConfig(),
            compressor = CompressorUiState(
                hevcSupported = VideoMetadataHelper.isHevcEncoderAvailable(),
                targetMb = prefs.getFloat(KEY_COMPRESS_TARGET_MB, 5.0f).toDouble(),
                targetMbInput = formatMbInput(prefs.getFloat(KEY_COMPRESS_TARGET_MB, 5.0f).toDouble()),
            ),
        ),
    )
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    init {
        refreshClips()
        observeRecorderState()
    }

    private fun observeRecorderState() {
        viewModelScope.launch {
            RecorderStateHolder.state.collect { live ->
                val newCompleted = live.lastCompletedClip
                if (newCompleted != null && newCompleted.id != lastSeenCompletedId) {
                    lastSeenCompletedId = newCompleted.id
                    refreshClips()
                    _uiState.update { it.copy(snackbarMessage = "Saved ${newCompleted.name}") }
                }
                if (live.lastError != null) {
                    _uiState.update { it.copy(errorDialogMessage = live.lastError) }
                    RecorderStateHolder.setError(null)
                }
                _uiState.update { it.copy(recorderLive = live) }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
        if (tab == AppTab.LIBRARY) {
            refreshClips()
        }
    }

    fun toggleTheme() {
        val next = !_uiState.value.darkTheme
        prefs.edit().putBoolean(KEY_DARK_THEME, next).apply()
        _uiState.update { it.copy(darkTheme = next) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorDialogMessage = null) }
    }

    fun showError(message: String) {
        _uiState.update { it.copy(errorDialogMessage = message) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun postSnackbar(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    // ---- Recorder Controls ----

    fun updateRecordPreset(preset: QualityPreset) {
        updateRecorderConfig {
            copy(
                qualityPreset = preset,
                fps = preset.defaultFps,
            )
        }
    }

    fun updateRecordFps(fps: Int) {
        updateRecorderConfig { copy(fps = fps) }
    }

    fun updateRecordAudio(enabled: Boolean) {
        updateRecorderConfig { copy(recordAudio = enabled) }
    }

    fun updateSmallFileOriginalLook(enabled: Boolean) {
        updateRecorderConfig {
            copy(
                smallFileOriginalLook = enabled,
                compressAfterRecording = if (enabled) false else compressAfterRecording,
            )
        }
    }

    fun updateCompressAfterRecording(enabled: Boolean) {
        updateRecorderConfig {
            copy(
                compressAfterRecording = enabled,
                smallFileOriginalLook = if (enabled) false else smallFileOriginalLook,
            )
        }
    }

    fun updateRecorderTargetMb(mb: Double) {
        val clamped = mb.coerceIn(1.0, 50.0)
        updateRecorderConfig { copy(compressTargetMb = clamped) }
    }

    fun updateKeepOriginalAfterCompress(keep: Boolean) {
        updateRecorderConfig { copy(keepOriginalAfterCompress = keep) }
    }

    fun clearRecorderLogs() {
        RecorderStateHolder.clearLogs()
    }

    fun appendRecorderLog(message: String, isError: Boolean = false) {
        RecorderStateHolder.appendLog(message, isError)
    }

    private fun updateRecorderConfig(transform: RecorderConfig.() -> RecorderConfig) {
        val updated = _uiState.value.recorderConfig.transform()
        saveRecorderConfig(updated)
        _uiState.update { it.copy(recorderConfig = updated) }
    }

    private fun loadRecorderConfig(): RecorderConfig {
        return RecorderConfig(
            qualityPreset = QualityPreset.fromId(prefs.getString(KEY_REC_PRESET, QualityPreset.P720.id)),
            fps = prefs.getInt(KEY_REC_FPS, 24),
            recordAudio = prefs.getBoolean(KEY_REC_AUDIO, true),
            smallFileOriginalLook = prefs.getBoolean(KEY_REC_SMALL_LOOK, false),
            compressAfterRecording = prefs.getBoolean(KEY_REC_AUTO_COMPRESS, false),
            compressTargetMb = prefs.getFloat(KEY_REC_TARGET_MB, 5.0f).toDouble(),
            keepOriginalAfterCompress = prefs.getBoolean(KEY_REC_KEEP_RAW, false),
        )
    }

    private fun saveRecorderConfig(cfg: RecorderConfig) {
        prefs.edit()
            .putString(KEY_REC_PRESET, cfg.qualityPreset.id)
            .putInt(KEY_REC_FPS, cfg.fps)
            .putBoolean(KEY_REC_AUDIO, cfg.recordAudio)
            .putBoolean(KEY_REC_SMALL_LOOK, cfg.smallFileOriginalLook)
            .putBoolean(KEY_REC_AUTO_COMPRESS, cfg.compressAfterRecording)
            .putFloat(KEY_REC_TARGET_MB, cfg.compressTargetMb.toFloat())
            .putBoolean(KEY_REC_KEEP_RAW, cfg.keepOriginalAfterCompress)
            .apply()
    }

    // ---- Retro Video Editor Controls ----

    fun loadVideoForEditing(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    retroEdit = it.retroEdit.copy(
                        isLoadingMetadata = true,
                        exportedClip = null,
                        scrubRatio = 0f,
                    ),
                )
            }
            val result = VideoMetadataHelper.extractMetadata(getApplication(), uri)
            result.onSuccess { meta ->
                val initialUs = (meta.durationMs * 100L).coerceAtLeast(0L)
                val frame = VideoMetadataHelper.loadThumbnail(
                    context = getApplication(),
                    uri = uri,
                    timeUs = initialUs,
                    maxDimension = 640,
                )
                val base = meta.displayName.substringBeforeLast('.', missingDelimiterValue = meta.displayName)
                val presetId = _uiState.value.retroEdit.params.preset.id
                val defaultOut = VideoMath.sanitizeUnicodeFileName("${base}_edit_${presetId}.mp4")
                undoStack.clear()
                redoStack.clear()
                _uiState.update {
                    it.copy(
                        retroEdit = it.retroEdit.copy(
                            selectedVideo = meta,
                            isLoadingMetadata = false,
                            sourceFrame = frame,
                            scrubRatio = 0.1f,
                            canUndo = false,
                            canRedo = false,
                            outputFileName = defaultOut,
                            exportedClip = null,
                        ),
                    )
                }
                appendEditLog(
                    "Loaded offline: ${meta.displayName} (${meta.effectiveWidth}×${meta.effectiveHeight}, " +
                        "${meta.fps} fps, ${VideoMath.formatDuration(meta.durationMs)})"
                )
                schedulePreviewRender(immediate = true)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        retroEdit = it.retroEdit.copy(isLoadingMetadata = false),
                        errorDialogMessage = "Could not load video for editing: ${err.message}",
                    )
                }
                appendEditLog("Failed to load video: ${err.message}", isError = true)
            }
        }
    }

    fun sendClipToEditor(clip: ClipItem) {
        selectTab(AppTab.EDIT)
        loadVideoForEditing(Uri.parse(clip.uriString))
    }

    fun selectRetroPreset(preset: RetroPreset) {
        val current = _uiState.value.retroEdit.params
        pushUndoSnapshot(current, force = true)
        val nextParams = preset.defaultParams().keepingTransformAndTrimFrom(current)
        val meta = _uiState.value.retroEdit.selectedVideo
        val nextName = if (meta != null) {
            val base = meta.displayName.substringBeforeLast('.', missingDelimiterValue = meta.displayName)
            VideoMath.sanitizeUnicodeFileName("${base}_edit_${preset.id}.mp4")
        } else {
            _uiState.value.retroEdit.outputFileName
        }
        _uiState.update {
            it.copy(
                retroEdit = it.retroEdit.copy(
                    params = nextParams,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    outputFileName = nextName,
                    exportedClip = null,
                ),
            )
        }
        appendEditLog("Applied preset: ${preset.title} (${preset.subtitle})")
        schedulePreviewRender(immediate = true)
    }

    fun updateRetroParams(params: RetroEditParams, forceHistory: Boolean = false) {
        pushUndoSnapshot(_uiState.value.retroEdit.params, force = forceHistory)
        _uiState.update {
            it.copy(
                retroEdit = it.retroEdit.copy(
                    params = params,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    exportedClip = null,
                ),
            )
        }
        schedulePreviewRender(immediate = forceHistory)
    }

    fun applyRetroGestureTransform(
        panDeltaX: Float,
        panDeltaY: Float,
        zoomFactor: Float,
        rotationDeltaDeg: Float,
    ) {
        val current = _uiState.value.retroEdit.params
        pushUndoSnapshot(current, force = false)
        val nextZoom = (current.zoomScale * zoomFactor).coerceIn(0.5f, 3.0f)
        val nextRot = RetroEditParams.wrapAngleDegrees(current.rotationDegrees + rotationDeltaDeg)
        val nextPanX = (current.panX + panDeltaX).coerceIn(-1.2f, 1.2f)
        val nextPanY = (current.panY + panDeltaY).coerceIn(-1.2f, 1.2f)
        val updated = current.copy(
            zoomScale = nextZoom,
            rotationDegrees = nextRot,
            panX = nextPanX,
            panY = nextPanY,
        )
        _uiState.update {
            it.copy(
                retroEdit = it.retroEdit.copy(
                    params = updated,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    exportedClip = null,
                ),
            )
        }
        schedulePreviewRender(immediate = false)
    }

    fun rotateRetroBy(deltaDegrees: Float) {
        val current = _uiState.value.retroEdit.params
        val nextRot = RetroEditParams.wrapAngleDegrees(current.rotationDegrees + deltaDegrees)
        updateRetroParams(current.copy(rotationDegrees = nextRot), forceHistory = true)
    }

    fun toggleRetroFlipH() {
        val current = _uiState.value.retroEdit.params
        updateRetroParams(current.copy(flipHorizontal = !current.flipHorizontal), forceHistory = true)
    }

    fun toggleRetroFlipV() {
        val current = _uiState.value.retroEdit.params
        updateRetroParams(current.copy(flipVertical = !current.flipVertical), forceHistory = true)
    }

    fun resetRetroTransform() {
        val current = _uiState.value.retroEdit.params
        updateRetroParams(current.resetTransform(), forceHistory = true)
        appendEditLog("Transform reset to default.")
    }

    fun resetAllRetroEdits() {
        val current = _uiState.value.retroEdit.params
        pushUndoSnapshot(current, force = true)
        val clean = RetroPreset.CLEAN.defaultParams()
        _uiState.update {
            it.copy(
                retroEdit = it.retroEdit.copy(
                    params = clean,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    exportedClip = null,
                ),
            )
        }
        appendEditLog("All edits cleared (Clean original).")
        schedulePreviewRender(immediate = true)
    }

    fun undoRetroEdit() {
        if (undoStack.isEmpty()) return
        val current = _uiState.value.retroEdit.params
        val prev = undoStack.removeLast()
        redoStack.addLast(current)
        _uiState.update {
            it.copy(
                retroEdit = it.retroEdit.copy(
                    params = prev,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    exportedClip = null,
                ),
            )
        }
        schedulePreviewRender(immediate = true)
    }

    fun redoRetroEdit() {
        if (redoStack.isEmpty()) return
        val current = _uiState.value.retroEdit.params
        val next = redoStack.removeLast()
        undoStack.addLast(current)
        _uiState.update {
            it.copy(
                retroEdit = it.retroEdit.copy(
                    params = next,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    exportedClip = null,
                ),
            )
        }
        schedulePreviewRender(immediate = true)
    }

    fun scrubEditVideo(ratio: Float) {
        val clamped = ratio.coerceIn(0f, 1f)
        val meta = _uiState.value.retroEdit.selectedVideo ?: return
        _uiState.update { it.copy(retroEdit = it.retroEdit.copy(scrubRatio = clamped)) }
        schedulePreviewRender(immediate = false)
        scrubLoadJob?.cancel()
        scrubLoadJob = viewModelScope.launch {
            delay(85L)
            val timeUs = (meta.durationMs * clamped).toLong() * 1000L
            val frame = VideoMetadataHelper.loadThumbnail(
                context = getApplication(),
                uri = Uri.parse(meta.uriString),
                timeUs = timeUs,
                maxDimension = 640,
            )
            if (frame != null) {
                _uiState.update { it.copy(retroEdit = it.retroEdit.copy(sourceFrame = frame)) }
                schedulePreviewRender(immediate = true)
            }
        }
    }

    private fun pushUndoSnapshot(snapshot: RetroEditParams, force: Boolean) {
        val now = System.currentTimeMillis()
        if (!force && (now - lastHistoryPushMs) < 420L) {
            return
        }
        if (undoStack.lastOrNull() == snapshot) return
        undoStack.addLast(snapshot)
        while (undoStack.size > 30) {
            undoStack.removeFirst()
        }
        redoStack.clear()
        lastHistoryPushMs = now
    }

    fun updateRetroOutputName(name: String) {
        _uiState.update { it.copy(retroEdit = it.retroEdit.copy(outputFileName = name)) }
    }

    private fun schedulePreviewRender(immediate: Boolean) {
        val source = _uiState.value.retroEdit.sourceFrame ?: return
        val params = _uiState.value.retroEdit.params
        val scrub = _uiState.value.retroEdit.scrubRatio
        val (tStart, tEnd) = params.trimStartRatio to params.trimEndRatio
        val span = (tEnd - tStart).coerceAtLeast(0.05f)
        val slideProgress = ((scrub - tStart) / span).coerceIn(0f, 1f)
        previewRenderJob?.cancel()
        previewRenderJob = viewModelScope.launch {
            if (!immediate) delay(55L)
            _uiState.update { it.copy(retroEdit = it.retroEdit.copy(isPreviewRendering = true)) }
            val rendered = withContext(Dispatchers.Default) {
                runCatching {
                    RetroFramePainter.renderPreviewFrame(
                        context = getApplication(),
                        source = source,
                        params = params,
                        progress01 = slideProgress,
                    )
                }.getOrNull()
            }
            if (rendered != null) {
                _uiState.update {
                    it.copy(
                        retroEdit = it.retroEdit.copy(
                            previewFrame = rendered,
                            isPreviewRendering = false,
                        ),
                    )
                }
            } else {
                _uiState.update { it.copy(retroEdit = it.retroEdit.copy(isPreviewRendering = false)) }
            }
        }
    }

    fun startRetroExport() {
        val edit = _uiState.value.retroEdit
        val meta = edit.selectedVideo ?: return
        val desiredName = edit.outputFileName.ifBlank {
            val base = meta.displayName.substringBeforeLast('.', missingDelimiterValue = meta.displayName)
            "${base}_retro_${edit.params.preset.id}.mp4"
        }
        val outputFile = ClipStorage.createUniqueOutputFile(getApplication(), desiredName)

        retroExportJob?.cancel()
        retroExportJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    retroEdit = it.retroEdit.copy(
                        isExporting = true,
                        progress = 0f,
                        statusLabel = "Preparing GL shader & overlay…",
                        exportedClip = null,
                    ),
                )
            }
            val res = retroExporter.export(
                inputUri = Uri.parse(meta.uriString),
                metadata = meta,
                params = edit.params,
                outputFile = outputFile,
                onProgress = { pct, label ->
                    _uiState.update {
                        it.copy(
                            retroEdit = it.retroEdit.copy(
                                progress = pct,
                                statusLabel = label,
                            ),
                        )
                    }
                },
                onLog = { line -> appendEditLog(line) },
            )
            res.onSuccess { clip ->
                appendEditLog("Export complete: ${clip.name} (${VideoMath.formatSizeMb(clip.sizeBytes)})")
                _uiState.update {
                    it.copy(
                        retroEdit = it.retroEdit.copy(
                            isExporting = false,
                            progress = 1f,
                            statusLabel = "Saved!",
                            exportedClip = clip,
                        ),
                        snackbarMessage = "Saved ${clip.name}",
                    )
                }
                refreshClips()
            }.onFailure { err ->
                if (err is InterruptedException || err.message?.contains("cancelled", ignoreCase = true) == true) {
                    appendEditLog("Retro export cancelled. Partial file deleted.")
                    _uiState.update {
                        it.copy(
                            retroEdit = it.retroEdit.copy(
                                isExporting = false,
                                progress = 0f,
                                statusLabel = "Cancelled",
                            ),
                            snackbarMessage = "Export cancelled",
                        )
                    }
                } else {
                    val msg = err.message ?: err::class.java.simpleName
                    appendEditLog("Export failed: $msg", isError = true)
                    _uiState.update {
                        it.copy(
                            retroEdit = it.retroEdit.copy(
                                isExporting = false,
                                progress = 0f,
                                statusLabel = "Failed",
                            ),
                            errorDialogMessage = msg,
                        )
                    }
                }
            }
        }
    }

    fun cancelRetroExport() {
        _uiState.update { it.copy(retroEdit = it.retroEdit.copy(statusLabel = "Cancelling…")) }
        retroExporter.cancel()
    }

    fun clearEditLogs() {
        _uiState.update { it.copy(retroEdit = it.retroEdit.copy(logs = emptyList())) }
    }

    private fun appendEditLog(message: String, isError: Boolean = false) {
        val entry = LogEntry(
            id = logIdGen.getAndIncrement(),
            timeLabel = timeFormat.format(Date()),
            message = message,
            isError = isError,
        )
        _uiState.update { state ->
            state.copy(
                retroEdit = state.retroEdit.copy(
                    logs = (state.retroEdit.logs + entry).takeLast(120),
                ),
            )
        }
    }

    // ---- Compressor Controls ----

    fun loadVideoForCompression(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    compressor = it.compressor.copy(
                        isLoadingMetadata = true,
                        resultSummary = null,
                    ),
                )
            }
            val result = VideoMetadataHelper.extractMetadata(getApplication(), uri)
            result.onSuccess { meta ->
                val defaultOut = VideoMath.defaultCompressedFileName(meta.displayName)
                val updated = _uiState.value.compressor.copy(
                    selectedVideo = meta,
                    isLoadingMetadata = false,
                    outputFileName = defaultOut,
                    resultSummary = null,
                )
                val withPlan = updated.copy(plan = computePlan(updated))
                _uiState.update { it.copy(compressor = withPlan) }
                appendCompressLog(
                    "Loaded: ${meta.displayName} (${VideoMath.formatDuration(meta.durationMs)}, " +
                        "${meta.effectiveWidth}×${meta.effectiveHeight}, ${meta.fps} fps, " +
                        "audio=${if (meta.hasAudio) "yes" else "no"}, ${VideoMath.formatSizeMb(meta.sizeBytes)})"
                )
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        compressor = it.compressor.copy(isLoadingMetadata = false),
                        errorDialogMessage = "Could not inspect video: ${err.message}",
                    )
                }
                appendCompressLog("Failed to inspect selected video: ${err.message}", isError = true)
            }
        }
    }

    fun sendClipToCompressor(clip: ClipItem) {
        selectTab(AppTab.COMPRESS)
        loadVideoForCompression(Uri.parse(clip.uriString))
    }

    fun updateCompressionMode(mode: CompressionMode) {
        _uiState.update { state ->
            val updated = state.compressor.copy(mode = mode, resultSummary = null)
            state.copy(compressor = updated.copy(plan = computePlan(updated)))
        }
    }

    fun updateCompressTargetMb(mb: Double) {
        val clamped = mb.coerceIn(1.0, 50.0)
        val rounded = kotlin.math.round(clamped * 2.0) / 2.0
        prefs.edit().putFloat(KEY_COMPRESS_TARGET_MB, rounded.toFloat()).apply()
        _uiState.update { state ->
            val updated = state.compressor.copy(
                targetMb = rounded,
                targetMbInput = formatMbInput(rounded),
                resultSummary = null,
            )
            state.copy(compressor = updated.copy(plan = computePlan(updated)))
        }
    }

    fun updateCompressTargetMbInput(raw: String) {
        val filtered = raw.filter { it.isDigit() || it == '.' }
        val parsed = filtered.toDoubleOrNull()
        _uiState.update { state ->
            val nextMb = if (parsed != null && parsed in 1.0..50.0) parsed else state.compressor.targetMb
            val updated = state.compressor.copy(
                targetMbInput = filtered,
                targetMb = nextMb,
                resultSummary = null,
            )
            state.copy(compressor = updated.copy(plan = computePlan(updated)))
        }
    }

    fun updateCompressPreset(preset: QualityPreset) {
        _uiState.update { state ->
            val updated = state.compressor.copy(qualityPreset = preset, resultSummary = null)
            state.copy(compressor = updated.copy(plan = computePlan(updated)))
        }
    }

    fun updateEncodingSpeed(speed: EncodingSpeed) {
        _uiState.update { state ->
            val updated = state.compressor.copy(encodingSpeed = speed, resultSummary = null)
            state.copy(compressor = updated.copy(plan = computePlan(updated)))
        }
    }

    fun updateOutputFileName(name: String) {
        _uiState.update { state ->
            state.copy(compressor = state.compressor.copy(outputFileName = name))
        }
    }

    fun startCompression() {
        val comp = _uiState.value.compressor
        val meta = comp.selectedVideo ?: return
        val plan = computePlan(comp) ?: return

        if (!plan.isValid) {
            val msg = plan.errorMessage ?: "Selected target size is too small for this video."
            appendCompressLog(msg, isError = true)
            _uiState.update { it.copy(errorDialogMessage = msg) }
            return
        }

        val desiredName = comp.outputFileName.ifBlank { VideoMath.defaultCompressedFileName(meta.displayName) }
        val outputFile = ClipStorage.createUniqueOutputFile(getApplication(), desiredName)

        compressJob?.cancel()
        compressJob = viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    compressor = state.compressor.copy(
                        isCompressing = true,
                        progress = 0f,
                        statusLabel = "Starting transcoder…",
                        resultSummary = null,
                        plan = plan,
                    ),
                )
            }
            appendCompressLog("Starting ${comp.mode.label} compression → ${outputFile.name}")
            appendCompressLog("Plan: ${plan.summaryLabel} (audio=${plan.audioKbps} kbps)")

            val result = compressorEngine.compress(
                inputUri = Uri.parse(meta.uriString),
                metadata = meta,
                initialPlan = plan,
                outputFile = outputFile,
                speed = comp.encodingSpeed,
                onProgress = { pct, label ->
                    _uiState.update { state ->
                        state.copy(
                            compressor = state.compressor.copy(
                                progress = pct,
                                statusLabel = label,
                            ),
                        )
                    }
                },
                onLog = { line -> appendCompressLog(line) },
            )

            result.onSuccess { summary ->
                appendCompressLog(
                    "Complete! ${VideoMath.formatSizeMb(summary.originalBytes)} → " +
                        "${VideoMath.formatSizeMb(summary.finalBytes)} (${summary.savedPercent}% saved, ${summary.codecUsed})"
                )
                _uiState.update { state ->
                    state.copy(
                        compressor = state.compressor.copy(
                            isCompressing = false,
                            progress = 1f,
                            statusLabel = "Saved ${summary.savedPercent}%",
                            resultSummary = summary,
                        ),
                        snackbarMessage = "Compressed to ${VideoMath.formatSizeMb(summary.finalBytes)}",
                    )
                }
                refreshClips()
            }.onFailure { err ->
                if (err is InterruptedException || err.message?.contains("cancelled", ignoreCase = true) == true) {
                    appendCompressLog("Compression cancelled. Partial file removed.")
                    _uiState.update { state ->
                        state.copy(
                            compressor = state.compressor.copy(
                                isCompressing = false,
                                progress = 0f,
                                statusLabel = "Cancelled",
                            ),
                            snackbarMessage = "Compression cancelled",
                        )
                    }
                } else {
                    val msg = err.message ?: err::class.java.simpleName
                    appendCompressLog("Compression error: $msg", isError = true)
                    _uiState.update { state ->
                        state.copy(
                            compressor = state.compressor.copy(
                                isCompressing = false,
                                progress = 0f,
                                statusLabel = "Failed",
                            ),
                            errorDialogMessage = msg,
                        )
                    }
                }
            }
        }
    }

    fun cancelCompression() {
        _uiState.update { state ->
            state.copy(compressor = state.compressor.copy(statusLabel = "Cancelling…"))
        }
        compressorEngine.cancel()
    }

    fun clearCompressLogs() {
        _uiState.update { it.copy(compressor = it.compressor.copy(logs = emptyList())) }
    }

    private fun appendCompressLog(message: String, isError: Boolean = false) {
        val entry = LogEntry(
            id = logIdGen.getAndIncrement(),
            timeLabel = timeFormat.format(Date()),
            message = message,
            isError = isError,
        )
        _uiState.update { state ->
            state.copy(
                compressor = state.compressor.copy(
                    logs = (state.compressor.logs + entry).takeLast(120),
                ),
            )
        }
    }

    private fun computePlan(comp: CompressorUiState): CompressionPlan? {
        val meta = comp.selectedVideo ?: return null
        return when (comp.mode) {
            CompressionMode.TARGET_SIZE -> VideoMath.buildTargetSizePlan(
                metadata = meta,
                targetMb = comp.targetMb,
                speed = comp.encodingSpeed,
            )
            CompressionMode.ORIGINAL_SMALL -> VideoMath.buildOriginalLookPlan(
                metadata = meta,
                hevcSupported = comp.hevcSupported,
            )
            CompressionMode.QUALITY_PRESET -> VideoMath.buildQualityPresetPlan(
                metadata = meta,
                preset = comp.qualityPreset,
            )
        }
    }

    // ---- Library Controls ----

    fun setLibraryFilter(filter: LibraryFilter) {
        _uiState.update { it.copy(libraryFilter = filter) }
    }

    fun refreshClips() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingClips = true) }
            val loaded = ClipStorage.listClips(getApplication())
            _uiState.update { it.copy(clips = loaded, isLoadingClips = false) }
        }
    }

    fun playClip(clip: ClipItem) {
        _uiState.update { it.copy(playingClip = clip) }
    }

    fun closePlayer() {
        _uiState.update { it.copy(playingClip = null) }
    }

    fun deleteClip(clip: ClipItem) {
        viewModelScope.launch {
            val ok = ClipStorage.deleteClip(clip)
            if (ok) {
                if (_uiState.value.playingClip?.id == clip.id) {
                    closePlayer()
                }
                refreshClips()
                _uiState.update { it.copy(snackbarMessage = "Deleted ${clip.name}") }
            } else {
                _uiState.update { it.copy(errorDialogMessage = "Could not delete ${clip.name}") }
            }
        }
    }

    fun exportClipToMovies(clip: ClipItem) {
        viewModelScope.launch {
            val result = ClipStorage.exportToMovies(getApplication(), clip)
            result.onSuccess {
                _uiState.update { it.copy(snackbarMessage = "Saved to Movies/ClipShrink") }
            }.onFailure { err ->
                _uiState.update { it.copy(errorDialogMessage = "Export failed: ${err.message}") }
            }
        }
    }

    fun shareClip(clip: ClipItem) {
        runCatching { ClipStorage.shareClip(getApplication(), clip) }
            .onFailure { err ->
                _uiState.update { it.copy(errorDialogMessage = "Share failed: ${err.message}") }
            }
    }

    fun filteredClips(): List<ClipItem> {
        val state = _uiState.value
        return when (state.libraryFilter) {
            LibraryFilter.ALL -> state.clips
            LibraryFilter.RECORDED -> state.clips.filter { it.kind == ClipKind.RECORDED }
            LibraryFilter.EDITED -> state.clips.filter { it.kind == ClipKind.EDITED }
            LibraryFilter.COMPRESSED -> state.clips.filter { it.kind == ClipKind.COMPRESSED }
        }
    }

    override fun onCleared() {
        compressorEngine.cancel()
        retroExporter.cancel()
        scrubLoadJob?.cancel()
        previewRenderJob?.cancel()
        VideoMetadataHelper.clearThumbnailCache()
        super.onCleared()
    }

    private fun formatMbInput(value: Double): String {
        return if (value % 1.0 == 0.0) value.toInt().toString() else "%.1f".format(Locale.US, value)
    }

    companion object {
        private const val KEY_DARK_THEME = "dark_theme"
        private const val KEY_REC_PRESET = "rec_preset"
        private const val KEY_REC_FPS = "rec_fps"
        private const val KEY_REC_AUDIO = "rec_audio"
        private const val KEY_REC_SMALL_LOOK = "rec_small_look"
        private const val KEY_REC_AUTO_COMPRESS = "rec_auto_compress"
        private const val KEY_REC_TARGET_MB = "rec_target_mb"
        private const val KEY_REC_KEEP_RAW = "rec_keep_raw"
        private const val KEY_COMPRESS_TARGET_MB = "compress_target_mb"
    }
}
