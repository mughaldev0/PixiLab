package com.example.pixizero.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.example.R
import com.example.pixizero.gl.CubeLutParser
import com.example.pixizero.gl.Lut3DData
import com.example.pixizero.gl.ToneCurveBaker
import com.example.pixizero.state.CCLayerType
import com.example.pixizero.state.CCParamKeys
import com.example.pixizero.state.CameraState
import com.example.pixizero.state.PixiPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Renders calibrated real-photograph visual thumbnails for Preset Cards by applying each
 * preset's exact 5-layer color recipe (Tone/Fade/Clarity, 5-Point RGB Tone Curve, Color/Split-Tone,
 * Halation/Vignette/Grain, and built-in 3D LUT) onto PIXI ZERO's bundled HDR sample photograph
 * (`R.drawable.img_preset_sample_1796983104128`).
 *
 * Results are rendered asynchronously on [Dispatchers.Default] and cached in an [LruCache]
 * so scrolling the 2-column preset grid stays locked at 60 FPS.
 */
object PresetThumbnailEngine {

    private const val THUMB_WIDTH = 220
    private const val THUMB_HEIGHT = 148

    @Volatile
    private var baseSampleBitmap: Bitmap? = null

    @Volatile
    private var baseSamplePixels: IntArray? = null

    private val cache = LruCache<String, Bitmap>(72)
    private val builtInLutCache = HashMap<String, Lut3DData>()

    suspend fun renderThumbnail(
        context: Context,
        preset: PixiPreset
    ): Bitmap? = withContext(Dispatchers.Default) {
        val base = ensureBaseSample(context) ?: return@withContext null
        if (preset.id == CameraState.NONE_PRESET_ID) {
            return@withContext base
        }

        val cacheKey = "${preset.id}_${preset.createdAtEpochMs}_${preset.layers.hashCode()}_${preset.activeLutId}"
        cache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) return@withContext cached
        }

        val srcPixels = baseSamplePixels ?: return@withContext base
        val w = base.width
        val h = base.height
        val outPixels = IntArray(w * h)

        val tone = preset.layers.firstOrNull { it.type == CCLayerType.TONE_EXPOSURE && it.enabled }
        val curve = preset.layers.firstOrNull { it.type == CCLayerType.RGB_TONE_CURVE && it.enabled }
        val color = preset.layers.firstOrNull { it.type == CCLayerType.COLOR_SPLIT_TONE && it.enabled }
        val optics = preset.layers.firstOrNull { it.type == CCLayerType.CINEMA_OPTICS && it.enabled }
        val lutLayer = preset.layers.firstOrNull { it.type == CCLayerType.LUT_3D && it.enabled }

        val toneMix = tone?.opacity?.coerceIn(0f, 1f) ?: 0f
        val exposureMul = 2.0f.pow(tone?.param(CCParamKeys.EXPOSURE, 0f) ?: 0f)
        val contrastFactor = 1f + (tone?.param(CCParamKeys.CONTRAST, 0f) ?: 0f) * 0.85f
        val highlights = tone?.param(CCParamKeys.HIGHLIGHTS, 0f) ?: 0f
        val shadows = tone?.param(CCParamKeys.SHADOWS, 0f) ?: 0f
        val fade = tone?.param(CCParamKeys.FADE, 0f) ?: 0f
        val clarity = tone?.param(CCParamKeys.CLARITY, 0f) ?: 0f

        val curveMix = curve?.opacity?.coerceIn(0f, 1f) ?: 0f
        val curveLut = if (curve != null && curveMix > 0.01f) {
            ToneCurveBaker.bakeFromLayer(curve)
        } else null
        val curveBytes = curveLut?.let { baked ->
            val arr = ByteArray(baked.width * 4)
            val dup = baked.rgbaBuffer.duplicate()
            dup.position(0)
            dup.get(arr)
            arr
        }

        val colorMix = color?.opacity?.coerceIn(0f, 1f) ?: 0f
        val saturation = color?.param(CCParamKeys.SATURATION, 0f) ?: 0f
        val vibrance = color?.param(CCParamKeys.VIBRANCE, 0f) ?: 0f
        val temperature = color?.param(CCParamKeys.TEMPERATURE, 0f) ?: 0f
        val tint = color?.param(CCParamKeys.TINT, 0f) ?: 0f
        val shHue = color?.param(CCParamKeys.SHADOW_HUE, 0.58f) ?: 0.58f
        val shSat = color?.param(CCParamKeys.SHADOW_SAT, 0f) ?: 0f
        val hiHue = color?.param(CCParamKeys.HIGHLIGHT_HUE, 0.11f) ?: 0.11f
        val hiSat = color?.param(CCParamKeys.HIGHLIGHT_SAT, 0f) ?: 0f
        val (shR, shG, shB) = hueToRgb(shHue)
        val (hiR, hiG, hiB) = hueToRgb(hiHue)

        val opticsMix = optics?.opacity?.coerceIn(0f, 1f) ?: 0f
        val halationThresh = optics?.param(CCParamKeys.HALATION_THRESHOLD, 0.82f) ?: 0.82f
        val halationInt = optics?.param(CCParamKeys.HALATION_INTENSITY, 0f) ?: 0f
        val vigRadius = optics?.param(CCParamKeys.VIGNETTE_RADIUS, 0.85f) ?: 0.85f
        val vigSoft = max(optics?.param(CCParamKeys.VIGNETTE_SOFTNESS, 0.35f) ?: 0.35f, 0.02f)
        val vigStrength = ((1f - vigRadius) * 1.4f).coerceIn(0f, 1f)
        val grainAmt = optics?.param(CCParamKeys.FILM_GRAIN, 0f) ?: 0f

        val lutIntensity = if (preset.activeLutId != null && lutLayer != null) {
            (lutLayer.param(CCParamKeys.LUT_INTENSITY, 0.85f) * lutLayer.opacity).coerceIn(0f, 1f)
        } else 0f
        val builtInLut = if (lutIntensity > 0.01f && preset.activeLutId != null && preset.activeLutPath == null) {
            synchronized(builtInLutCache) {
                builtInLutCache.getOrPut(preset.activeLutId) {
                    CubeLutParser.generateBuiltInLut(preset.activeLutId)
                }
            }
        } else null
        val lutBytes = builtInLut?.let { data ->
            val arr = ByteArray(data.rgbaBuffer.capacity())
            val dup = data.rgbaBuffer.duplicate()
            dup.position(0)
            dup.get(arr)
            arr
        }
        val lutSize = builtInLut?.size ?: 0

        val invW = 1f / w.coerceAtLeast(1)
        val invH = 1f / h.coerceAtLeast(1)

        for (y in 0 until h) {
            val rowOffset = y * w
            val v = (y + 0.5f) * invH
            for (x in 0 until w) {
                val idx = rowOffset + x
                val px = srcPixels[idx]
                var r = ((px ushr 16) and 0xFF) / 255f
                var g = ((px ushr 8) and 0xFF) / 255f
                var b = (px and 0xFF) / 255f

                // 1. Tone & Exposure + Clarity + Fade
                if (toneMix > 0.001f) {
                    var tr = r * exposureMul
                    var tg = g * exposureMul
                    var tb = b * exposureMul
                    tr = (tr - 0.5f) * contrastFactor + 0.5f
                    tg = (tg - 0.5f) * contrastFactor + 0.5f
                    tb = (tb - 0.5f) * contrastFactor + 0.5f

                    val luma = 0.2126f * tr.coerceIn(0f, 1f) + 0.7152f * tg.coerceIn(0f, 1f) + 0.0722f * tb.coerceIn(0f, 1f)
                    val sMask = (1f - luma) * (1f - luma)
                    val hMask = luma * luma
                    tr += tr * (shadows * 0.55f * sMask) + (1f - tr) * (highlights * 0.45f * hMask)
                    tg += tg * (shadows * 0.55f * sMask) + (1f - tg) * (highlights * 0.45f * hMask)
                    tb += tb * (shadows * 0.55f * sMask) + (1f - tb) * (highlights * 0.45f * hMask)

                    if (abs(clarity) > 0.01f && x in 1 until (w - 1) && y in 1 until (h - 1)) {
                        val pL = srcPixels[idx - 1]
                        val pR = srcPixels[idx + 1]
                        val pU = srcPixels[idx - w]
                        val pD = srcPixels[idx + w]
                        val avgR = (r + ((pL ushr 16) and 0xFF) / 255f + ((pR ushr 16) and 0xFF) / 255f + ((pU ushr 16) and 0xFF) / 255f + ((pD ushr 16) and 0xFF) / 255f) * 0.2f
                        val avgG = (g + ((pL ushr 8) and 0xFF) / 255f + ((pR ushr 8) and 0xFF) / 255f + ((pU ushr 8) and 0xFF) / 255f + ((pD ushr 8) and 0xFF) / 255f) * 0.2f
                        val avgB = (b + (pL and 0xFF) / 255f + (pR and 0xFF) / 255f + (pU and 0xFF) / 255f + (pD and 0xFF) / 255f) * 0.2f
                        val midW = (1f - abs(luma - 0.5f) * 1.65f).coerceIn(0.15f, 1f)
                        val cAmt = clarity * 1.2f * midW
                        tr += (r - avgR) * cAmt
                        tg += (g - avgG) * cAmt
                        tb += (b - avgB) * cAmt
                    }

                    if (fade > 0.005f) {
                        val lift = fade * 0.18f
                        val scale = 1f - lift * 0.72f
                        tr = tr.coerceIn(0f, 1f) * scale + lift
                        tg = tg.coerceIn(0f, 1f) * scale + lift
                        tb = tb.coerceIn(0f, 1f) * scale + lift
                    }

                    r = lerp(r, tr.coerceIn(0f, 1f), toneMix)
                    g = lerp(g, tg.coerceIn(0f, 1f), toneMix)
                    b = lerp(b, tb.coerceIn(0f, 1f), toneMix)
                }

                // 2. 5-Point RGB Tone Curve (256-step lookup)
                if (curveBytes != null && curveMix > 0.001f) {
                    val ri = (r.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
                    val gi = (g.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
                    val bi = (b.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
                    val cr = (curveBytes[ri * 4].toInt() and 0xFF) / 255f
                    val cg = (curveBytes[gi * 4 + 1].toInt() and 0xFF) / 255f
                    val cb = (curveBytes[bi * 4 + 2].toInt() and 0xFF) / 255f
                    r = lerp(r, cr, curveMix)
                    g = lerp(g, cg, curveMix)
                    b = lerp(b, cb, curveMix)
                }

                // 3. Color & Split Tone
                if (colorMix > 0.001f) {
                    var cr = (r + temperature * 0.14f + tint * 0.06f).coerceIn(0f, 1f)
                    var cg = (g - tint * 0.08f).coerceIn(0f, 1f)
                    var cb = (b - temperature * 0.14f - tint * 0.06f).coerceIn(0f, 1f)

                    val luma = 0.2126f * cr + 0.7152f * cg + 0.0722f * cb
                    val maxC = max(cr, max(cg, cb))
                    val minC = min(cr, min(cg, cb))
                    val vibBoost = vibrance * (1f - (maxC - minC)) * 0.75f
                    val totalSat = (1f + saturation + vibBoost).coerceIn(0f, 2.2f)
                    cr = lerp(luma, cr, totalSat)
                    cg = lerp(luma, cg, totalSat)
                    cb = lerp(luma, cb, totalSat)

                    if (shSat > 0.001f || hiSat > 0.001f) {
                        val sl = (0.2126f * cr + 0.7152f * cg + 0.0722f * cb).coerceIn(0f, 1f)
                        val sw = (1f - sl) * (1f - sl) * shSat * 0.35f
                        val hw = sl * sl * hiSat * 0.35f
                        cr = lerp(cr, shR * (sl + 0.15f), sw)
                        cg = lerp(cg, shG * (sl + 0.15f), sw)
                        cb = lerp(cb, shB * (sl + 0.15f), sw)
                        cr = lerp(cr, hiR * (0.5f + sl * 0.5f), hw)
                        cg = lerp(cg, hiG * (0.5f + sl * 0.5f), hw)
                        cb = lerp(cb, hiB * (0.5f + sl * 0.5f), hw)
                    }

                    r = lerp(r, cr.coerceIn(0f, 1f), colorMix)
                    g = lerp(g, cg.coerceIn(0f, 1f), colorMix)
                    b = lerp(b, cb.coerceIn(0f, 1f), colorMix)
                }

                // 4. Built-in 3D LUT Lookup (nearest-cell fast preview)
                if (lutBytes != null && lutSize >= 2 && lutIntensity > 0.005f) {
                    val ri = (r.coerceIn(0f, 1f) * (lutSize - 1)).roundToInt().coerceIn(0, lutSize - 1)
                    val gi = (g.coerceIn(0f, 1f) * (lutSize - 1)).roundToInt().coerceIn(0, lutSize - 1)
                    val bi = (b.coerceIn(0f, 1f) * (lutSize - 1)).roundToInt().coerceIn(0, lutSize - 1)
                    val lutOffset = ((bi * lutSize + gi) * lutSize + ri) * 4
                    if (lutOffset + 2 < lutBytes.size) {
                        val lr = (lutBytes[lutOffset].toInt() and 0xFF) / 255f
                        val lg = (lutBytes[lutOffset + 1].toInt() and 0xFF) / 255f
                        val lb = (lutBytes[lutOffset + 2].toInt() and 0xFF) / 255f
                        r = lerp(r, lr, lutIntensity)
                        g = lerp(g, lg, lutIntensity)
                        b = lerp(b, lb, lutIntensity)
                    }
                }

                // 5. Cinema Optics (Halation highlight warmth + Vignette + Subtle Grain)
                if (opticsMix > 0.001f) {
                    var or = r
                    var og = g
                    var ob = b
                    if (halationInt > 0.01f) {
                        val l = 0.2126f * or + 0.7152f * og + 0.0722f * ob
                        val glow = smoothstep(halationThresh, 1.0f, l) * halationInt * 0.72f
                        or += 1.0f * or * glow
                        og += 0.42f * og * glow
                        ob += 0.18f * ob * glow
                    }
                    if (vigStrength > 0.01f) {
                        val u = (x + 0.5f) * invW
                        val dist = hypot(u - 0.5f, v - 0.5f)
                        val vig = smoothstep(vigRadius, vigRadius - vigSoft, dist)
                        val vigMul = lerp(1f, vig, vigStrength)
                        or *= vigMul
                        og *= vigMul
                        ob *= vigMul
                    }
                    if (grainAmt > 0.02f) {
                        val hNoise = (((x * 374761393 + y * 668265263) xor (x * 1274126177)) and 0xFF) / 255f - 0.5f
                        val gDelta = hNoise * grainAmt * 0.14f
                        or += gDelta
                        og += gDelta
                        ob += gDelta
                    }
                    r = lerp(r, or.coerceIn(0f, 1f), opticsMix)
                    g = lerp(g, og.coerceIn(0f, 1f), opticsMix)
                    b = lerp(b, ob.coerceIn(0f, 1f), opticsMix)
                }

                val ri = (r.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
                val gi = (g.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
                val bi = (b.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
                outPixels[idx] = (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
            }
        }

        val gradedBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        gradedBitmap.setPixels(outPixels, 0, w, 0, 0, w, h)
        cache.put(cacheKey, gradedBitmap)
        gradedBitmap
    }

    private fun ensureBaseSample(context: Context): Bitmap? {
        baseSampleBitmap?.let { if (!it.isRecycled) return it }
        synchronized(this) {
            baseSampleBitmap?.let { if (!it.isRecycled) return it }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, R.drawable.img_preset_sample_1796983104128, bounds)
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > THUMB_WIDTH * 2 && bounds.outHeight / sampleSize > THUMB_HEIGHT * 2) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeResource(
                context.resources,
                R.drawable.img_preset_sample_1796983104128,
                opts
            ) ?: return null
            val scaled = Bitmap.createScaledBitmap(decoded, THUMB_WIDTH, THUMB_HEIGHT, true)
            if (scaled !== decoded) decoded.recycle()
            val pixels = IntArray(scaled.width * scaled.height)
            scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, scaled.height)
            baseSampleBitmap = scaled
            baseSamplePixels = pixels
            return scaled
        }
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        if (edge0 == edge1) return if (x < edge0) 0f else 1f
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun hueToRgb(h: Float): Triple<Float, Float, Float> {
        val p = ((h % 1f) + 1f) % 1f
        val r = (abs(p * 6f - 3f) - 1f).coerceIn(0f, 1f)
        val g = (2f - abs(p * 6f - 2f)).coerceIn(0f, 1f)
        val b = (2f - abs(p * 6f - 4f)).coerceIn(0f, 1f)
        return Triple(r, g, b)
    }
}
