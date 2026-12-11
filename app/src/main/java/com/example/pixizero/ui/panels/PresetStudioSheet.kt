package com.example.pixizero.ui.panels

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.SaveAs
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.pixizero.data.FactoryPresets
import com.example.pixizero.data.PresetThumbnailEngine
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
 * Dedicated `PRESETS` Dock Workspace with Strict Split Perception Architecture:
 * - **Browse View (Default):** Clean 2-column visual grid of real sample-photo graded preset cards
 *   starting with `Original` (`Unprocessed`), followed by a pinned Recent & Starred quick-jump strip,
 *   user & 52 curated factory presets, and a bottom action bar with `[ ADJUST PROPERTIES ]` and `[ SAVE AS NEW ]`.
 * - **Dedicated Property Inspector View:** Replaces the browse grid when `[ ADJUST PROPERTIES ]`
 *   is tapped, exposing 5 cleanly separated collapsible parameter sections with zero clutter.
 */
@Composable
fun PresetsPanel(
    state: CameraState,
    commandBus: CameraCommandBus,
    onSaveCustomPreset: (name: String, category: PresetCategory, lockWb: Boolean, lockEv: Boolean) -> Unit,
    onBakePresetStack: (name: String, category: PresetCategory, lockWb: Boolean, lockEv: Boolean) -> Unit,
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
    var showBakeStackDialog by remember { mutableStateOf(false) }
    var actionTargetPreset by remember { mutableStateOf<PixiPreset?>(null) }
    var renameTargetPreset by remember { mutableStateOf<PixiPreset?>(null) }

    val nonePreset = remember { FactoryPresets.noneOriginalPreset() }
    val activePreset = remember(state.activePresetId, state.savedPresets) {
        if (state.activePresetId == CameraState.NONE_PRESET_ID) {
            nonePreset
        } else {
            state.savedPresets.firstOrNull { it.id == state.activePresetId }
        }
    }

    // 3 Clean Views: Active Preset Layer Stack Drawer | Property Inspector | 2-Column Visual Browse Grid
    if (state.showPresetStackDrawer) {
        PresetStackDrawer(
            state = state,
            commandBus = commandBus,
            onBackToBrowse = { commandBus.setPresetStackDrawerOpen(false) },
            onOpenBakeDialog = { showBakeStackDialog = true },
            modifier = modifier
        )
    } else if (state.isPresetInspectorOpen) {
        PresetPropertyInspector(
            state = state,
            commandBus = commandBus,
            activePreset = activePreset,
            onBackToBrowse = { commandBus.setPresetInspectorOpen(false) },
            onOverwriteUserPreset = onOverwritePreset,
            onOpenSaveAsNewDialog = { showSaveStudioDialog = true },
            modifier = modifier
        )
    } else {
        var showSearchBar by remember { mutableStateOf(state.presetSearchQuery.isNotBlank()) }
        val query = state.presetSearchQuery.trim()
        val gridPresets = remember(
            state.savedPresets,
            state.selectedPresetFilter,
            state.favoritePresetIds,
            query
        ) {
            state.savedPresets.filter { preset ->
                if (preset.id == CameraState.NONE_PRESET_ID) return@filter false
                val matchesCat = state.selectedPresetFilter.matches(preset, state.favoritePresetIds)
                val matchesQuery = query.isEmpty() ||
                    preset.name.contains(query, ignoreCase = true) ||
                    preset.description.contains(query, ignoreCase = true) ||
                    (preset.recipeSummary?.contains(query, ignoreCase = true) == true) ||
                    preset.category.label.contains(query, ignoreCase = true)
                matchesCat && matchesQuery
            }
        }

        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            // Top Row: Scrollable Scene Category Filter Pills + Search Toggle + Batch Import Button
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
                        val count = when (filter) {
                            PresetFilterCategory.MY_PRESETS -> state.savedPresets.count { !it.isFactory }
                            PresetFilterCategory.FAVORITES -> state.favoritePresetIds.size
                            else -> null
                        }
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

                // Inline Search Toggle Button
                val searchActive = showSearchBar || state.presetSearchQuery.isNotBlank()
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (searchActive) PixiPureWhite else PixiObsidianElevated)
                        .border(
                            1.dp,
                            if (searchActive) PixiPureWhite else PixiBorderStrong,
                            RoundedCornerShape(3.dp)
                        )
                        .testTag("preset_search_toggle_button")
                        .clickable {
                            if (showSearchBar) {
                                commandBus.setPresetSearchQuery("")
                                showSearchBar = false
                            } else {
                                showSearchBar = true
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (searchActive) Icons.Default.Close else Icons.Default.Search,
                        contentDescription = "Search presets",
                        tint = if (searchActive) PixiPitchBlack else PixiPureWhite,
                        modifier = Modifier.size(14.dp)
                    )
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
            }

            if (showSearchBar) {
                Spacer(modifier = Modifier.height(5.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(PixiPitchBlack)
                        .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = PixiSecondarySilver,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (state.presetSearchQuery.isEmpty()) {
                            Text(
                                text = "Filter presets by name, mood, or film stock...",
                                style = MaterialTheme.typography.bodySmall,
                                color = PixiMutedDim,
                                maxLines = 1
                            )
                        }
                        BasicTextField(
                            value = state.presetSearchQuery,
                            onValueChange = { commandBus.setPresetSearchQuery(it) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodySmall.copy(color = PixiPureWhite),
                            cursorBrush = SolidColor(PixiPureWhite),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("preset_search_input")
                        )
                    }
                    if (state.presetSearchQuery.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clickable { commandBus.setPresetSearchQuery("") },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear search",
                                tint = PixiSecondarySilver,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(5.dp))

            // Pinned Reset Bar: Original (Unprocessed)
            val isNoneActive = state.presetStack.isEmpty() &&
                (state.activePresetId == CameraState.NONE_PRESET_ID || state.activePresetId == null)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (isNoneActive) PixiObsidianElevated else PixiPitchBlack)
                    .border(
                        1.dp,
                        if (isNoneActive) PixiPureWhite else PixiBorderStrong,
                        RoundedCornerShape(3.dp)
                    )
                    .testTag("preset_pinned_none_clear_all")
                    .clickable { commandBus.applyNoneOriginalPreset() }
                    .padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Original",
                        style = MaterialTheme.typography.labelMedium,
                        color = PixiPureWhite,
                        maxLines = 1
                    )
                    Text(
                        text = "Unprocessed",
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiSecondarySilver,
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (isNoneActive) PixiPureWhite else PixiObsidianElevated)
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = if (isNoneActive) "ACTIVE" else "RESET",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isNoneActive) PixiPitchBlack else PixiSecondarySilver
                    )
                }
            }

            // Pinned Compact Horizontal Recent & Starred Quick-Jump Bar
            val quickAccessPresets = remember(
                state.savedPresets,
                state.recentPresetIds,
                state.favoritePresetIds
            ) {
                val byId = state.savedPresets.associateBy { it.id }
                val ordered = LinkedHashMap<String, PixiPreset>()
                state.recentPresetIds.forEach { id ->
                    byId[id]?.let { ordered[id] = it }
                }
                state.savedPresets.filter { it.id in state.favoritePresetIds }.forEach { preset ->
                    ordered.putIfAbsent(preset.id, preset)
                }
                state.savedPresets.filter { !it.isFactory && !it.recipeSummary.isNullOrBlank() }.forEach { preset ->
                    ordered.putIfAbsent(preset.id, preset)
                }
                ordered.values.take(10)
            }
            if (quickAccessPresets.isNotEmpty()) {
                Spacer(modifier = Modifier.height(5.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("preset_recent_starred_bar"),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RECENT",
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiMutedDim,
                        modifier = Modifier.padding(end = 2.dp)
                    )
                    quickAccessPresets.forEach { preset ->
                        val isActive = state.activePresetId == preset.id ||
                            state.presetStack.any { it.presetId == preset.id }
                        val isFav = preset.id in state.favoritePresetIds
                        val isHybrid = !preset.isFactory && !preset.recipeSummary.isNullOrBlank()
                        Row(
                            modifier = Modifier
                                .height(26.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (isActive) PixiPureWhite else PixiObsidianElevated)
                                .border(
                                    1.dp,
                                    if (isActive) PixiPureWhite else PixiBorderHairline,
                                    RoundedCornerShape(3.dp)
                                )
                                .testTag("quick_recent_preset_${preset.id}")
                                .clickable { commandBus.applyFullPreset(preset) }
                                .padding(horizontal = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color(preset.previewMidtoneHex))
                                    .border(0.5.dp, PixiBorderStrong, CircleShape)
                            )
                            if (isFav) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    tint = if (isActive) PixiPitchBlack else PixiPureWhite,
                                    modifier = Modifier.size(10.dp)
                                )
                            } else if (isHybrid) {
                                Icon(
                                    imageVector = Icons.Default.Layers,
                                    contentDescription = null,
                                    tint = if (isActive) PixiPitchBlack else PixiSecondarySilver,
                                    modifier = Modifier.size(10.dp)
                                )
                            }
                            Text(
                                text = preset.name.replace(Regex("^\\d{2}\\.\\s*"), ""),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isActive) PixiPitchBlack else PixiPureWhite,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Active Multi-Preset Layer Stack Bar (when 1+ presets are active)
            if (state.presetStack.isNotEmpty()) {
                Spacer(modifier = Modifier.height(5.dp))
                ActivePresetStackBar(
                    stack = state.presetStack,
                    soloLayerId = state.soloPresetLayerId,
                    onOpenStackDrawer = { commandBus.setPresetStackDrawerOpen(true) },
                    onOpenBakeDialog = { showBakeStackDialog = true }
                )
            }

            Spacer(modifier = Modifier.height(5.dp))

            // 2-Column Real Sample-Photo Visual Preset Grid
            if (gridPresets.isEmpty()) {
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
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = when {
                                query.isNotEmpty() -> "NO PRESETS MATCH \"$query\""
                                state.selectedPresetFilter == PresetFilterCategory.FAVORITES -> "NO FAVORITE PRESETS PINNED"
                                state.selectedPresetFilter == PresetFilterCategory.MY_PRESETS -> "NO CUSTOM PRESETS YET"
                                else -> "NO PRESETS IN THIS CATEGORY"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = PixiPureWhite
                        )
                        Text(
                            text = when (state.selectedPresetFilter) {
                                PresetFilterCategory.FAVORITES -> "Tap the ★ icon on any preset card to pin it here for instant access."
                                else -> "Tap [ ADJUST PROPERTIES ] below to dial a look, then [ SAVE AS NEW ]."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = PixiSecondarySilver
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("preset_visual_grid"),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    contentPadding = PaddingValues(bottom = 4.dp)
                ) {
                    items(gridPresets, key = { it.id }) { preset ->
                        val stackNumbers = state.presetStack
                            .mapIndexedNotNull { idx, layer ->
                                if (layer.presetId == preset.id) idx + 1 else null
                            }
                        val isActive = state.activePresetId == preset.id || stackNumbers.isNotEmpty()
                        val isFavorite = preset.id in state.favoritePresetIds
                        VisualSamplePresetCard(
                            preset = preset,
                            isActive = isActive,
                            stackNumbers = stackNumbers,
                            isFavorite = isFavorite,
                            onApplyReplace = { commandBus.applyFullPreset(preset) },
                            onStackLayer = { commandBus.stackPresetLayer(preset) },
                            onToggleFavorite = { commandBus.toggleFavoritePreset(preset.id) },
                            onOpenMenu = { actionTargetPreset = preset }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Clean Bottom Action Bar: [ ADJUST PROPERTIES ] | [ SAVE AS NEW ]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1.25f)
                        .height(32.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(PixiObsidianElevated)
                        .border(1.dp, PixiPureWhite, RoundedCornerShape(3.dp))
                        .testTag("preset_adjust_properties_button")
                        .clickable { commandBus.setPresetInspectorOpen(true) }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        tint = PixiPureWhite,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "ADJUST PROPERTIES",
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiPureWhite,
                        maxLines = 1
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(PixiPureWhite)
                        .testTag("preset_studio_save_button")
                        .clickable { showSaveStudioDialog = true }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = PixiPitchBlack,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "SAVE AS NEW",
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiPitchBlack,
                        maxLines = 1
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

    if (showBakeStackDialog) {
        BakePresetStackDialog(
            state = state,
            onDismiss = { showBakeStackDialog = false },
            onConfirmBake = { name, category, lockWb, lockEv ->
                onBakePresetStack(name, category, lockWb, lockEv)
                showBakeStackDialog = false
            }
        )
    }

    val activeMenuTarget = actionTargetPreset
    if (activeMenuTarget != null) {
        PresetActionsDialog(
            preset = activeMenuTarget,
            onDismiss = { actionTargetPreset = null },
            onStackLayer = {
                commandBus.stackPresetLayer(activeMenuTarget)
                actionTargetPreset = null
                commandBus.setPresetStackDrawerOpen(true)
            },
            onInspectProperties = {
                commandBus.applyFullPreset(activeMenuTarget)
                actionTargetPreset = null
                commandBus.setPresetInspectorOpen(true)
            },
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
 * Real Sample-Photo Visual Preset Card.
 * Applies the preset's exact color grading onto the bundled HDR sample photograph
 * (`R.drawable.img_preset_sample_1796983104128`) asynchronously on [Dispatchers.Default]
 * with LRU caching so users see true skin tones, foliage, shadows, and halation at a glance.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VisualSamplePresetCard(
    preset: PixiPreset,
    isActive: Boolean,
    stackNumbers: List<Int>,
    isFavorite: Boolean,
    onApplyReplace: () -> Unit,
    onStackLayer: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenMenu: () -> Unit
) {
    val context = LocalContext.current
    var renderedBitmap by remember(preset.id, preset.createdAtEpochMs) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(preset.id, preset.createdAtEpochMs, preset.layers) {
        renderedBitmap = PresetThumbnailEngine.renderThumbnail(context, preset)
    }

    val badges = remember(preset.id, preset.layers, preset.activeLutId, preset.recipeSummary) {
        val base = FactoryPresets.computeLayerBadges(preset.layers, preset.activeLutId)
        if (preset.recipeSummary != null) {
            (listOf("MIXED") + base).take(2)
        } else {
            base.take(2)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(PixiPitchBlack)
            .border(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) PixiPureWhite else PixiBorderHairline,
                shape = RoundedCornerShape(3.dp)
            )
            .testTag("preset_card_${preset.id}")
            .combinedClickable(
                onClick = onApplyReplace,
                onLongClick = onOpenMenu
            )
    ) {
        // Real Sample-Photo Thumbnail Frame (16:10)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.58f)
                .background(PixiObsidian)
        ) {
            val bmp = renderedBitmap
            if (bmp != null && !bmp.isRecycled) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "${preset.name} sample color preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                // Instant calibrated placeholder gradient while background thumbnail finishes (<4ms)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(preset.previewShadowHex),
                                    Color(preset.previewMidtoneHex),
                                    Color(preset.previewHighlightHex)
                                )
                            )
                        )
                )
            }

            // Top-left Category / Stack Layer Badge
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (stackNumbers.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(2.dp))
                            .background(PixiPureWhite)
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = stackNumbers.joinToString("+") { "L$it" },
                            style = MaterialTheme.typography.labelSmall,
                            color = PixiPitchBlack,
                            maxLines = 1
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .background(PixiPitchBlack.copy(alpha = 0.80f))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = when {
                            preset.recipeSummary != null -> "MIXED"
                            preset.isFactory -> preset.category.label
                            else -> "USER"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiPureWhite,
                        maxLines = 1
                    )
                }
            }

            // Top-right Active Dot, Favorite Star & Menu Icon
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isActive && stackNumbers.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(PixiPureWhite)
                            .border(1.dp, PixiPitchBlack, CircleShape)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (isFavorite) PixiPureWhite else PixiPitchBlack.copy(alpha = 0.78f))
                        .border(
                            0.5.dp,
                            if (isFavorite) PixiPureWhite else PixiBorderStrong,
                            RoundedCornerShape(2.dp)
                        )
                        .testTag("preset_favorite_${preset.id}")
                        .clickable(onClick = onToggleFavorite),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Star else Icons.Outlined.StarBorder,
                        contentDescription = stringResource(R.string.cd_favorite_preset),
                        tint = if (isFavorite) PixiPitchBlack else PixiPureWhite,
                        modifier = Modifier.size(12.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(PixiPitchBlack.copy(alpha = 0.78f))
                        .border(0.5.dp, PixiBorderStrong, RoundedCornerShape(2.dp))
                        .testTag("preset_menu_${preset.id}")
                        .clickable(onClick = onOpenMenu),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreHoriz,
                        contentDescription = stringResource(R.string.cd_preset_actions_menu),
                        tint = PixiPureWhite,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }

        // Clean Label Footer + Explicit [+ STACK] Multi-Preset Button
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = preset.name.replace(Regex("^\\d{2}\\.\\s*"), ""),
                style = MaterialTheme.typography.labelMedium,
                color = if (isActive) PixiPureWhite else PixiPureWhite.copy(alpha = 0.90f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    badges.forEach { badge ->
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
                Spacer(modifier = Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .height(20.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(PixiObsidianElevated)
                        .border(1.dp, PixiBorderStrong, RoundedCornerShape(2.dp))
                        .testTag("preset_stack_add_${preset.id}")
                        .clickable(onClick = onStackLayer)
                        .padding(horizontal = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+ STACK",
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiPureWhite,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Custom User Preset Studio Modal ("Save Current Look as Preset").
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

@Composable
private fun PresetActionsDialog(
    preset: PixiPreset,
    onDismiss: () -> Unit,
    onStackLayer: () -> Unit,
    onInspectProperties: () -> Unit,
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
                if (!preset.recipeSummary.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(2.dp))
                            .background(PixiPitchBlack)
                            .border(1.dp, PixiBorderStrong, RoundedCornerShape(2.dp))
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = preset.recipeSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = PixiPureWhite
                        )
                    }
                }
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

                PresetActionRow(
                    icon = Icons.Default.Layers,
                    label = "+ STACK ONTO ACTIVE PRESET LAYERS",
                    testTag = "preset_action_stack_layer",
                    onClick = onStackLayer
                )

                PresetActionRow(
                    icon = Icons.Default.Tune,
                    label = "OPEN PROPERTY INSPECTOR",
                    testTag = "preset_action_inspect",
                    onClick = onInspectProperties
                )

                if (!preset.isFactory) {
                    PresetActionRow(
                        icon = Icons.Default.SaveAs,
                        label = "OVERWRITE WITH CURRENT CC",
                        testTag = "preset_action_overwrite",
                        onClick = onOverwrite
                    )
                }

                PresetActionRow(
                    icon = Icons.Default.ContentCopy,
                    label = "DUPLICATE TO MY PRESETS",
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
