package com.example.pixizero.gl

import java.io.BufferedReader
import java.io.File
import java.io.FileReader
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Decoded 3D LUT ready for direct upload into OpenGL ES 3.0 `GL_TEXTURE_3D` (`GL_RGBA8`).
 * Using RGBA8 guarantees hardware trilinear filtering (`GL_LINEAR`) across all ES 3.0 mobile GPUs.
 */
data class Lut3DData(
    val id: String,
    val title: String,
    val size: Int,
    val rgbaBuffer: ByteBuffer
)

/**
 * Adobe `.cube` 3D LUT parser & procedural built-in cinema LUT synthesizer.
 * Modeled after PhotonCamera's streaming `.cube` loader with strict bounds checking and domain scaling.
 */
object CubeLutParser {

    const val BUILTIN_MONO_400 = "builtin_pixi_mono_400"
    const val BUILTIN_KODAK_2383 = "builtin_kodak_2383"
    const val BUILTIN_TOKYO_800T = "builtin_tokyo_800t"
    const val BUILTIN_BLEACH_BYPASS = "builtin_bleach_bypass"
    const val BUILTIN_DESERT_AMBER = "builtin_desert_amber"

    fun parseFile(file: File, id: String = file.nameWithoutExtension): Result<Lut3DData> {
        if (!file.exists() || !file.canRead()) {
            return Result.failure(IllegalArgumentException("LUT file does not exist: ${file.absolutePath}"))
        }
        return runCatching {
            BufferedReader(FileReader(file)).use { reader ->
                parseReader(reader, id, file.nameWithoutExtension)
            }
        }
    }

    fun parseStream(inputStream: InputStream, id: String, fallbackTitle: String): Result<Lut3DData> {
        return runCatching {
            BufferedReader(InputStreamReader(inputStream)).use { reader ->
                parseReader(reader, id, fallbackTitle)
            }
        }
    }

    private fun parseReader(reader: BufferedReader, id: String, fallbackTitle: String): Lut3DData {
        var title = fallbackTitle
        var size = -1
        var domainMin = floatArrayOf(0f, 0f, 0f)
        var domainMax = floatArrayOf(1f, 1f, 1f)
        val values = ArrayList<Float>(33 * 33 * 33 * 3)

        reader.forEachLine { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) return@forEachLine

            when {
                trimmed.startsWith("TITLE", ignoreCase = true) -> {
                    title = trimmed.substringAfter(" ").trim().trim('"')
                }
                trimmed.startsWith("LUT_3D_SIZE", ignoreCase = true) -> {
                    size = trimmed.split(Regex("\\s+")).getOrNull(1)?.toIntOrNull() ?: -1
                }
                trimmed.startsWith("DOMAIN_MIN", ignoreCase = true) -> {
                    val parts = trimmed.split(Regex("\\s+"))
                    if (parts.size >= 4) {
                        domainMin = floatArrayOf(
                            parts[1].toFloatOrNull() ?: 0f,
                            parts[2].toFloatOrNull() ?: 0f,
                            parts[3].toFloatOrNull() ?: 0f
                        )
                    }
                }
                trimmed.startsWith("DOMAIN_MAX", ignoreCase = true) -> {
                    val parts = trimmed.split(Regex("\\s+"))
                    if (parts.size >= 4) {
                        domainMax = floatArrayOf(
                            parts[1].toFloatOrNull() ?: 1f,
                            parts[2].toFloatOrNull() ?: 1f,
                            parts[3].toFloatOrNull() ?: 1f
                        )
                    }
                }
                trimmed.startsWith("LUT_1D_SIZE", ignoreCase = true) -> {
                    throw IllegalArgumentException("1D .cube LUTs are not supported; 3D LUT required.")
                }
                else -> {
                    val parts = trimmed.split(Regex("\\s+"))
                    if (parts.size >= 3) {
                        val r = parts[0].toFloatOrNull()
                        val g = parts[1].toFloatOrNull()
                        val b = parts[2].toFloatOrNull()
                        if (r != null && g != null && b != null) {
                            values.add(r)
                            values.add(g)
                            values.add(b)
                        }
                    }
                }
            }
        }

        if (size !in 2..65) {
            throw IllegalArgumentException("Invalid or missing LUT_3D_SIZE ($size) in .cube file.")
        }

        val expectedTriplets = size * size * size
        if (values.size < expectedTriplets * 3) {
            throw IllegalArgumentException(
                "Incomplete .cube LUT data: expected $expectedTriplets RGB entries, found ${values.size / 3}"
            )
        }

        val rangeR = (domainMax[0] - domainMin[0]).takeIf { it > 0.0001f } ?: 1f
        val rangeG = (domainMax[1] - domainMin[1]).takeIf { it > 0.0001f } ?: 1f
        val rangeB = (domainMax[2] - domainMin[2]).takeIf { it > 0.0001f } ?: 1f

        // .cube ordering has R changing fastest, then G, then B — matches OpenGL GL_TEXTURE_3D (X=R, Y=G, Z=B)
        val buffer = ByteBuffer.allocateDirect(expectedTriplets * 4).order(ByteOrder.nativeOrder())
        for (i in 0 until expectedTriplets) {
            val base = i * 3
            val nr = ((values[base] - domainMin[0]) / rangeR).coerceIn(0f, 1f)
            val ng = ((values[base + 1] - domainMin[1]) / rangeG).coerceIn(0f, 1f)
            val nb = ((values[base + 2] - domainMin[2]) / rangeB).coerceIn(0f, 1f)
            buffer.put((nr * 255f + 0.5f).toInt().toByte())
            buffer.put((ng * 255f + 0.5f).toInt().toByte())
            buffer.put((nb * 255f + 0.5f).toInt().toByte())
            buffer.put(255.toByte())
        }
        buffer.position(0)
        return Lut3DData(id = id, title = title, size = size, rgbaBuffer = buffer)
    }

    /**
     * Generates one of 5 built-in 17x17x17 procedural 3D cinema LUTs so PIXI ZERO works
     * immediately offline on first launch with zero downloads required.
     */
    fun generateBuiltInLut(id: String): Lut3DData {
        val size = 17
        val total = size * size * size
        val buffer = ByteBuffer.allocateDirect(total * 4).order(ByteOrder.nativeOrder())
        val denom = (size - 1).toFloat()

        val title = when (id) {
            BUILTIN_MONO_400 -> "PIXI MONO 400"
            BUILTIN_KODAK_2383 -> "KODAK 2383 PRINT"
            BUILTIN_TOKYO_800T -> "TOKYO NEON 800T"
            BUILTIN_BLEACH_BYPASS -> "NOIR BLEACH BYPASS"
            BUILTIN_DESERT_AMBER -> "DESERT AMBER LOG"
            else -> "IDENTITY"
        }

        for (bIdx in 0 until size) {
            val bIn = bIdx / denom
            for (gIdx in 0 until size) {
                val gIn = gIdx / denom
                for (rIdx in 0 until size) {
                    val rIn = rIdx / denom
                    val (rOut, gOut, bOut) = transformBuiltInColor(id, rIn, gIn, bIn)
                    buffer.put((rOut.coerceIn(0f, 1f) * 255f + 0.5f).toInt().toByte())
                    buffer.put((gOut.coerceIn(0f, 1f) * 255f + 0.5f).toInt().toByte())
                    buffer.put((bOut.coerceIn(0f, 1f) * 255f + 0.5f).toInt().toByte())
                    buffer.put(255.toByte())
                }
            }
        }
        buffer.position(0)
        return Lut3DData(id = id, title = title, size = size, rgbaBuffer = buffer)
    }

    private fun transformBuiltInColor(id: String, r: Float, g: Float, b: Float): Triple<Float, Float, Float> {
        val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
        return when (id) {
            BUILTIN_MONO_400 -> {
                // Leica Monochrom / Tri-X red-weighted silver halide curve
                val bw = (0.34f * r + 0.56f * g + 0.10f * b).coerceIn(0f, 1f)
                val curved = sCurve(bw, 1.38f)
                // Subtle cool selenium shadow lift
                val outR = (curved * 0.99f + 0.005f).coerceIn(0f, 1f)
                val outG = curved
                val outB = (curved * 1.015f).coerceIn(0f, 1f)
                Triple(outR, outG, outB)
            }

            BUILTIN_KODAK_2383 -> {
                // Classic 2383 cinema print: deep teal shadows, warm creamy highlights, filmic contrast
                val rc = sCurve(r, 1.18f)
                val gc = sCurve(g, 1.15f)
                val bc = sCurve(b, 1.14f)
                val shadowW = (1f - luma).pow(1.8f)
                val highW = luma.pow(1.5f)
                val outR = rc - 0.045f * shadowW + 0.065f * highW
                val outG = gc + 0.015f * shadowW + 0.025f * highW
                val outB = bc + 0.055f * shadowW - 0.045f * highW
                Triple(outR, outG, outB)
            }

            BUILTIN_TOKYO_800T -> {
                // CineStill 800T tungsten night film: electric cyan shadows, warm neon reds
                val rc = sCurve(r, 1.12f)
                val gc = sCurve(g, 1.10f)
                val bc = sCurve(b, 1.16f)
                val shadowW = (1f - luma).pow(1.5f)
                val outR = rc * 1.04f - 0.05f * shadowW
                val outG = gc * 1.01f + 0.025f * shadowW
                val outB = bc * 1.08f + 0.07f * shadowW
                Triple(outR, outG, outB)
            }

            BUILTIN_BLEACH_BYPASS -> {
                // Silver-retention stark cinema bleach bypass
                val sat = 0.42f
                val dr = luma + (r - luma) * sat
                val dg = luma + (g - luma) * sat
                val db = luma + (b - luma) * sat
                val outR = sCurve(dr, 1.42f) * 0.98f
                val outG = sCurve(dg, 1.42f) * 0.99f
                val outB = sCurve(db, 1.45f) * 1.02f
                Triple(outR, outG, outB)
            }

            BUILTIN_DESERT_AMBER -> {
                // Warm editorial ochre + subtle matte black lift
                val matte = 0.035f
                val rc = matte + sCurve(r, 1.08f) * (1f - matte * 1.2f)
                val gc = matte + sCurve(g, 1.06f) * (1f - matte * 1.2f)
                val bc = matte + sCurve(b, 1.04f) * (1f - matte * 1.5f)
                val outR = rc * 1.07f + 0.02f * luma
                val outG = gc * 1.01f + 0.01f * luma
                val outB = bc * 0.89f
                Triple(outR, outG, outB)
            }

            else -> Triple(r, g, b)
        }
    }

    private fun sCurve(x: Float, strength: Float): Float {
        val c = x.coerceIn(0f, 1f)
        val centered = (c - 0.5f) * 2f
        val curved = if (centered >= 0f) {
            centered.pow(1f / strength)
        } else {
            -((-centered).pow(1f / strength))
        }
        return (curved * 0.5f + 0.5f).coerceIn(0f, 1f)
    }

    /**
     * Quick helper to export a procedural LUT to a valid Adobe `.cube` file if needed.
     */
    fun writeSampleCube(file: File, lutId: String) {
        val lut = generateBuiltInLut(lutId)
        val buf = lut.rgbaBuffer.duplicate()
        buf.position(0)
        file.bufferedWriter().use { writer ->
            writer.appendLine("# Generated by PIXI ZERO")
            writer.appendLine("TITLE \"${lut.title}\"")
            writer.appendLine("LUT_3D_SIZE ${lut.size}")
            writer.appendLine("DOMAIN_MIN 0.0 0.0 0.0")
            writer.appendLine("DOMAIN_MAX 1.0 1.0 1.0")
            val total = lut.size * lut.size * lut.size
            for (i in 0 until total) {
                val r = (buf.get().toInt() and 0xFF) / 255f
                val g = (buf.get().toInt() and 0xFF) / 255f
                val b = (buf.get().toInt() and 0xFF) / 255f
                buf.get() // alpha
                writer.appendLine(String.format("%.6f %.6f %.6f", r, g, b))
            }
        }
    }
}
