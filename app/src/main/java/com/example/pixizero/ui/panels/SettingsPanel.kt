package com.example.pixizero.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.pixizero.state.CameraCommandBus
import com.example.pixizero.state.CameraMode
import com.example.pixizero.state.CameraState
import com.example.pixizero.state.CaptureAspectRatio
import com.example.pixizero.state.DriveMode
import com.example.pixizero.state.FlashTorchMode
import com.example.pixizero.state.GridOverlayMode
import com.example.pixizero.state.JpegQualityPreset
import com.example.pixizero.state.RegisteredAiTool
import com.example.pixizero.state.SelfTimerOption
import com.example.pixizero.state.VideoFrameRate
import com.example.pixizero.state.VideoResolution
import com.example.pixizero.state.VolumeKeyAction
import com.example.ui.theme.PixiBorderHairline
import com.example.ui.theme.PixiBorderStrong
import com.example.ui.theme.PixiObsidian
import com.example.ui.theme.PixiObsidianElevated
import com.example.ui.theme.PixiPitchBlack
import com.example.ui.theme.PixiPureWhite
import com.example.ui.theme.PixiSecondarySilver

/**
 * Tab 5 — SYSTEM & HARDWARE SETTINGS.
 * Full real-device camera hardware configuration:
 * 1. Hardware Camera Controls (Flash/LED Torch, Self-Timer, Capture Aspect Ratio, Grid Overlay)
 * 2. Capture, Audio & Haptics (Photo/Video, 1080p/4K, 30/60 FPS, Shutter Sound, Haptics, Dual-Save, EXIF Stamp)
 * 3. LUT & Preset Storage Manager (Import Local .cube, Import .pixi.json Pack, Export All Custom Presets)
 * 4. Gemini BYOK Key Vault & Registered CameraCommandBus AI Tools Inspector
 */
@Composable
fun SettingsPanel(
    state: CameraState,
    commandBus: CameraCommandBus,
    registeredAiTools: List<RegisteredAiTool>,
    onImportLocalCube: () -> Unit,
    onImportPresetPack: () -> Unit,
    onExportAllCustomPresets: () -> Unit,
    onExportFullBackup: () -> Unit,
    onSaveApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit,
    modifier: Modifier = Modifier
) {
    var apiKeyDraft by remember { mutableStateOf("") }
    var showToolsDialog by remember { mutableStateOf(false) }
    val customPresetCount = remember(state.savedPresets) {
        state.savedPresets.count { !it.isFactory }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Section 1: Ease of Access, Gestures & Ergonomics
        SettingsCard(title = "EASE OF ACCESS & GESTURES") {
            MultiOptionRow(
                label = "VOLUME KEYS",
                options = VolumeKeyAction.entries.map { it.label },
                selectedIndex = VolumeKeyAction.entries.indexOf(state.volumeKeyAction),
                testTagPrefix = "settings_vol_action",
                onSelect = { idx -> commandBus.setVolumeKeyAction(VolumeKeyAction.entries[idx]) }
            )

            MultiOptionRow(
                label = "DRIVE MODE",
                options = DriveMode.entries.map { it.label },
                selectedIndex = DriveMode.entries.indexOf(state.driveMode),
                testTagPrefix = "settings_drive_mode",
                onSelect = { idx -> commandBus.setDriveMode(DriveMode.entries[idx]) }
            )

            SettingSwitchRow(
                title = "SWIPE VIEWFINDER FOR PRESETS",
                subtitle = "Swipe left or right on preview to cycle looks instantly",
                checked = state.swipePresetsEnabled,
                testTag = "swipe_presets_toggle",
                onCheckedChange = { commandBus.setSwipePresetsEnabled(it) }
            )

            SettingSwitchRow(
                title = "DOUBLE-TAP TO FLIP LENS",
                subtitle = "Double-tap viewfinder to toggle Rear / Front camera",
                checked = state.doubleTapFlipLens,
                testTag = "double_tap_flip_toggle",
                onCheckedChange = { commandBus.setDoubleTapFlipLens(it) }
            )

            SettingSwitchRow(
                title = "SIDE QUICK-ACCESS RAILS",
                subtitle = "Left & Right ergonomic HUD rails (Flash, C1-C3, NONE, Peaking, Zebras)",
                checked = state.showQuickAccessRail,
                testTag = "quick_access_rail_toggle",
                onCheckedChange = { commandBus.setShowQuickAccessRail(it) }
            )

            SettingSwitchRow(
                title = "CLEAN VIEWFINDER MODE",
                subtitle = "Hide top bar and dock for distraction-free framing",
                checked = state.cleanViewfinderMode,
                testTag = "clean_viewfinder_toggle",
                onCheckedChange = { commandBus.setCleanViewfinderMode(it) }
            )

            SettingSwitchRow(
                title = "OUTDOOR MAX BRIGHTNESS",
                subtitle = "Boost display luminance to 100% in harsh sunlight",
                checked = state.maxScreenBrightness,
                testTag = "max_brightness_toggle",
                onCheckedChange = { commandBus.setMaxScreenBrightness(it) }
            )

            SettingSwitchRow(
                title = "KEEP SCREEN AWAKE",
                subtitle = "Prevent display sleep during tripod & cinema shoots",
                checked = state.keepScreenAwake,
                testTag = "keep_awake_toggle",
                onCheckedChange = { commandBus.setKeepScreenAwake(it) }
            )
        }

        // Section 2: Hardware Camera Controls (Flash/Torch, Timer, Aspect Ratio, Grid & Guides)
        SettingsCard(title = "HARDWARE CAMERA CONTROLS") {
            MultiOptionRow(
                label = "FLASH / TORCH",
                options = FlashTorchMode.entries.map { it.label },
                selectedIndex = FlashTorchMode.entries.indexOf(state.flashTorchMode),
                testTagPrefix = "settings_flash",
                onSelect = { idx -> commandBus.setFlashTorchMode(FlashTorchMode.entries[idx]) }
            )

            MultiOptionRow(
                label = "SELF-TIMER",
                options = SelfTimerOption.entries.map { it.label },
                selectedIndex = SelfTimerOption.entries.indexOf(state.selfTimer),
                testTagPrefix = "settings_timer",
                onSelect = { idx -> commandBus.setSelfTimer(SelfTimerOption.entries[idx]) }
            )

            MultiOptionRow(
                label = "ASPECT RATIO",
                options = CaptureAspectRatio.entries.map { it.label },
                selectedIndex = CaptureAspectRatio.entries.indexOf(state.captureAspectRatio),
                testTagPrefix = "settings_aspect",
                onSelect = { idx -> commandBus.setCaptureAspectRatio(CaptureAspectRatio.entries[idx]) }
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "GRID & MATTE OVERLAY",
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiSecondarySilver
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    GridOverlayMode.entries.forEach { grid ->
                        val selected = state.gridMode == grid
                        Box(
                            modifier = Modifier
                                .height(28.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (selected) PixiPureWhite else PixiObsidianElevated)
                                .border(
                                    1.dp,
                                    if (selected) PixiPureWhite else PixiBorderHairline,
                                    RoundedCornerShape(3.dp)
                                )
                                .testTag("settings_grid_${grid.name.lowercase()}")
                                .clickable { commandBus.setGridMode(grid) }
                                .padding(horizontal = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = grid.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) PixiPitchBlack else PixiPureWhite
                            )
                        }
                    }
                }
            }

            SettingSwitchRow(
                title = "CENTER OPTICAL CROSSHAIR",
                subtitle = "Minimal center alignment mark for architectural framing",
                checked = state.showCenterCrosshair,
                testTag = "center_crosshair_toggle",
                onCheckedChange = { commandBus.setShowCenterCrosshair(it) }
            )

            SettingSwitchRow(
                title = "90% CINEMA SAFE-AREA GUIDE",
                subtitle = "Broadcast & cinema action-safe framing border",
                checked = state.showSafeAreaGuide,
                testTag = "safe_area_guide_toggle",
                onCheckedChange = { commandBus.setShowSafeAreaGuide(it) }
            )
        }

        // Section 3: Capture, Audio & Haptics Engine
        SettingsCard(title = "CAPTURE, AUDIO & HAPTICS") {
            SettingSegmentRow(
                label = "CAPTURE MODE",
                leftLabel = "PHOTO",
                rightLabel = "VIDEO",
                isLeftSelected = state.cameraMode == CameraMode.PHOTO,
                onSelectLeft = { commandBus.setCameraMode(CameraMode.PHOTO) },
                onSelectRight = { commandBus.setCameraMode(CameraMode.VIDEO) }
            )

            SettingSegmentRow(
                label = "VIDEO RESOLUTION",
                leftLabel = "1080P",
                rightLabel = "4K UHD",
                isLeftSelected = state.videoResolution == VideoResolution.HD_1080P,
                onSelectLeft = { commandBus.setVideoResolution(VideoResolution.HD_1080P) },
                onSelectRight = { commandBus.setVideoResolution(VideoResolution.UHD_4K) }
            )

            SettingSegmentRow(
                label = "TARGET FRAME RATE",
                leftLabel = "30 FPS",
                rightLabel = "60 FPS",
                isLeftSelected = state.videoFrameRate == VideoFrameRate.FPS_30,
                onSelectLeft = { commandBus.setVideoFrameRate(VideoFrameRate.FPS_30) },
                onSelectRight = { commandBus.setVideoFrameRate(VideoFrameRate.FPS_60) }
            )

            MultiOptionRow(
                label = "JPEG QUALITY",
                options = JpegQualityPreset.entries.map { it.label },
                selectedIndex = JpegQualityPreset.entries.indexOf(state.jpegQuality),
                testTagPrefix = "settings_jpeg_quality",
                onSelect = { idx -> commandBus.setJpegQuality(JpegQualityPreset.entries[idx]) }
            )

            SettingSwitchRow(
                title = "MIRROR FRONT SELFIE",
                subtitle = "Save front-camera captures mirrored like the preview",
                checked = state.mirrorFrontCamera,
                testTag = "mirror_front_toggle",
                onCheckedChange = { commandBus.setMirrorFrontCamera(it) }
            )

            SettingSwitchRow(
                title = "FRONT SENSOR EXPOSURE LIFT (+0.35 EV)",
                subtitle = "Adaptive front-camera shadow lift so selfies match stock brightness",
                checked = state.frontSensorBoostEnabled,
                testTag = "front_sensor_boost_toggle",
                onCheckedChange = { commandBus.setFrontSensorBoostEnabled(it) }
            )

            SettingSwitchRow(
                title = "SHUTTER SOUND",
                subtitle = "Hardware shutter click audio on capture",
                checked = state.shutterSoundEnabled,
                testTag = "shutter_sound_toggle",
                onCheckedChange = { commandBus.setShutterSoundEnabled(it) }
            )

            SettingSwitchRow(
                title = "TACTILE HAPTIC TICKS",
                subtitle = "Precision detent haptics on optics dials & CC sliders",
                checked = state.hapticsEnabled,
                testTag = "haptics_toggle",
                onCheckedChange = { commandBus.setHapticsEnabled(it) }
            )

            SettingSwitchRow(
                title = "DUAL-SAVE PHOTO (RAW + CC)",
                subtitle = "Saves Clean Original + Graded JPG via MediaStore",
                checked = state.dualSaveEnabled,
                testTag = "dual_save_toggle",
                onCheckedChange = { commandBus.setDualSave(it) }
            )

            SettingSwitchRow(
                title = "ARCHIVAL EXIF FRAME STAMP",
                subtitle = "Clean bottom border stamping PIXI ZERO • ISO • SHUTTER • LUT",
                checked = state.archivalFrameStampEnabled,
                testTag = "archival_stamp_toggle",
                onCheckedChange = { commandBus.setArchivalFrameStamp(it) }
            )
        }

        // Section 3: LUT & Preset Storage Manager
        SettingsCard(title = "LUT & PRESET BACKUP MANAGER") {
            StorageActionRow(
                icon = Icons.Default.IosShare,
                title = "EXPORT FULL BACKUP (.PIXI.JSON)",
                badge = "$customPresetCount LOOKS · ${state.memorySlots.size} SLOTS",
                testTag = "settings_export_full_backup",
                onClick = onExportFullBackup
            )

            StorageActionRow(
                icon = Icons.Default.FileDownload,
                title = "IMPORT BACKUP OR PRESET PACK",
                badge = "RESTORE",
                testTag = "settings_import_preset_pack",
                onClick = onImportPresetPack
            )

            StorageActionRow(
                icon = Icons.Default.FolderOpen,
                title = "IMPORT LOCAL .CUBE LUT",
                badge = "OFFLINE 3D LUT",
                testTag = "settings_import_local_cube",
                onClick = onImportLocalCube
            )

            StorageActionRow(
                icon = Icons.Default.IosShare,
                title = "EXPORT CUSTOM PRESETS ONLY",
                badge = "$customPresetCount SAVED",
                testTag = "settings_export_all_presets",
                onClick = onExportAllCustomPresets
            )
        }

        // Section 4: Gemini BYOK Key Vault
        SettingsCard(title = "GEMINI BYOK KEY VAULT") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = null,
                        tint = PixiPureWhite,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (state.geminiApiKeySaved) {
                            "KEY: ${state.geminiApiKeyMasked}"
                        } else {
                            "PERSONAL GEMINI API KEY"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiSecondarySilver
                    )
                }
                Box(
                    modifier = Modifier
                        .background(PixiObsidianElevated)
                        .border(1.dp, PixiBorderHairline, RoundedCornerShape(2.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (state.geminiApiKeySaved) "ENCRYPTED" else "UNSET",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.geminiApiKeySaved) PixiPureWhite else PixiSecondarySilver
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(3.dp))
                    .background(PixiObsidianElevated)
                    .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (apiKeyDraft.isEmpty()) {
                        Text(
                            text = "Enter personal Gemini API Key...",
                            style = MaterialTheme.typography.bodySmall,
                            color = PixiSecondarySilver
                        )
                    }
                    BasicTextField(
                        value = apiKeyDraft,
                        onValueChange = { apiKeyDraft = it },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = PixiPureWhite),
                        cursorBrush = SolidColor(PixiPureWhite),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .testTag("byok_api_key_input")
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(PixiPureWhite)
                        .testTag("save_byok_key_button")
                        .clickable {
                            if (apiKeyDraft.isNotBlank()) {
                                onSaveApiKey(apiKeyDraft)
                                apiKeyDraft = ""
                            }
                        }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "STORE",
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiPitchBlack
                    )
                }

                if (state.geminiApiKeySaved) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .height(30.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .border(1.dp, PixiBorderHairline, RoundedCornerShape(2.dp))
                            .testTag("clear_byok_key_button")
                            .clickable(onClick = onClearApiKey)
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "CLR",
                            style = MaterialTheme.typography.labelSmall,
                            color = PixiSecondarySilver
                        )
                    }
                }
            }

            StorageActionRow(
                icon = Icons.Default.Terminal,
                title = "VIEW REGISTERED AI TOOLS",
                badge = "${registeredAiTools.size} TOOLS",
                testTag = "view_registered_ai_tools_button",
                onClick = { showToolsDialog = true }
            )
        }
    }

    if (showToolsDialog) {
        RegisteredAiToolsDialog(
            tools = registeredAiTools,
            onDismiss = { showToolsDialog = false }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(PixiPitchBlack)
            .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = PixiPureWhite
        )
        content()
    }
}

@Composable
private fun MultiOptionRow(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    testTagPrefix: String,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = PixiSecondarySilver
        )
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(3.dp))
                .background(PixiObsidianElevated)
                .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
        ) {
            options.forEachIndexed { idx, opt ->
                val isSelected = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .background(if (isSelected) PixiPureWhite else PixiObsidianElevated)
                        .testTag("${testTagPrefix}_$idx")
                        .clickable { onSelect(idx) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = opt,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) PixiPitchBlack else PixiPureWhite
                    )
                }
            }
        }
    }
}

@Composable
private fun StorageActionRow(
    icon: ImageVector,
    title: String,
    badge: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(PixiObsidianElevated)
            .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = PixiPureWhite,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = PixiPureWhite
            )
        }
        Text(
            text = badge,
            style = MaterialTheme.typography.labelSmall,
            color = PixiSecondarySilver
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = PixiPureWhite
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = PixiSecondarySilver
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = PixiPitchBlack,
                checkedTrackColor = PixiPureWhite,
                uncheckedThumbColor = PixiSecondarySilver,
                uncheckedTrackColor = PixiObsidianElevated,
                uncheckedBorderColor = PixiBorderHairline
            )
        )
    }
}

@Composable
private fun SettingSegmentRow(
    label: String,
    leftLabel: String,
    rightLabel: String,
    isLeftSelected: Boolean,
    onSelectLeft: () -> Unit,
    onSelectRight: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = PixiSecondarySilver
        )
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(3.dp))
                .background(PixiObsidianElevated)
                .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
        ) {
            Box(
                modifier = Modifier
                    .background(if (isLeftSelected) PixiPureWhite else PixiObsidianElevated)
                    .clickable(onClick = onSelectLeft)
                    .padding(horizontal = 11.dp, vertical = 6.dp)
            ) {
                Text(
                    text = leftLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isLeftSelected) PixiPitchBlack else PixiPureWhite
                )
            }
            Box(
                modifier = Modifier
                    .background(if (!isLeftSelected) PixiPureWhite else PixiObsidianElevated)
                    .clickable(onClick = onSelectRight)
                    .padding(horizontal = 11.dp, vertical = 6.dp)
            ) {
                Text(
                    text = rightLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (!isLeftSelected) PixiPitchBlack else PixiPureWhite
                )
            }
        }
    }
}

@Composable
private fun RegisteredAiToolsDialog(
    tools: List<RegisteredAiTool>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PixiObsidian,
        titleContentColor = PixiPureWhite,
        title = {
            Column {
                Text("Registered AI Tools", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Atomic functions exposed for Gemini BYOK Function Calling",
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiSecondarySilver
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                items(tools, key = { it.name }) { tool ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(3.dp))
                            .background(PixiPitchBlack)
                            .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${tool.name}()",
                                style = MaterialTheme.typography.labelLarge,
                                color = PixiPureWhite
                            )
                            Text(
                                text = tool.domain,
                                style = MaterialTheme.typography.labelSmall,
                                color = PixiSecondarySilver
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tool.parameters,
                            style = MaterialTheme.typography.labelSmall,
                            color = PixiPureWhite.copy(alpha = 0.85f)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tool.description,
                            style = MaterialTheme.typography.labelSmall,
                            color = PixiSecondarySilver
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("CLOSE", color = PixiPureWhite)
            }
        }
    )
}

/**
 * Full-Screen Machined Modal Settings Sheet invoked from the Top HUD Gear button.
 * Strictly respects `statusBarsPadding()`, `displayCutoutPadding()`, and `navigationBarsPadding()`.
 */
@Composable
fun SettingsModalSheet(
    state: CameraState,
    commandBus: CameraCommandBus,
    registeredAiTools: List<RegisteredAiTool>,
    onImportLocalCube: () -> Unit,
    onImportPresetPack: () -> Unit,
    onExportAllCustomPresets: () -> Unit,
    onExportFullBackup: () -> Unit,
    onSaveApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PixiPitchBlack)
            .statusBarsPadding()
            .displayCutoutPadding()
            .navigationBarsPadding()
            .testTag("settings_modal_sheet")
    ) {
        // Machined Modal Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PixiObsidian)
                .border(1.dp, PixiBorderHairline)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = null,
                    tint = PixiPureWhite,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "SYSTEM & HARDWARE SETTINGS",
                    style = MaterialTheme.typography.titleSmall,
                    color = PixiPureWhite
                )
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(PixiObsidianElevated)
                    .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
                    .testTag("close_settings_modal_button")
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close settings",
                    tint = PixiPureWhite,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        SettingsPanel(
            state = state,
            commandBus = commandBus,
            registeredAiTools = registeredAiTools,
            onImportLocalCube = onImportLocalCube,
            onImportPresetPack = onImportPresetPack,
            onExportAllCustomPresets = onExportAllCustomPresets,
            onExportFullBackup = onExportFullBackup,
            onSaveApiKey = onSaveApiKey,
            onClearApiKey = onClearApiKey,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )
    }
}
