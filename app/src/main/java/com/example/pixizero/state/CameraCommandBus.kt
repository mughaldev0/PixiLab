package com.example.pixizero.state

import com.example.pixizero.gl.PresetStackCompositor
import com.example.pixizero.gl.ShaderUniformSnapshot
import com.example.pixizero.gl.ToneCurveTextureData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * Atomic, tool-ready command contract for PIXI ZERO.
 * Every UI control in Phase 1 AND every Gemini API Function Calling tool in Phase 2 (BYOK)
 * mutates camera optics, CC adjustment layers, tone curves, memory slots, and LUT state
 * exclusively through this bus.
 */
interface CameraCommandBus {
    // Hardware Optics (Camera2CameraControl)
    fun setExposure(ev: Float)
    fun setIso(iso: Int?)
    fun setShutterSpeed(ns: Long?)
    fun setFocusDistance(diopters: Float?)
    fun setWhiteBalance(kelvin: Int?)
    fun setZoomRatio(ratio: Float)
    fun selectOpticsParameter(param: OpticsParameter)
    fun setExposureMeteringMode(mode: ExposureMeteringMode)
    fun cycleExposureMeteringMode()

    // Stackable Color Correction Layers (Single-Pass GLSL Uniforms + 1D/3D LUT Textures)
    fun upsertCCLayer(layer: CCLayer)
    fun reorderCCLayers(fromIndex: Int, toIndex: Int)
    fun toggleCCLayer(id: String, enabled: Boolean)
    fun soloCCLayer(id: String)
    fun setCCLayerOpacity(id: String, opacity: Float)
    fun updateCCLayerParam(id: String, key: String, value: Float)
    fun resetToneCurveChannel(channel: ToneCurveChannel)
    fun applyLutFromFile(path: String, lutId: String? = null, lutName: String? = null)
    fun applyBuiltInLut(lutId: String, lutName: String)
    fun clearLut()
    fun clearCCLayersOnly()
    fun resetAllCC()
    fun applyNoneOriginalPreset()
    fun applyPreset(preset: PixiPreset)
    fun applyFullPreset(preset: PixiPreset)
    fun cyclePreset(step: Int)
    fun toggleFavoritePreset(presetId: String)
    fun setPresetSearchQuery(query: String)
    fun selectPresetFilter(filter: PresetFilterCategory)
    fun setPresetInspectorOpen(open: Boolean)
    fun applyQuickCcMacro(macro: QuickCcMacro)
    fun undoLastCC()

    // Multi-Preset Layer Compositor (Stackable Presets + Blend Modes + Inner Module Toggles)
    fun stackPresetLayer(
        preset: PixiPreset,
        blendMode: PresetBlendMode = PresetBlendMode.NORMAL,
        opacity: Float = 1.0f,
        enabledModules: Set<PresetInnerModule> = PresetInnerModule.ALL
    ): Int
    fun togglePresetLayerEnabled(instanceId: String, enabled: Boolean)
    fun soloPresetLayer(instanceId: String)
    fun setPresetLayerOpacity(instanceId: String, opacity: Float)
    fun setPresetLayerBlendMode(instanceId: String, blendMode: PresetBlendMode)
    fun togglePresetLayerModule(instanceId: String, module: PresetInnerModule, enabled: Boolean)
    fun updatePresetLayerOverride(instanceId: String, paramKey: String, value: Float)
    fun setPresetLayerLutIntensity(instanceId: String, intensity: Float)
    fun reorderPresetLayer(fromIndex: Int, toIndex: Int)
    fun removePresetLayer(instanceId: String)
    fun clearPresetStack()
    fun setPresetStackDrawerOpen(open: Boolean)

    // LUT Search & Filter
    fun setLutSearchQuery(query: String)
    fun selectLutCategory(category: String)

    // Quick Memory Slots (C1 / C2 / C3)
    fun saveMemorySlot(slot: Int)
    fun loadMemorySlot(slot: Int)
    fun assignPresetToMemorySlot(preset: PixiPreset, slot: Int)

    // Viewfinder & System Controls
    fun setCompareOriginal(bypass: Boolean)
    fun toggleSplitWipe()
    fun setSplitWipePosition(position: Float)
    fun setGridMode(mode: GridOverlayMode)
    fun cycleGridMode()
    fun setAnamorphicDesqueeze(desqueeze: AnamorphicDesqueeze)
    fun cycleAnamorphicDesqueeze()
    fun toggleFalseColor()
    fun toggleAiDrawer()
    fun setAiDrawerOpen(open: Boolean)
    fun toggleSettingsModal()
    fun setSettingsModalOpen(open: Boolean)
    fun toggleHistogram()
    fun setHistogramMode(mode: HistogramDisplayMode)
    fun cycleHistogramMode()
    fun toggleFocusPeaking()
    fun toggleExposureZebras()
    fun togglePeakingZebra()
    fun toggleHorizonLevel()
    fun setFlashTorchMode(mode: FlashTorchMode)
    fun cycleFlashTorchMode()
    fun setSelfTimer(timer: SelfTimerOption)
    fun cycleSelfTimer()
    fun setDriveMode(mode: DriveMode)
    fun cycleDriveMode()
    fun setVolumeKeyAction(action: VolumeKeyAction)
    fun setJpegQuality(quality: JpegQualityPreset)
    fun setMirrorFrontCamera(enabled: Boolean)
    fun setFrontSensorBoostEnabled(enabled: Boolean)
    fun setKeepScreenAwake(enabled: Boolean)
    fun setMaxScreenBrightness(enabled: Boolean)
    fun setSwipePresetsEnabled(enabled: Boolean)
    fun setDoubleTapFlipLens(enabled: Boolean)
    fun setShowQuickAccessRail(enabled: Boolean)
    fun setShowCenterCrosshair(enabled: Boolean)
    fun setShowSafeAreaGuide(enabled: Boolean)
    fun toggleCleanViewfinderMode()
    fun setCleanViewfinderMode(enabled: Boolean)
    fun toggleAeAfLock()
    fun setAeAfLocked(locked: Boolean)
    fun flipFrontRearLens()
    fun setCaptureAspectRatio(ratio: CaptureAspectRatio)
    fun setShutterSoundEnabled(enabled: Boolean)
    fun setHapticsEnabled(enabled: Boolean)
    fun setCameraMode(mode: CameraMode)
    fun setVideoResolution(resolution: VideoResolution)
    fun setVideoFrameRate(frameRate: VideoFrameRate)
    fun setDualSave(enabled: Boolean)
    fun setArchivalFrameStamp(enabled: Boolean)
    fun selectLens(lens: LensOption)
    fun selectFocalSnap(zoomRatio: Float)
    fun setLoupeState(enabled: Boolean, centerX: Float, centerY: Float)
    fun selectDockTab(tab: DockTab)
    fun toggleDockExpanded()
    fun setDockExpanded(expanded: Boolean)
}

private data class CcUndoSnapshot(
    val layers: List<CCLayer>,
    val activeLutId: String?,
    val activeLutName: String?,
    val activeLutPath: String?,
    val activePresetId: String?,
    val presetStack: List<StackedPresetLayer> = emptyList(),
    val soloPresetLayerId: String? = null,
    val activeLutBindings: List<LutSlotBinding> = emptyList()
)

/**
 * Centralized state controller managing the single immutable [StateFlow]<[CameraState]>
 * and immediately pushing lock-free [ShaderUniformSnapshot] updates to the GPU pipeline.
 */
class CameraStateController(
    private val onUniformsChanged: (ShaderUniformSnapshot) -> Unit,
    private val onToneCurveChanged: (CCLayer) -> Unit,
    private val onMergedToneCurveChanged: (ToneCurveTextureData) -> Unit,
    private val onLutBindingsChanged: (List<LutSlotBinding>) -> Unit,
    private val onOpticsChanged: (OpticsState) -> Unit,
    private val onMeteringModeChanged: (ExposureMeteringMode) -> Unit = {},
    private val onFlashTorchChanged: (FlashTorchMode) -> Unit,
    private val onAeAfLockChanged: (Boolean) -> Unit,
    private val onLoadLutFile: (path: String, lutId: String, lutName: String) -> Unit,
    private val onLoadBuiltInLut: (lutId: String, lutName: String) -> Unit,
    private val onClearLutGpu: () -> Unit,
    private val onPersistMemorySlot: (MemorySlotData) -> Unit,
    private val onPersistSettings: (CameraState) -> Unit
) : CameraCommandBus {

    private val _state = MutableStateFlow(CameraState())
    val state: StateFlow<CameraState> = _state.asStateFlow()

    private val undoStack = ArrayDeque<CcUndoSnapshot>()
    private var lastUndoPushMs = 0L

    private fun pushUndoSnapshot(s: CameraState, throttleMs: Long = 0L) {
        val now = System.currentTimeMillis()
        if (throttleMs > 0L && now - lastUndoPushMs < throttleMs) return
        lastUndoPushMs = now
        undoStack.addLast(
            CcUndoSnapshot(
                layers = s.ccLayers,
                activeLutId = s.activeLutId,
                activeLutName = s.activeLutName,
                activeLutPath = s.activeLutPath,
                activePresetId = s.activePresetId,
                presetStack = s.presetStack,
                soloPresetLayerId = s.soloPresetLayerId,
                activeLutBindings = s.activeLutBindings
            )
        )
        while (undoStack.size > 14) {
            undoStack.removeFirst()
        }
    }

    val registeredAiTools: List<RegisteredAiTool> = listOf(
        RegisteredAiTool(
            name = "set_camera_optics",
            parameters = "ev?, iso?, shutter_ns?, kelvin?, focus_mode?",
            description = "Controls Camera2 EV bias, ISO, shutter exposure time, Kelvin WB, and AF/MF.",
            domain = "OPTICS"
        ),
        RegisteredAiTool(
            name = "set_tone_layer",
            parameters = "enabled?, opacity?, exposure?, contrast?, highlights?, shadows?",
            description = "Configures GPU Tone & Exposure layer in the single-pass shader.",
            domain = "CC STACK"
        ),
        RegisteredAiTool(
            name = "set_color_split_layer",
            parameters = "enabled?, opacity?, saturation?, vibrance?, temp?, tint?, shadow_hue?, shadow_sat?, highlight_hue?, highlight_sat?",
            description = "Configures saturation, vibrance, temperature, tint, and shadow/highlight split toning.",
            domain = "CC STACK"
        ),
        RegisteredAiTool(
            name = "set_cinema_optics_layer",
            parameters = "enabled?, opacity?, halation?, vignette?, grain?",
            description = "Configures optical halation glow, radial lens vignette, and 35mm film grain.",
            domain = "CC STACK"
        ),
        RegisteredAiTool(
            name = "apply_lut_preset",
            parameters = "lut_name: String, intensity?: Float [0.0..1.0]",
            description = "Binds a built-in or downloaded .cube 3D LUT texture and sets blend intensity.",
            domain = "LUT VAULT"
        ),
        RegisteredAiTool(
            name = "stack_preset_layer",
            parameters = "preset_name, blend_mode?, opacity?, enabled_modules?",
            description = "Stacks a preset onto the live multi-preset compositor with blend mode, opacity, and selective inner modules.",
            domain = "PRESET STACK"
        ),
        RegisteredAiTool(
            name = "update_stacked_preset_layer",
            parameters = "layer_index, enabled?, opacity?, blend_mode?, module_toggles?, property_overrides?",
            description = "Enables, mutes, re-blends, toggles inner modules, or overrides parameters on an active stacked preset layer.",
            domain = "PRESET STACK"
        ),
        RegisteredAiTool(
            name = "reorder_or_remove_preset_layer",
            parameters = "layer_index: Int, action: UP | DOWN | REMOVE",
            description = "Reorders or removes a stacked preset layer and recomputes the single-pass GPU uniforms.",
            domain = "PRESET STACK"
        ),
        RegisteredAiTool(
            name = "bake_preset_stack",
            parameters = "new_preset_name: String, category?: String",
            description = "Flattens the active multi-preset mix into a single unified .pixi.json preset saved in MY PRESETS.",
            domain = "PRESET STACK"
        ),
        RegisteredAiTool(
            name = "set_anamorphic_desqueeze",
            parameters = "factor: 1.0 | 1.33 | 1.55 | 2.0",
            description = "Sets GPU horizontal anamorphic de-squeeze factor for preview and recording.",
            domain = "OPTICS"
        ),
        RegisteredAiTool(
            name = "reset_all_cc",
            parameters = "none",
            description = "Resets all Color Correction layers, multi-preset stack, tone curves, solo state, and active LUTs.",
            domain = "CC STACK"
        )
    )

    internal fun updateInternalState(transform: (CameraState) -> CameraState) {
        _state.update(transform)
    }

    private fun pushUniforms(nextState: CameraState) {
        onUniformsChanged(ShaderUniformSnapshot.fromCameraState(nextState))
    }

    private fun pushCurveIfPresent(nextState: CameraState) {
        nextState.ccLayers.find { it.type == CCLayerType.RGB_TONE_CURVE }?.let(onToneCurveChanged)
    }

    override fun setExposure(ev: Float) {
        val clamped = ev.coerceIn(-3.0f, 3.0f)
        _state.update { s ->
            val nextOptics = s.optics.copy(exposureEv = clamped)
            onOpticsChanged(nextOptics)
            s.copy(optics = nextOptics, activeMemorySlot = null)
        }
    }

    override fun setIso(iso: Int?) {
        _state.update { s ->
            val nextOptics = if (iso == null) {
                s.optics.copy(autoIso = true)
            } else {
                s.optics.copy(autoIso = false, iso = iso.coerceIn(50, 6400))
            }
            onOpticsChanged(nextOptics)
            s.copy(optics = nextOptics, activeMemorySlot = null)
        }
    }

    override fun setShutterSpeed(ns: Long?) {
        _state.update { s ->
            val nextOptics = if (ns == null) {
                s.optics.copy(autoShutter = true)
            } else {
                s.optics.copy(
                    autoShutter = false,
                    shutterSpeedNs = ns.coerceIn(125_000L, 1_000_000_000L)
                )
            }
            onOpticsChanged(nextOptics)
            s.copy(optics = nextOptics, activeMemorySlot = null)
        }
    }

    override fun setFocusDistance(diopters: Float?) {
        _state.update { s ->
            val nextOptics = if (diopters == null) {
                s.optics.copy(manualFocus = false)
            } else {
                s.optics.copy(
                    manualFocus = true,
                    focusDistanceDiopters = diopters.coerceIn(0f, 10f)
                )
            }
            onOpticsChanged(nextOptics)
            s.copy(optics = nextOptics, activeMemorySlot = null)
        }
    }

    override fun setWhiteBalance(kelvin: Int?) {
        _state.update { s ->
            val nextOptics = if (kelvin == null) {
                s.optics.copy(autoWhiteBalance = true)
            } else {
                s.optics.copy(
                    autoWhiteBalance = false,
                    whiteBalanceKelvin = kelvin.coerceIn(2500, 8500)
                )
            }
            onOpticsChanged(nextOptics)
            s.copy(optics = nextOptics, activeMemorySlot = null)
        }
    }

    override fun setZoomRatio(ratio: Float) {
        val clamped = ratio.coerceIn(0.5f, 10f)
        _state.update { s ->
            val nextOptics = s.optics.copy(zoomRatio = clamped)
            onOpticsChanged(nextOptics)
            s.copy(optics = nextOptics)
        }
    }

    override fun selectOpticsParameter(param: OpticsParameter) {
        _state.update { it.copy(selectedOpticsParam = param) }
    }

    override fun setExposureMeteringMode(mode: ExposureMeteringMode) {
        _state.update {
            it.copy(
                meteringMode = mode,
                statusBanner = "Metering: ${mode.label}"
            )
        }
        onMeteringModeChanged(mode)
    }

    override fun cycleExposureMeteringMode() {
        val values = ExposureMeteringMode.entries
        val next = values[(values.indexOf(_state.value.meteringMode) + 1) % values.size]
        setExposureMeteringMode(next)
    }

    override fun upsertCCLayer(layer: CCLayer) {
        var latest: CameraState? = null
        _state.update { s ->
            val existingIndex = s.ccLayers.indexOfFirst { it.id == layer.id }
            val updatedLayers = if (existingIndex >= 0) {
                s.ccLayers.toMutableList().apply { set(existingIndex, layer) }
            } else {
                s.ccLayers + layer
            }
            s.copy(ccLayers = updatedLayers, activeMemorySlot = null).also { latest = it }
        }
        latest?.let {
            if (layer.type == CCLayerType.RGB_TONE_CURVE) onToneCurveChanged(layer)
            pushUniforms(it)
        }
    }

    override fun reorderCCLayers(fromIndex: Int, toIndex: Int) {
        var latest: CameraState? = null
        _state.update { s ->
            if (fromIndex !in s.ccLayers.indices || toIndex !in s.ccLayers.indices || fromIndex == toIndex) {
                s
            } else {
                val mutable = s.ccLayers.toMutableList()
                val moved = mutable.removeAt(fromIndex)
                mutable.add(toIndex, moved)
                s.copy(ccLayers = mutable, activeMemorySlot = null).also { latest = it }
            }
        }
        latest?.let(::pushUniforms)
    }

    override fun toggleCCLayer(id: String, enabled: Boolean) {
        var latest: CameraState? = null
        _state.update { s ->
            val updated = s.ccLayers.map { layer ->
                if (layer.id == id) layer.copy(enabled = enabled) else layer
            }
            s.copy(ccLayers = updated, activeMemorySlot = null).also { latest = it }
        }
        latest?.let(::pushUniforms)
    }

    override fun soloCCLayer(id: String) {
        var latest: CameraState? = null
        _state.update { s ->
            val nextSolo = if (s.soloLayerId == id) null else id
            s.copy(soloLayerId = nextSolo).also { latest = it }
        }
        latest?.let(::pushUniforms)
    }

    override fun setCCLayerOpacity(id: String, opacity: Float) {
        val clamped = opacity.coerceIn(0f, 1f)
        var latest: CameraState? = null
        _state.update { s ->
            val updated = s.ccLayers.map { layer ->
                if (layer.id == id) layer.copy(opacity = clamped) else layer
            }
            s.copy(ccLayers = updated, activeMemorySlot = null).also { latest = it }
        }
        latest?.let(::pushUniforms)
    }

    override fun updateCCLayerParam(id: String, key: String, value: Float) {
        var latest: CameraState? = null
        var updatedCurveLayer: CCLayer? = null
        _state.update { s ->
            pushUndoSnapshot(s, throttleMs = 700L)
            val updated = s.ccLayers.map { layer ->
                if (layer.id == id) {
                    val nextLayer = layer.copy(params = layer.params + (key to value))
                    if (nextLayer.type == CCLayerType.RGB_TONE_CURVE) {
                        updatedCurveLayer = nextLayer
                    }
                    nextLayer
                } else {
                    layer
                }
            }
            s.copy(ccLayers = updated, activeMemorySlot = null, canUndoCC = undoStack.isNotEmpty()).also { latest = it }
        }
        updatedCurveLayer?.let(onToneCurveChanged)
        latest?.let(::pushUniforms)
    }

    override fun resetToneCurveChannel(channel: ToneCurveChannel) {
        val keys = CCParamKeys.curveKeysFor(channel)
        val defaults = listOf(0.0f, 0.25f, 0.50f, 0.75f, 1.0f)
        var latest: CameraState? = null
        var curveLayer: CCLayer? = null
        _state.update { s ->
            val updated = s.ccLayers.map { layer ->
                if (layer.type == CCLayerType.RGB_TONE_CURVE) {
                    val nextParams = layer.params.toMutableMap()
                    keys.forEachIndexed { i, k -> nextParams[k] = defaults[i] }
                    layer.copy(params = nextParams).also { curveLayer = it }
                } else {
                    layer
                }
            }
            s.copy(ccLayers = updated, activeMemorySlot = null).also { latest = it }
        }
        curveLayer?.let(onToneCurveChanged)
        latest?.let(::pushUniforms)
    }

    override fun applyLutFromFile(path: String, lutId: String?, lutName: String?) {
        val resolvedId = lutId ?: path.substringAfterLast('/').substringBeforeLast('.')
        val resolvedName = lutName ?: resolvedId.uppercase()
        var latest: CameraState? = null
        _state.update { s ->
            val updatedLayers = s.ccLayers.map { layer ->
                if (layer.type == CCLayerType.LUT_3D) layer.copy(enabled = true) else layer
            }
            s.copy(
                ccLayers = updatedLayers,
                activeLutId = resolvedId,
                activeLutName = resolvedName,
                activeLutPath = path,
                activeLutBindings = emptyList(),
                activeMemorySlot = null
            ).also { latest = it }
        }
        onLoadLutFile(path, resolvedId, resolvedName)
        latest?.let(::pushUniforms)
    }

    override fun applyBuiltInLut(lutId: String, lutName: String) {
        var latest: CameraState? = null
        _state.update { s ->
            val updatedLayers = s.ccLayers.map { layer ->
                if (layer.type == CCLayerType.LUT_3D) layer.copy(enabled = true) else layer
            }
            s.copy(
                ccLayers = updatedLayers,
                activeLutId = lutId,
                activeLutName = lutName,
                activeLutPath = null,
                activeLutBindings = emptyList(),
                activeMemorySlot = null
            ).also { latest = it }
        }
        onLoadBuiltInLut(lutId, lutName)
        latest?.let(::pushUniforms)
    }

    override fun clearLut() {
        var latest: CameraState? = null
        _state.update { s ->
            if (s.activeLutId != null || s.activeLutBindings.isNotEmpty()) {
                pushUndoSnapshot(s)
            }
            s.copy(
                activeLutId = null,
                activeLutName = null,
                activeLutPath = null,
                activeLutBindings = emptyList(),
                activeMemorySlot = null,
                canUndoCC = undoStack.isNotEmpty(),
                statusBanner = "LUT CLEARED (NONE)"
            ).also { latest = it }
        }
        onClearLutGpu()
        latest?.let(::pushUniforms)
    }

    override fun clearCCLayersOnly() {
        var latest: CameraState? = null
        _state.update { s ->
            pushUndoSnapshot(s)
            s.copy(
                ccLayers = DefaultCCLayers.createDefaults(),
                soloLayerId = null,
                compareOriginal = false,
                activeMemorySlot = null,
                presetStack = emptyList(),
                soloPresetLayerId = null,
                activePresetId = if (s.activeLutId == null) CameraState.NONE_PRESET_ID else null,
                canUndoCC = undoStack.isNotEmpty(),
                statusBanner = "ALL CC LAYERS CLEARED"
            ).also { latest = it }
        }
        latest?.let {
            pushCurveIfPresent(it)
            pushUniforms(it)
        }
    }

    override fun resetAllCC() {
        var latest: CameraState? = null
        _state.update { s ->
            pushUndoSnapshot(s)
            s.copy(
                ccLayers = DefaultCCLayers.createDefaults(),
                soloLayerId = null,
                activeLutId = null,
                activeLutName = null,
                activeLutPath = null,
                activeLutBindings = emptyList(),
                activePresetId = CameraState.NONE_PRESET_ID,
                presetStack = emptyList(),
                soloPresetLayerId = null,
                showPresetStackDrawer = false,
                compareOriginal = false,
                activeMemorySlot = null,
                canUndoCC = undoStack.isNotEmpty(),
                statusBanner = "ALL EFFECTS CLEARED (RAW)"
            ).also { latest = it }
        }
        onClearLutGpu()
        latest?.let {
            pushCurveIfPresent(it)
            pushUniforms(it)
        }
    }

    override fun applyNoneOriginalPreset() {
        var latest: CameraState? = null
        _state.update { s ->
            pushUndoSnapshot(s)
            s.copy(
                ccLayers = DefaultCCLayers.createDefaults(),
                soloLayerId = null,
                activeLutId = null,
                activeLutName = null,
                activeLutPath = null,
                activeLutBindings = emptyList(),
                activePresetId = CameraState.NONE_PRESET_ID,
                presetStack = emptyList(),
                soloPresetLayerId = null,
                showPresetStackDrawer = false,
                compareOriginal = false,
                activeMemorySlot = null,
                canUndoCC = undoStack.isNotEmpty(),
                statusBanner = "Original"
            ).also { latest = it }
        }
        onClearLutGpu()
        latest?.let {
            pushCurveIfPresent(it)
            pushUniforms(it)
        }
    }

    override fun applyPreset(preset: PixiPreset) {
        applyFullPreset(preset)
    }

    /**
     * Zero-lag atomic preset switch (Replace mode): sets the active preset as Layer 1 of the
     * compositor stack and updates all 5 CC layers, RGB tone curve, optional WB/EV lock, and 3D LUT.
     */
    override fun applyFullPreset(preset: PixiPreset) {
        if (preset.id == CameraState.NONE_PRESET_ID) {
            applyNoneOriginalPreset()
            return
        }
        var latest: CameraState? = null
        var updatedOptics: OpticsState? = null
        val singleStackLayer = StackedPresetLayer(
            instanceId = "stk_${UUID.randomUUID().toString().take(8)}",
            presetId = preset.id,
            presetName = preset.name.replace(Regex("^\\d{2}\\.\\s*"), "").trim(),
            category = preset.category,
            sourcePreset = preset,
            enabled = true,
            opacity = 1.0f,
            blendMode = PresetBlendMode.NORMAL,
            enabledModules = PresetInnerModule.ALL
        )
        val initialBindings = if (preset.activeLutId != null) {
            val lutInt = preset.layers.firstOrNull { it.type == CCLayerType.LUT_3D }
                ?.param(CCParamKeys.LUT_INTENSITY, 0.85f) ?: 0.85f
            listOf(
                LutSlotBinding(
                    slotIndex = 0,
                    lutId = preset.activeLutId,
                    lutName = preset.activeLutName ?: preset.activeLutId,
                    localPath = preset.activeLutPath,
                    intensity = lutInt,
                    blendMode = PresetBlendMode.NORMAL
                )
            )
        } else {
            emptyList()
        }

        _state.update { s ->
            pushUndoSnapshot(s)
            val mergedLayers = ensureAllFiveLayerTypes(preset.layers)
            val nextOptics = s.optics.let { opt ->
                var next = opt
                if (preset.lockedWhiteBalanceKelvin != null) {
                    next = next.copy(
                        autoWhiteBalance = false,
                        whiteBalanceKelvin = preset.lockedWhiteBalanceKelvin.coerceIn(2500, 8500)
                    )
                }
                if (preset.lockedExposureEv != null) {
                    next = next.copy(
                        exposureEv = preset.lockedExposureEv.coerceIn(-3.0f, 3.0f)
                    )
                }
                if (next != opt) updatedOptics = next
                next
            }
            val displayName = preset.name.replace(Regex("^\\d{2}\\.\\s*"), "")
            val nextRecent = (listOf(preset.id) + s.recentPresetIds.filterNot { it == preset.id }).take(8)
            s.copy(
                optics = nextOptics,
                ccLayers = mergedLayers,
                soloLayerId = null,
                activeLutId = preset.activeLutId,
                activeLutName = preset.activeLutName,
                activeLutPath = preset.activeLutPath,
                activeLutBindings = initialBindings,
                activePresetId = preset.id,
                recentPresetIds = nextRecent,
                presetStack = listOf(singleStackLayer),
                soloPresetLayerId = null,
                activeMemorySlot = null,
                canUndoCC = undoStack.isNotEmpty(),
                statusBanner = displayName
            ).also { latest = it }
        }
        updatedOptics?.let(onOpticsChanged)
        if (initialBindings.isNotEmpty()) {
            onLutBindingsChanged(initialBindings)
        } else {
            onClearLutGpu()
        }
        latest?.let {
            pushCurveIfPresent(it)
            pushUniforms(it)
            onPersistSettings(it)
        }
    }

    override fun cyclePreset(step: Int) {
        val s = _state.value
        val presets = s.savedPresets
        if (presets.isEmpty()) return
        val ids = listOf(CameraState.NONE_PRESET_ID) + presets.map { it.id }
        val currentIdx = ids.indexOf(s.activePresetId ?: CameraState.NONE_PRESET_ID).coerceAtLeast(0)
        val nextIdx = ((currentIdx + step) % ids.size + ids.size) % ids.size
        val nextId = ids[nextIdx]
        if (nextId == CameraState.NONE_PRESET_ID) {
            applyNoneOriginalPreset()
        } else {
            presets.firstOrNull { it.id == nextId }?.let { applyFullPreset(it) }
        }
    }

    override fun toggleFavoritePreset(presetId: String) {
        if (presetId == CameraState.NONE_PRESET_ID) return
        var latest: CameraState? = null
        _state.update { s ->
            val nextFavs = if (presetId in s.favoritePresetIds) {
                s.favoritePresetIds - presetId
            } else {
                s.favoritePresetIds + presetId
            }
            s.copy(
                favoritePresetIds = nextFavs,
                statusBanner = if (presetId in nextFavs) "PINNED TO ★ FAVORITES" else "REMOVED FROM FAVORITES"
            ).also { latest = it }
        }
        latest?.let(onPersistSettings)
    }

    override fun setPresetSearchQuery(query: String) {
        _state.update { it.copy(presetSearchQuery = query) }
    }

    override fun selectPresetFilter(filter: PresetFilterCategory) {
        _state.update { it.copy(selectedPresetFilter = filter) }
    }

    override fun setPresetInspectorOpen(open: Boolean) {
        _state.update { it.copy(isPresetInspectorOpen = open) }
    }

    override fun applyQuickCcMacro(macro: QuickCcMacro) {
        var latest: CameraState? = null
        _state.update { s ->
            pushUndoSnapshot(s)
            val updated = s.ccLayers.map { layer ->
                when (macro) {
                    QuickCcMacro.CINEMA_S_CURVE -> if (layer.type == CCLayerType.RGB_TONE_CURVE) {
                        layer.copy(
                            enabled = true,
                            params = layer.params + mapOf(
                                CCParamKeys.CURVE_M0 to 0.02f,
                                CCParamKeys.CURVE_M1 to 0.19f,
                                CCParamKeys.CURVE_M2 to 0.50f,
                                CCParamKeys.CURVE_M3 to 0.81f,
                                CCParamKeys.CURVE_M4 to 0.98f
                            )
                        )
                    } else layer

                    QuickCcMacro.MATTE_FADE -> if (layer.type == CCLayerType.TONE_EXPOSURE) {
                        layer.copy(
                            enabled = true,
                            params = layer.params + mapOf(
                                CCParamKeys.FADE to 0.24f,
                                CCParamKeys.CONTRAST to -0.10f,
                                CCParamKeys.SHADOWS to 0.16f
                            )
                        )
                    } else layer

                    QuickCcMacro.PUNCH_CLARITY -> if (layer.type == CCLayerType.TONE_EXPOSURE) {
                        layer.copy(
                            enabled = true,
                            params = layer.params + mapOf(
                                CCParamKeys.CLARITY to 0.42f,
                                CCParamKeys.CONTRAST to 0.18f
                            )
                        )
                    } else layer

                    QuickCcMacro.WARM_HALATION -> if (layer.type == CCLayerType.CINEMA_OPTICS) {
                        layer.copy(
                            enabled = true,
                            params = layer.params + mapOf(
                                CCParamKeys.HALATION_THRESHOLD to 0.74f,
                                CCParamKeys.HALATION_INTENSITY to 0.56f,
                                CCParamKeys.FILM_GRAIN to 0.22f,
                                CCParamKeys.VIGNETTE_RADIUS to 0.78f
                            )
                        )
                    } else layer

                    QuickCcMacro.TEAL_AMBER -> if (layer.type == CCLayerType.COLOR_SPLIT_TONE) {
                        layer.copy(
                            enabled = true,
                            params = layer.params + mapOf(
                                CCParamKeys.SHADOW_HUE to 0.53f,
                                CCParamKeys.SHADOW_SAT to 0.40f,
                                CCParamKeys.HIGHLIGHT_HUE to 0.09f,
                                CCParamKeys.HIGHLIGHT_SAT to 0.34f,
                                CCParamKeys.VIBRANCE to 0.16f
                            )
                        )
                    } else layer

                    QuickCcMacro.NOIR_BW -> when (layer.type) {
                        CCLayerType.COLOR_SPLIT_TONE -> layer.copy(
                            enabled = true,
                            params = layer.params + mapOf(CCParamKeys.SATURATION to -1.0f)
                        )
                        CCLayerType.TONE_EXPOSURE -> layer.copy(
                            enabled = true,
                            params = layer.params + mapOf(
                                CCParamKeys.CONTRAST to 0.38f,
                                CCParamKeys.CLARITY to 0.28f
                            )
                        )
                        else -> layer
                    }

                    QuickCcMacro.FLAT_LOG -> if (layer.type == CCLayerType.TONE_EXPOSURE) {
                        layer.copy(
                            enabled = true,
                            params = layer.params + mapOf(
                                CCParamKeys.CONTRAST to -0.35f,
                                CCParamKeys.HIGHLIGHTS to -0.40f,
                                CCParamKeys.SHADOWS to 0.38f,
                                CCParamKeys.FADE to 0.18f
                            )
                        )
                    } else layer
                }
            }
            s.copy(
                ccLayers = updated,
                activeMemorySlot = null,
                canUndoCC = undoStack.isNotEmpty(),
                statusBanner = "CC MACRO: ${macro.label}"
            ).also { latest = it }
        }
        latest?.let {
            pushCurveIfPresent(it)
            pushUniforms(it)
        }
    }

    override fun undoLastCC() {
        val prev = undoStack.removeLastOrNull() ?: return
        var latest: CameraState? = null
        _state.update { s ->
            s.copy(
                ccLayers = prev.layers,
                activeLutId = prev.activeLutId,
                activeLutName = prev.activeLutName,
                activeLutPath = prev.activeLutPath,
                activePresetId = prev.activePresetId,
                presetStack = prev.presetStack,
                soloPresetLayerId = prev.soloPresetLayerId,
                activeLutBindings = prev.activeLutBindings,
                canUndoCC = undoStack.isNotEmpty(),
                statusBanner = "UNDO APPLIED"
            ).also { latest = it }
        }
        if (prev.activeLutBindings.isNotEmpty()) {
            onLutBindingsChanged(prev.activeLutBindings)
        } else {
            when {
                prev.activeLutPath != null && prev.activeLutId != null -> {
                    onLoadLutFile(prev.activeLutPath, prev.activeLutId, prev.activeLutName ?: prev.activeLutId)
                }
                prev.activeLutId != null -> {
                    onLoadBuiltInLut(prev.activeLutId, prev.activeLutName ?: prev.activeLutId)
                }
                else -> onClearLutGpu()
            }
        }
        if (prev.presetStack.isNotEmpty()) {
            val recomposited = PresetStackCompositor.composite(prev.presetStack, prev.soloPresetLayerId)
            onMergedToneCurveChanged(recomposited.mergedToneCurve)
        } else {
            latest?.let(::pushCurveIfPresent)
        }
        latest?.let(::pushUniforms)
    }

    // -------------------------------------------------------------------------
    // Multi-Preset Layer Compositor Atomic Commands
    // -------------------------------------------------------------------------

    private fun applyCompositedStack(
        nextStack: List<StackedPresetLayer>,
        nextSoloId: String?,
        banner: String?,
        pushUndo: Boolean = true,
        throttleUndoMs: Long = 0L
    ) {
        val composited = PresetStackCompositor.composite(nextStack, nextSoloId)
        var latest: CameraState? = null
        _state.update { s ->
            if (pushUndo) {
                pushUndoSnapshot(s, throttleMs = throttleUndoMs)
            }
            val resolvedActivePresetId = when {
                nextStack.isEmpty() -> CameraState.NONE_PRESET_ID
                nextStack.size == 1 -> nextStack.first().presetId
                else -> "stack_${nextStack.size}_layers"
            }
            s.copy(
                presetStack = nextStack,
                soloPresetLayerId = nextSoloId,
                ccLayers = composited.layers,
                soloLayerId = null,
                activeLutBindings = composited.lutBindings,
                activeLutId = composited.primaryLutId,
                activeLutName = composited.primaryLutName,
                activeLutPath = composited.primaryLutPath,
                activePresetId = resolvedActivePresetId,
                activeMemorySlot = null,
                canUndoCC = undoStack.isNotEmpty(),
                statusBanner = banner ?: s.statusBanner
            ).also { latest = it }
        }
        onMergedToneCurveChanged(composited.mergedToneCurve)
        if (composited.lutBindings.isNotEmpty()) {
            onLutBindingsChanged(composited.lutBindings)
        } else {
            onClearLutGpu()
        }
        latest?.let(::pushUniforms)
    }

    override fun stackPresetLayer(
        preset: PixiPreset,
        blendMode: PresetBlendMode,
        opacity: Float,
        enabledModules: Set<PresetInnerModule>
    ): Int {
        if (preset.id == CameraState.NONE_PRESET_ID) {
            clearPresetStack()
            return -1
        }
        val current = _state.value.presetStack
        if (current.size >= PresetStackCompositor.MAX_STACK_LAYERS) {
            _state.update {
                it.copy(statusBanner = "STACK FULL (MAX ${PresetStackCompositor.MAX_STACK_LAYERS} LAYERS)")
            }
            return -1
        }
        val cleanName = preset.name.replace(Regex("^\\d{2}\\.\\s*"), "").trim()
        val newLayer = StackedPresetLayer(
            instanceId = "stk_${UUID.randomUUID().toString().take(8)}",
            presetId = preset.id,
            presetName = cleanName,
            category = preset.category,
            sourcePreset = preset,
            enabled = true,
            opacity = opacity.coerceIn(0f, 1f),
            blendMode = blendMode,
            enabledModules = enabledModules.ifEmpty { PresetInnerModule.ALL }
        )
        val nextStack = current + newLayer
        val layerIdx = nextStack.lastIndex
        val banner = "STACKED L${layerIdx + 1}: ${cleanName.uppercase()} [${blendMode.shortLabel} ${(newLayer.opacity * 100).toInt()}%]"
        _state.update { s ->
            val nextRecent = (listOf(preset.id) + s.recentPresetIds.filterNot { it == preset.id }).take(8)
            s.copy(recentPresetIds = nextRecent)
        }
        applyCompositedStack(
            nextStack = nextStack,
            nextSoloId = null,
            banner = banner
        )
        onPersistSettings(_state.value)
        return layerIdx
    }

    override fun togglePresetLayerEnabled(instanceId: String, enabled: Boolean) {
        val current = _state.value.presetStack
        if (current.none { it.instanceId == instanceId }) return
        val next = current.map { if (it.instanceId == instanceId) it.copy(enabled = enabled) else it }
        applyCompositedStack(next, _state.value.soloPresetLayerId, banner = null)
    }

    override fun soloPresetLayer(instanceId: String) {
        val current = _state.value
        if (current.presetStack.none { it.instanceId == instanceId }) return
        val nextSolo = if (current.soloPresetLayerId == instanceId) null else instanceId
        val label = current.presetStack.firstOrNull { it.instanceId == instanceId }?.presetName?.uppercase()
        applyCompositedStack(
            nextStack = current.presetStack,
            nextSoloId = nextSolo,
            banner = if (nextSolo != null) "SOLO: $label" else "SOLO OFF"
        )
    }

    override fun setPresetLayerOpacity(instanceId: String, opacity: Float) {
        val clamped = opacity.coerceIn(0f, 1f)
        val current = _state.value.presetStack
        if (current.none { it.instanceId == instanceId }) return
        val next = current.map { if (it.instanceId == instanceId) it.copy(opacity = clamped) else it }
        applyCompositedStack(
            nextStack = next,
            nextSoloId = _state.value.soloPresetLayerId,
            banner = null,
            pushUndo = true,
            throttleUndoMs = 650L
        )
    }

    override fun setPresetLayerBlendMode(instanceId: String, blendMode: PresetBlendMode) {
        val current = _state.value.presetStack
        val target = current.firstOrNull { it.instanceId == instanceId } ?: return
        val next = current.map { if (it.instanceId == instanceId) it.copy(blendMode = blendMode) else it }
        applyCompositedStack(
            nextStack = next,
            nextSoloId = _state.value.soloPresetLayerId,
            banner = "${target.presetName.uppercase()} → ${blendMode.label}"
        )
    }

    override fun togglePresetLayerModule(instanceId: String, module: PresetInnerModule, enabled: Boolean) {
        val current = _state.value.presetStack
        val target = current.firstOrNull { it.instanceId == instanceId } ?: return
        val nextModules = if (enabled) target.enabledModules + module else target.enabledModules - module
        val next = current.map {
            if (it.instanceId == instanceId) it.copy(enabledModules = nextModules) else it
        }
        applyCompositedStack(
            nextStack = next,
            nextSoloId = _state.value.soloPresetLayerId,
            banner = "${module.shortLabel} ${if (enabled) "ON" else "OFF"} (${target.presetName.uppercase()})"
        )
    }

    override fun updatePresetLayerOverride(instanceId: String, paramKey: String, value: Float) {
        val current = _state.value.presetStack
        if (current.none { it.instanceId == instanceId }) return
        val next = current.map { layer ->
            if (layer.instanceId == instanceId) {
                layer.copy(paramOverrides = layer.paramOverrides + (paramKey to value))
            } else {
                layer
            }
        }
        applyCompositedStack(
            nextStack = next,
            nextSoloId = _state.value.soloPresetLayerId,
            banner = null,
            pushUndo = true,
            throttleUndoMs = 650L
        )
    }

    override fun setPresetLayerLutIntensity(instanceId: String, intensity: Float) {
        val clamped = intensity.coerceIn(0f, 1f)
        val current = _state.value.presetStack
        if (current.none { it.instanceId == instanceId }) return
        val next = current.map { layer ->
            if (layer.instanceId == instanceId) layer.copy(lutIntensityOverride = clamped) else layer
        }
        applyCompositedStack(
            nextStack = next,
            nextSoloId = _state.value.soloPresetLayerId,
            banner = null,
            pushUndo = true,
            throttleUndoMs = 650L
        )
    }

    override fun reorderPresetLayer(fromIndex: Int, toIndex: Int) {
        val current = _state.value.presetStack
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
        val mutable = current.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        applyCompositedStack(
            nextStack = mutable,
            nextSoloId = _state.value.soloPresetLayerId,
            banner = "MOVED ${moved.presetName.uppercase()} → L${toIndex + 1}"
        )
    }

    override fun removePresetLayer(instanceId: String) {
        val current = _state.value.presetStack
        val removed = current.firstOrNull { it.instanceId == instanceId } ?: return
        val next = current.filterNot { it.instanceId == instanceId }
        val nextSolo = if (_state.value.soloPresetLayerId == instanceId) null else _state.value.soloPresetLayerId
        applyCompositedStack(
            nextStack = next,
            nextSoloId = nextSolo,
            banner = if (next.isEmpty()) "STACK CLEARED (RAW)" else "REMOVED ${removed.presetName.uppercase()}"
        )
    }

    override fun clearPresetStack() {
        applyNoneOriginalPreset()
    }

    override fun setPresetStackDrawerOpen(open: Boolean) {
        _state.update {
            it.copy(
                showPresetStackDrawer = open,
                isPresetInspectorOpen = if (open) false else it.isPresetInspectorOpen
            )
        }
    }

    override fun setLutSearchQuery(query: String) {
        _state.update { it.copy(lutSearchQuery = query) }
    }

    override fun selectLutCategory(category: String) {
        _state.update { it.copy(selectedLutCategory = category) }
    }

    override fun saveMemorySlot(slot: Int) {
        if (slot !in 1..3) return
        val current = _state.value
        val data = MemorySlotData(
            slot = slot,
            label = "C$slot",
            savedAtEpochMs = System.currentTimeMillis(),
            optics = current.optics,
            layers = current.ccLayers,
            activeLutId = current.activeLutId,
            activeLutName = current.activeLutName,
            activeLutPath = current.activeLutPath
        )
        _state.update { s ->
            s.copy(
                memorySlots = s.memorySlots + (slot to data),
                activeMemorySlot = slot,
                statusBanner = "SAVED TO MEMORY C$slot"
            )
        }
        onPersistMemorySlot(data)
    }

    override fun loadMemorySlot(slot: Int) {
        if (slot !in 1..3) return
        val saved = _state.value.memorySlots[slot] ?: run {
            _state.update { it.copy(statusBanner = "C$slot EMPTY — LONG-PRESS TO SAVE") }
            return
        }
        var latest: CameraState? = null
        _state.update { s ->
            val mergedLayers = ensureAllFiveLayerTypes(saved.layers)
            s.copy(
                optics = saved.optics,
                ccLayers = mergedLayers,
                soloLayerId = null,
                activeLutId = saved.activeLutId,
                activeLutName = saved.activeLutName,
                activeLutPath = saved.activeLutPath,
                activeMemorySlot = slot,
                statusBanner = "RECALLED MEMORY C$slot"
            ).also { latest = it }
        }
        onOpticsChanged(saved.optics)
        when {
            saved.activeLutPath != null && saved.activeLutId != null -> {
                onLoadLutFile(saved.activeLutPath, saved.activeLutId, saved.activeLutName ?: saved.activeLutId)
            }
            saved.activeLutId != null -> {
                onLoadBuiltInLut(saved.activeLutId, saved.activeLutName ?: saved.activeLutId)
            }
            else -> onClearLutGpu()
        }
        latest?.let {
            pushCurveIfPresent(it)
            pushUniforms(it)
        }
    }

    override fun assignPresetToMemorySlot(preset: PixiPreset, slot: Int) {
        if (slot !in 1..3) return
        val currentOptics = _state.value.optics
        val slotOptics = currentOptics.let { opt ->
            var next = opt
            if (preset.lockedWhiteBalanceKelvin != null) {
                next = next.copy(
                    autoWhiteBalance = false,
                    whiteBalanceKelvin = preset.lockedWhiteBalanceKelvin.coerceIn(2500, 8500)
                )
            }
            if (preset.lockedExposureEv != null) {
                next = next.copy(exposureEv = preset.lockedExposureEv.coerceIn(-3.0f, 3.0f))
            }
            next
        }
        val cleanLabel = preset.name.replace(Regex("^\\d{2}\\.\\s*"), "").take(14)
        val data = MemorySlotData(
            slot = slot,
            label = cleanLabel.ifBlank { "C$slot" },
            savedAtEpochMs = System.currentTimeMillis(),
            optics = slotOptics,
            layers = ensureAllFiveLayerTypes(preset.layers),
            activeLutId = preset.activeLutId,
            activeLutName = preset.activeLutName,
            activeLutPath = preset.activeLutPath
        )
        _state.update { s ->
            s.copy(
                memorySlots = s.memorySlots + (slot to data),
                statusBanner = "BOUND ${cleanLabel.uppercase()} → C$slot"
            )
        }
        onPersistMemorySlot(data)
    }

    override fun setCompareOriginal(bypass: Boolean) {
        var latest: CameraState? = null
        _state.update { s ->
            if (s.compareOriginal == bypass) s else s.copy(compareOriginal = bypass).also { latest = it }
        }
        latest?.let(::pushUniforms)
    }

    override fun toggleSplitWipe() {
        var latest: CameraState? = null
        _state.update { s ->
            s.copy(splitWipeEnabled = !s.splitWipeEnabled).also { latest = it }
        }
        latest?.let(::pushUniforms)
    }

    override fun setSplitWipePosition(position: Float) {
        val clamped = position.coerceIn(0.05f, 0.95f)
        var latest: CameraState? = null
        _state.update { s ->
            s.copy(splitWipePosition = clamped).also { latest = it }
        }
        latest?.let(::pushUniforms)
    }

    override fun setGridMode(mode: GridOverlayMode) {
        _state.update { it.copy(gridMode = mode) }
        onPersistSettings(_state.value)
    }

    override fun cycleGridMode() {
        _state.update { s ->
            val values = GridOverlayMode.entries
            val next = values[(values.indexOf(s.gridMode) + 1) % values.size]
            s.copy(gridMode = next, statusBanner = "GUIDE: ${next.label}")
        }
        onPersistSettings(_state.value)
    }

    override fun setAnamorphicDesqueeze(desqueeze: AnamorphicDesqueeze) {
        var latest: CameraState? = null
        _state.update { s ->
            s.copy(
                anamorphicDesqueeze = desqueeze,
                statusBanner = if (desqueeze == AnamorphicDesqueeze.NONE) "DESQUEEZE 1.0x OFF" else "ANAMORPHIC ${desqueeze.label}"
            ).also { latest = it }
        }
        latest?.let(::pushUniforms)
    }

    override fun cycleAnamorphicDesqueeze() {
        val values = AnamorphicDesqueeze.entries
        val next = values[(values.indexOf(_state.value.anamorphicDesqueeze) + 1) % values.size]
        setAnamorphicDesqueeze(next)
    }

    override fun toggleFalseColor() {
        var latest: CameraState? = null
        _state.update { s ->
            val next = !s.showFalseColor
            s.copy(
                showFalseColor = next,
                statusBanner = if (next) "FALSE COLOR IRE MAP ON" else "FALSE COLOR OFF"
            ).also { latest = it }
        }
        latest?.let(::pushUniforms)
    }

    override fun toggleAiDrawer() {
        _state.update { it.copy(showAiDrawer = !it.showAiDrawer, showSettingsModal = false) }
    }

    override fun setAiDrawerOpen(open: Boolean) {
        _state.update { it.copy(showAiDrawer = open) }
    }

    override fun toggleSettingsModal() {
        _state.update { it.copy(showSettingsModal = !it.showSettingsModal, showAiDrawer = false) }
    }

    override fun setSettingsModalOpen(open: Boolean) {
        _state.update { it.copy(showSettingsModal = open, showAiDrawer = if (open) false else it.showAiDrawer) }
    }

    override fun toggleHistogram() {
        var latest: CameraState? = null
        _state.update { s ->
            s.copy(showHistogram = !s.showHistogram).also { latest = it }
        }
        latest?.let {
            pushUniforms(it)
            onPersistSettings(it)
        }
    }

    override fun setHistogramMode(mode: HistogramDisplayMode) {
        var latest: CameraState? = null
        _state.update { s ->
            s.copy(
                showHistogram = true,
                histogramMode = mode,
                statusBanner = "Histogram: ${mode.label}"
            ).also { latest = it }
        }
        latest?.let(::pushUniforms)
    }

    override fun cycleHistogramMode() {
        val values = HistogramDisplayMode.entries
        val next = values[(values.indexOf(_state.value.histogramMode) + 1) % values.size]
        setHistogramMode(next)
    }

    override fun toggleFocusPeaking() {
        var latest: CameraState? = null
        _state.update { s ->
            val next = !s.showFocusPeaking
            s.copy(
                showFocusPeaking = next,
                statusBanner = if (next) "FOCUS PEAKING ON" else "FOCUS PEAKING OFF"
            ).also { latest = it }
        }
        latest?.let(::pushUniforms)
    }

    override fun toggleExposureZebras() {
        var latest: CameraState? = null
        _state.update { s ->
            val next = !s.showExposureZebras
            s.copy(
                showExposureZebras = next,
                statusBanner = if (next) "EXPOSURE ZEBRAS (>95%) ON" else "EXPOSURE ZEBRAS OFF"
            ).also { latest = it }
        }
        latest?.let(::pushUniforms)
    }

    override fun togglePeakingZebra() {
        var latest: CameraState? = null
        _state.update { s ->
            val next = !(s.showFocusPeaking || s.showExposureZebras)
            s.copy(showFocusPeaking = next, showExposureZebras = next).also { latest = it }
        }
        latest?.let(::pushUniforms)
    }

    override fun toggleHorizonLevel() {
        _state.update { it.copy(showHorizonLevel = !it.showHorizonLevel) }
        onPersistSettings(_state.value)
    }

    override fun setFlashTorchMode(mode: FlashTorchMode) {
        _state.update { s ->
            s.copy(
                flashTorchMode = mode,
                statusBanner = "FLASH / LED: ${mode.label}"
            )
        }
        onFlashTorchChanged(mode)
    }

    override fun cycleFlashTorchMode() {
        val values = FlashTorchMode.entries
        val next = values[(values.indexOf(_state.value.flashTorchMode) + 1) % values.size]
        setFlashTorchMode(next)
    }

    override fun setSelfTimer(timer: SelfTimerOption) {
        _state.update { s ->
            s.copy(
                selfTimer = timer,
                statusBanner = if (timer == SelfTimerOption.OFF) "SELF-TIMER OFF" else "SELF-TIMER: ${timer.label}"
            )
        }
        onPersistSettings(_state.value)
    }

    override fun cycleSelfTimer() {
        val values = SelfTimerOption.entries
        val next = values[(values.indexOf(_state.value.selfTimer) + 1) % values.size]
        setSelfTimer(next)
    }

    override fun setDriveMode(mode: DriveMode) {
        _state.update {
            it.copy(
                driveMode = mode,
                statusBanner = "DRIVE: ${mode.label}"
            )
        }
        onPersistSettings(_state.value)
    }

    override fun cycleDriveMode() {
        val values = DriveMode.entries
        val next = values[(values.indexOf(_state.value.driveMode) + 1) % values.size]
        setDriveMode(next)
    }

    override fun setVolumeKeyAction(action: VolumeKeyAction) {
        _state.update {
            it.copy(
                volumeKeyAction = action,
                statusBanner = "VOLUME KEYS: ${action.label}"
            )
        }
        onPersistSettings(_state.value)
    }

    override fun setJpegQuality(quality: JpegQualityPreset) {
        _state.update {
            it.copy(
                jpegQuality = quality,
                statusBanner = "JPEG QUALITY: ${quality.label}"
            )
        }
        onPersistSettings(_state.value)
    }

    override fun setMirrorFrontCamera(enabled: Boolean) {
        _state.update { it.copy(mirrorFrontCamera = enabled) }
        onPersistSettings(_state.value)
    }

    override fun setFrontSensorBoostEnabled(enabled: Boolean) {
        var latest: CameraState? = null
        _state.update {
            it.copy(
                frontSensorBoostEnabled = enabled,
                statusBanner = if (enabled) "FRONT EXPOSURE LIFT +0.35 EV ON" else "FRONT EXPOSURE LIFT OFF"
            ).also { next -> latest = next }
        }
        latest?.let {
            pushUniforms(it)
            onPersistSettings(it)
        }
    }

    override fun setKeepScreenAwake(enabled: Boolean) {
        _state.update { it.copy(keepScreenAwake = enabled) }
        onPersistSettings(_state.value)
    }

    override fun setMaxScreenBrightness(enabled: Boolean) {
        _state.update {
            it.copy(
                maxScreenBrightness = enabled,
                statusBanner = if (enabled) "OUTDOOR MAX BRIGHTNESS ON" else "SYSTEM BRIGHTNESS"
            )
        }
        onPersistSettings(_state.value)
    }

    override fun setSwipePresetsEnabled(enabled: Boolean) {
        _state.update { it.copy(swipePresetsEnabled = enabled) }
        onPersistSettings(_state.value)
    }

    override fun setDoubleTapFlipLens(enabled: Boolean) {
        _state.update { it.copy(doubleTapFlipLens = enabled) }
        onPersistSettings(_state.value)
    }

    override fun setShowQuickAccessRail(enabled: Boolean) {
        _state.update { it.copy(showQuickAccessRail = enabled) }
        onPersistSettings(_state.value)
    }

    override fun setShowCenterCrosshair(enabled: Boolean) {
        _state.update { it.copy(showCenterCrosshair = enabled) }
        onPersistSettings(_state.value)
    }

    override fun setShowSafeAreaGuide(enabled: Boolean) {
        _state.update { it.copy(showSafeAreaGuide = enabled) }
        onPersistSettings(_state.value)
    }

    override fun toggleCleanViewfinderMode() {
        setCleanViewfinderMode(!_state.value.cleanViewfinderMode)
    }

    override fun setCleanViewfinderMode(enabled: Boolean) {
        var latest: CameraState? = null
        _state.update { s ->
            s.copy(
                cleanViewfinderMode = enabled,
                isPresetInspectorOpen = if (enabled) false else s.isPresetInspectorOpen,
                showAiDrawer = if (enabled) false else s.showAiDrawer,
                statusBanner = if (enabled) "CLEAN VIEWFINDER ON" else "PRO STUDIO HUD ON"
            ).also { latest = it }
        }
        latest?.let(::pushUniforms)
    }

    override fun toggleAeAfLock() {
        setAeAfLocked(!_state.value.aeAfLocked)
    }

    override fun setAeAfLocked(locked: Boolean) {
        _state.update {
            it.copy(
                aeAfLocked = locked,
                statusBanner = if (locked) "AE / AF LOCKED" else "AE / AF UNLOCKED"
            )
        }
        onAeAfLockChanged(locked)
    }

    override fun flipFrontRearLens() {
        val current = _state.value.activeLens
        val next = if (current.isFront) LensOption.WIDE else LensOption.FRONT
        selectLens(next)
    }

    override fun setCaptureAspectRatio(ratio: CaptureAspectRatio) {
        _state.update { s ->
            if (s.isRecording) s else s.copy(
                captureAspectRatio = ratio,
                statusBanner = "ASPECT RATIO: ${ratio.label}"
            )
        }
        onPersistSettings(_state.value)
    }

    override fun setShutterSoundEnabled(enabled: Boolean) {
        _state.update { it.copy(shutterSoundEnabled = enabled) }
        onPersistSettings(_state.value)
    }

    override fun setHapticsEnabled(enabled: Boolean) {
        _state.update { it.copy(hapticsEnabled = enabled) }
        onPersistSettings(_state.value)
    }

    override fun setCameraMode(mode: CameraMode) {
        _state.update { s ->
            if (s.isRecording) s else s.copy(cameraMode = mode)
        }
    }

    override fun setVideoResolution(resolution: VideoResolution) {
        _state.update { s ->
            if (s.isRecording) s else s.copy(videoResolution = resolution)
        }
        onPersistSettings(_state.value)
    }

    override fun setVideoFrameRate(frameRate: VideoFrameRate) {
        _state.update { s ->
            if (s.isRecording) s else s.copy(videoFrameRate = frameRate)
        }
        onPersistSettings(_state.value)
    }

    override fun setDualSave(enabled: Boolean) {
        _state.update { it.copy(dualSaveEnabled = enabled) }
        onPersistSettings(_state.value)
    }

    override fun setArchivalFrameStamp(enabled: Boolean) {
        _state.update { it.copy(archivalFrameStampEnabled = enabled) }
        onPersistSettings(_state.value)
    }

    override fun selectLens(lens: LensOption) {
        var latest: CameraState? = null
        _state.update { s ->
            if (s.isRecording) s else {
                val nextOptics = s.optics.copy(zoomRatio = lens.zoomRatio)
                onOpticsChanged(nextOptics)
                s.copy(activeLens = lens, optics = nextOptics).also { latest = it }
            }
        }
        latest?.let(::pushUniforms)
    }

    override fun selectFocalSnap(zoomRatio: Float) {
        val clamped = zoomRatio.coerceIn(0.6f, 8.0f)
        val mappedLens = when {
            clamped < 0.85f -> LensOption.ULTRA_WIDE
            clamped >= 1.75f -> LensOption.TELE
            else -> LensOption.WIDE
        }
        var latest: CameraState? = null
        _state.update { s ->
            if (s.isRecording && s.activeLens.isFront) {
                s
            } else {
                val nextOptics = s.optics.copy(zoomRatio = clamped)
                onOpticsChanged(nextOptics)
                val label = if (clamped < 1f) String.format("%.1fx", clamped) else "${clamped.toInt()}x"
                s.copy(
                    activeLens = mappedLens,
                    optics = nextOptics,
                    statusBanner = "Focal $label"
                ).also { latest = it }
            }
        }
        latest?.let(::pushUniforms)
    }

    override fun setLoupeState(enabled: Boolean, centerX: Float, centerY: Float) {
        _state.update { s ->
            s.copy(
                loupeEnabled = enabled,
                loupeCenterX = centerX.coerceIn(0.05f, 0.95f),
                loupeCenterY = centerY.coerceIn(0.05f, 0.95f)
            )
        }
    }

    override fun selectDockTab(tab: DockTab) {
        _state.update { s ->
            val keepInspector = tab == DockTab.PRESETS && s.isPresetInspectorOpen
            when {
                !s.isDockExpanded -> s.copy(activeDockTab = tab, isDockExpanded = true, isPresetInspectorOpen = keepInspector)
                s.activeDockTab == tab -> s.copy(isDockExpanded = false, isPresetInspectorOpen = false)
                else -> s.copy(activeDockTab = tab, isDockExpanded = true, isPresetInspectorOpen = keepInspector)
            }
        }
    }

    override fun toggleDockExpanded() {
        _state.update { s ->
            val next = !s.isDockExpanded
            s.copy(isDockExpanded = next, isPresetInspectorOpen = if (!next) false else s.isPresetInspectorOpen)
        }
    }

    override fun setDockExpanded(expanded: Boolean) {
        _state.update { s ->
            s.copy(isDockExpanded = expanded, isPresetInspectorOpen = if (!expanded) false else s.isPresetInspectorOpen)
        }
    }

    private fun ensureAllFiveLayerTypes(layers: List<CCLayer>): List<CCLayer> {
        val defaults = DefaultCCLayers.createDefaults()
        val presentTypes = layers.map { it.type }.toSet()
        val missing = defaults.filter { it.type !in presentTypes }
        return layers + missing
    }
}
