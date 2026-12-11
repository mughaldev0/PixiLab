package com.example.pixizero.ui.panels

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.SaveAs
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.pixizero.data.FactoryPresets
import com.example.pixizero.state.CCLayerType
import com.example.pixizero.state.CCParamKeys
import com.example.pixizero.state.CameraCommandBus
import com.example.pixizero.state.CameraState
import com.example.pixizero.state.PixiPreset
import com.example.pixizero.state.PresetCategory
import com.example.pixizero.state.PresetFilterCategory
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
 * Dedicated `PRESETS` Dock Workspace + Quick-Swipe Live Swatch Strip (Phase 3).
 * Fits inside the locked-height (`242.dp`) collapsible ModularDock with zero layout jump.
 * Provides category filters (`ALL`, `MY PRESETS`, `CINEMA`, `FILM STOCK`, `NOIR / B&W`, `NIGHT / NEON`),
 * 12 offline factory pro film/cinema recipes, custom user preset studio modal, batch `.pixi.json` pack import,
 * one-tap `C1`/`C2`/`C3` binding, and per-preset management actions.
 */
@Composable
fun PresetsPanel(
    state: CameraState,
    commandBus: CameraCommandBus,
    onSaveCustomPreset: (name: String, category: PresetCategory, lockWb: Boolean, lockEv: Boolean) -> Unit,
    onOverwritePreset: (PixiPreset) -> Unit,
    onDuplicateAndTweak: (PixiPreset) -> Unit,
    onRenamePreset: (PixiPreset, String) -> Unit,
    onSharePresetQr: (PixiPreset) -> Unit,
    onSharePresetJsonFile: (PixiPreset) -> Unit,
    onImportPresetPack: () -> Unit,
    onDeletePreset: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showSaveStudioDialog by remember { mutableStateOf(false) }
    var actionTargetPreset by remember { mutableStateOf<PixiPreset?>(null) }
    var renameTargetPreset by remember { mutableStateOf<PixiPreset?>(null) }

    val filteredPresets = remember(state.savedPresets, state.selectedPresetFilter) {
        state.savedPresets.filter { state.selectedPresetFilter.matches(it) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        // Top Row: Scrollable Category Filter Pills + SAVE LOOK & IMPORT PACK buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PresetFilterCategory.entries.forEach { filter ->
                    val isSelected = state.selectedPresetFilter == filter
                    val count = if (filter == PresetFilterCategory.MY_PRESETS) {
                        state.savedPresets.count { !it.isFactory }
                    } else null
                    val label = if (count != null) "${filter.label} ($count)" else filter.label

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
                            .testTag("preset_filter_${filter.name.lowercase()}")
                            .clickable { commandBus.selectPresetFilter(filter) }
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) PixiPitchBlack else PixiSecondarySilver,
                            maxLines = 1
                        )
                    }
                }
            }

            // Batch Import `.pixi.json` / Pack button
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(PixiObsidianElevated)
                    .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
                    .testTag("preset_studio_import_button")
                    .clickable(onClick = onImportPresetPack),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.FileDownload,
                    contentDescription = stringResource(R.string.cd_import_preset_pack),
                    tint = PixiPureWhite,
                    modifier = Modifier.size(14.dp)
                )
            }

            // "+ SAVE" Custom Preset Studio CTA
            Row(
                modifier = Modifier
                    .height(26.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(PixiPureWhite)
                    .testTag("preset_studio_save_button")
                    .clickable { showSaveStudioDialog = true }
                    .padding(horizontal = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    tint = PixiPitchBlack,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = "SAVE",
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiPitchBlack,
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Quick-Swipe Horizontal Preset Card Strip
        if (filteredPresets.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(3.dp))
                    .background(PixiPitchBlack)
                    .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (state.selectedPresetFilter == PresetFilterCategory.MY_PRESETS) {
                            "NO CUSTOM PRESETS YET"
                        } else {
                            "NO PRESETS IN THIS CATEGORY"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = PixiPureWhite
                    )
                    Text(
                        text = "Dial your CC Stack + Curves, then tap + SAVE or import a .pixi.json pack.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PixiSecondarySilver
                    )
                }
            }
        } else {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("preset_quick_swipe_strip"),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                contentPadding = PaddingValues(end = 4.dp)
            ) {
                items(filteredPresets, key = { it.id }) { preset ->
                    val isActive = state.activePresetId == preset.id
                    PresetCard(
                        preset = preset,
                        isActive = isActive,
                        onApply = { commandBus.applyFullPreset(preset) },
                        onOpenMenu = { actionTargetPreset = preset },
                        onAssignSlot = { slot -> commandBus.assignPresetToMemorySlot(preset, slot) }
                    )
                }
            }
        }
    }

    if (showSaveStudioDialog) {
        SavePresetStudioDialog(
            state = state,
            onDismiss = { showSaveStudioDialog = false },
            onSave = { name, category, lockWb, lockEv ->
                onSaveCustomPreset(name, category, lockWb, lockEv)
                showSaveStudioDialog = false
            }
        )
    }

    val activeMenuTarget = actionTargetPreset
    if (activeMenuTarget != null) {
        PresetActionsDialog(
            preset = activeMenuTarget,
            onDismiss = { actionTargetPreset = null },
            onAssignSlot = { slot ->
                commandBus.assignPresetToMemorySlot(activeMenuTarget, slot)
                actionTargetPreset = null
            },
            onOverwrite = {
                onOverwritePreset(activeMenuTarget)
                actionTargetPreset = null
            },
            onDuplicateAndTweak = {
                onDuplicateAndTweak(activeMenuTarget)
                actionTargetPreset = null
            },
            onRename = {
                actionTargetPreset = null
                renameTargetPreset = activeMenuTarget
            },
            onShareQr = {
                val p = activeMenuTarget
                actionTargetPreset = null
                onSharePresetQr(p)
            },
            onExportJsonFile = {
                val p = activeMenuTarget
                actionTargetPreset = null
                onSharePresetJsonFile(p)
            },
            onDelete = {
                onDeletePreset(activeMenuTarget.id)
                actionTargetPreset = null
            }
        )
    }

    val activeRenameTarget = renameTargetPreset
    if (activeRenameTarget != null) {
        RenamePresetDialog(
            initialName = activeRenameTarget.name,
            onDismiss = { renameTargetPreset = null },
            onConfirm = { newName ->
                onRenamePreset(activeRenameTarget, newName)
                renameTargetPreset = null
            }
        )
    }
}

/**
 * Monochrome-framed Preset Card with live-tinted 3-stop tonal swatch + miniature tone-curve plot,
 * category pill, active layer badges (`CURVE`, `SPLIT`, `HALATION`, `GRAIN`, `LUT`),
 * one-tap `C1`/`C2`/`C3` binding, and `•••` / long-press management menu.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PresetCard(
    preset: PixiPreset,
    isActive: Boolean,
    onApply: () -> Unit,
    onOpenMenu: () -> Unit,
    onAssignSlot: (Int) -> Unit
) {
    val badges = remember(preset.id, preset.layers, preset.activeLutId) {
        FactoryPresets.computeLayerBadges(preset.layers, preset.activeLutId).take(4)
    }
    val cleanTitle = remember(preset.name) {
        preset.name.uppercase()
    }

    Column(
        modifier = Modifier
            .width(156.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(3.dp))
            .background(PixiPitchBlack)
            .border(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) PixiPureWhite else PixiBorderHairline,
                shape = RoundedCornerShape(3.dp)
            )
            .testTag("preset_card_${preset.id}")
            .combinedClickable(
                onClick = onApply,
                onLongClick = onOpenMenu
            )
            .padding(6.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Live-Tinted Preview Swatch + Mini 5-Point Tone Curve Overlay
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(RoundedCornerShape(2.dp))
                .border(1.dp, PixiBorderHairline, RoundedCornerShape(2.dp))
        ) {
            LiveTintedPresetSwatch(
                preset = preset,
                modifier = Modifier.fillMaxSize()
            )

            // Top-left Category Tag on Swatch
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(PixiPitchBlack.copy(alpha = 0.78f))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = if (preset.isFactory) preset.category.label else "USER • ${preset.category.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiPureWhite,
                    maxLines = 1
                )
            }

            // Top-right Active Dot + Optics Lock Indicator
            if (isActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(PixiPureWhite)
                        .border(1.dp, PixiPitchBlack, CircleShape)
                )
            }
        }

        // Preset Name + Optional WB/EV Lock Metadata
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = cleanTitle,
                style = MaterialTheme.typography.labelMedium,
                color = if (isActive) PixiPureWhite else PixiPureWhite.copy(alpha = 0.90f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Active Layer Badges (CURVE / SPLIT / HALATION / GRAIN / LUT)
            Spacer(modifier = Modifier.height(3.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                badges.take(3).forEach { badge ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(2.dp))
                            .background(PixiObsidianElevated)
                            .border(0.5.dp, PixiBorderHairline, RoundedCornerShape(2.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = PixiSecondarySilver,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Bottom Row: One-Tap C1 / C2 / C3 Bind Buttons + `•••` Studio Menu
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                listOf(1, 2, 3).forEach { slot ->
                    Box(
                        modifier = Modifier
                            .height(22.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(PixiObsidianElevated)
                            .border(1.dp, PixiBorderHairline, RoundedCornerShape(2.dp))
                            .testTag("preset_bind_c${slot}_${preset.id}")
                            .clickable { onAssignSlot(slot) }
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "C$slot",
                            style = MaterialTheme.typography.labelSmall,
                            color = PixiSecondarySilver
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(PixiObsidianElevated)
                    .border(1.dp, PixiBorderStrong, RoundedCornerShape(2.dp))
                    .testTag("preset_menu_${preset.id}")
                    .clickable(onClick = onOpenMenu),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.MoreHoriz,
                    contentDescription = stringResource(R.string.cd_preset_actions_menu),
                    tint = PixiPureWhite,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

/**
 * Renders a calibrated 3-stop tonal gradient swatch (Shadows -> Midtones -> Highlights)
 * overlaid with the preset's miniature 5-point Master Tone Curve plotted in pure hairline white.
 */
@Composable
private fun LiveTintedPresetSwatch(
    preset: PixiPreset,
    modifier: Modifier = Modifier
) {
    val shadowColor = remember(preset.previewShadowHex) { Color(preset.previewShadowHex) }
    val midtoneColor = remember(preset.previewMidtoneHex) { Color(preset.previewMidtoneHex) }
    val highlightColor = remember(preset.previewHighlightHex) { Color(preset.previewHighlightHex) }

    val curvePoints = remember(preset.layers) {
        val curveLayer = preset.layers.firstOrNull { it.type == CCLayerType.RGB_TONE_CURVE }
        listOf(
            curveLayer?.param(CCParamKeys.CURVE_M0, 0.00f) ?: 0.00f,
            curveLayer?.param(CCParamKeys.CURVE_M1, 0.25f) ?: 0.25f,
            curveLayer?.param(CCParamKeys.CURVE_M2, 0.50f) ?: 0.50f,
            curveLayer?.param(CCParamKeys.CURVE_M3, 0.75f) ?: 0.75f,
            curveLayer?.param(CCParamKeys.CURVE_M4, 1.00f) ?: 1.00f
        )
    }

    Canvas(
        modifier = modifier.background(
            Brush.horizontalGradient(
                colors = listOf(shadowColor, midtoneColor, highlightColor)
            )
        )
    ) {
        val w = size.width
        val h = size.height

        // Subtle calibrated tonal stop dividers
        drawLine(
            color = Color.Black.copy(alpha = 0.22f),
            start = Offset(w * 0.333f, 0f),
            end = Offset(w * 0.333f, h),
            strokeWidth = 0.75.dp.toPx()
        )
        drawLine(
            color = Color.Black.copy(alpha = 0.22f),
            start = Offset(w * 0.666f, 0f),
            end = Offset(w * 0.666f, h),
            strokeWidth = 0.75.dp.toPx()
        )

        // Miniature 5-point Master Tone Curve trace in bottom-right corner
        val plotW = w * 0.34f
        val plotH = h * 0.62f
        val left = w - plotW - 4.dp.toPx()
        val top = h - plotH - 3.dp.toPx()

        val path = Path()
        curvePoints.forEachIndexed { idx, yNorm ->
            val px = left + (idx / 4f) * plotW
            val py = top + (1f - yNorm.coerceIn(0f, 1f)) * plotH
            if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        drawPath(
            path = path,
            color = Color.White.copy(alpha = 0.85f),
            style = Stroke(width = 1.25.dp.toPx())
        )
    }
}

/**
 * Custom User Preset Studio Modal ("Save Current Look as Preset").
 * Captures the current 5-layer CC stack, 5-point RGB Tone Curve, active 3D LUT intensity,
 * user-selected category tag (`CUSTOM`, `CINEMA`, `PORTRAIT`, `STREET`, `NIGHT`),
 * and optional hardware White Balance / Exposure EV locks.
 */
@Composable
fun SavePresetStudioDialog(
    state: CameraState,
    onDismiss: () -> Unit,
    onSave: (name: String, category: PresetCategory, lockWb: Boolean, lockEv: Boolean) -> Unit
) {
    var presetName by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(PresetCategory.CUSTOM) }
    var lockWhiteBalance by remember { mutableStateOf(false) }
    var lockExposureEv by remember { mutableStateOf(false) }

    val previewSwatch = remember(state.ccLayers) {
        FactoryPresets.derivePreviewSwatch(state.ccLayers)
    }
    val activeBadges = remember(state.ccLayers, state.activeLutId) {
        FactoryPresets.computeLayerBadges(state.ccLayers, state.activeLutId)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PixiObsidian,
        titleContentColor = PixiPureWhite,
        textContentColor = PixiSecondarySilver,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.SaveAs,
                    contentDescription = null,
                    tint = PixiPureWhite,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("SAVE LOOK AS PRESET", style = MaterialTheme.typography.titleSmall)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Live 3-Stop Tonal Preview Bar + Active Layer Badges
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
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
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = activeBadges.joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiPureWhite,
                        modifier = Modifier
                            .clip(RoundedCornerShape(2.dp))
                            .background(PixiPitchBlack.copy(alpha = 0.72f))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }

                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it.take(36) },
                    singleLine = true,
                    label = { Text("PRESET NAME", style = MaterialTheme.typography.labelSmall) },
                    placeholder = {
                        Text(
                            "e.g. Rainy Seoul 800T",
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
                        .testTag("studio_preset_name_input")
                )

                // Category Tag Selector Pills
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = "CATEGORY TAG",
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiSecondarySilver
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
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (isSelected) PixiPureWhite else PixiObsidianElevated)
                                    .border(
                                        1.dp,
                                        if (isSelected) PixiPureWhite else PixiBorderHairline,
                                        RoundedCornerShape(3.dp)
                                    )
                                    .testTag("studio_category_${cat.name.lowercase()}")
                                    .clickable { selectedCategory = cat }
                                    .padding(horizontal = 9.dp),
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
                }

                // Optional Optics Lock Toggles (White Balance + Exposure EV)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = "OPTIONAL OPTICS LOCKS",
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiSecondarySilver
                    )
                    MachinedLockToggleRow(
                        label = "LOCK WHITE BALANCE (${state.optics.whiteBalanceKelvin}K)",
                        checked = lockWhiteBalance,
                        testTag = "studio_lock_wb_toggle",
                        onToggle = { lockWhiteBalance = !lockWhiteBalance }
                    )
                    MachinedLockToggleRow(
                        label = "LOCK EXPOSURE (${String.format("%+.1f EV", state.optics.exposureEv)})",
                        checked = lockExposureEv,
                        testTag = "studio_lock_ev_toggle",
                        onToggle = { lockExposureEv = !lockExposureEv }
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
                    .testTag("studio_confirm_save_button")
                    .clickable {
                        onSave(presetName, selectedCategory, lockWhiteBalance, lockExposureEv)
                    }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "SAVE TO MY PRESETS",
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
private fun MachinedLockToggleRow(
    label: String,
    checked: Boolean,
    testTag: String,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(PixiPitchBlack)
            .border(
                1.dp,
                if (checked) PixiPureWhite else PixiBorderHairline,
                RoundedCornerShape(3.dp)
            )
            .testTag(testTag)
            .clickable(onClick = onToggle)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (checked) PixiPureWhite else PixiSecondarySilver
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(2.dp))
                .background(if (checked) PixiPureWhite else PixiObsidianElevated)
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                text = if (checked) "LOCKED" else "FREE",
                style = MaterialTheme.typography.labelSmall,
                color = if (checked) PixiPitchBlack else PixiMutedDim
            )
        }
    }
}

/**
 * Management Actions Modal for any Preset Card (`•••` button or long-press).
 */
@Composable
private fun PresetActionsDialog(
    preset: PixiPreset,
    onDismiss: () -> Unit,
    onAssignSlot: (Int) -> Unit,
    onOverwrite: () -> Unit,
    onDuplicateAndTweak: () -> Unit,
    onRename: () -> Unit,
    onShareQr: () -> Unit,
    onExportJsonFile: () -> Unit,
    onDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PixiObsidian,
        titleContentColor = PixiPureWhite,
        textContentColor = PixiSecondarySilver,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = preset.name.uppercase(),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(if (preset.isFactory) "FACTORY RECIPE" else "USER PRESET")
                        append(" • ")
                        append(preset.category.label)
                        preset.activeLutName?.let { append(" • LUT: $it") }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiSecondarySilver
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (preset.description.isNotBlank()) {
                    Text(
                        text = preset.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = PixiSecondarySilver
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }

                // Quick-Bind to C1 / C2 / C3 Hardware Memory Slots
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "BIND SLOT:",
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiSecondarySilver
                    )
                    listOf(1, 2, 3).forEach { slot ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(30.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(PixiObsidianElevated)
                                .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
                                .testTag("action_bind_c$slot")
                                .clickable { onAssignSlot(slot) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "C$slot",
                                style = MaterialTheme.typography.labelMedium,
                                color = PixiPureWhite
                            )
                        }
                    }
                }

                if (!preset.isFactory) {
                    PresetActionRow(
                        icon = Icons.Default.Tune,
                        label = "OVERWRITE WITH CURRENT CC",
                        testTag = "preset_action_overwrite",
                        onClick = onOverwrite
                    )
                }

                PresetActionRow(
                    icon = Icons.Default.ContentCopy,
                    label = "DUPLICATE & TWEAK IN CC STACK",
                    testTag = "preset_action_duplicate",
                    onClick = onDuplicateAndTweak
                )

                if (!preset.isFactory) {
                    PresetActionRow(
                        icon = Icons.Default.DriveFileRenameOutline,
                        label = "RENAME PRESET",
                        testTag = "preset_action_rename",
                        onClick = onRename
                    )
                }

                PresetActionRow(
                    icon = Icons.Default.QrCode2,
                    label = "SHARE VIA OFFLINE QR CODE",
                    testTag = "preset_action_share_qr",
                    onClick = onShareQr
                )

                PresetActionRow(
                    icon = Icons.Default.Share,
                    label = "EXPORT .PIXI.JSON (SHARE SHEET)",
                    testTag = "preset_action_export_file",
                    onClick = onExportJsonFile
                )

                if (!preset.isFactory) {
                    PresetActionRow(
                        icon = Icons.Default.DeleteOutline,
                        label = "DELETE USER PRESET",
                        testTag = "preset_action_delete",
                        isDestructive = true,
                        onClick = onDelete
                    )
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

@Composable
private fun PresetActionRow(
    icon: ImageVector,
    label: String,
    testTag: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val accent = if (isDestructive) PixiRecordingRed else PixiPureWhite
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(PixiPitchBlack)
            .border(
                1.dp,
                if (isDestructive) PixiRecordingRed.copy(alpha = 0.55f) else PixiBorderHairline,
                RoundedCornerShape(3.dp)
            )
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accent
        )
    }
}

@Composable
private fun RenamePresetDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PixiObsidian,
        titleContentColor = PixiPureWhite,
        title = { Text("RENAME PRESET", style = MaterialTheme.typography.titleSmall) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(36) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = PixiPureWhite,
                    unfocusedTextColor = PixiPureWhite,
                    focusedBorderColor = PixiPureWhite,
                    unfocusedBorderColor = PixiBorderHairline,
                    cursorColor = PixiPureWhite
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rename_preset_input")
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("rename_preset_confirm_button")
            ) {
                Text("RENAME", color = if (name.isNotBlank()) PixiPureWhite else PixiMutedDim)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = PixiSecondarySilver)
            }
        }
    )
}
