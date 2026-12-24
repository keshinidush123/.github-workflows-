package com.example

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FiberManualRecord
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AppTab
import com.example.model.RecordStatus
import com.example.service.ScreenRecordService
import com.example.ui.ClipShrinkViewModel
import com.example.ui.components.ClipShrinkSlidingNavBar
import com.example.ui.components.StudioBadge
import com.example.ui.components.VideoPlayerDialog
import com.example.ui.screens.CompressScreen
import com.example.ui.screens.EditScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.RecordScreen
import com.example.ui.theme.ClipShrinkTheme
import com.example.ui.theme.SpaceGroteskFontFamily

class MainActivity : ComponentActivity() {

    private val viewModel: ClipShrinkViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            ClipShrinkTheme(darkTheme = state.darkTheme) {
                ClipShrinkAppRoot(
                    viewModel = viewModel,
                    state = state,
                )
            }
        }
    }
}

@Composable
private fun ClipShrinkAppRoot(
    viewModel: ClipShrinkViewModel,
    state: com.example.ui.AppUiState,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    // Back from secondary tabs returns to Record tab
    BackHandler(enabled = state.activeTab != AppTab.RECORD && state.playingClip == null) {
        viewModel.selectTab(AppTab.RECORD)
    }

    val mediaProjectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val cfg = state.recorderConfig
            val intent = ScreenRecordService.createStartIntent(
                context = context,
                resultCode = result.resultCode,
                data = result.data!!,
                preset = cfg.qualityPreset,
                fps = cfg.fps,
                recordAudio = cfg.recordAudio,
                smallFileHevc = cfg.smallFileOriginalLook,
                compressAfterStop = cfg.compressAfterRecording,
                compressTargetMb = cfg.compressTargetMb,
                keepOriginalRaw = cfg.keepOriginalAfterCompress,
            )
            ContextCompat.startForegroundService(context, intent)
        } else {
            viewModel.appendRecorderLog("Screen capture permission cancelled by user.")
        }
    }

    val launchScreenCapture = remember(context) {
        {
            val mpManager = context.getSystemService(MediaProjectionManager::class.java)
            mediaProjectionLauncher.launch(mpManager.createScreenCaptureIntent())
        }
    }

    val runtimePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val micWanted = state.recorderConfig.recordAudio
        val micGranted = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (micWanted && !micGranted) {
            viewModel.postSnackbar(context.getString(R.string.record_mic_permission_denied))
            viewModel.appendRecorderLog("Microphone permission denied — continuing without mic audio.")
        }
        launchScreenCapture()
    }

    fun requestStartRecording() {
        val permissionsNeeded = mutableListOf<String>()
        if (
            state.recorderConfig.recordAudio &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionsNeeded.add(Manifest.permission.RECORD_AUDIO)
        }
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionsNeeded.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (permissionsNeeded.isNotEmpty()) {
            runtimePermissionLauncher.launch(permissionsNeeded.toTypedArray())
        } else {
            launchScreenCapture()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val useRail = maxWidth >= 700.dp
        val isLiveRec = state.recorderLive.status == RecordStatus.RECORDING ||
            state.recorderLive.status == RecordStatus.PAUSED

        if (useRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxHeight(),
                ) {
                    Spacer(Modifier.size(16.dp))
                    Image(
                        painter = painterResource(R.drawable.keshav_video_icon_1798125068262),
                        contentDescription = stringResource(R.string.cd_app_logo),
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                    Spacer(Modifier.size(20.dp))
                    AppTab.entries.forEach { tab ->
                        val selected = tab == state.activeTab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { viewModel.selectTab(tab) },
                            icon = { TabIcon(tab, selected) },
                            label = { Text(tabLabel(tab)) },
                            modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(
                        onClick = { viewModel.toggleTheme() },
                        modifier = Modifier
                            .padding(bottom = 12.dp)
                            .testTag("toggle_theme_button"),
                    ) {
                        Icon(
                            imageVector = if (state.darkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = stringResource(R.string.cd_toggle_theme),
                        )
                    }
                }

                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    topBar = {
                        ClipShrinkTopBar(
                            darkTheme = state.darkTheme,
                            showThemeButton = false,
                            isRecording = state.recorderLive.status == RecordStatus.RECORDING,
                            onToggleTheme = { viewModel.toggleTheme() },
                        )
                    },
                    modifier = Modifier.weight(1f),
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        MainTabContent(
                            state = state,
                            viewModel = viewModel,
                            context = context,
                            onStartRecording = ::requestStartRecording,
                        )
                    }
                }
            }
        } else {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    ClipShrinkTopBar(
                        darkTheme = state.darkTheme,
                        showThemeButton = true,
                        isRecording = state.recorderLive.status == RecordStatus.RECORDING,
                        onToggleTheme = { viewModel.toggleTheme() },
                    )
                },
                bottomBar = {
                    ClipShrinkSlidingNavBar(
                        activeTab = state.activeTab,
                        onSelectTab = viewModel::selectTab,
                        isRecordingLive = isLiveRec,
                    )
                },
            ) { innerPadding ->
                Box(modifier = Modifier.padding(innerPadding)) {
                    MainTabContent(
                        state = state,
                        viewModel = viewModel,
                        context = context,
                        onStartRecording = ::requestStartRecording,
                    )
                }
            }
        }
    }

    // Inline Media3 ExoPlayer dialog
    state.playingClip?.let { clip ->
        VideoPlayerDialog(
            clip = clip,
            onDismiss = { viewModel.closePlayer() },
            onShare = { viewModel.shareClip(it) },
        )
    }

    // Real error details dialog
    state.errorDialogMessage?.let { errMsg ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissError() },
            title = { Text(stringResource(R.string.error_dialog_title)) },
            text = {
                Text(
                    text = errMsg,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.dismissError() }) {
                    Text(stringResource(R.string.action_ok))
                }
            },
        )
    }
}

@Composable
private fun MainTabContent(
    state: com.example.ui.AppUiState,
    viewModel: ClipShrinkViewModel,
    context: android.content.Context,
    onStartRecording: () -> Unit,
) {
    AnimatedContent(
        targetState = state.activeTab,
        transitionSpec = {
            val forward = targetState.ordinal > initialState.ordinal
            val enter = slideInHorizontally(
                animationSpec = tween(260),
                initialOffsetX = { fullWidth -> if (forward) fullWidth / 3 else -fullWidth / 3 },
            ) + fadeIn(animationSpec = tween(220))
            val exit = slideOutHorizontally(
                animationSpec = tween(240),
                targetOffsetX = { fullWidth -> if (forward) -fullWidth / 3 else fullWidth / 3 },
            ) + fadeOut(animationSpec = tween(180))
            enter togetherWith exit
        },
        label = "tab_slide_transition",
    ) { tab ->
        when (tab) {
            AppTab.RECORD -> RecordScreen(
                config = state.recorderConfig,
                liveState = state.recorderLive,
                hevcSupported = state.compressor.hevcSupported,
                onStartClick = onStartRecording,
                onStopClick = { ScreenRecordService.sendAction(context, ScreenRecordService.ACTION_STOP) },
                onPauseToggle = {
                    val action = if (state.recorderLive.status == RecordStatus.PAUSED) {
                        ScreenRecordService.ACTION_RESUME
                    } else {
                        ScreenRecordService.ACTION_PAUSE
                    }
                    ScreenRecordService.sendAction(context, action)
                },
                onCancelClick = { ScreenRecordService.sendAction(context, ScreenRecordService.ACTION_CANCEL) },
                onPresetSelect = viewModel::updateRecordPreset,
                onFpsSelect = viewModel::updateRecordFps,
                onAudioToggle = viewModel::updateRecordAudio,
                onSmallLookToggle = viewModel::updateSmallFileOriginalLook,
                onAutoCompressToggle = viewModel::updateCompressAfterRecording,
                onTargetMbChange = viewModel::updateRecorderTargetMb,
                onKeepOriginalToggle = viewModel::updateKeepOriginalAfterCompress,
                onClearLogs = viewModel::clearRecorderLogs,
                onLogCopied = { viewModel.postSnackbar(context.getString(R.string.record_copied_log)) },
            )

        AppTab.EDIT -> EditScreen(
            state = state.retroEdit,
            onVideoPicked = viewModel::loadVideoForEditing,
            onPresetSelect = viewModel::selectRetroPreset,
            onParamsChange = viewModel::updateRetroParams,
            onGestureTransform = viewModel::applyRetroGestureTransform,
            onRotateBy = viewModel::rotateRetroBy,
            onFlipH = viewModel::toggleRetroFlipH,
            onFlipV = viewModel::toggleRetroFlipV,
            onResetTransform = viewModel::resetRetroTransform,
            onResetAll = viewModel::resetAllRetroEdits,
            onUndo = viewModel::undoRetroEdit,
            onRedo = viewModel::redoRetroEdit,
            onScrub = viewModel::scrubEditVideo,
            onOutputNameChange = viewModel::updateRetroOutputName,
            onStartExport = viewModel::startRetroExport,
            onCancelExport = viewModel::cancelRetroExport,
            onPlayClip = viewModel::playClip,
            onShareClip = viewModel::shareClip,
            onSendToCompressor = viewModel::sendClipToCompressor,
            onClearLogs = viewModel::clearEditLogs,
            onLogCopied = { viewModel.postSnackbar(context.getString(R.string.record_copied_log)) },
        )

        AppTab.COMPRESS -> CompressScreen(
            state = state.compressor,
            onVideoPicked = viewModel::loadVideoForCompression,
            onModeSelect = viewModel::updateCompressionMode,
            onTargetMbChange = viewModel::updateCompressTargetMb,
            onTargetMbInput = viewModel::updateCompressTargetMbInput,
            onPresetSelect = viewModel::updateCompressPreset,
            onSpeedSelect = viewModel::updateEncodingSpeed,
            onOutputNameChange = viewModel::updateOutputFileName,
            onStartCompress = viewModel::startCompression,
            onCancelCompress = viewModel::cancelCompression,
            onPlayClip = viewModel::playClip,
            onShareClip = viewModel::shareClip,
            onClearLogs = viewModel::clearCompressLogs,
            onLogCopied = { viewModel.postSnackbar(context.getString(R.string.record_copied_log)) },
        )

        AppTab.LIBRARY -> LibraryScreen(
            allClips = state.clips,
            filter = state.libraryFilter,
            onFilterSelect = viewModel::setLibraryFilter,
            onRefresh = viewModel::refreshClips,
            onPlay = viewModel::playClip,
            onEdit = viewModel::sendClipToEditor,
            onCompress = viewModel::sendClipToCompressor,
            onShare = viewModel::shareClip,
            onExport = viewModel::exportClipToMovies,
            onDelete = viewModel::deleteClip,
        )
        }
    }
}

@Composable
private fun ClipShrinkTopBar(
    darkTheme: Boolean,
    showThemeButton: Boolean,
    isRecording: Boolean,
    onToggleTheme: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.keshav_video_icon_1798125068262),
                contentDescription = stringResource(R.string.cd_app_logo),
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp)),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        fontFamily = SpaceGroteskFontFamily,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (isRecording) {
                        StudioBadge(
                            text = "REC",
                            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                            contentColor = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        StudioBadge(
                            text = stringResource(R.string.app_version_label),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (showThemeButton) {
                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier.testTag("toggle_theme_button"),
                ) {
                    Icon(
                        imageVector = if (darkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = stringResource(R.string.cd_toggle_theme),
                    )
                }
            }
        }
    }
}

@Composable
private fun TabIcon(tab: AppTab, selected: Boolean) {
    val icon = when (tab) {
        AppTab.RECORD -> if (selected) Icons.Rounded.FiberManualRecord else Icons.Outlined.FiberManualRecord
        AppTab.EDIT -> if (selected) Icons.Rounded.AutoFixHigh else Icons.Outlined.AutoFixHigh
        AppTab.COMPRESS -> if (selected) Icons.Rounded.Compress else Icons.Outlined.Compress
        AppTab.LIBRARY -> if (selected) Icons.Rounded.VideoLibrary else Icons.Outlined.VideoLibrary
    }
    Icon(imageVector = icon, contentDescription = tabLabel(tab))
}

@Composable
private fun tabLabel(tab: AppTab): String = when (tab) {
    AppTab.RECORD -> stringResource(R.string.nav_record)
    AppTab.EDIT -> stringResource(R.string.nav_edit)
    AppTab.COMPRESS -> stringResource(R.string.nav_compress)
    AppTab.LIBRARY -> stringResource(R.string.nav_library)
}
