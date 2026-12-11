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
    const val BUILTIN_FUJI_ETERNA = "builtin_fuji_eterna_250d"
    const val BUILTIN_ARRI_709 = "builtin_arri_logc_709"
    const val BUILTIN_PORTRA_WARM = "builtin_portra_warm_160"
    const val BUILTIN_NORDIC_FJORD = "builtin_nordic_fjord"
    const val BUILTIN_SEPIA_PLATINUM = "builtin_sepia_platinum"
    const val BUILTIN_VAPORWAVE = "builtin_vaporwave_synth"
    const val BUILTIN_VELVIA_50 = "builtin_velvia_50_vivid"
    const val BUILTIN_KODAK_GOLD_200 = "builtin_kodak_gold_200"
    const val BUILTIN_EKTAR_100 = "builtin_kodak_ektar_100"
    const val BUILTIN_SUPERIA_400 = "builtin_fuji_superia_400"
    const val BUILTIN_CINESTILL_50D = "builtin_cinestill_50d"
    const val BUILTIN_LOMO_800 = "builtin_lomo_800"
    const val BUILTIN_OPPENHEIMER_IMAX = "builtin_oppenheimer_imax"
    const val BUILTIN_FINCHER_STEEL = "builtin_fincher_steel"
    const val BUILTIN_JOKER_EMERALD = "builtin_joker_emerald"
    const val BUILTIN_TRIX_400 = "builtin_trix_400"
    const val BUILTIN_INFRARED_BW = "builtin_infrared_bw"
    const val BUILTIN_WES_PASTEL = "builtin_wes_pastel"
    const val BUILTIN_COBALT_NIGHT = "builtin_cobalt_night"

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
            BUILTIN_MONO_400 -> "Ilford Mono 400"
            BUILTIN_KODAK_2383 -> "Kodak 2383 Print"
            BUILTIN_TOKYO_800T -> "Cinestill 800T"
            BUILTIN_BLEACH_BYPASS -> "Bleach Bypass"
            BUILTIN_DESERT_AMBER -> "Dune Desert Amber"
            BUILTIN_FUJI_ETERNA -> "Fuji Eterna 250D"
            BUILTIN_ARRI_709 -> "ARRI LogC to 709"
            BUILTIN_PORTRA_WARM -> "Kodak Portra Warm"
            BUILTIN_NORDIC_FJORD -> "Nordic Fjord Teal"
            BUILTIN_SEPIA_PLATINUM -> "Platinum Sepia"
            BUILTIN_VAPORWAVE -> "Vaporwave Neon"
            BUILTIN_VELVIA_50 -> "Fuji Velvia 50"
            BUILTIN_KODAK_GOLD_200 -> "Kodak Gold 200"
            BUILTIN_EKTAR_100 -> "Kodak Ektar 100"
            BUILTIN_SUPERIA_400 -> "Fuji Superia 400"
            BUILTIN_CINESTILL_50D -> "Cinestill 50D"
            BUILTIN_LOMO_800 -> "Lomography 800"
            BUILTIN_OPPENHEIMER_IMAX -> "Oppenheimer IMAX"
            BUILTIN_FINCHER_STEEL -> "Fincher Cold Steel"
            BUILTIN_JOKER_EMERALD -> "Emerald Shadow"
            BUILTIN_TRIX_400 -> "Tri-X 400 Classic"
            BUILTIN_INFRARED_BW -> "Infrared Foliage"
            BUILTIN_WES_PASTEL -> "Wes Pastel Warm"
            BUILTIN_COBALT_NIGHT -> "Deep Cobalt Night"
            else -> "Identity"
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

            BUILTIN_FUJI_ETERNA -> {
                // Fuji Eterna 250D: gentle cinema pastel roll-off, rich foliage teal-greens, smooth skin
                val sat = 0.86f
                val dr = luma + (r - luma) * sat
                val dg = luma + (g - luma) * sat
                val db = luma + (b - luma) * sat
                val lift = 0.03f
                val rc = lift + sCurve(dr, 1.06f) * 0.94f
                val gc = lift + sCurve(dg, 1.08f) * 0.96f
                val bc = lift + sCurve(db, 1.05f) * 0.95f
                val shadowW = (1f - luma).pow(1.6f)
                Triple(rc * 1.01f - 0.018f * shadowW, gc * 1.025f + 0.014f * shadowW, bc * 0.985f + 0.012f * shadowW)
            }

            BUILTIN_ARRI_709 -> {
                // Commercial Rec.709 broadcast grade: crisp micro-contrast, clean neutral whites, true skin
                val rc = sCurve(r, 1.24f)
                val gc = sCurve(g, 1.24f)
                val bc = sCurve(b, 1.22f)
                val sat = 1.08f
                val nl = 0.2126f * rc + 0.7152f * gc + 0.0722f * bc
                Triple(
                    nl + (rc - nl) * sat,
                    nl + (gc - nl) * sat,
                    nl + (bc - nl) * (sat * 0.97f)
                )
            }

            BUILTIN_PORTRA_WARM -> {
                // Creamy portrait daylight film: flattering warm peach skin, open shadows, soft highlights
                val lift = 0.028f
                val rc = lift + sCurve(r, 1.04f) * 0.96f
                val gc = lift + sCurve(g, 1.03f) * 0.95f
                val bc = lift + sCurve(b, 1.01f) * 0.91f
                val highW = luma.pow(1.3f)
                Triple(rc * 1.045f + 0.025f * highW, gc * 1.01f + 0.012f * highW, bc * 0.94f - 0.02f * highW)
            }

            BUILTIN_NORDIC_FJORD -> {
                // Glacial cool editorial: slate blue shadows, desaturated earthy greens, crisp highlights
                val sat = 0.78f
                val dr = luma + (r - luma) * sat
                val dg = luma + (g - luma) * sat
                val db = luma + (b - luma) * (sat * 1.15f)
                val shadowW = (1f - luma).pow(1.5f)
                Triple(
                    sCurve(dr, 1.14f) * 0.94f - 0.02f * shadowW,
                    sCurve(dg, 1.14f) * 0.99f + 0.01f * shadowW,
                    sCurve(db, 1.16f) * 1.06f + 0.045f * shadowW
                )
            }

            BUILTIN_SEPIA_PLATINUM -> {
                // Archival darkroom platinum-palladium warm sepia monochrome
                val bw = (0.30f * r + 0.59f * g + 0.11f * b).coerceIn(0f, 1f)
                val c = 0.02f + sCurve(bw, 1.22f) * 0.96f
                val midW = 1f - kotlin.math.abs(c - 0.5f) * 1.6f
                Triple(
                    (c * 1.08f + 0.03f * midW).coerceIn(0f, 1f),
                    (c * 0.99f + 0.01f * midW).coerceIn(0f, 1f),
                    (c * 0.84f - 0.015f * midW).coerceIn(0f, 1f)
                )
            }

            BUILTIN_VAPORWAVE -> {
                // Synthwave nocturnal violet shadows + electric magenta/cyan highlight separation
                val rc = sCurve(r, 1.18f)
                val gc = sCurve(g, 1.12f)
                val bc = sCurve(b, 1.20f)
                val shadowW = (1f - luma).pow(1.5f)
                val highW = luma.pow(1.4f)
                Triple(
                    rc * 1.06f + 0.055f * shadowW + 0.06f * highW,
                    gc * 0.92f - 0.025f * shadowW + 0.03f * highW,
                    bc * 1.12f + 0.09f * shadowW + 0.02f * highW
                )
            }

            BUILTIN_VELVIA_50 -> {
                // Fuji Velvia 50 slide film: lush saturated landscapes, deep emerald greens, rich cobalt sky
                val rc = sCurve(r, 1.28f)
                val gc = sCurve(g, 1.26f)
                val bc = sCurve(b, 1.28f)
                val nl = 0.2126f * rc + 0.7152f * gc + 0.0722f * bc
                val sat = 1.32f
                Triple(
                    nl + (rc - nl) * sat,
                    nl + (gc - nl) * (sat * 1.04f),
                    nl + (bc - nl) * (sat * 1.06f)
                )
            }

            BUILTIN_KODAK_GOLD_200 -> {
                // Sunlit golden consumer negative: warm yellow-amber mids, punchy reds, open shadows
                val lift = 0.022f
                val rc = lift + sCurve(r, 1.12f) * 0.97f
                val gc = lift + sCurve(g, 1.10f) * 0.96f
                val bc = lift + sCurve(b, 1.06f) * 0.88f
                val midW = 1f - kotlin.math.abs(luma - 0.5f) * 1.8f
                Triple(rc * 1.06f + 0.03f * midW, gc * 1.02f + 0.018f * midW, bc * 0.91f - 0.015f * midW)
            }

            BUILTIN_EKTAR_100 -> {
                // Kodak Ektar 100: crisp micro-contrast, deep crimson reds, clean cyan-blue skies
                val rc = sCurve(r, 1.25f)
                val gc = sCurve(g, 1.20f)
                val bc = sCurve(b, 1.24f)
                val nl = 0.2126f * rc + 0.7152f * gc + 0.0722f * bc
                val sat = 1.26f
                val highW = luma.pow(1.4f)
                Triple(
                    (nl + (rc - nl) * (sat * 1.06f)) + 0.02f * highW,
                    nl + (gc - nl) * sat,
                    nl + (bc - nl) * (sat * 1.05f)
                )
            }

            BUILTIN_SUPERIA_400 -> {
                // Fuji Superia 400: classic street jade-green shadow tint with crisp magenta-warm highlights
                val rc = sCurve(r, 1.16f)
                val gc = sCurve(g, 1.14f)
                val bc = sCurve(b, 1.14f)
                val shadowW = (1f - luma).pow(1.7f)
                val highW = luma.pow(1.6f)
                Triple(
                    rc * 0.99f - 0.028f * shadowW + 0.035f * highW,
                    gc * 1.03f + 0.032f * shadowW - 0.01f * highW,
                    bc * 0.98f + 0.018f * shadowW + 0.015f * highW
                )
            }

            BUILTIN_CINESTILL_50D -> {
                // Daylight cinema negative: wide latitude, subtle warm highlight rolloff, neutral-cool shadows
                val lift = 0.018f
                val rc = lift + sCurve(r, 1.09f) * 0.97f
                val gc = lift + sCurve(g, 1.08f) * 0.97f
                val bc = lift + sCurve(b, 1.08f) * 0.95f
                val highW = luma.pow(1.4f)
                val shadowW = (1f - luma).pow(1.7f)
                Triple(
                    rc * 1.02f + 0.035f * highW - 0.012f * shadowW,
                    gc * 1.005f + 0.012f * highW,
                    bc * 0.975f - 0.018f * highW + 0.02f * shadowW
                )
            }

            BUILTIN_LOMO_800 -> {
                // Cross-processed Lomography 800: lush cobalt shadows, punchy magenta-gold mid-highs
                val rc = sCurve(r, 1.24f)
                val gc = sCurve(g, 1.16f)
                val bc = sCurve(b, 1.26f)
                val shadowW = (1f - luma).pow(1.5f)
                val highW = luma.pow(1.3f)
                Triple(
                    rc * 1.06f - 0.02f * shadowW + 0.055f * highW,
                    gc * 0.95f + 0.015f * shadowW - 0.015f * highW,
                    bc * 1.08f + 0.065f * shadowW + 0.025f * highW
                )
            }

            BUILTIN_OPPENHEIMER_IMAX -> {
                // 65mm IMAX print density: deep obsidian blacks, rich tungsten-bronze skin, cool steel shadows
                val rc = sCurve(r, 1.30f)
                val gc = sCurve(g, 1.26f)
                val bc = sCurve(b, 1.24f)
                val shadowW = (1f - luma).pow(1.9f)
                val highW = luma.pow(1.35f)
                val sat = 0.88f
                val nl = 0.2126f * rc + 0.7152f * gc + 0.0722f * bc
                val dr = nl + (rc - nl) * sat
                val dg = nl + (gc - nl) * sat
                val db = nl + (bc - nl) * sat
                Triple(
                    dr * 1.03f - 0.035f * shadowW + 0.06f * highW,
                    dg * 0.99f - 0.01f * shadowW + 0.02f * highW,
                    db * 0.95f + 0.03f * shadowW - 0.045f * highW
                )
            }

            BUILTIN_FINCHER_STEEL -> {
                // David Fincher procedural cinema: clinical cyan-green shadows, desaturated amber highlights
                val sat = 0.68f
                val dr = luma + (r - luma) * sat
                val dg = luma + (g - luma) * (sat * 1.08f)
                val db = luma + (b - luma) * (sat * 1.05f)
                val rc = sCurve(dr, 1.22f)
                val gc = sCurve(dg, 1.20f)
                val bc = sCurve(db, 1.20f)
                val shadowW = (1f - luma).pow(1.6f)
                val highW = luma.pow(1.5f)
                Triple(
                    rc * 0.94f - 0.045f * shadowW + 0.045f * highW,
                    gc * 1.02f + 0.02f * shadowW + 0.025f * highW,
                    bc * 0.99f + 0.035f * shadowW - 0.035f * highW
                )
            }

            BUILTIN_JOKER_EMERALD -> {
                // Deep emerald shadow bed with warm sodium-amber highlights
                val rc = sCurve(r, 1.24f)
                val gc = sCurve(g, 1.22f)
                val bc = sCurve(b, 1.20f)
                val shadowW = (1f - luma).pow(1.55f)
                val highW = luma.pow(1.45f)
                Triple(
                    rc * 0.96f - 0.07f * shadowW + 0.085f * highW,
                    gc * 1.05f + 0.055f * shadowW + 0.025f * highW,
                    bc * 0.94f + 0.015f * shadowW - 0.065f * highW
                )
            }

            BUILTIN_TRIX_400 -> {
                // Kodak Tri-X 400 photojournalism monochrome: steep midtone contrast & deep ink blacks
                val bw = (0.28f * r + 0.62f * g + 0.10f * b).coerceIn(0f, 1f)
                val curved = sCurve((bw - 0.03f).coerceIn(0f, 1f), 1.54f)
                Triple(curved, curved, curved)
            }

            BUILTIN_INFRARED_BW -> {
                // Wood-effect infrared B&W: foliage greens pushed bright snow, blue sky dropped obsidian
                val ir = (0.20f * r + 1.15f * g - 0.42f * b).coerceIn(0f, 1f)
                val curved = sCurve(ir, 1.32f)
                Triple(curved, curved, (curved * 1.01f).coerceIn(0f, 1f))
            }

            BUILTIN_WES_PASTEL -> {
                // Warm storybook pastel: lifted shadows, creamy yellow-peach highlights, rosy midtones
                val lift = 0.048f
                val rc = lift + sCurve(r, 0.96f) * 0.93f
                val gc = lift + sCurve(g, 0.96f) * 0.93f
                val bc = lift + sCurve(b, 0.94f) * 0.87f
                val highW = luma.pow(1.2f)
                Triple(
                    rc * 1.06f + 0.035f * highW,
                    gc * 1.015f + 0.025f * highW,
                    bc * 0.93f - 0.015f * highW
                )
            }

            BUILTIN_COBALT_NIGHT -> {
                // Deep nocturnal cobalt-indigo shadows keeping neutral specular city lights clean
                val rc = sCurve(r, 1.22f)
                val gc = sCurve(g, 1.20f)
                val bc = sCurve(b, 1.26f)
                val shadowW = (1f - luma).pow(1.45f)
                val highW = luma.pow(1.8f)
                Triple(
                    rc * 0.91f - 0.055f * shadowW + 0.05f * highW,
                    gc * 0.95f - 0.015f * shadowW + 0.04f * highW,
                    bc * 1.10f + 0.11f * shadowW + 0.02f * highW
                )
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
