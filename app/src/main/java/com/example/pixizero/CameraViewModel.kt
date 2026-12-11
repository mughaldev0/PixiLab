package com.example.pixizero

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaActionSound
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.pixizero.ai.GeminiColoristAgent
import com.example.pixizero.camera.HorizonSensorTracker
import com.example.pixizero.data.FactoryPresets
import com.example.pixizero.data.LutRepository
import com.example.pixizero.data.PresetRepository
import com.example.pixizero.data.QrPresetManager
import com.example.pixizero.data.SecureKeyRepository
import com.example.pixizero.data.SettingsPreferences
import com.example.pixizero.gl.CameraShaderRenderer
import com.example.pixizero.gl.CubeLutParser
import com.example.pixizero.gl.Lut3DData
import com.example.pixizero.gl.PresetStackCompositor
import com.example.pixizero.gl.ShaderUniformSnapshot
import com.example.pixizero.gl.ToneCurveBaker
import com.example.pixizero.state.AiActionLogEntry
import com.example.pixizero.state.CCLayer
import com.example.pixizero.state.CameraCommandBus
import com.example.pixizero.state.CameraState
import com.example.pixizero.state.CameraStateController
import com.example.pixizero.state.CapturedMedia
import com.example.pixizero.state.DockTab
import com.example.pixizero.state.DriveMode
import com.example.pixizero.state.ExposureMeteringMode
import com.example.pixizero.state.FlashTorchMode
import com.example.pixizero.state.HistogramData
import com.example.pixizero.state.HorizonState
import com.example.pixizero.state.LutItem
import com.example.pixizero.state.LutSlotBinding
import com.example.pixizero.state.OpticsState
import com.example.pixizero.state.PixiPreset
import com.example.pixizero.state.PresetCategory
import com.example.pixizero.state.PresetFilterCategory
import com.example.pixizero.state.RegisteredAiTool
import com.example.pixizero.state.SelfTimerOption
import com.example.pixizero.state.VolumeKeyAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

/**
 * Primary ViewModel for PIXI ZERO.
 * Owns the OpenGL ES 3.0 [CameraShaderRenderer], centralized [CameraStateController] ([CameraCommandBus]),
 * 2-axis [HorizonSensorTracker], LUT Vault repository, JSON Preset + C1/C2/C3 memory slot persistence,
 * and EncryptedSharedPreferences BYOK key vault.
 */
class CameraViewModel(application: Application) : AndroidViewModel(application) {

    private val lutRepository = LutRepository(application)
    private val presetRepository = PresetRepository(application)
    private val secureKeyRepository = SecureKeyRepository(application)
    private val settingsPreferences = SettingsPreferences(application)
    private val horizonTracker = HorizonSensorTracker(application)
    private val aiColoristAgent = GeminiColoristAgent()

    private val _histogram = MutableStateFlow(HistogramData())
    val histogram: StateFlow<HistogramData> = _histogram.asStateFlow()
    val horizon: StateFlow<HorizonState> = horizonTracker.horizon

    private val _opticsHardwareCallback = MutableStateFlow<((OpticsState) -> Unit)?>(null)
    private val _meteringModeCallback = MutableStateFlow<((ExposureMeteringMode) -> Unit)?>(null)
    private val _flashTorchCallback = MutableStateFlow<((FlashTorchMode) -> Unit)?>(null)
    private val _aeAfLockCallback = MutableStateFlow<((Boolean) -> Unit)?>(null)
    private var selfTimerJob: Job? = null
    private val shutterSound: MediaActionSound? = runCatching {
        MediaActionSound().apply { load(MediaActionSound.SHUTTER_CLICK) }
    }.getOrNull()

    val renderer: CameraShaderRenderer = CameraShaderRenderer(
        onTelemetryUpdate = { fps, passMs ->
            controller.updateInternalState { s ->
                s.copy(
                    telemetry = s.telemetry.copy(
                        liveFps = fps,
                        gpuPassMs = passMs
                    )
                )
            }
        },
        onHistogramUpdate = { data ->
            _histogram.value = data
        }
    )

    private val controller: CameraStateController = CameraStateController(
        onUniformsChanged = { snapshot ->
            renderer.updateUniforms(snapshot)
        },
        onToneCurveChanged = { curveLayer ->
            bakeAndUploadCurve(curveLayer)
        },
        onMergedToneCurveChanged = { bakedCurve ->
            renderer.uploadToneCurve(bakedCurve)
        },
        onLutBindingsChanged = { bindings ->
            syncMultiLutSlotsAsync(bindings)
        },
        onOpticsChanged = { optics ->
            _opticsHardwareCallback.value?.invoke(optics)
            controller.updateInternalState { s ->
                s.copy(
                    telemetry = s.telemetry.copy(
                        liveKelvin = optics.whiteBalanceKelvin
                    )
                )
            }
        },
        onMeteringModeChanged = { mode ->
            _meteringModeCallback.value?.invoke(mode)
            autoClearStatusBanner()
        },
        onFlashTorchChanged = { mode ->
            _flashTorchCallback.value?.invoke(mode)
            autoClearStatusBanner()
        },
        onAeAfLockChanged = { locked ->
            _aeAfLockCallback.value?.invoke(locked)
            autoClearStatusBanner()
        },
        onLoadLutFile = { path, lutId, _ ->
            loadLutFileAsync(path, lutId)
        },
        onLoadBuiltInLut = { lutId, _ ->
            loadBuiltInLutAsync(lutId)
        },
        onClearLutGpu = {
            renderer.clearLut()
        },
        onPersistMemorySlot = { slotData ->
            viewModelScope.launch(Dispatchers.IO) {
                presetRepository.saveMemorySlot(slotData)
            }
            autoClearStatusBanner()
        },
        onPersistSettings = { nextState ->
            settingsPreferences.saveFrom(nextState)
        }
    )

    val commandBus: CameraCommandBus = controller
    val state: StateFlow<CameraState> = controller.state
    val registeredAiTools: List<RegisteredAiTool> = controller.registeredAiTools

    private var remoteCatalogCache: List<LutItem> = emptyList()
    private val lutDataCache = java.util.concurrent.ConcurrentHashMap<String, Lut3DData>()
    private val boundSlotLutKeys = arrayOfNulls<String>(3)

    init {
        controller.updateInternalState { settingsPreferences.loadInto(it) }
        refreshLocalVaultAndPresets()
        refreshApiKeyStatus()
        renderer.updateUniforms(ShaderUniformSnapshot.fromCameraState(state.value))
    }

    fun setHorizonTrackingActive(active: Boolean) {
        if (active) horizonTracker.start() else horizonTracker.stop()
    }

    fun attachHardwareOpticsApplier(applier: (OpticsState) -> Unit) {
        _opticsHardwareCallback.value = applier
    }

    fun attachMeteringModeApplier(applier: (ExposureMeteringMode) -> Unit) {
        _meteringModeCallback.value = applier
    }

    fun attachFlashTorchApplier(applier: (FlashTorchMode) -> Unit) {
        _flashTorchCallback.value = applier
    }

    fun attachAeAfLockApplier(applier: (Boolean) -> Unit) {
        _aeAfLockCallback.value = applier
    }

    fun playShutterSoundIfEnabled() {
        if (state.value.shutterSoundEnabled) {
            runCatching { shutterSound?.play(MediaActionSound.SHUTTER_CLICK) }
        }
    }

    fun triggerShutterFlash() {
        controller.updateInternalState { it.copy(shutterFlashToken = System.currentTimeMillis()) }
    }

    fun handleVolumeKey(direction: Int, onTriggerShutter: () -> Unit) {
        val current = state.value
        when (current.volumeKeyAction) {
            VolumeKeyAction.SHUTTER -> onTriggerShutter()
            VolumeKeyAction.ZOOM -> {
                val nextZoom = (current.optics.zoomRatio + direction * 0.25f).coerceIn(0.6f, 8.0f)
                commandBus.setZoomRatio(nextZoom)
                postStatusMessage(String.format(Locale.US, "ZOOM %.2f×", nextZoom))
            }
            VolumeKeyAction.EV_BIAS -> {
                val nextEv = (current.optics.exposureEv + direction * 0.3f).coerceIn(-3.0f, 3.0f)
                commandBus.setExposure(nextEv)
                postStatusMessage(String.format(Locale.US, "EXPOSURE %+.1f EV", nextEv))
            }
            VolumeKeyAction.PRESET_CYCLE -> {
                commandBus.cyclePreset(direction)
                autoClearStatusBanner()
            }
        }
    }

    fun captureWithDriveMode(executeSingleCapture: suspend () -> Unit) {
        if (selfTimerJob?.isActive == true) {
            cancelSelfTimer()
            return
        }
        val timer = state.value.selfTimer
        val driveMode = state.value.driveMode

        selfTimerJob = viewModelScope.launch {
            try {
                if (timer != SelfTimerOption.OFF) {
                    for (sec in timer.seconds downTo 1) {
                        controller.updateInternalState { it.copy(timerCountdownRemaining = sec) }
                        delay(1000L)
                    }
                    controller.updateInternalState { it.copy(timerCountdownRemaining = null) }
                }

                when (driveMode) {
                    DriveMode.SINGLE -> {
                        playShutterSoundIfEnabled()
                        triggerShutterFlash()
                        executeSingleCapture()
                    }
                    DriveMode.BURST_3 -> {
                        for (shot in 1..3) {
                            controller.updateInternalState { it.copy(statusBanner = "BURST $shot / 3") }
                            playShutterSoundIfEnabled()
                            triggerShutterFlash()
                            executeSingleCapture()
                            if (shot < 3) delay(160L)
                        }
                        postStatusMessage("BURST 3× SAVED")
                    }
                    DriveMode.AEB_3 -> {
                        val originalEv = state.value.optics.exposureEv
                        val offsets = listOf(-1.0f, 0.0f, 1.0f)
                        try {
                            offsets.forEachIndexed { idx, offset ->
                                val targetEv = (originalEv + offset).coerceIn(-3.0f, 3.0f)
                                commandBus.setExposure(targetEv)
                                controller.updateInternalState {
                                    it.copy(
                                        statusBanner = String.format(
                                            Locale.US,
                                            "AEB %d/3 (%+.1f EV)",
                                            idx + 1,
                                            targetEv
                                        )
                                    )
                                }
                                delay(260L)
                                playShutterSoundIfEnabled()
                                triggerShutterFlash()
                                executeSingleCapture()
                            }
                        } finally {
                            commandBus.setExposure(originalEv)
                        }
                        postStatusMessage("AEB ±1EV BRACKET SAVED")
                    }
                }
            } finally {
                controller.updateInternalState { it.copy(timerCountdownRemaining = null) }
            }
        }
    }

    fun cancelSelfTimer() {
        selfTimerJob?.cancel()
        selfTimerJob = null
        controller.updateInternalState { it.copy(timerCountdownRemaining = null, statusBanner = "TIMER CANCELLED") }
        autoClearStatusBanner()
    }

    fun onSensorTelemetry(iso: Int, shutterNs: Long) {
        controller.updateInternalState { s ->
            val displayIso = if (s.optics.autoIso) iso else s.optics.iso
            val displayShutter = if (s.optics.autoShutter) shutterNs else s.optics.shutterSpeedNs
            s.copy(
                telemetry = s.telemetry.copy(
                    liveIso = displayIso,
                    liveShutterNs = displayShutter,
                    liveKelvin = s.optics.whiteBalanceKelvin
                )
            )
        }
    }

    fun onRecordingStateChanged(isRecording: Boolean, elapsedSeconds: Long) {
        controller.updateInternalState { s ->
            s.copy(isRecording = isRecording, recordingSeconds = elapsedSeconds)
        }
    }

    fun setCapturingPhoto(capturing: Boolean) {
        controller.updateInternalState { it.copy(isCapturingPhoto = capturing) }
    }

    fun onMediaSaved(media: CapturedMedia) {
        controller.updateInternalState { s ->
            val msg = if (media.isVideo) {
                "VIDEO SAVED: ${media.displayName}"
            } else if (media.cleanOriginalUriString != null) {
                "DUAL-SAVE COMPLETE (CC + RAW)"
            } else {
                "PHOTO SAVED: ${media.displayName}"
            }
            s.copy(
                lastCapturedMedia = media,
                capturedHistory = listOf(media) + s.capturedHistory.take(24),
                statusBanner = msg
            )
        }
        autoClearStatusBanner()
    }

    fun postStatusMessage(message: String) {
        controller.updateInternalState { it.copy(statusBanner = message) }
        autoClearStatusBanner()
    }

    private fun autoClearStatusBanner() {
        viewModelScope.launch {
            delay(2600L)
            controller.updateInternalState { it.copy(statusBanner = null) }
        }
    }

    fun updateCatalogUrl(url: String) {
        controller.updateInternalState { it.copy(catalogUrl = url) }
    }

    fun fetchRemoteLutCatalog(customUrl: String? = null) {
        val urlToFetch = (customUrl ?: state.value.catalogUrl).trim()
        controller.updateInternalState {
            it.copy(
                catalogUrl = urlToFetch,
                isCatalogLoading = true,
                catalogStatusMessage = "Fetching GitHub catalog..."
            )
        }
        viewModelScope.launch {
            val result = lutRepository.fetchRemoteCatalog(urlToFetch)
            result.onSuccess { remoteItems ->
                remoteCatalogCache = remoteItems
                rebuildMergedLutList()
                controller.updateInternalState {
                    it.copy(
                        isCatalogLoading = false,
                        catalogStatusMessage = "Loaded ${remoteItems.size} remote .cube LUTs"
                    )
                }
            }.onFailure { err ->
                controller.updateInternalState {
                    it.copy(
                        isCatalogLoading = false,
                        catalogStatusMessage = "Offline / Catalog unreachable (${err.localizedMessage ?: "error"}). Built-in & cached LUTs ready."
                    )
                }
            }
        }
    }

    fun downloadAndActivateLut(item: LutItem) {
        if (item.isDownloading) return
        updateLutItemInState(item.id) { it.copy(isDownloading = true, downloadProgress = 0.02f) }

        viewModelScope.launch {
            val result = lutRepository.downloadLut(item) { progress ->
                updateLutItemInState(item.id) { it.copy(isDownloading = true, downloadProgress = progress) }
            }
            result.onSuccess { file ->
                remoteCatalogCache = remoteCatalogCache.map { cached ->
                    if (cached.id == item.id) {
                        cached.copy(
                            isDownloaded = true,
                            isDownloading = false,
                            downloadProgress = 1f,
                            localPath = file.absolutePath
                        )
                    } else cached
                }
                rebuildMergedLutList()
                commandBus.applyLutFromFile(file.absolutePath, item.id, item.name)
                postStatusMessage("LUT ACTIVE: ${item.name}")
            }.onFailure { err ->
                updateLutItemInState(item.id) { it.copy(isDownloading = false, downloadProgress = 0f) }
                postStatusMessage("LUT download failed: ${err.localizedMessage}")
            }
        }
    }

    fun deleteDownloadedLut(item: LutItem) {
        if (item.isBuiltIn) return
        if (lutRepository.deleteLocalLut(item.id)) {
            if (state.value.activeLutId == item.id) {
                commandBus.clearLut()
            }
            remoteCatalogCache = remoteCatalogCache.map {
                if (it.id == item.id) it.copy(isDownloaded = false, localPath = null, downloadProgress = 0f) else it
            }
            rebuildMergedLutList()
            postStatusMessage("DELETED LUT: ${item.name}")
        }
    }

    fun importLocalCubeFromUri(uri: Uri) {
        viewModelScope.launch {
            val result = lutRepository.importLocalCubeFromUri(uri)
            result.onSuccess { imported ->
                rebuildMergedLutList()
                val path = imported.localPath
                if (path != null) {
                    commandBus.applyLutFromFile(path, imported.id, imported.name)
                }
                postStatusMessage("IMPORTED .CUBE: ${imported.name}")
            }.onFailure { err ->
                postStatusMessage("LUT import failed: ${err.localizedMessage}")
            }
        }
    }

    fun saveCurrentAsPreset(
        presetName: String,
        category: PresetCategory = PresetCategory.CUSTOM,
        lockWhiteBalance: Boolean = false,
        lockExposureEv: Boolean = false
    ): PixiPreset {
        val userCount = state.value.savedPresets.count { !it.isFactory }
        val cleanName = presetName.trim().ifBlank { "PIXI Look ${userCount + 1}" }
        val current = state.value
        val (sHex, mHex, hHex) = FactoryPresets.derivePreviewSwatch(current.ccLayers)
        val preset = PixiPreset(
            id = "user_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            createdAtEpochMs = System.currentTimeMillis(),
            layers = current.ccLayers,
            activeLutId = current.activeLutId,
            activeLutName = current.activeLutName,
            activeLutPath = current.activeLutPath,
            category = category,
            isFactory = false,
            lockedWhiteBalanceKelvin = if (lockWhiteBalance) current.optics.whiteBalanceKelvin else null,
            lockedExposureEv = if (lockExposureEv) current.optics.exposureEv else null,
            previewShadowHex = sHex,
            previewMidtoneHex = mHex,
            previewHighlightHex = hHex
        )
        viewModelScope.launch(Dispatchers.IO) {
            presetRepository.savePreset(preset)
            val all = presetRepository.loadAllPresets()
            controller.updateInternalState {
                it.copy(
                    savedPresets = all,
                    activePresetId = preset.id,
                    statusBanner = "SAVED PRESET: ${cleanName.uppercase()}.PIXI.JSON"
                )
            }
            autoClearStatusBanner()
        }
        return preset
    }

    /**
     * Flattens the entire active Multi-Preset Layer Stack into a single unified `.pixi.json` preset
     * complete with auto-generated recipe summary badge, saved into `MY PRESETS`.
     */
    fun bakeCurrentPresetStack(
        newPresetName: String,
        category: PresetCategory = PresetCategory.CUSTOM,
        lockWhiteBalance: Boolean = false,
        lockExposureEv: Boolean = false
    ): PixiPreset? {
        val current = state.value
        val stack = current.presetStack
        if (stack.isEmpty()) {
            return saveCurrentAsPreset(newPresetName, category, lockWhiteBalance, lockExposureEv)
        }
        val mixCount = current.savedPresets.count { !it.isFactory }
        val resolvedName = newPresetName.trim().ifBlank { "Mixed Look ${mixCount + 1}" }
        val baked = PresetStackCompositor.bakeToUnifiedPreset(
            stack = stack,
            soloInstanceId = current.soloPresetLayerId,
            newName = resolvedName,
            category = category,
            optics = current.optics,
            lockWhiteBalance = lockWhiteBalance,
            lockExposureEv = lockExposureEv
        )
        viewModelScope.launch(Dispatchers.IO) {
            presetRepository.savePreset(baked)
            val all = presetRepository.loadAllPresets()
            withContext(Dispatchers.Main) {
                controller.updateInternalState {
                    it.copy(
                        savedPresets = all,
                        showPresetStackDrawer = false
                    )
                }
                commandBus.applyFullPreset(baked)
                postStatusMessage("BAKED PRESET: ${baked.name.uppercase()}")
            }
        }
        return baked
    }

    fun overwriteUserPresetWithCurrent(target: PixiPreset) {
        if (target.isFactory) {
            postStatusMessage("FACTORY PRESET IS READ-ONLY — USE DUPLICATE")
            return
        }
        val current = state.value
        val (sHex, mHex, hHex) = FactoryPresets.derivePreviewSwatch(current.ccLayers)
        val updated = target.copy(
            layers = current.ccLayers,
            activeLutId = current.activeLutId,
            activeLutName = current.activeLutName,
            activeLutPath = current.activeLutPath,
            previewShadowHex = sHex,
            previewMidtoneHex = mHex,
            previewHighlightHex = hHex,
            createdAtEpochMs = System.currentTimeMillis()
        )
        viewModelScope.launch(Dispatchers.IO) {
            presetRepository.overwritePreset(target, updated).onSuccess { saved ->
                val all = presetRepository.loadAllPresets()
                controller.updateInternalState {
                    it.copy(
                        savedPresets = all,
                        activePresetId = saved.id,
                        statusBanner = "OVERWRITTEN: ${saved.name.uppercase()}"
                    )
                }
                autoClearStatusBanner()
            }.onFailure { err ->
                postStatusMessage("Overwrite failed: ${err.localizedMessage}")
            }
        }
    }

    fun duplicateAndTweakPreset(source: PixiPreset) {
        viewModelScope.launch(Dispatchers.IO) {
            presetRepository.duplicatePreset(source).onSuccess { duplicated ->
                val all = presetRepository.loadAllPresets()
                withContext(Dispatchers.Main) {
                    controller.updateInternalState { it.copy(savedPresets = all) }
                    commandBus.applyFullPreset(duplicated)
                    commandBus.selectDockTab(DockTab.CC_STACK)
                    commandBus.setDockExpanded(true)
                    postStatusMessage("DUPLICATED: ${duplicated.name.uppercase()} — READY TO TWEAK")
                }
            }.onFailure { err ->
                postStatusMessage("Duplicate failed: ${err.localizedMessage}")
            }
        }
    }

    fun renameUserPreset(target: PixiPreset, newName: String) {
        if (target.isFactory) return
        viewModelScope.launch(Dispatchers.IO) {
            presetRepository.renamePreset(target, newName).onSuccess { renamed ->
                val all = presetRepository.loadAllPresets()
                controller.updateInternalState {
                    it.copy(
                        savedPresets = all,
                        statusBanner = "RENAMED TO ${renamed.name.uppercase()}"
                    )
                }
                autoClearStatusBanner()
            }.onFailure { err ->
                postStatusMessage(err.localizedMessage ?: "Rename failed")
            }
        }
    }

    /**
     * Exports any preset as a `.pixi.json` file via Android's native Share Sheet (`FileProvider`).
     */
    fun sharePresetAsPixiJsonFile(preset: PixiPreset) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = presetRepository.createShareablePresetUri(preset)
            result.onSuccess { (uri, fileName) ->
                withContext(Dispatchers.Main) {
                    val app = getApplication<Application>()
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "PIXI ZERO Preset — ${preset.name}")
                        putExtra(Intent.EXTRA_TITLE, fileName)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val chooser = Intent.createChooser(shareIntent, "Export $fileName").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching { app.startActivity(chooser) }
                        .onSuccess { postStatusMessage("SHARING $fileName") }
                        .onFailure { err -> postStatusMessage("Share sheet error: ${err.localizedMessage}") }
                }
            }.onFailure { err ->
                postStatusMessage("Export failed: ${err.localizedMessage}")
            }
        }
    }

    fun updateLoupe(enabled: Boolean, normX: Float, normY: Float) {
        renderer.updateLoupe(enabled, normX, normY)
        commandBus.setLoupeState(enabled, normX, normY)
    }

    fun exportAllCustomPresets() {
        viewModelScope.launch(Dispatchers.IO) {
            val result = presetRepository.createShareableAllPresetsPackUri(state.value.savedPresets)
            result.onSuccess { (uri, fileName) ->
                withContext(Dispatchers.Main) {
                    val app = getApplication<Application>()
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "PIXI ZERO Custom Presets Pack")
                        putExtra(Intent.EXTRA_TITLE, fileName)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val chooser = Intent.createChooser(shareIntent, "Export Custom Presets Pack").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching { app.startActivity(chooser) }
                        .onSuccess { postStatusMessage("Exporting custom preset pack") }
                        .onFailure { err -> postStatusMessage("Share error: ${err.localizedMessage}") }
                }
            }.onFailure { err ->
                postStatusMessage(err.localizedMessage ?: "No custom presets to export")
            }
        }
    }

    /**
     * Exports a complete portable backup (.pixi.json) containing all custom presets,
     * baked multi-layer mixes, C1/C2/C3 memory slots, and starred favorites.
     */
    fun exportFullBackup() {
        val current = state.value
        viewModelScope.launch(Dispatchers.IO) {
            val result = presetRepository.createShareableFullBackupUri(
                presets = current.savedPresets,
                memorySlots = current.memorySlots,
                favoritePresetIds = current.favoritePresetIds
            )
            result.onSuccess { (uri, fileName) ->
                withContext(Dispatchers.Main) {
                    val app = getApplication<Application>()
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "PIXI ZERO Full Backup")
                        putExtra(Intent.EXTRA_TITLE, fileName)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val chooser = Intent.createChooser(shareIntent, "Export Full Backup").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching { app.startActivity(chooser) }
                        .onSuccess { postStatusMessage("Exporting full backup (.pixi.json)") }
                        .onFailure { err -> postStatusMessage("Share error: ${err.localizedMessage}") }
                }
            }.onFailure { err ->
                postStatusMessage("Backup export failed: ${err.localizedMessage}")
            }
        }
    }

    fun exportCurrentPresetToUri(uri: Uri, presetName: String) {
        val preset = saveCurrentAsPreset(presetName)
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val jsonText = presetRepository.encodePresetToJson(preset)
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(jsonText.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                postStatusMessage("Exported ${preset.name}.pixi.json")
            }.onFailure { err ->
                postStatusMessage("Export error: ${err.localizedMessage}")
            }
        }
    }

    /**
     * Imports a Full Backup (custom presets + baked mixes + C1/C2/C3 memory slots + favorites),
     * a multi-preset community pack, or a single `.pixi.json` preset file.
     */
    fun importPresetFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val raw = getApplication<Application>().contentResolver.openInputStream(uri)
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    ?: error("Unable to read preset or backup file")
                val payload = presetRepository.decodeFullBackupOrPresets(raw).getOrThrow()
                payload.presets.forEach { presetRepository.savePreset(it) }
                payload.memorySlots.forEach { presetRepository.saveMemorySlot(it) }
                val all = presetRepository.loadAllPresets()
                val restoredSlots = presetRepository.loadAllMemorySlots()
                withContext(Dispatchers.Main) {
                    controller.updateInternalState { s ->
                        val mergedFavs = s.favoritePresetIds + payload.favoritePresetIds
                        val updated = s.copy(
                            savedPresets = all,
                            memorySlots = restoredSlots,
                            favoritePresetIds = mergedFavs,
                            selectedPresetFilter = if (payload.presets.isNotEmpty()) PresetFilterCategory.MY_PRESETS else s.selectedPresetFilter
                        )
                        settingsPreferences.saveFrom(updated)
                        updated
                    }
                    payload.presets.firstOrNull()?.let { commandBus.applyFullPreset(it) }
                    val banner = when {
                        payload.isFullBackup -> "Restored ${payload.presets.size} presets & ${payload.memorySlots.size} memory slots"
                        payload.presets.size == 1 -> "Imported ${payload.presets.first().name}"
                        else -> "Imported ${payload.presets.size} presets"
                    }
                    postStatusMessage(banner)
                }
            }.onFailure { err ->
                postStatusMessage("Invalid preset or backup JSON: ${err.localizedMessage}")
            }
        }
    }

    fun deletePreset(id: String) {
        if (id.startsWith("factory_")) return
        viewModelScope.launch(Dispatchers.IO) {
            presetRepository.deletePreset(id)
            val all = presetRepository.loadAllPresets()
            controller.updateInternalState { s ->
                s.copy(
                    savedPresets = all,
                    activePresetId = if (s.activePresetId == id) null else s.activePresetId,
                    statusBanner = "PRESET DELETED"
                )
            }
            autoClearStatusBanner()
        }
    }

    fun saveGeminiByokKey(key: String) {
        if (key.isBlank()) return
        secureKeyRepository.saveGeminiApiKey(key)
        refreshApiKeyStatus()
        postStatusMessage("GEMINI BYOK KEY ENCRYPTED")
    }

    fun clearGeminiByokKey() {
        secureKeyRepository.clearGeminiApiKey()
        refreshApiKeyStatus()
        postStatusMessage("GEMINI BYOK KEY CLEARED")
    }

    // -------------------------------------------------------------------------
    // Phase 2: Gemini BYOK AI Colorist & Camera Orchestrator
    // -------------------------------------------------------------------------

    fun runAiViewfinderGrade(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty() || state.value.aiBusy) return
        val apiKey = secureKeyRepository.getGeminiApiKey()
        if (apiKey.isNullOrBlank()) {
            appendAiError("NO BYOK KEY — Configure Gemini API Key in SYSTEM tab.")
            postStatusMessage("SET GEMINI BYOK KEY IN SYSTEM TAB")
            return
        }

        controller.updateInternalState { it.copy(aiBusy = true, aiLastNote = "Capturing viewfinder frame & analyzing...") }
        viewModelScope.launch {
            val snapResult = captureSnapshotSuspend(maxDimension = 640, bypassCC = false)
            snapResult.onFailure { err ->
                controller.updateInternalState { it.copy(aiBusy = false, aiLastNote = null) }
                appendAiError("Viewfinder snapshot unavailable: ${err.localizedMessage}")
                return@launch
            }
            val bitmap = snapResult.getOrNull() ?: return@launch
            try {
                val result = aiColoristAgent.gradeLiveViewfinder(
                    apiKey = apiKey,
                    userPrompt = trimmed,
                    viewfinderBitmap = bitmap,
                    stateProvider = { state.value },
                    commandBus = commandBus,
                    onBakePresetStack = { name, cat ->
                        bakeCurrentPresetStack(newPresetName = name, category = cat)
                    }
                )
                handleAiExecutionResult(result)
            } finally {
                bitmap.recycle()
            }
        }
    }

    fun runAiReferenceColorMatch(imageUri: Uri, optionalDirection: String = "") {
        if (state.value.aiBusy) return
        val apiKey = secureKeyRepository.getGeminiApiKey()
        if (apiKey.isNullOrBlank()) {
            appendAiError("NO BYOK KEY — Configure Gemini API Key in Settings.")
            postStatusMessage("SET GEMINI BYOK KEY IN SETTINGS")
            return
        }

        controller.updateInternalState { it.copy(aiBusy = true, aiLastNote = "Analyzing reference still color science...") }
        viewModelScope.launch {
            val decoded = withContext(Dispatchers.IO) { decodeSampledBitmap(imageUri, maxDim = 768) }
            if (decoded == null) {
                controller.updateInternalState { it.copy(aiBusy = false, aiLastNote = null) }
                appendAiError("Could not decode selected reference image.")
                return@launch
            }
            try {
                val result = aiColoristAgent.matchReferenceStill(
                    apiKey = apiKey,
                    referenceBitmap = decoded,
                    optionalDirection = optionalDirection,
                    stateProvider = { state.value },
                    commandBus = commandBus,
                    onBakePresetStack = { name, cat ->
                        bakeCurrentPresetStack(newPresetName = name, category = cat)
                    }
                )
                handleAiExecutionResult(result)
            } finally {
                decoded.recycle()
            }
        }
    }

    fun clearAiLogs() {
        controller.updateInternalState { it.copy(aiLogs = emptyList(), aiLastNote = null) }
    }

    private fun handleAiExecutionResult(result: Result<GeminiColoristAgent.ExecutionReport>) {
        result.onSuccess { report ->
            controller.updateInternalState { s ->
                s.copy(
                    aiBusy = false,
                    aiLogs = (report.logs + s.aiLogs).take(30),
                    aiLastNote = report.assistantNote ?: "Applied ${report.appliedCallCount} camera adjustments."
                )
            }
            postStatusMessage("AI COLORIST: ${report.appliedCallCount} ADJUSTMENTS APPLIED")
        }.onFailure { err ->
            controller.updateInternalState { it.copy(aiBusy = false, aiLastNote = null) }
            appendAiError(err.localizedMessage ?: "Gemini request failed")
            postStatusMessage("AI ERROR: CHECK KEY / NETWORK")
        }
    }

    private fun appendAiError(message: String) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val entry = AiActionLogEntry(
            id = UUID.randomUUID().toString(),
            timestamp = ts,
            toolName = "ERROR",
            summary = message,
            isError = true
        )
        controller.updateInternalState { s ->
            s.copy(aiLogs = (listOf(entry) + s.aiLogs).take(30))
        }
    }

    // -------------------------------------------------------------------------
    // Phase 2: Offline QR Code Preset Share & Scan
    // -------------------------------------------------------------------------

    fun generateCurrentPresetQr(presetName: String): Result<Pair<String, Bitmap>> {
        val s = state.value
        val payload = QrPresetManager.encodePresetPayload(
            name = presetName.ifBlank { "PIXI Look" },
            layers = s.ccLayers,
            activeLutId = s.activeLutId,
            activeLutName = s.activeLutName
        )
        return QrPresetManager.generateQrBitmap(payload, sizePx = 640).map { bmp ->
            payload to bmp
        }
    }

    fun generatePresetQr(preset: PixiPreset, overrideName: String): Result<Pair<String, Bitmap>> {
        val cleanName = overrideName.ifBlank { preset.name.replace(Regex("^\\d{2}\\.\\s*"), "") }
        val payload = QrPresetManager.encodePresetPayload(
            name = cleanName,
            layers = preset.layers,
            activeLutId = preset.activeLutId,
            activeLutName = preset.activeLutName
        )
        return QrPresetManager.generateQrBitmap(payload, sizePx = 640).map { bmp ->
            payload to bmp
        }
    }

    suspend fun scanCurrentFrameForQrPreset(): PixiPreset? {
        val snap = captureSnapshotSuspend(maxDimension = 560, bypassCC = true).getOrNull() ?: return null
        return withContext(Dispatchers.Default) {
            try {
                val raw = QrPresetManager.scanQrFromBitmap(snap) ?: return@withContext null
                QrPresetManager.decodePresetPayload(raw).getOrNull()
            } finally {
                snap.recycle()
            }
        }
    }

    fun applyScannedQrPreset(preset: PixiPreset) {
        commandBus.applyPreset(preset)
        viewModelScope.launch(Dispatchers.IO) {
            presetRepository.savePreset(preset)
            val all = presetRepository.loadAllPresets()
            controller.updateInternalState { it.copy(savedPresets = all) }
        }
        postStatusMessage("QR PRESET APPLIED: ${preset.name.uppercase()}")
    }

    fun importQrPresetFromImageUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val bmp = decodeSampledBitmap(uri, maxDim = 1024)
            if (bmp == null) {
                postStatusMessage("Unable to open image for QR scan")
                return@launch
            }
            try {
                val raw = QrPresetManager.scanQrFromBitmap(bmp)
                if (raw == null) {
                    postStatusMessage("No QR code found in selected image")
                    return@launch
                }
                val decoded = QrPresetManager.decodePresetPayload(raw)
                decoded.onSuccess { preset ->
                    withContext(Dispatchers.Main) {
                        applyScannedQrPreset(preset)
                    }
                }.onFailure { err ->
                    postStatusMessage(err.localizedMessage ?: "Invalid PIXI ZERO QR code")
                }
            } finally {
                bmp.recycle()
            }
        }
    }

    private suspend fun captureSnapshotSuspend(
        maxDimension: Int,
        bypassCC: Boolean
    ): Result<Bitmap> = suspendCancellableCoroutine { cont ->
        renderer.capturePreviewSnapshot(maxDimension = maxDimension, bypassCC = bypassCC) { result ->
            if (cont.isActive) {
                cont.resume(result)
            } else {
                result.getOrNull()?.recycle()
            }
        }
    }

    private fun decodeSampledBitmap(uri: Uri, maxDim: Int): Bitmap? {
        val resolver = getApplication<Application>().contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        if (origW <= 0 || origH <= 0) return null

        var sampleSize = 1
        while (origW / sampleSize > maxDim * 2 || origH / sampleSize > maxDim * 2) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        }
    }

    private fun bakeAndUploadCurve(curveLayer: CCLayer) {
        val baked = ToneCurveBaker.bakeFromLayer(curveLayer)
        renderer.uploadToneCurve(baked)
    }

    private fun refreshApiKeyStatus() {
        val masked = secureKeyRepository.maskedKey()
        controller.updateInternalState {
            it.copy(
                geminiApiKeySaved = masked.isNotEmpty(),
                geminiApiKeyMasked = masked
            )
        }
    }

    private fun refreshLocalVaultAndPresets() {
        viewModelScope.launch(Dispatchers.IO) {
            val presets = presetRepository.loadAllPresets()
            val slots = presetRepository.loadAllMemorySlots()
            controller.updateInternalState {
                it.copy(
                    savedPresets = presets,
                    memorySlots = slots
                )
            }
            rebuildMergedLutList()
        }
    }

    private fun rebuildMergedLutList() {
        val builtIns = lutRepository.builtInLuts()
        val locals = lutRepository.scanLocalCubeFiles()
        val mergedById = LinkedHashMap<String, LutItem>()
        builtIns.forEach { mergedById[it.id] = it }
        locals.forEach { mergedById[it.id] = it }
        remoteCatalogCache.forEach { remote ->
            val existing = mergedById[remote.id]
            mergedById[remote.id] = if (existing != null && existing.isDownloaded) {
                remote.copy(isDownloaded = true, localPath = existing.localPath)
            } else {
                remote
            }
        }
        controller.updateInternalState { it.copy(lutCatalog = mergedById.values.toList()) }
    }

    private fun updateLutItemInState(id: String, transform: (LutItem) -> LutItem) {
        controller.updateInternalState { s ->
            s.copy(lutCatalog = s.lutCatalog.map { if (it.id == id) transform(it) else it })
        }
    }

    private fun loadLutFileAsync(path: String, lutId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val cacheKey = "file:$path"
            val cached = lutDataCache[cacheKey]
            if (cached != null) {
                boundSlotLutKeys[0] = cacheKey
                boundSlotLutKeys[1] = null
                boundSlotLutKeys[2] = null
                renderer.uploadLut(cached)
                return@launch
            }
            val result = CubeLutParser.parseFile(File(path), lutId)
            result.onSuccess { lutData ->
                lutDataCache[cacheKey] = lutData
                boundSlotLutKeys[0] = cacheKey
                boundSlotLutKeys[1] = null
                boundSlotLutKeys[2] = null
                renderer.uploadLut(lutData)
            }.onFailure { err ->
                postStatusMessage("LUT parse error: ${err.localizedMessage}")
            }
        }
    }

    private fun loadBuiltInLutAsync(lutId: String) {
        viewModelScope.launch(Dispatchers.Default) {
            val cacheKey = "builtin:$lutId"
            val lutData = lutDataCache.getOrPut(cacheKey) {
                CubeLutParser.generateBuiltInLut(lutId)
            }
            boundSlotLutKeys[0] = cacheKey
            boundSlotLutKeys[1] = null
            boundSlotLutKeys[2] = null
            renderer.uploadLut(lutData)
        }
    }

    /**
     * Synchronizes up to 3 simultaneous 3D LUT texture slots onto the single-pass GPU pipeline.
     * Uses an in-memory [lutDataCache] so tweaking blend modes, opacity, or order has zero I/O latency.
     */
    private fun syncMultiLutSlotsAsync(bindings: List<LutSlotBinding>) {
        viewModelScope.launch(Dispatchers.IO) {
            for (slot in 0..2) {
                val binding = bindings.getOrNull(slot)
                if (binding == null) {
                    if (boundSlotLutKeys[slot] != null) {
                        boundSlotLutKeys[slot] = null
                        renderer.clearLutSlot(slot)
                    }
                    continue
                }
                val cacheKey = if (binding.localPath != null) {
                    "file:${binding.localPath}"
                } else {
                    "builtin:${binding.lutId}"
                }
                if (boundSlotLutKeys[slot] == cacheKey) {
                    continue // Already bound in VRAM on this hardware slot
                }
                val lutData: Lut3DData? = lutDataCache[cacheKey] ?: if (binding.localPath != null) {
                    CubeLutParser.parseFile(File(binding.localPath), binding.lutId).getOrNull()
                } else {
                    CubeLutParser.generateBuiltInLut(binding.lutId)
                }
                if (lutData != null) {
                    lutDataCache[cacheKey] = lutData
                    boundSlotLutKeys[slot] = cacheKey
                    renderer.uploadLutSlot(slot, lutData)
                } else {
                    boundSlotLutKeys[slot] = null
                    renderer.clearLutSlot(slot)
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        selfTimerJob?.cancel()
        runCatching { shutterSound?.release() }
        horizonTracker.stop()
        renderer.release()
    }
}
