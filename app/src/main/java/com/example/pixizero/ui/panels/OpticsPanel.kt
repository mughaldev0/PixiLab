package com.example.pixizero.ui.panels

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.pixizero.state.CCLayerType
import com.example.pixizero.state.CCParamKeys
import com.example.pixizero.state.CameraCommandBus
import com.example.pixizero.state.CameraState
import com.example.pixizero.state.DefaultCCLayers
import com.example.pixizero.state.ExposureMeteringMode
import com.example.pixizero.state.formatShutterSpeed
import com.example.ui.theme.PixiBorderHairline
import com.example.ui.theme.PixiBorderStrong
import com.example.ui.theme.PixiMutedDim
import com.example.ui.theme.PixiObsidian
import com.example.ui.theme.PixiObsidianElevated
import com.example.ui.theme.PixiPitchBlack
import com.example.ui.theme.PixiPureWhite
import com.example.ui.theme.PixiSecondarySilver
import kotlin.math.abs
import kotlin.math.roundToInt

private val ISO_STOPS = listOf(50, 100, 160, 200, 320, 400, 640, 800, 1250, 1600, 2500, 3200, 6400)
private val SHUTTER_STOPS_NS = listOf(
    125_000L,       // 1/8000s
    250_000L,       // 1/4000s
    500_000L,       // 1/2000s
    1_000_000L,     // 1/1000s
    2_000_000L,     // 1/500s
    4_000_000L,     // 1/250s
    8_000_000L,     // 1/125s
    16_666_666L,    // 1/60s
    33_333_333L,    // 1/30s
    66_666_666L,    // 1/15s
    125_000_000L,   // 1/8s
    250_000_000L,   // 1/4s
    500_000_000L,   // 1/2s
    1_000_000_000L  // 1.0s
)

/**
 * Tab 1 — OPTICS (Vertical Scrollable Pro Manual & Tonal Detail Workspace).
 * Unified vertical stack containing:
 * 1. Exposure Metering Mode (`Matrix`, `Center`, `Spot`)
 * 2. Exposure Compensation (`EV`: -3.0 to +3.0)
 * 3. Sensor Sensitivity (`ISO`: Auto + 50..6400)
 * 4. Shutter Speed (`S`: Auto + 1/8000s..1s)
 * 5. Optical Focus (`AF / MF` + Diopter ruler + Focus Peaking shortcut)
 * 6. White Balance (`Auto` + Kelvin 2500K–8500K + Green/Magenta Tint -50..+50)
 * 7. Dynamic Range & Tonal Detail (Live single-pass GPU shader controls:
 *    Highlights, Shadows, Contrast, Blacks/Fade, Clarity, Vibrance, Saturation, Sharpness, Noise Reduction)
 */
@Composable
fun OpticsPanel(
    state: CameraState,
    commandBus: CameraCommandBus,
    modifier: Modifier = Modifier
) {
    val optics = state.optics
    val toneLayer = state.ccLayers.firstOrNull { it.type == CCLayerType.TONE_EXPOSURE }
    val colorLayer = state.ccLayers.firstOrNull { it.type == CCLayerType.COLOR_SPLIT_TONE }
    val toneLayerId = toneLayer?.id ?: DefaultCCLayers.ID_TONE
    val colorLayerId = colorLayer?.id ?: DefaultCCLayers.ID_COLOR

    fun updateToneParam(key: String, value: Float) {
        if (toneLayer != null && !toneLayer.enabled) {
            commandBus.toggleCCLayer(toneLayer.id, true)
        }
        commandBus.updateCCLayerParam(toneLayerId, key, value)
    }

    fun updateColorParam(key: String, value: Float) {
        if (colorLayer != null && !colorLayer.enabled) {
            commandBus.toggleCCLayer(colorLayer.id, true)
        }
        commandBus.updateCCLayerParam(colorLayerId, key, value)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("optics_vertical_workspace"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Exposure Metering Mode Selector (Matrix / Center / Spot)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(3.dp))
                .background(PixiPitchBlack)
                .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "EXPOSURE METERING",
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiSecondarySilver
                )
                Text(
                    text = state.meteringMode.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = PixiPureWhite
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ExposureMeteringMode.entries.forEach { mode ->
                    val active = state.meteringMode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(30.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (active) PixiPureWhite else PixiObsidianElevated)
                            .border(
                                1.dp,
                                if (active) PixiPureWhite else PixiBorderHairline,
                                RoundedCornerShape(3.dp)
                            )
                            .testTag("optics_metering_${mode.name.lowercase()}")
                            .clickable { commandBus.setExposureMeteringMode(mode) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) PixiPitchBlack else PixiPureWhite
                        )
                    }
                }
            }
        }

        // 2. Exposure Compensation (EV)
        OpticsRulerSection(
            title = "EXPOSURE BIAS (EV)",
            valueLabel = String.format("%+.1f EV", optics.exposureEv),
            isAuto = abs(optics.exposureEv) < 0.05f,
            autoLabel = "0.0",
            hapticsEnabled = state.hapticsEnabled,
            testTagPrefix = "optics_ev",
            onToggleAuto = { commandBus.setExposure(0f) },
            normalizedValue = (optics.exposureEv + 3f) / 6f,
            onResetDoubleTap = { commandBus.setExposure(0f) },
            onNormalizedChange = { norm ->
                val ev = ((norm * 6f - 3f) * 10f).roundToInt() / 10f
                commandBus.setExposure(ev)
            }
        )

        // 3. Sensor Sensitivity (ISO)
        val isoIdx = ISO_STOPS.indexOfFirst { it >= optics.iso }.takeIf { it >= 0 } ?: 5
        OpticsRulerSection(
            title = "SENSOR ISO",
            valueLabel = if (optics.autoIso) "Auto (${state.telemetry.liveIso})" else "ISO ${optics.iso}",
            isAuto = optics.autoIso,
            autoLabel = "AUTO",
            hapticsEnabled = state.hapticsEnabled,
            testTagPrefix = "optics_iso",
            onToggleAuto = {
                if (optics.autoIso) commandBus.setIso(optics.iso) else commandBus.setIso(null)
            },
            normalizedValue = isoIdx.toFloat() / ISO_STOPS.lastIndex.toFloat(),
            onResetDoubleTap = { commandBus.setIso(null) },
            onNormalizedChange = { norm ->
                val stopIdx = (norm * ISO_STOPS.lastIndex).roundToInt().coerceIn(0, ISO_STOPS.lastIndex)
                commandBus.setIso(ISO_STOPS[stopIdx])
            }
        )

        // 4. Shutter Speed (S)
        val shutterIdx = SHUTTER_STOPS_NS.indexOfFirst { it >= optics.shutterSpeedNs }.takeIf { it >= 0 } ?: 6
        OpticsRulerSection(
            title = "SHUTTER SPEED",
            valueLabel = if (optics.autoShutter) {
                "Auto (${formatShutterSpeed(state.telemetry.liveShutterNs)})"
            } else {
                formatShutterSpeed(optics.shutterSpeedNs)
            },
            isAuto = optics.autoShutter,
            autoLabel = "AUTO",
            hapticsEnabled = state.hapticsEnabled,
            testTagPrefix = "optics_shutter",
            onToggleAuto = {
                if (optics.autoShutter) commandBus.setShutterSpeed(optics.shutterSpeedNs)
                else commandBus.setShutterSpeed(null)
            },
            normalizedValue = shutterIdx.toFloat() / SHUTTER_STOPS_NS.lastIndex.toFloat(),
            onResetDoubleTap = { commandBus.setShutterSpeed(null) },
            onNormalizedChange = { norm ->
                val stopIdx = (norm * SHUTTER_STOPS_NS.lastIndex).roundToInt().coerceIn(0, SHUTTER_STOPS_NS.lastIndex)
                commandBus.setShutterSpeed(SHUTTER_STOPS_NS[stopIdx])
            }
        )

        // 5. Optical Focus (AF / MF + Diopter + Focus Peaking shortcut)
        OpticsRulerSection(
            title = "OPTICAL FOCUS (INF ↔ MACRO)",
            valueLabel = if (!optics.manualFocus) "AF Continuous" else String.format("MF %.2f D", optics.focusDistanceDiopters),
            isAuto = !optics.manualFocus,
            autoLabel = "AF",
            hapticsEnabled = state.hapticsEnabled,
            testTagPrefix = "optics_focus",
            secondaryActionLabel = "PEAK",
            secondaryActionActive = state.showFocusPeaking,
            onSecondaryAction = { commandBus.toggleFocusPeaking() },
            onToggleAuto = {
                if (optics.manualFocus) commandBus.setFocusDistance(null)
                else commandBus.setFocusDistance(optics.focusDistanceDiopters)
            },
            normalizedValue = (optics.focusDistanceDiopters / 10f).coerceIn(0f, 1f),
            onResetDoubleTap = { commandBus.setFocusDistance(null) },
            onNormalizedChange = { norm ->
                val diopters = ((norm * 10f) * 20f).roundToInt() / 20f
                commandBus.setFocusDistance(diopters)
            }
        )

        // 6. White Balance (Kelvin 2500K–8500K + Green/Magenta Tint -50..+50)
        val tintValue = colorLayer?.param(CCParamKeys.TINT, 0f) ?: 0f
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(3.dp))
                .background(PixiPitchBlack)
                .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "WHITE BALANCE",
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiSecondarySilver
                    )
                    Text(
                        text = if (optics.autoWhiteBalance) {
                            "Auto (${optics.whiteBalanceKelvin}K)"
                        } else {
                            "${optics.whiteBalanceKelvin}K"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = PixiPureWhite
                    )
                }
                Box(
                    modifier = Modifier
                        .height(28.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (optics.autoWhiteBalance) PixiPureWhite else PixiObsidianElevated)
                        .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
                        .testTag("optics_wb_auto_toggle")
                        .clickable {
                            if (optics.autoWhiteBalance) commandBus.setWhiteBalance(optics.whiteBalanceKelvin)
                            else commandBus.setWhiteBalance(null)
                        }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "AWB",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (optics.autoWhiteBalance) PixiPitchBlack else PixiPureWhite
                    )
                }
            }

            TactileRulerScrubber(
                normalizedValue = ((optics.whiteBalanceKelvin - 2500f) / 6000f).coerceIn(0f, 1f),
                hapticsEnabled = state.hapticsEnabled,
                testTag = "optics_wb_ruler",
                onResetDoubleTap = { commandBus.setWhiteBalance(null) },
                onNormalizedChange = { norm ->
                    val kelvin = (2500 + (norm * 6000f / 50f).roundToInt() * 50).coerceIn(2500, 8500)
                    commandBus.setWhiteBalance(kelvin)
                }
            )

            MachinedTickSlider(
                label = "TINT (GREEN ↔ MAGENTA)",
                value = tintValue,
                defaultValue = 0f,
                range = -1f..1f,
                valueText = String.format("%+d", (tintValue * 50f).roundToInt()),
                hapticsEnabled = state.hapticsEnabled,
                onValueChange = { updateColorParam(CCParamKeys.TINT, it) }
            )
        }

        // 7. Dynamic Range & Tonal Detail (Live Single-Pass GPU Shader Sliders)
        val highlights = toneLayer?.param(CCParamKeys.HIGHLIGHTS, 0f) ?: 0f
        val shadows = toneLayer?.param(CCParamKeys.SHADOWS, 0f) ?: 0f
        val contrast = toneLayer?.param(CCParamKeys.CONTRAST, 0f) ?: 0f
        val fade = toneLayer?.param(CCParamKeys.FADE, 0f) ?: 0f
        val clarity = toneLayer?.param(CCParamKeys.CLARITY, 0f) ?: 0f
        val sharpness = toneLayer?.param(CCParamKeys.SHARPNESS, 0f) ?: 0f
        val noiseReduction = toneLayer?.param(CCParamKeys.NOISE_REDUCTION, 0f) ?: 0f
        val vibrance = colorLayer?.param(CCParamKeys.VIBRANCE, 0f) ?: 0f
        val saturation = colorLayer?.param(CCParamKeys.SATURATION, 0f) ?: 0f

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(3.dp))
                .background(PixiPitchBlack)
                .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .testTag("optics_dynamic_range_card"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "DYNAMIC RANGE & DETAIL",
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiPureWhite
                )
                Text(
                    text = "2x tap slider to reset",
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiSecondarySilver
                )
            }

            HorizontalDivider(thickness = 1.dp, color = PixiBorderHairline)

            MachinedTickSlider(
                label = "HIGHLIGHTS",
                value = highlights,
                defaultValue = 0f,
                range = -1f..1f,
                valueText = String.format("%+d", (highlights * 100f).roundToInt()),
                hapticsEnabled = state.hapticsEnabled,
                onValueChange = { updateToneParam(CCParamKeys.HIGHLIGHTS, it) }
            )
            MachinedTickSlider(
                label = "SHADOWS",
                value = shadows,
                defaultValue = 0f,
                range = -1f..1f,
                valueText = String.format("%+d", (shadows * 100f).roundToInt()),
                hapticsEnabled = state.hapticsEnabled,
                onValueChange = { updateToneParam(CCParamKeys.SHADOWS, it) }
            )
            MachinedTickSlider(
                label = "CONTRAST",
                value = contrast,
                defaultValue = 0f,
                range = -1f..1f,
                valueText = String.format("%+d", (contrast * 100f).roundToInt()),
                hapticsEnabled = state.hapticsEnabled,
                onValueChange = { updateToneParam(CCParamKeys.CONTRAST, it) }
            )
            MachinedTickSlider(
                label = "BLACKS / FADE",
                value = fade,
                defaultValue = 0f,
                range = 0f..1f,
                valueText = "${(fade * 100f).roundToInt()}%",
                hapticsEnabled = state.hapticsEnabled,
                onValueChange = { updateToneParam(CCParamKeys.FADE, it) }
            )
            MachinedTickSlider(
                label = "CLARITY / MICRO-CONTRAST",
                value = clarity,
                defaultValue = 0f,
                range = -0.5f..1f,
                valueText = String.format("%+d", (clarity * 100f).roundToInt()),
                hapticsEnabled = state.hapticsEnabled,
                onValueChange = { updateToneParam(CCParamKeys.CLARITY, it) }
            )
            MachinedTickSlider(
                label = "VIBRANCE",
                value = vibrance,
                defaultValue = 0f,
                range = -1f..1f,
                valueText = String.format("%+d", (vibrance * 100f).roundToInt()),
                hapticsEnabled = state.hapticsEnabled,
                onValueChange = { updateColorParam(CCParamKeys.VIBRANCE, it) }
            )
            MachinedTickSlider(
                label = "SATURATION",
                value = saturation,
                defaultValue = 0f,
                range = -1f..1f,
                valueText = String.format("%+d", (saturation * 100f).roundToInt()),
                hapticsEnabled = state.hapticsEnabled,
                onValueChange = { updateColorParam(CCParamKeys.SATURATION, it) }
            )
            MachinedTickSlider(
                label = "SHARPNESS",
                value = sharpness,
                defaultValue = 0f,
                range = 0f..1f,
                valueText = "${(sharpness * 100f).roundToInt()}%",
                hapticsEnabled = state.hapticsEnabled,
                onValueChange = { updateToneParam(CCParamKeys.SHARPNESS, it) }
            )
            MachinedTickSlider(
                label = "NOISE REDUCTION",
                value = noiseReduction,
                defaultValue = 0f,
                range = 0f..1f,
                valueText = "${(noiseReduction * 100f).roundToInt()}%",
                hapticsEnabled = state.hapticsEnabled,
                onValueChange = { updateToneParam(CCParamKeys.NOISE_REDUCTION, it) }
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun OpticsRulerSection(
    title: String,
    valueLabel: String,
    isAuto: Boolean,
    autoLabel: String,
    hapticsEnabled: Boolean,
    testTagPrefix: String,
    secondaryActionLabel: String? = null,
    secondaryActionActive: Boolean = false,
    onSecondaryAction: (() -> Unit)? = null,
    onToggleAuto: () -> Unit,
    normalizedValue: Float,
    onResetDoubleTap: () -> Unit,
    onNormalizedChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(PixiPitchBlack)
            .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiSecondarySilver
                )
                Text(
                    text = valueLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = PixiPureWhite
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    Box(
                        modifier = Modifier
                            .height(28.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (secondaryActionActive) PixiPureWhite else PixiObsidian)
                            .border(
                                1.dp,
                                if (secondaryActionActive) PixiPureWhite else PixiBorderHairline,
                                RoundedCornerShape(3.dp)
                            )
                            .testTag("${testTagPrefix}_secondary")
                            .clickable(onClick = onSecondaryAction)
                            .padding(horizontal = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = secondaryActionLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (secondaryActionActive) PixiPitchBlack else PixiPureWhite
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .height(28.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (isAuto) PixiPureWhite else PixiObsidianElevated)
                        .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
                        .testTag("${testTagPrefix}_auto_toggle")
                        .clickable(onClick = onToggleAuto)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = autoLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isAuto) PixiPitchBlack else PixiPureWhite
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        TactileRulerScrubber(
            normalizedValue = normalizedValue,
            hapticsEnabled = hapticsEnabled,
            testTag = "${testTagPrefix}_ruler",
            onResetDoubleTap = onResetDoubleTap,
            onNormalizedChange = onNormalizedChange
        )
    }
}

@Composable
private fun TactileRulerScrubber(
    normalizedValue: Float,
    hapticsEnabled: Boolean,
    testTag: String,
    onResetDoubleTap: () -> Unit,
    onNormalizedChange: (Float) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var internalNorm by remember(normalizedValue) { mutableFloatStateOf(normalizedValue.coerceIn(0f, 1f)) }
    var lastHapticTick by remember { mutableFloatStateOf((normalizedValue * 40f).roundToInt().toFloat()) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(PixiObsidianElevated)
            .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
            .testTag(testTag)
            .pointerInput(hapticsEnabled) {
                detectTapGestures(onDoubleTap = {
                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    onResetDoubleTap()
                })
            }
            .pointerInput(hapticsEnabled) {
                detectHorizontalDragGestures { change, dragAmount ->
                    change.consume()
                    val delta = -dragAmount / (size.width.coerceAtLeast(1) * 1.15f)
                    val next = (internalNorm + delta).coerceIn(0f, 1f)
                    val tickIdx = (next * 40f).roundToInt().toFloat()
                    if (hapticsEnabled && tickIdx != lastHapticTick) {
                        lastHapticTick = tickIdx
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    internalNorm = next
                    onNormalizedChange(next)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .padding(horizontal = 8.dp)
        ) {
            val totalTicks = 40
            val tickSpacing = size.width / 18f
            val centerX = size.width / 2f
            val scrollOffset = (internalNorm - 0.5f) * totalTicks * tickSpacing

            for (i in 0..totalTicks) {
                val x = centerX + (i - totalTicks / 2f) * tickSpacing - scrollOffset
                if (x < 0f || x > size.width) continue
                val isMajor = i % 5 == 0
                val tickH = if (isMajor) 18.dp.toPx() else 9.dp.toPx()
                val distAlpha = (1f - (abs(x - centerX) / (size.width * 0.55f))).coerceIn(0.15f, 1f)
                val color = if (isMajor) {
                    PixiPureWhite.copy(alpha = distAlpha)
                } else {
                    PixiMutedDim.copy(alpha = distAlpha)
                }
                drawLine(
                    color = color,
                    start = Offset(x, size.height - 5.dp.toPx() - tickH),
                    end = Offset(x, size.height - 5.dp.toPx()),
                    strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx()
                )
            }

            drawLine(
                color = PixiPureWhite,
                start = Offset(centerX, 3.dp.toPx()),
                end = Offset(centerX, size.height - 3.dp.toPx()),
                strokeWidth = 2.dp.toPx()
            )
        }
    }
}
