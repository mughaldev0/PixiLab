package com.example.pixizero.data

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Base64
import com.example.pixizero.state.CCLayer
import com.example.pixizero.state.CCLayerType
import com.example.pixizero.state.DefaultCCLayers
import com.example.pixizero.state.PixiPreset
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlin.math.roundToInt

/**
 * Offline QR Code Preset Share & Scan engine for PIXI ZERO.
 * Serializes the active 5-layer CC stack + 5-point RGB Tone Curve + LUT metadata into compact
 * GZIP + Base64 JSON (`PIXI0:<payload>`) and renders/decodes crisp monochrome QR codes via ZXing.
 */
object QrPresetManager {

    private const val QR_PREFIX = "PIXI0:"
    private const val MAX_DECOMPRESSED_BYTES = 64 * 1024 // Zip-bomb defense limit

    private val compactJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        explicitNulls = false
    }

    @Serializable
    private data class CompactLayerDto(
        @SerialName("t") val typeCode: Int,
        @SerialName("e") val enabled: Boolean = true,
        @SerialName("o") val opacity: Float = 1.0f,
        @SerialName("p") val params: Map<String, Float> = emptyMap()
    )

    @Serializable
    private data class QrPresetPayload(
        @SerialName("v") val version: Int = 1,
        @SerialName("n") val name: String = "PIXI QR Look",
        @SerialName("l") val layers: List<CompactLayerDto>,
        @SerialName("lid") val activeLutId: String? = null,
        @SerialName("ln") val activeLutName: String? = null
    )

    /**
     * Compresses the active CC stack + RGB Tone Curve into a compact `PIXI0:` QR payload string.
     */
    fun encodePresetPayload(
        name: String,
        layers: List<CCLayer>,
        activeLutId: String?,
        activeLutName: String?
    ): String {
        val compactLayers = layers.map { layer ->
            val roundedParams = layer.params.mapValues { (_, v) ->
                (v * 1000f).roundToInt() / 1000f
            }
            CompactLayerDto(
                typeCode = layer.type.shaderCode,
                enabled = layer.enabled,
                opacity = (layer.opacity * 100f).roundToInt() / 100f,
                params = roundedParams
            )
        }

        val dto = QrPresetPayload(
            version = 1,
            name = name.trim().ifBlank { "PIXI QR Look" }.take(32),
            layers = compactLayers,
            activeLutId = activeLutId,
            activeLutName = activeLutName
        )

        val jsonBytes = compactJson.encodeToString(QrPresetPayload.serializer(), dto).toByteArray(Charsets.UTF_8)
        val gzipOut = ByteArrayOutputStream()
        GZIPOutputStream(gzipOut).use { gz ->
            gz.write(jsonBytes)
        }
        val b64 = Base64.encodeToString(gzipOut.toByteArray(), Base64.NO_WRAP or Base64.URL_SAFE)
        return "$QR_PREFIX$b64"
    }

    /**
     * Renders a crisp monochrome QR Bitmap (`#050505` modules on `#FFFFFF` quiet zone).
     */
    fun generateQrBitmap(payload: String, sizePx: Int = 640): Result<Bitmap> = runCatching {
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 2
        )
        val bitMatrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val width = bitMatrix.width
        val height = bitMatrix.height
        val pixels = IntArray(width * height)
        val darkColor = Color.rgb(5, 5, 5)
        val lightColor = Color.WHITE

        for (y in 0 until height) {
            val rowOffset = y * width
            for (x in 0 until width) {
                pixels[rowOffset + x] = if (bitMatrix[x, y]) darkColor else lightColor
            }
        }
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }

    /**
     * Scans a [Bitmap] (from the live GPU camera snapshot or a gallery photo) for a PIXI ZERO QR code.
     * Returns null if no QR code is present in the frame.
     */
    fun scanQrFromBitmap(bitmap: Bitmap): String? {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return null

        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        val source = RGBLuminanceSource(width, height, pixels)
        val hints = mapOf(
            DecodeHintType.TRY_HARDER to true,
            DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE)
        )
        val reader = QRCodeReader()

        // Try standard polarity first, then inverted (handles bright QR on dark screen cleanly)
        val candidates = listOf(
            BinaryBitmap(HybridBinarizer(source)),
            BinaryBitmap(HybridBinarizer(source.invert()))
        )
        for (binary in candidates) {
            try {
                val text = reader.decode(binary, hints)?.text
                if (!text.isNullOrBlank()) return text
            } catch (_: Exception) {
                // Not found in this frame or polarity
            } finally {
                reader.reset()
            }
        }
        return null
    }

    /**
     * Decompresses and validates a `PIXI0:` QR string into a [PixiPreset].
     */
    fun decodePresetPayload(rawText: String): Result<PixiPreset> = runCatching {
        val trimmed = rawText.trim()
        require(trimmed.startsWith(QR_PREFIX)) { "QR code is not a PIXI ZERO preset" }

        val b64 = trimmed.removePrefix(QR_PREFIX)
        val compressed = Base64.decode(b64, Base64.URL_SAFE or Base64.NO_WRAP)
        val decompressed = gunzipBounded(compressed, MAX_DECOMPRESSED_BYTES)
        val jsonText = decompressed.toString(Charsets.UTF_8)
        val dto = compactJson.decodeFromString(QrPresetPayload.serializer(), jsonText)

        val defaultsByType = DefaultCCLayers.createDefaults().associateBy { it.type }
        val reconstructedLayers = dto.layers.mapNotNull { item ->
            val type = CCLayerType.entries.firstOrNull { it.shaderCode == item.typeCode } ?: return@mapNotNull null
            val template = defaultsByType[type] ?: return@mapNotNull null
            val mergedParams = template.params.toMutableMap()
            item.params.forEach { (k, v) ->
                if (v.isFinite()) {
                    mergedParams[k] = v.coerceIn(-4f, 4f)
                }
            }
            template.copy(
                enabled = item.enabled,
                opacity = item.opacity.coerceIn(0f, 1f),
                params = mergedParams
            )
        }

        require(reconstructedLayers.isNotEmpty()) { "QR preset contains no valid CC layers" }

        PixiPreset(
            id = "qr_${UUID.randomUUID().toString().take(8)}",
            name = dto.name.ifBlank { "QR Grade" },
            createdAtEpochMs = System.currentTimeMillis(),
            layers = reconstructedLayers,
            activeLutId = dto.activeLutId,
            activeLutName = dto.activeLutName,
            activeLutPath = null
        )
    }

    private fun gunzipBounded(compressed: ByteArray, maxBytes: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(2048)
        var totalRead = 0
        GZIPInputStream(ByteArrayInputStream(compressed)).use { gz ->
            while (true) {
                val read = gz.read(buffer)
                if (read <= 0) break
                totalRead += read
                if (totalRead > maxBytes) {
                    throw IllegalArgumentException("QR payload exceeds maximum permitted size")
                }
                output.write(buffer, 0, read)
            }
        }
        return output.toByteArray()
    }
}
