package com.example.pixizero.gl

import com.example.pixizero.state.CCLayer
import com.example.pixizero.state.CCParamKeys
import com.example.pixizero.state.ToneCurveChannel
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Baked 256x1 RGBA8 1D lookup texture ready for OpenGL ES 3.0 `GL_TEXTURE_2D` upload.
 * Channel layout: R = red(master(x)), G = green(master(x)), B = blue(master(x)), A = 255.
 * Combining Master + per-channel RGB curves at bake time allows the fragment shader to apply
 * all 4 curves in a single O(1) GPU texture lookup with hardware linear filtering.
 */
data class ToneCurveTextureData(
    val width: Int = 256,
    val rgbaBuffer: ByteBuffer
)

/**
 * Bakes 5-point monotonic Fritsch-Carlson cubic Hermite splines (Master, R, G, B) into a 256x1 LUT.
 * Monotonic interpolation prevents overshoot/ringing artifacts typical of unconstrained Bezier curves.
 */
object ToneCurveBaker {

    private val CONTROL_X = floatArrayOf(0.0f, 0.25f, 0.50f, 0.75f, 1.0f)

    fun bakeFromLayer(layer: CCLayer): ToneCurveTextureData {
        val masterY = extractChannelY(layer, ToneCurveChannel.MASTER)
        val redY = extractChannelY(layer, ToneCurveChannel.RED)
        val greenY = extractChannelY(layer, ToneCurveChannel.GREEN)
        val blueY = extractChannelY(layer, ToneCurveChannel.BLUE)

        val masterLut = sampleMonotonicSpline(masterY)
        val redLut = sampleMonotonicSpline(redY)
        val greenLut = sampleMonotonicSpline(greenY)
        val blueLut = sampleMonotonicSpline(blueY)

        val buffer = ByteBuffer.allocateDirect(256 * 4).order(ByteOrder.nativeOrder())
        for (i in 0 until 256) {
            val mVal = masterLut[i].coerceIn(0f, 1f)
            val mIdx = (mVal * 255f + 0.5f).toInt().coerceIn(0, 255)

            val rOut = redLut[mIdx].coerceIn(0f, 1f)
            val gOut = greenLut[mIdx].coerceIn(0f, 1f)
            val bOut = blueLut[mIdx].coerceIn(0f, 1f)

            buffer.put((rOut * 255f + 0.5f).toInt().toByte())
            buffer.put((gOut * 255f + 0.5f).toInt().toByte())
            buffer.put((bOut * 255f + 0.5f).toInt().toByte())
            buffer.put(255.toByte())
        }
        buffer.position(0)
        return ToneCurveTextureData(width = 256, rgbaBuffer = buffer)
    }

    fun identityTexture(): ToneCurveTextureData {
        val buffer = ByteBuffer.allocateDirect(256 * 4).order(ByteOrder.nativeOrder())
        for (i in 0 until 256) {
            val b = i.toByte()
            buffer.put(b); buffer.put(b); buffer.put(b); buffer.put(255.toByte())
        }
        buffer.position(0)
        return ToneCurveTextureData(width = 256, rgbaBuffer = buffer)
    }

    fun evaluateSplineAt(pointsY: FloatArray, x: Float): Float {
        val lut = sampleMonotonicSpline(pointsY)
        val idx = (x.coerceIn(0f, 1f) * 255f).toInt().coerceIn(0, 255)
        return lut[idx]
    }

    fun extractChannelY(layer: CCLayer, channel: ToneCurveChannel): FloatArray {
        val keys = CCParamKeys.curveKeysFor(channel)
        return FloatArray(5) { idx ->
            layer.param(keys[idx], CONTROL_X[idx]).coerceIn(0f, 1f)
        }
    }

    /**
     * Evaluates a 5-point monotonic cubic Hermite spline across 256 evenly spaced samples [0..1].
     */
    fun sampleMonotonicSpline(y: FloatArray): FloatArray {
        val n = 5
        val dx = 0.25f
        val d = FloatArray(n - 1) { i -> (y[i + 1] - y[i]) / dx }
        val m = FloatArray(n)

        m[0] = d[0]
        m[n - 1] = d[n - 2]
        for (i in 1 until n - 1) {
            m[i] = if (d[i - 1] * d[i] <= 0f) {
                0f
            } else {
                (d[i - 1] + d[i]) * 0.5f
            }
        }

        // Fritsch-Carlson slope clamping for strict monotonicity
        for (i in 0 until n - 1) {
            if (kotlin.math.abs(d[i]) < 1e-5f) {
                m[i] = 0f
                m[i + 1] = 0f
            } else {
                val alpha = m[i] / d[i]
                val beta = m[i + 1] / d[i]
                val sq = alpha * alpha + beta * beta
                if (sq > 9f) {
                    val tau = 3f / kotlin.math.sqrt(sq)
                    m[i] = tau * alpha * d[i]
                    m[i + 1] = tau * beta * d[i]
                }
            }
        }

        val out = FloatArray(256)
        for (i in 0 until 256) {
            val x = i / 255f
            val seg = (x / dx).toInt().coerceIn(0, n - 2)
            val t = ((x - CONTROL_X[seg]) / dx).coerceIn(0f, 1f)
            val t2 = t * t
            val t3 = t2 * t

            val h00 = 2f * t3 - 3f * t2 + 1f
            val h10 = t3 - 2f * t2 + t
            val h01 = -2f * t3 + 3f * t2
            val h11 = t3 - t2

            val value = h00 * y[seg] + h10 * dx * m[seg] + h01 * y[seg + 1] + h11 * dx * m[seg + 1]
            out[i] = value.coerceIn(0f, 1f)
        }
        return out
    }
}
