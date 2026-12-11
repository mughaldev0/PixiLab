package com.example.pixizero.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MergeType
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.pixizero.data.FactoryPresets
import com.example.pixizero.gl.PresetStackCompositor
import com.example.pixizero.state.CCLayerType
import com.example.pixizero.state.CCParamKeys
import com.example.pixizero.state.CameraCommandBus
import com.example.pixizero.state.CameraState
import com.example.pixizero.state.PresetBlendMode
import com.example.pixizero.state.PresetCategory
import com.example.pixizero.state.PresetInnerModule
import com.example.pixizero.state.StackedPresetLayer
import com.example.ui.theme.PixiBorderHairline
import com.example.ui.theme.PixiBorderStrong
import com.example.ui.theme.PixiMutedDim
import com.example.ui.theme.PixiObsidian
import com.example.ui.theme.PixiObsidianElevated
import com.example.ui.theme.PixiPitchBlack
import com.example.ui.theme.PixiPureWhite
import com.example.ui.theme.PixiRecordingRed
import com.example.ui.theme.PixiSecondarySilver

/**
 * Compact Active Preset Stack Bar pinned inside the `PRESETS` browse workspace whenever 1+ presets
 * are active. Shows the live bottom-to-top layer chain (`L1: PORTRA 400 → L2: CINESTILL [SCR 45%]`)
 * with one-tap access to open the full Layer Stack Drawer or Bake directly into a unified preset.
 */
@Composable
fun ActivePresetStackBar(
    stack: List<StackedPresetLayer>,
    soloLayerId: String?,
    onOpenStackDrawer: () -> Unit,
    onOpenBakeDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (stack.isEmpty()) return

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(PixiPitchBlack)
            .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
            .testTag("active_preset_stack_bar")
            .clickable(onClick = onOpenStackDrawer)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Layers,
            contentDescription = "Active preset layer stack",
            tint = PixiPureWhite,
            modifier = Modifier.size(13.dp)
        )

        // Horizontal layer chain summary
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            stack.forEachIndexed { idx, layer ->
                val isSolo = soloLayerId == layer.instanceId
                val isMuted = !layer.enabled || (soloLayerId != null && !isSolo)
                val shortName = layer.presetName
                    .replace(Regex("^\\d{2}\\.\\s*"), "")
                    .uppercase()
                val modeTag = if (idx == 0 && layer.blendMode == PresetBlendMode.NORMAL) {
                    "${(layer.opacity * 100).toInt()}%"
                } else {
                    "${layer.blendMode.shortLabel} ${(layer.opacity * 100).toInt()}%"
                }
                if (idx > 0) {
                    Text(
                        text = "+",
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiMutedDim
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (isSolo) PixiPureWhite else PixiObsidianElevated)
                        .border(
                            0.5.dp,
                            if (isMuted) PixiBorderHairline else PixiBorderStrong,
                            RoundedCornerShape(2.dp)
                        )
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "L${idx + 1}:$shortName [$modeTag]",
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            isSolo -> PixiPitchBlack
                            isMuted -> PixiMutedDim
                            else -> PixiPureWhite
                        },
                        maxLines = 1
                    )
                }
            }
        }

        // Open Stack Drawer Pill
        Box(
            modifier = Modifier
                .height(22.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(PixiObsidianElevated)
                .border(1.dp, PixiBorderStrong, RoundedCornerShape(2.dp))
                .testTag("open_preset_stack_drawer_button")
                .clickable(onClick = onOpenStackDrawer)
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "STACK (${stack.size})",
                style = MaterialTheme.typography.labelSmall,
                color = PixiPureWhite
            )
        }

        // Quick Bake Pill (shown when 2+ layers or customized stack)
        if (stack.size >= 2) {
            Box(
                modifier = Modifier
                    .height(22.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(PixiPureWhite)
                    .testTag("quick_bake_stack_button")
                    .clickable(onClick = onOpenBakeDialog)
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "BAKE",
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiPitchBlack
                )
            }
        }
    }
}

/**
 * Full Multi-Preset Layer Compositor Drawer inside the `PRESETS` workspace.
 * Supports Mute/Enable, Solo (`S`), Master Opacity, 7 Blend Modes, Up/Down Reordering,
 * Layer Removal, Expandable 5-Module Inner Property Inspector, and Bake as Single Preset.
 */
@Composable
fun PresetStackDrawer(
    state: CameraState,
    commandBus: CameraCommandBus,
    onBackToBrowse: () -> Unit,
    onOpenBakeDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expandedInstanceId by remember(state.presetStack.size) {
        mutableStateOf<String?>(state.presetStack.lastOrNull()?.instanceId)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        // Header Bar: ← BROWSE | STACK (N/5) | BAKE | CLEAR
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier
                    .height(28.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(PixiObsidianElevated)
                    .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
                    .testTag("stack_drawer_back_button")
                    .clickable(onClick = onBackToBrowse)
                    .padding(horizontal = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to presets grid",
                    tint = PixiPureWhite,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "BROWSE",
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiPureWhite
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "LAYER STACK (${state.presetStack.size}/${PresetStackCompositor.MAX_STACK_LAYERS})",
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiPureWhite,
                    maxLines = 1
                )
                Text(
                    text = "LUT SLOTS: ${state.activeLutBindings.size}/${PresetStackCompositor.MAX_LUT_SLOTS} • 1-PASS GPU",
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiSecondarySilver,
                    maxLines = 1
                )
            }

            // Bake as Single Preset Button
            Row(
                modifier = Modifier
                    .height(28.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (state.presetStack.isNotEmpty()) PixiPureWhite else PixiObsidianElevated)
                    .border(
                        1.dp,
                        if (state.presetStack.isNotEmpty()) PixiPureWhite else PixiBorderHairline,
                        RoundedCornerShape(3.dp)
                    )
                    .testTag("bake_preset_stack_button")
                    .clickable(enabled = state.presetStack.isNotEmpty(), onClick = onOpenBakeDialog)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MergeType,
                    contentDescription = null,
                    tint = if (state.presetStack.isNotEmpty()) PixiPitchBlack else PixiMutedDim,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "BAKE PRESET",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.presetStack.isNotEmpty()) PixiPitchBlack else PixiMutedDim
                )
            }

            // Clear Stack Button
            Box(
                modifier = Modifier
                    .height(28.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(PixiObsidianElevated)
                    .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
                    .testTag("clear_preset_stack_button")
                    .clickable(enabled = state.presetStack.isNotEmpty()) {
                        commandBus.clearPresetStack()
                    }
                    .padding(horizontal = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "CLEAR",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.presetStack.isNotEmpty()) PixiPureWhite else PixiMutedDim
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (state.presetStack.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(3.dp))
                    .background(PixiPitchBlack)
                    .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "NO PRESET LAYERS STACKED",
                        style = MaterialTheme.typography.labelMedium,
                        color = PixiPureWhite
                    )
                    Text(
                        text = "Tap any preset in BROWSE for Layer 1, then tap + STACK on additional presets to blend up to 5 looks in real time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PixiSecondarySilver
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("preset_stack_layer_list"),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 4.dp)
            ) {
                itemsIndexed(
                    items = state.presetStack,
                    key = { _, layer -> layer.instanceId }
                ) { index, layer ->
                    val isSolo = state.soloPresetLayerId == layer.instanceId
                    val isMutedByOtherSolo = state.soloPresetLayerId != null && !isSolo
                    val isExpanded = expandedInstanceId == layer.instanceId
                    val assignedLutSlot = state.activeLutBindings
                        .firstOrNull { it.lutId == layer.sourcePreset.activeLutId }
                        ?.slotIndex

                    StackedPresetLayerCard(
                        layerIndex = index,
                        totalLayers = state.presetStack.size,
                        layer = layer,
                        assignedLutSlot = assignedLutSlot,
                        hapticsEnabled = state.hapticsEnabled,
                        isSolo = isSolo,
                        isMutedBySolo = isMutedByOtherSolo,
                        isExpanded = isExpanded,
                        onToggleExpand = {
                            expandedInstanceId = if (isExpanded) null else layer.instanceId
                        },
                        onToggleEnabled = {
                            commandBus.togglePresetLayerEnabled(layer.instanceId, !layer.enabled)
                        },
                        onToggleSolo = {
                            commandBus.soloPresetLayer(layer.instanceId)
                        },
                        onMoveUp = {
                            if (index > 0) commandBus.reorderPresetLayer(index, index - 1)
                        },
                        onMoveDown = {
                            if (index < state.presetStack.lastIndex) {
                                commandBus.reorderPresetLayer(index, index + 1)
                            }
                        },
                        onRemove = {
                            commandBus.removePresetLayer(layer.instanceId)
                        },
                        onOpacityChange = { opacity ->
                            commandBus.setPresetLayerOpacity(layer.instanceId, opacity)
                        },
                        onBlendModeSelect = { mode ->
                            commandBus.setPresetLayerBlendMode(layer.instanceId, mode)
                        },
                        onToggleModule = { module, enabled ->
                            commandBus.togglePresetLayerModule(layer.instanceId, module, enabled)
                        },
                        onParamOverride = { key, value ->
                            commandBus.updatePresetLayerOverride(layer.instanceId, key, value)
                        },
                        onLutIntensityChange = { intensity ->
                            commandBus.setPresetLayerLutIntensity(layer.instanceId, intensity)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun StackedPresetLayerCard(
    layerIndex: Int,
    totalLayers: Int,
    layer: StackedPresetLayer,
    assignedLutSlot: Int?,
    hapticsEnabled: Boolean,
    isSolo: Boolean,
    isMutedBySolo: Boolean,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onToggleEnabled: () -> Unit,
    onToggleSolo: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    onOpacityChange: (Float) -> Unit,
    onBlendModeSelect: (PresetBlendMode) -> Unit,
    onToggleModule: (PresetInnerModule, Boolean) -> Unit,
    onParamOverride: (String, Float) -> Unit,
    onLutIntensityChange: (Float) -> Unit
) {
    val visuallyActive = (layer.enabled && !isMutedBySolo) || isSolo
    val cleanTitle = layer.presetName.replace(Regex("^\\d{2}\\.\\s*"), "").uppercase()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(PixiPitchBlack)
            .border(
                width = 1.dp,
                color = when {
                    isSolo -> PixiPureWhite
                    isExpanded -> PixiBorderStrong
                    else -> PixiBorderHairline
                },
                shape = RoundedCornerShape(3.dp)
            )
            .testTag("stacked_preset_card_${layer.instanceId}")
    ) {
        // Layer Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(horizontal = 7.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (visuallyActive) PixiPureWhite else PixiObsidianElevated)
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "L${layerIndex + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (visuallyActive) PixiPitchBlack else PixiMutedDim
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = cleanTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (visuallyActive) PixiPureWhite else PixiMutedDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val modCount = layer.enabledModules.size
                    val lutInfo = if (layer.sourcePreset.activeLutId != null) {
                        assignedLutSlot?.let { " • LUT#${it + 1}" } ?: " • LUT"
                    } else ""
                    Text(
                        text = "${layer.blendMode.label} • ${(layer.opacity * 100).toInt()}% • $modCount/5 MOD$lutInfo",
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiSecondarySilver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Controls: ▲ ▼ S ON/OFF × ▾
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                StackMiniIconButton(
                    icon = Icons.Default.ArrowUpward,
                    enabled = layerIndex > 0,
                    contentDesc = "Move preset layer up",
                    testTag = "stack_up_${layer.instanceId}",
                    onClick = onMoveUp
                )
                StackMiniIconButton(
                    icon = Icons.Default.ArrowDownward,
                    enabled = layerIndex < totalLayers - 1,
                    contentDesc = "Move preset layer down",
                    testTag = "stack_down_${layer.instanceId}",
                    onClick = onMoveDown
                )

                // Solo (S)
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (isSolo) PixiPureWhite else PixiObsidianElevated)
                        .border(1.dp, PixiBorderHairline, RoundedCornerShape(2.dp))
                        .testTag("stack_solo_${layer.instanceId}")
                        .clickable(onClick = onToggleSolo),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "S",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSolo) PixiPitchBlack else PixiSecondarySilver
                    )
                }

                // Enable / Mute
                Box(
                    modifier = Modifier
                        .height(24.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (layer.enabled) PixiPureWhite else PixiObsidianElevated)
                        .border(1.dp, PixiBorderHairline, RoundedCornerShape(2.dp))
                        .testTag("stack_enable_${layer.instanceId}")
                        .clickable(onClick = onToggleEnabled)
                        .padding(horizontal = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (layer.enabled) "ON" else "OFF",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (layer.enabled) PixiPitchBlack else PixiSecondarySilver
                    )
                }

                // Remove Layer (×)
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(PixiObsidianElevated)
                        .border(1.dp, PixiBorderHairline, RoundedCornerShape(2.dp))
                        .testTag("stack_remove_${layer.instanceId}")
                        .clickable(onClick = onRemove),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Remove preset layer",
                        tint = PixiRecordingRed,
                        modifier = Modifier.size(12.dp)
                    )
                }

                Icon(
                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = "Inspect layer modules",
                    tint = PixiSecondarySilver,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // Always-Visible Quick Opacity + Blend Mode Strip
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PixiObsidian)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MachinedTickSlider(
                label = "MASTER OPACITY",
                value = layer.opacity,
                defaultValue = 1.0f,
                range = 0f..1f,
                valueText = "${(layer.opacity * 100).toInt()}%",
                hapticsEnabled = hapticsEnabled,
                onValueChange = onOpacityChange
            )

            // Horizontal Blend Mode Selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PresetBlendMode.entries.forEach { mode ->
                    val selected = layer.blendMode == mode
                    Box(
                        modifier = Modifier
                            .height(24.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (selected) PixiPureWhite else PixiPitchBlack)
                            .border(
                                1.dp,
                                if (selected) PixiPureWhite else PixiBorderHairline,
                                RoundedCornerShape(2.dp)
                            )
                            .testTag("stack_blend_${layer.instanceId}_${mode.name.lowercase()}")
                            .clickable { onBlendModeSelect(mode) }
                            .padding(horizontal = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) PixiPitchBlack else PixiSecondarySilver
                        )
                    }
                }
            }

            // Expandable Granular Inner-Property Inspector (5 Modules with Checkboxes + Sliders)
            if (isExpanded) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "INNER MODULES & FINE-TUNE OVERRIDES",
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiSecondarySilver
                )

                // 1. TONE & EXPOSURE MODULE
                InnerModuleToggleSection(
                    title = PresetInnerModule.TONE.label.uppercase(),
                    checked = PresetInnerModule.TONE in layer.enabledModules,
                    testTag = "stack_mod_${layer.instanceId}_tone",
                    onToggle = { onToggleModule(PresetInnerModule.TONE, it) }
                ) {
                    val exp = layer.effectiveParam(CCLayerType.TONE_EXPOSURE, CCParamKeys.EXPOSURE, 0f)
                    val con = layer.effectiveParam(CCLayerType.TONE_EXPOSURE, CCParamKeys.CONTRAST, 0f)
                    val hi = layer.effectiveParam(CCLayerType.TONE_EXPOSURE, CCParamKeys.HIGHLIGHTS, 0f)
                    val sh = layer.effectiveParam(CCLayerType.TONE_EXPOSURE, CCParamKeys.SHADOWS, 0f)
                    val fade = layer.effectiveParam(CCLayerType.TONE_EXPOSURE, CCParamKeys.FADE, 0f)
                    MachinedTickSlider(
                        label = "EXPOSURE",
                        value = exp,
                        defaultValue = 0f,
                        range = -2f..2f,
                        valueText = String.format("%+.2f EV", exp),
                        hapticsEnabled = hapticsEnabled,
                        onValueChange = { onParamOverride(CCParamKeys.EXPOSURE, it) }
                    )
                    MachinedTickSlider(
                        label = "CONTRAST",
                        value = con,
                        defaultValue = 0f,
                        range = -1f..1f,
                        valueText = String.format("%+.0f", con * 100f),
                        hapticsEnabled = hapticsEnabled,
                        onValueChange = { onParamOverride(CCParamKeys.CONTRAST, it) }
                    )
                    MachinedTickSlider(
                        label = "HIGHLIGHTS",
                        value = hi,
                        defaultValue = 0f,
                        range = -1f..1f,
                        valueText = String.format("%+.0f", hi * 100f),
                        hapticsEnabled = hapticsEnabled,
                        onValueChange = { onParamOverride(CCParamKeys.HIGHLIGHTS, it) }
                    )
                    MachinedTickSlider(
                        label = "SHADOWS",
                        value = sh,
                        defaultValue = 0f,
                        range = -1f..1f,
                        valueText = String.format("%+.0f", sh * 100f),
                        hapticsEnabled = hapticsEnabled,
                        onValueChange = { onParamOverride(CCParamKeys.SHADOWS, it) }
                    )
                    MachinedTickSlider(
                        label = "BLACK LIFT / FADE",
                        value = fade,
                        defaultValue = 0f,
                        range = 0f..1f,
                        valueText = "${(fade * 100f).toInt()}%",
                        hapticsEnabled = hapticsEnabled,
                        onValueChange = { onParamOverride(CCParamKeys.FADE, it) }
                    )
                }

                // 2. RGB TONE CURVE MODULE
                InnerModuleToggleSection(
                    title = PresetInnerModule.CURVE.label.uppercase(),
                    checked = PresetInnerModule.CURVE in layer.enabledModules,
                    testTag = "stack_mod_${layer.instanceId}_curve",
                    onToggle = { onToggleModule(PresetInnerModule.CURVE, it) }
                ) {
                    val curveStrength = layer.paramOverrides["curveStrength"] ?: 1.0f
                    MachinedTickSlider(
                        label = "CURVE STRENGTH",
                        value = curveStrength,
                        defaultValue = 1.0f,
                        range = 0f..1f,
                        valueText = "${(curveStrength * 100f).toInt()}%",
                        hapticsEnabled = hapticsEnabled,
                        onValueChange = { onParamOverride("curveStrength", it) }
                    )
                }

                // 3. COLOR & SPLIT TONING MODULE
                InnerModuleToggleSection(
                    title = PresetInnerModule.COLOR.label.uppercase(),
                    checked = PresetInnerModule.COLOR in layer.enabledModules,
                    testTag = "stack_mod_${layer.instanceId}_color",
                    onToggle = { onToggleModule(PresetInnerModule.COLOR, it) }
                ) {
                    val temp = layer.effectiveParam(CCLayerType.COLOR_SPLIT_TONE, CCParamKeys.TEMPERATURE, 0f)
                    val tint = layer.effectiveParam(CCLayerType.COLOR_SPLIT_TONE, CCParamKeys.TINT, 0f)
                    val vib = layer.effectiveParam(CCLayerType.COLOR_SPLIT_TONE, CCParamKeys.VIBRANCE, 0f)
                    val sat = layer.effectiveParam(CCLayerType.COLOR_SPLIT_TONE, CCParamKeys.SATURATION, 0f)
                    val shSat = layer.effectiveParam(CCLayerType.COLOR_SPLIT_TONE, CCParamKeys.SHADOW_SAT, 0f)
                    val hiSat = layer.effectiveParam(CCLayerType.COLOR_SPLIT_TONE, CCParamKeys.HIGHLIGHT_SAT, 0f)
                    MachinedTickSlider(
                        label = "TEMPERATURE",
                        value = temp,
                        defaultValue = 0f,
                        range = -1f..1f,
                        valueText = String.format("%+.0f", temp * 100f),
                        hapticsEnabled = hapticsEnabled,
                        onValueChange = { onParamOverride(CCParamKeys.TEMPERATURE, it) }
                    )
                    MachinedTickSlider(
                        label = "TINT",
                        value = tint,
                        defaultValue = 0f,
                        range = -1f..1f,
                        valueText = String.format("%+.0f", tint * 100f),
                        hapticsEnabled = hapticsEnabled,
                        onValueChange = { onParamOverride(CCParamKeys.TINT, it) }
                    )
                    MachinedTickSlider(
                        label = "VIBRANCE",
                        value = vib,
                        defaultValue = 0f,
                        range = -1f..1f,
                        valueText = String.format("%+.0f", vib * 100f),
                        hapticsEnabled = hapticsEnabled,
                        onValueChange = { onParamOverride(CCParamKeys.VIBRANCE, it) }
                    )
                    MachinedTickSlider(
                        label = "SATURATION",
                        value = sat,
                        defaultValue = 0f,
                        range = -1f..1f,
                        valueText = String.format("%+.0f", sat * 100f),
                        hapticsEnabled = hapticsEnabled,
                        onValueChange = { onParamOverride(CCParamKeys.SATURATION, it) }
                    )
                    MachinedTickSlider(
                        label = "SHADOW SPLIT SAT",
                        value = shSat,
                        defaultValue = 0f,
                        range = 0f..1f,
                        valueText = "${(shSat * 100f).toInt()}%",
                        hapticsEnabled = hapticsEnabled,
                        onValueChange = { onParamOverride(CCParamKeys.SHADOW_SAT, it) }
                    )
                    MachinedTickSlider(
                        label = "HIGHLIGHT SPLIT SAT",
                        value = hiSat,
                        defaultValue = 0f,
                        range = 0f..1f,
                        valueText = "${(hiSat * 100f).toInt()}%",
                        hapticsEnabled = hapticsEnabled,
                        onValueChange = { onParamOverride(CCParamKeys.HIGHLIGHT_SAT, it) }
                    )
                }

                // 4. CINEMA OPTICS MODULE
                InnerModuleToggleSection(
                    title = PresetInnerModule.OPTICS.label.uppercase(),
                    checked = PresetInnerModule.OPTICS in layer.enabledModules,
                    testTag = "stack_mod_${layer.instanceId}_optics",
                    onToggle = { onToggleModule(PresetInnerModule.OPTICS, it) }
                ) {
                    val hal = layer.effectiveParam(CCLayerType.CINEMA_OPTICS, CCParamKeys.HALATION_INTENSITY, 0f)
                    val vig = layer.effectiveParam(CCLayerType.CINEMA_OPTICS, CCParamKeys.VIGNETTE_RADIUS, 0.85f)
                    val grain = layer.effectiveParam(CCLayerType.CINEMA_OPTICS, CCParamKeys.FILM_GRAIN, 0f)
                    MachinedTickSlider(
                        label = "HALATION GLOW",
                        value = hal,
                        defaultValue = 0f,
                        range = 0f..1f,
                        valueText = "${(hal * 100f).toInt()}%",
                        hapticsEnabled = hapticsEnabled,
                        onValueChange = { onParamOverride(CCParamKeys.HALATION_INTENSITY, it) }
                    )
                    MachinedTickSlider(
                        label = "VIGNETTE RADIUS",
                        value = vig,
                        defaultValue = 0.85f,
                        range = 0.25f..1.0f,
                        valueText = "${(vig * 100f).toInt()}%",
                        hapticsEnabled = hapticsEnabled,
                        onValueChange = { onParamOverride(CCParamKeys.VIGNETTE_RADIUS, it) }
                    )
                    MachinedTickSlider(
                        label = "35MM FILM GRAIN",
                        value = grain,
                        defaultValue = 0f,
                        range = 0f..1f,
                        valueText = "${(grain * 100f).toInt()}%",
                        hapticsEnabled = hapticsEnabled,
                        onValueChange = { onParamOverride(CCParamKeys.FILM_GRAIN, it) }
                    )
                }

                // 5. 3D LUT LOOKUP MODULE
                val hasLut = layer.sourcePreset.activeLutId != null
                InnerModuleToggleSection(
                    title = if (hasLut) {
                        "3D LUT (${layer.sourcePreset.activeLutName ?: layer.sourcePreset.activeLutId})"
                    } else {
                        "3D LUT LOOKUP (NONE)"
                    },
                    checked = hasLut && (PresetInnerModule.LUT in layer.enabledModules),
                    enabled = hasLut,
                    testTag = "stack_mod_${layer.instanceId}_lut",
                    onToggle = { onToggleModule(PresetInnerModule.LUT, it) }
                ) {
                    if (hasLut) {
                        val lutInt = layer.effectiveLutIntensity()
                        MachinedTickSlider(
                            label = "3D LUT INTENSITY",
                            value = lutInt,
                            defaultValue = 0.85f,
                            range = 0f..1f,
                            valueText = "${(lutInt * 100f).toInt()}%",
                            hapticsEnabled = hapticsEnabled,
                            onValueChange = onLutIntensityChange
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InnerModuleToggleSection(
    title: String,
    checked: Boolean,
    enabled: Boolean = true,
    testTag: String,
    onToggle: (Boolean) -> Unit,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(2.dp))
            .background(PixiPitchBlack)
            .border(
                1.dp,
                if (checked && enabled) PixiBorderStrong else PixiBorderHairline,
                RoundedCornerShape(2.dp)
            )
            .padding(horizontal = 7.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
                .clickable(enabled = enabled) { onToggle(!checked) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (checked && enabled) PixiPureWhite else PixiObsidianElevated)
                    .border(
                        1.dp,
                        if (checked && enabled) PixiPureWhite else PixiBorderHairline,
                        RoundedCornerShape(2.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (checked && enabled) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = PixiPitchBlack,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = if (checked && enabled) PixiPureWhite else PixiMutedDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (checked && enabled) {
            content()
        }
    }
}

@Composable
private fun StackMiniIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    contentDesc: String,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(24.dp)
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
            modifier = Modifier.size(12.dp)
        )
    }
}

/**
 * Modal Dialog to Bake the active Multi-Preset Stack into a single portable `.pixi.json` preset
 * with auto-generated recipe metadata (`MIXED: PORTRA 400 + CINESTILL 800T [SCREEN]`).
 */
@Composable
fun BakePresetStackDialog(
    state: CameraState,
    onDismiss: () -> Unit,
    onConfirmBake: (name: String, category: PresetCategory, lockWb: Boolean, lockEv: Boolean) -> Unit
) {
    val recipeSummary = remember(state.presetStack) {
        PresetStackCompositor.buildRecipeSummary(state.presetStack)
    }
    var presetName by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(PresetCategory.CUSTOM) }
    var lockWhiteBalance by remember { mutableStateOf(false) }
    var lockExposureEv by remember { mutableStateOf(false) }
    val previewSwatch = remember(state.ccLayers) {
        FactoryPresets.derivePreviewSwatch(state.ccLayers)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PixiObsidian,
        titleContentColor = PixiPureWhite,
        textContentColor = PixiSecondarySilver,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.MergeType,
                    contentDescription = null,
                    tint = PixiPureWhite,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("BAKE STACK AS SINGLE PRESET", style = MaterialTheme.typography.titleSmall)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                // Calibrated Preview Gradient
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(20.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(previewSwatch.first),
                                    Color(previewSwatch.second),
                                    Color(previewSwatch.third)
                                )
                            )
                        )
                        .border(1.dp, PixiBorderHairline, RoundedCornerShape(2.dp))
                )

                // Auto-Generated Recipe Badge
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(2.dp))
                        .background(PixiPitchBlack)
                        .border(1.dp, PixiBorderStrong, RoundedCornerShape(2.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = recipeSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiPureWhite
                    )
                }

                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it.take(36) },
                    singleLine = true,
                    label = { Text("UNIFIED PRESET NAME", style = MaterialTheme.typography.labelSmall) },
                    placeholder = {
                        Text(
                            "e.g. Neon Portra 800 Mix",
                            style = MaterialTheme.typography.bodySmall,
                            color = PixiMutedDim
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = PixiPureWhite,
                        unfocusedTextColor = PixiPureWhite,
                        focusedBorderColor = PixiPureWhite,
                        unfocusedBorderColor = PixiBorderHairline,
                        focusedLabelColor = PixiPureWhite,
                        unfocusedLabelColor = PixiSecondarySilver,
                        cursorColor = PixiPureWhite
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bake_preset_name_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    PresetCategory.userAssignable.forEach { cat ->
                        val isSelected = selectedCategory == cat
                        Box(
                            modifier = Modifier
                                .height(26.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (isSelected) PixiPureWhite else PixiObsidianElevated)
                                .border(
                                    1.dp,
                                    if (isSelected) PixiPureWhite else PixiBorderHairline,
                                    RoundedCornerShape(3.dp)
                                )
                                .clickable { selectedCategory = cat }
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cat.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) PixiPitchBlack else PixiSecondarySilver
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BakeLockChip(
                        label = "WB ${state.optics.whiteBalanceKelvin}K",
                        locked = lockWhiteBalance,
                        onClick = { lockWhiteBalance = !lockWhiteBalance },
                        modifier = Modifier.weight(1f)
                    )
                    BakeLockChip(
                        label = String.format("EV %+.1f", state.optics.exposureEv),
                        locked = lockExposureEv,
                        onClick = { lockExposureEv = !lockExposureEv },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Box(
                modifier = Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(PixiPureWhite)
                    .testTag("confirm_bake_preset_button")
                    .clickable {
                        onConfirmBake(presetName, selectedCategory, lockWhiteBalance, lockExposureEv)
                    }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "BAKE TO MY PRESETS",
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiPitchBlack
                )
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
private fun BakeLockChip(
    label: String,
    locked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(28.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(if (locked) PixiPureWhite else PixiPitchBlack)
            .border(
                1.dp,
                if (locked) PixiPureWhite else PixiBorderHairline,
                RoundedCornerShape(3.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (locked) "LOCK $label" else "FREE $label",
            style = MaterialTheme.typography.labelSmall,
            color = if (locked) PixiPitchBlack else PixiSecondarySilver,
            maxLines = 1
        )
    }
}
