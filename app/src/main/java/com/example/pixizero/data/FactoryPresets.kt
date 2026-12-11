package com.example.pixizero.data

import com.example.pixizero.gl.CubeLutParser
import com.example.pixizero.state.CCLayer
import com.example.pixizero.state.CCLayerType
import com.example.pixizero.state.CCParamKeys
import com.example.pixizero.state.DefaultCCLayers
import com.example.pixizero.state.PixiPreset
import com.example.pixizero.state.PresetCategory
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 12 Curated Offline Pro Cinema & Street Photography Factory Presets for PIXI ZERO.
 * Every preset provides calibrated 5-layer GPU parameters (Tone & Exposure, 5-Point RGB Tone Curve,
 * Color & Split-Tone, Cinema Optics Halation/Vignette/Grain, and optional built-in 3D LUT blend)
 * so switching presets executes in a single atomic shader-uniform + 256x1 curve texture update.
 */
object FactoryPresets {

    val all: List<PixiPreset> by lazy {
        listOf(
            // 01. KODAK PORTRA 400
            buildFactoryPreset(
                id = "factory_01_kodak_portra_400",
                name = "01. KODAK PORTRA 400",
                category = PresetCategory.FILM_STOCK,
                description = "Warm golden skin tones, lifted matte shadows, gentle highlight roll-off, fine grain.",
                shadowHex = 0xFF2A241E,
                midtoneHex = 0xFFC89D72,
                highlightHex = 0xFFF3E2C6,
                tone = mapOf(
                    CCParamKeys.EXPOSURE to 0.10f,
                    CCParamKeys.CONTRAST to -0.08f,
                    CCParamKeys.HIGHLIGHTS to -0.24f,
                    CCParamKeys.SHADOWS to 0.22f
                ),
                curveOverrides = mapOf(
                    CCParamKeys.CURVE_M0 to 0.055f,
                    CCParamKeys.CURVE_M1 to 0.28f,
                    CCParamKeys.CURVE_M2 to 0.52f,
                    CCParamKeys.CURVE_M3 to 0.76f,
                    CCParamKeys.CURVE_M4 to 0.95f,
                    CCParamKeys.CURVE_R2 to 0.53f,
                    CCParamKeys.CURVE_R3 to 0.78f,
                    CCParamKeys.CURVE_B0 to 0.03f,
                    CCParamKeys.CURVE_B1 to 0.22f,
                    CCParamKeys.CURVE_B3 to 0.72f
                ),
                color = mapOf(
                    CCParamKeys.SATURATION to -0.06f,
                    CCParamKeys.VIBRANCE to 0.18f,
                    CCParamKeys.TEMPERATURE to 0.18f,
                    CCParamKeys.TINT to 0.05f,
                    CCParamKeys.SHADOW_HUE to 0.10f,
                    CCParamKeys.SHADOW_SAT to 0.12f,
                    CCParamKeys.HIGHLIGHT_HUE to 0.11f,
                    CCParamKeys.HIGHLIGHT_SAT to 0.20f
                ),
                optics = mapOf(
                    CCParamKeys.HALATION_THRESHOLD to 0.84f,
                    CCParamKeys.HALATION_INTENSITY to 0.12f,
                    CCParamKeys.VIGNETTE_RADIUS to 0.82f,
                    CCParamKeys.VIGNETTE_SOFTNESS to 0.42f,
                    CCParamKeys.FILM_GRAIN to 0.18f
                )
            ),

            // 02. CINESTILL 800T
            buildFactoryPreset(
                id = "factory_02_cinestill_800t",
                name = "02. CINESTILL 800T",
                category = PresetCategory.NIGHT_NEON,
                description = "Cool tungsten shadows, warm amber highlights, strong halation glow around specular lights.",
                shadowHex = 0xFF0E2433,
                midtoneHex = 0xFF47697E,
                highlightHex = 0xFFF2A45A,
                tone = mapOf(
                    CCParamKeys.EXPOSURE to 0.0f,
                    CCParamKeys.CONTRAST to 0.20f,
                    CCParamKeys.HIGHLIGHTS to -0.18f,
                    CCParamKeys.SHADOWS to 0.12f
                ),
                curveOverrides = mapOf(
                    CCParamKeys.CURVE_M0 to 0.035f,
                    CCParamKeys.CURVE_M1 to 0.23f,
                    CCParamKeys.CURVE_M2 to 0.50f,
                    CCParamKeys.CURVE_M3 to 0.78f,
                    CCParamKeys.CURVE_B0 to 0.04f,
                    CCParamKeys.CURVE_B1 to 0.30f,
                    CCParamKeys.CURVE_R3 to 0.80f
                ),
                color = mapOf(
                    CCParamKeys.SATURATION to 0.10f,
                    CCParamKeys.VIBRANCE to 0.18f,
                    CCParamKeys.TEMPERATURE to -0.28f,
                    CCParamKeys.TINT to 0.08f,
                    CCParamKeys.SHADOW_HUE to 0.55f,
                    CCParamKeys.SHADOW_SAT to 0.36f,
                    CCParamKeys.HIGHLIGHT_HUE to 0.07f,
                    CCParamKeys.HIGHLIGHT_SAT to 0.30f
                ),
                optics = mapOf(
                    CCParamKeys.HALATION_THRESHOLD to 0.74f,
                    CCParamKeys.HALATION_INTENSITY to 0.68f,
                    CCParamKeys.VIGNETTE_RADIUS to 0.75f,
                    CCParamKeys.VIGNETTE_SOFTNESS to 0.38f,
                    CCParamKeys.FILM_GRAIN to 0.25f
                ),
                lutId = CubeLutParser.BUILTIN_TOKYO_800T,
                lutName = "TOKYO NEON 800T",
                lutIntensity = 0.45f
            ),

            // 03. ILFORD HP5 NOIR
            buildFactoryPreset(
                id = "factory_03_ilford_hp5_noir",
                name = "03. ILFORD HP5 NOIR",
                category = PresetCategory.NOIR_BW,
                description = "High-contrast silver-gelatin monochrome, deep crushed blacks, crisp micro-contrast, medium grain.",
                shadowHex = 0xFF0A0A0C,
                midtoneHex = 0xFF63656A,
                highlightHex = 0xFFF2F2F4,
                tone = mapOf(
                    CCParamKeys.EXPOSURE to 0.05f,
                    CCParamKeys.CONTRAST to 0.44f,
                    CCParamKeys.HIGHLIGHTS to 0.12f,
                    CCParamKeys.SHADOWS to -0.24f
                ),
                curveOverrides = mapOf(
                    CCParamKeys.CURVE_M0 to 0.00f,
                    CCParamKeys.CURVE_M1 to 0.16f,
                    CCParamKeys.CURVE_M2 to 0.49f,
                    CCParamKeys.CURVE_M3 to 0.83f,
                    CCParamKeys.CURVE_M4 to 0.99f
                ),
                color = mapOf(
                    CCParamKeys.SATURATION to -1.0f,
                    CCParamKeys.VIBRANCE to 0.0f,
                    CCParamKeys.TEMPERATURE to 0.0f,
                    CCParamKeys.TINT to 0.0f,
                    CCParamKeys.SHADOW_HUE to 0.58f,
                    CCParamKeys.SHADOW_SAT to 0.0f,
                    CCParamKeys.HIGHLIGHT_HUE to 0.11f,
                    CCParamKeys.HIGHLIGHT_SAT to 0.0f
                ),
                optics = mapOf(
                    CCParamKeys.HALATION_THRESHOLD to 0.86f,
                    CCParamKeys.HALATION_INTENSITY to 0.0f,
                    CCParamKeys.VIGNETTE_RADIUS to 0.70f,
                    CCParamKeys.VIGNETTE_SOFTNESS to 0.36f,
                    CCParamKeys.FILM_GRAIN to 0.38f
                ),
                lutId = CubeLutParser.BUILTIN_MONO_400,
                lutName = "PIXI MONO 400",
                lutIntensity = 0.55f
            ),

            // 04. TEAL & ORANGE ANAMORPHIC
            buildFactoryPreset(
                id = "factory_04_teal_orange_anamorphic",
                name = "04. TEAL & ORANGE ANAMORPHIC",
                category = PresetCategory.CINEMA,
                description = "Blockbuster cinema shadow-teal and highlight-amber split tone with calibrated S-curve.",
                shadowHex = 0xFF0E303B,
                midtoneHex = 0xFF3E6F78,
                highlightHex = 0xFFE9A154,
                tone = mapOf(
                    CCParamKeys.EXPOSURE to 0.0f,
                    CCParamKeys.CONTRAST to 0.26f,
                    CCParamKeys.HIGHLIGHTS to -0.14f,
                    CCParamKeys.SHADOWS to -0.10f
                ),
                curveOverrides = mapOf(
                    CCParamKeys.CURVE_M0 to 0.02f,
                    CCParamKeys.CURVE_M1 to 0.20f,
                    CCParamKeys.CURVE_M2 to 0.51f,
                    CCParamKeys.CURVE_M3 to 0.80f,
                    CCParamKeys.CURVE_M4 to 0.97f,
                    CCParamKeys.CURVE_B1 to 0.24f,
                    CCParamKeys.CURVE_R3 to 0.82f
                ),
                color = mapOf(
                    CCParamKeys.SATURATION to 0.08f,
                    CCParamKeys.VIBRANCE to 0.22f,
                    CCParamKeys.TEMPERATURE to 0.06f,
                    CCParamKeys.TINT to -0.06f,
                    CCParamKeys.SHADOW_HUE to 0.53f,
                    CCParamKeys.SHADOW_SAT to 0.44f,
                    CCParamKeys.HIGHLIGHT_HUE to 0.09f,
                    CCParamKeys.HIGHLIGHT_SAT to 0.38f
                ),
                optics = mapOf(
                    CCParamKeys.HALATION_THRESHOLD to 0.80f,
                    CCParamKeys.HALATION_INTENSITY to 0.22f,
                    CCParamKeys.VIGNETTE_RADIUS to 0.72f,
                    CCParamKeys.VIGNETTE_SOFTNESS to 0.36f,
                    CCParamKeys.FILM_GRAIN to 0.14f
                ),
                lutId = CubeLutParser.BUILTIN_KODAK_2383,
                lutName = "KODAK 2383 PRINT",
                lutIntensity = 0.50f
            ),

            // 05. FUJI CLASSIC CHROME
            buildFactoryPreset(
                id = "factory_05_fuji_classic_chrome",
                name = "05. FUJI CLASSIC CHROME",
                category = PresetCategory.FILM_STOCK,
                description = "Muted desaturated blues and greens, rich warm reds, documentary contrast.",
                shadowHex = 0xFF1D2224,
                midtoneHex = 0xFF7B776D,
                highlightHex = 0xFFE2D7C5,
                tone = mapOf(
                    CCParamKeys.EXPOSURE to 0.0f,
                    CCParamKeys.CONTRAST to 0.22f,
                    CCParamKeys.HIGHLIGHTS to -0.20f,
                    CCParamKeys.SHADOWS to -0.10f
                ),
                curveOverrides = mapOf(
                    CCParamKeys.CURVE_M0 to 0.03f,
                    CCParamKeys.CURVE_M1 to 0.22f,
                    CCParamKeys.CURVE_M2 to 0.50f,
                    CCParamKeys.CURVE_M3 to 0.78f,
                    CCParamKeys.CURVE_M4 to 0.96f,
                    CCParamKeys.CURVE_R2 to 0.53f,
                    CCParamKeys.CURVE_G2 to 0.47f,
                    CCParamKeys.CURVE_B2 to 0.46f
                ),
                color = mapOf(
                    CCParamKeys.SATURATION to -0.22f,
                    CCParamKeys.VIBRANCE to 0.12f,
                    CCParamKeys.TEMPERATURE to 0.08f,
                    CCParamKeys.TINT to -0.04f,
                    CCParamKeys.SHADOW_HUE to 0.56f,
                    CCParamKeys.SHADOW_SAT to 0.14f,
                    CCParamKeys.HIGHLIGHT_HUE to 0.10f,
                    CCParamKeys.HIGHLIGHT_SAT to 0.12f
                ),
                optics = mapOf(
                    CCParamKeys.HALATION_THRESHOLD to 0.85f,
                    CCParamKeys.HALATION_INTENSITY to 0.0f,
                    CCParamKeys.VIGNETTE_RADIUS to 0.80f,
                    CCParamKeys.VIGNETTE_SOFTNESS to 0.40f,
                    CCParamKeys.FILM_GRAIN to 0.16f
                )
            ),

            // 06. BLEACH BYPASS
            buildFactoryPreset(
                id = "factory_06_bleach_bypass",
                name = "06. BLEACH BYPASS",
                category = PresetCategory.CINEMA,
                description = "Silver-retention high-contrast grit, low saturation, stark metallic highlights.",
                shadowHex = 0xFF101317,
                midtoneHex = 0xFF6B7076,
                highlightHex = 0xFFE3E7EC,
                tone = mapOf(
                    CCParamKeys.EXPOSURE to 0.0f,
                    CCParamKeys.CONTRAST to 0.48f,
                    CCParamKeys.HIGHLIGHTS to 0.18f,
                    CCParamKeys.SHADOWS to -0.28f
                ),
                curveOverrides = mapOf(
                    CCParamKeys.CURVE_M0 to 0.00f,
                    CCParamKeys.CURVE_M1 to 0.15f,
                    CCParamKeys.CURVE_M2 to 0.52f,
                    CCParamKeys.CURVE_M3 to 0.85f,
                    CCParamKeys.CURVE_M4 to 0.99f
                ),
                color = mapOf(
                    CCParamKeys.SATURATION to -0.58f,
                    CCParamKeys.VIBRANCE to -0.15f,
                    CCParamKeys.TEMPERATURE to -0.08f,
                    CCParamKeys.TINT to -0.04f,
                    CCParamKeys.SHADOW_HUE to 0.58f,
                    CCParamKeys.SHADOW_SAT to 0.14f,
                    CCParamKeys.HIGHLIGHT_HUE to 0.57f,
                    CCParamKeys.HIGHLIGHT_SAT to 0.10f
                ),
                optics = mapOf(
                    CCParamKeys.HALATION_THRESHOLD to 0.84f,
                    CCParamKeys.HALATION_INTENSITY to 0.08f,
                    CCParamKeys.VIGNETTE_RADIUS to 0.68f,
                    CCParamKeys.VIGNETTE_SOFTNESS to 0.34f,
                    CCParamKeys.FILM_GRAIN to 0.32f
                ),
                lutId = CubeLutParser.BUILTIN_BLEACH_BYPASS,
                lutName = "NOIR BLEACH BYPASS",
                lutIntensity = 0.60f
            ),

            // 07. TOKYO CYBER NIGHT
            buildFactoryPreset(
                id = "factory_07_tokyo_cyber_night",
                name = "07. TOKYO CYBER NIGHT",
                category = PresetCategory.NIGHT_NEON,
                description = "Deep obsidian shadows, electric cyan and magenta split tone, subtle neon bloom.",
                shadowHex = 0xFF071A26,
                midtoneHex = 0xFF287C8F,
                highlightHex = 0xFFE35DB2,
                tone = mapOf(
                    CCParamKeys.EXPOSURE to -0.05f,
                    CCParamKeys.CONTRAST to 0.30f,
                    CCParamKeys.HIGHLIGHTS to 0.08f,
                    CCParamKeys.SHADOWS to -0.24f
                ),
                curveOverrides = mapOf(
                    CCParamKeys.CURVE_M0 to 0.00f,
                    CCParamKeys.CURVE_M1 to 0.18f,
                    CCParamKeys.CURVE_M2 to 0.49f,
                    CCParamKeys.CURVE_M3 to 0.80f,
                    CCParamKeys.CURVE_B1 to 0.28f,
                    CCParamKeys.CURVE_R3 to 0.84f
                ),
                color = mapOf(
                    CCParamKeys.SATURATION to 0.20f,
                    CCParamKeys.VIBRANCE to 0.28f,
                    CCParamKeys.TEMPERATURE to -0.24f,
                    CCParamKeys.TINT to 0.26f,
                    CCParamKeys.SHADOW_HUE to 0.51f,
                    CCParamKeys.SHADOW_SAT to 0.52f,
                    CCParamKeys.HIGHLIGHT_HUE to 0.86f,
                    CCParamKeys.HIGHLIGHT_SAT to 0.42f
                ),
                optics = mapOf(
                    CCParamKeys.HALATION_THRESHOLD to 0.76f,
                    CCParamKeys.HALATION_INTENSITY to 0.46f,
                    CCParamKeys.VIGNETTE_RADIUS to 0.72f,
                    CCParamKeys.VIGNETTE_SOFTNESS to 0.36f,
                    CCParamKeys.FILM_GRAIN to 0.20f
                ),
                lutId = CubeLutParser.BUILTIN_TOKYO_800T,
                lutName = "TOKYO NEON 800T",
                lutIntensity = 0.55f
            ),

            // 08. KODACHROME 64
            buildFactoryPreset(
                id = "factory_08_kodachrome_64",
                name = "08. KODACHROME 64",
                category = PresetCategory.FILM_STOCK,
                description = "Rich nostalgic reds and yellows, deep slide-film shadows, warm golden midtones.",
                shadowHex = 0xFF1F1612,
                midtoneHex = 0xFFB85C3A,
                highlightHex = 0xFFF2D492,
                tone = mapOf(
                    CCParamKeys.EXPOSURE to 0.0f,
                    CCParamKeys.CONTRAST to 0.28f,
                    CCParamKeys.HIGHLIGHTS to -0.10f,
                    CCParamKeys.SHADOWS to -0.24f
                ),
                curveOverrides = mapOf(
                    CCParamKeys.CURVE_M0 to 0.01f,
                    CCParamKeys.CURVE_M1 to 0.20f,
                    CCParamKeys.CURVE_M2 to 0.51f,
                    CCParamKeys.CURVE_M3 to 0.79f,
                    CCParamKeys.CURVE_R2 to 0.55f,
                    CCParamKeys.CURVE_R3 to 0.82f,
                    CCParamKeys.CURVE_B3 to 0.71f
                ),
                color = mapOf(
                    CCParamKeys.SATURATION to 0.14f,
                    CCParamKeys.VIBRANCE to 0.22f,
                    CCParamKeys.TEMPERATURE to 0.16f,
                    CCParamKeys.TINT to 0.04f,
                    CCParamKeys.SHADOW_HUE to 0.06f,
                    CCParamKeys.SHADOW_SAT to 0.14f,
                    CCParamKeys.HIGHLIGHT_HUE to 0.12f,
                    CCParamKeys.HIGHLIGHT_SAT to 0.20f
                ),
                optics = mapOf(
                    CCParamKeys.HALATION_THRESHOLD to 0.84f,
                    CCParamKeys.HALATION_INTENSITY to 0.10f,
                    CCParamKeys.VIGNETTE_RADIUS to 0.76f,
                    CCParamKeys.VIGNETTE_SOFTNESS to 0.36f,
                    CCParamKeys.FILM_GRAIN to 0.16f
                )
            ),

            // 09. LEICA MONOCHROM
            buildFactoryPreset(
                id = "factory_09_leica_monochrom",
                name = "09. LEICA MONOCHROM",
                category = PresetCategory.NOIR_BW,
                description = "Pure zero-saturation tonal range with smooth midtone separation and zero artificial grain.",
                shadowHex = 0xFF141416,
                midtoneHex = 0xFF7A7A7E,
                highlightHex = 0xFFFAFAFC,
                tone = mapOf(
                    CCParamKeys.EXPOSURE to 0.04f,
                    CCParamKeys.CONTRAST to 0.18f,
                    CCParamKeys.HIGHLIGHTS to -0.12f,
                    CCParamKeys.SHADOWS to 0.08f
                ),
                curveOverrides = mapOf(
                    CCParamKeys.CURVE_M0 to 0.01f,
                    CCParamKeys.CURVE_M1 to 0.23f,
                    CCParamKeys.CURVE_M2 to 0.52f,
                    CCParamKeys.CURVE_M3 to 0.78f,
                    CCParamKeys.CURVE_M4 to 0.99f
                ),
                color = mapOf(
                    CCParamKeys.SATURATION to -1.0f,
                    CCParamKeys.VIBRANCE to 0.0f,
                    CCParamKeys.TEMPERATURE to 0.0f,
                    CCParamKeys.TINT to 0.0f,
                    CCParamKeys.SHADOW_HUE to 0.58f,
                    CCParamKeys.SHADOW_SAT to 0.0f,
                    CCParamKeys.HIGHLIGHT_HUE to 0.11f,
                    CCParamKeys.HIGHLIGHT_SAT to 0.0f
                ),
                optics = mapOf(
                    CCParamKeys.HALATION_THRESHOLD to 0.88f,
                    CCParamKeys.HALATION_INTENSITY to 0.0f,
                    CCParamKeys.VIGNETTE_RADIUS to 0.86f,
                    CCParamKeys.VIGNETTE_SOFTNESS to 0.45f,
                    CCParamKeys.FILM_GRAIN to 0.0f
                ),
                lutId = CubeLutParser.BUILTIN_MONO_400,
                lutName = "PIXI MONO 400",
                lutIntensity = 0.35f
            ),

            // 10. GOLDEN HOUR HAZE
            buildFactoryPreset(
                id = "factory_10_golden_hour_haze",
                name = "10. GOLDEN HOUR HAZE",
                category = PresetCategory.CINEMA,
                description = "Low-contrast lifted blacks, warm amber tint, soft sunlit halation glow.",
                shadowHex = 0xFF3A2B1F,
                midtoneHex = 0xFFD19A5E,
                highlightHex = 0xFFFCE2B0,
                tone = mapOf(
                    CCParamKeys.EXPOSURE to 0.12f,
                    CCParamKeys.CONTRAST to -0.18f,
                    CCParamKeys.HIGHLIGHTS to -0.22f,
                    CCParamKeys.SHADOWS to 0.26f
                ),
                curveOverrides = mapOf(
                    CCParamKeys.CURVE_M0 to 0.08f,
                    CCParamKeys.CURVE_M1 to 0.31f,
                    CCParamKeys.CURVE_M2 to 0.53f,
                    CCParamKeys.CURVE_M3 to 0.76f,
                    CCParamKeys.CURVE_M4 to 0.94f,
                    CCParamKeys.CURVE_R2 to 0.55f,
                    CCParamKeys.CURVE_B2 to 0.44f
                ),
                color = mapOf(
                    CCParamKeys.SATURATION to 0.08f,
                    CCParamKeys.VIBRANCE to 0.16f,
                    CCParamKeys.TEMPERATURE to 0.34f,
                    CCParamKeys.TINT to 0.08f,
                    CCParamKeys.SHADOW_HUE to 0.10f,
                    CCParamKeys.SHADOW_SAT to 0.24f,
                    CCParamKeys.HIGHLIGHT_HUE to 0.12f,
                    CCParamKeys.HIGHLIGHT_SAT to 0.34f
                ),
                optics = mapOf(
                    CCParamKeys.HALATION_THRESHOLD to 0.72f,
                    CCParamKeys.HALATION_INTENSITY to 0.52f,
                    CCParamKeys.VIGNETTE_RADIUS to 0.80f,
                    CCParamKeys.VIGNETTE_SOFTNESS to 0.45f,
                    CCParamKeys.FILM_GRAIN to 0.12f
                ),
                lutId = CubeLutParser.BUILTIN_DESERT_AMBER,
                lutName = "DESERT AMBER LOG",
                lutIntensity = 0.40f
            ),

            // 11. AGFA VISTA 400
            buildFactoryPreset(
                id = "factory_11_agfa_vista_400",
                name = "11. AGFA VISTA 400",
                category = PresetCategory.FILM_STOCK,
                description = "Punchy reds and vibrant emerald greens, crisp consumer-film contrast.",
                shadowHex = 0xFF15261E,
                midtoneHex = 0xFF4F9D69,
                highlightHex = 0xFFF2C8B6,
                tone = mapOf(
                    CCParamKeys.EXPOSURE to 0.05f,
                    CCParamKeys.CONTRAST to 0.24f,
                    CCParamKeys.HIGHLIGHTS to -0.08f,
                    CCParamKeys.SHADOWS to -0.06f
                ),
                curveOverrides = mapOf(
                    CCParamKeys.CURVE_M0 to 0.02f,
                    CCParamKeys.CURVE_M1 to 0.21f,
                    CCParamKeys.CURVE_M2 to 0.51f,
                    CCParamKeys.CURVE_M3 to 0.79f,
                    CCParamKeys.CURVE_M4 to 0.97f,
                    CCParamKeys.CURVE_R2 to 0.54f,
                    CCParamKeys.CURVE_G2 to 0.53f,
                    CCParamKeys.CURVE_B2 to 0.47f
                ),
                color = mapOf(
                    CCParamKeys.SATURATION to 0.20f,
                    CCParamKeys.VIBRANCE to 0.24f,
                    CCParamKeys.TEMPERATURE to 0.04f,
                    CCParamKeys.TINT to -0.08f,
                    CCParamKeys.SHADOW_HUE to 0.42f,
                    CCParamKeys.SHADOW_SAT to 0.16f,
                    CCParamKeys.HIGHLIGHT_HUE to 0.04f,
                    CCParamKeys.HIGHLIGHT_SAT to 0.14f
                ),
                optics = mapOf(
                    CCParamKeys.HALATION_THRESHOLD to 0.84f,
                    CCParamKeys.HALATION_INTENSITY to 0.10f,
                    CCParamKeys.VIGNETTE_RADIUS to 0.78f,
                    CCParamKeys.VIGNETTE_SOFTNESS to 0.38f,
                    CCParamKeys.FILM_GRAIN to 0.26f
                )
            ),

            // 12. LOG-C FLAT BASE
            buildFactoryPreset(
                id = "factory_12_log_c_flat_base",
                name = "12. LOG-C FLAT BASE",
                category = PresetCategory.CINEMA,
                description = "Low-contrast, wide dynamic range log base curve for maximum post-grading headroom.",
                shadowHex = 0xFF33363B,
                midtoneHex = 0xFF7B7F85,
                highlightHex = 0xFFCDD1D6,
                tone = mapOf(
                    CCParamKeys.EXPOSURE to 0.0f,
                    CCParamKeys.CONTRAST to -0.38f,
                    CCParamKeys.HIGHLIGHTS to -0.45f,
                    CCParamKeys.SHADOWS to 0.42f
                ),
                curveOverrides = mapOf(
                    CCParamKeys.CURVE_M0 to 0.09f,
                    CCParamKeys.CURVE_M1 to 0.33f,
                    CCParamKeys.CURVE_M2 to 0.50f,
                    CCParamKeys.CURVE_M3 to 0.68f,
                    CCParamKeys.CURVE_M4 to 0.89f
                ),
                color = mapOf(
                    CCParamKeys.SATURATION to -0.28f,
                    CCParamKeys.VIBRANCE to -0.10f,
                    CCParamKeys.TEMPERATURE to 0.0f,
                    CCParamKeys.TINT to 0.0f,
                    CCParamKeys.SHADOW_HUE to 0.58f,
                    CCParamKeys.SHADOW_SAT to 0.0f,
                    CCParamKeys.HIGHLIGHT_HUE to 0.11f,
                    CCParamKeys.HIGHLIGHT_SAT to 0.0f
                ),
                optics = mapOf(
                    CCParamKeys.HALATION_THRESHOLD to 0.88f,
                    CCParamKeys.HALATION_INTENSITY to 0.0f,
                    CCParamKeys.VIGNETTE_RADIUS to 1.0f,
                    CCParamKeys.VIGNETTE_SOFTNESS to 0.35f,
                    CCParamKeys.FILM_GRAIN to 0.0f
                )
            )
        )
    }

    private fun buildFactoryPreset(
        id: String,
        name: String,
        category: PresetCategory,
        description: String,
        shadowHex: Long,
        midtoneHex: Long,
        highlightHex: Long,
        tone: Map<String, Float>,
        curveOverrides: Map<String, Float>,
        color: Map<String, Float>,
        optics: Map<String, Float>,
        lutId: String? = null,
        lutName: String? = null,
        lutIntensity: Float = 0.0f
    ): PixiPreset {
        val layers = listOf(
            CCLayer(
                id = DefaultCCLayers.ID_TONE,
                type = CCLayerType.TONE_EXPOSURE,
                name = "Tone & Exposure",
                enabled = true,
                opacity = 1.0f,
                params = tone
            ),
            CCLayer(
                id = DefaultCCLayers.ID_CURVE,
                type = CCLayerType.RGB_TONE_CURVE,
                name = "RGB Tone Curve",
                enabled = true,
                opacity = 1.0f,
                params = DefaultCCLayers.defaultCurveParams() + curveOverrides
            ),
            CCLayer(
                id = DefaultCCLayers.ID_COLOR,
                type = CCLayerType.COLOR_SPLIT_TONE,
                name = "Color & Split Tone",
                enabled = true,
                opacity = 1.0f,
                params = color
            ),
            CCLayer(
                id = DefaultCCLayers.ID_OPTICS,
                type = CCLayerType.CINEMA_OPTICS,
                name = "Cinema Optics",
                enabled = true,
                opacity = 1.0f,
                params = optics
            ),
            CCLayer(
                id = DefaultCCLayers.ID_LUT,
                type = CCLayerType.LUT_3D,
                name = "3D LUT Layer",
                enabled = lutId != null,
                opacity = 1.0f,
                params = mapOf(CCParamKeys.LUT_INTENSITY to if (lutId != null) lutIntensity else 0.85f)
            )
        )

        return PixiPreset(
            id = id,
            name = name,
            createdAtEpochMs = 0L,
            layers = layers,
            activeLutId = lutId,
            activeLutName = lutName,
            activeLutPath = null,
            category = category,
            isFactory = true,
            description = description,
            previewShadowHex = shadowHex,
            previewMidtoneHex = midtoneHex,
            previewHighlightHex = highlightHex
        )
    }

    /**
     * Computes active optical/grading feature badges (`CURVE`, `SPLIT`, `HALATION`, `GRAIN`, `LUT`)
     * directly from a preset's 5-layer stack for instant visual scanning on preset cards.
     */
    fun computeLayerBadges(layers: List<CCLayer>, activeLutId: String?): List<String> {
        val badges = mutableListOf<String>()

        val curveLayer = layers.firstOrNull { it.type == CCLayerType.RGB_TONE_CURVE && it.enabled && it.opacity > 0.01f }
        if (curveLayer != null) {
            val defaults = DefaultCCLayers.defaultCurveParams()
            val hasCurveEdit = defaults.any { (k, defVal) ->
                abs(curveLayer.param(k, defVal) - defVal) > 0.012f
            }
            if (hasCurveEdit) badges.add("CURVE")
        }

        val colorLayer = layers.firstOrNull { it.type == CCLayerType.COLOR_SPLIT_TONE && it.enabled && it.opacity > 0.01f }
        if (colorLayer != null) {
            val sSat = colorLayer.param(CCParamKeys.SHADOW_SAT, 0f)
            val hSat = colorLayer.param(CCParamKeys.HIGHLIGHT_SAT, 0f)
            if (sSat > 0.05f || hSat > 0.05f) {
                badges.add("SPLIT")
            } else if (colorLayer.param(CCParamKeys.SATURATION, 0f) <= -0.92f) {
                badges.add("MONO")
            }
        }

        val opticsLayer = layers.firstOrNull { it.type == CCLayerType.CINEMA_OPTICS && it.enabled && it.opacity > 0.01f }
        if (opticsLayer != null) {
            if (opticsLayer.param(CCParamKeys.HALATION_INTENSITY, 0f) > 0.05f) {
                badges.add("HALATION")
            }
            if (opticsLayer.param(CCParamKeys.FILM_GRAIN, 0f) > 0.05f) {
                badges.add("GRAIN")
            }
        }

        val lutLayer = layers.firstOrNull { it.type == CCLayerType.LUT_3D && it.enabled && it.opacity > 0.01f }
        if (activeLutId != null && lutLayer != null && lutLayer.param(CCParamKeys.LUT_INTENSITY, 0.85f) > 0.05f) {
            badges.add("LUT")
        }

        return badges.ifEmpty { listOf("TONE") }
    }

    /**
     * Synthesizes a calibrated 3-stop tonal swatch (Shadow / Midtone / Highlight ARGB Longs)
     * for custom user presets directly from their live CC layer stack so every saved preset
     * renders an authentic preview bar on its card.
     */
    fun derivePreviewSwatch(layers: List<CCLayer>): Triple<Long, Long, Long> {
        val tone = layers.firstOrNull { it.type == CCLayerType.TONE_EXPOSURE && it.enabled }
        val curve = layers.firstOrNull { it.type == CCLayerType.RGB_TONE_CURVE && it.enabled }
        val color = layers.firstOrNull { it.type == CCLayerType.COLOR_SPLIT_TONE && it.enabled }

        val contrast = tone?.param(CCParamKeys.CONTRAST, 0f) ?: 0f
        val shadows = tone?.param(CCParamKeys.SHADOWS, 0f) ?: 0f
        val highlights = tone?.param(CCParamKeys.HIGHLIGHTS, 0f) ?: 0f

        val m0 = curve?.param(CCParamKeys.CURVE_M0, 0f) ?: 0f
        val m2 = curve?.param(CCParamKeys.CURVE_M2, 0.5f) ?: 0.5f
        val m4 = curve?.param(CCParamKeys.CURVE_M4, 1f) ?: 1f

        val sat = ((color?.param(CCParamKeys.SATURATION, 0f) ?: 0f) + 1f).coerceIn(0f, 1.8f)
        val temp = color?.param(CCParamKeys.TEMPERATURE, 0f) ?: 0f
        val tint = color?.param(CCParamKeys.TINT, 0f) ?: 0f
        val shHue = color?.param(CCParamKeys.SHADOW_HUE, 0.58f) ?: 0.58f
        val shSat = color?.param(CCParamKeys.SHADOW_SAT, 0f) ?: 0f
        val hiHue = color?.param(CCParamKeys.HIGHLIGHT_HUE, 0.11f) ?: 0.11f
        val hiSat = color?.param(CCParamKeys.HIGHLIGHT_SAT, 0f) ?: 0f

        val baseShadowLuma = (0.12f + m0 * 0.7f + shadows * 0.10f - contrast * 0.06f).coerceIn(0.03f, 0.34f)
        val baseMidLuma = (m2 + (shadows + highlights) * 0.04f).coerceIn(0.28f, 0.72f)
        val baseHighLuma = (0.86f * m4 + highlights * 0.08f + contrast * 0.05f).coerceIn(0.66f, 0.98f)

        val shadowColor = tintSwatch(baseShadowLuma, temp * 0.6f, tint * 0.5f, shHue, shSat * 0.75f, sat)
        val midColor = tintSwatch(baseMidLuma, temp, tint, (shHue + hiHue) * 0.5f, (shSat + hiSat) * 0.25f, sat)
        val highColor = tintSwatch(baseHighLuma, temp * 0.8f, tint * 0.4f, hiHue, hiSat * 0.75f, sat)

        return Triple(shadowColor, midColor, highColor)
    }

    private fun tintSwatch(
        luma: Float,
        temp: Float,
        tint: Float,
        splitHue: Float,
        splitSat: Float,
        globalSat: Float
    ): Long {
        val (hr, hg, hb) = hueToRgb(splitHue)
        var r = luma + temp * 0.18f + tint * 0.08f + (hr - 0.5f) * splitSat * 0.45f
        var g = luma + temp * 0.02f - tint * 0.12f + (hg - 0.5f) * splitSat * 0.45f
        var b = luma - temp * 0.18f + tint * 0.08f + (hb - 0.5f) * splitSat * 0.45f

        val gray = 0.2126f * r + 0.7152f * g + 0.0722f * b
        r = (gray + (r - gray) * globalSat).coerceIn(0f, 1f)
        g = (gray + (g - gray) * globalSat).coerceIn(0f, 1f)
        b = (gray + (b - gray) * globalSat).coerceIn(0f, 1f)

        val ri = (r * 255f).roundToInt().coerceIn(0, 255)
        val gi = (g * 255f).roundToInt().coerceIn(0, 255)
        val bi = (b * 255f).roundToInt().coerceIn(0, 255)
        return (0xFFL shl 24) or (ri.toLong() shl 16) or (gi.toLong() shl 8) or bi.toLong()
    }

    private fun hueToRgb(h: Float): Triple<Float, Float, Float> {
        val p = ((h % 1f) + 1f) % 1f
        val r = (abs(p * 6f - 3f) - 1f).coerceIn(0f, 1f)
        val g = (2f - abs(p * 6f - 2f)).coerceIn(0f, 1f)
        val b = (2f - abs(p * 6f - 4f)).coerceIn(0f, 1f)
        return Triple(r, g, b)
    }
}
