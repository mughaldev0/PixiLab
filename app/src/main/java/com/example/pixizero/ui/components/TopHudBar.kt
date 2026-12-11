package com.example.pixizero.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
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
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.pixizero.state.CameraMode
import com.example.pixizero.state.CameraState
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
 * Zone 1 — Top Telemetry & Global System Actions Bar.
 * Applies strict `statusBarsPadding()` and `displayCutoutPadding()` so punch-hole cameras and
 * notches never clip controls.
 * - Left: `PIXI ZERO` badge + live sensor telemetry (`ISO • SHUTTER • KELVIN • FPS`).
 * - Right: Single Eye Button (Clean Viewfinder toggle), AI Colorist Button, and System Settings Gear Icon.
 *
 * In Clean Viewfinder Mode, telemetry, AI, and Settings smoothly fade out while ONLY the single
 * Eye restore button remains anchored at top-right.
 */
@Composable
fun TopHudBar(
    state: CameraState,
    onCycleMeteringMode: () -> Unit,
    onToggleCleanView: () -> Unit,
    onToggleAiDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cleanMode = state.cleanViewfinderMode
    val barBgColor by animateColorAsState(
        targetValue = if (cleanMode) Color.Transparent else PixiPitchBlack,
        animationSpec = tween(220),
        label = "top_hud_bg"
    )
    val barBorderColor by animateColorAsState(
        targetValue = if (cleanMode) Color.Transparent else PixiBorderHairline,
        animationSpec = tween(220),
        label = "top_hud_border"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(barBgColor)
            .statusBarsPadding()
            .displayCutoutPadding()
            .border(width = 1.dp, color = barBorderColor)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left: PIXI ZERO Badge + Live Sensor Telemetry
        Box(modifier = Modifier.weight(1f)) {
            androidx.compose.animation.AnimatedVisibility(
                visible = !cleanMode,
                enter = fadeIn(tween(220)),
                exit = fadeOut(tween(220))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                        Spacer(modifier = Modifier.width(6.dp))
                        val modeBadge = when {
                            state.cameraMode == CameraMode.VIDEO -> "${state.videoResolution.label} ${state.videoFrameRate.fps}"
                            state.dualSaveEnabled -> "${state.captureAspectRatio.label} RAW"
                            else -> state.captureAspectRatio.label
                        }
                        Box(
                            modifier = Modifier
                                .background(PixiObsidian)
                                .border(1.dp, PixiBorderHairline, RoundedCornerShape(2.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = modeBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = PixiSecondarySilver
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        val meteringCd = stringResource(R.string.cd_metering_mode_toggle)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(2.dp))
                                .background(PixiObsidianElevated)
                                .border(1.dp, PixiBorderStrong, RoundedCornerShape(2.dp))
                                .testTag("hud_metering_mode_toggle")
                                .semantics(mergeDescendants = true) { contentDescription = meteringCd }
                                .clickable(onClick = onCycleMeteringMode)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = state.meteringMode.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = PixiPureWhite
                            )
                        }
                        if (state.aeAfLocked) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(PixiPureWhite)
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "AE-L",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PixiPitchBlack
                                )
                            }
                        }
                    }

                    val t = state.telemetry
                    val telemetryLine = "ISO ${t.liveIso} • ${formatShutterSpeed(t.liveShutterNs)} • ${t.liveKelvin}K • ${t.liveFps} FPS"
                    Text(
                        text = telemetryLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiSecondarySilver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("hud_telemetry_text")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Right: Single Eye Button + AI Colorist Button + System Settings Gear Icon
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // ONLY ONE Single Eye Toggle Button in the entire app (Clean Viewfinder Mode)
            val cleanCd = stringResource(R.string.cd_clean_view_toggle)
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(
                        if (cleanMode) PixiObsidian.copy(alpha = 0.82f)
                        else PixiObsidianElevated
                    )
                    .border(
                        1.dp,
                        if (cleanMode) PixiPureWhite else PixiBorderHairline,
                        RoundedCornerShape(3.dp)
                    )
                    .testTag("hud_clean_view_toggle")
                    .semantics(mergeDescendants = true) { contentDescription = cleanCd }
                    .clickable(onClick = onToggleCleanView),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (cleanMode) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                    contentDescription = null,
                    tint = PixiPureWhite,
                    modifier = Modifier.size(16.dp)
                )
            }

            AnimatedVisibility(
                visible = !cleanMode,
                enter = fadeIn(tween(220)),
                exit = fadeOut(tween(220))
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Gemini BYOK AI Colorist Button
                    val aiActive = state.showAiDrawer || state.aiBusy
                    val aiCd = stringResource(R.string.cd_ai_colorist_toggle)
                    Box(
                        modifier = Modifier
                            .height(34.dp)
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
                            .padding(horizontal = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = if (aiActive) PixiPitchBlack else PixiPureWhite,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (state.aiBusy) "AI..." else "AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (aiActive) PixiPitchBlack else PixiPureWhite
                            )
                        }
                    }

                    // System Settings Gear Icon (opens Modal Settings Sheet)
                    val settingsCd = stringResource(R.string.cd_settings_tab)
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (state.showSettingsModal) PixiPureWhite else PixiObsidianElevated)
                            .border(
                                1.dp,
                                if (state.showSettingsModal) PixiPureWhite else PixiBorderStrong,
                                RoundedCornerShape(3.dp)
                            )
                            .testTag("hud_settings_button")
                            .semantics(mergeDescendants = true) { contentDescription = settingsCd }
                            .clickable(onClick = onOpenSettings),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            tint = if (state.showSettingsModal) PixiPitchBlack else PixiPureWhite,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
