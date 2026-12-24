package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.VideoMath
import com.example.model.ClipItem
import com.example.model.EditorToolTab
import com.example.model.RetroEditParams
import com.example.model.RetroPreset
import com.example.ui.RetroEditUiState
import com.example.ui.components.StudioBadge

@Composable
fun EditScreen(
    state: RetroEditUiState,
    onVideoPicked: (Uri) -> Unit,
    onPresetSelect: (RetroPreset) -> Unit,
    onParamsChange: (RetroEditParams) -> Unit,
    onGestureTransform: (panDx: Float, panDy: Float, zoomFactor: Float, rotDeg: Float) -> Unit,
    onRotateBy: (Float) -> Unit,
    onFlipH: () -> Unit,
    onFlipV: () -> Unit,
    onResetTransform: () -> Unit,
    onResetAll: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onScrub: (Float) -> Unit,
    onOutputNameChange: (String) -> Unit,
    onStartExport: () -> Unit,
    onCancelExport: () -> Unit,
    onPlayClip: (ClipItem) -> Unit,
    onShareClip: (ClipItem) -> Unit,
    onSendToCompressor: (ClipItem) -> Unit,
    onClearLogs: () -> Unit,
    onLogCopied: () -> Unit,
) {
    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> uri?.let(onVideoPicked) },
    )

    var showOriginal by remember { mutableStateOf(false) }
    var activeTool by remember { mutableStateOf(EditorToolTab.PRESETS) }
    var showGrid by remember { mutableStateOf(false) }
    var previewSize by remember { mutableStateOf(IntSize(1, 1)) }

    val params = state.params
    val controlsEnabled = !state.isExporting
    val currentGestureCb by rememberUpdatedState(onGestureTransform)
    val currentControlsEnabled by rememberUpdatedState(controlsEnabled)

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 700.dp),
        ) {
            // Interactive Preview Stage + Toolbar + Scrubber
            item {
                val meta = state.selectedVideo
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (meta != null) RETRO_PINK.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(RETRO_PINK.copy(alpha = 0.14f), Color.Transparent),
                                    radius = 560f,
                                ),
                            )
                            .padding(12.dp),
                    ) {
                        when {
                            state.isLoadingMetadata -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 28.dp),
                                ) {
                                    CircularProgressIndicator(
                                        color = RETRO_PINK,
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(28.dp),
                                    )
                                    Text(
                                        text = "Loading video offline for editing…",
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
                                        .padding(vertical = 18.dp),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(60.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(
                                                        RETRO_PINK.copy(alpha = 0.28f),
                                                        RETRO_CYAN.copy(alpha = 0.22f),
                                                    ),
                                                ),
                                            ),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoFixHigh,
                                            contentDescription = null,
                                            tint = RETRO_CYAN,
                                            modifier = Modifier.size(30.dp),
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.edit_empty_title),
                                        style = MaterialTheme.typography.titleLarge,
                                    )
                                    Text(
                                        text = stringResource(R.string.edit_empty_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    StudioBadge(
                                        text = "100% OFFLINE STUDIO",
                                        containerColor = RETRO_GREEN.copy(alpha = 0.16f),
                                        contentColor = RETRO_GREEN,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Button(
                                        onClick = {
                                            videoPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = RETRO_PINK,
                                            contentColor = Color.White,
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("edit_pick_video_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.FolderOpen,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(stringResource(R.string.edit_pick_video))
                                    }
                                }
                            }

                            else -> {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    // Top action strip: Offline badge + Undo/Redo/Reset/Compare
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.OfflineBolt,
                                                contentDescription = "Offline mode active",
                                                tint = RETRO_GREEN,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = "OFFLINE",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = RETRO_GREEN,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            if (state.isPreviewRendering) {
                                                CircularProgressIndicator(
                                                    color = RETRO_CYAN,
                                                    strokeWidth = 2.dp,
                                                    modifier = Modifier.size(12.dp),
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = onUndo,
                                            enabled = controlsEnabled && state.canUndo,
                                            modifier = Modifier.testTag("edit_undo_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Undo,
                                                contentDescription = "Undo edit",
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        IconButton(
                                            onClick = onRedo,
                                            enabled = controlsEnabled && state.canRedo,
                                            modifier = Modifier.testTag("edit_redo_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Redo,
                                                contentDescription = "Redo edit",
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        IconButton(
                                            onClick = onResetAll,
                                            enabled = controlsEnabled,
                                            modifier = Modifier.testTag("edit_reset_all_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.RestartAlt,
                                                contentDescription = "Reset all edits",
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }

                                    // Gesture-enabled video preview canvas
                                    val aspect = (params.aspectFormat.ratio
                                        ?: (meta.effectiveWidth.toFloat() / meta.effectiveHeight.coerceAtLeast(1).toFloat()))
                                        .coerceIn(0.62f, 1.95f)
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(aspect)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(Color.Black)
                                            .onSizeChanged { previewSize = it }
                                            .pointerInput(meta.uriString) {
                                                detectTransformGestures { _, pan, zoom, rotation ->
                                                    if (!currentControlsEnabled) return@detectTransformGestures
                                                    showOriginal = false
                                                    showGrid = true
                                                    val w = previewSize.width.coerceAtLeast(1).toFloat()
                                                    val h = previewSize.height.coerceAtLeast(1).toFloat()
                                                    currentGestureCb(
                                                        (pan.x / w) * 2f,
                                                        (pan.y / h) * 2f,
                                                        zoom,
                                                        rotation,
                                                    )
                                                }
                                            },
                                    ) {
                                        val bmp = if (showOriginal) state.sourceFrame else state.previewFrame ?: state.sourceFrame
                                        if (bmp != null) {
                                            Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = "Interactive video editor preview. Drag to move, pinch to zoom, twist to rotate.",
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }

                                        // Subtle rule-of-thirds guide grid while dragging/transforming
                                        if (showGrid || activeTool == EditorToolTab.TRANSFORM) {
                                            Canvas(modifier = Modifier.fillMaxSize()) {
                                                val lineColor = Color.White.copy(alpha = 0.20f)
                                                drawLine(lineColor, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), 1f)
                                                drawLine(lineColor, Offset(size.width * 2f / 3f, 0f), Offset(size.width * 2f / 3f, size.height), 1f)
                                                drawLine(lineColor, Offset(0f, size.height / 3f), Offset(size.width, size.height / 3f), 1f)
                                                drawLine(lineColor, Offset(0f, size.height * 2f / 3f), Offset(size.width, size.height * 2f / 3f), 1f)
                                            }
                                        }

                                        StudioBadge(
                                            text = if (showOriginal) "ORIGINAL" else params.preset.title.uppercase(),
                                            containerColor = Color.Black.copy(alpha = 0.68f),
                                            contentColor = if (showOriginal) Color.White else RETRO_CYAN,
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(8.dp),
                                        )

                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color.Black.copy(alpha = 0.72f),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(8.dp)
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { showOriginal = !showOriginal }
                                                .testTag("edit_compare_button"),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier.padding(horizontal = 10.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Compare,
                                                    contentDescription = "Compare before and after",
                                                    tint = if (showOriginal) RETRO_YELLOW else Color.White,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Text(
                                                    text = if (showOriginal) stringResource(R.string.edit_before) else stringResource(R.string.edit_after),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White,
                                                )
                                            }
                                        }

                                        if (params.hasTransform()) {
                                            StudioBadge(
                                                text = "${params.rotationDegrees.toInt()}° · ${"%.1f".format(params.zoomScale)}×",
                                                containerColor = Color.Black.copy(alpha = 0.7f),
                                                contentColor = RETRO_YELLOW,
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(8.dp),
                                            )
                                        }
                                    }

                                    // Frame Scrubber to inspect any frame & preview Slide Motion
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Slider(
                                            value = state.scrubRatio,
                                            onValueChange = { onScrub(it) },
                                            valueRange = 0f..1f,
                                            enabled = controlsEnabled,
                                            colors = SliderDefaults.colors(
                                                thumbColor = RETRO_CYAN,
                                                activeTrackColor = RETRO_CYAN,
                                            ),
                                            modifier = Modifier.testTag("edit_scrubber_slider"),
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = VideoMath.formatDuration((meta.durationMs * state.scrubRatio).toLong()),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = RETRO_CYAN,
                                            )
                                            Text(
                                                text = "  /  ${VideoMath.formatDuration(meta.durationMs)}  ·  ${meta.displayName}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            FilledTonalButton(
                                                onClick = {
                                                    videoPicker.launch(
                                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                                                    )
                                                },
                                                enabled = controlsEnabled,
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("edit_change_video_button"),
                                            ) {
                                                Text("Change")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Editor Tool Tab Strip (Presets, Transform, Slide & Trim, Color & FX, Text, Export)
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(6.dp),
                    ) {
                        EditorToolTab.entries.forEach { tab ->
                            val selected = activeTool == tab
                            val accent = toolAccentColor(tab)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) accent.copy(alpha = 0.22f) else Color.Transparent,
                                border = if (selected) BorderStroke(1.dp, accent.copy(alpha = 0.65f)) else null,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        activeTool = tab
                                        showGrid = tab == EditorToolTab.TRANSFORM
                                    }
                                    .testTag("edit_tool_${tab.name.lowercase()}"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                ) {
                                    Icon(
                                        imageVector = toolIcon(tab),
                                        contentDescription = null,
                                        tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Active Tool Panel with smooth horizontal slide animation
            item {
                AnimatedContent(
                    targetState = activeTool,
                    transitionSpec = {
                        val forward = targetState.ordinal > initialState.ordinal
                        val enter = slideInHorizontally(tween(210)) { w -> if (forward) w / 4 else -w / 4 } + fadeIn(tween(180))
                        val exit = slideOutHorizontally(tween(190)) { w -> if (forward) -w / 4 else w / 4 } + fadeOut(tween(150))
                        enter togetherWith exit
                    },
                    label = "edit_tool_panel",
                ) { tab ->
                    when (tab) {
                        EditorToolTab.PRESETS -> PresetsToolPanel(
                            params = params,
                            controlsEnabled = controlsEnabled,
                            onPresetSelect = { preset ->
                                showOriginal = false
                                onPresetSelect(preset)
                            },
                        )

                        EditorToolTab.TRANSFORM -> TransformToolPanel(
                            params = params,
                            controlsEnabled = controlsEnabled,
                            onParamsChange = onParamsChange,
                            onRotateBy = onRotateBy,
                            onFlipH = onFlipH,
                            onFlipV = onFlipV,
                            onResetTransform = onResetTransform,
                        )

                        EditorToolTab.MOTION -> MotionAndTrimToolPanel(
                            params = params,
                            durationMs = state.selectedVideo?.durationMs ?: 0L,
                            controlsEnabled = controlsEnabled,
                            onParamsChange = onParamsChange,
                        )

                        EditorToolTab.COLOR -> ColorAndFxToolPanel(
                            params = params,
                            controlsEnabled = controlsEnabled,
                            onParamsChange = onParamsChange,
                        )

                        EditorToolTab.TEXT -> TextOverlayToolPanel(
                            params = params,
                            controlsEnabled = controlsEnabled,
                            onParamsChange = onParamsChange,
                        )

                        EditorToolTab.EXPORT -> ExportToolPanel(
                            state = state,
                            controlsEnabled = controlsEnabled,
                            onOutputNameChange = onOutputNameChange,
                            onParamsChange = onParamsChange,
                            onStartExport = onStartExport,
                            onCancelExport = onCancelExport,
                            onPlayClip = onPlayClip,
                            onShareClip = onShareClip,
                            onSendToCompressor = onSendToCompressor,
                            onClearLogs = onClearLogs,
                            onLogCopied = onLogCopied,
                        )
                    }
                }
            }

            // Quick Export shortcut button when working in other tabs
            if (activeTool != EditorToolTab.EXPORT && state.selectedVideo != null) {
                item {
                    Button(
                        onClick = {
                            activeTool = EditorToolTab.EXPORT
                            onStartExport()
                        },
                        enabled = !state.isExporting,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RETRO_PINK,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("edit_quick_export_button"),
                    ) {
                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (state.isExporting) "Rendering ${(state.progress * 100).toInt()}%…" else stringResource(R.string.edit_export_button),
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

private fun toolIcon(tab: EditorToolTab) = when (tab) {
    EditorToolTab.PRESETS -> Icons.Rounded.AutoFixHigh
    EditorToolTab.TRANSFORM -> Icons.Rounded.OpenWith
    EditorToolTab.MOTION -> Icons.Rounded.Slideshow
    EditorToolTab.COLOR -> Icons.Rounded.Tune
    EditorToolTab.TEXT -> Icons.Rounded.Subtitles
    EditorToolTab.EXPORT -> Icons.Rounded.UploadFile
}

private fun toolAccentColor(tab: EditorToolTab): Color = when (tab) {
    EditorToolTab.PRESETS -> RETRO_PINK
    EditorToolTab.TRANSFORM -> RETRO_CYAN
    EditorToolTab.MOTION -> RETRO_GREEN
    EditorToolTab.COLOR -> Color(0xFFFF9F43)
    EditorToolTab.TEXT -> RETRO_YELLOW
    EditorToolTab.EXPORT -> RETRO_PINK
}
