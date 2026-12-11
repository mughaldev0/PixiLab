package com.example.pixizero.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.pixizero.state.CameraCommandBus
import com.example.pixizero.state.CameraState
import com.example.pixizero.state.DockTab
import com.example.pixizero.state.LutItem
import com.example.pixizero.state.PixiPreset
import com.example.pixizero.state.PresetCategory
import com.example.pixizero.ui.panels.CapturePanel
import com.example.pixizero.ui.panels.CcStackPanel
import com.example.pixizero.ui.panels.LutVaultPanel
import com.example.pixizero.ui.panels.OpticsPanel
import com.example.pixizero.ui.panels.PresetsPanel
import com.example.ui.theme.PixiBorderHairline
import com.example.ui.theme.PixiObsidian
import com.example.ui.theme.PixiObsidianElevated
import com.example.ui.theme.PixiPitchBlack
import com.example.ui.theme.PixiPureWhite
import com.example.ui.theme.PixiSecondarySilver

/**
 * Zone 4: Collapsible Fixed-Height Modular Dock (Zero Layout Shift across all 5 tabs).
 * Houses 5 dedicated workspace panels (`OPTICS` | `CC STACK` | `PRESETS` | `LUT VAULT` | `CAPTURE`)
 * inside a locked-height anodized charcoal (`#121214`) enclosure, plus a machined collapse/reopen
 * toggle that folds the panel down to its tab strip so the live viewfinder expands full-bleed.
 */
@Composable
fun ModularDock(
    state: CameraState,
    commandBus: CameraCommandBus,
    onSaveCustomPreset: (name: String, category: PresetCategory, lockWb: Boolean, lockEv: Boolean) -> Unit,
    onBakePresetStack: (name: String, category: PresetCategory, lockWb: Boolean, lockEv: Boolean) -> Unit,
    onOverwritePreset: (PixiPreset) -> Unit,
    onDuplicateAndTweakPreset: (PixiPreset) -> Unit,
    onRenamePreset: (PixiPreset, String) -> Unit,
    onShareSpecificPresetQr: (PixiPreset) -> Unit,
    onSharePresetJsonFile: (PixiPreset) -> Unit,
    onExportPreset: (String) -> Unit,
    onExportPresetExternal: (String) -> Unit,
    onImportPresetExternal: () -> Unit,
    onDeletePreset: (String) -> Unit,
    onShareQr: () -> Unit,
    onScanQr: () -> Unit,
    onCatalogUrlChange: (String) -> Unit,
    onRefreshCatalog: () -> Unit,
    onImportLocalCube: () -> Unit,
    onDownloadLut: (LutItem) -> Unit,
    onDeleteLut: (LutItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val dockHeightModifier = if (state.isDockExpanded) {
        Modifier.height(276.dp) // Strict fixed height when open — zero layout shift when switching tabs!
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(dockHeightModifier)
            .background(PixiObsidian)
            .border(1.dp, PixiBorderHairline)
    ) {
        // 5 Dedicated Tabs + Machined Collapse/Reopen Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PixiPitchBlack)
                .padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DockTab.entries.forEach { tab ->
                val isSelected = state.activeDockTab == tab
                val isHighlighted = isSelected && state.isDockExpanded
                val labelText = if (tab == DockTab.PRESETS && state.presetStack.size >= 2) {
                    "PRESETS (${state.presetStack.size})"
                } else {
                    tab.label
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (isHighlighted) PixiPureWhite else PixiObsidianElevated)
                        .border(
                            1.dp,
                            when {
                                isHighlighted -> PixiPureWhite
                                isSelected -> PixiSecondarySilver
                                else -> PixiBorderHairline
                            },
                            RoundedCornerShape(3.dp)
                        )
                        .testTag("dock_tab_${tab.name.lowercase()}")
                        .clickable { commandBus.selectDockTab(tab) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = labelText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isHighlighted) PixiPitchBlack else PixiSecondarySilver,
                        maxLines = 1
                    )
                }
            }

            // Explicit Close / Reopen Panel Chevron Button
            Box(
                modifier = Modifier
                    .width(34.dp)
                    .height(32.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (state.isDockExpanded) PixiObsidianElevated else PixiPureWhite)
                    .border(
                        1.dp,
                        if (state.isDockExpanded) PixiBorderHairline else PixiPureWhite,
                        RoundedCornerShape(3.dp)
                    )
                    .testTag("dock_collapse_toggle")
                    .clickable { commandBus.toggleDockExpanded() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (state.isDockExpanded) {
                        Icons.Default.KeyboardArrowDown
                    } else {
                        Icons.Default.KeyboardArrowUp
                    },
                    contentDescription = stringResource(
                        if (state.isDockExpanded) {
                            R.string.cd_collapse_dock_panel
                        } else {
                            R.string.cd_expand_dock_panel
                        }
                    ),
                    tint = if (state.isDockExpanded) PixiPureWhite else PixiPitchBlack,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Collapsible Fixed-Height Panel Body
        if (state.isDockExpanded) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when (state.activeDockTab) {
                    DockTab.OPTICS -> OpticsPanel(
                        state = state,
                        commandBus = commandBus,
                        modifier = Modifier.fillMaxSize()
                    )
                    DockTab.CC_STACK -> CcStackPanel(
                        state = state,
                        commandBus = commandBus,
                        onExportPreset = onExportPreset,
                        onExportPresetExternal = onExportPresetExternal,
                        onImportPresetExternal = onImportPresetExternal,
                        onDeletePreset = onDeletePreset,
                        onShareQr = onShareQr,
                        onScanQr = onScanQr,
                        modifier = Modifier.fillMaxSize()
                    )
                    DockTab.PRESETS -> PresetsPanel(
                        state = state,
                        commandBus = commandBus,
                        onSaveCustomPreset = onSaveCustomPreset,
                        onBakePresetStack = onBakePresetStack,
                        onOverwritePreset = onOverwritePreset,
                        onDuplicateAndTweak = onDuplicateAndTweakPreset,
                        onRenamePreset = onRenamePreset,
                        onSharePresetQr = onShareSpecificPresetQr,
                        onSharePresetJsonFile = onSharePresetJsonFile,
                        onImportPresetPack = onImportPresetExternal,
                        onDeletePreset = onDeletePreset,
                        modifier = Modifier.fillMaxSize()
                    )
                    DockTab.LUT_VAULT -> LutVaultPanel(
                        state = state,
                        commandBus = commandBus,
                        onCatalogUrlChange = onCatalogUrlChange,
                        onRefreshCatalog = onRefreshCatalog,
                        onImportLocalCube = onImportLocalCube,
                        onDownloadLut = onDownloadLut,
                        onDeleteLut = onDeleteLut,
                        modifier = Modifier.fillMaxSize()
                    )
                    DockTab.CAPTURE -> CapturePanel(
                        state = state,
                        commandBus = commandBus,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}
