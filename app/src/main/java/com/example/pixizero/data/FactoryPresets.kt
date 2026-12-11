package com.example.pixizero.data

import com.example.pixizero.gl.CubeLutParser
import com.example.pixizero.state.CCLayer
import com.example.pixizero.state.CCLayerType
import com.example.pixizero.state.CCParamKeys
import com.example.pixizero.state.CameraState
import com.example.pixizero.state.DefaultCCLayers
import com.example.pixizero.state.PixiPreset
import com.example.pixizero.state.PresetCategory
import kotlin.math.abs

/**
 * 52 Curated Offline Cinema, Film Stock, Portrait, Street, Monochrome & Night Presets
 * plus the neutral "Original" unprocessed reset preset.
 *
 * Every preset uses clean authentic titles (zero numeric or slash prefixes) and mathematically
 * distinct multi-layer CC, RGB Tone Curve, Cinema Optics, and offline 3D LUT parameters.
 */
object FactoryPresets {

    private const val FACTORY_EPOCH_MS = 1_735_689_600_000L

    fun noneOriginalPreset(): PixiPreset = PixiPreset(
        id = CameraState.NONE_PRESET_ID,
        name = "Original",
        createdAtEpochMs = FACTORY_EPOCH_MS,
        layers = DefaultCCLayers.createDefaults(),
        activeLutId = null,
        activeLutName = null,
        activeLutPath = null,
        category = PresetCategory.CUSTOM,
        isFactory = true,
        description = "Unprocessed sensor output with all color layers and LUTs cleared.",
        previewShadowHex = 0xFF141416,
        previewMidtoneHex = 0xFF6E6E73,
        previewHighlightHex = 0xFFE8E8EC
    )

    val all: List<PixiPreset> = listOf(
        // =====================================================================
        // FILM STOCK (12)
        // =====================================================================
        preset(
            id = "factory_film_kodak_portra_400",
            name = "Kodak Portra 400",
            category = PresetCategory.FILM_STOCK,
            description = "Warm golden skin tones, creamy highlight rolloff, and airy shadow latitude.",
            shadowHex = 0xFF2A221C, midtoneHex = 0xFFC89B74, highlightHex = 0xFFF7E4CC,
            exposure = 0.14f, contrast = -0.06f, highlights = -0.26f, shadows = 0.24f, fade = 0.12f, clarity = -0.06f,
            curveMaster = curve(0.03f, 0.27f, 0.52f, 0.77f, 0.96f),
            curveRed = curve(0.01f, 0.26f, 0.52f, 0.78f, 1.00f),
            curveBlue = curve(0.02f, 0.24f, 0.48f, 0.72f, 0.94f),
            saturation = 0.08f, vibrance = 0.14f, temperature = 0.16f, tint = 0.05f,
            shadowHue = 0.10f, shadowSat = 0.12f, highlightHue = 0.11f, highlightSat = 0.18f,
            halationIntensity = 0.14f, halationThreshold = 0.84f, vignetteRadius = 0.84f, vignetteSoftness = 0.36f, filmGrain = 0.18f,
            lutId = CubeLutParser.BUILTIN_PORTRA_WARM, lutName = "Kodak Portra Warm", lutIntensity = 0.60f
        ),
        preset(
            id = "factory_film_kodak_portra_800",
            name = "Kodak Portra 800",
            category = PresetCategory.FILM_STOCK,
            description = "Richer high-speed portrait negative with pronounced warmth, grain, and golden glow.",
            shadowHex = 0xFF281E1A, midtoneHex = 0xFFD49262, highlightHex = 0xFFFFDFB8,
            exposure = 0.18f, contrast = 0.08f, highlights = -0.20f, shadows = 0.16f, fade = 0.08f, clarity = 0.04f,
            curveMaster = curve(0.02f, 0.25f, 0.52f, 0.78f, 0.97f),
            curveRed = curve(0.02f, 0.27f, 0.54f, 0.79f, 1.00f),
            curveBlue = curve(0.03f, 0.24f, 0.47f, 0.71f, 0.93f),
            saturation = 0.18f, vibrance = 0.20f, temperature = 0.22f, tint = 0.06f,
            shadowHue = 0.56f, shadowSat = 0.10f, highlightHue = 0.10f, highlightSat = 0.24f,
            halationIntensity = 0.24f, halationThreshold = 0.80f, vignetteRadius = 0.78f, vignetteSoftness = 0.34f, filmGrain = 0.32f,
            lutId = CubeLutParser.BUILTIN_PORTRA_WARM, lutName = "Kodak Portra Warm", lutIntensity = 0.78f
        ),
        preset(
            id = "factory_film_kodak_gold_200",
            name = "Kodak Gold 200",
            category = PresetCategory.FILM_STOCK,
            description = "Sunlit nostalgic consumer stock with honey amber midtones and lively reds.",
            shadowHex = 0xFF2D2114, midtoneHex = 0xFFD89A46, highlightHex = 0xFFFFE4A8,
            exposure = 0.10f, contrast = 0.14f, highlights = -0.14f, shadows = 0.10f, fade = 0.06f, clarity = 0.08f,
            curveMaster = curve(0.02f, 0.24f, 0.51f, 0.77f, 0.97f),
            curveRed = curve(0.01f, 0.27f, 0.54f, 0.79f, 1.00f),
            curveBlue = curve(0.00f, 0.22f, 0.46f, 0.70f, 0.91f),
            saturation = 0.22f, vibrance = 0.18f, temperature = 0.28f, tint = 0.02f,
            shadowHue = 0.09f, shadowSat = 0.16f, highlightHue = 0.12f, highlightSat = 0.24f,
            halationIntensity = 0.16f, halationThreshold = 0.82f, vignetteRadius = 0.80f, vignetteSoftness = 0.34f, filmGrain = 0.24f,
            lutId = CubeLutParser.BUILTIN_KODAK_GOLD_200, lutName = "Kodak Gold 200", lutIntensity = 0.82f
        ),
        preset(
            id = "factory_film_kodak_ektar_100",
            name = "Kodak Ektar 100",
            category = PresetCategory.FILM_STOCK,
            description = "Ultra-fine grain negative with punchy saturation, crisp detail, and deep cobalt skies.",
            shadowHex = 0xFF102238, midtoneHex = 0xFFC2463A, highlightHex = 0xFFFFE8D0,
            exposure = 0.04f, contrast = 0.28f, highlights = -0.12f, shadows = -0.06f, fade = 0.0f, clarity = 0.24f, sharpness = 0.24f,
            curveMaster = curve(0.00f, 0.20f, 0.51f, 0.80f, 1.00f),
            saturation = 0.32f, vibrance = 0.24f, temperature = 0.08f, tint = 0.04f,
            shadowHue = 0.60f, shadowSat = 0.16f, highlightHue = 0.08f, highlightSat = 0.14f,
            vignetteRadius = 0.84f, vignetteSoftness = 0.32f, filmGrain = 0.08f,
            lutId = CubeLutParser.BUILTIN_EKTAR_100, lutName = "Kodak Ektar 100", lutIntensity = 0.85f
        ),
        preset(
            id = "factory_film_kodachrome_64",
            name = "Kodachrome 64",
            category = PresetCategory.FILM_STOCK,
            description = "Iconic archival slide film with deep rich reds, warm bronze whites, and firm blacks.",
            shadowHex = 0xFF181414, midtoneHex = 0xFFB04A38, highlightHex = 0xFFF5E2C4,
            exposure = 0.02f, contrast = 0.34f, highlights = -0.18f, shadows = -0.16f, fade = 0.02f, clarity = 0.20f, sharpness = 0.18f,
            curveMaster = curve(0.00f, 0.19f, 0.50f, 0.79f, 0.98f),
            curveRed = curve(0.00f, 0.23f, 0.54f, 0.81f, 1.00f),
            curveGreen = curve(0.00f, 0.23f, 0.49f, 0.75f, 0.97f),
            curveBlue = curve(0.01f, 0.22f, 0.46f, 0.72f, 0.92f),
            saturation = 0.16f, vibrance = 0.12f, temperature = 0.14f, tint = -0.02f,
            shadowHue = 0.58f, shadowSat = 0.12f, highlightHue = 0.10f, highlightSat = 0.20f,
            vignetteRadius = 0.74f, vignetteSoftness = 0.30f, filmGrain = 0.16f,
            lutId = CubeLutParser.BUILTIN_KODAK_2383, lutName = "Kodak 2383 Print", lutIntensity = 0.55f
        ),
        preset(
            id = "factory_film_cinestill_800t",
            name = "Cinestill 800T",
            category = PresetCategory.FILM_STOCK,
            description = "Remjet-removed tungsten motion stock with cool cyan shadows and red highlight halation.",
            shadowHex = 0xFF0A2434, midtoneHex = 0xFF3E788E, highlightHex = 0xFFFF8868,
            exposure = 0.06f, contrast = 0.20f, highlights = -0.14f, shadows = 0.06f, fade = 0.04f, clarity = 0.14f,
            curveMaster = curve(0.01f, 0.22f, 0.50f, 0.78f, 0.98f),
            curveBlue = curve(0.04f, 0.29f, 0.54f, 0.77f, 0.97f),
            saturation = 0.14f, vibrance = 0.22f, temperature = -0.26f, tint = -0.04f,
            shadowHue = 0.55f, shadowSat = 0.34f, highlightHue = 0.04f, highlightSat = 0.26f,
            halationIntensity = 0.58f, halationThreshold = 0.72f, vignetteRadius = 0.72f, vignetteSoftness = 0.36f, filmGrain = 0.28f,
            lutId = CubeLutParser.BUILTIN_TOKYO_800T, lutName = "Cinestill 800T", lutIntensity = 0.85f
        ),
        preset(
            id = "factory_film_cinestill_50d",
            name = "Cinestill 50D",
            category = PresetCategory.FILM_STOCK,
            description = "Fine-grain daylight motion stock with smooth latitude and gentle warm bloom.",
            shadowHex = 0xFF1E2228, midtoneHex = 0xFFB89476, highlightHex = 0xFFFFECD6,
            exposure = 0.10f, contrast = 0.10f, highlights = -0.24f, shadows = 0.18f, fade = 0.05f, clarity = 0.06f,
            curveMaster = curve(0.02f, 0.25f, 0.51f, 0.76f, 0.96f),
            saturation = 0.10f, vibrance = 0.16f, temperature = 0.12f, tint = 0.02f,
            shadowHue = 0.58f, shadowSat = 0.12f, highlightHue = 0.10f, highlightSat = 0.18f,
            halationIntensity = 0.34f, halationThreshold = 0.78f, vignetteRadius = 0.82f, vignetteSoftness = 0.34f, filmGrain = 0.12f,
            lutId = CubeLutParser.BUILTIN_CINESTILL_50D, lutName = "Cinestill 50D", lutIntensity = 0.82f
        ),
        preset(
            id = "factory_film_fuji_classic_chrome",
            name = "Fuji Classic Chrome",
            category = PresetCategory.FILM_STOCK,
            description = "Documentary film simulation with subdued saturation, deep shadows, and slate blues.",
            shadowHex = 0xFF1A2024, midtoneHex = 0xFF6B7778, highlightHex = 0xFFE4E0D4,
            exposure = -0.02f, contrast = 0.22f, highlights = -0.18f, shadows = -0.14f, fade = 0.07f, clarity = 0.16f,
            curveMaster = curve(0.02f, 0.20f, 0.49f, 0.76f, 0.95f),
            saturation = -0.22f, vibrance = 0.08f, temperature = -0.06f, tint = -0.04f,
            shadowHue = 0.54f, shadowSat = 0.18f, highlightHue = 0.12f, highlightSat = 0.10f,
            vignetteRadius = 0.78f, vignetteSoftness = 0.34f, filmGrain = 0.20f,
            lutId = CubeLutParser.BUILTIN_FUJI_ETERNA, lutName = "Fuji Eterna 250D", lutIntensity = 0.70f
        ),
        preset(
            id = "factory_film_fuji_velvia_50",
            name = "Fuji Velvia 50",
            category = PresetCategory.FILM_STOCK,
            description = "High-chroma landscape reversal slide with emerald greens and dramatic cobalt skies.",
            shadowHex = 0xFF0E2822, midtoneHex = 0xFF288C68, highlightHex = 0xFFFFE4AE,
            exposure = 0.04f, contrast = 0.30f, highlights = -0.14f, shadows = -0.10f, fade = 0.0f, clarity = 0.26f, sharpness = 0.22f,
            curveMaster = curve(0.00f, 0.19f, 0.51f, 0.80f, 1.00f),
            saturation = 0.34f, vibrance = 0.28f, temperature = 0.04f, tint = 0.04f,
            shadowHue = 0.58f, shadowSat = 0.14f, highlightHue = 0.11f, highlightSat = 0.12f,
            vignetteRadius = 0.84f, vignetteSoftness = 0.32f, filmGrain = 0.10f,
            lutId = CubeLutParser.BUILTIN_VELVIA_50, lutName = "Fuji Velvia 50", lutIntensity = 0.85f
        ),
        preset(
            id = "factory_film_fuji_superia_400",
            name = "Fuji Superia 400",
            category = PresetCategory.FILM_STOCK,
            description = "Everyday street color negative featuring signature jade-green shadows and crisp pop.",
            shadowHex = 0xFF142822, midtoneHex = 0xFF568A76, highlightHex = 0xFFF2E2D8,
            exposure = 0.06f, contrast = 0.16f, highlights = -0.16f, shadows = 0.10f, fade = 0.06f, clarity = 0.10f,
            curveMaster = curve(0.02f, 0.23f, 0.50f, 0.77f, 0.97f),
            curveGreen = curve(0.03f, 0.27f, 0.51f, 0.76f, 0.98f),
            saturation = 0.12f, vibrance = 0.16f, temperature = -0.04f, tint = -0.10f,
            shadowHue = 0.42f, shadowSat = 0.22f, highlightHue = 0.94f, highlightSat = 0.12f,
            halationIntensity = 0.14f, halationThreshold = 0.84f, vignetteRadius = 0.78f, vignetteSoftness = 0.34f, filmGrain = 0.28f,
            lutId = CubeLutParser.BUILTIN_SUPERIA_400, lutName = "Fuji Superia 400", lutIntensity = 0.82f
        ),
        preset(
            id = "factory_film_agfa_vista_400",
            name = "Agfa Vista 400",
            category = PresetCategory.FILM_STOCK,
            description = "Vibrant European street film with cherry-red punch, cool shadows, and soft contrast.",
            shadowHex = 0xFF1C202E, midtoneHex = 0xFFD4524C, highlightHex = 0xFFFFEBD6,
            exposure = 0.08f, contrast = 0.14f, highlights = -0.18f, shadows = 0.14f, fade = 0.08f, clarity = 0.08f,
            curveMaster = curve(0.02f, 0.24f, 0.51f, 0.77f, 0.96f),
            curveRed = curve(0.01f, 0.26f, 0.54f, 0.81f, 1.00f),
            curveGreen = curve(0.01f, 0.24f, 0.49f, 0.74f, 0.96f),
            saturation = 0.24f, vibrance = 0.18f, temperature = 0.06f, tint = 0.08f,
            shadowHue = 0.62f, shadowSat = 0.16f, highlightHue = 0.06f, highlightSat = 0.16f,
            vignetteRadius = 0.80f, vignetteSoftness = 0.34f, filmGrain = 0.26f,
            lutId = CubeLutParser.BUILTIN_KODAK_GOLD_200, lutName = "Kodak Gold 200", lutIntensity = 0.48f
        ),
        preset(
            id = "factory_film_lomography_800",
            name = "Lomography 800",
            category = PresetCategory.FILM_STOCK,
            description = "Playful high-ISO color film with saturated cobalt shadows, rose highlights, and bold grain.",
            shadowHex = 0xFF161C40, midtoneHex = 0xFFB85492, highlightHex = 0xFFFFD8A8,
            exposure = 0.12f, contrast = 0.22f, highlights = -0.10f, shadows = 0.08f, fade = 0.05f, clarity = 0.10f,
            curveMaster = curve(0.02f, 0.23f, 0.51f, 0.79f, 0.98f),
            saturation = 0.28f, vibrance = 0.22f, temperature = 0.04f, tint = 0.14f,
            shadowHue = 0.65f, shadowSat = 0.26f, highlightHue = 0.92f, highlightSat = 0.20f,
            halationIntensity = 0.26f, halationThreshold = 0.78f, vignetteRadius = 0.68f, vignetteSoftness = 0.38f, filmGrain = 0.36f,
            lutId = CubeLutParser.BUILTIN_LOMO_800, lutName = "Lomography 800", lutIntensity = 0.84f
        ),

        // =====================================================================
        // CINEMA & ANAMORPHIC (12)
        // =====================================================================
        preset(
            id = "factory_cinema_teal_orange",
            name = "Teal & Orange",
            category = PresetCategory.CINEMA,
            description = "Blockbuster 2383 theatrical color separation with deep teal shadows and warm skin highlights.",
            shadowHex = 0xFF0A2A34, midtoneHex = 0xFF3E6E78, highlightHex = 0xFFF2AA64,
            exposure = 0.05f, contrast = 0.26f, highlights = -0.22f, shadows = 0.08f, fade = 0.04f, clarity = 0.16f,
            curveMaster = curve(0.01f, 0.21f, 0.50f, 0.78f, 0.98f),
            saturation = 0.12f, vibrance = 0.18f, temperature = 0.06f, tint = -0.04f,
            shadowHue = 0.53f, shadowSat = 0.38f, highlightHue = 0.09f, highlightSat = 0.32f,
            halationIntensity = 0.22f, halationThreshold = 0.80f, vignetteRadius = 0.74f, vignetteSoftness = 0.34f, filmGrain = 0.18f,
            lutId = CubeLutParser.BUILTIN_KODAK_2383, lutName = "Kodak 2383 Print", lutIntensity = 0.88f
        ),
        preset(
            id = "factory_cinema_bleach_bypass",
            name = "Bleach Bypass",
            category = PresetCategory.CINEMA,
            description = "Silver-retention lab process with steely desaturated tone, heavy blacks, and sharp texture.",
            shadowHex = 0xFF101318, midtoneHex = 0xFF5D6670, highlightHex = 0xFFE2E6EA,
            exposure = -0.06f, contrast = 0.42f, highlights = -0.10f, shadows = -0.26f, fade = 0.02f, clarity = 0.34f, sharpness = 0.22f,
            curveMaster = curve(0.00f, 0.16f, 0.50f, 0.82f, 1.00f),
            saturation = -0.52f, vibrance = -0.10f, temperature = -0.08f, tint = -0.02f,
            shadowHue = 0.58f, shadowSat = 0.18f, highlightHue = 0.12f, highlightSat = 0.08f,
            vignetteRadius = 0.68f, vignetteSoftness = 0.34f, filmGrain = 0.26f,
            lutId = CubeLutParser.BUILTIN_BLEACH_BYPASS, lutName = "Bleach Bypass", lutIntensity = 0.86f
        ),
        preset(
            id = "factory_cinema_dune_desert_matte",
            name = "Dune Desert Matte",
            category = PresetCategory.CINEMA,
            description = "Monolithic desert cinema grade with ochre sand midtones and compressed matte shadows.",
            shadowHex = 0xFF281E14, midtoneHex = 0xFFB0844E, highlightHex = 0xFFF2D6A8,
            exposure = 0.04f, contrast = 0.16f, highlights = -0.28f, shadows = 0.12f, fade = 0.18f, clarity = 0.14f,
            curveMaster = curve(0.05f, 0.26f, 0.50f, 0.74f, 0.93f),
            saturation = -0.14f, vibrance = 0.10f, temperature = 0.30f, tint = 0.02f,
            shadowHue = 0.09f, shadowSat = 0.22f, highlightHue = 0.11f, highlightSat = 0.28f,
            halationIntensity = 0.20f, halationThreshold = 0.82f, vignetteRadius = 0.76f, vignetteSoftness = 0.38f, filmGrain = 0.22f,
            lutId = CubeLutParser.BUILTIN_DESERT_AMBER, lutName = "Dune Desert Amber", lutIntensity = 0.88f
        ),
        preset(
            id = "factory_cinema_blade_runner_neon",
            name = "Blade Runner Neon",
            category = PresetCategory.CINEMA,
            description = "Sci-fi neo-noir balancing deep petrol cyan shadows against blazing amber-magenta highlights.",
            shadowHex = 0xFF0A202E, midtoneHex = 0xFF2E6B84, highlightHex = 0xFFFF904C,
            exposure = -0.04f, contrast = 0.32f, highlights = -0.12f, shadows = -0.08f, fade = 0.04f, clarity = 0.22f,
            curveMaster = curve(0.01f, 0.19f, 0.49f, 0.80f, 0.98f),
            saturation = 0.20f, vibrance = 0.26f, temperature = -0.14f, tint = 0.08f,
            shadowHue = 0.54f, shadowSat = 0.46f, highlightHue = 0.07f, highlightSat = 0.40f,
            halationIntensity = 0.62f, halationThreshold = 0.68f, vignetteRadius = 0.66f, vignetteSoftness = 0.36f, filmGrain = 0.24f,
            lutId = CubeLutParser.BUILTIN_TOKYO_800T, lutName = "Cinestill 800T", lutIntensity = 0.78f
        ),
        preset(
            id = "factory_cinema_joker_emerald",
            name = "Joker Emerald Shadow",
            category = PresetCategory.CINEMA,
            description = "Psychological thriller palette pairing deep emerald shadows with tungsten sodium highlights.",
            shadowHex = 0xFF0A2A1E, midtoneHex = 0xFF2E6E52, highlightHex = 0xFFF2BE62,
            exposure = -0.05f, contrast = 0.30f, highlights = -0.16f, shadows = -0.12f, fade = 0.06f, clarity = 0.20f,
            curveMaster = curve(0.02f, 0.20f, 0.49f, 0.78f, 0.96f),
            saturation = 0.06f, vibrance = 0.14f, temperature = 0.06f, tint = -0.16f,
            shadowHue = 0.41f, shadowSat = 0.42f, highlightHue = 0.10f, highlightSat = 0.30f,
            halationIntensity = 0.24f, halationThreshold = 0.78f, vignetteRadius = 0.70f, vignetteSoftness = 0.34f, filmGrain = 0.28f,
            lutId = CubeLutParser.BUILTIN_JOKER_EMERALD, lutName = "Emerald Shadow", lutIntensity = 0.88f
        ),
        preset(
            id = "factory_cinema_oppenheimer_imax",
            name = "Oppenheimer IMAX",
            category = PresetCategory.CINEMA,
            description = "65mm large-format print density with rich copper highlights, cool charcoal blacks, and razor detail.",
            shadowHex = 0xFF14181E, midtoneHex = 0xFF946444, highlightHex = 0xFFF6D8AE,
            exposure = 0.00f, contrast = 0.34f, highlights = -0.22f, shadows = -0.14f, fade = 0.02f, clarity = 0.24f, sharpness = 0.26f,
            curveMaster = curve(0.00f, 0.18f, 0.50f, 0.80f, 0.98f),
            saturation = -0.08f, vibrance = 0.12f, temperature = 0.14f, tint = -0.02f,
            shadowHue = 0.58f, shadowSat = 0.20f, highlightHue = 0.09f, highlightSat = 0.26f,
            halationIntensity = 0.18f, halationThreshold = 0.82f, vignetteRadius = 0.76f, vignetteSoftness = 0.32f, filmGrain = 0.16f,
            lutId = CubeLutParser.BUILTIN_OPPENHEIMER_IMAX, lutName = "Oppenheimer IMAX", lutIntensity = 0.90f
        ),
        preset(
            id = "factory_cinema_logc_flat",
            name = "Log-C Flat Base",
            category = PresetCategory.CINEMA,
            description = "Wide-latitude low-contrast log profile ready for custom grading or stacking.",
            shadowHex = 0xFF34383E, midtoneHex = 0xFF7C8086, highlightHex = 0xFFC8CCD0,
            exposure = 0.04f, contrast = -0.34f, highlights = -0.45f, shadows = 0.42f, fade = 0.18f, clarity = -0.10f,
            curveMaster = curve(0.08f, 0.31f, 0.51f, 0.70f, 0.89f),
            saturation = -0.28f, vibrance = -0.10f, temperature = 0.0f, tint = 0.0f,
            vignetteRadius = 0.92f, vignetteSoftness = 0.40f, filmGrain = 0.0f,
            lutId = null, lutName = null, lutIntensity = 0.0f
        ),
        preset(
            id = "factory_cinema_arri_rec709",
            name = "ARRILogC Rec709",
            category = PresetCategory.CINEMA,
            description = "Commercial cinema Rec.709 transform with neutral whites, controlled rolloff, and true skin.",
            shadowHex = 0xFF161A20, midtoneHex = 0xFF727C82, highlightHex = 0xFFECEAE6,
            exposure = 0.04f, contrast = 0.18f, highlights = -0.22f, shadows = 0.08f, fade = 0.02f, clarity = 0.12f, sharpness = 0.16f,
            curveMaster = curve(0.01f, 0.22f, 0.50f, 0.77f, 0.97f),
            saturation = 0.06f, vibrance = 0.10f, temperature = 0.02f, tint = 0.0f,
            vignetteRadius = 0.84f, vignetteSoftness = 0.34f, filmGrain = 0.08f,
            lutId = CubeLutParser.BUILTIN_ARRI_709, lutName = "ARRI LogC to 709", lutIntensity = 0.88f
        ),
        preset(
            id = "factory_cinema_deakins_natural",
            name = "Deakins Natural",
            category = PresetCategory.CINEMA,
            description = "Restrained naturalistic cinematography with soft highlight shoulder and balanced earthy tone.",
            shadowHex = 0xFF1C2224, midtoneHex = 0xFF7E7A6E, highlightHex = 0xFFECE4D2,
            exposure = 0.02f, contrast = 0.14f, highlights = -0.30f, shadows = 0.14f, fade = 0.06f, clarity = 0.10f,
            curveMaster = curve(0.02f, 0.23f, 0.50f, 0.75f, 0.95f),
            saturation = -0.10f, vibrance = 0.08f, temperature = 0.08f, tint = -0.02f,
            shadowHue = 0.56f, shadowSat = 0.14f, highlightHue = 0.11f, highlightSat = 0.14f,
            halationIntensity = 0.12f, halationThreshold = 0.86f, vignetteRadius = 0.80f, vignetteSoftness = 0.36f, filmGrain = 0.14f,
            lutId = CubeLutParser.BUILTIN_FUJI_ETERNA, lutName = "Fuji Eterna 250D", lutIntensity = 0.72f
        ),
        preset(
            id = "factory_cinema_fincher_steel",
            name = "Fincher Cold Steel",
            category = PresetCategory.CINEMA,
            description = "Clinical neo-thriller palette with cold cyan-olive shadows and subdued tungsten highs.",
            shadowHex = 0xFF101D20, midtoneHex = 0xFF4C6464, highlightHex = 0xFFD8D6C2,
            exposure = -0.08f, contrast = 0.28f, highlights = -0.20f, shadows = -0.16f, fade = 0.05f, clarity = 0.22f, sharpness = 0.18f,
            curveMaster = curve(0.01f, 0.19f, 0.48f, 0.76f, 0.95f),
            saturation = -0.28f, vibrance = -0.06f, temperature = -0.16f, tint = -0.10f,
            shadowHue = 0.50f, shadowSat = 0.30f, highlightHue = 0.14f, highlightSat = 0.16f,
            vignetteRadius = 0.72f, vignetteSoftness = 0.34f, filmGrain = 0.14f,
            lutId = CubeLutParser.BUILTIN_FINCHER_STEEL, lutName = "Fincher Cold Steel", lutIntensity = 0.88f
        ),
        preset(
            id = "factory_cinema_wes_pastel",
            name = "Wes Pastel Warm",
            category = PresetCategory.CINEMA,
            description = "Storybook pastel warmth with sunlit yellow highlights, lifted matte shadows, and rose tones.",
            shadowHex = 0xFF3A322A, midtoneHex = 0xFFE2A88C, highlightHex = 0xFFFFF2C8,
            exposure = 0.18f, contrast = -0.12f, highlights = -0.16f, shadows = 0.30f, fade = 0.18f, clarity = -0.06f,
            curveMaster = curve(0.06f, 0.29f, 0.53f, 0.77f, 0.96f),
            saturation = 0.16f, vibrance = 0.22f, temperature = 0.24f, tint = 0.06f,
            shadowHue = 0.08f, shadowSat = 0.14f, highlightHue = 0.13f, highlightSat = 0.26f,
            halationIntensity = 0.20f, halationThreshold = 0.82f, vignetteRadius = 0.88f, vignetteSoftness = 0.40f, filmGrain = 0.14f,
            lutId = CubeLutParser.BUILTIN_WES_PASTEL, lutName = "Wes Pastel Warm", lutIntensity = 0.85f
        ),
        preset(
            id = "factory_cinema_nolan_slate",
            name = "Nolan Cool Slate",
            category = PresetCategory.CINEMA,
            description = "Crisp architectural cool slate shadows paired with taut theatrical contrast and deep blues.",
            shadowHex = 0xFF101A28, midtoneHex = 0xFF4C627A, highlightHex = 0xFFE6EBF2,
            exposure = -0.04f, contrast = 0.30f, highlights = -0.16f, shadows = -0.18f, fade = 0.02f, clarity = 0.24f, sharpness = 0.20f,
            curveMaster = curve(0.00f, 0.19f, 0.49f, 0.78f, 0.97f),
            saturation = -0.18f, vibrance = 0.06f, temperature = -0.22f, tint = -0.02f,
            shadowHue = 0.59f, shadowSat = 0.32f, highlightHue = 0.56f, highlightSat = 0.10f,
            vignetteRadius = 0.74f, vignetteSoftness = 0.34f, filmGrain = 0.16f,
            lutId = CubeLutParser.BUILTIN_NORDIC_FJORD, lutName = "Nordic Fjord Teal", lutIntensity = 0.76f
        ),

        // =====================================================================
        // PORTRAIT & EDITORIAL (8)
        // =====================================================================
        preset(
            id = "factory_portrait_warm_skin_glow",
            name = "Warm Skin Glow",
            category = PresetCategory.PORTRAIT,
            description = "Luminous golden skin tones with gentle highlight diffusion and silky micro-contrast.",
            shadowHex = 0xFF2E221A, midtoneHex = 0xFFD89E78, highlightHex = 0xFFFFE8D0,
            exposure = 0.16f, contrast = 0.02f, highlights = -0.22f, shadows = 0.22f, fade = 0.08f, clarity = -0.12f, noiseReduction = 0.20f,
            curveMaster = curve(0.03f, 0.27f, 0.52f, 0.77f, 0.97f),
            saturation = 0.06f, vibrance = 0.16f, temperature = 0.20f, tint = 0.06f,
            shadowHue = 0.08f, shadowSat = 0.12f, highlightHue = 0.10f, highlightSat = 0.20f,
            halationIntensity = 0.30f, halationThreshold = 0.78f, vignetteRadius = 0.84f, vignetteSoftness = 0.38f, filmGrain = 0.10f,
            lutId = CubeLutParser.BUILTIN_PORTRA_WARM, lutName = "Kodak Portra Warm", lutIntensity = 0.68f
        ),
        preset(
            id = "factory_portrait_soft_editorial_matte",
            name = "Soft Editorial Matte",
            category = PresetCategory.PORTRAIT,
            description = "Magazine-style lifted matte shadows, muted pastel wardrobe colors, and soft skin rolloff.",
            shadowHex = 0xFF322E2C, midtoneHex = 0xFFAE9C90, highlightHex = 0xFFEDE6DE,
            exposure = 0.10f, contrast = -0.12f, highlights = -0.26f, shadows = 0.28f, fade = 0.24f, clarity = -0.10f, noiseReduction = 0.16f,
            curveMaster = curve(0.08f, 0.29f, 0.51f, 0.74f, 0.93f),
            saturation = -0.18f, vibrance = 0.06f, temperature = 0.08f, tint = 0.04f,
            shadowHue = 0.09f, shadowSat = 0.10f, highlightHue = 0.12f, highlightSat = 0.12f,
            vignetteRadius = 0.86f, vignetteSoftness = 0.40f, filmGrain = 0.14f,
            lutId = CubeLutParser.BUILTIN_FUJI_ETERNA, lutName = "Fuji Eterna 250D", lutIntensity = 0.50f
        ),
        preset(
            id = "factory_portrait_studio_clean_neutral",
            name = "Studio Clean Neutral",
            category = PresetCategory.PORTRAIT,
            description = "True-to-life commercial portrait curve with neutral whites and crisp eye sharpness.",
            shadowHex = 0xFF1C1C20, midtoneHex = 0xFF908884, highlightHex = 0xFFF4F4F6,
            exposure = 0.06f, contrast = 0.12f, highlights = -0.16f, shadows = 0.12f, fade = 0.0f, clarity = 0.08f, sharpness = 0.24f,
            curveMaster = curve(0.00f, 0.24f, 0.51f, 0.77f, 0.99f),
            saturation = 0.02f, vibrance = 0.08f, temperature = 0.02f, tint = 0.02f,
            vignetteRadius = 0.88f, vignetteSoftness = 0.36f, filmGrain = 0.0f,
            lutId = CubeLutParser.BUILTIN_ARRI_709, lutName = "ARRI LogC to 709", lutIntensity = 0.55f
        ),
        preset(
            id = "factory_portrait_golden_hour_honey",
            name = "Golden Hour Honey",
            category = PresetCategory.PORTRAIT,
            description = "Backlit late-afternoon warmth with rich amber highlights and dreamy rim glow.",
            shadowHex = 0xFF342014, midtoneHex = 0xFFE29B52, highlightHex = 0xFFFFE5A6,
            exposure = 0.18f, contrast = 0.08f, highlights = -0.18f, shadows = 0.20f, fade = 0.10f, clarity = -0.06f,
            curveMaster = curve(0.03f, 0.26f, 0.52f, 0.78f, 0.97f),
            saturation = 0.14f, vibrance = 0.20f, temperature = 0.34f, tint = 0.04f,
            shadowHue = 0.08f, shadowSat = 0.20f, highlightHue = 0.11f, highlightSat = 0.34f,
            halationIntensity = 0.42f, halationThreshold = 0.74f, vignetteRadius = 0.80f, vignetteSoftness = 0.38f, filmGrain = 0.14f,
            lutId = CubeLutParser.BUILTIN_KODAK_GOLD_200, lutName = "Kodak Gold 200", lutIntensity = 0.65f
        ),
        preset(
            id = "factory_portrait_porcelain_cool",
            name = "Porcelain Cool",
            category = PresetCategory.PORTRAIT,
            description = "Clean cool-toned fashion grade with alabaster highlights and refined neutral shadows.",
            shadowHex = 0xFF1E242E, midtoneHex = 0xFF9AA4B4, highlightHex = 0xFFF2F6FC,
            exposure = 0.14f, contrast = 0.06f, highlights = -0.14f, shadows = 0.18f, fade = 0.06f, clarity = -0.08f, noiseReduction = 0.22f,
            curveMaster = curve(0.02f, 0.26f, 0.52f, 0.78f, 0.98f),
            saturation = -0.14f, vibrance = 0.06f, temperature = -0.18f, tint = 0.06f,
            shadowHue = 0.60f, shadowSat = 0.18f, highlightHue = 0.58f, highlightSat = 0.10f,
            vignetteRadius = 0.88f, vignetteSoftness = 0.38f, filmGrain = 0.06f,
            lutId = CubeLutParser.BUILTIN_NORDIC_FJORD, lutName = "Nordic Fjord Teal", lutIntensity = 0.42f
        ),
        preset(
            id = "factory_portrait_fashion_high_key",
            name = "Fashion High-Key",
            category = PresetCategory.PORTRAIT,
            description = "Bright editorial studio look with open luminous shadows and crisp pure highlights.",
            shadowHex = 0xFF3E3C40, midtoneHex = 0xFFC2BEC4, highlightHex = 0xFFFFFFFF,
            exposure = 0.36f, contrast = 0.10f, highlights = 0.14f, shadows = 0.36f, fade = 0.06f, clarity = 0.04f, sharpness = 0.18f,
            curveMaster = curve(0.04f, 0.30f, 0.56f, 0.82f, 1.00f),
            saturation = -0.10f, vibrance = 0.10f, temperature = 0.04f, tint = 0.04f,
            vignetteRadius = 0.94f, vignetteSoftness = 0.42f, filmGrain = 0.06f,
            lutId = CubeLutParser.BUILTIN_ARRI_709, lutName = "ARRI LogC to 709", lutIntensity = 0.40f
        ),
        preset(
            id = "factory_portrait_moody_studio_amber",
            name = "Moody Studio Amber",
            category = PresetCategory.PORTRAIT,
            description = "Chiaroscuro low-key portrait with deep dark backdrop and sculpted warm amber key light.",
            shadowHex = 0xFF14100E, midtoneHex = 0xFF8C5834, highlightHex = 0xFFF2C894,
            exposure = -0.18f, contrast = 0.30f, highlights = -0.18f, shadows = -0.22f, fade = 0.04f, clarity = 0.14f,
            curveMaster = curve(0.01f, 0.18f, 0.47f, 0.77f, 0.96f),
            saturation = -0.06f, vibrance = 0.14f, temperature = 0.24f, tint = 0.02f,
            shadowHue = 0.58f, shadowSat = 0.14f, highlightHue = 0.09f, highlightSat = 0.30f,
            halationIntensity = 0.20f, halationThreshold = 0.78f, vignetteRadius = 0.62f, vignetteSoftness = 0.34f, filmGrain = 0.18f,
            lutId = CubeLutParser.BUILTIN_OPPENHEIMER_IMAX, lutName = "Oppenheimer IMAX", lutIntensity = 0.64f
        ),
        preset(
            id = "factory_portrait_natural_daylight",
            name = "Natural Daylight",
            category = PresetCategory.PORTRAIT,
            description = "Balanced open-shade daylight look preserving accurate skin, foliage, and clean skies.",
            shadowHex = 0xFF202424, midtoneHex = 0xFF98948C, highlightHex = 0xFFF5F2EC,
            exposure = 0.08f, contrast = 0.08f, highlights = -0.20f, shadows = 0.18f, fade = 0.02f, clarity = 0.04f, sharpness = 0.12f,
            curveMaster = curve(0.01f, 0.25f, 0.51f, 0.76f, 0.98f),
            saturation = 0.04f, vibrance = 0.12f, temperature = 0.04f, tint = 0.01f,
            vignetteRadius = 0.88f, vignetteSoftness = 0.36f, filmGrain = 0.06f,
            lutId = CubeLutParser.BUILTIN_CINESTILL_50D, lutName = "Cinestill 50D", lutIntensity = 0.50f
        ),

        // =====================================================================
        // STREET & DOCUMENTARY (8)
        // =====================================================================
        preset(
            id = "factory_street_tokyo_rain_blue",
            name = "Tokyo Rain Blue",
            category = PresetCategory.STREET,
            description = "Wet asphalt reflections cooled into slate-cobalt shadows with crisp umbrella highlights.",
            shadowHex = 0xFF0E1D2E, midtoneHex = 0xFF3E6888, highlightHex = 0xFFE6EEF6,
            exposure = -0.04f, contrast = 0.24f, highlights = -0.14f, shadows = 0.06f, fade = 0.05f, clarity = 0.22f, sharpness = 0.18f,
            curveMaster = curve(0.02f, 0.21f, 0.49f, 0.78f, 0.97f),
            saturation = 0.04f, vibrance = 0.18f, temperature = -0.26f, tint = -0.02f,
            shadowHue = 0.58f, shadowSat = 0.34f, highlightHue = 0.54f, highlightSat = 0.14f,
            halationIntensity = 0.24f, halationThreshold = 0.78f, vignetteRadius = 0.74f, vignetteSoftness = 0.34f, filmGrain = 0.20f,
            lutId = CubeLutParser.BUILTIN_NORDIC_FJORD, lutName = "Nordic Fjord Teal", lutIntensity = 0.78f
        ),
        preset(
            id = "factory_street_urban_concrete",
            name = "Urban Concrete",
            category = PresetCategory.STREET,
            description = "Architectural monochrome-leaning street grade accentuating steel, stone, and sharp shadow geometry.",
            shadowHex = 0xFF181A1E, midtoneHex = 0xFF6A6E74, highlightHex = 0xFFDFE2E6,
            exposure = -0.02f, contrast = 0.30f, highlights = -0.16f, shadows = -0.14f, fade = 0.06f, clarity = 0.32f, sharpness = 0.26f,
            curveMaster = curve(0.02f, 0.19f, 0.49f, 0.78f, 0.96f),
            saturation = -0.44f, vibrance = 0.06f, temperature = -0.06f, tint = 0.0f,
            shadowHue = 0.60f, shadowSat = 0.12f, highlightHue = 0.12f, highlightSat = 0.06f,
            vignetteRadius = 0.76f, vignetteSoftness = 0.34f, filmGrain = 0.22f,
            lutId = CubeLutParser.BUILTIN_BLEACH_BYPASS, lutName = "Bleach Bypass", lutIntensity = 0.56f
        ),
        preset(
            id = "factory_street_gritty_documentary",
            name = "Gritty Documentary",
            category = PresetCategory.STREET,
            description = "Hard-edged reportage color with crushed blacks, raw clarity, and tactile 35mm grain.",
            shadowHex = 0xFF141412, midtoneHex = 0xFF70665A, highlightHex = 0xFFE6DEC8,
            exposure = -0.06f, contrast = 0.38f, highlights = -0.20f, shadows = -0.22f, fade = 0.04f, clarity = 0.38f, sharpness = 0.24f,
            curveMaster = curve(0.00f, 0.17f, 0.49f, 0.80f, 0.97f),
            saturation = -0.24f, vibrance = 0.06f, temperature = 0.06f, tint = -0.04f,
            shadowHue = 0.48f, shadowSat = 0.16f, highlightHue = 0.12f, highlightSat = 0.14f,
            vignetteRadius = 0.68f, vignetteSoftness = 0.34f, filmGrain = 0.40f,
            lutId = CubeLutParser.BUILTIN_SUPERIA_400, lutName = "Fuji Superia 400", lutIntensity = 0.62f
        ),
        preset(
            id = "factory_street_sunset_asphalt",
            name = "Sunset Asphalt",
            category = PresetCategory.STREET,
            description = "Warm crimson-orange dusk rays sweeping across deep violet-charcoal city streets.",
            shadowHex = 0xFF221A2C, midtoneHex = 0xFFC26444, highlightHex = 0xFFFFCA82,
            exposure = 0.06f, contrast = 0.22f, highlights = -0.18f, shadows = 0.04f, fade = 0.06f, clarity = 0.16f,
            curveMaster = curve(0.02f, 0.22f, 0.50f, 0.78f, 0.97f),
            saturation = 0.18f, vibrance = 0.22f, temperature = 0.26f, tint = 0.08f,
            shadowHue = 0.68f, shadowSat = 0.24f, highlightHue = 0.07f, highlightSat = 0.34f,
            halationIntensity = 0.36f, halationThreshold = 0.76f, vignetteRadius = 0.74f, vignetteSoftness = 0.34f, filmGrain = 0.20f,
            lutId = CubeLutParser.BUILTIN_KODAK_2383, lutName = "Kodak 2383 Print", lutIntensity = 0.66f
        ),
        preset(
            id = "factory_street_subway_fluorescent",
            name = "Subway Fluorescent",
            category = PresetCategory.STREET,
            description = "Wong Kar-wai inspired green-cyan transit lighting with rich sodium-gold highlights.",
            shadowHex = 0xFF0C2620, midtoneHex = 0xFF3E7C64, highlightHex = 0xFFEAE298,
            exposure = -0.02f, contrast = 0.26f, highlights = -0.14f, shadows = 0.06f, fade = 0.08f, clarity = 0.18f,
            curveMaster = curve(0.03f, 0.21f, 0.50f, 0.78f, 0.96f),
            curveGreen = curve(0.03f, 0.28f, 0.53f, 0.78f, 0.99f),
            saturation = 0.10f, vibrance = 0.16f, temperature = -0.06f, tint = -0.26f,
            shadowHue = 0.44f, shadowSat = 0.36f, highlightHue = 0.14f, highlightSat = 0.24f,
            halationIntensity = 0.34f, halationThreshold = 0.74f, vignetteRadius = 0.70f, vignetteSoftness = 0.36f, filmGrain = 0.30f,
            lutId = CubeLutParser.BUILTIN_JOKER_EMERALD, lutName = "Emerald Shadow", lutIntensity = 0.68f
        ),
        preset(
            id = "factory_street_vivid_street_pop",
            name = "Vivid Street Pop",
            category = PresetCategory.STREET,
            description = "Bold graphic street color inspired by Ricoh GR positive film with snappy contrast.",
            shadowHex = 0xFF141822, midtoneHex = 0xFFD04A3C, highlightHex = 0xFFFFE8A6,
            exposure = 0.04f, contrast = 0.32f, highlights = -0.10f, shadows = -0.12f, fade = 0.0f, clarity = 0.28f, sharpness = 0.24f,
            curveMaster = curve(0.00f, 0.18f, 0.51f, 0.81f, 1.00f),
            saturation = 0.30f, vibrance = 0.24f, temperature = 0.06f, tint = 0.02f,
            shadowHue = 0.60f, shadowSat = 0.16f, highlightHue = 0.10f, highlightSat = 0.14f,
            vignetteRadius = 0.76f, vignetteSoftness = 0.32f, filmGrain = 0.16f,
            lutId = CubeLutParser.BUILTIN_EKTAR_100, lutName = "Kodak Ektar 100", lutIntensity = 0.72f
        ),
        preset(
            id = "factory_street_muted_editorial",
            name = "Muted Editorial",
            category = PresetCategory.STREET,
            description = "Understated photobook palette with gentle shadow fade, cool neutrals, and calm saturation.",
            shadowHex = 0xFF282C30, midtoneHex = 0xFF808486, highlightHex = 0xFFE6E2DA,
            exposure = 0.02f, contrast = -0.04f, highlights = -0.24f, shadows = 0.20f, fade = 0.16f, clarity = 0.08f,
            curveMaster = curve(0.06f, 0.27f, 0.50f, 0.74f, 0.93f),
            saturation = -0.32f, vibrance = 0.04f, temperature = -0.04f, tint = -0.02f,
            shadowHue = 0.56f, shadowSat = 0.12f, highlightHue = 0.11f, highlightSat = 0.10f,
            vignetteRadius = 0.82f, vignetteSoftness = 0.36f, filmGrain = 0.16f,
            lutId = CubeLutParser.BUILTIN_FUJI_ETERNA, lutName = "Fuji Eterna 250D", lutIntensity = 0.62f
        ),
        preset(
            id = "factory_street_faded_polaroid",
            name = "Faded Polaroid",
            category = PresetCategory.STREET,
            description = "Instant-film nostalgia with milky lifted blacks, warm cream highlights, and subtle teal fade.",
            shadowHex = 0xFF2E383C, midtoneHex = 0xFFB09E86, highlightHex = 0xFFF4EAD2,
            exposure = 0.12f, contrast = -0.14f, highlights = -0.22f, shadows = 0.26f, fade = 0.30f, clarity = -0.12f,
            curveMaster = curve(0.11f, 0.30f, 0.51f, 0.74f, 0.92f),
            curveBlue = curve(0.08f, 0.28f, 0.49f, 0.70f, 0.89f),
            saturation = -0.16f, vibrance = 0.04f, temperature = 0.14f, tint = -0.04f,
            shadowHue = 0.52f, shadowSat = 0.22f, highlightHue = 0.12f, highlightSat = 0.20f,
            halationIntensity = 0.18f, halationThreshold = 0.82f, vignetteRadius = 0.70f, vignetteSoftness = 0.40f, filmGrain = 0.26f,
            lutId = CubeLutParser.BUILTIN_WES_PASTEL, lutName = "Wes Pastel Warm", lutIntensity = 0.54f
        ),

        // =====================================================================
        // NOIR & MONOCHROME (6)
        // =====================================================================
        preset(
            id = "factory_noir_ilford_hp5",
            name = "Ilford HP5 Noir",
            category = PresetCategory.NOIR_BW,
            description = "Classic 400-speed street monochrome with forgiving midtones and authentic silver grain.",
            shadowHex = 0xFF141416, midtoneHex = 0xFF727276, highlightHex = 0xFFEAEAEF,
            exposure = 0.04f, contrast = 0.28f, highlights = -0.14f, shadows = 0.06f, fade = 0.06f, clarity = 0.22f,
            curveMaster = curve(0.02f, 0.21f, 0.50f, 0.78f, 0.97f),
            saturation = -1.0f, vibrance = 0.0f, temperature = 0.0f, tint = 0.0f,
            vignetteRadius = 0.76f, vignetteSoftness = 0.34f, filmGrain = 0.34f,
            lutId = CubeLutParser.BUILTIN_MONO_400, lutName = "Ilford Mono 400", lutIntensity = 0.90f
        ),
        preset(
            id = "factory_noir_leica_monochrom",
            name = "Leica Monochrom",
            category = PresetCategory.NOIR_BW,
            description = "Pure monochrome sensor look with razor micro-contrast, luminous tonal steps, and zero grain.",
            shadowHex = 0xFF0A0A0C, midtoneHex = 0xFF68686E, highlightHex = 0xFFFFFFFF,
            exposure = 0.02f, contrast = 0.34f, highlights = -0.10f, shadows = -0.08f, fade = 0.0f, clarity = 0.34f, sharpness = 0.32f,
            curveMaster = curve(0.00f, 0.19f, 0.50f, 0.80f, 1.00f),
            saturation = -1.0f, vibrance = 0.0f, temperature = 0.0f, tint = 0.0f,
            vignetteRadius = 0.82f, vignetteSoftness = 0.32f, filmGrain = 0.04f,
            lutId = CubeLutParser.BUILTIN_MONO_400, lutName = "Ilford Mono 400", lutIntensity = 0.72f
        ),
        preset(
            id = "factory_noir_trix_400_contrast",
            name = "Tri-X 400 Contrast",
            category = PresetCategory.NOIR_BW,
            description = "Pushed photojournalism monochrome with inky blacks, bold highlights, and gritty grain.",
            shadowHex = 0xFF060608, midtoneHex = 0xFF56565A, highlightHex = 0xFFF8F8FA,
            exposure = -0.04f, contrast = 0.52f, highlights = 0.08f, shadows = -0.28f, fade = 0.0f, clarity = 0.36f, sharpness = 0.20f,
            curveMaster = curve(0.00f, 0.14f, 0.49f, 0.84f, 1.00f),
            saturation = -1.0f, vibrance = 0.0f, temperature = 0.0f, tint = 0.0f,
            vignetteRadius = 0.68f, vignetteSoftness = 0.32f, filmGrain = 0.44f,
            lutId = CubeLutParser.BUILTIN_TRIX_400, lutName = "Tri-X 400 Classic", lutIntensity = 0.92f
        ),
        preset(
            id = "factory_noir_silver_gelatin",
            name = "Silver Gelatin",
            category = PresetCategory.NOIR_BW,
            description = "Darkroom fiber-print monochrome with subtle warm platinum sheen and rich shadow depth.",
            shadowHex = 0xFF1C1814, midtoneHex = 0xFF887C6E, highlightHex = 0xFFF4ECDE,
            exposure = 0.04f, contrast = 0.24f, highlights = -0.18f, shadows = 0.08f, fade = 0.05f, clarity = 0.16f,
            curveMaster = curve(0.02f, 0.22f, 0.51f, 0.77f, 0.96f),
            saturation = -0.92f, vibrance = 0.0f, temperature = 0.08f, tint = 0.0f,
            shadowHue = 0.10f, shadowSat = 0.12f, highlightHue = 0.11f, highlightSat = 0.14f,
            vignetteRadius = 0.74f, vignetteSoftness = 0.36f, filmGrain = 0.20f,
            lutId = CubeLutParser.BUILTIN_SEPIA_PLATINUM, lutName = "Platinum Sepia", lutIntensity = 0.86f
        ),
        preset(
            id = "factory_noir_soft_charcoal",
            name = "Soft Charcoal",
            category = PresetCategory.NOIR_BW,
            description = "Quiet low-contrast fine-art monochrome with velvet matte blacks and delicate grays.",
            shadowHex = 0xFF28282C, midtoneHex = 0xFF7E7E84, highlightHex = 0xFFDCDCE0,
            exposure = 0.06f, contrast = -0.10f, highlights = -0.26f, shadows = 0.26f, fade = 0.24f, clarity = -0.06f,
            curveMaster = curve(0.09f, 0.29f, 0.50f, 0.72f, 0.90f),
            saturation = -1.0f, vibrance = 0.0f, temperature = 0.0f, tint = 0.0f,
            vignetteRadius = 0.80f, vignetteSoftness = 0.42f, filmGrain = 0.22f,
            lutId = CubeLutParser.BUILTIN_MONO_400, lutName = "Ilford Mono 400", lutIntensity = 0.45f
        ),
        preset(
            id = "factory_noir_infrared_foliage",
            name = "Infrared Foliage",
            category = PresetCategory.NOIR_BW,
            description = "Surreal 720nm Wood-effect monochrome turning blue skies pitch black and sunlit foliage white.",
            shadowHex = 0xFF0A0C10, midtoneHex = 0xFF70747A, highlightHex = 0xFFFAFAFF,
            exposure = 0.06f, contrast = 0.38f, highlights = 0.10f, shadows = -0.18f, fade = 0.0f, clarity = 0.26f,
            curveMaster = curve(0.00f, 0.18f, 0.52f, 0.82f, 1.00f),
            saturation = -1.0f, vibrance = 0.0f, temperature = 0.0f, tint = 0.0f,
            halationIntensity = 0.28f, halationThreshold = 0.76f, vignetteRadius = 0.74f, vignetteSoftness = 0.34f, filmGrain = 0.18f,
            lutId = CubeLutParser.BUILTIN_INFRARED_BW, lutName = "Infrared Foliage", lutIntensity = 0.94f
        ),

        // =====================================================================
        // NIGHT & NEON (6)
        // =====================================================================
        preset(
            id = "factory_night_tokyo_cyber",
            name = "Tokyo Cyber Night",
            category = PresetCategory.NIGHT_NEON,
            description = "Electric cyberpunk night look pushing violet-indigo shadows and vivid magenta-cyan signage.",
            shadowHex = 0xFF140E34, midtoneHex = 0xFF6B3AA8, highlightHex = 0xFFFF66C4,
            exposure = 0.04f, contrast = 0.28f, highlights = -0.10f, shadows = 0.06f, fade = 0.04f, clarity = 0.22f,
            curveMaster = curve(0.01f, 0.20f, 0.50f, 0.80f, 0.99f),
            saturation = 0.26f, vibrance = 0.30f, temperature = -0.22f, tint = 0.20f,
            shadowHue = 0.72f, shadowSat = 0.42f, highlightHue = 0.86f, highlightSat = 0.30f,
            halationIntensity = 0.64f, halationThreshold = 0.68f, vignetteRadius = 0.68f, vignetteSoftness = 0.36f, filmGrain = 0.22f,
            lutId = CubeLutParser.BUILTIN_VAPORWAVE, lutName = "Vaporwave Neon", lutIntensity = 0.88f
        ),
        preset(
            id = "factory_night_midnight_sodium",
            name = "Midnight Sodium Vapor",
            category = PresetCategory.NIGHT_NEON,
            description = "Late-night streetlight glow with deep dark shadows and saturated sodium-amber pools.",
            shadowHex = 0xFF14120E, midtoneHex = 0xFFB86C24, highlightHex = 0xFFFFD878,
            exposure = -0.06f, contrast = 0.30f, highlights = -0.16f, shadows = -0.14f, fade = 0.04f, clarity = 0.16f,
            curveMaster = curve(0.01f, 0.19f, 0.48f, 0.78f, 0.97f),
            saturation = 0.14f, vibrance = 0.20f, temperature = 0.36f, tint = -0.02f,
            shadowHue = 0.58f, shadowSat = 0.18f, highlightHue = 0.10f, highlightSat = 0.42f,
            halationIntensity = 0.52f, halationThreshold = 0.70f, vignetteRadius = 0.64f, vignetteSoftness = 0.36f, filmGrain = 0.28f,
            lutId = CubeLutParser.BUILTIN_DESERT_AMBER, lutName = "Dune Desert Amber", lutIntensity = 0.70f
        ),
        preset(
            id = "factory_night_halation_streetlight",
            name = "Halation Streetlight",
            category = PresetCategory.NIGHT_NEON,
            description = "Heavy cinema red-orange halation bloom around headlights and lamps against cool night tones.",
            shadowHex = 0xFF0C1826, midtoneHex = 0xFF3A5C76, highlightHex = 0xFFFF6E4A,
            exposure = 0.02f, contrast = 0.24f, highlights = -0.18f, shadows = 0.08f, fade = 0.05f, clarity = 0.12f,
            curveMaster = curve(0.02f, 0.22f, 0.50f, 0.78f, 0.97f),
            saturation = 0.12f, vibrance = 0.20f, temperature = -0.18f, tint = 0.04f,
            shadowHue = 0.57f, shadowSat = 0.32f, highlightHue = 0.04f, highlightSat = 0.36f,
            halationIntensity = 0.78f, halationThreshold = 0.62f, vignetteRadius = 0.68f, vignetteSoftness = 0.38f, filmGrain = 0.26f,
            lutId = CubeLutParser.BUILTIN_TOKYO_800T, lutName = "Cinestill 800T", lutIntensity = 0.80f
        ),
        preset(
            id = "factory_night_deep_cobalt",
            name = "Deep Cobalt Night",
            category = PresetCategory.NIGHT_NEON,
            description = "Blue-hour nocturnal palette saturating night skies into cobalt while keeping lights crisp.",
            shadowHex = 0xFF081438, midtoneHex = 0xFF2850A4, highlightHex = 0xFFE6EEFF,
            exposure = -0.04f, contrast = 0.26f, highlights = -0.12f, shadows = -0.06f, fade = 0.03f, clarity = 0.18f,
            curveMaster = curve(0.01f, 0.20f, 0.49f, 0.79f, 0.98f),
            saturation = 0.16f, vibrance = 0.24f, temperature = -0.34f, tint = 0.04f,
            shadowHue = 0.63f, shadowSat = 0.46f, highlightHue = 0.58f, highlightSat = 0.14f,
            halationIntensity = 0.30f, halationThreshold = 0.76f, vignetteRadius = 0.70f, vignetteSoftness = 0.36f, filmGrain = 0.20f,
            lutId = CubeLutParser.BUILTIN_COBALT_NIGHT, lutName = "Deep Cobalt Night", lutIntensity = 0.90f
        ),
        preset(
            id = "factory_night_emerald_arcade",
            name = "Emerald Arcade",
            category = PresetCategory.NIGHT_NEON,
            description = "After-dark neon arcade ambiance with luminous jade-teal shadows and punchy magenta accents.",
            shadowHex = 0xFF082824, midtoneHex = 0xFF1EA082, highlightHex = 0xFFFF96D0,
            exposure = 0.04f, contrast = 0.28f, highlights = -0.12f, shadows = 0.08f, fade = 0.04f, clarity = 0.20f,
            curveMaster = curve(0.02f, 0.21f, 0.50f, 0.79f, 0.98f),
            saturation = 0.24f, vibrance = 0.28f, temperature = -0.12f, tint = -0.18f,
            shadowHue = 0.46f, shadowSat = 0.44f, highlightHue = 0.88f, highlightSat = 0.28f,
            halationIntensity = 0.56f, halationThreshold = 0.70f, vignetteRadius = 0.68f, vignetteSoftness = 0.36f, filmGrain = 0.24f,
            lutId = CubeLutParser.BUILTIN_JOKER_EMERALD, lutName = "Emerald Shadow", lutIntensity = 0.76f
        ),
        preset(
            id = "factory_night_afterhours_low_key",
            name = "Afterhours Low-Key",
            category = PresetCategory.NIGHT_NEON,
            description = "Stealthy low-key night look with clean shadow noise reduction and restrained silver highlights.",
            shadowHex = 0xFF0A0C10, midtoneHex = 0xFF3E4652, highlightHex = 0xFFD8DEE8,
            exposure = -0.22f, contrast = 0.34f, highlights = -0.18f, shadows = -0.24f, fade = 0.03f, clarity = 0.16f, noiseReduction = 0.35f,
            curveMaster = curve(0.01f, 0.16f, 0.45f, 0.76f, 0.96f),
            saturation = -0.26f, vibrance = 0.10f, temperature = -0.14f, tint = -0.02f,
            shadowHue = 0.60f, shadowSat = 0.22f, highlightHue = 0.12f, highlightSat = 0.10f,
            halationIntensity = 0.26f, halationThreshold = 0.76f, vignetteRadius = 0.62f, vignetteSoftness = 0.36f, filmGrain = 0.14f,
            lutId = CubeLutParser.BUILTIN_COBALT_NIGHT, lutName = "Deep Cobalt Night", lutIntensity = 0.58f
        )
    )

    private fun curve(y0: Float, y1: Float, y2: Float, y3: Float, y4: Float): List<Float> =
        listOf(y0, y1, y2, y3, y4)

    @Suppress("LongParameterList")
    private fun preset(
        id: String,
        name: String,
        category: PresetCategory,
        description: String,
        shadowHex: Long,
        midtoneHex: Long,
        highlightHex: Long,
        exposure: Float = 0f,
        contrast: Float = 0f,
        highlights: Float = 0f,
        shadows: Float = 0f,
        fade: Float = 0f,
        clarity: Float = 0f,
        sharpness: Float = 0f,
        noiseReduction: Float = 0f,
        curveMaster: List<Float> = listOf(0f, 0.25f, 0.5f, 0.75f, 1f),
        curveRed: List<Float> = listOf(0f, 0.25f, 0.5f, 0.75f, 1f),
        curveGreen: List<Float> = listOf(0f, 0.25f, 0.5f, 0.75f, 1f),
        curveBlue: List<Float> = listOf(0f, 0.25f, 0.5f, 0.75f, 1f),
        saturation: Float = 0f,
        vibrance: Float = 0f,
        temperature: Float = 0f,
        tint: Float = 0f,
        shadowHue: Float = 0.58f,
        shadowSat: Float = 0f,
        highlightHue: Float = 0.11f,
        highlightSat: Float = 0f,
        halationThreshold: Float = 0.82f,
        halationIntensity: Float = 0f,
        vignetteRadius: Float = 0.85f,
        vignetteSoftness: Float = 0.35f,
        filmGrain: Float = 0f,
        lutId: String? = null,
        lutName: String? = null,
        lutIntensity: Float = 0.85f,
        lockedWhiteBalanceKelvin: Int? = null,
        lockedExposureEv: Float? = null
    ): PixiPreset {
        val curveMap = mapOf(
            CCParamKeys.CURVE_M0 to curveMaster[0], CCParamKeys.CURVE_M1 to curveMaster[1],
            CCParamKeys.CURVE_M2 to curveMaster[2], CCParamKeys.CURVE_M3 to curveMaster[3],
            CCParamKeys.CURVE_M4 to curveMaster[4],
            CCParamKeys.CURVE_R0 to curveRed[0], CCParamKeys.CURVE_R1 to curveRed[1],
            CCParamKeys.CURVE_R2 to curveRed[2], CCParamKeys.CURVE_R3 to curveRed[3],
            CCParamKeys.CURVE_R4 to curveRed[4],
            CCParamKeys.CURVE_G0 to curveGreen[0], CCParamKeys.CURVE_G1 to curveGreen[1],
            CCParamKeys.CURVE_G2 to curveGreen[2], CCParamKeys.CURVE_G3 to curveGreen[3],
            CCParamKeys.CURVE_G4 to curveGreen[4],
            CCParamKeys.CURVE_B0 to curveBlue[0], CCParamKeys.CURVE_B1 to curveBlue[1],
            CCParamKeys.CURVE_B2 to curveBlue[2], CCParamKeys.CURVE_B3 to curveBlue[3],
            CCParamKeys.CURVE_B4 to curveBlue[4]
        )

        val layers = listOf(
            CCLayer(
                id = DefaultCCLayers.ID_TONE,
                type = CCLayerType.TONE_EXPOSURE,
                name = "Tone & Exposure",
                enabled = true,
                opacity = 1.0f,
                params = mapOf(
                    CCParamKeys.EXPOSURE to exposure,
                    CCParamKeys.CONTRAST to contrast,
                    CCParamKeys.HIGHLIGHTS to highlights,
                    CCParamKeys.SHADOWS to shadows,
                    CCParamKeys.FADE to fade,
                    CCParamKeys.CLARITY to clarity,
                    CCParamKeys.SHARPNESS to sharpness,
                    CCParamKeys.NOISE_REDUCTION to noiseReduction
                )
            ),
            CCLayer(
                id = DefaultCCLayers.ID_CURVE,
                type = CCLayerType.RGB_TONE_CURVE,
                name = "RGB Tone Curve",
                enabled = true,
                opacity = 1.0f,
                params = curveMap
            ),
            CCLayer(
                id = DefaultCCLayers.ID_COLOR,
                type = CCLayerType.COLOR_SPLIT_TONE,
                name = "Color & Split Tone",
                enabled = true,
                opacity = 1.0f,
                params = mapOf(
                    CCParamKeys.SATURATION to saturation,
                    CCParamKeys.VIBRANCE to vibrance,
                    CCParamKeys.TEMPERATURE to temperature,
                    CCParamKeys.TINT to tint,
                    CCParamKeys.SHADOW_HUE to shadowHue,
                    CCParamKeys.SHADOW_SAT to shadowSat,
                    CCParamKeys.HIGHLIGHT_HUE to highlightHue,
                    CCParamKeys.HIGHLIGHT_SAT to highlightSat
                )
            ),
            CCLayer(
                id = DefaultCCLayers.ID_OPTICS,
                type = CCLayerType.CINEMA_OPTICS,
                name = "Cinema Optics",
                enabled = true,
                opacity = 1.0f,
                params = mapOf(
                    CCParamKeys.HALATION_THRESHOLD to halationThreshold,
                    CCParamKeys.HALATION_INTENSITY to halationIntensity,
                    CCParamKeys.VIGNETTE_RADIUS to vignetteRadius,
                    CCParamKeys.VIGNETTE_SOFTNESS to vignetteSoftness,
                    CCParamKeys.FILM_GRAIN to filmGrain
                )
            ),
            CCLayer(
                id = DefaultCCLayers.ID_LUT,
                type = CCLayerType.LUT_3D,
                name = "3D LUT Layer",
                enabled = lutId != null,
                opacity = 1.0f,
                params = mapOf(CCParamKeys.LUT_INTENSITY to lutIntensity)
            )
        )

        return PixiPreset(
            id = id,
            name = name,
            createdAtEpochMs = FACTORY_EPOCH_MS,
            layers = layers,
            activeLutId = lutId,
            activeLutName = lutName,
            activeLutPath = null,
            category = category,
            isFactory = true,
            description = description,
            lockedWhiteBalanceKelvin = lockedWhiteBalanceKelvin,
            lockedExposureEv = lockedExposureEv,
            previewShadowHex = shadowHex,
            previewMidtoneHex = midtoneHex,
            previewHighlightHex = highlightHex
        )
    }

    /**
     * Generates concise monochrome hardware badges for the active layers inside any preset.
     */
    fun computeLayerBadges(preset: PixiPreset): List<String> =
        computeLayerBadges(preset.layers, preset.activeLutId, preset.lockedWhiteBalanceKelvin)

    fun computeLayerBadges(
        layers: List<CCLayer>,
        activeLutId: String?,
        lockedWhiteBalanceKelvin: Int? = null
    ): List<String> {
        val badges = mutableListOf<String>()
        if (activeLutId != null) badges.add("LUT")
        val curve = layers.firstOrNull { it.type == CCLayerType.RGB_TONE_CURVE && it.enabled }
        if (curve != null) {
            val defaults = DefaultCCLayers.defaultCurveParams()
            val modified = defaults.any { (k, defVal) -> abs(curve.param(k, defVal) - defVal) > 0.015f }
            if (modified) badges.add("CURVE")
        }
        val color = layers.firstOrNull { it.type == CCLayerType.COLOR_SPLIT_TONE && it.enabled }
        if (color != null) {
            if (color.param(CCParamKeys.SATURATION) <= -0.85f) {
                badges.add("B&W")
            } else if (color.param(CCParamKeys.SHADOW_SAT) > 0.08f || color.param(CCParamKeys.HIGHLIGHT_SAT) > 0.08f) {
                badges.add("SPLIT")
            }
        }
        val optics = layers.firstOrNull { it.type == CCLayerType.CINEMA_OPTICS && it.enabled }
        if (optics != null) {
            if (optics.param(CCParamKeys.HALATION_INTENSITY) > 0.10f) badges.add("HALATION")
            if (optics.param(CCParamKeys.FILM_GRAIN) > 0.12f) badges.add("GRAIN")
        }
        val tone = layers.firstOrNull { it.type == CCLayerType.TONE_EXPOSURE && it.enabled }
        if (tone != null && tone.param(CCParamKeys.FADE) > 0.10f) {
            badges.add("MATTE")
        }
        if (lockedWhiteBalanceKelvin != null) badges.add("${lockedWhiteBalanceKelvin}K")
        if (badges.isEmpty()) badges.add("GRADE")
        return badges.take(4)
    }

    /**
     * Synthesizes a 3-tone color palette preview swatch (Shadow / Midtone / Highlight) from any
     * live CC stack so custom user presets display an authentic visual signature card.
     */
    fun derivePreviewSwatch(layers: List<CCLayer>, lutId: String? = null): Triple<Long, Long, Long> {
        val color = layers.firstOrNull { it.type == CCLayerType.COLOR_SPLIT_TONE }
        val tone = layers.firstOrNull { it.type == CCLayerType.TONE_EXPOSURE }
        val sat = (color?.param(CCParamKeys.SATURATION, 0f) ?: 0f)
        if (sat <= -0.85f || lutId == CubeLutParser.BUILTIN_MONO_400 || lutId == CubeLutParser.BUILTIN_TRIX_400 || lutId == CubeLutParser.BUILTIN_INFRARED_BW) {
            val fade = (tone?.param(CCParamKeys.FADE, 0f) ?: 0f).coerceIn(0f, 1f)
            val s = (12 + (fade * 36).toInt()).coerceIn(0, 255)
            return Triple(packRgb(s, s, s), packRgb(108, 108, 112), packRgb(236, 236, 240))
        }
        val temp = color?.param(CCParamKeys.TEMPERATURE, 0f) ?: 0f
        val tint = color?.param(CCParamKeys.TINT, 0f) ?: 0f
        val fade = tone?.param(CCParamKeys.FADE, 0f) ?: 0f
        val sHue = color?.param(CCParamKeys.SHADOW_HUE, 0.58f) ?: 0.58f
        val sSat = (color?.param(CCParamKeys.SHADOW_SAT, 0f) ?: 0f).coerceIn(0f, 1f)
        val hHue = color?.param(CCParamKeys.HIGHLIGHT_HUE, 0.11f) ?: 0.11f
        val hSat = (color?.param(CCParamKeys.HIGHLIGHT_SAT, 0f) ?: 0f).coerceIn(0f, 1f)

        val sRgb = hueToRgb(sHue)
        val hRgb = hueToRgb(hHue)
        val shadowBase = 0.10f + fade * 0.16f
        val sr = (shadowBase + (sRgb.first - 0.5f) * sSat * 0.22f + temp * 0.06f).coerceIn(0.03f, 0.45f)
        val sg = (shadowBase + (sRgb.second - 0.5f) * sSat * 0.22f - tint * 0.05f).coerceIn(0.03f, 0.45f)
        val sb = (shadowBase + (sRgb.third - 0.5f) * sSat * 0.22f - temp * 0.08f).coerceIn(0.03f, 0.48f)

        val mr = (0.48f + temp * 0.20f + tint * 0.06f + sat * 0.08f).coerceIn(0.15f, 0.88f)
        val mg = (0.47f - tint * 0.14f + sat * 0.04f).coerceIn(0.15f, 0.85f)
        val mb = (0.48f - temp * 0.22f + tint * 0.06f + sat * 0.06f).coerceIn(0.15f, 0.88f)

        val hr = (0.86f + (hRgb.first - 0.5f) * hSat * 0.24f + temp * 0.10f).coerceIn(0.55f, 0.99f)
        val hg = (0.85f + (hRgb.second - 0.5f) * hSat * 0.24f - tint * 0.06f).coerceIn(0.55f, 0.99f)
        val hb = (0.83f + (hRgb.third - 0.5f) * hSat * 0.24f - temp * 0.12f).coerceIn(0.50f, 0.99f)

        return Triple(
            packRgb((sr * 255).toInt(), (sg * 255).toInt(), (sb * 255).toInt()),
            packRgb((mr * 255).toInt(), (mg * 255).toInt(), (mb * 255).toInt()),
            packRgb((hr * 255).toInt(), (hg * 255).toInt(), (hb * 255).toInt())
        )
    }

    private fun hueToRgb(h: Float): Triple<Float, Float, Float> {
        val x = (h % 1f + 1f) % 1f
        val r = (abs(x * 6f - 3f) - 1f).coerceIn(0f, 1f)
        val g = (2f - abs(x * 6f - 2f)).coerceIn(0f, 1f)
        val b = (2f - abs(x * 6f - 4f)).coerceIn(0f, 1f)
        return Triple(r, g, b)
    }

    private fun packRgb(r: Int, g: Int, b: Int): Long =
        0xFF000000L or ((r.coerceIn(0, 255).toLong() shl 16)) or
            ((g.coerceIn(0, 255).toLong() shl 8)) or b.coerceIn(0, 255).toLong()
}
