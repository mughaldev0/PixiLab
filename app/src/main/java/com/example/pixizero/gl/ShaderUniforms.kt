package com.example.pixizero.gl

import com.example.pixizero.state.CCLayer
import com.example.pixizero.state.CCLayerType
import com.example.pixizero.state.CCParamKeys
import com.example.pixizero.state.CameraState
import com.example.pixizero.state.HistogramDisplayMode

/**
 * Packed lock-free uniform snapshot for the single-pass OpenGL ES 3.0 uber-shader.
 * Carries up to 3 simultaneous 3D LUT weights & blend modes (`lutSlotActive[3]`,
 * `lutSlotWeight[3]`, `lutSlotBlendMode[3]`) so multi-preset layer stacks run in
 * ONE GPU pass at locked 60fps with zero GC churn.
 */
class ShaderUniformSnapshot(
    val bypassCC: Boolean = false,
    val showFocusPeaking: Boolean = false,
    val showExposureZebras: Boolean = false,
    val showFalseColor: Boolean = false,
    val frontSensorBoost: Float = 0.0f,
    val computeHistogram: Boolean = true,
    val desqueezeFactor: Float = 1.0f,
    val splitWipeEnabled: Boolean = false,
    val splitWipeX: Float = 0.5f,
    val lutSlotActive: IntArray = intArrayOf(0, 0, 0),
    val lutSlotWeight: FloatArray = floatArrayOf(0f, 0f, 0f),
    val lutSlotBlendMode: IntArray = intArrayOf(0, 0, 0),
    val layerOrder: IntArray = intArrayOf(0, 1, 2, 3, 4),
    val packedFloats: FloatArray = FloatArray(UNIFORM_FLOAT_COUNT)
) {
    val toneMix: Float get() = packedFloats[IDX_TONE_MIX]
    val exposure: Float get() = packedFloats[IDX_EXPOSURE]
    val contrast: Float get() = packedFloats[IDX_CONTRAST]
    val highlights: Float get() = packedFloats[IDX_HIGHLIGHTS]
    val shadows: Float get() = packedFloats[IDX_SHADOWS]
    val fade: Float get() = packedFloats[IDX_FADE]
    val clarity: Float get() = packedFloats[IDX_CLARITY]
    val sharpness: Float get() = packedFloats[IDX_SHARPNESS]
    val noiseReduction: Float get() = packedFloats[IDX_NOISE_REDUCTION]

    val toneCurveMix: Float get() = packedFloats[IDX_CURVE_MIX]

    val colorMix: Float get() = packedFloats[IDX_COLOR_MIX]
    val saturation: Float get() = packedFloats[IDX_SATURATION]
    val vibrance: Float get() = packedFloats[IDX_VIBRANCE]
    val temperature: Float get() = packedFloats[IDX_TEMPERATURE]
    val tint: Float get() = packedFloats[IDX_TINT]
    val shadowHue: Float get() = packedFloats[IDX_SHADOW_HUE]
    val shadowSat: Float get() = packedFloats[IDX_SHADOW_SAT]
    val highlightHue: Float get() = packedFloats[IDX_HIGHLIGHT_HUE]
    val highlightSat: Float get() = packedFloats[IDX_HIGHLIGHT_SAT]

    val opticsMix: Float get() = packedFloats[IDX_OPTICS_MIX]
    val halationThreshold: Float get() = packedFloats[IDX_HALATION_THRESHOLD]
    val halationIntensity: Float get() = packedFloats[IDX_HALATION_INTENSITY]
    val vignetteRadius: Float get() = packedFloats[IDX_VIGNETTE_RADIUS]
    val vignetteSoftness: Float get() = packedFloats[IDX_VIGNETTE_SOFTNESS]
    val filmGrain: Float get() = packedFloats[IDX_FILM_GRAIN]

    val lutIntensity: Float get() = packedFloats[IDX_LUT_INTENSITY]

    fun copyForCapture(bypassCC: Boolean): ShaderUniformSnapshot = ShaderUniformSnapshot(
        bypassCC = bypassCC,
        showFocusPeaking = false,
        showExposureZebras = false,
        showFalseColor = false,
        frontSensorBoost = frontSensorBoost,
        computeHistogram = false,
        desqueezeFactor = desqueezeFactor,
        splitWipeEnabled = false,
        splitWipeX = splitWipeX,
        lutSlotActive = lutSlotActive,
        lutSlotWeight = lutSlotWeight,
        lutSlotBlendMode = lutSlotBlendMode,
        layerOrder = layerOrder,
        packedFloats = packedFloats
    )

    companion object {
        const val IDX_TONE_MIX = 0
        const val IDX_EXPOSURE = 1
        const val IDX_CONTRAST = 2
        const val IDX_HIGHLIGHTS = 3
        const val IDX_SHADOWS = 4
        const val IDX_CURVE_MIX = 5
        const val IDX_COLOR_MIX = 6
        const val IDX_SATURATION = 7
        const val IDX_VIBRANCE = 8
        const val IDX_TEMPERATURE = 9
        const val IDX_TINT = 10
        const val IDX_SHADOW_HUE = 11
        const val IDX_SHADOW_SAT = 12
        const val IDX_HIGHLIGHT_HUE = 13
        const val IDX_HIGHLIGHT_SAT = 14
        const val IDX_OPTICS_MIX = 15
        const val IDX_HALATION_THRESHOLD = 16
        const val IDX_HALATION_INTENSITY = 17
        const val IDX_VIGNETTE_RADIUS = 18
        const val IDX_VIGNETTE_SOFTNESS = 19
        const val IDX_FILM_GRAIN = 20
        const val IDX_LUT_INTENSITY = 21
        const val IDX_FADE = 22
        const val IDX_CLARITY = 23
        const val IDX_SHARPNESS = 24
        const val IDX_NOISE_REDUCTION = 25
        const val UNIFORM_FLOAT_COUNT = 26

        fun fromCameraState(state: CameraState): ShaderUniformSnapshot {
            val soloId = state.soloLayerId
            val tone = state.ccLayers.find { it.type == CCLayerType.TONE_EXPOSURE }
            val curve = state.ccLayers.find { it.type == CCLayerType.RGB_TONE_CURVE }
            val color = state.ccLayers.find { it.type == CCLayerType.COLOR_SPLIT_TONE }
            val optics = state.ccLayers.find { it.type == CCLayerType.CINEMA_OPTICS }
            val lut = state.ccLayers.find { it.type == CCLayerType.LUT_3D }

            val toneMix = effectiveMix(tone, soloId)
            val curveMix = effectiveMix(curve, soloId)
            val colorMix = effectiveMix(color, soloId)
            val opticsMix = effectiveMix(optics, soloId)
            val lutMix = effectiveMix(lut, soloId)

            val slotActive = IntArray(3)
            val slotWeight = FloatArray(3)
            val slotBlend = IntArray(3)

            if (state.activeLutBindings.isNotEmpty() && lutMix > 0.001f) {
                state.activeLutBindings.take(3).forEachIndexed { idx, binding ->
                    val w = (binding.intensity * lutMix).coerceIn(0f, 1f)
                    if (w > 0.001f) {
                        slotActive[idx] = 1
                        slotWeight[idx] = w
                        slotBlend[idx] = binding.blendMode.shaderCode
                    }
                }
            } else if (state.activeLutId != null && lutMix > 0.001f) {
                val baseIntensity = (lut?.param(CCParamKeys.LUT_INTENSITY, 0.85f) ?: 0.85f) * lutMix
                if (baseIntensity > 0.001f) {
                    slotActive[0] = 1
                    slotWeight[0] = baseIntensity.coerceIn(0f, 1f)
                    slotBlend[0] = 0
                }
            }

            val order = IntArray(5) { idx ->
                state.ccLayers.getOrNull(idx)?.type?.shaderCode ?: idx
            }

            val floats = FloatArray(UNIFORM_FLOAT_COUNT).apply {
                this[IDX_TONE_MIX] = toneMix
                this[IDX_EXPOSURE] = tone?.param(CCParamKeys.EXPOSURE, 0f) ?: 0f
                this[IDX_CONTRAST] = tone?.param(CCParamKeys.CONTRAST, 0f) ?: 0f
                this[IDX_HIGHLIGHTS] = tone?.param(CCParamKeys.HIGHLIGHTS, 0f) ?: 0f
                this[IDX_SHADOWS] = tone?.param(CCParamKeys.SHADOWS, 0f) ?: 0f
                this[IDX_FADE] = tone?.param(CCParamKeys.FADE, 0f) ?: 0f
                this[IDX_CLARITY] = tone?.param(CCParamKeys.CLARITY, 0f) ?: 0f
                this[IDX_SHARPNESS] = tone?.param(CCParamKeys.SHARPNESS, 0f) ?: 0f
                this[IDX_NOISE_REDUCTION] = tone?.param(CCParamKeys.NOISE_REDUCTION, 0f) ?: 0f

                this[IDX_CURVE_MIX] = curveMix

                this[IDX_COLOR_MIX] = colorMix
                this[IDX_SATURATION] = color?.param(CCParamKeys.SATURATION, 0f) ?: 0f
                this[IDX_VIBRANCE] = color?.param(CCParamKeys.VIBRANCE, 0f) ?: 0f
                this[IDX_TEMPERATURE] = color?.param(CCParamKeys.TEMPERATURE, 0f) ?: 0f
                this[IDX_TINT] = color?.param(CCParamKeys.TINT, 0f) ?: 0f
                this[IDX_SHADOW_HUE] = color?.param(CCParamKeys.SHADOW_HUE, 0.58f) ?: 0.58f
                this[IDX_SHADOW_SAT] = color?.param(CCParamKeys.SHADOW_SAT, 0f) ?: 0f
                this[IDX_HIGHLIGHT_HUE] = color?.param(CCParamKeys.HIGHLIGHT_HUE, 0.11f) ?: 0.11f
                this[IDX_HIGHLIGHT_SAT] = color?.param(CCParamKeys.HIGHLIGHT_SAT, 0f) ?: 0f

                this[IDX_OPTICS_MIX] = opticsMix
                this[IDX_HALATION_THRESHOLD] = optics?.param(CCParamKeys.HALATION_THRESHOLD, 0.82f) ?: 0.82f
                this[IDX_HALATION_INTENSITY] = optics?.param(CCParamKeys.HALATION_INTENSITY, 0f) ?: 0f
                this[IDX_VIGNETTE_RADIUS] = optics?.param(CCParamKeys.VIGNETTE_RADIUS, 0.85f) ?: 0.85f
                this[IDX_VIGNETTE_SOFTNESS] = optics?.param(CCParamKeys.VIGNETTE_SOFTNESS, 0.35f) ?: 0.35f
                this[IDX_FILM_GRAIN] = optics?.param(CCParamKeys.FILM_GRAIN, 0f) ?: 0f

                this[IDX_LUT_INTENSITY] = slotWeight[0]
            }

            val frontBoostEv = if (state.activeLens.isFront && state.frontSensorBoostEnabled) 0.35f else 0.0f

            return ShaderUniformSnapshot(
                bypassCC = state.compareOriginal,
                showFocusPeaking = state.showFocusPeaking,
                showExposureZebras = state.showExposureZebras,
                showFalseColor = state.showFalseColor,
                frontSensorBoost = frontBoostEv,
                computeHistogram = state.showHistogram &&
                    state.histogramMode != HistogramDisplayMode.MINIMIZED &&
                    !state.cleanViewfinderMode,
                desqueezeFactor = state.anamorphicDesqueeze.factor,
                splitWipeEnabled = state.splitWipeEnabled,
                splitWipeX = state.splitWipePosition,
                lutSlotActive = slotActive,
                lutSlotWeight = slotWeight,
                lutSlotBlendMode = slotBlend,
                layerOrder = order,
                packedFloats = floats
            )
        }

        private fun effectiveMix(layer: CCLayer?, soloId: String?): Float {
            if (layer == null) return 0f
            if (soloId != null) {
                return if (layer.id == soloId) layer.opacity.coerceIn(0f, 1f) else 0f
            }
            if (!layer.enabled) return 0f
            return layer.opacity.coerceIn(0f, 1f)
        }
    }
}
