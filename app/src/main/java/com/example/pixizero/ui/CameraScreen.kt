package com.example.pixizero.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.pixizero.CameraViewModel
import com.example.pixizero.camera.PixiCameraManager
import com.example.pixizero.state.CameraMode
import com.example.pixizero.state.DockTab
import com.example.pixizero.state.ExifStampMetadata
import com.example.pixizero.state.PixiPreset
import com.example.pixizero.state.formatShutterSpeed
import com.example.pixizero.ui.components.AiColoristDrawer
import com.example.pixizero.ui.components.BottomCaptureBar
import com.example.pixizero.ui.components.MediaViewerOverlay
import com.example.pixizero.ui.components.ModularDock
import com.example.pixizero.ui.components.ScanPresetQrOverlay
import com.example.pixizero.ui.components.SharePresetQrDialog
import com.example.pixizero.ui.components.TopHudBar
import com.example.pixizero.ui.components.ViewfinderZone
import com.example.pixizero.ui.panels.SettingsModalSheet
import com.example.ui.theme.PixiBorderHairline
import com.example.ui.theme.PixiObsidian
import com.example.ui.theme.PixiPitchBlack
import com.example.ui.theme.PixiPureWhite
import com.example.ui.theme.PixiSecondarySilver
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Root Compose Screen for PIXI ZERO (Phase 1 + Phase 2 + Ease-of-Access Upgrades).
 * Organizes the 5 strict non-overlapping zones + non-blocking AI Colorist & QR Scanner overlays:
 * 1. Top Telemetry & HUD Bar (Wordmark, De-Squeeze Pill, False Color IRE, AI Colorist, Telemetry, Drive Mode, Tools)
 * 2. Center Full-Bleed OpenGL ES 3.0 Viewfinder (Swipe Presets, Double-Tap Flip, Quick-Access Rail, Split Wipe, Horizon)
 * 3. Quick Memory Bar (C1 / C2 / C3 + Active Preset + Undo + Clean View + SPLIT + RAW Hold-to-Compare)
 * 4. Fixed-Height Modular Dock (PRESETS | OPTICS | CC STACK | LUT VAULT | SYSTEM — Zero Layout Shift)
 * 5. Bottom Shutter Deck (Square Thumbnail, Machined Shutter/Record, Lens Selector, Reset All CC)
 */
@Composable
fun CameraScreen(
    viewModel: CameraViewModel = viewModel(),
    volumeKeyEvents: SharedFlow<Int> = remember { MutableSharedFlow() }
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val histogram by viewModel.histogram.collectAsStateWithLifecycle()
    val horizon by viewModel.horizon.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasCameraPermission = results[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }

    var pendingExportName by remember { mutableStateOf("pixi_preset") }
    val exportPresetLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportCurrentPresetToUri(uri, pendingExportName)
        }
    }

    val importPresetLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importPresetFromUri(uri)
        }
    }

    val importCubeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importLocalCubeFromUri(uri)
        }
    }

    // Zero-permission Android Photo Picker for Gemini Reference Still Color Match
    var pendingAiDirection by remember { mutableStateOf("") }
    val aiReferencePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.runAiReferenceColorMatch(uri, pendingAiDirection)
        }
    }

    // Zero-permission Android Photo Picker for scanning a PIXI ZERO QR preset screenshot
    var showQrScanner by remember { mutableStateOf(false) }
    var showShareQrDialog by remember { mutableStateOf(false) }
    var qrTargetPreset by remember { mutableStateOf<PixiPreset?>(null) }
    val qrPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            showQrScanner = false
            viewModel.importQrPresetFromImageUri(uri)
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(
                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            )
        }
    }

    if (!hasCameraPermission) {
        CameraPermissionGate(
            onRequestPermissions = {
                permissionLauncher.launch(
                    arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                )
            }
        )
        return
    }

    // Track hardware gyroscope/accelerometer only when Horizon Level is enabled
    DisposableEffect(state.showHorizonLevel) {
        viewModel.setHorizonTrackingActive(state.showHorizonLevel)
        onDispose {
            viewModel.setHorizonTrackingActive(false)
        }
    }

    // Apply real Android Window flags for Keep Screen Awake and Outdoor Max Brightness
    DisposableEffect(context, state.keepScreenAwake, state.maxScreenBrightness) {
        val window = (context as? Activity)?.window
        if (window != null) {
            if (state.keepScreenAwake) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            val lp = window.attributes
            lp.screenBrightness = if (state.maxScreenBrightness) {
                1.0f
            } else {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
            window.attributes = lp
        }
        onDispose {
            if (window != null) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                val lp = window.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = lp
            }
        }
    }

    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var showMediaViewer by remember { mutableStateOf(false) }

    val cameraManager = remember(context, viewModel) {
        PixiCameraManager(
            context = context,
            renderer = viewModel.renderer,
            onSensorTelemetry = { iso, shutterNs ->
                viewModel.onSensorTelemetry(iso, shutterNs)
            },
            onRecordingStateChanged = { recording, seconds ->
                viewModel.onRecordingStateChanged(recording, seconds)
            },
            onMediaSaved = { media ->
                viewModel.onMediaSaved(media)
            },
            onError = { msg ->
                viewModel.postStatusMessage(msg)
            }
        )
    }

    DisposableEffect(cameraManager) {
        viewModel.attachHardwareOpticsApplier { optics ->
            cameraManager.applyOptics(optics)
        }
        viewModel.attachFlashTorchApplier { mode ->
            cameraManager.applyFlashTorchMode(mode)
        }
        viewModel.attachAeAfLockApplier { locked ->
            cameraManager.applyAeAfLock(locked)
        }
        viewModel.attachMeteringModeApplier { mode ->
            cameraManager.applyMeteringMode(mode)
        }
        onDispose {
            cameraManager.unbind()
        }
    }

    LaunchedEffect(
        previewViewRef,
        state.splitWipeEnabled,
        state.loupeEnabled,
        state.activeLens,
        state.captureAspectRatio
    ) {
        previewViewRef?.let { pv ->
            cameraManager.updateSplitScreenAxis(pv)
        }
    }

    LaunchedEffect(
        previewViewRef,
        state.activeLens,
        state.videoResolution,
        state.videoFrameRate,
        state.captureAspectRatio
    ) {
        val pv = previewViewRef ?: return@LaunchedEffect
        cameraManager.bindCamera(
            lifecycleOwner = lifecycleOwner,
            previewView = pv,
            lens = state.activeLens,
            resolution = state.videoResolution,
            frameRate = state.videoFrameRate,
            aspectRatio = state.captureAspectRatio,
            flashTorchMode = state.flashTorchMode,
            initialOptics = state.optics
        )
    }

    val triggerShutterAction: () -> Unit = {
        when (state.cameraMode) {
            CameraMode.PHOTO -> {
                if (state.timerCountdownRemaining != null) {
                    viewModel.cancelSelfTimer()
                } else if (!state.isCapturingPhoto) {
                    viewModel.captureWithDriveMode {
                        val latest = viewModel.state.value
                        viewModel.setCapturingPhoto(true)
                        val meta = ExifStampMetadata(
                            iso = latest.telemetry.liveIso,
                            shutterSpeedFormatted = formatShutterSpeed(latest.telemetry.liveShutterNs),
                            kelvin = latest.telemetry.liveKelvin,
                            focalLabel = latest.activeLens.label,
                            lutName = latest.activeLutName
                        )
                        suspendCancellableCoroutine<Unit> { cont ->
                            cameraManager.capturePhoto(
                                dualSave = latest.dualSaveEnabled,
                                archivalFrameStamp = latest.archivalFrameStampEnabled,
                                aspectRatio = latest.captureAspectRatio,
                                flashTorchMode = latest.flashTorchMode,
                                exifMeta = meta,
                                jpegQuality = latest.jpegQuality.quality,
                                mirrorFrontCamera = latest.mirrorFrontCamera
                            ) {
                                viewModel.setCapturingPhoto(false)
                                if (cont.isActive) cont.resume(Unit)
                            }
                        }
                    }
                }
            }
            CameraMode.VIDEO -> {
                cameraManager.toggleVideoRecording()
            }
        }
    }
    val latestShutterAction by rememberUpdatedState(triggerShutterAction)

    // Physical Hardware Volume Up / Down Key Remapper (Shutter, Zoom, EV ±, or Preset Cycle)
    LaunchedEffect(volumeKeyEvents) {
        volumeKeyEvents.collect { direction ->
            if (!showMediaViewer && !showShareQrDialog) {
                viewModel.handleVolumeKey(direction) {
                    latestShutterAction()
                }
            }
        }
    }

    BackHandler(
        enabled = state.timerCountdownRemaining != null ||
            state.showSettingsModal ||
            showQrScanner ||
            state.showAiDrawer ||
            state.showPresetStackDrawer ||
            state.isPresetInspectorOpen ||
            state.cleanViewfinderMode
    ) {
        when {
            state.timerCountdownRemaining != null -> viewModel.cancelSelfTimer()
            state.showSettingsModal -> viewModel.commandBus.setSettingsModalOpen(false)
            showQrScanner -> showQrScanner = false
            state.showAiDrawer -> viewModel.commandBus.setAiDrawerOpen(false)
            state.showPresetStackDrawer -> viewModel.commandBus.setPresetStackDrawerOpen(false)
            state.isPresetInspectorOpen -> viewModel.commandBus.setPresetInspectorOpen(false)
            state.cleanViewfinderMode -> viewModel.commandBus.setCleanViewfinderMode(false)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PixiPitchBlack)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ZONE 1: TOP TELEMETRY & GLOBAL SYSTEM ACTIONS BAR
            // Always mounted so the single Eye button stays anchored at top-right in Clean Viewfinder Mode.
            TopHudBar(
                state = state,
                onCycleMeteringMode = { viewModel.commandBus.cycleExposureMeteringMode() },
                onToggleCleanView = { viewModel.commandBus.toggleCleanViewfinderMode() },
                onToggleAiDrawer = { viewModel.commandBus.toggleAiDrawer() },
                onOpenSettings = { viewModel.commandBus.toggleSettingsModal() },
                modifier = Modifier.zIndex(20f)
            )

            // ZONE 2: CENTER FULL-BLEED VIEWFINDER + LEFT/RIGHT ERGONOMIC RAILS + OVERLAYS
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .zIndex(0f)
                    .clipToBounds()
            ) {
                ViewfinderZone(
                    state = state,
                    histogram = histogram,
                    horizon = horizon,
                    onPreviewViewReady = { pv -> previewViewRef = pv },
                    onTapToFocus = { x, y -> cameraManager.tapToFocus(x, y, state.meteringMode) },
                    onExposureBiasChange = { ev -> viewModel.commandBus.setExposure(ev) },
                    onCycleHistogramMode = { viewModel.commandBus.cycleHistogramMode() },
                    onPinchZoom = { scaleFactor ->
                        val nextZoom = (state.optics.zoomRatio * scaleFactor).coerceIn(0.6f, 8.0f)
                        viewModel.commandBus.setZoomRatio(nextZoom)
                    },
                    onSwipePreset = { step -> viewModel.commandBus.cyclePreset(step) },
                    onDoubleTapFlipLens = { viewModel.commandBus.flipFrontRearLens() },
                    onSelectFlashTorch = { mode -> viewModel.commandBus.setFlashTorchMode(mode) },
                    onCycleSelfTimer = { viewModel.commandBus.cycleSelfTimer() },
                    onToggleAeAfLock = { viewModel.commandBus.toggleAeAfLock() },
                    onToggleSplitWipe = { viewModel.commandBus.toggleSplitWipe() },
                    onLoadSlot = { slot -> viewModel.commandBus.loadMemorySlot(slot) },
                    onSaveSlot = { slot -> viewModel.commandBus.saveMemorySlot(slot) },
                    onInstantNoneClear = { viewModel.commandBus.applyNoneOriginalPreset() },
                    onSelectGrid = { mode -> viewModel.commandBus.setGridMode(mode) },
                    onToggleFocusPeaking = { viewModel.commandBus.toggleFocusPeaking() },
                    onToggleExposureZebras = { viewModel.commandBus.toggleExposureZebras() },
                    onToggleFalseColor = { viewModel.commandBus.toggleFalseColor() },
                    onToggleHorizonLevel = { viewModel.commandBus.toggleHorizonLevel() },
                    onSplitWipeDrag = { pos -> viewModel.commandBus.setSplitWipePosition(pos) },
                    onLoupeChanged = { active, nx, ny ->
                        if (active) previewViewRef?.let { cameraManager.updateSplitScreenAxis(it) }
                        viewModel.updateLoupe(active, nx, ny)
                    },
                    onCancelTimer = { viewModel.cancelSelfTimer() },
                    modifier = Modifier.fillMaxSize()
                )

                // Compact Non-Blocking Gemini BYOK AI Colorist Drawer above the dock
                if (state.showAiDrawer && !showQrScanner) {
                    AiColoristDrawer(
                        state = state,
                        onSubmitPrompt = { prompt -> viewModel.runAiViewfinderGrade(prompt) },
                        onPickReferenceImage = { notes ->
                            pendingAiDirection = notes
                            aiReferencePhotoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onOpenKeySettings = {
                            viewModel.commandBus.setAiDrawerOpen(false)
                            viewModel.commandBus.setCleanViewfinderMode(false)
                            viewModel.commandBus.setSettingsModalOpen(true)
                        },
                        onClearLogs = { viewModel.clearAiLogs() },
                        onClose = { viewModel.commandBus.setAiDrawerOpen(false) },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }

                // Live Offline QR Code Preset Scanner Overlay
                if (showQrScanner) {
                    ScanPresetQrOverlay(
                        onScanTick = { viewModel.scanCurrentFrameForQrPreset() },
                        onPresetScanned = { decoded ->
                            showQrScanner = false
                            viewModel.applyScannedQrPreset(decoded)
                        },
                        onPickQrPhoto = {
                            qrPhotoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onClose = { showQrScanner = false },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // ZONE 4: COLLAPSIBLE FIXED-HEIGHT MODULAR DOCK (Smoothly fades out in Clean Viewfinder Mode)
            AnimatedVisibility(
                visible = !state.cleanViewfinderMode,
                enter = fadeIn(tween(220)) + expandVertically(tween(220)),
                exit = fadeOut(tween(220)) + shrinkVertically(tween(220)),
                modifier = Modifier.zIndex(20f)
            ) {
                ModularDock(
                    state = state,
                    commandBus = viewModel.commandBus,
                    onSaveCustomPreset = { name, category, lockWb, lockEv ->
                        viewModel.saveCurrentAsPreset(
                            presetName = name,
                            category = category,
                            lockWhiteBalance = lockWb,
                            lockExposureEv = lockEv
                        )
                    },
                    onBakePresetStack = { name, category, lockWb, lockEv ->
                        viewModel.bakeCurrentPresetStack(
                            newPresetName = name,
                            category = category,
                            lockWhiteBalance = lockWb,
                            lockExposureEv = lockEv
                        )
                    },
                    onOverwritePreset = { preset -> viewModel.overwriteUserPresetWithCurrent(preset) },
                    onDuplicateAndTweakPreset = { preset -> viewModel.duplicateAndTweakPreset(preset) },
                    onRenamePreset = { preset, newName -> viewModel.renameUserPreset(preset, newName) },
                    onShareSpecificPresetQr = { preset ->
                        qrTargetPreset = preset
                        showShareQrDialog = true
                    },
                    onSharePresetJsonFile = { preset -> viewModel.sharePresetAsPixiJsonFile(preset) },
                    onExportPreset = { name -> viewModel.saveCurrentAsPreset(name) },
                    onExportPresetExternal = { name ->
                        pendingExportName = name.ifBlank { "pixi_preset" }
                        val fileName = "${pendingExportName.lowercase().replace(Regex("[^a-z0-9_-]"), "_")}.pixi.json"
                        exportPresetLauncher.launch(fileName)
                    },
                    onImportPresetExternal = {
                        importPresetLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    onDeletePreset = { id -> viewModel.deletePreset(id) },
                    onShareQr = {
                        qrTargetPreset = null
                        showShareQrDialog = true
                    },
                    onScanQr = {
                        viewModel.commandBus.setAiDrawerOpen(false)
                        showQrScanner = true
                    },
                    onCatalogUrlChange = { url -> viewModel.updateCatalogUrl(url) },
                    onRefreshCatalog = { viewModel.fetchRemoteLutCatalog() },
                    onImportLocalCube = {
                        importCubeLauncher.launch(arrayOf("*/*"))
                    },
                    onDownloadLut = { item -> viewModel.downloadAndActivateLut(item) },
                    onDeleteLut = { item -> viewModel.deleteDownloadedLut(item) }
                )
            }

            // ZONE 5: BOTTOM SHUTTER DECK (Clean Mode keeps centered Shutter only)
            BottomCaptureBar(
                state = state,
                onShutterClick = triggerShutterAction,
                onOpenMediaViewer = {
                    if (state.lastCapturedMedia != null) {
                        showMediaViewer = true
                    }
                },
                onSelectLens = { lens -> viewModel.commandBus.selectLens(lens) },
                onSelectFocalSnap = { zoom -> viewModel.commandBus.selectFocalSnap(zoom) },
                onToggleMode = { mode -> viewModel.commandBus.setCameraMode(mode) },
                onUndoCC = { viewModel.commandBus.undoLastCC() },
                onCompareHoldChanged = { bypass -> viewModel.commandBus.setCompareOriginal(bypass) },
                modifier = Modifier.zIndex(20f)
            )
        }

        // Full-Screen Machined System & Hardware Settings Modal Sheet
        if (state.showSettingsModal) {
            SettingsModalSheet(
                state = state,
                commandBus = viewModel.commandBus,
                registeredAiTools = viewModel.registeredAiTools,
                onImportLocalCube = {
                    importCubeLauncher.launch(arrayOf("*/*"))
                },
                onImportPresetPack = {
                    importPresetLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                onExportAllCustomPresets = { viewModel.exportAllCustomPresets() },
                onExportFullBackup = { viewModel.exportFullBackup() },
                onSaveApiKey = { key -> viewModel.saveGeminiByokKey(key) },
                onClearApiKey = { viewModel.clearGeminiByokKey() },
                onDismiss = { viewModel.commandBus.setSettingsModalOpen(false) },
                modifier = Modifier.zIndex(40f)
            )
        }

        val latestMedia = state.lastCapturedMedia
        if (showMediaViewer && latestMedia != null) {
            MediaViewerOverlay(
                media = latestMedia,
                onClose = { showMediaViewer = false }
            )
        }

        if (showShareQrDialog) {
            val target = qrTargetPreset
            val initialTitle = target?.name?.replace(Regex("^\\d{2}\\.\\s*"), "")
                ?: state.activeLutName
                ?: "PIXI Grade"
            SharePresetQrDialog(
                initialName = initialTitle,
                activeLutName = target?.activeLutName ?: state.activeLutName,
                onGenerateQr = { name ->
                    if (target != null) {
                        viewModel.generatePresetQr(target, name)
                    } else {
                        viewModel.generateCurrentPresetQr(name)
                    }
                },
                onDismiss = {
                    showShareQrDialog = false
                    qrTargetPreset = null
                }
            )
        }
    }
}

@Composable
private fun CameraPermissionGate(
    onRequestPermissions: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PixiPitchBlack)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(PixiObsidian)
                .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Camera,
                contentDescription = null,
                tint = PixiPureWhite,
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = stringResource(R.string.brand_wordmark),
                style = MaterialTheme.typography.displaySmall,
                color = PixiPureWhite
            )
            Text(
                text = stringResource(R.string.permission_camera_title),
                style = MaterialTheme.typography.titleSmall,
                color = PixiSecondarySilver
            )
            Text(
                text = stringResource(R.string.permission_camera_rationale),
                style = MaterialTheme.typography.bodyMedium,
                color = PixiSecondarySilver,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(PixiPureWhite)
                    .testTag("grant_camera_permission_button")
                    .clickable(onClick = onRequestPermissions),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.permission_grant_button),
                    style = MaterialTheme.typography.labelLarge,
                    color = PixiPitchBlack
                )
            }
        }
    }
}
