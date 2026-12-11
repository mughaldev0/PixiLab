package com.example.pixizero.ai

import android.graphics.Bitmap
import android.util.Base64
import com.example.pixizero.state.AiActionLogEntry
import com.example.pixizero.state.AnamorphicDesqueeze
import com.example.pixizero.state.CCParamKeys
import com.example.pixizero.state.CameraCommandBus
import com.example.pixizero.state.CameraState
import com.example.pixizero.state.DefaultCCLayers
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
        currentState: CameraState,
        commandBus: CameraCommandBus
    ): Result<ExecutionReport> = withContext(Dispatchers.IO) {
        val jpegBase64 = bitmapToJpegBase64(viewfinderBitmap, maxDim = 640, quality = 80)
        val promptText = buildString {
            appendLine("WORKFLOW: LIVE VIEWFINDER GRADE")
            appendLine("Photographer request: $userPrompt")
            appendLine("Analyze the attached live viewfinder frame's lighting, highlights, shadows, color cast, and mood.")
            appendLine("Invoke the appropriate PIXI ZERO function tools immediately to achieve the requested cinema look.")
        }
        executeMultimodalRequest(
            apiKey = apiKey,
            promptText = promptText,
            imageBase64 = jpegBase64,
            currentState = currentState,
            commandBus = commandBus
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
        currentState: CameraState,
        commandBus: CameraCommandBus
    ): Result<ExecutionReport> = withContext(Dispatchers.IO) {
        val jpegBase64 = bitmapToJpegBase64(referenceBitmap, maxDim = 768, quality = 82)
        val promptText = buildString {
            appendLine("WORKFLOW: REFERENCE STILL COLOR MATCH")
            appendLine("Analyze the attached reference photograph/cinema still in detail:")
            appendLine("1. Measure contrast, shadow lift/crush, and highlight roll-off.")
            appendLine("2. Measure shadow split-tone hue/saturation and highlight split-tone hue/saturation.")
            appendLine("3. Measure overall saturation, vibrance, color temperature, and green/magenta tint.")
            appendLine("4. Estimate optical halation glow, radial lens vignette, and 35mm film grain.")
            appendLine("5. Pick the closest available 3D LUT preset if appropriate, or leave LUT subtle.")
            if (optionalDirection.isNotBlank()) {
                appendLine("Additional photographer notes: $optionalDirection")
            }
            appendLine("First call reset_all_cc() if needed, then call the CC layer tools to replicate this exact grade live on the camera.")
        }
        executeMultimodalRequest(
            apiKey = apiKey,
            promptText = promptText,
            imageBase64 = jpegBase64,
            currentState = currentState,
            commandBus = commandBus
        )
    }

    private suspend fun executeMultimodalRequest(
        apiKey: String,
        promptText: String,
        imageBase64: String,
        currentState: CameraState,
        commandBus: CameraCommandBus
    ): Result<ExecutionReport> = runCatching {
        val requestBodyJson = buildRequestPayload(
            promptText = promptText,
            imageBase64 = imageBase64,
            currentState = currentState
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
                dispatchFunctionCall(fnName, fnArgs, currentState, commandBus)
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
        commandBus: CameraCommandBus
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
                        summary = "CC stack & active LUT reset"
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

        val systemText = """
You are PIXI ZERO's Principal Cinema Colorist & Optical Systems AI.
You control a real-time OpenGL ES 3.0 cinema camera via function calls ONLY.
Available local 3D LUT presets: [$availableLuts].
Current optics: EV=${currentState.optics.exposureEv}, ISO=${if (currentState.optics.autoIso) "AUTO" else currentState.optics.iso}, WB=${if (currentState.optics.autoWhiteBalance) "AUTO" else "${currentState.optics.whiteBalanceKelvin}K"}, Desqueeze=${currentState.anamorphicDesqueeze.label}.

Parameter calibration rules:
- set_tone_layer: exposure [-2.0..2.0], contrast [-1.0..1.0], highlights [-1.0..1.0], shadows [-1.0..1.0]
- set_color_split_layer: saturation/vibrance/temp/tint [-1.0..1.0]; shadow_hue & highlight_hue in [0.0..1.0] (0.0=red, 0.08=orange/amber, 0.14=gold, 0.52=cyan/teal, 0.62=deep blue, 0.80=magenta); shadow_sat & highlight_sat [0.0..1.0]
- set_cinema_optics_layer: halation [0.0..1.0], vignette [0.0..1.0] (0=none, 0.45=subtle film vignette, 0.8=heavy), grain [0.0..1.0]
- apply_lut_preset: pass an exact available LUT name or "none" to clear, plus intensity [0.0..1.0]
- Always call multiple relevant tools together in a single turn to build a complete, tasteful, filmic cinema grade, and include a concise 1-sentence colorist note.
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
            put("description", "Resets all 5 Color Correction layers, tone curves, solo state, and active LUT to clean neutral defaults.")
            putJsonObject("parameters") {
                put("type", "OBJECT")
                putJsonObject("properties") {}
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
