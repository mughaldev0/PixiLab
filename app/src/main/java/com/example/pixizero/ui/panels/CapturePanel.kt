package com.example.pixizero.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.pixizero.state.AnamorphicDesqueeze
import com.example.pixizero.state.CameraCommandBus
import com.example.pixizero.state.CameraMode
import com.example.pixizero.state.CameraState
import com.example.pixizero.state.CaptureAspectRatio
import com.example.pixizero.state.DriveMode
import com.example.pixizero.state.VideoFrameRate
import com.example.pixizero.state.VideoResolution
import com.example.ui.theme.PixiBorderHairline
import com.example.ui.theme.PixiObsidianElevated
import com.example.ui.theme.PixiPitchBlack
import com.example.ui.theme.PixiPureWhite
import com.example.ui.theme.PixiSecondarySilver

/**
 * Tab 5 — CAPTURE WORKSPACE.
 * Dedicated fast-access capture pipeline panel inside the collapsible bottom dock:
 * Photo / Video mode, Video Resolution (1080P / 4K UHD), Target FPS (30 / 60),
 * Drive Mode (SINGLE / 3x BURST / AEB ±1EV), Capture Aspect Ratio (4:3 / 16:9 / 1:1),
 * Anamorphic De-Squeeze (1.0x / 1.33x / 1.55x / 2.0x), and quick Histogram / Dual-Save toggles.
 */
@Composable
fun CapturePanel(
    state: CameraState,
    commandBus: CameraCommandBus,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Row 1: Capture Mode + Drive Mode
        CaptureOptionGroup(
            label = "CAPTURE MODE",
            options = listOf("PHOTO STILL", "CINEMA VIDEO"),
            selectedIndex = if (state.cameraMode == CameraMode.PHOTO) 0 else 1,
            testTagPrefix = "capture_mode",
            onSelect = { idx ->
                commandBus.setCameraMode(if (idx == 0) CameraMode.PHOTO else CameraMode.VIDEO)
            }
        )

        CaptureOptionGroup(
            label = "SHUTTER DRIVE MODE",
            options = DriveMode.entries.map { it.label },
            selectedIndex = DriveMode.entries.indexOf(state.driveMode),
            testTagPrefix = "capture_drive",
            onSelect = { idx -> commandBus.setDriveMode(DriveMode.entries[idx]) }
        )

        // Row 2: Video Resolution & Frame Rate
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                CaptureOptionGroup(
                    label = "VIDEO RES",
                    options = VideoResolution.entries.map { it.label },
                    selectedIndex = VideoResolution.entries.indexOf(state.videoResolution),
                    testTagPrefix = "capture_res",
                    onSelect = { idx -> commandBus.setVideoResolution(VideoResolution.entries[idx]) }
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                CaptureOptionGroup(
                    label = "FRAME RATE",
                    options = VideoFrameRate.entries.map { it.label },
                    selectedIndex = VideoFrameRate.entries.indexOf(state.videoFrameRate),
                    testTagPrefix = "capture_fps",
                    onSelect = { idx -> commandBus.setVideoFrameRate(VideoFrameRate.entries[idx]) }
                )
            }
        }

        if (state.activeLens.isFront) {
            Text(
                text = "FRONT LENS ACTIVE • ADAPTIVE AE EXPOSURE RANGE ENABLED (OPTIMAL LIGHT)",
                style = MaterialTheme.typography.labelSmall,
                color = PixiSecondarySilver
            )
        }

        // Row 3: Capture Aspect Ratio & Anamorphic De-Squeeze
        CaptureOptionGroup(
            label = "CAPTURE ASPECT RATIO",
            options = CaptureAspectRatio.entries.map { it.label },
            selectedIndex = CaptureAspectRatio.entries.indexOf(state.captureAspectRatio),
            testTagPrefix = "capture_aspect",
            onSelect = { idx -> commandBus.setCaptureAspectRatio(CaptureAspectRatio.entries[idx]) }
        )

        CaptureOptionGroup(
            label = "ANAMORPHIC DE-SQUEEZE",
            options = AnamorphicDesqueeze.entries.map { it.label },
            selectedIndex = AnamorphicDesqueeze.entries.indexOf(state.anamorphicDesqueeze),
            testTagPrefix = "capture_desqueeze",
            onSelect = { idx -> commandBus.setAnamorphicDesqueeze(AnamorphicDesqueeze.entries[idx]) }
        )

        // Row 4: Quick Hardware Toggles (RGB Histogram, Dual-Save RAW+CC, EXIF Stamp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CaptureQuickTogglePill(
                label = "HISTOGRAM",
                active = state.showHistogram,
                testTag = "capture_histogram_toggle",
                onClick = { commandBus.toggleHistogram() },
                modifier = Modifier.weight(1f)
            )
            CaptureQuickTogglePill(
                label = "RAW + CC",
                active = state.dualSaveEnabled,
                testTag = "capture_dualsave_toggle",
                onClick = { commandBus.setDualSave(!state.dualSaveEnabled) },
                modifier = Modifier.weight(1f)
            )
            CaptureQuickTogglePill(
                label = "EXIF STAMP",
                active = state.archivalFrameStampEnabled,
                testTag = "capture_exif_toggle",
                onClick = { commandBus.setArchivalFrameStamp(!state.archivalFrameStampEnabled) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CaptureOptionGroup(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    testTagPrefix: String,
    onSelect: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(PixiPitchBlack)
            .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = PixiSecondarySilver
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEachIndexed { idx, opt ->
                val isSelected = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(28.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (isSelected) PixiPureWhite else PixiObsidianElevated)
                        .border(
                            1.dp,
                            if (isSelected) PixiPureWhite else PixiBorderHairline,
                            RoundedCornerShape(2.dp)
                        )
                        .testTag("${testTagPrefix}_$idx")
                        .clickable { onSelect(idx) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = opt,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) PixiPitchBlack else PixiPureWhite,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun CaptureQuickTogglePill(
    label: String,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(30.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(if (active) PixiPureWhite else PixiPitchBlack)
            .border(
                1.dp,
                if (active) PixiPureWhite else PixiBorderHairline,
                RoundedCornerShape(3.dp)
            )
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) PixiPitchBlack else PixiSecondarySilver,
            maxLines = 1
        )
    }
}
