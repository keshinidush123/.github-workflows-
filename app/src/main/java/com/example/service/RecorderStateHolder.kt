package com.example.service

import com.example.model.ClipItem
import com.example.model.LogEntry
import com.example.model.RecordStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

data class LiveRecorderState(
    val status: RecordStatus = RecordStatus.IDLE,
    val elapsedMs: Long = 0L,
    val postProcessProgress: Float = 0f,
    val postProcessLabel: String = "",
    val activeSpecLabel: String = "",
    val lastCompletedClip: ClipItem? = null,
    val lastError: String? = null,
    val logs: List<LogEntry> = emptyList(),
)

object RecorderStateHolder {
    private val logIdGen = AtomicLong(1L)
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    private val _state = MutableStateFlow(LiveRecorderState())
    val state: StateFlow<LiveRecorderState> = _state.asStateFlow()

    fun updateStatus(status: RecordStatus, specLabel: String? = null) {
        _state.update {
            it.copy(
                status = status,
                activeSpecLabel = specLabel ?: it.activeSpecLabel,
                postProcessProgress = if (status == RecordStatus.IDLE) 0f else it.postProcessProgress,
                postProcessLabel = if (status == RecordStatus.IDLE) "" else it.postProcessLabel,
            )
        }
    }

    fun updateElapsed(elapsedMs: Long) {
        _state.update { it.copy(elapsedMs = elapsedMs) }
    }

    fun updatePostProcess(progress: Float, label: String) {
        _state.update {
            it.copy(
                status = RecordStatus.POST_PROCESSING,
                postProcessProgress = progress.coerceIn(0f, 1f),
                postProcessLabel = label,
            )
        }
    }

    fun setCompletedClip(clip: ClipItem) {
        _state.update { it.copy(lastCompletedClip = clip, status = RecordStatus.IDLE) }
    }

    fun setError(message: String?) {
        _state.update { it.copy(lastError = message) }
    }

    fun appendLog(message: String, isError: Boolean = false) {
        val entry = LogEntry(
            id = logIdGen.getAndIncrement(),
            timeLabel = timeFormat.format(Date()),
            message = message,
            isError = isError,
        )
        _state.update { current ->
            current.copy(logs = (current.logs + entry).takeLast(120))
        }
    }

    fun clearLogs() {
        _state.update { it.copy(logs = emptyList()) }
    }
}
