package com.example.pixizero.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.pixizero.state.AnamorphicDesqueeze
import com.example.pixizero.state.CameraMode
import com.example.pixizero.state.CameraState
import com.example.pixizero.state.GridOverlayMode
import com.example.pixizero.state.formatShutterSpeed
import com.example.ui.theme.PixiBorderHairline
import com.example.ui.theme.PixiBorderStrong
import com.example.ui.theme.PixiObsidian
import com.example.ui.theme.PixiObsidianElevated
import com.example.ui.theme.PixiPitchBlack
import com.example.ui.theme.PixiPureWhite
import com.example.ui.theme.PixiRecordingRed
import com.example.ui.theme.PixiSecondarySilver

/**
 * Zone 1: Top Telemetry & HUD Bar.
 * Row 1: `PIXI ZERO` wordmark, capture badge, Anamorphic De-Squeeze pill (`1.0x`/`1.33x`/`1.55x`/`2.0x`),
 *        Cinema False Color (`IRE`) toggle, and Gemini BYOK `AI` Colorist drawer button.
 * Row 2: Live sensor readout (`ISO • Shutter • Kelvin • FPS`) + crisp 1dp-bordered toggles for
 *        Grid/Matte Guide, Live RGB Histogram, Focus Peaking & Zebras, and 2-Axis Horizon Level.
 */
@Composable
fun TopHudBar(
    state: CameraState,
    onCycleGrid: () -> Unit,
    onCycleDesqueeze: () -> Unit,
    onToggleFalseColor: () -> Unit,
    onToggleAiDrawer: () -> Unit,
    onToggleHistogram: () -> Unit,
    onTogglePeakingZebra: () -> Unit,
    onToggleHorizonLevel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(PixiPitchBlack)
            .statusBarsPadding()
            .border(width = 1.dp, color = PixiBorderHairline)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Row 1: Wordmark + Mode Badge + Phase 2 Optical / AI Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state.isRecording) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(PixiRecordingRed)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = stringResource(R.string.brand_wordmark),
                    style = MaterialTheme.typography.titleSmall,
                    color = PixiPureWhite
                )
                Spacer(modifier = Modifier.width(7.dp))
                val modeBadge = when {
                    state.cameraMode == CameraMode.VIDEO -> "${state.videoResolution.label} ${state.videoFrameRate.fps}"
                    state.dualSaveEnabled -> "CC+RAW"
                    else -> "CC JPG"
                }
                Box(
                    modifier = Modifier
                        .background(PixiObsidian)
                        .border(1.dp, PixiBorderHairline, RoundedCornerShape(2.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = modeBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiSecondarySilver
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Anamorphic De-Squeeze Quick Toggle Pill (1.0x / 1.33x / 1.55x / 2.0x)
                val desqueezeActive = state.anamorphicDesqueeze != AnamorphicDesqueeze.NONE
                val desqueezeCd = stringResource(R.string.cd_desqueeze_toggle)
                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (desqueezeActive) PixiPureWhite else PixiObsidianElevated)
                        .border(
                            1.dp,
                            if (desqueezeActive) PixiPureWhite else PixiBorderHairline,
                            RoundedCornerShape(3.dp)
                        )
                        .testTag("hud_desqueeze_toggle")
                        .semantics(mergeDescendants = true) { contentDescription = desqueezeCd }
                        .clickable(onClick = onCycleDesqueeze)
                        .padding(horizontal = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = state.anamorphicDesqueeze.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (desqueezeActive) PixiPitchBlack else PixiPureWhite
                    )
                }

                // Cinema False Color IRE Map Toggle
                val fcCd = stringResource(R.string.cd_false_color_toggle)
                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (state.showFalseColor) PixiPureWhite else PixiObsidianElevated)
                        .border(
                            1.dp,
                            if (state.showFalseColor) PixiPureWhite else PixiBorderHairline,
                            RoundedCornerShape(3.dp)
                        )
                        .testTag("hud_false_color_toggle")
                        .semantics(mergeDescendants = true) { contentDescription = fcCd }
                        .clickable(onClick = onToggleFalseColor)
                        .padding(horizontal = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "IRE",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.showFalseColor) PixiPitchBlack else PixiPureWhite
                    )
                }

                // Gemini BYOK AI Colorist Drawer Button
                val aiActive = state.showAiDrawer || state.aiBusy
                val aiCd = stringResource(R.string.cd_ai_colorist_toggle)
                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (aiActive) PixiPureWhite else PixiObsidianElevated)
                        .border(
                            1.dp,
                            if (aiActive) PixiPureWhite else PixiBorderStrong,
                            RoundedCornerShape(3.dp)
                        )
                        .testTag("hud_ai_drawer_toggle")
                        .semantics(mergeDescendants = true) { contentDescription = aiCd }
                        .clickable(onClick = onToggleAiDrawer)
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = if (aiActive) PixiPitchBlack else PixiPureWhite,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = if (state.aiBusy) "AI..." else "AI",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (aiActive) PixiPitchBlack else PixiPureWhite
                        )
                    }
                }
            }
        }

        // Row 2: Live Sensor Telemetry + Monitoring Tool Toggles
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val t = state.telemetry
            val telemetryLine = "ISO ${t.liveIso} • ${formatShutterSpeed(t.liveShutterNs)} • ${t.liveKelvin}K • ${t.liveFps} FPS"
            Text(
                text = telemetryLine,
                style = MaterialTheme.typography.labelMedium,
                color = PixiSecondarySilver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .testTag("hud_telemetry_text")
            )

            Spacer(modifier = Modifier.width(6.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HudToggleButton(
                    active = state.gridMode != GridOverlayMode.OFF,
                    badge = if (state.gridMode != GridOverlayMode.OFF) state.gridMode.label else null,
                    contentDesc = stringResource(R.string.cd_grid_toggle),
                    testTag = "hud_grid_toggle",
                    onClick = onCycleGrid
                ) {
                    Icon(
                        imageVector = if (state.gridMode == GridOverlayMode.OFF) Icons.Default.GridOff else Icons.Default.GridOn,
                        contentDescription = null,
                        tint = if (state.gridMode != GridOverlayMode.OFF) PixiPitchBlack else PixiPureWhite,
                        modifier = Modifier.size(14.dp)
                    )
                }

                HudToggleButton(
                    active = state.showHistogram,
                    badge = null,
                    contentDesc = stringResource(R.string.cd_histogram_toggle),
                    testTag = "hud_histogram_toggle",
                    onClick = onToggleHistogram
                ) {
                    Icon(
                        imageVector = if (state.showHistogram) Icons.Filled.BarChart else Icons.Outlined.BarChart,
                        contentDescription = null,
                        tint = if (state.showHistogram) PixiPitchBlack else PixiPureWhite,
                        modifier = Modifier.size(14.dp)
                    )
                }

                HudToggleButton(
                    active = state.showPeakingZebra,
                    badge = if (state.showPeakingZebra) "PK" else null,
                    contentDesc = stringResource(R.string.cd_zebra_toggle),
                    testTag = "hud_peaking_zebra_toggle",
                    onClick = onTogglePeakingZebra
                ) {
                    Icon(
                        imageVector = if (state.showPeakingZebra) Icons.Filled.CenterFocusStrong else Icons.Outlined.CenterFocusStrong,
                        contentDescription = null,
                        tint = if (state.showPeakingZebra) PixiPitchBlack else PixiPureWhite,
                        modifier = Modifier.size(14.dp)
                    )
                }

                HudToggleButton(
                    active = state.showHorizonLevel,
                    badge = null,
                    contentDesc = stringResource(R.string.cd_horizon_toggle),
                    testTag = "hud_horizon_toggle",
                    onClick = onToggleHorizonLevel
                ) {
                    Icon(
                        imageVector = if (state.showHorizonLevel) Icons.Filled.Explore else Icons.Outlined.Explore,
                        contentDescription = null,
                        tint = if (state.showHorizonLevel) PixiPitchBlack else PixiPureWhite,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HudToggleButton(
    active: Boolean,
    badge: String?,
    contentDesc: String,
    testTag: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(if (active) PixiPureWhite else PixiObsidianElevated)
            .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
            .testTag(testTag)
            .semantics(mergeDescendants = true) { contentDescription = contentDesc }
            .clickable(onClick = onClick)
            .padding(horizontal = if (badge != null) 6.dp else 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            icon()
            if (badge != null) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiPitchBlack,
                    maxLines = 1
                )
            }
        }
    }
}
