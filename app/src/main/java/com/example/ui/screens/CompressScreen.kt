package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.VideoMath
import com.example.model.ClipItem
import com.example.model.CompressionMode
import com.example.model.CompressionPlan
import com.example.model.CompressionResultSummary
import com.example.model.EncodingSpeed
import com.example.model.QualityPreset
import com.example.ui.CompressorUiState
import com.example.ui.components.QualityPresetGrid
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioBadge
import com.example.ui.components.StudioLogCard
import com.example.ui.components.VideoThumbnailBox
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily

private val QUICK_TARGET_MBS = listOf(2.0, 5.0, 10.0, 25.0, 50.0)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompressScreen(
    state: CompressorUiState,
    onVideoPicked: (android.net.Uri) -> Unit,
    onModeSelect: (CompressionMode) -> Unit,
    onTargetMbChange: (Double) -> Unit,
    onTargetMbInput: (String) -> Unit,
    onPresetSelect: (QualityPreset) -> Unit,
    onSpeedSelect: (EncodingSpeed) -> Unit,
    onOutputNameChange: (String) -> Unit,
    onStartCompress: () -> Unit,
    onCancelCompress: () -> Unit,
    onPlayClip: (ClipItem) -> Unit,
    onShareClip: (ClipItem) -> Unit,
    onClearLogs: () -> Unit,
    onLogCopied: () -> Unit,
) {
    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> uri?.let(onVideoPicked) },
    )

    val secondary = MaterialTheme.colorScheme.secondary
    val controlsEnabled = !state.isCompressing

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
            // Source video picker card
            item {
                val meta = state.selectedVideo
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (meta != null) secondary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(secondary.copy(alpha = 0.14f), Color.Transparent),
                                    radius = 520f,
                                ),
                            )
                            .padding(16.dp),
                    ) {
                        when {
                            state.isLoadingMetadata -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 18.dp),
                                ) {
                                    CircularProgressIndicator(
                                        color = secondary,
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(28.dp),
                                    )
                                    Text(
                                        text = "Inspecting video stream…",
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                }
                            }

                            meta == null -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 14.dp),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(secondary.copy(alpha = 0.15f)),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.VideoLibrary,
                                            contentDescription = null,
                                            tint = secondary,
                                            modifier = Modifier.size(28.dp),
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.compress_empty_title),
                                        style = MaterialTheme.typography.titleLarge,
                                    )
                                    Text(
                                        text = stringResource(R.string.compress_empty_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Button(
                                        onClick = {
                                            videoPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = secondary,
                                            contentColor = MaterialTheme.colorScheme.onSecondary,
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("compress_pick_video_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.FolderOpen,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(stringResource(R.string.compress_pick_video))
                                    }
                                }
                            }

                            else -> {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        VideoThumbnailBox(
                                            uriString = meta.uriString,
                                            modifier = Modifier.size(width = 96.dp, height = 72.dp),
                                        )
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Text(
                                                text = meta.displayName,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = VideoMath.formatSizeMb(meta.sizeBytes),
                                                fontFamily = SpaceGroteskFontFamily,
                                                style = MaterialTheme.typography.titleLarge,
                                                color = secondary,
                                            )
                                        }
                                        FilledTonalButton(
                                            onClick = {
                                                videoPicker.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                                                )
                                            },
                                            enabled = controlsEnabled,
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("compress_change_video_button"),
                                        ) {
                                            Text(stringResource(R.string.compress_change_video))
                                        }
                                    }

                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        StudioBadge(
                                            text = VideoMath.formatDuration(meta.durationMs),
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            contentColor = MaterialTheme.colorScheme.onSurface,
                                        )
                                        StudioBadge(
                                            text = "${meta.effectiveWidth}×${meta.effectiveHeight}",
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            contentColor = MaterialTheme.colorScheme.onSurface,
                                        )
                                        StudioBadge(
                                            text = "${meta.fps} fps",
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            contentColor = MaterialTheme.colorScheme.onSurface,
                                        )
                                        StudioBadge(
                                            text = if (meta.hasAudio) "Audio: Yes" else "Audio: No",
                                            containerColor = if (meta.hasAudio) {
                                                secondary.copy(alpha = 0.14f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            },
                                            contentColor = if (meta.hasAudio) {
                                                secondary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Mode selector + controls
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(16.dp),
                    ) {
                        SectionHeader(title = "Compression Mode")

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .padding(4.dp),
                        ) {
                            CompressionMode.entries.forEach { mode ->
                                val selected = state.mode == mode
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) secondary else Color.Transparent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("compress_mode_${mode.name.lowercase()}")
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(enabled = controlsEnabled) { onModeSelect(mode) },
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 4.dp),
                                    ) {
                                        Text(
                                            text = mode.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onSecondary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }

                        when (state.mode) {
                            CompressionMode.TARGET_SIZE -> {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        OutlinedTextField(
                                            value = state.targetMbInput,
                                            onValueChange = onTargetMbInput,
                                            label = { Text("Target MB (1–50)") },
                                            suffix = { Text("MB") },
                                            singleLine = true,
                                            enabled = controlsEnabled,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("compress_target_input"),
                                        )
                                        IconButton(
                                            onClick = { onTargetMbChange(state.targetMb - 0.5) },
                                            enabled = controlsEnabled && state.targetMb > 1.0,
                                            modifier = Modifier.testTag("compress_target_minus"),
                                        ) {
                                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease 0.5 MB")
                                        }
                                        IconButton(
                                            onClick = { onTargetMbChange(state.targetMb + 0.5) },
                                            enabled = controlsEnabled && state.targetMb < 50.0,
                                            modifier = Modifier.testTag("compress_target_plus"),
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = "Increase 0.5 MB")
                                        }
                                    }

                                    Slider(
                                        value = state.targetMb.toFloat().coerceIn(1f, 50f),
                                        onValueChange = { onTargetMbChange(it.toDouble()) },
                                        valueRange = 1f..50f,
                                        enabled = controlsEnabled,
                                        colors = SliderDefaults.colors(
                                            thumbColor = secondary,
                                            activeTrackColor = secondary,
                                        ),
                                        modifier = Modifier.testTag("compress_target_slider"),
                                    )

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        QUICK_TARGET_MBS.forEach { mb ->
                                            val isSelected = kotlin.math.abs(state.targetMb - mb) < 0.05
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (isSelected) {
                                                    secondary.copy(alpha = 0.18f)
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceContainer
                                                },
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (isSelected) secondary else MaterialTheme.colorScheme.outlineVariant,
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable(enabled = controlsEnabled) { onTargetMbChange(mb) },
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = "${mb.toInt()}M",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = if (isSelected) secondary else MaterialTheme.colorScheme.onSurface,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            CompressionMode.ORIGINAL_SMALL -> {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = secondary.copy(alpha = 0.10f),
                                    border = BorderStroke(1.dp, secondary.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.Top,
                                        modifier = Modifier.padding(14.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = secondary,
                                            modifier = Modifier.size(22.dp),
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            StudioBadge(
                                                text = if (state.hevcSupported) "HEVC (H.265) READY" else "H.264 FALLBACK",
                                                containerColor = secondary.copy(alpha = 0.2f),
                                                contentColor = secondary,
                                            )
                                            Text(
                                                text = stringResource(R.string.compress_original_look_desc),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                }
                            }

                            CompressionMode.QUALITY_PRESET -> {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = stringResource(R.string.compress_preset_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    QualityPresetGrid(
                                        selectedPreset = state.qualityPreset,
                                        onSelect = onPresetSelect,
                                        accentColor = secondary,
                                        enabled = controlsEnabled,
                                        testTagPrefix = "cmp_preset",
                                    )
                                }
                            }
                        }

                        // Speed selector
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.compress_speed_label),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                EncodingSpeed.entries.forEach { speed ->
                                    val selected = state.encodingSpeed == speed
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) {
                                            secondary.copy(alpha = 0.16f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainer
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) secondary else MaterialTheme.colorScheme.outlineVariant,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable(enabled = controlsEnabled) { onSpeedSelect(speed) },
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = speed.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) secondary else MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (state.selectedVideo != null) {
                            OutlinedTextField(
                                value = state.outputFileName,
                                onValueChange = onOutputNameChange,
                                label = { Text(stringResource(R.string.compress_output_name_label)) },
                                singleLine = true,
                                enabled = controlsEnabled,
                                supportingText = { Text("Spaces and Unicode / Gujarati filenames supported") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("compress_output_name_input"),
                            )
                        }
                    }
                }
            }

            // Live Bitrate & Scale Plan Card
            val plan = state.plan
            if (plan != null) {
                item {
                    CompressionPlanCard(
                        plan = plan,
                        onApplySuggestedMb = { suggested -> onTargetMbChange(suggested) },
                    )
                }
            }

            // Action button OR live progress card
            item {
                AnimatedVisibility(visible = state.isCompressing) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.5.dp, secondary.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(16.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = state.statusLabel.ifBlank { "Compressing…" },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = secondary,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "${(state.progress * 100).toInt()}%",
                                    fontFamily = SpaceGroteskFontFamily,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = secondary,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { state.progress.coerceIn(0f, 1f) },
                                color = secondary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(5.dp)),
                            )
                            OutlinedButton(
                                onClick = onCancelCompress,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("compress_cancel_button"),
                            ) {
                                Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.compress_cancel))
                            }
                        }
                    }
                }

                if (!state.isCompressing) {
                    Button(
                        onClick = onStartCompress,
                        enabled = state.selectedVideo != null && (plan?.isValid == true),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary,
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("compress_start_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Compress,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.compress_start),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }

            // Completion celebration card
            val result = state.resultSummary
            if (result != null && !state.isCompressing) {
                item {
                    CompressionResultCard(
                        summary = result,
                        onPlay = { onPlayClip(result.outputClip) },
                        onShare = { onShareClip(result.outputClip) },
                    )
                }
            }

            // Transcoder log console
            item {
                StudioLogCard(
                    title = stringResource(R.string.compress_log_title),
                    logs = state.logs,
                    onClear = onClearLogs,
                    onCopied = onLogCopied,
                    testTagPrefix = "cmp",
                    initiallyExpanded = true,
                )
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun CompressionPlanCard(
    plan: CompressionPlan,
    onApplySuggestedMb: (Double) -> Unit,
) {
    val accent = if (plan.isValid) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (plan.isValid) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
        },
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!plan.isValid) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.compress_plan_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = accent,
                    modifier = Modifier.weight(1f),
                )
                StudioBadge(
                    text = plan.codecLabel,
                    containerColor = accent.copy(alpha = 0.16f),
                    contentColor = accent,
                )
            }

            if (plan.isValid) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    PlanMetricTile(
                        label = "Resolution",
                        value = "${plan.outputWidth}×${plan.outputHeight}",
                        modifier = Modifier.weight(1f),
                    )
                    PlanMetricTile(
                        label = "FPS",
                        value = "${plan.targetFps} fps",
                        modifier = Modifier.weight(0.7f),
                    )
                    PlanMetricTile(
                        label = "Video",
                        value = "${plan.videoKbps}k",
                        modifier = Modifier.weight(0.8f),
                    )
                    PlanMetricTile(
                        label = "Audio",
                        value = if (plan.audioKbps > 0) "${plan.audioKbps}k" else "Off",
                        modifier = Modifier.weight(0.7f),
                    )
                }
                Text(
                    text = "Total budget: ${plan.totalKbps} kbps · 95% container headroom · Auto-retries if over target",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = plan.errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                plan.minSuggestedMb?.let { suggested ->
                    FilledTonalButton(
                        onClick = { onApplySuggestedMb(suggested) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Use suggested ${"%.1f".format(suggested)} MB")
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Text(
            text = value,
            fontFamily = SpaceGroteskFontFamily,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun CompressionResultCard(
    summary: CompressionResultSummary,
    onPlay: () -> Unit,
    onShare: () -> Unit,
) {
    val secondary = MaterialTheme.colorScheme.secondary
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = secondary.copy(alpha = 0.12f),
        border = BorderStroke(1.5.dp, secondary.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("compress_result_card"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = secondary,
                    modifier = Modifier.size(26.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (summary.savedPercent >= 0) {
                            "${summary.savedPercent}% smaller!"
                        } else {
                            "Compression complete"
                        },
                        fontFamily = SpaceGroteskFontFamily,
                        style = MaterialTheme.typography.titleLarge,
                        color = secondary,
                    )
                    Text(
                        text = "${VideoMath.formatSizeMb(summary.originalBytes)} → ${VideoMath.formatSizeMb(summary.finalBytes)} · ${summary.codecUsed} · ${summary.outputClip.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Button(
                    onClick = onPlay,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("compress_result_play"),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Play")
                }
                OutlinedButton(
                    onClick = onShare,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("compress_result_share"),
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share")
                }
            }
        }
    }
}
