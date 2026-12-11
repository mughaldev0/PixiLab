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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.pixizero.state.CameraCommandBus
import com.example.pixizero.state.CameraMode
import com.example.pixizero.state.CameraState
import com.example.pixizero.state.RegisteredAiTool
import com.example.pixizero.state.VideoFrameRate
import com.example.pixizero.state.VideoResolution
import com.example.ui.theme.PixiBorderHairline
import com.example.ui.theme.PixiBorderStrong
import com.example.ui.theme.PixiObsidian
import com.example.ui.theme.PixiObsidianElevated
import com.example.ui.theme.PixiPitchBlack
import com.example.ui.theme.PixiPureWhite
import com.example.ui.theme.PixiSecondarySilver

/**
 * Tab 4 — AI & SYSTEM SETTINGS.
 * Configures Capture & Output (Photo/Video, 1080p/4K, 30/60 FPS, Dual-Save Clean+Graded,
 * Archival EXIF Frame Stamp) and the Gemini BYOK Ready Panel (EncryptedSharedPreferences
 * key vault + read-only inspector of registered `CameraCommandBus` AI tools).
 */
@Composable
fun SettingsPanel(
    state: CameraState,
    commandBus: CameraCommandBus,
    registeredAiTools: List<RegisteredAiTool>,
    onSaveApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit,
    modifier: Modifier = Modifier
) {
    var apiKeyDraft by remember { mutableStateOf("") }
    var showToolsDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Section 1: Capture & Output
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
                text = "CAPTURE & OUTPUT ENGINE",
                style = MaterialTheme.typography.labelLarge,
                color = PixiPureWhite
            )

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

        // Section 2: Gemini BYOK Ready Panel (Phase 2 Integration Bridge)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(3.dp))
                .background(PixiPitchBlack)
                .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                        text = "GEMINI BYOK READY (PHASE 2)",
                        style = MaterialTheme.typography.labelLarge,
                        color = PixiPureWhite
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

            if (state.geminiApiKeySaved) {
                Text(
                    text = "EncryptedSharedPreferences: ${state.geminiApiKeyMasked}",
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiSecondarySilver
                )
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

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(PixiObsidianElevated)
                    .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
                    .testTag("view_registered_ai_tools_button")
                    .clickable { showToolsDialog = true }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Terminal,
                        contentDescription = null,
                        tint = PixiPureWhite,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "VIEW REGISTERED AI TOOLS",
                        style = MaterialTheme.typography.labelMedium,
                        color = PixiPureWhite
                    )
                }
                Text(
                    text = "${registeredAiTools.size} TOOLS",
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiSecondarySilver
                )
            }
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
            style = MaterialTheme.typography.labelMedium,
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
                    .padding(horizontal = 12.dp, vertical = 6.dp)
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
                    .padding(horizontal = 12.dp, vertical = 6.dp)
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
                Text("CAMERACOMMANDBUS // AI TOOLS", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Atomic functions exposed for Phase 2 Gemini BYOK Function Calling",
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
