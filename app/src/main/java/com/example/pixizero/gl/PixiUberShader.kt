package com.example.pixizero.gl

/**
 * Single-pass OpenGL ES 3.0 GLSL Uber-Shader for PIXI ZERO.
 * Executes all 5 reorderable Color Correction layers in dynamic `uLayerOrder[5]` sequence:
 *  0 = Tone & Exposure
 *  1 = 5-Point RGB Tone Curve (baked 256x1 `GL_TEXTURE_2D` LUT, including multi-preset merged curves)
 *  2 = Color & Split Tone
 *  3 = Multi-Slot 3D `.cube` LUT (`uLutTex0`, `uLutTex1`, `uLutTex2` with weights & blend modes)
 *  4 = Cinema Optics (Halation Glow, Radial Vignette, 35mm Film Grain)
 * Plus front-sensor shadow-lift calibration (`uFrontSensorBoost`), preview-only Split-Screen Wipe,
 * independent Focus Peaking, `>95%` Highlight Zebras, and False Color IRE Exposure Map —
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
uniform mediump sampler3D uLutTex0;
uniform mediump sampler3D uLutTex1;
uniform mediump sampler3D uLutTex2;
uniform sampler2D uToneCurveTexture;

uniform int uBypassCC;
uniform int uIsPreviewSurface;
uniform int uShowFocusPeaking;
uniform int uShowZebras;
uniform int uShowFalseColor;
uniform float uFrontSensorBoost;
uniform float uDesqueezeFactor;
uniform int uSplitWipeEnabled;
uniform float uSplitWipeX;
uniform vec3 uSplitScreenXAxis;
uniform vec3 uScreenYAxis;
uniform int uLoupeEnabled;
uniform vec2 uLoupeCenterScreen;
uniform vec2 uLoupeCenterUv;
uniform vec2 uLoupeScale;
uniform float uLoupeRadius;
uniform float uLoupeZoom;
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
uniform float uFade;
uniform float uClarity;
uniform float uSharpness;
uniform float uNoiseReduction;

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

// Layer 3: Multi-Preset 3-Slot 3D LUTs (simultaneous single-pass trilinear lookups)
uniform int uLutActive[3];
uniform float uLutSize[3];
uniform float uLutWeight[3];
uniform int uLutBlendMode[3];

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

vec3 setColorLuminance(vec3 c, float targetLuma) {
    float d = targetLuma - calcLuma(c);
    vec3 res = c + vec3(d);
    float l = calcLuma(res);
    float n = min(res.r, min(res.g, res.b));
    float x = max(res.r, max(res.g, res.b));
    if (n < 0.0) {
        res = vec3(l) + ((res - vec3(l)) * l) / max(l - n, 0.0001);
    }
    if (x > 1.0) {
        res = vec3(l) + ((res - vec3(l)) * (1.0 - l)) / max(x - l, 0.0001);
    }
    return clamp(res, 0.0, 1.0);
}

vec3 blendRgbMode(vec3 base, vec3 top, int mode, float weight) {
    vec3 b = clamp(base, 0.0, 1.0);
    vec3 t = clamp(top, 0.0, 1.0);
    vec3 blended;
    if (mode == 1) {
        // MULTIPLY
        blended = b * t;
    } else if (mode == 2) {
        // SCREEN
        blended = vec3(1.0) - (vec3(1.0) - b) * (vec3(1.0) - t);
    } else if (mode == 3) {
        // OVERLAY
        vec3 low = 2.0 * b * t;
        vec3 high = vec3(1.0) - 2.0 * (vec3(1.0) - b) * (vec3(1.0) - t);
        blended = mix(low, high, step(vec3(0.5), b));
    } else if (mode == 4) {
        // SOFT LIGHT
        blended = (vec3(1.0) - 2.0 * t) * b * b + 2.0 * t * b;
    } else if (mode == 5) {
        // COLOR (apply hue/sat of top, keep base luminance)
        blended = setColorLuminance(t, calcLuma(b));
    } else if (mode == 6) {
        // LUMINOSITY (apply luminance of top, keep base chroma)
        blended = setColorLuminance(b, calcLuma(t));
    } else {
        // NORMAL
        blended = t;
    }
    return mix(b, clamp(blended, 0.0, 1.0), clamp(weight, 0.0, 1.0));
}

vec3 applyToneLayer(vec3 color, vec2 sampleTexCoord) {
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

    // Clarity / Micro-Contrast (fast single-pass 5-tap cross unsharp mask weighted to midtones)
    if (abs(uClarity) > 0.005) {
        vec2 cStep = uTexelSize * 2.2;
        vec3 n1 = texture(uCameraTexture, sampleTexCoord + vec2( cStep.x, 0.0)).rgb;
        vec3 n2 = texture(uCameraTexture, sampleTexCoord + vec2(-cStep.x, 0.0)).rgb;
        vec3 n3 = texture(uCameraTexture, sampleTexCoord + vec2(0.0,  cStep.y)).rgb;
        vec3 n4 = texture(uCameraTexture, sampleTexCoord + vec2(0.0, -cStep.y)).rgb;
        vec3 localAvg = (color + n1 + n2 + n3 + n4) * 0.2;
        float midWeight = clamp(1.0 - abs(luma - 0.5) * 1.65, 0.15, 1.0);
        toneColor += (color - localAvg) * (uClarity * 1.35 * midWeight);
    }

    // Edge-Preserving Noise Reduction / Smoothness (fast single-pass 5-tap bilateral filter)
    if (uNoiseReduction > 0.005) {
        vec2 nrStep = uTexelSize * 1.5;
        vec3 s1 = texture(uCameraTexture, sampleTexCoord + vec2( nrStep.x, 0.0)).rgb;
        vec3 s2 = texture(uCameraTexture, sampleTexCoord + vec2(-nrStep.x, 0.0)).rgb;
        vec3 s3 = texture(uCameraTexture, sampleTexCoord + vec2(0.0,  nrStep.y)).rgb;
        vec3 s4 = texture(uCameraTexture, sampleTexCoord + vec2(0.0, -nrStep.y)).rgb;
        float sigma = 0.012 + uNoiseReduction * 0.035;
        float w1 = exp(-dot(s1 - color, s1 - color) / sigma);
        float w2 = exp(-dot(s2 - color, s2 - color) / sigma);
        float w3 = exp(-dot(s3 - color, s3 - color) / sigma);
        float w4 = exp(-dot(s4 - color, s4 - color) / sigma);
        vec3 smoothSample = (color + s1 * w1 + s2 * w2 + s3 * w3 + s4 * w4) / (1.0 + w1 + w2 + w3 + w4);
        toneColor += (smoothSample - color) * (uNoiseReduction * 0.85);
    }

    // Fine Edge Sharpness (single-pass 5-tap unsharp mask with soft halo clamp)
    if (uSharpness > 0.005) {
        vec2 shStep = uTexelSize * 1.05;
        vec3 e1 = texture(uCameraTexture, sampleTexCoord + vec2( shStep.x, 0.0)).rgb;
        vec3 e2 = texture(uCameraTexture, sampleTexCoord + vec2(-shStep.x, 0.0)).rgb;
        vec3 e3 = texture(uCameraTexture, sampleTexCoord + vec2(0.0,  shStep.y)).rgb;
        vec3 e4 = texture(uCameraTexture, sampleTexCoord + vec2(0.0, -shStep.y)).rgb;
        vec3 highPass = color - (e1 + e2 + e3 + e4) * 0.25;
        toneColor += clamp(highPass * (uSharpness * 1.65), vec3(-0.22), vec3(0.22));
    }

    // Fade / Matte Black Point Lift
    if (uFade > 0.005) {
        float lift = uFade * 0.18;
        toneColor = clamp(toneColor, 0.0, 1.0) * (1.0 - lift * 0.72) + vec3(lift);
    }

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

vec3 sampleLutSlot(mediump sampler3D tex, float lutSize, vec3 color) {
    float sz = max(lutSize, 2.0);
    float scale = (sz - 1.0) / sz;
    float offset = 0.5 / sz;
    vec3 lutCoord = clamp(color, 0.0, 1.0) * scale + offset;
    return texture(tex, lutCoord).rgb;
}

vec3 applyLut3DLayer(vec3 color) {
    vec3 outColor = color;
    if (uLutActive[0] == 1 && uLutWeight[0] > 0.001) {
        vec3 l0 = sampleLutSlot(uLutTex0, uLutSize[0], outColor);
        outColor = blendRgbMode(outColor, l0, uLutBlendMode[0], uLutWeight[0]);
    }
    if (uLutActive[1] == 1 && uLutWeight[1] > 0.001) {
        vec3 l1 = sampleLutSlot(uLutTex1, uLutSize[1], outColor);
        outColor = blendRgbMode(outColor, l1, uLutBlendMode[1], uLutWeight[1]);
    }
    if (uLutActive[2] == 1 && uLutWeight[2] > 0.001) {
        vec3 l2 = sampleLutSlot(uLutTex2, uLutSize[2], outColor);
        outColor = blendRgbMode(outColor, l2, uLutBlendMode[2], uLutWeight[2]);
    }
    return outColor;
}

vec3 applyCinemaOpticsLayer(vec3 color, vec2 sampleTexCoord, vec2 activeFrameUv) {
    if (uOpticsMix <= 0.001) return color;
    vec3 optColor = color;

    if (uHalationIntensity > 0.005) {
        vec2 stepUv = uTexelSize * 4.2;
        vec3 sL = texture(uCameraTexture, sampleTexCoord + vec2(-stepUv.x, 0.0)).rgb;
        vec3 sR = texture(uCameraTexture, sampleTexCoord + vec2( stepUv.x, 0.0)).rgb;
        vec3 sU = texture(uCameraTexture, sampleTexCoord + vec2(0.0,  stepUv.y)).rgb;
        vec3 sD = texture(uCameraTexture, sampleTexCoord + vec2(0.0, -stepUv.y)).rgb;
        vec3 bloom = (optColor + sL + sR + sU + sD) * 0.2;
        float bloomLuma = calcLuma(bloom);
        float glowMask = smoothstep(uHalationThreshold, 1.0, bloomLuma);
        vec3 halationTint = vec3(1.0, 0.42, 0.18);
        optColor += halationTint * bloom * glowMask * uHalationIntensity * 0.78;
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

vec3 mapFalseColorIre(float ire) {
    if (ire < 0.05) return vec3(0.42, 0.08, 0.78);
    if (ire < 0.15) return vec3(0.08, 0.28, 0.88);
    if (ire < 0.25) return vec3(0.05, 0.72, 0.85);
    if (ire >= 0.42 && ire <= 0.48) return vec3(0.18, 0.84, 0.30);
    if (ire >= 0.52 && ire <= 0.58) return vec3(0.96, 0.52, 0.68);
    if (ire >= 0.78 && ire < 0.88) return vec3(0.98, 0.86, 0.14);
    if (ire >= 0.88 && ire <= 0.95) return vec3(1.00, 0.48, 0.08);
    if (ire > 0.95) return vec3(0.95, 0.10, 0.14);
    return vec3(ire);
}

void main() {
    float desqueeze = max(uDesqueezeFactor, 1.0);
    vec2 activeUv = vScreenUv;
    if (desqueeze > 1.001) {
        activeUv.y = (vScreenUv.y - 0.5) * desqueeze + 0.5;
        if (activeUv.y < 0.0 || activeUv.y > 1.0) {
            fragColor = vec4(0.02, 0.02, 0.02, 1.0);
            return;
        }
    }

    // Project GL UV into exact screen-space (X: 0..1 Left->Right, Y: 0..1 Top->Bottom)
    float splitScreenX = dot(uSplitScreenXAxis, vec3(vScreenUv.x, vScreenUv.y, 1.0));
    float screenY = dot(uScreenYAxis, vec3(vScreenUv.x, vScreenUv.y, 1.0));

    // Zero-Lag Single-Pass 2.5x Focus Assist Loupe Magnifier (Preview-only)
    bool inLoupe = false;
    bool isLoupeRing = false;
    bool isLoupeShadowEdge = false;
    bool isLoupeCrosshair = false;
    if (uIsPreviewSurface == 1 && uLoupeEnabled == 1) {
        vec2 delta = (vec2(splitScreenX, screenY) - uLoupeCenterScreen) * uLoupeScale;
        float dist = length(delta);
        if (dist <= uLoupeRadius) {
            inLoupe = true;
            vec2 centerUv = uLoupeCenterUv;
            if (desqueeze > 1.001) {
                centerUv.y = (centerUv.y - 0.5) * desqueeze + 0.5;
            }
            float zoom = max(uLoupeZoom, 1.0);
            activeUv = clamp(centerUv + (activeUv - centerUv) / zoom, vec2(0.0), vec2(1.0));
            if (dist >= uLoupeRadius - 0.0055) {
                isLoupeRing = true;
            } else {
                float ax = abs(delta.x);
                float ay = abs(delta.y);
                bool hBar = (ay < 0.0022 && ax > 0.009 && ax < 0.028);
                bool vBar = (ax < 0.0022 && ay > 0.009 && ay < 0.028);
                isLoupeCrosshair = hBar || vBar;
            }
        } else if (dist <= uLoupeRadius + 0.0065) {
            isLoupeShadowEdge = true;
        }
    }

    vec2 sampleTexCoord = (uTexMatrix * vec4(activeUv, 0.0, 1.0)).xy;

    vec4 rawSample = texture(uCameraTexture, sampleTexCoord);
    vec3 color = rawSample.rgb;

    // Calibrated front-sensor shadow-lift curve (+0.35 EV equivalent) with soft highlight roll-off
    if (uFrontSensorBoost > 0.001) {
        float liftGain = pow(2.0, uFrontSensorBoost);
        float rawLuma = calcLuma(color);
        float shadowWeight = 1.0 - smoothstep(0.32, 0.90, rawLuma);
        vec3 lifted = color * mix(1.0, liftGain, 0.42 + 0.58 * shadowWeight);
        lifted = lifted / (1.0 + max(lifted - vec3(0.85), vec3(0.0)) * 0.65);
        color = clamp(lifted, 0.0, 1.0);
    }

    bool isRawSplitSide = (uIsPreviewSurface == 1 && uSplitWipeEnabled == 1 && splitScreenX < uSplitWipeX && !inLoupe);

    if (uBypassCC == 0 && !isRawSplitSide) {
        for (int i = 0; i < 5; i++) {
            int layerCode = uLayerOrder[i];
            if (layerCode == 0) {
                color = applyToneLayer(color, sampleTexCoord);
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

    // Viewfinder-only monitoring overlays (never burned into photos or MP4s)
    if (uIsPreviewSurface == 1 && uShowFalseColor == 1 && !inLoupe) {
        float ire = calcLuma(clamp(color, 0.0, 1.0));
        color = mapFalseColorIre(ire);
    } else if (uIsPreviewSurface == 1) {
        bool zebraApplied = false;
        if (uShowZebras == 1 && !inLoupe) {
            float luma = calcLuma(color);
            if (luma > 0.95) {
                float stripe = step(0.5, fract((gl_FragCoord.x + gl_FragCoord.y + uTime * 28.0) / 14.0));
                color = mix(vec3(0.05), vec3(1.0), stripe);
                zebraApplied = true;
            }
        }
        bool peakingActive = (uShowFocusPeaking == 1 || inLoupe);
        if (peakingActive && !zebraApplied) {
            vec2 peakStep = inLoupe ? (uTexelSize * 0.85) : uTexelSize;
            float lR = calcLuma(texture(uCameraTexture, sampleTexCoord + vec2(peakStep.x, 0.0)).rgb);
            float lL = calcLuma(texture(uCameraTexture, sampleTexCoord - vec2(peakStep.x, 0.0)).rgb);
            float lU = calcLuma(texture(uCameraTexture, sampleTexCoord + vec2(0.0, peakStep.y)).rgb);
            float lD = calcLuma(texture(uCameraTexture, sampleTexCoord - vec2(0.0, peakStep.y)).rgb);
            float edge = abs(lR - lL) + abs(lU - lD);
            float thresh = inLoupe ? 0.22 : 0.28;
            if (edge > thresh) {
                color = mix(color, vec3(1.0, 1.0, 1.0), clamp((edge - thresh) * 3.8, 0.0, 0.95));
            }
        }
        if (isLoupeCrosshair) {
            color = mix(color, vec3(1.0), 0.72);
        }
        if (isLoupeRing) {
            color = vec3(1.0);
        } else if (isLoupeShadowEdge) {
            color = vec3(0.02);
        }
    }

    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
"""
}
