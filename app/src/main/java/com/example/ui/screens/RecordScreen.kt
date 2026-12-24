package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.VideoMath
import com.example.model.QualityPreset
import com.example.model.RecordStatus
import com.example.model.RecorderConfig
import com.example.service.LiveRecorderState
import com.example.ui.components.QualityPresetGrid
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioBadge
import com.example.ui.components.StudioLogCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import java.util.Locale

private val FPS_OPTIONS = listOf(15, 24, 30, 60)

@Composable
fun RecordScreen(
    config: RecorderConfig,
    liveState: LiveRecorderState,
    hevcSupported: Boolean,
    onStartClick: () -> Unit,
    onStopClick: () -> Unit,
    onPauseToggle: () -> Unit,
    onCancelClick: () -> Unit,
    onPresetSelect: (QualityPreset) -> Unit,
    onFpsSelect: (Int) -> Unit,
    onAudioToggle: (Boolean) -> Unit,
    onSmallLookToggle: (Boolean) -> Unit,
    onAutoCompressToggle: (Boolean) -> Unit,
    onTargetMbChange: (Double) -> Unit,
    onKeepOriginalToggle: (Boolean) -> Unit,
    onClearLogs: () -> Unit,
    onLogCopied: () -> Unit,
) {
    val isLive = liveState.status == RecordStatus.RECORDING || liveState.status == RecordStatus.PAUSED
    val isBusy = isLive || liveState.status == RecordStatus.POST_PROCESSING
    val controlsEnabled = !isBusy

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
        ) {
            item {
                RecordHeroCard(
                    config = config,
                    liveState = liveState,
                    onStartClick = onStartClick,
                    onStopClick = onStopClick,
                    onPauseToggle = onPauseToggle,
                    onCancelClick = onCancelClick,
                )
            }

            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(16.dp),
                    ) {
                        SectionHeader(
                            title = stringResource(R.string.record_quality_label),
                            subtitle = stringResource(R.string.record_no_upscale_note),
                        )

                        QualityPresetGrid(
                            selectedPreset = config.qualityPreset,
                            onSelect = onPresetSelect,
                            accentColor = MaterialTheme.colorScheme.primary,
                            enabled = controlsEnabled,
                            testTagPrefix = "rec_preset",
                        )

                        Spacer(Modifier.height(2.dp))

                        Text(
                            text = stringResource(R.string.record_fps_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            FPS_OPTIONS.forEach { fps ->
                                val selected = config.fps == fps
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainer
                                    },
                                    border = BorderStroke(
                                        if (selected) 1.5.dp else 1.dp,
                                        if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        },
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("rec_fps_$fps")
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(enabled = controlsEnabled) { onFpsSelect(fps) },
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "$fps fps",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(vertical = 8.dp),
                    ) {
                        StudioToggleRow(
                            icon = Icons.Rounded.Mic,
                            iconTint = MaterialTheme.colorScheme.primary,
                            title = stringResource(R.string.record_audio_title),
                            subtitle = stringResource(R.string.record_audio_subtitle),
                            checked = config.recordAudio,
                            enabled = controlsEnabled,
                            onCheckedChange = onAudioToggle,
                            testTag = "rec_audio_switch",
                        )

                        StudioToggleRow(
                            icon = Icons.Rounded.HighQuality,
                            iconTint = MaterialTheme.colorScheme.secondary,
                            title = stringResource(R.string.record_small_look_title),
                            subtitle = if (hevcSupported) {
                                "Hardware HEVC (H.265) available on this device"
                            } else {
                                "Will fall back to efficient H.264 automatically"
                            },
                            checked = config.smallFileOriginalLook,
                            enabled = controlsEnabled,
                            onCheckedChange = onSmallLookToggle,
                            testTag = "rec_small_look_switch",
                        )

                        StudioToggleRow(
                            icon = Icons.Rounded.Compress,
                            iconTint = MaterialTheme.colorScheme.secondary,
                            title = stringResource(R.string.record_auto_compress_title),
                            subtitle = stringResource(R.string.record_auto_compress_subtitle),
                            checked = config.compressAfterRecording,
                            enabled = controlsEnabled,
                            onCheckedChange = onAutoCompressToggle,
                            testTag = "rec_auto_compress_switch",
                        )

                        AnimatedVisibility(visible = config.compressAfterRecording) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .padding(12.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.record_target_mb_label,
                                            formatCompactMb(config.compressTargetMb),
                                        ),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = { onTargetMbChange(config.compressTargetMb - 1.0) },
                                        enabled = controlsEnabled && config.compressTargetMb > 1.0,
                                        modifier = Modifier.testTag("rec_target_minus"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Remove,
                                            contentDescription = "Decrease target MB",
                                        )
                                    }
                                    IconButton(
                                        onClick = { onTargetMbChange(config.compressTargetMb + 1.0) },
                                        enabled = controlsEnabled && config.compressTargetMb < 50.0,
                                        modifier = Modifier.testTag("rec_target_plus"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "Increase target MB",
                                        )
                                    }
                                }
                                Slider(
                                    value = config.compressTargetMb.toFloat(),
                                    onValueChange = { onTargetMbChange(it.toDouble()) },
                                    valueRange = 1f..50f,
                                    enabled = controlsEnabled,
                                    colors = SliderDefaults.colors(
                                        thumbColor = MaterialTheme.colorScheme.secondary,
                                        activeTrackColor = MaterialTheme.colorScheme.secondary,
                                    ),
                                    modifier = Modifier.testTag("rec_target_slider"),
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(enabled = controlsEnabled) {
                                            onKeepOriginalToggle(!config.keepOriginalAfterCompress)
                                        },
                                ) {
                                    Checkbox(
                                        checked = config.keepOriginalAfterCompress,
                                        onCheckedChange = if (controlsEnabled) onKeepOriginalToggle else null,
                                        modifier = Modifier.testTag("rec_keep_original_checkbox"),
                                    )
                                    Text(
                                        text = stringResource(R.string.record_keep_original_title),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                StudioLogCard(
                    title = stringResource(R.string.record_log_title),
                    logs = liveState.logs,
                    onClear = onClearLogs,
                    onCopied = onLogCopied,
                    testTagPrefix = "rec",
                    initiallyExpanded = true,
                )
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun RecordHeroCard(
    config: RecorderConfig,
    liveState: LiveRecorderState,
    onStartClick: () -> Unit,
    onStopClick: () -> Unit,
    onPauseToggle: () -> Unit,
    onCancelClick: () -> Unit,
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val isRecording = liveState.status == RecordStatus.RECORDING
    val isPaused = liveState.status == RecordStatus.PAUSED
    val isProcessing = liveState.status == RecordStatus.POST_PROCESSING
    val isLive = isRecording || isPaused

    val pulseTransition = rememberInfiniteTransition(label = "rec_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_scale",
    )

    val statusText = when (liveState.status) {
        RecordStatus.IDLE -> stringResource(R.string.record_status_idle)
        RecordStatus.RECORDING -> stringResource(R.string.record_status_recording)
        RecordStatus.PAUSED -> stringResource(R.string.record_status_paused)
        RecordStatus.POST_PROCESSING -> stringResource(R.string.record_status_post_processing)
    }

    val statusColor = when (liveState.status) {
        RecordStatus.RECORDING -> primary
        RecordStatus.PAUSED -> MaterialTheme.colorScheme.tertiary
        RecordStatus.POST_PROCESSING -> secondary
        RecordStatus.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val glowColor = when (liveState.status) {
        RecordStatus.RECORDING -> primary.copy(alpha = 0.22f)
        RecordStatus.POST_PROCESSING -> secondary.copy(alpha = 0.20f)
        else -> primary.copy(alpha = 0.09f)
    }

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (isRecording) primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.radialGradient(
                        colors = listOf(glowColor, Color.Transparent),
                        radius = 520f,
                    ),
                )
                .padding(horizontal = 20.dp, vertical = 22.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StudioBadge(
                        text = statusText.uppercase(Locale.US),
                        containerColor = statusColor.copy(alpha = 0.16f),
                        contentColor = statusColor,
                    )
                    StudioBadge(
                        text = "${config.qualityPreset.shortLabel} · ${config.fps}fps",
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (config.recordAudio) {
                        StudioBadge(
                            text = "MIC",
                            containerColor = secondary.copy(alpha = 0.15f),
                            contentColor = secondary,
                        )
                    }
                }

                Text(
                    text = VideoMath.formatDuration(liveState.elapsedMs),
                    fontFamily = SpaceGroteskFontFamily,
                    style = MaterialTheme.typography.displayLarge,
                    color = if (isRecording) primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("record_timer_text"),
                )

                Text(
                    text = if (isLive && liveState.activeSpecLabel.isNotBlank()) {
                        liveState.activeSpecLabel
                    } else {
                        "MP4 H.264 · ~${config.qualityPreset.recordVideoKbps} kbps · ${if (config.compressAfterRecording) "Auto-shrink ${formatCompactMb(config.compressTargetMb)} MB" else if (config.smallFileOriginalLook) "HEVC post-shrink" else "Direct save"}"
                    },
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(Modifier.height(4.dp))

                if (isProcessing) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        LinearProgressIndicator(
                            progress = { liveState.postProcessProgress.coerceIn(0f, 1f) },
                            color = secondary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                        )
                        Text(
                            text = liveState.postProcessLabel.ifBlank { "Optimizing recording…" },
                            style = MaterialTheme.typography.bodySmall,
                            color = secondary,
                        )
                    }
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isLive) {
                            FilledTonalButton(
                                onClick = onPauseToggle,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("record_pause_button"),
                            ) {
                                Icon(
                                    imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                    contentDescription = if (isPaused) "Resume recording" else "Pause recording",
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isPaused) stringResource(R.string.record_resume) else stringResource(R.string.record_pause),
                                )
                            }
                        }

                        // Primary tactile Record / Stop button
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(98.dp),
                        ) {
                            if (isRecording) {
                                Box(
                                    modifier = Modifier
                                        .size(88.dp)
                                        .scale(pulseScale)
                                        .clip(CircleShape)
                                        .background(primary.copy(alpha = 0.25f)),
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = if (isLive) MaterialTheme.colorScheme.surfaceContainerHigh else primary,
                                border = BorderStroke(
                                    3.dp,
                                    if (isLive) primary else primary.copy(alpha = 0.4f),
                                ),
                                modifier = Modifier
                                    .size(84.dp)
                                    .testTag(if (isLive) "record_stop_button" else "record_start_button")
                                    .clip(CircleShape)
                                    .clickable { if (isLive) onStopClick() else onStartClick() },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (isLive) {
                                        Icon(
                                            imageVector = Icons.Rounded.Stop,
                                            contentDescription = "Stop recording",
                                            tint = primary,
                                            modifier = Modifier.size(38.dp),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.FiberManualRecord,
                                            contentDescription = "Start recording",
                                            tint = Color.White,
                                            modifier = Modifier.size(38.dp),
                                        )
                                    }
                                }
                            }
                        }

                        if (isLive) {
                            FilledTonalButton(
                                onClick = onCancelClick,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("record_cancel_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Cancel and discard recording",
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(text = stringResource(R.string.record_cancel))
                            }
                        }
                    }

                    Text(
                        text = if (isLive) "Stop saves MP4 · Cancel discards recording" else "Tap to start full-screen capture",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioToggleRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconTint.copy(alpha = 0.14f)),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = if (enabled) onCheckedChange else null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = iconTint,
            ),
            modifier = Modifier.testTag(testTag),
        )
    }
}

private fun formatCompactMb(mb: Double): String {
    return if (mb % 1.0 == 0.0) mb.toInt().toString() else "%.1f".format(Locale.US, mb)
}
