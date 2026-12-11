package com.example.pixizero.ai

import android.graphics.Bitmap
import android.util.Base64
import com.example.pixizero.state.AiActionLogEntry
import com.example.pixizero.state.AnamorphicDesqueeze
import com.example.pixizero.state.CCParamKeys
import com.example.pixizero.state.CameraCommandBus
import com.example.pixizero.state.CameraState
import com.example.pixizero.state.DefaultCCLayers
import com.example.pixizero.state.PixiPreset
import com.example.pixizero.state.PresetBlendMode
import com.example.pixizero.state.PresetCategory
import com.example.pixizero.state.PresetInnerModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Direct BYOK Gemini 2.5 Flash REST Function Calling Colorist & Camera Orchestrator.
 * Zero backend required: reads the user's encrypted personal Gemini API key, sends multimodal
 * viewfinder or reference-still JPEG frames with strict JSON `functionDeclarations`, and dispatches
 * every returned `functionCall` exclusively through [CameraCommandBus].
 */
class GeminiColoristAgent(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()
) {
    companion object {
        private const val GEMINI_ENDPOINT =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }

    data class ExecutionReport(
        val logs: List<AiActionLogEntry>,
        val assistantNote: String?,
        val appliedCallCount: Int
    )

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /**
     * Workflow 1: Live Viewfinder Prompting.
     * Analyzes the live GPU viewfinder snapshot alongside the photographer's creative direction
     * and dispatches function calls directly through [CameraCommandBus].
     */
    suspend fun gradeLiveViewfinder(
        apiKey: String,
        userPrompt: String,
        viewfinderBitmap: Bitmap,
        stateProvider: () -> CameraState,
        commandBus: CameraCommandBus,
        onBakePresetStack: (name: String, category: PresetCategory) -> PixiPreset?
    ): Result<ExecutionReport> = withContext(Dispatchers.IO) {
        val jpegBase64 = bitmapToJpegBase64(viewfinderBitmap, maxDim = 640, quality = 80)
        val promptText = buildString {
            appendLine("WORKFLOW: LIVE VIEWFINDER GRADE & MULTI-PRESET ORCHESTRATION")
            appendLine("Photographer request: $userPrompt")
            appendLine("Analyze the attached live viewfinder frame's lighting, highlights, shadows, color cast, and mood.")
            appendLine("Invoke the appropriate PIXI ZERO function tools immediately (including multi-preset stacking, blend modes, and inner module toggles when mixing looks).")
        }
        executeMultimodalRequest(
            apiKey = apiKey,
            promptText = promptText,
            imageBase64 = jpegBase64,
            stateProvider = stateProvider,
            commandBus = commandBus,
            onBakePresetStack = onBakePresetStack
        )
    }

    /**
     * Workflow 2: Reference Still Color Match.
     * Analyzes a picked movie frame or reference photograph's contrast curve, split toning,
     * halation, vignette, film grain, and LUT profile, then builds the matching live CC stack.
     */
    suspend fun matchReferenceStill(
        apiKey: String,
        referenceBitmap: Bitmap,
        optionalDirection: String,
        stateProvider: () -> CameraState,
        commandBus: CameraCommandBus,
        onBakePresetStack: (name: String, category: PresetCategory) -> PixiPreset?
    ): Result<ExecutionReport> = withContext(Dispatchers.IO) {
        val jpegBase64 = bitmapToJpegBase64(referenceBitmap, maxDim = 768, quality = 82)
        val promptText = buildString {
            appendLine("WORKFLOW: REFERENCE STILL COLOR MATCH")
            appendLine("Analyze the attached reference photograph/cinema still in detail:")
            appendLine("1. Measure contrast, shadow lift/crush, and highlight roll-off.")
            appendLine("2. Measure shadow split-tone hue/saturation and highlight split-tone hue/saturation.")
            appendLine("3. Measure overall saturation, vibrance, color temperature, and green/magenta tint.")
            appendLine("4. Estimate optical halation glow, radial lens vignette, and 35mm film grain.")
            appendLine("5. Either stack complementary presets via stack_preset_layer() or dial exact CC layers + 3D LUT.")
            if (optionalDirection.isNotBlank()) {
                appendLine("Additional photographer notes: $optionalDirection")
            }
            appendLine("First call reset_all_cc() if needed, then call the tools to replicate this exact grade live on the camera.")
        }
        executeMultimodalRequest(
            apiKey = apiKey,
            promptText = promptText,
            imageBase64 = jpegBase64,
            stateProvider = stateProvider,
            commandBus = commandBus,
            onBakePresetStack = onBakePresetStack
        )
    }

    private suspend fun executeMultimodalRequest(
        apiKey: String,
        promptText: String,
        imageBase64: String,
        stateProvider: () -> CameraState,
        commandBus: CameraCommandBus,
        onBakePresetStack: (name: String, category: PresetCategory) -> PixiPreset?
    ): Result<ExecutionReport> = runCatching {
        val requestBodyJson = buildRequestPayload(
            promptText = promptText,
            imageBase64 = imageBase64,
            currentState = stateProvider()
        )

        val request = Request.Builder()
            .url(GEMINI_ENDPOINT)
            .header("x-goog-api-key", apiKey.trim())
            .header("Content-Type", "application/json")
            .post(requestBodyJson.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val rawResponse = httpClient.newCall(request).execute().use { response ->
            val bodyStr = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val apiError = extractApiErrorMessage(bodyStr)
                throw IllegalStateException("Gemini API HTTP ${response.code}: $apiError")
            }
            bodyStr
        }

        val root = json.parseToJsonElement(rawResponse).jsonObject
        val candidates = root["candidates"]?.jsonArray.orEmpty()
        if (candidates.isEmpty()) {
            throw IllegalStateException("Gemini returned no candidates")
        }

        val parts = candidates.first().jsonObject["content"]?.jsonObject?.get("parts")?.jsonArray.orEmpty()
        val appliedLogs = mutableListOf<AiActionLogEntry>()
        val textNotes = mutableListOf<String>()
        var appliedCount = 0

        for (partElement in parts) {
            val partObj = partElement.jsonObject
            partObj["text"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let {
                textNotes.add(it.trim())
            }
            val fnCall = partObj["functionCall"]?.jsonObject ?: continue
            val fnName = fnCall["name"]?.jsonPrimitive?.contentOrNull ?: continue
            val fnArgs = fnCall["args"]?.jsonObject ?: buildJsonObject {}

            val entry = withContext(Dispatchers.Main) {
                dispatchFunctionCall(
                    name = fnName,
                    args = fnArgs,
                    currentState = stateProvider(),
                    commandBus = commandBus,
                    onBakePresetStack = onBakePresetStack
                )
            }
            appliedLogs.add(entry)
            if (!entry.isError) appliedCount++
        }

        val combinedNote = textNotes.joinToString(" ").takeIf { it.isNotBlank() }
        if (appliedCount == 0 && combinedNote == null) {
            appliedLogs.add(
                AiActionLogEntry(
                    id = UUID.randomUUID().toString(),
                    timestamp = nowClock(),
                    toolName = "gemini",
                    summary = "No camera adjustments returned for prompt",
                    isError = false
                )
            )
        }

        ExecutionReport(
            logs = appliedLogs,
            assistantNote = combinedNote,
            appliedCallCount = appliedCount
        )
    }

    /**
     * Strictly routes every Gemini `functionCall` through atomic [CameraCommandBus] methods.
     */
    private fun dispatchFunctionCall(
        name: String,
        args: JsonObject,
        currentState: CameraState,
        commandBus: CameraCommandBus,
        onBakePresetStack: (name: String, category: PresetCategory) -> PixiPreset?
    ): AiActionLogEntry {
        val ts = nowClock()
        return try {
            when (name) {
                "set_camera_optics" -> {
                    val changes = mutableListOf<String>()
                    args.optFloat("ev")?.let { ev ->
                        val clamped = ev.coerceIn(-3f, 3f)
                        commandBus.setExposure(clamped)
                        changes += String.format(Locale.US, "EV=%+.2f", clamped)
                    }
                    args.optInt("iso")?.let { iso ->
                        if (iso <= 0) {
                            commandBus.setIso(null)
                            changes += "ISO=AUTO"
                        } else {
                            commandBus.setIso(iso.coerceIn(50, 6400))
                            changes += "ISO=${iso.coerceIn(50, 6400)}"
                        }
                    }
                    args.optLong("shutter_ns")?.let { ns ->
                        if (ns <= 0L) {
                            commandBus.setShutterSpeed(null)
                            changes += "SHUTTER=AUTO"
                        } else {
                            commandBus.setShutterSpeed(ns.coerceIn(125_000L, 1_000_000_000L))
                            changes += "SHUTTER=${ns}ns"
                        }
                    }
                    args.optInt("kelvin")?.let { k ->
                        if (k <= 0) {
                            commandBus.setWhiteBalance(null)
                            changes += "WB=AUTO"
                        } else {
                            val clampedK = k.coerceIn(2500, 8500)
                            commandBus.setWhiteBalance(clampedK)
                            changes += "WB=${clampedK}K"
                        }
                    }
                    args.optString("focus_mode")?.lowercase(Locale.US)?.let { mode ->
                        when (mode) {
                            "auto", "af", "continuous" -> {
                                commandBus.setFocusDistance(null)
                                changes += "FOCUS=AF"
                            }
                            "infinity", "far" -> {
                                commandBus.setFocusDistance(0.0f)
                                changes += "FOCUS=INF"
                            }
                            "macro", "close" -> {
                                commandBus.setFocusDistance(8.0f)
                                changes += "FOCUS=MACRO"
                            }
                            "manual", "mf" -> {
                                commandBus.setFocusDistance(2.0f)
                                changes += "FOCUS=MF(2.0D)"
                            }
                        }
                    }
                    AiActionLogEntry(
                        id = UUID.randomUUID().toString(),
                        timestamp = ts,
                        toolName = name,
                        summary = changes.joinToString(", ").ifEmpty { "optics unchanged" }
                    )
                }

                "set_tone_layer" -> {
                    val id = DefaultCCLayers.ID_TONE
                    val changes = mutableListOf<String>()
                    args.optBool("enabled")?.let {
                        commandBus.toggleCCLayer(id, it)
                        changes += if (it) "ON" else "OFF"
                    } ?: commandBus.toggleCCLayer(id, true)
                    args.optFloat("opacity")?.let {
                        val c = it.coerceIn(0f, 1f)
                        commandBus.setCCLayerOpacity(id, c)
                        changes += "mix=${(c * 100).toInt()}%"
                    }
                    args.optFloat("exposure")?.let {
                        val c = it.coerceIn(-2f, 2f)
                        commandBus.updateCCLayerParam(id, CCParamKeys.EXPOSURE, c)
                        changes += String.format(Locale.US, "exp=%+.2f", c)
                    }
                    args.optFloat("contrast")?.let {
                        val c = it.coerceIn(-1f, 1f)
                        commandBus.updateCCLayerParam(id, CCParamKeys.CONTRAST, c)
                        changes += String.format(Locale.US, "con=%+.2f", c)
                    }
                    args.optFloat("highlights")?.let {
                        val c = it.coerceIn(-1f, 1f)
                        commandBus.updateCCLayerParam(id, CCParamKeys.HIGHLIGHTS, c)
                        changes += String.format(Locale.US, "hi=%+.2f", c)
                    }
                    args.optFloat("shadows")?.let {
                        val c = it.coerceIn(-1f, 1f)
                        commandBus.updateCCLayerParam(id, CCParamKeys.SHADOWS, c)
                        changes += String.format(Locale.US, "sh=%+.2f", c)
                    }
                    AiActionLogEntry(
                        id = UUID.randomUUID().toString(),
                        timestamp = ts,
                        toolName = name,
                        summary = changes.joinToString(", ").ifEmpty { "tone updated" }
                    )
                }

                "set_color_split_layer" -> {
                    val id = DefaultCCLayers.ID_COLOR
                    val changes = mutableListOf<String>()
                    args.optBool("enabled")?.let {
                        commandBus.toggleCCLayer(id, it)
                        changes += if (it) "ON" else "OFF"
                    } ?: commandBus.toggleCCLayer(id, true)
                    args.optFloat("opacity")?.let {
                        val c = it.coerceIn(0f, 1f)
                        commandBus.setCCLayerOpacity(id, c)
                        changes += "mix=${(c * 100).toInt()}%"
                    }
                    args.optFloat("saturation")?.let {
                        val c = it.coerceIn(-1f, 1f)
                        commandBus.updateCCLayerParam(id, CCParamKeys.SATURATION, c)
                        changes += String.format(Locale.US, "sat=%+.2f", c)
                    }
                    args.optFloat("vibrance")?.let {
                        val c = it.coerceIn(-1f, 1f)
                        commandBus.updateCCLayerParam(id, CCParamKeys.VIBRANCE, c)
                        changes += String.format(Locale.US, "vib=%+.2f", c)
                    }
                    args.optFloat("temp")?.let {
                        val c = it.coerceIn(-1f, 1f)
                        commandBus.updateCCLayerParam(id, CCParamKeys.TEMPERATURE, c)
                        changes += String.format(Locale.US, "tmp=%+.2f", c)
                    }
                    args.optFloat("tint")?.let {
                        val c = it.coerceIn(-1f, 1f)
                        commandBus.updateCCLayerParam(id, CCParamKeys.TINT, c)
                        changes += String.format(Locale.US, "tnt=%+.2f", c)
                    }
                    args.optFloat("shadow_hue")?.let {
                        val normalized = if (it > 1f) (it % 360f) / 360f else it.coerceIn(0f, 1f)
                        commandBus.updateCCLayerParam(id, CCParamKeys.SHADOW_HUE, normalized)
                        changes += "shH=${(normalized * 360).toInt()}°"
                    }
                    args.optFloat("shadow_sat")?.let {
                        val c = it.coerceIn(0f, 1f)
                        commandBus.updateCCLayerParam(id, CCParamKeys.SHADOW_SAT, c)
                        changes += "shS=${(c * 100).toInt()}%"
                    }
                    args.optFloat("highlight_hue")?.let {
                        val normalized = if (it > 1f) (it % 360f) / 360f else it.coerceIn(0f, 1f)
                        commandBus.updateCCLayerParam(id, CCParamKeys.HIGHLIGHT_HUE, normalized)
                        changes += "hiH=${(normalized * 360).toInt()}°"
                    }
                    args.optFloat("highlight_sat")?.let {
                        val c = it.coerceIn(0f, 1f)
                        commandBus.updateCCLayerParam(id, CCParamKeys.HIGHLIGHT_SAT, c)
                        changes += "hiS=${(c * 100).toInt()}%"
                    }
                    AiActionLogEntry(
                        id = UUID.randomUUID().toString(),
                        timestamp = ts,
                        toolName = name,
                        summary = changes.joinToString(", ").ifEmpty { "color updated" }
                    )
                }

                "set_cinema_optics_layer" -> {
                    val id = DefaultCCLayers.ID_OPTICS
                    val changes = mutableListOf<String>()
                    args.optBool("enabled")?.let {
                        commandBus.toggleCCLayer(id, it)
                        changes += if (it) "ON" else "OFF"
                    } ?: commandBus.toggleCCLayer(id, true)
                    args.optFloat("opacity")?.let {
                        val c = it.coerceIn(0f, 1f)
                        commandBus.setCCLayerOpacity(id, c)
                        changes += "mix=${(c * 100).toInt()}%"
                    }
                    args.optFloat("halation")?.let {
                        val c = it.coerceIn(0f, 1f)
                        commandBus.updateCCLayerParam(id, CCParamKeys.HALATION_INTENSITY, c)
                        changes += "hal=${(c * 100).toInt()}%"
                    }
                    args.optFloat("vignette")?.let {
                        // Accept intuitive 0..1 vignette strength (0=none -> radius 1.0, 1=strong -> radius 0.35)
                        val strength = it.coerceIn(0f, 1f)
                        val radius = (1.0f - strength * 0.65f).coerceIn(0.25f, 1.0f)
                        commandBus.updateCCLayerParam(id, CCParamKeys.VIGNETTE_RADIUS, radius)
                        changes += "vig=${(strength * 100).toInt()}%"
                    }
                    args.optFloat("grain")?.let {
                        val c = it.coerceIn(0f, 1f)
                        commandBus.updateCCLayerParam(id, CCParamKeys.FILM_GRAIN, c)
                        changes += "grain=${(c * 100).toInt()}%"
                    }
                    AiActionLogEntry(
                        id = UUID.randomUUID().toString(),
                        timestamp = ts,
                        toolName = name,
                        summary = changes.joinToString(", ").ifEmpty { "cinema optics updated" }
                    )
                }

                "apply_lut_preset" -> {
                    val requestedName = args.optString("lut_name").orEmpty().trim()
                    val intensity = args.optFloat("intensity")?.coerceIn(0f, 1f)
                    if (requestedName.equals("none", ignoreCase = true) ||
                        requestedName.equals("clear", ignoreCase = true) ||
                        requestedName.isBlank()
                    ) {
                        commandBus.clearLut()
                        AiActionLogEntry(
                            id = UUID.randomUUID().toString(),
                            timestamp = ts,
                            toolName = name,
                            summary = "LUT cleared"
                        )
                    } else {
                        val matched = findBestMatchingLut(requestedName, currentState)
                        if (matched != null) {
                            if (matched.isBuiltIn) {
                                commandBus.applyBuiltInLut(matched.id, matched.name)
                            } else if (matched.localPath != null) {
                                commandBus.applyLutFromFile(matched.localPath, matched.id, matched.name)
                            }
                            if (intensity != null) {
                                commandBus.updateCCLayerParam(
                                    DefaultCCLayers.ID_LUT,
                                    CCParamKeys.LUT_INTENSITY,
                                    intensity
                                )
                            }
                            val mixPct = ((intensity ?: 0.85f) * 100).toInt()
                            AiActionLogEntry(
                                id = UUID.randomUUID().toString(),
                                timestamp = ts,
                                toolName = name,
                                summary = "${matched.name} @ $mixPct%"
                            )
                        } else {
                            AiActionLogEntry(
                                id = UUID.randomUUID().toString(),
                                timestamp = ts,
                                toolName = name,
                                summary = "LUT '$requestedName' not found locally",
                                isError = true
                            )
                        }
                    }
                }

                "set_anamorphic_desqueeze" -> {
                    val factor = args.optFloat("factor") ?: 1.0f
                    val desqueeze = AnamorphicDesqueeze.fromFactor(factor)
                    commandBus.setAnamorphicDesqueeze(desqueeze)
                    AiActionLogEntry(
                        id = UUID.randomUUID().toString(),
                        timestamp = ts,
                        toolName = name,
                        summary = "desqueeze=${desqueeze.label}"
                    )
                }

                "reset_all_cc" -> {
                    commandBus.resetAllCC()
                    AiActionLogEntry(
                        id = UUID.randomUUID().toString(),
                        timestamp = ts,
                        toolName = name,
                        summary = "CC stack, preset stack & active LUTs reset"
                    )
                }

                "stack_preset_layer" -> {
                    val queryName = args.optString("preset_name").orEmpty().trim()
                    val matched = findBestMatchingPreset(queryName, currentState)
                    if (matched == null) {
                        AiActionLogEntry(
                            id = UUID.randomUUID().toString(),
                            timestamp = ts,
                            toolName = name,
                            summary = "Preset '$queryName' not found",
                            isError = true
                        )
                    } else {
                        val blendMode = PresetBlendMode.fromNameFlexible(args.optString("blend_mode"))
                        val opacity = (args.optFloat("opacity") ?: 1.0f).coerceIn(0f, 1f)
                        val modulesArray = args["enabled_modules"]?.jsonArray
                        val parsedModules = if (modulesArray != null && modulesArray.isNotEmpty()) {
                            modulesArray.mapNotNull { el ->
                                PresetInnerModule.fromNameFlexible(el.jsonPrimitive.contentOrNull)
                            }.toSet().ifEmpty { PresetInnerModule.ALL }
                        } else {
                            PresetInnerModule.ALL
                        }
                        val idx = commandBus.stackPresetLayer(
                            preset = matched,
                            blendMode = blendMode,
                            opacity = opacity,
                            enabledModules = parsedModules
                        )
                        if (idx < 0) {
                            AiActionLogEntry(
                                id = UUID.randomUUID().toString(),
                                timestamp = ts,
                                toolName = name,
                                summary = "Stack full (max 5 layers)",
                                isError = true
                            )
                        } else {
                            val cleanName = matched.name.replace(Regex("^\\d{2}\\.\\s*"), "")
                            val modSummary = parsedModules.joinToString("+") { it.shortLabel }
                            AiActionLogEntry(
                                id = UUID.randomUUID().toString(),
                                timestamp = ts,
                                toolName = name,
                                summary = "L${idx + 1} $cleanName [${blendMode.shortLabel} ${(opacity * 100).toInt()}%] ($modSummary)"
                            )
                        }
                    }
                }

                "update_stacked_preset_layer" -> {
                    val rawIdx = args.optInt("layer_index") ?: 0
                    val stack = currentState.presetStack
                    val resolvedIdx = when {
                        rawIdx in stack.indices -> rawIdx
                        (rawIdx - 1) in stack.indices -> rawIdx - 1
                        else -> -1
                    }
                    if (resolvedIdx < 0) {
                        AiActionLogEntry(
                            id = UUID.randomUUID().toString(),
                            timestamp = ts,
                            toolName = name,
                            summary = "Layer index $rawIdx out of bounds (stack size=${stack.size})",
                            isError = true
                        )
                    } else {
                        val target = stack[resolvedIdx]
                        val changes = mutableListOf<String>()
                        args.optBool("enabled")?.let {
                            commandBus.togglePresetLayerEnabled(target.instanceId, it)
                            changes += if (it) "ON" else "MUTED"
                        }
                        args.optFloat("opacity")?.let {
                            val c = it.coerceIn(0f, 1f)
                            commandBus.setPresetLayerOpacity(target.instanceId, c)
                            changes += "${(c * 100).toInt()}%"
                        }
                        args.optString("blend_mode")?.let { bmStr ->
                            val bm = PresetBlendMode.fromNameFlexible(bmStr)
                            commandBus.setPresetLayerBlendMode(target.instanceId, bm)
                            changes += bm.label
                        }
                        args["module_toggles"]?.jsonObject?.forEach { (modKey, valEl) ->
                            val mod = PresetInnerModule.fromNameFlexible(modKey)
                            val flag = valEl.jsonPrimitive.booleanOrNull
                            if (mod != null && flag != null) {
                                commandBus.togglePresetLayerModule(target.instanceId, mod, flag)
                                changes += "${mod.shortLabel}=${if (flag) "ON" else "OFF"}"
                            }
                        }
                        args["property_overrides"]?.jsonObject?.forEach { (rawKey, valEl) ->
                            val num = valEl.jsonPrimitive.doubleOrNull?.toFloat() ?: return@forEach
                            val mapped = mapOverrideParamKey(rawKey)
                            if (mapped == CCParamKeys.LUT_INTENSITY) {
                                commandBus.setPresetLayerLutIntensity(target.instanceId, num.coerceIn(0f, 1f))
                                changes += "lut=${(num.coerceIn(0f, 1f) * 100).toInt()}%"
                            } else if (mapped != null) {
                                val normalizedVal = if (rawKey.equals("vignette", ignoreCase = true) ||
                                    rawKey.equals("vignette_strength", ignoreCase = true)
                                ) {
                                    (1.0f - num.coerceIn(0f, 1f) * 0.65f).coerceIn(0.25f, 1.0f)
                                } else {
                                    num
                                }
                                commandBus.updatePresetLayerOverride(target.instanceId, mapped, normalizedVal)
                                changes += String.format(Locale.US, "%s=%.2f", rawKey, normalizedVal)
                            }
                        }
                        AiActionLogEntry(
                            id = UUID.randomUUID().toString(),
                            timestamp = ts,
                            toolName = name,
                            summary = "L${resolvedIdx + 1} ${target.presetName}: ${changes.joinToString(", ").ifEmpty { "updated" }}"
                        )
                    }
                }

                "reorder_or_remove_preset_layer" -> {
                    val rawIdx = args.optInt("layer_index") ?: 0
                    val action = args.optString("action").orEmpty().trim().uppercase(Locale.US)
                    val stack = currentState.presetStack
                    val resolvedIdx = when {
                        rawIdx in stack.indices -> rawIdx
                        (rawIdx - 1) in stack.indices -> rawIdx - 1
                        else -> -1
                    }
                    if (resolvedIdx < 0) {
                        AiActionLogEntry(
                            id = UUID.randomUUID().toString(),
                            timestamp = ts,
                            toolName = name,
                            summary = "Layer index $rawIdx out of bounds",
                            isError = true
                        )
                    } else {
                        val target = stack[resolvedIdx]
                        when (action) {
                            "UP" -> {
                                val toIdx = (resolvedIdx - 1).coerceAtLeast(0)
                                commandBus.reorderPresetLayer(resolvedIdx, toIdx)
                                AiActionLogEntry(UUID.randomUUID().toString(), ts, name, "Moved ${target.presetName} UP → L${toIdx + 1}")
                            }
                            "DOWN" -> {
                                val toIdx = (resolvedIdx + 1).coerceAtMost(stack.lastIndex)
                                commandBus.reorderPresetLayer(resolvedIdx, toIdx)
                                AiActionLogEntry(UUID.randomUUID().toString(), ts, name, "Moved ${target.presetName} DOWN → L${toIdx + 1}")
                            }
                            "REMOVE", "DELETE" -> {
                                commandBus.removePresetLayer(target.instanceId)
                                AiActionLogEntry(UUID.randomUUID().toString(), ts, name, "Removed ${target.presetName}")
                            }
                            else -> AiActionLogEntry(
                                UUID.randomUUID().toString(),
                                ts,
                                name,
                                "Unknown action '$action' (expected UP, DOWN, or REMOVE)",
                                isError = true
                            )
                        }
                    }
                }

                "bake_preset_stack" -> {
                    val newName = args.optString("new_preset_name").orEmpty().trim().ifBlank { "AI Mixed Look" }
                    val catStr = args.optString("category").orEmpty().trim().uppercase(Locale.US)
                    val category = PresetCategory.entries.firstOrNull {
                        it.name == catStr || it.label.equals(catStr, ignoreCase = true)
                    } ?: PresetCategory.CUSTOM
                    val baked = onBakePresetStack(newName, category)
                    AiActionLogEntry(
                        id = UUID.randomUUID().toString(),
                        timestamp = ts,
                        toolName = name,
                        summary = if (baked != null) {
                            "Baked '${baked.name}' (${baked.recipeSummary ?: category.label})"
                        } else {
                            "Failed to bake empty stack"
                        },
                        isError = baked == null
                    )
                }

                else -> AiActionLogEntry(
                    id = UUID.randomUUID().toString(),
                    timestamp = ts,
                    toolName = name,
                    summary = "Unrecognized tool call ignored",
                    isError = true
                )
            }
        } catch (e: Exception) {
            AiActionLogEntry(
                id = UUID.randomUUID().toString(),
                timestamp = ts,
                toolName = name,
                summary = "Error: ${e.localizedMessage ?: "invalid args"}",
                isError = true
            )
        }
    }

    private fun mapOverrideParamKey(rawKey: String): String? = when (rawKey.trim().lowercase(Locale.US)) {
        "exposure", "exp" -> CCParamKeys.EXPOSURE
        "contrast", "con" -> CCParamKeys.CONTRAST
        "highlights", "highlight" -> CCParamKeys.HIGHLIGHTS
        "shadows", "shadow" -> CCParamKeys.SHADOWS
        "fade", "black_lift", "blacklift" -> CCParamKeys.FADE
        "clarity" -> CCParamKeys.CLARITY
        "saturation", "sat" -> CCParamKeys.SATURATION
        "vibrance", "vib" -> CCParamKeys.VIBRANCE
        "temperature", "temp" -> CCParamKeys.TEMPERATURE
        "tint" -> CCParamKeys.TINT
        "shadow_hue", "shadowhue" -> CCParamKeys.SHADOW_HUE
        "shadow_sat", "shadowsat" -> CCParamKeys.SHADOW_SAT
        "highlight_hue", "highlighthue" -> CCParamKeys.HIGHLIGHT_HUE
        "highlight_sat", "highlightsat" -> CCParamKeys.HIGHLIGHT_SAT
        "halation", "halation_intensity", "halationintensity" -> CCParamKeys.HALATION_INTENSITY
        "halation_threshold", "halationthreshold" -> CCParamKeys.HALATION_THRESHOLD
        "vignette", "vignette_strength", "vignette_radius", "vignetteradius" -> CCParamKeys.VIGNETTE_RADIUS
        "vignette_softness", "vignettesoftness" -> CCParamKeys.VIGNETTE_SOFTNESS
        "grain", "film_grain", "filmgrain" -> CCParamKeys.FILM_GRAIN
        "lut_intensity", "lutintensity", "lut" -> CCParamKeys.LUT_INTENSITY
        "curve_strength", "curvestrength" -> "curveStrength"
        else -> null
    }

    private fun findBestMatchingPreset(
        query: String,
        state: CameraState
    ): PixiPreset? {
        val q = query.lowercase(Locale.US).trim()
        if (q.isEmpty()) return null
        val candidates = state.savedPresets
        return candidates.firstOrNull { p ->
            val clean = p.name.replace(Regex("^\\d{2}\\.\\s*"), "").lowercase(Locale.US)
            clean == q || p.name.lowercase(Locale.US) == q || p.id.equals(q, ignoreCase = true)
        } ?: candidates.firstOrNull { p ->
            val clean = p.name.replace(Regex("^\\d{2}\\.\\s*"), "").lowercase(Locale.US)
            clean.contains(q) || q.contains(clean)
        } ?: candidates.maxByOrNull { p ->
            val haystack = "${p.name} ${p.description} ${p.category.label}".lowercase(Locale.US)
            val tokens = q.split(Regex("[^a-z0-9]+")).filter { it.length >= 2 }
            tokens.count { haystack.contains(it) }
        }?.takeIf { p ->
            val haystack = "${p.name} ${p.description} ${p.category.label}".lowercase(Locale.US)
            val tokens = q.split(Regex("[^a-z0-9]+")).filter { it.length >= 2 }
            tokens.any { haystack.contains(it) }
        }
    }

    private fun findBestMatchingLut(
        query: String,
        state: CameraState
    ) = state.lutCatalog
        .filter { it.isBuiltIn || it.localPath != null }
        .let { available ->
            val q = query.lowercase(Locale.US)
            available.firstOrNull { it.id.equals(q, ignoreCase = true) || it.name.equals(q, ignoreCase = true) }
                ?: available.firstOrNull {
                    it.name.lowercase(Locale.US).contains(q) || q.contains(it.name.lowercase(Locale.US)) ||
                        it.id.lowercase(Locale.US).contains(q)
                }
                ?: available.firstOrNull { item ->
                    val tokens = q.split(Regex("[^a-z0-9]+")).filter { it.length >= 3 }
                    tokens.any { t ->
                        item.name.lowercase(Locale.US).contains(t) ||
                            item.description.lowercase(Locale.US).contains(t)
                    }
                }
        }

    private fun buildRequestPayload(
        promptText: String,
        imageBase64: String,
        currentState: CameraState
    ): JsonObject {
        val availableLuts = currentState.lutCatalog
            .filter { it.isBuiltIn || it.localPath != null }
            .joinToString(", ") { "${it.name} (id=${it.id})" }

        val availablePresets = currentState.savedPresets
            .joinToString(", ") { it.name.replace(Regex("^\\d{2}\\.\\s*"), "") }

        val currentStackSummary = if (currentState.presetStack.isEmpty()) {
            "EMPTY (RAW)"
        } else {
            currentState.presetStack.mapIndexed { idx, l ->
                val mods = l.enabledModules.joinToString("+") { it.shortLabel }
                "[$idx] ${l.presetName} (${if (l.enabled) "ON" else "OFF"}, ${l.blendMode.name}, ${(l.opacity * 100).toInt()}%, mods=$mods)"
            }.joinToString(" | ")
        }

        val systemText = """
You are PIXI ZERO's Principal Cinema Colorist & Multi-Preset Layer Compositor AI.
You control a real-time single-pass OpenGL ES 3.0 cinema camera via function calls ONLY.

Available Presets for stacking: [$availablePresets].
Available local 3D LUTs: [$availableLuts].
Active Preset Layer Stack: $currentStackSummary.
Current optics: EV=${currentState.optics.exposureEv}, ISO=${if (currentState.optics.autoIso) "AUTO" else currentState.optics.iso}, WB=${if (currentState.optics.autoWhiteBalance) "AUTO" else "${currentState.optics.whiteBalanceKelvin}K"}, Desqueeze=${currentState.anamorphicDesqueeze.label}.

Multi-Preset Mixing Rules:
- When the user asks to mix, blend, or combine multiple film stocks or presets (e.g. "Mix Kodak Portra skin tones with Cinestill halation at 40% screen blend and disable the grain"):
  1. Call reset_all_cc() first if building a brand new recipe from scratch.
  2. Call stack_preset_layer(preset_name, blend_mode, opacity, enabled_modules) for each preset layer (max 5 layers).
     - blend_mode: NORMAL | MULTIPLY | SCREEN | OVERLAY | SOFT_LIGHT | COLOR | LUMINOSITY
     - enabled_modules subset of ["TONE", "CURVE", "COLOR", "OPTICS", "LUT"] so layers never clash (e.g., disable COLOR & TONE on a halation overlay layer, keeping only ["OPTICS"]).
  3. Call update_stacked_preset_layer(layer_index, ...) to fine-tune inner parameters like property_overrides={"film_grain": 0.0, "halation": 0.65} or toggle individual modules.
  4. Call bake_preset_stack(new_preset_name, category) ONLY when the user asks to save/bake the mixed stack.
- For non-stack direct CC grading, use set_tone_layer, set_color_split_layer, set_cinema_optics_layer, apply_lut_preset, and set_camera_optics.
- Always invoke all needed tools together in a single turn and return a concise 1-sentence summary of the exact layer recipe applied.
        """.trimIndent()

        return buildJsonObject {
            putJsonObject("systemInstruction") {
                putJsonArray("parts") {
                    add(buildJsonObject { put("text", systemText) })
                }
            }
            putJsonArray("contents") {
                add(buildJsonObject {
                    put("role", "user")
                    putJsonArray("parts") {
                        add(buildJsonObject {
                            putJsonObject("inlineData") {
                                put("mimeType", "image/jpeg")
                                put("data", imageBase64)
                            }
                        })
                        add(buildJsonObject { put("text", promptText) })
                    }
                })
            }
            putJsonArray("tools") {
                add(buildJsonObject {
                    put("functionDeclarations", buildFunctionDeclarations())
                })
            }
            putJsonObject("toolConfig") {
                putJsonObject("functionCallingConfig") {
                    put("mode", "AUTO")
                }
            }
            putJsonObject("generationConfig") {
                put("temperature", 0.35)
            }
        }
    }

    private fun buildFunctionDeclarations(): JsonArray = buildJsonArray {
        // 1. set_camera_optics
        add(buildJsonObject {
            put("name", "set_camera_optics")
            put("description", "Adjusts hardware Camera2 optics: exposure compensation EV, ISO, shutter speed in nanoseconds, white balance Kelvin, and focus mode.")
            putJsonObject("parameters") {
                put("type", "OBJECT")
                putJsonObject("properties") {
                    putJsonObject("ev") {
                        put("type", "NUMBER")
                        put("description", "Exposure bias in EV stops from -3.0 to +3.0")
                    }
                    putJsonObject("iso") {
                        put("type", "INTEGER")
                        put("description", "Sensor ISO 50..6400, or 0 for Auto ISO")
                    }
                    putJsonObject("shutter_ns") {
                        put("type", "INTEGER")
                        put("description", "Manual shutter speed in nanoseconds (e.g. 20000000 for 1/50s), or 0 for Auto")
                    }
                    putJsonObject("kelvin") {
                        put("type", "INTEGER")
                        put("description", "White balance color temperature 2500..8500 Kelvin, or 0 for Auto WB")
                    }
                    putJsonObject("focus_mode") {
                        put("type", "STRING")
                        put("description", "Focus mode: auto, infinity, macro, or manual")
                    }
                }
            }
        })

        // 2. set_tone_layer
        add(buildJsonObject {
            put("name", "set_tone_layer")
            put("description", "Configures the GPU Tone & Exposure CC layer.")
            putJsonObject("parameters") {
                put("type", "OBJECT")
                putJsonObject("properties") {
                    putJsonObject("enabled") { put("type", "BOOLEAN") }
                    putJsonObject("opacity") { put("type", "NUMBER"); put("description", "Layer mix 0.0..1.0") }
                    putJsonObject("exposure") { put("type", "NUMBER"); put("description", "Software EV -2.0..2.0") }
                    putJsonObject("contrast") { put("type", "NUMBER"); put("description", "Contrast -1.0..1.0") }
                    putJsonObject("highlights") { put("type", "NUMBER"); put("description", "Highlight recovery/boost -1.0..1.0") }
                    putJsonObject("shadows") { put("type", "NUMBER"); put("description", "Shadow lift/crush -1.0..1.0") }
                }
            }
        })

        // 3. set_color_split_layer
        add(buildJsonObject {
            put("name", "set_color_split_layer")
            put("description", "Configures Color Saturation, Vibrance, Temp/Tint, and Shadow/Highlight Split Toning.")
            putJsonObject("parameters") {
                put("type", "OBJECT")
                putJsonObject("properties") {
                    putJsonObject("enabled") { put("type", "BOOLEAN") }
                    putJsonObject("opacity") { put("type", "NUMBER") }
                    putJsonObject("saturation") { put("type", "NUMBER"); put("description", "-1.0 (B&W) to +1.0") }
                    putJsonObject("vibrance") { put("type", "NUMBER"); put("description", "-1.0 to +1.0") }
                    putJsonObject("temp") { put("type", "NUMBER"); put("description", "-1.0 (cool) to +1.0 (warm)") }
                    putJsonObject("tint") { put("type", "NUMBER"); put("description", "-1.0 (green) to +1.0 (magenta)") }
                    putJsonObject("shadow_hue") { put("type", "NUMBER"); put("description", "0.0..1.0 hue wheel (0.55=teal/cyan, 0.62=blue)") }
                    putJsonObject("shadow_sat") { put("type", "NUMBER"); put("description", "0.0..1.0 shadow tint strength") }
                    putJsonObject("highlight_hue") { put("type", "NUMBER"); put("description", "0.0..1.0 hue wheel (0.09=warm amber/skin, 0.14=gold)") }
                    putJsonObject("highlight_sat") { put("type", "NUMBER"); put("description", "0.0..1.0 highlight tint strength") }
                }
            }
        })

        // 4. set_cinema_optics_layer
        add(buildJsonObject {
            put("name", "set_cinema_optics_layer")
            put("description", "Configures filmic halation bloom, lens vignette strength, and 35mm organic grain.")
            putJsonObject("parameters") {
                put("type", "OBJECT")
                putJsonObject("properties") {
                    putJsonObject("enabled") { put("type", "BOOLEAN") }
                    putJsonObject("opacity") { put("type", "NUMBER") }
                    putJsonObject("halation") { put("type", "NUMBER"); put("description", "0.0..1.0 red-orange highlight halation") }
                    putJsonObject("vignette") { put("type", "NUMBER"); put("description", "0.0..1.0 radial vignette strength") }
                    putJsonObject("grain") { put("type", "NUMBER"); put("description", "0.0..1.0 35mm film grain amount") }
                }
            }
        })

        // 5. apply_lut_preset
        add(buildJsonObject {
            put("name", "apply_lut_preset")
            put("description", "Applies a local/built-in 3D LUT preset to GL_TEXTURE_3D or clears it with 'none'.")
            putJsonObject("parameters") {
                put("type", "OBJECT")
                putJsonObject("properties") {
                    putJsonObject("lut_name") { put("type", "STRING"); put("description", "Name or ID of available LUT preset, or 'none'") }
                    putJsonObject("intensity") { put("type", "NUMBER"); put("description", "LUT blend strength 0.0..1.0") }
                }
                putJsonArray("required") { add(JsonPrimitive("lut_name")) }
            }
        })

        // 6. set_anamorphic_desqueeze
        add(buildJsonObject {
            put("name", "set_anamorphic_desqueeze")
            put("description", "Sets single-pass GPU anamorphic widescreen de-squeeze factor.")
            putJsonObject("parameters") {
                put("type", "OBJECT")
                putJsonObject("properties") {
                    putJsonObject("factor") { put("type", "NUMBER"); put("description", "1.0, 1.33, 1.55, or 2.0") }
                }
                putJsonArray("required") { add(JsonPrimitive("factor")) }
            }
        })

        // 7. reset_all_cc
        add(buildJsonObject {
            put("name", "reset_all_cc")
            put("description", "Resets all Color Correction layers, multi-preset layer stack, tone curves, solo state, and active LUTs to clean raw sensor defaults.")
            putJsonObject("parameters") {
                put("type", "OBJECT")
                putJsonObject("properties") {}
            }
        })

        // 8. stack_preset_layer
        add(buildJsonObject {
            put("name", "stack_preset_layer")
            put("description", "Stacks a preset onto the live Multi-Preset Layer Compositor (up to 5 layers) with blend mode, opacity, and selective inner modules.")
            putJsonObject("parameters") {
                put("type", "OBJECT")
                putJsonObject("properties") {
                    putJsonObject("preset_name") {
                        put("type", "STRING")
                        put("description", "Name of an available curated or user preset (e.g. 'Kodak Portra 400', 'CineStill 800T', 'Ilford HP5 Noir')")
                    }
                    putJsonObject("blend_mode") {
                        put("type", "STRING")
                        put("description", "Blend mode: NORMAL, MULTIPLY, SCREEN, OVERLAY, SOFT_LIGHT, COLOR, or LUMINOSITY")
                    }
                    putJsonObject("opacity") {
                        put("type", "NUMBER")
                        put("description", "Master layer opacity from 0.0 to 1.0")
                    }
                    putJsonObject("enabled_modules") {
                        put("type", "ARRAY")
                        put("description", "Subset of inner modules to enable on this layer: TONE, CURVE, COLOR, OPTICS, LUT")
                        putJsonObject("items") { put("type", "STRING") }
                    }
                }
                putJsonArray("required") { add(JsonPrimitive("preset_name")) }
            }
        })

        // 9. update_stacked_preset_layer
        add(buildJsonObject {
            put("name", "update_stacked_preset_layer")
            put("description", "Modifies an already stacked preset layer's enabled state, opacity, blend mode, inner module toggles, or parameter overrides.")
            putJsonObject("parameters") {
                put("type", "OBJECT")
                putJsonObject("properties") {
                    putJsonObject("layer_index") {
                        put("type", "INTEGER")
                        put("description", "0-based index of the stacked preset layer (0 = bottom/base layer)")
                    }
                    putJsonObject("enabled") { put("type", "BOOLEAN") }
                    putJsonObject("opacity") { put("type", "NUMBER"); put("description", "0.0..1.0") }
                    putJsonObject("blend_mode") { put("type", "STRING"); put("description", "NORMAL, MULTIPLY, SCREEN, OVERLAY, SOFT_LIGHT, COLOR, or LUMINOSITY") }
                    putJsonObject("module_toggles") {
                        put("type", "OBJECT")
                        put("description", "Map of inner module names (TONE, CURVE, COLOR, OPTICS, LUT) to booleans")
                    }
                    putJsonObject("property_overrides") {
                        put("type", "OBJECT")
                        put("description", "Map of inner parameter overrides such as exposure, contrast, highlights, shadows, fade, saturation, vibrance, temp, tint, halation, vignette, grain, lut_intensity")
                    }
                }
                putJsonArray("required") { add(JsonPrimitive("layer_index")) }
            }
        })

        // 10. reorder_or_remove_preset_layer
        add(buildJsonObject {
            put("name", "reorder_or_remove_preset_layer")
            put("description", "Moves a stacked preset layer UP or DOWN in the blend stack, or REMOVEs it completely.")
            putJsonObject("parameters") {
                put("type", "OBJECT")
                putJsonObject("properties") {
                    putJsonObject("layer_index") {
                        put("type", "INTEGER")
                        put("description", "0-based index of the stacked preset layer")
                    }
                    putJsonObject("action") {
                        put("type", "STRING")
                        put("description", "UP, DOWN, or REMOVE")
                    }
                }
                putJsonArray("required") {
                    add(JsonPrimitive("layer_index"))
                    add(JsonPrimitive("action"))
                }
            }
        })

        // 11. bake_preset_stack
        add(buildJsonObject {
            put("name", "bake_preset_stack")
            put("description", "Flattens the active multi-preset mix into a single unified custom preset saved to MY PRESETS (.pixi.json).")
            putJsonObject("parameters") {
                put("type", "OBJECT")
                putJsonObject("properties") {
                    putJsonObject("new_preset_name") {
                        put("type", "STRING")
                        put("description", "Name for the newly baked unified preset")
                    }
                    putJsonObject("category") {
                        put("type", "STRING")
                        put("description", "Category tag: CUSTOM, CINEMA, PORTRAIT, STREET, LANDSCAPE, or NIGHT")
                    }
                }
                putJsonArray("required") { add(JsonPrimitive("new_preset_name")) }
            }
        })
    }

    private fun bitmapToJpegBase64(bitmap: Bitmap, maxDim: Int, quality: Int): String {
        val w = bitmap.width.coerceAtLeast(1)
        val h = bitmap.height.coerceAtLeast(1)
        val scale = minOf(1f, maxDim.toFloat() / maxOf(w, h))
        val target = if (scale < 0.99f) {
            Bitmap.createScaledBitmap(
                bitmap,
                (w * scale).toInt().coerceAtLeast(32),
                (h * scale).toInt().coerceAtLeast(32),
                true
            )
        } else {
            bitmap
        }
        val out = ByteArrayOutputStream()
        target.compress(Bitmap.CompressFormat.JPEG, quality, out)
        if (target !== bitmap) target.recycle()
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun extractApiErrorMessage(body: String): String {
        return runCatching {
            val obj = json.parseToJsonElement(body).jsonObject
            obj["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
        }.getOrNull() ?: body.take(180).ifBlank { "Request failed" }
    }

    private fun JsonObject.optFloat(key: String): Float? = this[key]?.jsonPrimitive?.doubleOrNull?.toFloat()
    private fun JsonObject.optInt(key: String): Int? = this[key]?.jsonPrimitive?.intOrNull
        ?: this[key]?.jsonPrimitive?.doubleOrNull?.toInt()
    private fun JsonObject.optLong(key: String): Long? = this[key]?.jsonPrimitive?.longOrNull
        ?: this[key]?.jsonPrimitive?.doubleOrNull?.toLong()
    private fun JsonObject.optBool(key: String): Boolean? = this[key]?.jsonPrimitive?.booleanOrNull
    private fun JsonObject.optString(key: String): String? = this[key]?.jsonPrimitive?.contentOrNull

    private fun nowClock(): String = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
}
