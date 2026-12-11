package com.example.pixizero.state

import kotlinx.serialization.Serializable

@Serializable
enum class CameraMode {
    PHOTO,
    VIDEO
}

@Serializable
enum class VideoResolution(val label: String) {
    HD_1080P("1080P"),
    UHD_4K("4K UHD")
}

@Serializable
enum class VideoFrameRate(val fps: Int, val label: String) {
    FPS_30(30, "30 FPS"),
    FPS_60(60, "60 FPS")
}

@Serializable
enum class GridOverlayMode(val label: String) {
    OFF("OFF"),
    RULE_OF_THIRDS("3x3"),
    GOLDEN_RATIO("PHI"),
    ANAMORPHIC_239("2.39:1"),
    ASPECT_4_3("4:3"),
    ASPECT_1_1("1:1")
}

@Serializable
enum class AnamorphicDesqueeze(val factor: Float, val label: String) {
    NONE(1.0f, "1.0x"),
    X133(1.33f, "1.33x"),
    X155(1.55f, "1.55x"),
    X200(2.0f, "2.0x");

    companion object {
        fun fromFactor(factor: Float): AnamorphicDesqueeze =
            entries.minByOrNull { kotlin.math.abs(it.factor - factor) } ?: NONE
    }
}

@Serializable
enum class LensOption(val label: String, val zoomRatio: Float, val isFront: Boolean = false) {
    ULTRA_WIDE("0.6x", 0.6f, false),
    WIDE("1x", 1.0f, false),
    TELE("2x", 2.0f, false),
    FRONT("FRONT", 1.0f, true)
}

enum class DockTab(val label: String) {
    OPTICS("OPTICS"),
    PRESETS("PRESETS"),
    CC_STACK("CC"),
    LUT_VAULT("LUTS"),
    SETTINGS("SYS")
}

enum class OpticsParameter(val label: String) {
    EV("EV"),
    ISO("ISO"),
    SHUTTER("SHUTTER"),
    FOCUS("FOCUS"),
    WB("WB")
}

enum class ToneCurveChannel(val label: String) {
    MASTER("M"),
    RED("R"),
    GREEN("G"),
    BLUE("B")
}

@Serializable
data class OpticsState(
    val exposureEv: Float = 0f,               // -3.0 .. +3.0 EV
    val iso: Int = 400,                       // 50 .. 6400
    val autoIso: Boolean = true,
    val shutterSpeedNs: Long = 8_000_000L,    // 1/125s in ns
    val autoShutter: Boolean = true,
    val focusDistanceDiopters: Float = 0f,    // 0.0 (infinity) .. 10.0 (macro)
    val manualFocus: Boolean = false,
    val whiteBalanceKelvin: Int = 5600,       // 2500K .. 8500K
    val autoWhiteBalance: Boolean = true,
    val zoomRatio: Float = 1.0f
)

@Serializable
enum class CCLayerType(val shaderCode: Int) {
    TONE_EXPOSURE(0),
    RGB_TONE_CURVE(1),
    COLOR_SPLIT_TONE(2),
    LUT_3D(3),
    CINEMA_OPTICS(4)
}

@Serializable
data class CCLayer(
    val id: String,
    val type: CCLayerType,
    val name: String,
    val enabled: Boolean = true,
    val opacity: Float = 1.0f, // 0.0 .. 1.0
    val params: Map<String, Float> = emptyMap()
) {
    fun param(key: String, default: Float = 0f): Float = params[key] ?: default
}

object CCParamKeys {
    // Tone & Exposure
    const val EXPOSURE = "exposure"       // -2.0 .. +2.0 EV
    const val CONTRAST = "contrast"       // -1.0 .. +1.0
    const val HIGHLIGHTS = "highlights"   // -1.0 .. +1.0
    const val SHADOWS = "shadows"         // -1.0 .. +1.0

    // 5-Point RGB Tone Curve Y-values (X fixed at 0.0, 0.25, 0.5, 0.75, 1.0)
    const val CURVE_M0 = "curve_m0"; const val CURVE_M1 = "curve_m1"; const val CURVE_M2 = "curve_m2"; const val CURVE_M3 = "curve_m3"; const val CURVE_M4 = "curve_m4"
    const val CURVE_R0 = "curve_r0"; const val CURVE_R1 = "curve_r1"; const val CURVE_R2 = "curve_r2"; const val CURVE_R3 = "curve_r3"; const val CURVE_R4 = "curve_r4"
    const val CURVE_G0 = "curve_g0"; const val CURVE_G1 = "curve_g1"; const val CURVE_G2 = "curve_g2"; const val CURVE_G3 = "curve_g3"; const val CURVE_G4 = "curve_g4"
    const val CURVE_B0 = "curve_b0"; const val CURVE_B1 = "curve_b1"; const val CURVE_B2 = "curve_b2"; const val CURVE_B3 = "curve_b3"; const val CURVE_B4 = "curve_b4"

    fun curveKeysFor(channel: ToneCurveChannel): List<String> = when (channel) {
        ToneCurveChannel.MASTER -> listOf(CURVE_M0, CURVE_M1, CURVE_M2, CURVE_M3, CURVE_M4)
        ToneCurveChannel.RED -> listOf(CURVE_R0, CURVE_R1, CURVE_R2, CURVE_R3, CURVE_R4)
        ToneCurveChannel.GREEN -> listOf(CURVE_G0, CURVE_G1, CURVE_G2, CURVE_G3, CURVE_G4)
        ToneCurveChannel.BLUE -> listOf(CURVE_B0, CURVE_B1, CURVE_B2, CURVE_B3, CURVE_B4)
    }

    // Color & Split Tone
    const val SATURATION = "saturation"       // -1.0 .. +1.0
    const val VIBRANCE = "vibrance"           // -1.0 .. +1.0
    const val TEMPERATURE = "temperature"     // -1.0 .. +1.0
    const val TINT = "tint"                   // -1.0 .. +1.0
    const val SHADOW_HUE = "shadowHue"        // 0.0 .. 1.0
    const val SHADOW_SAT = "shadowSat"        // 0.0 .. 1.0
    const val HIGHLIGHT_HUE = "highlightHue"  // 0.0 .. 1.0
    const val HIGHLIGHT_SAT = "highlightSat"  // 0.0 .. 1.0

    // Cinema Optics
    const val HALATION_THRESHOLD = "halationThreshold" // 0.5 .. 1.0
    const val HALATION_INTENSITY = "halationIntensity" // 0.0 .. 1.0
    const val VIGNETTE_RADIUS = "vignetteRadius"       // 0.25 .. 1.0
    const val VIGNETTE_SOFTNESS = "vignetteSoftness"   // 0.05 .. 0.75
    const val FILM_GRAIN = "filmGrain"                 // 0.0 .. 1.0

    // 3D LUT Layer
    const val LUT_INTENSITY = "lutIntensity"           // 0.0 .. 1.0
}

object DefaultCCLayers {
    const val ID_TONE = "layer_tone_exposure"
    const val ID_CURVE = "layer_rgb_tone_curve"
    const val ID_COLOR = "layer_color_split_tone"
    const val ID_OPTICS = "layer_cinema_optics"
    const val ID_LUT = "layer_3d_lut"

    fun defaultCurveParams(): Map<String, Float> = mapOf(
        CCParamKeys.CURVE_M0 to 0.00f, CCParamKeys.CURVE_M1 to 0.25f, CCParamKeys.CURVE_M2 to 0.50f, CCParamKeys.CURVE_M3 to 0.75f, CCParamKeys.CURVE_M4 to 1.00f,
        CCParamKeys.CURVE_R0 to 0.00f, CCParamKeys.CURVE_R1 to 0.25f, CCParamKeys.CURVE_R2 to 0.50f, CCParamKeys.CURVE_R3 to 0.75f, CCParamKeys.CURVE_R4 to 1.00f,
        CCParamKeys.CURVE_G0 to 0.00f, CCParamKeys.CURVE_G1 to 0.25f, CCParamKeys.CURVE_G2 to 0.50f, CCParamKeys.CURVE_G3 to 0.75f, CCParamKeys.CURVE_G4 to 1.00f,
        CCParamKeys.CURVE_B0 to 0.00f, CCParamKeys.CURVE_B1 to 0.25f, CCParamKeys.CURVE_B2 to 0.50f, CCParamKeys.CURVE_B3 to 0.75f, CCParamKeys.CURVE_B4 to 1.00f
    )

    fun createDefaults(): List<CCLayer> = listOf(
        CCLayer(
            id = ID_TONE,
            type = CCLayerType.TONE_EXPOSURE,
            name = "Tone & Exposure",
            enabled = true,
            opacity = 1.0f,
            params = mapOf(
                CCParamKeys.EXPOSURE to 0.0f,
                CCParamKeys.CONTRAST to 0.0f,
                CCParamKeys.HIGHLIGHTS to 0.0f,
                CCParamKeys.SHADOWS to 0.0f
            )
        ),
        CCLayer(
            id = ID_CURVE,
            type = CCLayerType.RGB_TONE_CURVE,
            name = "RGB Tone Curve",
            enabled = true,
            opacity = 1.0f,
            params = defaultCurveParams()
        ),
        CCLayer(
            id = ID_COLOR,
            type = CCLayerType.COLOR_SPLIT_TONE,
            name = "Color & Split Tone",
            enabled = true,
            opacity = 1.0f,
            params = mapOf(
                CCParamKeys.SATURATION to 0.0f,
                CCParamKeys.VIBRANCE to 0.0f,
                CCParamKeys.TEMPERATURE to 0.0f,
                CCParamKeys.TINT to 0.0f,
                CCParamKeys.SHADOW_HUE to 0.58f,
                CCParamKeys.SHADOW_SAT to 0.0f,
                CCParamKeys.HIGHLIGHT_HUE to 0.11f,
                CCParamKeys.HIGHLIGHT_SAT to 0.0f
            )
        ),
        CCLayer(
            id = ID_OPTICS,
            type = CCLayerType.CINEMA_OPTICS,
            name = "Cinema Optics",
            enabled = true,
            opacity = 1.0f,
            params = mapOf(
                CCParamKeys.HALATION_THRESHOLD to 0.82f,
                CCParamKeys.HALATION_INTENSITY to 0.0f,
                CCParamKeys.VIGNETTE_RADIUS to 0.85f,
                CCParamKeys.VIGNETTE_SOFTNESS to 0.35f,
                CCParamKeys.FILM_GRAIN to 0.0f
            )
        ),
        CCLayer(
            id = ID_LUT,
            type = CCLayerType.LUT_3D,
            name = "3D LUT Layer",
            enabled = true,
            opacity = 1.0f,
            params = mapOf(
                CCParamKeys.LUT_INTENSITY to 0.85f
            )
        )
    )
}

@Serializable
enum class PresetCategory(val label: String) {
    CUSTOM("CUSTOM"),
    CINEMA("CINEMA"),
    FILM_STOCK("FILM STOCK"),
    NOIR_BW("NOIR / B&W"),
    NIGHT_NEON("NIGHT / NEON"),
    PORTRAIT("PORTRAIT"),
    STREET("STREET"),
    NIGHT("NIGHT");

    companion object {
        val userAssignable: List<PresetCategory> = listOf(
            CUSTOM,
            CINEMA,
            PORTRAIT,
            STREET,
            NIGHT
        )
    }
}

enum class PresetFilterCategory(val label: String) {
    ALL("ALL"),
    MY_PRESETS("MY PRESETS"),
    CINEMA("CINEMA"),
    FILM_STOCK("FILM STOCK"),
    NOIR_BW("NOIR / B&W"),
    NIGHT_NEON("NIGHT / NEON");

    fun matches(preset: PixiPreset): Boolean = when (this) {
        ALL -> true
        MY_PRESETS -> !preset.isFactory
        CINEMA -> preset.category == PresetCategory.CINEMA
        FILM_STOCK -> preset.category == PresetCategory.FILM_STOCK ||
            preset.category == PresetCategory.PORTRAIT ||
            preset.category == PresetCategory.STREET
        NOIR_BW -> preset.category == PresetCategory.NOIR_BW
        NIGHT_NEON -> preset.category == PresetCategory.NIGHT_NEON ||
            preset.category == PresetCategory.NIGHT
    }
}

@Serializable
data class PixiPreset(
    val id: String,
    val name: String,
    val createdAtEpochMs: Long,
    val layers: List<CCLayer>,
    val activeLutId: String? = null,
    val activeLutName: String? = null,
    val activeLutPath: String? = null,
    val category: PresetCategory = PresetCategory.CUSTOM,
    val isFactory: Boolean = false,
    val description: String = "",
    val lockedWhiteBalanceKelvin: Int? = null,
    val lockedExposureEv: Float? = null,
    val previewShadowHex: Long = 0xFF14181F,
    val previewMidtoneHex: Long = 0xFF5A5E66,
    val previewHighlightHex: Long = 0xFFDCD8D0
)

@Serializable
data class PixiPresetPack(
    val packName: String = "PIXI ZERO Preset Pack",
    val version: Int = 1,
    val presets: List<PixiPreset> = emptyList()
)

@Serializable
data class MemorySlotData(
    val slot: Int, // 1, 2, or 3
    val label: String = "C$slot",
    val savedAtEpochMs: Long,
    val optics: OpticsState,
    val layers: List<CCLayer>,
    val activeLutId: String? = null,
    val activeLutName: String? = null,
    val activeLutPath: String? = null
)

@Serializable
data class RemoteLutCatalogEntry(
    val id: String,
    val name: String,
    val author: String = "Community",
    val category: String = "Cinema",
    val url: String,
    val description: String = ""
)

@Serializable
data class RemoteLutCatalogWrapper(
    val luts: List<RemoteLutCatalogEntry> = emptyList()
)

data class LutItem(
    val id: String,
    val name: String,
    val author: String,
    val category: String,
    val description: String,
    val remoteUrl: String? = null,
    val localPath: String? = null,
    val isBuiltIn: Boolean = false,
    val isDownloaded: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadProgress: Float = 0f
)

data class ExifStampMetadata(
    val iso: Int,
    val shutterSpeedFormatted: String,
    val kelvin: Int,
    val focalLabel: String,
    val lutName: String?
)

data class CapturedMedia(
    val uriString: String,
    val isVideo: Boolean,
    val displayName: String,
    val timestampMs: Long,
    val cleanOriginalUriString: String? = null,
    val exifSummary: String = ""
)

data class TelemetryState(
    val liveIso: Int = 400,
    val liveShutterNs: Long = 8_000_000L,
    val liveKelvin: Int = 5600,
    val liveFps: Int = 60,
    val gpuPassMs: Float = 0.8f
)

data class HorizonState(
    val rollDeg: Float = 0f,
    val pitchDeg: Float = 0f
) {
    val isLevel: Boolean
        get() = kotlin.math.abs(rollDeg) <= 1.5f && kotlin.math.abs(pitchDeg) <= 3.0f
}

data class HistogramData(
    val red: FloatArray = FloatArray(32),
    val green: FloatArray = FloatArray(32),
    val blue: FloatArray = FloatArray(32),
    val luma: FloatArray = FloatArray(32)
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is HistogramData) return false
        return red.contentEquals(other.red) &&
            green.contentEquals(other.green) &&
            blue.contentEquals(other.blue) &&
            luma.contentEquals(other.luma)
    }

    override fun hashCode(): Int {
        var result = red.contentHashCode()
        result = 31 * result + green.contentHashCode()
        result = 31 * result + blue.contentHashCode()
        result = 31 * result + luma.contentHashCode()
        return result
    }
}

data class RegisteredAiTool(
    val name: String,
    val parameters: String,
    val description: String,
    val domain: String
)

data class AiActionLogEntry(
    val id: String,
    val timestamp: String,
    val toolName: String,
    val summary: String,
    val isError: Boolean = false
)

data class CameraState(
    val optics: OpticsState = OpticsState(),
    val selectedOpticsParam: OpticsParameter = OpticsParameter.EV,
    val ccLayers: List<CCLayer> = DefaultCCLayers.createDefaults(),
    val soloLayerId: String? = null,
    val activeLutId: String? = null,
    val activeLutName: String? = null,
    val activeLutPath: String? = null,
    val compareOriginal: Boolean = false,
    val splitWipeEnabled: Boolean = false,
    val splitWipePosition: Float = 0.5f, // 0.05 .. 0.95
    val gridMode: GridOverlayMode = GridOverlayMode.RULE_OF_THIRDS,
    val anamorphicDesqueeze: AnamorphicDesqueeze = AnamorphicDesqueeze.NONE,
    val showFalseColor: Boolean = false,
    val showHistogram: Boolean = true,
    val showPeakingZebra: Boolean = false,
    val showHorizonLevel: Boolean = true,
    val showAiDrawer: Boolean = false,
    val aiBusy: Boolean = false,
    val aiLogs: List<AiActionLogEntry> = emptyList(),
    val aiLastNote: String? = null,
    val cameraMode: CameraMode = CameraMode.PHOTO,
    val videoResolution: VideoResolution = VideoResolution.HD_1080P,
    val videoFrameRate: VideoFrameRate = VideoFrameRate.FPS_60,
    val dualSaveEnabled: Boolean = true,
    val archivalFrameStampEnabled: Boolean = false,
    val activeLens: LensOption = LensOption.WIDE,
    val activeDockTab: DockTab = DockTab.OPTICS,
    val isDockExpanded: Boolean = true,
    val activeMemorySlot: Int? = null,
    val memorySlots: Map<Int, MemorySlotData> = emptyMap(),
    val isRecording: Boolean = false,
    val recordingSeconds: Long = 0L,
    val isCapturingPhoto: Boolean = false,
    val lastCapturedMedia: CapturedMedia? = null,
    val capturedHistory: List<CapturedMedia> = emptyList(),
    val telemetry: TelemetryState = TelemetryState(),
    val lutCatalog: List<LutItem> = emptyList(),
    val catalogUrl: String = DEFAULT_GITHUB_CATALOG_URL,
    val isCatalogLoading: Boolean = false,
    val catalogStatusMessage: String? = null,
    val savedPresets: List<PixiPreset> = emptyList(),
    val activePresetId: String? = null,
    val selectedPresetFilter: PresetFilterCategory = PresetFilterCategory.ALL,
    val geminiApiKeySaved: Boolean = false,
    val geminiApiKeyMasked: String = "",
    val statusBanner: String? = null
) {
    companion object {
        const val DEFAULT_GITHUB_CATALOG_URL =
            "https://raw.githubusercontent.com/monoproxy/m-mode-luts/main/catalog.json"
    }
}

/**
 * Formats shutter speed in nanoseconds into standard photography notation (e.g., 1/125s, 1/4000s, 0.5s).
 */
fun formatShutterSpeed(ns: Long): String {
    if (ns <= 0L) return "AUTO"
    val seconds = ns / 1_000_000_000.0
    return if (seconds >= 0.4) {
        String.format("%.1fs", seconds)
    } else {
        val denom = (1.0 / seconds).toInt().coerceAtLeast(1)
        "1/${denom}s"
    }
}
