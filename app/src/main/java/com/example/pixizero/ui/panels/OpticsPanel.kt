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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.pixizero.state.CameraCommandBus
import com.example.pixizero.state.CameraState
import com.example.pixizero.state.OpticsParameter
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
 * Tab 1 — OPTICS (Manual Camera2 Controls).
 * Custom Compose Canvas tick-mark ruler dials for EV, ISO, SHUTTER, FOCUS, and WB.
 * Double-tapping any ruler dial resets that parameter to its default/Auto state.
 */
@Composable
fun OpticsPanel(
    state: CameraState,
    commandBus: CameraCommandBus,
    modifier: Modifier = Modifier
) {
    val optics = state.optics
    val selected = state.selectedOpticsParam

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Parameter selector strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            OpticsParameter.entries.forEach { param ->
                val isSelected = param == selected
                val valueSummary = when (param) {
                    OpticsParameter.EV -> String.format("%+.1f", optics.exposureEv)
                    OpticsParameter.ISO -> if (optics.autoIso) "AUTO" else optics.iso.toString()
                    OpticsParameter.SHUTTER -> if (optics.autoShutter) "AUTO" else formatShutterSpeed(optics.shutterSpeedNs)
                    OpticsParameter.FOCUS -> if (!optics.manualFocus) "AF" else String.format("%.1fD", optics.focusDistanceDiopters)
                    OpticsParameter.WB -> if (optics.autoWhiteBalance) "AWB" else "${optics.whiteBalanceKelvin}K"
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (isSelected) PixiPureWhite else PixiObsidianElevated)
                        .border(
                            1.dp,
                            if (isSelected) PixiPureWhite else PixiBorderHairline,
                            RoundedCornerShape(3.dp)
                        )
                        .testTag("optics_param_${param.name.lowercase()}")
                        .clickable { commandBus.selectOpticsParameter(param) }
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = param.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) PixiPitchBlack else PixiSecondarySilver
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = valueSummary,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) PixiPitchBlack else PixiPureWhite
                    )
                }
            }
        }

        when (selected) {
            OpticsParameter.EV -> {
                OpticsRulerSection(
                    title = "EXPOSURE BIAS (EV) • 2x TAP RESET",
                    valueLabel = String.format("%+.1f EV", optics.exposureEv),
                    isAuto = abs(optics.exposureEv) < 0.05f,
                    autoLabel = "0.0",
                    onToggleAuto = { commandBus.setExposure(0f) },
                    normalizedValue = (optics.exposureEv + 3f) / 6f,
                    onResetDoubleTap = { commandBus.setExposure(0f) },
                    onNormalizedChange = { norm ->
                        val ev = ((norm * 6f - 3f) * 10f).roundToInt() / 10f
                        commandBus.setExposure(ev)
                    }
                )
            }

            OpticsParameter.ISO -> {
                val idx = ISO_STOPS.indexOfFirst { it >= optics.iso }.takeIf { it >= 0 } ?: 5
                OpticsRulerSection(
                    title = "SENSOR ISO • 2x TAP AUTO",
                    valueLabel = if (optics.autoIso) "AUTO (${state.telemetry.liveIso})" else "ISO ${optics.iso}",
                    isAuto = optics.autoIso,
                    autoLabel = "AUTO",
                    onToggleAuto = {
                        if (optics.autoIso) commandBus.setIso(optics.iso) else commandBus.setIso(null)
                    },
                    normalizedValue = idx.toFloat() / ISO_STOPS.lastIndex.toFloat(),
                    onResetDoubleTap = { commandBus.setIso(null) },
                    onNormalizedChange = { norm ->
                        val stopIdx = (norm * ISO_STOPS.lastIndex).roundToInt().coerceIn(0, ISO_STOPS.lastIndex)
                        commandBus.setIso(ISO_STOPS[stopIdx])
                    }
                )
            }

            OpticsParameter.SHUTTER -> {
                val idx = SHUTTER_STOPS_NS.indexOfFirst { it >= optics.shutterSpeedNs }.takeIf { it >= 0 } ?: 6
                OpticsRulerSection(
                    title = "SHUTTER SPEED • 2x TAP AUTO",
                    valueLabel = if (optics.autoShutter) {
                        "AUTO (${formatShutterSpeed(state.telemetry.liveShutterNs)})"
                    } else {
                        formatShutterSpeed(optics.shutterSpeedNs)
                    },
                    isAuto = optics.autoShutter,
                    autoLabel = "AUTO",
                    onToggleAuto = {
                        if (optics.autoShutter) commandBus.setShutterSpeed(optics.shutterSpeedNs)
                        else commandBus.setShutterSpeed(null)
                    },
                    normalizedValue = idx.toFloat() / SHUTTER_STOPS_NS.lastIndex.toFloat(),
                    onResetDoubleTap = { commandBus.setShutterSpeed(null) },
                    onNormalizedChange = { norm ->
                        val stopIdx = (norm * SHUTTER_STOPS_NS.lastIndex).roundToInt().coerceIn(0, SHUTTER_STOPS_NS.lastIndex)
                        commandBus.setShutterSpeed(SHUTTER_STOPS_NS[stopIdx])
                    }
                )
            }

            OpticsParameter.FOCUS -> {
                OpticsRulerSection(
                    title = "OPTICAL FOCUS (INF ↔ MACRO) • 2x TAP AF",
                    valueLabel = if (!optics.manualFocus) "AF-C LOCK" else String.format("MF %.2f DIOPTERS", optics.focusDistanceDiopters),
                    isAuto = !optics.manualFocus,
                    autoLabel = "AF",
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
            }

            OpticsParameter.WB -> {
                OpticsRulerSection(
                    title = "WHITE BALANCE KELVIN • 2x TAP AWB",
                    valueLabel = if (optics.autoWhiteBalance) "AWB (${optics.whiteBalanceKelvin}K)" else "${optics.whiteBalanceKelvin}K",
                    isAuto = optics.autoWhiteBalance,
                    autoLabel = "AWB",
                    onToggleAuto = {
                        if (optics.autoWhiteBalance) commandBus.setWhiteBalance(optics.whiteBalanceKelvin)
                        else commandBus.setWhiteBalance(null)
                    },
                    normalizedValue = ((optics.whiteBalanceKelvin - 2500f) / 6000f).coerceIn(0f, 1f),
                    onResetDoubleTap = { commandBus.setWhiteBalance(null) },
                    onNormalizedChange = { norm ->
                        val kelvin = (2500 + (norm * 6000f / 50f).roundToInt() * 50).coerceIn(2500, 8500)
                        commandBus.setWhiteBalance(kelvin)
                    }
                )
            }
        }
    }
}

@Composable
private fun OpticsRulerSection(
    title: String,
    valueLabel: String,
    isAuto: Boolean,
    autoLabel: String,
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
            .padding(horizontal = 12.dp, vertical = 10.dp)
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
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = valueLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = PixiPureWhite
                )
            }

            Box(
                modifier = Modifier
                    .height(32.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (isAuto) PixiPureWhite else PixiObsidianElevated)
                    .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
                    .testTag("optics_auto_toggle")
                    .clickable(onClick = onToggleAuto)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = autoLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isAuto) PixiPitchBlack else PixiPureWhite
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        TactileRulerScrubber(
            normalizedValue = normalizedValue,
            onResetDoubleTap = onResetDoubleTap,
            onNormalizedChange = onNormalizedChange
        )
    }
}

@Composable
private fun TactileRulerScrubber(
    normalizedValue: Float,
    onResetDoubleTap: () -> Unit,
    onNormalizedChange: (Float) -> Unit
) {
    var internalNorm by remember(normalizedValue) { mutableFloatStateOf(normalizedValue.coerceIn(0f, 1f)) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(PixiObsidianElevated)
            .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
            .testTag("optics_ruler_scrubber")
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { onResetDoubleTap() })
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, dragAmount ->
                    change.consume()
                    val delta = -dragAmount / (size.width.coerceAtLeast(1) * 1.15f)
                    val next = (internalNorm + delta).coerceIn(0f, 1f)
                    internalNorm = next
                    onNormalizedChange(next)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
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
                val tickH = if (isMajor) 24.dp.toPx() else 12.dp.toPx()
                val distAlpha = (1f - (abs(x - centerX) / (size.width * 0.55f))).coerceIn(0.15f, 1f)
                val color = if (isMajor) {
                    PixiPureWhite.copy(alpha = distAlpha)
                } else {
                    PixiMutedDim.copy(alpha = distAlpha)
                }
                drawLine(
                    color = color,
                    start = Offset(x, size.height - 6.dp.toPx() - tickH),
                    end = Offset(x, size.height - 6.dp.toPx()),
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
