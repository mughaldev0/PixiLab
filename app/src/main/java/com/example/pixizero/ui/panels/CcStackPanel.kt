package com.example.pixizero.ui.panels

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.example.pixizero.state.CCLayer
import com.example.pixizero.state.CCLayerType
import com.example.pixizero.state.CCParamKeys
import com.example.pixizero.state.CameraCommandBus
import com.example.pixizero.state.CameraState
import com.example.pixizero.state.PixiPreset
import com.example.pixizero.state.QuickCcMacro
import com.example.pixizero.state.ToneCurveChannel
import com.example.ui.theme.PixiBorderHairline
import com.example.ui.theme.PixiBorderStrong
import com.example.ui.theme.PixiMutedDim
import com.example.ui.theme.PixiObsidian
import com.example.ui.theme.PixiObsidianElevated
import com.example.ui.theme.PixiPitchBlack
import com.example.ui.theme.PixiPureWhite
import com.example.ui.theme.PixiSecondarySilver

/**
 * Tab 2 — CC STACK (Alight Motion-Style Reorderable Layer Engine).
 * Controls all 5 single-pass GPU layers in user-defined execution order:
 * 1. Tone & Exposure
 * 2. RGB Tone Curve (interactive 5-point Bezier/Hermite curve baked to 256x1 LUT)
 * 3. Color & Split Tone
 * 4. Cinema Optics (Halation, Vignette, 35mm Grain)
 * 5. 3D LUT Layer
 * Each layer provides Enable toggle, Solo (`S`) toggle, Up/Down reorder controls,
 * Opacity/Mix slider, and machined Canvas sliders with double-tap reset.
 */
@Composable
fun CcStackPanel(
    state: CameraState,
    commandBus: CameraCommandBus,
    onExportPreset: (String) -> Unit,
    onExportPresetExternal: (String) -> Unit,
    onImportPresetExternal: () -> Unit,
    onDeletePreset: (String) -> Unit,
    onShareQr: () -> Unit,
    onScanQr: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expandedLayerId by remember { mutableStateOf<String?>(state.ccLayers.firstOrNull()?.id) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        // Export / Import JSON + Offline Share QR / Scan QR Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            PresetActionButton(
                label = "EXPORT",
                icon = Icons.Default.BookmarkAdd,
                testTag = "save_preset_button",
                onClick = { showExportDialog = true },
                modifier = Modifier.weight(1f)
            )
            PresetActionButton(
                label = "LOAD (${state.savedPresets.size})",
                icon = Icons.Default.FolderOpen,
                testTag = "load_preset_button",
                onClick = { showImportDialog = true },
                modifier = Modifier.weight(1f)
            )
            PresetActionButton(
                label = "SHARE QR",
                icon = Icons.Default.QrCode2,
                testTag = "share_qr_preset_button",
                onClick = onShareQr,
                modifier = Modifier.weight(1f)
            )
            PresetActionButton(
                label = "SCAN QR",
                icon = Icons.Default.QrCodeScanner,
                testTag = "scan_qr_preset_button",
                onClick = onScanQr,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(5.dp))

        // Quick CC Macros + 14-Step Undo Strip (1-Tap Grade Views)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier
                    .height(26.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (state.canUndoCC) PixiPureWhite else PixiObsidianElevated)
                    .border(
                        1.dp,
                        if (state.canUndoCC) PixiPureWhite else PixiBorderHairline,
                        RoundedCornerShape(3.dp)
                    )
                    .testTag("cc_stack_undo_button")
                    .clickable(enabled = state.canUndoCC) { commandBus.undoLastCC() }
                    .padding(horizontal = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo last CC edit",
                    tint = if (state.canUndoCC) PixiPitchBlack else PixiMutedDim,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "UNDO",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.canUndoCC) PixiPitchBlack else PixiMutedDim
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuickCcMacro.entries.forEach { macro ->
                    Box(
                        modifier = Modifier
                            .height(26.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(PixiPitchBlack)
                            .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
                            .testTag("cc_macro_${macro.name.lowercase()}")
                            .clickable { commandBus.applyQuickCcMacro(macro) }
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = macro.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = PixiPureWhite,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(5.dp))

        // Reset Layers Bar (preserves active LUT, pushes to 14-step Undo)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(PixiPitchBlack)
                .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
                .testTag("cc_clear_all_layers_button")
                .clickable { commandBus.clearCCLayersOnly() }
                .padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Reset Layers",
                style = MaterialTheme.typography.labelSmall,
                color = PixiPureWhite
            )
            Text(
                text = "Neutral",
                style = MaterialTheme.typography.labelSmall,
                color = PixiSecondarySilver
            )
        }

        Spacer(modifier = Modifier.height(5.dp))

        // Clean empty state if all CC layers are muted/disabled, otherwise Reorderable Stack
        val hasEnabledLayer = state.ccLayers.any { it.enabled }
        if (state.ccLayers.isEmpty() || !hasEnabledLayer) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(3.dp))
                    .background(PixiPitchBlack)
                    .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "No active layers",
                        style = MaterialTheme.typography.labelMedium,
                        color = PixiSecondarySilver
                    )
                    Box(
                        modifier = Modifier
                            .height(32.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(PixiPureWhite)
                            .testTag("cc_add_layer_button")
                            .clickable {
                                val firstId = state.ccLayers.firstOrNull()?.id
                                if (firstId != null) {
                                    commandBus.toggleCCLayer(firstId, true)
                                    expandedLayerId = firstId
                                } else {
                                    commandBus.clearCCLayersOnly()
                                }
                            }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+ Add Layer",
                            style = MaterialTheme.typography.labelSmall,
                            color = PixiPitchBlack
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                itemsIndexed(state.ccLayers, key = { _, layer -> layer.id }) { index, layer ->
                    val isExpanded = expandedLayerId == layer.id
                    val isSolo = state.soloLayerId == layer.id
                    val isMutedByOtherSolo = state.soloLayerId != null && !isSolo

                    CCLayerCard(
                        orderIndex = index,
                        totalCount = state.ccLayers.size,
                        layer = layer,
                        activeLutName = state.activeLutName,
                        hapticsEnabled = state.hapticsEnabled,
                        isExpanded = isExpanded,
                        isSolo = isSolo,
                        isMutedBySolo = isMutedByOtherSolo,
                        onToggleExpand = { expandedLayerId = if (isExpanded) null else layer.id },
                        onToggleEnabled = { commandBus.toggleCCLayer(layer.id, !layer.enabled) },
                        onToggleSolo = { commandBus.soloCCLayer(layer.id) },
                        onMoveUp = { if (index > 0) commandBus.reorderCCLayers(index, index - 1) },
                        onMoveDown = { if (index < state.ccLayers.lastIndex) commandBus.reorderCCLayers(index, index + 1) },
                        onOpacityChange = { commandBus.setCCLayerOpacity(layer.id, it) },
                        onParamChange = { key, value -> commandBus.updateCCLayerParam(layer.id, key, value) },
                        onResetCurveChannel = { ch -> commandBus.resetToneCurveChannel(ch) }
                    )
                }
            }
        }
    }

    if (showExportDialog) {
        ExportPresetDialog(
            onDismiss = { showExportDialog = false },
            onSaveInternal = { name ->
                onExportPreset(name)
                showExportDialog = false
            },
            onExportFile = { name ->
                onExportPresetExternal(name)
                showExportDialog = false
            }
        )
    }

    if (showImportDialog) {
        ImportPresetDialog(
            presets = state.savedPresets,
            onDismiss = { showImportDialog = false },
            onSelect = { preset ->
                commandBus.applyPreset(preset)
                showImportDialog = false
            },
            onImportJsonFile = {
                showImportDialog = false
                onImportPresetExternal()
            },
            onDelete = onDeletePreset
        )
    }
}

@Composable
private fun PresetActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(32.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(PixiObsidianElevated)
            .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = PixiPureWhite,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = PixiPureWhite,
            maxLines = 1
        )
    }
}

@Composable
private fun CCLayerCard(
    orderIndex: Int,
    totalCount: Int,
    layer: CCLayer,
    activeLutName: String?,
    hapticsEnabled: Boolean,
    isExpanded: Boolean,
    isSolo: Boolean,
    isMutedBySolo: Boolean,
    onToggleExpand: () -> Unit,
    onToggleEnabled: () -> Unit,
    onToggleSolo: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onOpacityChange: (Float) -> Unit,
    onParamChange: (String, Float) -> Unit,
    onResetCurveChannel: (ToneCurveChannel) -> Unit
) {
    val activeVisual = (layer.enabled && !isMutedBySolo) || isSolo

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(PixiPitchBlack)
            .border(
                width = 1.dp,
                color = if (isSolo) PixiPureWhite else if (isExpanded) PixiBorderStrong else PixiBorderHairline,
                shape = RoundedCornerShape(3.dp)
            )
    ) {
        // Layer Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = layer.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (activeVisual) PixiPureWhite else PixiMutedDim,
                        maxLines = 1
                    )
                    val subtitle = if (layer.type == CCLayerType.LUT_3D) {
                        activeLutName ?: "No 3D LUT"
                    } else {
                        "Mix ${(layer.opacity * 100).toInt()}%"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiSecondarySilver,
                        maxLines = 1
                    )
                }
            }

            // Reorder Up/Down + Solo (S) + Enable (ON/OFF) + Expand chevron
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                SmallMachinedIconButton(
                    icon = Icons.Default.ArrowUpward,
                    enabled = orderIndex > 0,
                    contentDesc = "Move layer up",
                    testTag = "cc_up_${layer.id}",
                    onClick = onMoveUp
                )
                SmallMachinedIconButton(
                    icon = Icons.Default.ArrowDownward,
                    enabled = orderIndex < totalCount - 1,
                    contentDesc = "Move layer down",
                    testTag = "cc_down_${layer.id}",
                    onClick = onMoveDown
                )

                // Solo (S) Toggle
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (isSolo) PixiPureWhite else PixiObsidianElevated)
                        .border(1.dp, PixiBorderHairline, RoundedCornerShape(2.dp))
                        .testTag("cc_solo_${layer.id}")
                        .clickable(onClick = onToggleSolo),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "S",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSolo) PixiPitchBlack else PixiSecondarySilver
                    )
                }

                // Crisp Machined ON/OFF Toggle
                Box(
                    modifier = Modifier
                        .height(26.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (layer.enabled) PixiPureWhite else PixiObsidianElevated)
                        .border(1.dp, PixiBorderHairline, RoundedCornerShape(2.dp))
                        .testTag("cc_layer_switch_${layer.id}")
                        .clickable(onClick = onToggleEnabled)
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (layer.enabled) "ON" else "OFF",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (layer.enabled) PixiPitchBlack else PixiSecondarySilver
                    )
                }

                Icon(
                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = PixiSecondarySilver,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // Expanded Layer Controls (zero bouncy animation — instant machined reveal)
        if (isExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PixiObsidian)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MachinedTickSlider(
                    label = "LAYER MIX / OPACITY",
                    value = layer.opacity,
                    defaultValue = 1.0f,
                    range = 0f..1f,
                    valueText = "${(layer.opacity * 100).toInt()}%",
                    hapticsEnabled = hapticsEnabled,
                    onValueChange = onOpacityChange
                )

                when (layer.type) {
                    CCLayerType.TONE_EXPOSURE -> {
                        MachinedTickSlider(
                            label = "EXPOSURE",
                            value = layer.param(CCParamKeys.EXPOSURE, 0f),
                            defaultValue = 0f,
                            range = -2f..2f,
                            valueText = String.format("%+.2f EV", layer.param(CCParamKeys.EXPOSURE, 0f)),
                            hapticsEnabled = hapticsEnabled,
                            onValueChange = { onParamChange(CCParamKeys.EXPOSURE, it) }
                        )
                        MachinedTickSlider(
                            label = "CONTRAST",
                            value = layer.param(CCParamKeys.CONTRAST, 0f),
                            defaultValue = 0f,
                            range = -1f..1f,
                            valueText = String.format("%+.0f", layer.param(CCParamKeys.CONTRAST, 0f) * 100f),
                            hapticsEnabled = hapticsEnabled,
                            onValueChange = { onParamChange(CCParamKeys.CONTRAST, it) }
                        )
                        MachinedTickSlider(
                            label = "HIGHLIGHTS",
                            value = layer.param(CCParamKeys.HIGHLIGHTS, 0f),
                            defaultValue = 0f,
                            range = -1f..1f,
                            valueText = String.format("%+.0f", layer.param(CCParamKeys.HIGHLIGHTS, 0f) * 100f),
                            hapticsEnabled = hapticsEnabled,
                            onValueChange = { onParamChange(CCParamKeys.HIGHLIGHTS, it) }
                        )
                        MachinedTickSlider(
                            label = "SHADOWS",
                            value = layer.param(CCParamKeys.SHADOWS, 0f),
                            defaultValue = 0f,
                            range = -1f..1f,
                            valueText = String.format("%+.0f", layer.param(CCParamKeys.SHADOWS, 0f) * 100f),
                            hapticsEnabled = hapticsEnabled,
                            onValueChange = { onParamChange(CCParamKeys.SHADOWS, it) }
                        )
                        MachinedTickSlider(
                            label = "FADE (BLACK LIFT)",
                            value = layer.param(CCParamKeys.FADE, 0f),
                            defaultValue = 0f,
                            range = 0f..1f,
                            valueText = "${(layer.param(CCParamKeys.FADE, 0f) * 100f).toInt()}%",
                            hapticsEnabled = hapticsEnabled,
                            onValueChange = { onParamChange(CCParamKeys.FADE, it) }
                        )
                        MachinedTickSlider(
                            label = "CLARITY (MICRO-CONTRAST)",
                            value = layer.param(CCParamKeys.CLARITY, 0f),
                            defaultValue = 0f,
                            range = -1f..1f,
                            valueText = String.format("%+.0f", layer.param(CCParamKeys.CLARITY, 0f) * 100f),
                            hapticsEnabled = hapticsEnabled,
                            onValueChange = { onParamChange(CCParamKeys.CLARITY, it) }
                        )
                        MachinedTickSlider(
                            label = "SHARPNESS",
                            value = layer.param(CCParamKeys.SHARPNESS, 0f),
                            defaultValue = 0f,
                            range = 0f..1f,
                            valueText = "${(layer.param(CCParamKeys.SHARPNESS, 0f) * 100f).toInt()}%",
                            hapticsEnabled = hapticsEnabled,
                            onValueChange = { onParamChange(CCParamKeys.SHARPNESS, it) }
                        )
                        MachinedTickSlider(
                            label = "NOISE REDUCTION",
                            value = layer.param(CCParamKeys.NOISE_REDUCTION, 0f),
                            defaultValue = 0f,
                            range = 0f..1f,
                            valueText = "${(layer.param(CCParamKeys.NOISE_REDUCTION, 0f) * 100f).toInt()}%",
                            hapticsEnabled = hapticsEnabled,
                            onValueChange = { onParamChange(CCParamKeys.NOISE_REDUCTION, it) }
                        )
                    }

                    CCLayerType.RGB_TONE_CURVE -> {
                        ToneCurveEditor(
                            layer = layer,
                            onPointChange = onParamChange,
                            onResetChannel = onResetCurveChannel
                        )
                    }

                    CCLayerType.COLOR_SPLIT_TONE -> {
                        MachinedTickSlider(
                            label = "SATURATION",
                            value = layer.param(CCParamKeys.SATURATION, 0f),
                            defaultValue = 0f,
                            range = -1f..1f,
                            valueText = String.format("%+.0f", layer.param(CCParamKeys.SATURATION, 0f) * 100f),
                            onValueChange = { onParamChange(CCParamKeys.SATURATION, it) }
                        )
                        MachinedTickSlider(
                            label = "VIBRANCE",
                            value = layer.param(CCParamKeys.VIBRANCE, 0f),
                            defaultValue = 0f,
                            range = -1f..1f,
                            valueText = String.format("%+.0f", layer.param(CCParamKeys.VIBRANCE, 0f) * 100f),
                            onValueChange = { onParamChange(CCParamKeys.VIBRANCE, it) }
                        )
                        MachinedTickSlider(
                            label = "TEMP (COOL ↔ WARM)",
                            value = layer.param(CCParamKeys.TEMPERATURE, 0f),
                            defaultValue = 0f,
                            range = -1f..1f,
                            valueText = String.format("%+.0f", layer.param(CCParamKeys.TEMPERATURE, 0f) * 100f),
                            onValueChange = { onParamChange(CCParamKeys.TEMPERATURE, it) }
                        )
                        MachinedTickSlider(
                            label = "TINT (GRN ↔ MAG)",
                            value = layer.param(CCParamKeys.TINT, 0f),
                            defaultValue = 0f,
                            range = -1f..1f,
                            valueText = String.format("%+.0f", layer.param(CCParamKeys.TINT, 0f) * 100f),
                            onValueChange = { onParamChange(CCParamKeys.TINT, it) }
                        )
                        MachinedTickSlider(
                            label = "SHADOW HUE",
                            value = layer.param(CCParamKeys.SHADOW_HUE, 0.58f),
                            defaultValue = 0.58f,
                            range = 0f..1f,
                            valueText = "${(layer.param(CCParamKeys.SHADOW_HUE, 0.58f) * 360).toInt()}°",
                            onValueChange = { onParamChange(CCParamKeys.SHADOW_HUE, it) }
                        )
                        MachinedTickSlider(
                            label = "SHADOW SAT",
                            value = layer.param(CCParamKeys.SHADOW_SAT, 0f),
                            defaultValue = 0f,
                            range = 0f..1f,
                            valueText = "${(layer.param(CCParamKeys.SHADOW_SAT, 0f) * 100).toInt()}%",
                            onValueChange = { onParamChange(CCParamKeys.SHADOW_SAT, it) }
                        )
                        MachinedTickSlider(
                            label = "HIGHLIGHT HUE",
                            value = layer.param(CCParamKeys.HIGHLIGHT_HUE, 0.11f),
                            defaultValue = 0.11f,
                            range = 0f..1f,
                            valueText = "${(layer.param(CCParamKeys.HIGHLIGHT_HUE, 0.11f) * 360).toInt()}°",
                            onValueChange = { onParamChange(CCParamKeys.HIGHLIGHT_HUE, it) }
                        )
                        MachinedTickSlider(
                            label = "HIGHLIGHT SAT",
                            value = layer.param(CCParamKeys.HIGHLIGHT_SAT, 0f),
                            defaultValue = 0f,
                            range = 0f..1f,
                            valueText = "${(layer.param(CCParamKeys.HIGHLIGHT_SAT, 0f) * 100).toInt()}%",
                            onValueChange = { onParamChange(CCParamKeys.HIGHLIGHT_SAT, it) }
                        )
                    }

                    CCLayerType.CINEMA_OPTICS -> {
                        MachinedTickSlider(
                            label = "HALATION GLOW",
                            value = layer.param(CCParamKeys.HALATION_INTENSITY, 0f),
                            defaultValue = 0f,
                            range = 0f..1f,
                            valueText = "${(layer.param(CCParamKeys.HALATION_INTENSITY, 0f) * 100).toInt()}%",
                            onValueChange = { onParamChange(CCParamKeys.HALATION_INTENSITY, it) }
                        )
                        MachinedTickSlider(
                            label = "HALATION THRESHOLD",
                            value = layer.param(CCParamKeys.HALATION_THRESHOLD, 0.82f),
                            defaultValue = 0.82f,
                            range = 0.5f..0.98f,
                            valueText = "${(layer.param(CCParamKeys.HALATION_THRESHOLD, 0.82f) * 100).toInt()}%",
                            onValueChange = { onParamChange(CCParamKeys.HALATION_THRESHOLD, it) }
                        )
                        MachinedTickSlider(
                            label = "VIGNETTE RADIUS",
                            value = layer.param(CCParamKeys.VIGNETTE_RADIUS, 0.85f),
                            defaultValue = 0.85f,
                            range = 0.25f..1.0f,
                            valueText = "${(layer.param(CCParamKeys.VIGNETTE_RADIUS, 0.85f) * 100).toInt()}%",
                            onValueChange = { onParamChange(CCParamKeys.VIGNETTE_RADIUS, it) }
                        )
                        MachinedTickSlider(
                            label = "VIGNETTE SOFTNESS",
                            value = layer.param(CCParamKeys.VIGNETTE_SOFTNESS, 0.35f),
                            defaultValue = 0.35f,
                            range = 0.05f..0.75f,
                            valueText = "${(layer.param(CCParamKeys.VIGNETTE_SOFTNESS, 0.35f) * 100).toInt()}%",
                            onValueChange = { onParamChange(CCParamKeys.VIGNETTE_SOFTNESS, it) }
                        )
                        MachinedTickSlider(
                            label = "35MM FILM GRAIN",
                            value = layer.param(CCParamKeys.FILM_GRAIN, 0f),
                            defaultValue = 0f,
                            range = 0f..1f,
                            valueText = "${(layer.param(CCParamKeys.FILM_GRAIN, 0f) * 100).toInt()}%",
                            onValueChange = { onParamChange(CCParamKeys.FILM_GRAIN, it) }
                        )
                    }

                    CCLayerType.LUT_3D -> {
                        MachinedTickSlider(
                            label = "3D LUT INTENSITY",
                            value = layer.param(CCParamKeys.LUT_INTENSITY, 0.85f),
                            defaultValue = 0.85f,
                            range = 0f..1f,
                            valueText = "${(layer.param(CCParamKeys.LUT_INTENSITY, 0.85f) * 100).toInt()}%",
                            onValueChange = { onParamChange(CCParamKeys.LUT_INTENSITY, it) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallMachinedIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    contentDesc: String,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(PixiObsidianElevated)
            .border(1.dp, PixiBorderHairline, RoundedCornerShape(2.dp))
            .testTag(testTag)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDesc,
            tint = if (enabled) PixiPureWhite else PixiMutedDim,
            modifier = Modifier.size(13.dp)
        )
    }
}

/**
 * Custom Compose Canvas precision tick-bar slider.
 * Supports immediate 120Hz touch dragging and double-tap to reset to defaultValue.
 */
@Composable
internal fun MachinedTickSlider(
    label: String,
    value: Float,
    defaultValue: Float,
    range: ClosedFloatingPointRange<Float>,
    valueText: String,
    hapticsEnabled: Boolean = true,
    onValueChange: (Float) -> Unit
) {
    val span = (range.endInclusive - range.start).coerceAtLeast(0.0001f)
    val fraction = ((value - range.start) / span).coerceIn(0f, 1f)
    val defaultFraction = ((defaultValue - range.start) / span).coerceIn(0f, 1f)
    val haptic = LocalHapticFeedback.current
    var lastDetent by remember { mutableStateOf((fraction * 20f).roundToInt()) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = PixiSecondarySilver
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                color = PixiPureWhite
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(PixiObsidianElevated)
                .border(1.dp, PixiBorderHairline, RoundedCornerShape(2.dp))
                .pointerInput(range, hapticsEnabled) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onValueChange(defaultValue)
                        },
                        onTap = { pos ->
                            val f = (pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onValueChange(range.start + f * span)
                        }
                    )
                }
                .pointerInput(range, hapticsEnabled) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val f = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val detent = (f * 20f).roundToInt()
                        if (detent != lastDetent) {
                            lastDetent = detent
                            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onValueChange(range.start + f * span)
                    }
                }
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp)
            ) {
                val w = size.width
                val h = size.height
                val midY = h / 2f

                // Subtle calibrated ticks
                for (i in 0..20) {
                    val tx = (i / 20f) * w
                    val tickH = if (i % 5 == 0) 8.dp.toPx() else 4.dp.toPx()
                    drawLine(
                        color = PixiMutedDim.copy(alpha = 0.55f),
                        start = Offset(tx, midY - tickH / 2f),
                        end = Offset(tx, midY + tickH / 2f),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Active fill segment from default origin to current value
                val startX = defaultFraction * w
                val curX = fraction * w
                drawLine(
                    color = PixiPureWhite,
                    start = Offset(startX, midY),
                    end = Offset(curX, midY),
                    strokeWidth = 2.dp.toPx()
                )

                // Crisp vertical machined thumb needle
                drawLine(
                    color = PixiPureWhite,
                    start = Offset(curX, 2.dp.toPx()),
                    end = Offset(curX, h - 2.dp.toPx()),
                    strokeWidth = 2.5.dp.toPx()
                )
            }
        }
    }
}

@Composable
private fun ExportPresetDialog(
    onDismiss: () -> Unit,
    onSaveInternal: (String) -> Unit,
    onExportFile: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PixiObsidian,
        titleContentColor = PixiPureWhite,
        textContentColor = PixiSecondarySilver,
        title = { Text("EXPORT PIXI PRESET (.JSON)", style = MaterialTheme.typography.titleSmall) },
        text = {
            Column {
                Text(
                    "Serializes all 5 CC layers, execution order, RGB Tone Curves, and active LUT to JSON.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PixiSecondarySilver
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    placeholder = { Text("e.g. Monochrome Leica M11", style = MaterialTheme.typography.bodySmall) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = PixiPureWhite,
                        unfocusedTextColor = PixiPureWhite,
                        focusedBorderColor = PixiPureWhite,
                        unfocusedBorderColor = PixiBorderHairline,
                        cursorColor = PixiPureWhite
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preset_name_input")
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(
                    onClick = { onExportFile(name) },
                    modifier = Modifier.testTag("export_preset_file_button")
                ) {
                    Text("SAVE FILE", color = PixiSecondarySilver)
                }
                TextButton(
                    onClick = { onSaveInternal(name) },
                    modifier = Modifier.testTag("confirm_save_preset_button")
                ) {
                    Text("SAVE VAULT", color = PixiPureWhite)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = PixiSecondarySilver)
            }
        }
    )
}

@Composable
private fun ImportPresetDialog(
    presets: List<PixiPreset>,
    onDismiss: () -> Unit,
    onSelect: (PixiPreset) -> Unit,
    onImportJsonFile: () -> Unit,
    onDelete: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PixiObsidian,
        titleContentColor = PixiPureWhite,
        title = { Text("IMPORT / LOAD PIXI PRESET", style = MaterialTheme.typography.titleSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(PixiPureWhite)
                        .testTag("import_external_json_button")
                        .clickable(onClick = onImportJsonFile)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.FileDownload,
                        contentDescription = null,
                        tint = PixiPitchBlack,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "IMPORT EXTERNAL .JSON FILE",
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiPitchBlack
                    )
                }

                LazyColumn(
                    modifier = Modifier.height(220.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    itemsIndexed(presets, key = { _, p -> p.id }) { _, preset ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(3.dp))
                                .background(PixiPitchBlack)
                                .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
                                .clickable { onSelect(preset) }
                                .padding(9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.name.replace(Regex("^\\d{2}\\.\\s*"), ""),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PixiPureWhite
                                )
                                Text(
                                    text = preset.activeLutName?.let { "LUT: $it" } ?: "CC LAYERS ONLY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PixiSecondarySilver
                                )
                            }
                            if (!preset.isFactory && !preset.id.startsWith("factory_")) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clickable { onDelete(preset.id) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Delete preset",
                                        tint = PixiSecondarySilver,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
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
