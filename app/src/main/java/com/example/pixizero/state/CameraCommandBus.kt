package com.example.pixizero.state

import com.example.pixizero.gl.ShaderUniformSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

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
    fun resetAllCC()
    fun applyPreset(preset: PixiPreset)
    fun applyFullPreset(preset: PixiPreset)
    fun selectPresetFilter(filter: PresetFilterCategory)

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
    fun toggleHistogram()
    fun togglePeakingZebra()
    fun toggleHorizonLevel()
    fun setCameraMode(mode: CameraMode)
    fun setVideoResolution(resolution: VideoResolution)
    fun setVideoFrameRate(frameRate: VideoFrameRate)
    fun setDualSave(enabled: Boolean)
    fun setArchivalFrameStamp(enabled: Boolean)
    fun selectLens(lens: LensOption)
    fun selectDockTab(tab: DockTab)
    fun toggleDockExpanded()
    fun setDockExpanded(expanded: Boolean)
}

/**
 * Centralized state controller managing the single immutable [StateFlow]<[CameraState]>
 * and immediately pushing lock-free [ShaderUniformSnapshot] updates to the GPU pipeline.
 */
class CameraStateController(
    private val onUniformsChanged: (ShaderUniformSnapshot) -> Unit,
    private val onToneCurveChanged: (CCLayer) -> Unit,
    private val onOpticsChanged: (OpticsState) -> Unit,
    private val onLoadLutFile: (path: String, lutId: String, lutName: String) -> Unit,
    private val onLoadBuiltInLut: (lutId: String, lutName: String) -> Unit,
    private val onClearLutGpu: () -> Unit,
    private val onPersistMemorySlot: (MemorySlotData) -> Unit
) : CameraCommandBus {

    private val _state = MutableStateFlow(CameraState())
    val state: StateFlow<CameraState> = _state.asStateFlow()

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
            name = "set_anamorphic_desqueeze",
            parameters = "factor: 1.0 | 1.33 | 1.55 | 2.0",
            description = "Sets GPU horizontal anamorphic de-squeeze factor for preview and recording.",
            domain = "OPTICS"
        ),
        RegisteredAiTool(
            name = "reset_all_cc",
            parameters = "none",
            description = "Resets all 5 Color Correction layers, tone curves, solo state, and active LUT.",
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
            s.copy(ccLayers = updated, activeMemorySlot = null).also { latest = it }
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
                activeMemorySlot = null
            ).also { latest = it }
        }
        onLoadBuiltInLut(lutId, lutName)
        latest?.let(::pushUniforms)
    }

    override fun clearLut() {
        var latest: CameraState? = null
        _state.update { s ->
            s.copy(
                activeLutId = null,
                activeLutName = null,
                activeLutPath = null,
                activeMemorySlot = null
            ).also { latest = it }
        }
        onClearLutGpu()
        latest?.let(::pushUniforms)
    }

    override fun resetAllCC() {
        var latest: CameraState? = null
        _state.update { s ->
            s.copy(
                ccLayers = DefaultCCLayers.createDefaults(),
                soloLayerId = null,
                activeLutId = null,
                activeLutName = null,
                activeLutPath = null,
                activePresetId = null,
                compareOriginal = false,
                activeMemorySlot = null,
                statusBanner = "CC STACK RESET"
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
     * Zero-lag atomic preset switch: updates all 5 CC layers, 5-point RGB tone curve,
     * optional locked White Balance / EV bias, and 3D LUT in one state mutation + single GPU sync.
     */
    override fun applyFullPreset(preset: PixiPreset) {
        var latest: CameraState? = null
        var updatedOptics: OpticsState? = null
        _state.update { s ->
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
            val displayName = preset.name.replace(Regex("^\\d{2}\\.\\s*"), "").uppercase()
            s.copy(
                optics = nextOptics,
                ccLayers = mergedLayers,
                soloLayerId = null,
                activeLutId = preset.activeLutId,
                activeLutName = preset.activeLutName,
                activeLutPath = preset.activeLutPath,
                activePresetId = preset.id,
                activeMemorySlot = null,
                statusBanner = "PRESET: $displayName"
            ).also { latest = it }
        }
        updatedOptics?.let(onOpticsChanged)
        when {
            preset.activeLutPath != null && preset.activeLutId != null -> {
                onLoadLutFile(preset.activeLutPath, preset.activeLutId, preset.activeLutName ?: preset.activeLutId)
            }
            preset.activeLutId != null -> {
                onLoadBuiltInLut(preset.activeLutId, preset.activeLutName ?: preset.activeLutId)
            }
            else -> onClearLutGpu()
        }
        latest?.let {
            pushCurveIfPresent(it)
            pushUniforms(it)
        }
    }

    override fun selectPresetFilter(filter: PresetFilterCategory) {
        _state.update { it.copy(selectedPresetFilter = filter) }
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
    }

    override fun cycleGridMode() {
        _state.update { s ->
            val values = GridOverlayMode.entries
            val next = values[(values.indexOf(s.gridMode) + 1) % values.size]
            s.copy(gridMode = next)
        }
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
        _state.update { it.copy(showAiDrawer = !it.showAiDrawer) }
    }

    override fun setAiDrawerOpen(open: Boolean) {
        _state.update { it.copy(showAiDrawer = open) }
    }

    override fun toggleHistogram() {
        _state.update { it.copy(showHistogram = !it.showHistogram) }
    }

    override fun togglePeakingZebra() {
        var latest: CameraState? = null
        _state.update { s ->
            s.copy(showPeakingZebra = !s.showPeakingZebra).also { latest = it }
        }
        latest?.let(::pushUniforms)
    }

    override fun toggleHorizonLevel() {
        _state.update { it.copy(showHorizonLevel = !it.showHorizonLevel) }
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
    }

    override fun setVideoFrameRate(frameRate: VideoFrameRate) {
        _state.update { s ->
            if (s.isRecording) s else s.copy(videoFrameRate = frameRate)
        }
    }

    override fun setDualSave(enabled: Boolean) {
        _state.update { it.copy(dualSaveEnabled = enabled) }
    }

    override fun setArchivalFrameStamp(enabled: Boolean) {
        _state.update { it.copy(archivalFrameStampEnabled = enabled) }
    }

    override fun selectLens(lens: LensOption) {
        _state.update { s ->
            if (s.isRecording) s else {
                val nextOptics = s.optics.copy(zoomRatio = lens.zoomRatio)
                onOpticsChanged(nextOptics)
                s.copy(activeLens = lens, optics = nextOptics)
            }
        }
    }

    override fun selectDockTab(tab: DockTab) {
        _state.update { s ->
            when {
                !s.isDockExpanded -> s.copy(activeDockTab = tab, isDockExpanded = true)
                s.activeDockTab == tab -> s.copy(isDockExpanded = false)
                else -> s.copy(activeDockTab = tab, isDockExpanded = true)
            }
        }
    }

    override fun toggleDockExpanded() {
        _state.update { it.copy(isDockExpanded = !it.isDockExpanded) }
    }

    override fun setDockExpanded(expanded: Boolean) {
        _state.update { it.copy(isDockExpanded = expanded) }
    }

    private fun ensureAllFiveLayerTypes(layers: List<CCLayer>): List<CCLayer> {
        val defaults = DefaultCCLayers.createDefaults()
        val presentTypes = layers.map { it.type }.toSet()
        val missing = defaults.filter { it.type !in presentTypes }
        return layers + missing
    }
}
