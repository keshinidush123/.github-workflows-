package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.VideoMath
import com.example.model.AspectFormat
import com.example.model.ClipItem
import com.example.model.NeonFrameStyle
import com.example.model.RetroEditParams
import com.example.model.RetroPreset
import com.example.model.SlideMotion
import com.example.model.SubtitlePosition
import com.example.ui.RetroEditUiState
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioLogCard
import com.example.ui.theme.SpaceGroteskFontFamily

internal val RETRO_PINK = Color(0xFFFF3B9A)
internal val RETRO_CYAN = Color(0xFF00E5FF)
internal val RETRO_YELLOW = Color(0xFFFFE600)
internal val RETRO_GREEN = Color(0xFF35FF8B)

private val SUBTITLE_PALETTE = listOf(
    0xFFFFFFFF.toInt() to "White",
    0xFFFFE600.toInt() to "Yellow",
    0xFF00E5FF.toInt() to "Cyan",
    0xFFFF3B9A.toInt() to "Pink",
    0xFF35FF8B.toInt() to "Green",
    0xFFFF9F43.toInt() to "Orange",
)

@Composable
internal fun PresetsToolPanel(
    params: RetroEditParams,
    controlsEnabled: Boolean,
    onPresetSelect: (RetroPreset) -> Unit,
) {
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
                title = stringResource(R.string.edit_presets_label),
                subtitle = "Switch style anytime while keeping your rotate, move, slide & trim",
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                RetroPreset.selectablePresets.forEach { preset ->
                    val selected = params.preset == preset
                    val accent = presetAccentColor(preset)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) accent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            if (selected) 1.5.dp else 1.dp,
                            if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .widthIn(min = 128.dp)
                            .heightIn(min = 64.dp)
                            .testTag("edit_preset_${preset.id}")
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = controlsEnabled) { onPresetSelect(preset) },
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(accent),
                                )
                                Text(
                                    text = preset.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                            }
                            Text(
                                text = preset.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TransformToolPanel(
    params: RetroEditParams,
    controlsEnabled: Boolean,
    onParamsChange: (RetroEditParams) -> Unit,
    onRotateBy: (Float) -> Unit,
    onFlipH: () -> Unit,
    onFlipV: () -> Unit,
    onResetTransform: () -> Unit,
) {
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.OpenWith,
                    contentDescription = null,
                    tint = RETRO_CYAN,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Rotate, Move & Zoom",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Tip: Drag, pinch & twist directly on the preview",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledTonalButton(
                    onClick = onResetTransform,
                    enabled = controlsEnabled && params.hasTransform(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("edit_reset_transform_btn"),
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reset")
                }
            }

            // Quick rotate & flip actions
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                TransformActionChip(
                    icon = Icons.AutoMirrored.Rounded.RotateLeft,
                    label = "-90°",
                    active = false,
                    enabled = controlsEnabled,
                    testTag = "edit_rotate_left",
                    onClick = { onRotateBy(-90f) },
                )
                TransformActionChip(
                    icon = Icons.AutoMirrored.Rounded.RotateRight,
                    label = "+90°",
                    active = false,
                    enabled = controlsEnabled,
                    testTag = "edit_rotate_right",
                    onClick = { onRotateBy(90f) },
                )
                TransformActionChip(
                    icon = Icons.AutoMirrored.Rounded.RotateRight,
                    label = "180°",
                    active = false,
                    enabled = controlsEnabled,
                    testTag = "edit_rotate_180",
                    onClick = { onRotateBy(180f) },
                )
                TransformActionChip(
                    icon = Icons.Rounded.Flip,
                    label = "Flip H",
                    active = params.flipHorizontal,
                    enabled = controlsEnabled,
                    testTag = "edit_flip_h",
                    onClick = onFlipH,
                )
                TransformActionChip(
                    icon = Icons.Rounded.Flip,
                    label = "Flip V",
                    active = params.flipVertical,
                    enabled = controlsEnabled,
                    testTag = "edit_flip_v",
                    onClick = onFlipV,
                )
            }

            // Aspect Ratio Format selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AspectRatio,
                        contentDescription = null,
                        tint = RETRO_PINK,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Canvas Ratio",
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    AspectFormat.entries.forEach { fmt ->
                        val selected = params.aspectFormat == fmt
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) RETRO_CYAN.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                if (selected) 1.5.dp else 1.dp,
                                if (selected) RETRO_CYAN else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .widthIn(min = 66.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = controlsEnabled) {
                                    onParamsChange(params.copy(aspectFormat = fmt))
                                }
                                .testTag("edit_aspect_${fmt.name.lowercase()}"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp),
                            ) {
                                Text(
                                    text = fmt.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) RETRO_CYAN else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            // Fine sliders
            FxSliderRow(
                label = "Rotate Angle",
                valueText = "${params.rotationDegrees.toInt()}°",
                value = params.rotationDegrees,
                valueRange = -180f..180f,
                accent = RETRO_CYAN,
                enabled = controlsEnabled,
                onValueChange = { onParamsChange(params.copy(rotationDegrees = it)) },
            )
            FxSliderRow(
                label = "Zoom / Scale",
                valueText = "%.2f×".format(params.zoomScale),
                value = params.zoomScale,
                valueRange = 0.5f..3.0f,
                accent = RETRO_PINK,
                enabled = controlsEnabled,
                onValueChange = { onParamsChange(params.copy(zoomScale = it)) },
            )
            FxSliderRow(
                label = "Move X (Left ↔ Right)",
                valueText = "${(params.panX * 100).toInt()}%",
                value = params.panX,
                valueRange = -1.0f..1.0f,
                accent = RETRO_YELLOW,
                enabled = controlsEnabled,
                onValueChange = { onParamsChange(params.copy(panX = it)) },
            )
            FxSliderRow(
                label = "Move Y (Up ↕ Down)",
                valueText = "${(params.panY * 100).toInt()}%",
                value = params.panY,
                valueRange = -1.0f..1.0f,
                accent = RETRO_YELLOW,
                enabled = controlsEnabled,
                onValueChange = { onParamsChange(params.copy(panY = it)) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MotionAndTrimToolPanel(
    params: RetroEditParams,
    durationMs: Long,
    controlsEnabled: Boolean,
    onParamsChange: (RetroEditParams) -> Unit,
) {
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
            // Slide / Camera motion
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Slideshow,
                        contentDescription = null,
                        tint = RETRO_GREEN,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("Slide & Ken Burns Motion", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Smoothly pans or zooms across your video duration",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SlideMotion.entries.forEach { motion ->
                        val selected = params.slideMotion == motion
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) RETRO_GREEN.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                if (selected) 1.5.dp else 1.dp,
                                if (selected) RETRO_GREEN else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = controlsEnabled) {
                                    onParamsChange(params.copy(slideMotion = motion))
                                }
                                .testTag("edit_slide_${motion.name.lowercase()}"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp),
                            ) {
                                Text(
                                    text = motion.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) RETRO_GREEN else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
                AnimatedVisibility(visible = params.slideMotion != SlideMotion.NONE) {
                    FxSliderRow(
                        label = "Slide Motion Strength",
                        valueText = "${(params.slideIntensity * 100).toInt()}%",
                        value = params.slideIntensity,
                        valueRange = 0.1f..1.0f,
                        accent = RETRO_GREEN,
                        enabled = controlsEnabled,
                        onValueChange = { onParamsChange(params.copy(slideIntensity = it)) },
                    )
                }
            }

            // Trim range
            val (trimStartMs, trimEndMs) = params.effectiveTrimRangeMs(durationMs)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCut,
                        contentDescription = null,
                        tint = RETRO_PINK,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Trim Video",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${VideoMath.formatDuration(trimStartMs)} – ${VideoMath.formatDuration(trimEndMs)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = RETRO_PINK,
                    )
                }
                RangeSlider(
                    value = params.trimStartRatio..params.trimEndRatio,
                    onValueChange = { range ->
                        val minSpan = 0.04f
                        val s = range.start.coerceIn(0f, 1f - minSpan)
                        val e = range.endInclusive.coerceIn(s + minSpan, 1f)
                        onParamsChange(params.copy(trimStartRatio = s, trimEndRatio = e))
                    },
                    valueRange = 0f..1f,
                    enabled = controlsEnabled && durationMs > 0L,
                    colors = SliderDefaults.colors(
                        thumbColor = RETRO_PINK,
                        activeTrackColor = RETRO_PINK,
                    ),
                    modifier = Modifier.testTag("edit_trim_slider"),
                )
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Output: ${VideoMath.formatDuration((trimEndMs - trimStartMs).coerceAtLeast(100L))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (params.hasTrim()) {
                        Text(
                            text = "Reset Trim",
                            style = MaterialTheme.typography.labelSmall,
                            color = RETRO_CYAN,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(enabled = controlsEnabled) {
                                    onParamsChange(params.copy(trimStartRatio = 0f, trimEndRatio = 1f))
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            // Mute audio toggle
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .clickable(enabled = controlsEnabled) {
                        onParamsChange(params.copy(muteAudio = !params.muteAudio))
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Icon(
                    imageVector = if (params.muteAudio) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = null,
                    tint = if (params.muteAudio) MaterialTheme.colorScheme.error else RETRO_CYAN,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (params.muteAudio) "Audio Muted" else "Keep Original Audio",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = "Toggle off to export a silent video",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = params.muteAudio,
                    onCheckedChange = if (controlsEnabled) {
                        { onParamsChange(params.copy(muteAudio = it)) }
                    } else null,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = MaterialTheme.colorScheme.error,
                        checkedThumbColor = Color.White,
                    ),
                    modifier = Modifier.testTag("edit_mute_switch"),
                )
            }
        }
    }
}

@Composable
internal fun ColorAndFxToolPanel(
    params: RetroEditParams,
    controlsEnabled: Boolean,
    onParamsChange: (RetroEditParams) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Essential Color Grading card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = RETRO_CYAN,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Color & Light", style = MaterialTheme.typography.titleMedium)
                }
                FxSliderRow(
                    label = "Brightness",
                    valueText = "%+.0f%%".format(params.brightness * 100),
                    value = params.brightness,
                    valueRange = -0.35f..0.35f,
                    accent = RETRO_YELLOW,
                    enabled = controlsEnabled,
                    onValueChange = { onParamsChange(params.copy(brightness = it, preset = RetroPreset.CUSTOM)) },
                )
                FxSliderRow(
                    label = "Contrast",
                    valueText = "%.2f×".format(params.contrast),
                    value = params.contrast,
                    valueRange = 0.6f..1.4f,
                    accent = RETRO_CYAN,
                    enabled = controlsEnabled,
                    onValueChange = { onParamsChange(params.copy(contrast = it, preset = RetroPreset.CUSTOM)) },
                )
                FxSliderRow(
                    label = "Saturation",
                    valueText = "%.2f×".format(params.saturation),
                    value = params.saturation,
                    valueRange = 0f..1.8f,
                    accent = RETRO_PINK,
                    enabled = controlsEnabled,
                    onValueChange = { onParamsChange(params.copy(saturation = it, preset = RetroPreset.CUSTOM)) },
                )
                FxSliderRow(
                    label = "Warmth (Cool ↔ Warm)",
                    valueText = "%+.0f%%".format(params.warmth * 100),
                    value = params.warmth,
                    valueRange = -1f..1f,
                    accent = Color(0xFFFF9F43),
                    enabled = controlsEnabled,
                    onValueChange = { onParamsChange(params.copy(warmth = it, preset = RetroPreset.CUSTOM)) },
                )
                FxSliderRow(
                    label = "Vignette",
                    valueText = "${(params.vignette * 100).toInt()}%",
                    value = params.vignette,
                    valueRange = 0f..1f,
                    accent = MaterialTheme.colorScheme.secondary,
                    enabled = controlsEnabled,
                    onValueChange = { onParamsChange(params.copy(vignette = it, preset = RetroPreset.CUSTOM)) },
                )
            }
        }

        // Neon CRT Frame card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.CropSquare,
                        contentDescription = null,
                        tint = RETRO_CYAN,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.edit_frame_card_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    NeonFrameStyle.entries.forEach { style ->
                        val selected = params.frameStyle == style
                        val color = when (style) {
                            NeonFrameStyle.NONE -> MaterialTheme.colorScheme.onSurfaceVariant
                            NeonFrameStyle.CYAN -> RETRO_CYAN
                            NeonFrameStyle.RAINBOW -> RETRO_PINK
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) color.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                if (selected) 1.5.dp else 1.dp,
                                if (selected) color else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("edit_frame_${style.name.lowercase()}")
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = controlsEnabled) {
                                    onParamsChange(
                                        params.copy(
                                            frameStyle = style,
                                            preset = RetroPreset.CUSTOM,
                                            frameTiltDegrees = if (style == NeonFrameStyle.NONE) 0f else if (params.frameTiltDegrees == 0f) -3f else params.frameTiltDegrees,
                                        ),
                                    )
                                },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = style.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) color else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = params.frameStyle != NeonFrameStyle.NONE) {
                    FxSliderRow(
                        label = "Window Tilt / Skew",
                        valueText = "%.1f°".format(params.frameTiltDegrees),
                        value = params.frameTiltDegrees,
                        valueRange = -12f..12f,
                        accent = RETRO_CYAN,
                        enabled = controlsEnabled,
                        onValueChange = {
                            onParamsChange(params.copy(frameTiltDegrees = it, preset = RetroPreset.CUSTOM))
                        },
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = controlsEnabled) {
                            onParamsChange(params.copy(vhs480pSoftness = !params.vhs480pSoftness))
                        }
                        .padding(vertical = 4.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.edit_480p_title),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = stringResource(R.string.edit_480p_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = params.vhs480pSoftness,
                        onCheckedChange = if (controlsEnabled) {
                            { onParamsChange(params.copy(vhs480pSoftness = it)) }
                        } else null,
                        colors = SwitchDefaults.colors(checkedTrackColor = RETRO_CYAN, checkedThumbColor = Color.Black),
                    )
                }
            }
        }

        // Analog VHS FX card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.edit_fx_card_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                FxSliderRow(
                    label = "Chromatic Aberration / RGB Split",
                    valueText = "${(params.rgbSplit * 100).toInt()}%",
                    value = params.rgbSplit,
                    valueRange = 0f..1f,
                    accent = RETRO_CYAN,
                    enabled = controlsEnabled,
                    onValueChange = { onParamsChange(params.copy(rgbSplit = it, preset = RetroPreset.CUSTOM)) },
                )
                FxSliderRow(
                    label = "Glow / Bloom",
                    valueText = "${(params.bloom * 100).toInt()}%",
                    value = params.bloom,
                    valueRange = 0f..1f,
                    accent = RETRO_YELLOW,
                    enabled = controlsEnabled,
                    onValueChange = { onParamsChange(params.copy(bloom = it, preset = RetroPreset.CUSTOM)) },
                )
                FxSliderRow(
                    label = "Soft Focus Blur",
                    valueText = "${(params.softBlur * 100).toInt()}%",
                    value = params.softBlur,
                    valueRange = 0f..1f,
                    accent = RETRO_CYAN,
                    enabled = controlsEnabled,
                    onValueChange = { onParamsChange(params.copy(softBlur = it, preset = RetroPreset.CUSTOM)) },
                )
                FxSliderRow(
                    label = "Ghost Double Exposure",
                    valueText = "${(params.ghostOpacity * 100).toInt()}%",
                    value = params.ghostOpacity,
                    valueRange = 0f..0.5f,
                    accent = RETRO_PINK,
                    enabled = controlsEnabled,
                    onValueChange = { onParamsChange(params.copy(ghostOpacity = it, preset = RetroPreset.CUSTOM)) },
                )
                FxSliderRow(
                    label = "Ghost Echo Spread",
                    valueText = "${(params.ghostSpread * 100).toInt()}%",
                    value = params.ghostSpread,
                    valueRange = 0f..1f,
                    accent = RETRO_PINK,
                    enabled = controlsEnabled,
                    onValueChange = { onParamsChange(params.copy(ghostSpread = it, preset = RetroPreset.CUSTOM)) },
                )
                FxSliderRow(
                    label = "Twirl / Radial Smear",
                    valueText = "${params.twirlDegrees.toInt()}°",
                    value = params.twirlDegrees,
                    valueRange = 0f..45f,
                    accent = RETRO_PINK,
                    enabled = controlsEnabled,
                    onValueChange = { onParamsChange(params.copy(twirlDegrees = it, preset = RetroPreset.CUSTOM)) },
                )
                FxSliderRow(
                    label = "VHS Scanlines & Tracking",
                    valueText = "${(params.scanlines * 100).toInt()}%",
                    value = params.scanlines,
                    valueRange = 0f..1f,
                    accent = MaterialTheme.colorScheme.secondary,
                    enabled = controlsEnabled,
                    onValueChange = { onParamsChange(params.copy(scanlines = it, preset = RetroPreset.CUSTOM)) },
                )
                FxSliderRow(
                    label = "Film Grain",
                    valueText = "${(params.grain * 100).toInt()}%",
                    value = params.grain,
                    valueRange = 0f..1f,
                    accent = MaterialTheme.colorScheme.secondary,
                    enabled = controlsEnabled,
                    onValueChange = { onParamsChange(params.copy(grain = it, preset = RetroPreset.CUSTOM)) },
                )
                FxSliderRow(
                    label = "Rainbow Top Flare",
                    valueText = "${(params.rainbowTopFlare * 100).toInt()}%",
                    value = params.rainbowTopFlare,
                    valueRange = 0f..1f,
                    accent = RETRO_YELLOW,
                    enabled = controlsEnabled,
                    onValueChange = { onParamsChange(params.copy(rainbowTopFlare = it, preset = RetroPreset.CUSTOM)) },
                )
                FxSliderRow(
                    label = "Duotone Wash (Blue ↔ Pink)",
                    valueText = "${(params.duotoneTint * 100).toInt()}%",
                    value = params.duotoneTint,
                    valueRange = 0f..1f,
                    accent = RETRO_PINK,
                    enabled = controlsEnabled,
                    onValueChange = { onParamsChange(params.copy(duotoneTint = it, preset = RetroPreset.CUSTOM)) },
                )
                FxSliderRow(
                    label = "Warm Corner Glow",
                    valueText = "${(params.warmCornerGlow * 100).toInt()}%",
                    value = params.warmCornerGlow,
                    valueRange = 0f..1f,
                    accent = MaterialTheme.colorScheme.primary,
                    enabled = controlsEnabled,
                    onValueChange = { onParamsChange(params.copy(warmCornerGlow = it, preset = RetroPreset.CUSTOM)) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TextOverlayToolPanel(
    params: RetroEditParams,
    controlsEnabled: Boolean,
    onParamsChange: (RetroEditParams) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Subtitles,
                    contentDescription = null,
                    tint = RETRO_YELLOW,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.edit_subtitle_card_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Devanagari, Gujarati & English with outline & highlight",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = params.subtitleEnabled,
                    onCheckedChange = if (controlsEnabled) {
                        { onParamsChange(params.copy(subtitleEnabled = it)) }
                    } else null,
                    colors = SwitchDefaults.colors(checkedTrackColor = RETRO_YELLOW, checkedThumbColor = Color.Black),
                    modifier = Modifier.testTag("edit_subtitle_switch"),
                )
            }

            AnimatedVisibility(visible = params.subtitleEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        QuickCaptionChip(
                            label = "लोक कल्याण",
                            enabled = controlsEnabled,
                            onClick = {
                                onParamsChange(
                                    params.copy(subtitleText = "लोक कल्याण", subtitleHighlight = "कल्याण", preset = RetroPreset.CUSTOM),
                                )
                            },
                        )
                        QuickCaptionChip(
                            label = "रच तो दिया",
                            enabled = controlsEnabled,
                            onClick = {
                                onParamsChange(
                                    params.copy(subtitleText = "रच तो दिया", subtitleHighlight = "दिया", preset = RetroPreset.CUSTOM),
                                )
                            },
                        )
                    }

                    OutlinedTextField(
                        value = params.subtitleText,
                        onValueChange = { onParamsChange(params.copy(subtitleText = it)) },
                        label = { Text("Caption Text") },
                        singleLine = true,
                        enabled = controlsEnabled,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_subtitle_input"),
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedTextField(
                            value = params.subtitleHighlight,
                            onValueChange = { onParamsChange(params.copy(subtitleHighlight = it)) },
                            label = { Text("Highlight Word") },
                            singleLine = true,
                            enabled = controlsEnabled,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("edit_highlight_input"),
                        )
                        OutlinedTextField(
                            value = params.subtitleSubline,
                            onValueChange = { onParamsChange(params.copy(subtitleSubline = it)) },
                            label = { Text("Sub-line") },
                            singleLine = true,
                            enabled = controlsEnabled,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("edit_subline_input"),
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        SubtitlePosition.entries.forEach { pos ->
                            val selected = params.subtitlePosition == pos
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) RETRO_YELLOW.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) RETRO_YELLOW else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = controlsEnabled) {
                                        onParamsChange(params.copy(subtitlePosition = pos))
                                    },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = pos.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) RETRO_YELLOW else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }

                    ColorSwatchRow(
                        title = "Text Color",
                        selectedArgb = params.subtitleColorArgb,
                        enabled = controlsEnabled,
                        onSelect = { onParamsChange(params.copy(subtitleColorArgb = it)) },
                    )
                    ColorSwatchRow(
                        title = "Highlight Color",
                        selectedArgb = params.subtitleHighlightArgb,
                        enabled = controlsEnabled,
                        onSelect = { onParamsChange(params.copy(subtitleHighlightArgb = it)) },
                    )

                    FxSliderRow(
                        label = "Text Size",
                        valueText = "%.2f×".format(params.subtitleScale),
                        value = params.subtitleScale,
                        valueRange = 0.6f..1.8f,
                        accent = RETRO_YELLOW,
                        enabled = controlsEnabled,
                        onValueChange = { onParamsChange(params.copy(subtitleScale = it)) },
                    )
                    FxSliderRow(
                        label = "Move Text Vertically (Up ↕ Down)",
                        valueText = "%+.0f%%".format(params.subtitleOffsetY * 100),
                        value = params.subtitleOffsetY,
                        valueRange = -0.72f..0.06f,
                        accent = RETRO_CYAN,
                        enabled = controlsEnabled,
                        onValueChange = { onParamsChange(params.copy(subtitleOffsetY = it)) },
                    )
                    FxSliderRow(
                        label = "Outline Thickness",
                        valueText = "%.1f×".format(params.subtitleStrokeScale),
                        value = params.subtitleStrokeScale,
                        valueRange = 0.6f..2.0f,
                        accent = RETRO_YELLOW,
                        enabled = controlsEnabled,
                        onValueChange = { onParamsChange(params.copy(subtitleStrokeScale = it)) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun ExportToolPanel(
    state: RetroEditUiState,
    controlsEnabled: Boolean,
    onOutputNameChange: (String) -> Unit,
    onParamsChange: (RetroEditParams) -> Unit,
    onStartExport: () -> Unit,
    onCancelExport: () -> Unit,
    onPlayClip: (ClipItem) -> Unit,
    onShareClip: (ClipItem) -> Unit,
    onSendToCompressor: (ClipItem) -> Unit,
    onClearLogs: () -> Unit,
    onLogCopied: () -> Unit,
) {
    val params = state.params
    val meta = state.selectedVideo

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                Text("Offline Export Settings", style = MaterialTheme.typography.titleMedium)

                if (meta != null) {
                    val (outW, outH) = RetroEditParams.computeOutputDimensions(
                        sourceWidth = meta.effectiveWidth,
                        sourceHeight = meta.effectiveHeight,
                        format = params.aspectFormat,
                        cap480p = params.vhs480pSoftness,
                    )
                    val trimDur = params.effectiveDurationMs(meta.durationMs)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(12.dp),
                        ) {
                            Text(
                                text = "${outW}×${outH} (${params.aspectFormat.label}) · ${VideoMath.formatDuration(trimDur)}",
                                style = MaterialTheme.typography.titleSmall,
                                color = RETRO_CYAN,
                            )
                            Text(
                                text = "Rotate ${params.rotationDegrees.toInt()}° · Zoom ${"%.2f".format(params.zoomScale)}× · " +
                                    "Slide: ${params.slideMotion.label} · Audio: ${if (params.muteAudio) "Muted" else "On"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Bitrate quality chips
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Export Quality", style = MaterialTheme.typography.titleSmall)
                    val options = listOf(
                        0 to "Auto",
                        900 to "Small",
                        2200 to "Balanced",
                        4800 to "High",
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        options.forEach { (kbps, label) ->
                            val selected = params.exportBitrateKbps == kbps
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) RETRO_PINK.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(
                                    if (selected) 1.5.dp else 1.dp,
                                    if (selected) RETRO_PINK else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = controlsEnabled) {
                                        onParamsChange(params.copy(exportBitrateKbps = kbps))
                                    },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) RETRO_PINK else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }

                if (meta != null) {
                    OutlinedTextField(
                        value = state.outputFileName,
                        onValueChange = onOutputNameChange,
                        label = { Text("Output File Name") },
                        singleLine = true,
                        enabled = controlsEnabled,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_output_name_input"),
                    )
                }

                if (state.isExporting) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = state.statusLabel.ifBlank { "Rendering Offline…" },
                                style = MaterialTheme.typography.titleSmall,
                                color = RETRO_PINK,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${(state.progress * 100).toInt()}%",
                                fontFamily = SpaceGroteskFontFamily,
                                style = MaterialTheme.typography.titleLarge,
                                color = RETRO_PINK,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { state.progress.coerceIn(0f, 1f) },
                            color = RETRO_PINK,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp)),
                        )
                        OutlinedButton(
                            onClick = onCancelExport,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("edit_cancel_button"),
                        ) {
                            Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.edit_cancel_button))
                        }
                    }
                } else {
                    Button(
                        onClick = onStartExport,
                        enabled = meta != null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RETRO_PINK,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("edit_export_button"),
                    ) {
                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.edit_export_button),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
        }

        val exported = state.exportedClip
        if (exported != null && !state.isExporting) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = RETRO_CYAN.copy(alpha = 0.12f),
                border = BorderStroke(1.5.dp, RETRO_CYAN.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_result_card"),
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
                            tint = RETRO_CYAN,
                            modifier = Modifier.size(26.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Edited Video Saved!",
                                fontFamily = SpaceGroteskFontFamily,
                                style = MaterialTheme.typography.titleLarge,
                                color = RETRO_CYAN,
                            )
                            Text(
                                text = "${exported.name} · ${VideoMath.formatSizeMb(exported.sizeBytes)} · ${exported.width}×${exported.height}",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Button(
                            onClick = { onPlayClip(exported) },
                            colors = ButtonDefaults.buttonColors(containerColor = RETRO_CYAN, contentColor = Color.Black),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Play")
                        }
                        OutlinedButton(
                            onClick = { onSendToCompressor(exported) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Rounded.Compress, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Shrink")
                        }
                        OutlinedButton(
                            onClick = { onShareClip(exported) },
                            modifier = Modifier
                                .weight(0.9f)
                                .heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        StudioLogCard(
            title = stringResource(R.string.edit_log_title),
            logs = state.logs,
            onClear = onClearLogs,
            onCopied = onLogCopied,
            testTagPrefix = "edit",
            initiallyExpanded = false,
        )
    }
}

@Composable
private fun TransformActionChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (active) RETRO_CYAN.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            if (active) 1.5.dp else 1.dp,
            if (active) RETRO_CYAN else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) RETRO_CYAN else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (active) RETRO_CYAN else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun ColorSwatchRow(
    title: String,
    selectedArgb: Int,
    enabled: Boolean,
    onSelect: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text = title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            SUBTITLE_PALETTE.forEach { (argb, name) ->
                val selected = selectedArgb == argb
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = enabled) { onSelect(argb) },
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (selected) 34.dp else 28.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .border(
                                width = if (selected) 3.dp else 1.5.dp,
                                color = if (selected) RETRO_CYAN else MaterialTheme.colorScheme.outline,
                                shape = CircleShape,
                            ),
                    )
                }
            }
        }
    }
}

@Composable
internal fun QuickCaptionChip(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
internal fun FxSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accent: Color,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
            ),
        )
    }
}

internal fun presetAccentColor(preset: RetroPreset): Color = when (preset) {
    RetroPreset.CLEAN -> Color(0xFF94A3B8)
    RetroPreset.MASTER_VHS -> Color(0xFFFF6B4A)
    RetroPreset.VARIANT_A_GHOST -> Color(0xFFFF9F43)
    RetroPreset.VARIANT_B_CYAN_FRAME -> RETRO_CYAN
    RetroPreset.VARIANT_C_TWIRL -> RETRO_PINK
    RetroPreset.VARIANT_D_RAINBOW_FRAME -> RETRO_GREEN
    RetroPreset.CUSTOM -> Color(0xFFA78BFA)
}
