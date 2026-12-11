package com.example.pixizero.gl

/**
 * Single-pass OpenGL ES 3.0 GLSL Uber-Shader for PIXI ZERO.
 * Executes all 5 reorderable Color Correction layers in dynamic `uLayerOrder[5]` sequence:
 *  0 = Tone & Exposure
 *  1 = 5-Point RGB Tone Curve (baked 256x1 `GL_TEXTURE_2D` LUT)
 *  2 = Color & Split Tone
 *  3 = 3D `.cube` LUT (`GL_TEXTURE_3D` trilinear lookup)
 *  4 = Cinema Optics (Halation Glow, Radial Vignette, 35mm Film Grain)
 * Plus preview-only Split-Screen Wipe (`RAW | GRADED`), Focus Peaking, and `>95%` Highlight Zebras —
 * all in ONE single GPU pass (<2ms per frame) directly from `GL_TEXTURE_EXTERNAL_OES`.
 */
object PixiUberShader {

    const val VERTEX_SHADER: String = """#version 300 es
precision highp float;

layout(location = 0) in vec4 aPosition;
layout(location = 1) in vec4 aTexCoord;

out vec2 vScreenUv;

void main() {
    gl_Position = aPosition;
    vScreenUv = aTexCoord.xy;
}
"""

    const val FRAGMENT_SHADER: String = """#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision highp float;
precision mediump sampler3D;

in vec2 vScreenUv;

uniform mat4 uTexMatrix;
uniform samplerExternalOES uCameraTexture;
uniform mediump sampler3D uLutTexture;
uniform sampler2D uToneCurveTexture;

uniform int uBypassCC;
uniform int uIsPreviewSurface;
uniform int uShowPeakingZebra;
uniform int uShowFalseColor;
uniform float uDesqueezeFactor;
uniform int uSplitWipeEnabled;
uniform float uSplitWipeX;
uniform float uTime;
uniform vec2 uTexelSize;

// Dynamic 5-layer execution sequence (0=Tone, 1=Curve, 2=Color, 3=LUT3D, 4=Optics)
uniform int uLayerOrder[5];

// Layer 0: Tone & Exposure
uniform float uToneMix;
uniform float uExposure;
uniform float uContrast;
uniform float uHighlights;
uniform float uShadows;

// Layer 1: 5-Point RGB Tone Curve (256x1 GL_TEXTURE_2D)
uniform float uToneCurveMix;

// Layer 2: Color & Split Tone
uniform float uColorMix;
uniform float uSaturation;
uniform float uVibrance;
uniform float uTemperature;
uniform float uTint;
uniform float uShadowHue;
uniform float uShadowSat;
uniform float uHighlightHue;
uniform float uHighlightSat;

// Layer 3: 3D LUT
uniform int uHasLut;
uniform float uLutSize;
uniform float uLutIntensity;

// Layer 4: Cinema Optics
uniform float uOpticsMix;
uniform float uHalationThreshold;
uniform float uHalationIntensity;
uniform float uVignetteRadius;
uniform float uVignetteSoftness;
uniform float uFilmGrain;

out vec4 fragColor;

float calcLuma(vec3 c) {
    return dot(c, vec3(0.2126, 0.7152, 0.0722));
}

vec3 hueToRgb(float h) {
    vec3 k = vec3(1.0, 2.0 / 3.0, 1.0 / 3.0);
    vec3 p = abs(fract(vec3(h) + k) * 6.0 - 3.0);
    return clamp(p - 1.0, 0.0, 1.0);
}

float hashGrain(vec2 p, float t) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031 + t * 0.0731);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z) - 0.5;
}

vec3 applyToneLayer(vec3 color) {
    if (uToneMix <= 0.001) return color;
    vec3 toneColor = color;
    toneColor *= pow(2.0, uExposure);
    float contrastFactor = 1.0 + uContrast * 0.85;
    toneColor = (toneColor - 0.5) * contrastFactor + 0.5;

    float luma = calcLuma(clamp(toneColor, 0.0, 1.0));
    float shadowMask = pow(1.0 - luma, 2.0);
    float highlightMask = pow(luma, 2.0);
    toneColor += toneColor * (uShadows * 0.55 * shadowMask);
    toneColor += (vec3(1.0) - toneColor) * (uHighlights * 0.45 * highlightMask);
    return mix(color, clamp(toneColor, 0.0, 1.0), uToneMix);
}

vec3 applyToneCurveLayer(vec3 color) {
    if (uToneCurveMix <= 0.001) return color;
    vec3 clamped = clamp(color, 0.0, 1.0);
    float r = texture(uToneCurveTexture, vec2(clamped.r, 0.5)).r;
    float g = texture(uToneCurveTexture, vec2(clamped.g, 0.5)).g;
    float b = texture(uToneCurveTexture, vec2(clamped.b, 0.5)).b;
    return mix(color, vec3(r, g, b), uToneCurveMix);
}

vec3 applyColorLayer(vec3 color) {
    if (uColorMix <= 0.001) return color;
    vec3 cColor = color;
    cColor.r += uTemperature * 0.14 + uTint * 0.06;
    cColor.g -= uTint * 0.08;
    cColor.b -= uTemperature * 0.14 + uTint * 0.06;
    cColor = clamp(cColor, 0.0, 1.0);

    float luma = calcLuma(cColor);
    float maxC = max(cColor.r, max(cColor.g, cColor.b));
    float minC = min(cColor.r, min(cColor.g, cColor.b));
    float satAmount = maxC - minC;
    float vibBoost = uVibrance * (1.0 - satAmount) * 0.75;
    float totalSat = clamp(1.0 + uSaturation + vibBoost, 0.0, 2.2);
    cColor = mix(vec3(luma), cColor, totalSat);

    if (uShadowSat > 0.001 || uHighlightSat > 0.001) {
        float splitLuma = clamp(calcLuma(cColor), 0.0, 1.0);
        vec3 shTint = hueToRgb(uShadowHue);
        vec3 hiTint = hueToRgb(uHighlightHue);
        float shWeight = (1.0 - splitLuma) * (1.0 - splitLuma) * uShadowSat * 0.35;
        float hiWeight = splitLuma * splitLuma * uHighlightSat * 0.35;
        cColor = mix(cColor, shTint * (splitLuma + 0.15), shWeight);
        cColor = mix(cColor, hiTint * (0.5 + splitLuma * 0.5), hiWeight);
    }
    return mix(color, clamp(cColor, 0.0, 1.0), uColorMix);
}

vec3 applyLut3DLayer(vec3 color) {
    if (uHasLut != 1 || uLutIntensity <= 0.001) return color;
    float scale = (uLutSize - 1.0) / uLutSize;
    float offset = 0.5 / uLutSize;
    vec3 lutCoord = clamp(color, 0.0, 1.0) * scale + offset;
    vec3 lutColor = texture(uLutTexture, lutCoord).rgb;
    return mix(color, lutColor, clamp(uLutIntensity, 0.0, 1.0));
}

vec3 applyCinemaOpticsLayer(vec3 color, vec2 sampleTexCoord, vec2 activeFrameUv) {
    if (uOpticsMix <= 0.001) return color;
    vec3 optColor = color;

    if (uHalationIntensity > 0.005) {
        vec2 stepUv = uTexelSize * 4.5;
        vec3 s1 = texture(uCameraTexture, sampleTexCoord + vec2( stepUv.x,  stepUv.y)).rgb;
        vec3 s2 = texture(uCameraTexture, sampleTexCoord + vec2(-stepUv.x,  stepUv.y)).rgb;
        vec3 s3 = texture(uCameraTexture, sampleTexCoord + vec2( stepUv.x, -stepUv.y)).rgb;
        vec3 s4 = texture(uCameraTexture, sampleTexCoord + vec2(-stepUv.x, -stepUv.y)).rgb;
        vec3 bloom = (s1 + s2 + s3 + s4) * 0.25;
        float bloomLuma = calcLuma(bloom);
        float glowMask = smoothstep(uHalationThreshold, 1.0, bloomLuma);
        vec3 halationTint = vec3(1.0, 0.42, 0.18);
        optColor += halationTint * bloom * glowMask * uHalationIntensity * 0.75;
    }

    float dist = distance(activeFrameUv, vec2(0.5, 0.5));
    float vig = smoothstep(uVignetteRadius, uVignetteRadius - max(uVignetteSoftness, 0.02), dist);
    float vigStrength = clamp((1.0 - uVignetteRadius) * 1.4, 0.0, 1.0);
    optColor *= mix(1.0, vig, vigStrength);

    if (uFilmGrain > 0.005) {
        float grain = hashGrain(gl_FragCoord.xy, uTime);
        float midtoneMask = 1.0 - abs(calcLuma(optColor) - 0.5) * 1.2;
        optColor += vec3(grain * uFilmGrain * 0.22 * clamp(midtoneMask, 0.3, 1.0));
    }

    return mix(color, clamp(optColor, 0.0, 1.0), uOpticsMix);
}

/**
 * Cinema False Color IRE Exposure Map (ARRI / SmallHD calibrated bands).
 * Maps luminance (0.0-1.0 IRE) to exposure zones so cinematographers nail skin tones & clipping.
 */
vec3 mapFalseColorIre(float ire) {
    if (ire < 0.05) return vec3(0.42, 0.08, 0.78);       // <5% Crushed blacks (Purple)
    if (ire < 0.15) return vec3(0.08, 0.28, 0.88);       // 5-15% Deep shadows (Blue)
    if (ire < 0.25) return vec3(0.05, 0.72, 0.85);       // 15-25% Low shadows (Cyan)
    if (ire >= 0.42 && ire <= 0.48) return vec3(0.18, 0.84, 0.30); // 42-48% 18% Middle Gray (Green)
    if (ire >= 0.52 && ire <= 0.58) return vec3(0.96, 0.52, 0.68); // 52-58% Skin-Tone Exposure (Pink)
    if (ire >= 0.78 && ire < 0.88) return vec3(0.98, 0.86, 0.14);  // 78-88% High Key (Yellow)
    if (ire >= 0.88 && ire <= 0.95) return vec3(1.00, 0.48, 0.08); // 88-95% Near Clip (Orange)
    if (ire > 0.95) return vec3(0.95, 0.10, 0.14);       // >95% Clipped Highlights (Red)
    return vec3(ire);
}

void main() {
    // Anamorphic De-Squeeze (1.0x, 1.33x, 1.55x, 2.0x) in display UV space before OES transform
    float desqueeze = max(uDesqueezeFactor, 1.0);
    vec2 activeUv = vScreenUv;
    if (desqueeze > 1.001) {
        activeUv.y = (vScreenUv.y - 0.5) * desqueeze + 0.5;
        if (activeUv.y < 0.0 || activeUv.y > 1.0) {
            fragColor = vec4(0.02, 0.02, 0.02, 1.0); // #050505 cinema letterbox bar
            return;
        }
    }
    vec2 sampleTexCoord = (uTexMatrix * vec4(activeUv, 0.0, 1.0)).xy;

    vec4 rawSample = texture(uCameraTexture, sampleTexCoord);
    vec3 color = rawSample.rgb;

    // Preview-only vertical split-screen wipe: left of divider = RAW, right = GRADED
    bool isRawSplitSide = (uIsPreviewSurface == 1 && uSplitWipeEnabled == 1 && vScreenUv.x < uSplitWipeX);

    if (uBypassCC == 0 && !isRawSplitSide) {
        for (int i = 0; i < 5; i++) {
            int layerCode = uLayerOrder[i];
            if (layerCode == 0) {
                color = applyToneLayer(color);
            } else if (layerCode == 1) {
                color = applyToneCurveLayer(color);
            } else if (layerCode == 2) {
                color = applyColorLayer(color);
            } else if (layerCode == 3) {
                color = applyLut3DLayer(color);
            } else if (layerCode == 4) {
                color = applyCinemaOpticsLayer(color, sampleTexCoord, activeUv);
            }
        }
    }

    // Viewfinder-only Cinema False Color IRE Exposure Map (never burned into photos or MP4s)
    if (uIsPreviewSurface == 1 && uShowFalseColor == 1) {
        float ire = calcLuma(clamp(color, 0.0, 1.0));
        color = mapFalseColorIre(ire);
    } else if (uIsPreviewSurface == 1 && uShowPeakingZebra == 1) {
        // Viewfinder-only Focus Peaking & >95% Highlight Zebras
        float luma = calcLuma(color);
        if (luma > 0.95) {
            float stripe = step(0.5, fract((gl_FragCoord.x + gl_FragCoord.y + uTime * 28.0) / 14.0));
            color = mix(vec3(0.05), vec3(1.0), stripe);
        } else {
            float lR = calcLuma(texture(uCameraTexture, sampleTexCoord + vec2(uTexelSize.x, 0.0)).rgb);
            float lL = calcLuma(texture(uCameraTexture, sampleTexCoord - vec2(uTexelSize.x, 0.0)).rgb);
            float lU = calcLuma(texture(uCameraTexture, sampleTexCoord + vec2(0.0, uTexelSize.y)).rgb);
            float lD = calcLuma(texture(uCameraTexture, sampleTexCoord - vec2(0.0, uTexelSize.y)).rgb);
            float edge = abs(lR - lL) + abs(lU - lD);
            if (edge > 0.28) {
                color = mix(color, vec3(1.0, 1.0, 1.0), clamp((edge - 0.28) * 3.5, 0.0, 0.95));
            }
        }
    }

    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
"""
}
