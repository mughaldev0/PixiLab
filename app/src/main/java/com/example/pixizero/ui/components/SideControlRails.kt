package com.example.pixizero.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FilterFrames
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.Grid3x3
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.LayersClear
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Texture
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.ViewCompact
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.pixizero.state.CameraState
import com.example.pixizero.state.FlashTorchMode
import com.example.pixizero.state.GridOverlayMode
import com.example.pixizero.state.SelfTimerOption
import com.example.ui.theme.PixiBorderHairline
import com.example.ui.theme.PixiBorderStrong
import com.example.ui.theme.PixiObsidian
import com.example.ui.theme.PixiObsidianElevated
import com.example.ui.theme.PixiPitchBlack
import com.example.ui.theme.PixiPureWhite
import com.example.ui.theme.PixiSecondarySilver

/**
 * Left Quick-Access Rail (`42dp` machined anodized charcoal rail at 80% alpha, `1dp` `#2C2C30` border).
 * Every control includes a crisp micro-label beneath its icon:
 * - Flash / Torch Popover (`OFF` / `AUTO` / `FLASH` / `TORCH`)
 * - Self-Timer Cycle (`OFF` / `3s` / `5s` / `10s`)
 * - AE / AWB Lock (`AE-L`)
 * - Split-Screen Wipe (`SPLIT`)
 * - Quick Memory Slots (`C1`, `C2`, `C3` vertical pills — tap recall, long-press save)
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LeftQuickAccessRail(
    state: CameraState,
    isFlashPopoverOpen: Boolean,
    onToggleFlashPopover: () -> Unit,
    onCycleSelfTimer: () -> Unit,
    onToggleAeAfLock: () -> Unit,
    onToggleSplitWipe: () -> Unit,
    onLoadSlot: (Int) -> Unit,
    onSaveSlot: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .displayCutoutPadding()
            .padding(start = 6.dp)
            .width(42.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(PixiObsidian.copy(alpha = 0.82f))
            .border(1.dp, PixiBorderHairline, RoundedCornerShape(4.dp))
            .padding(vertical = 4.dp, horizontal = 3.dp)
            .testTag("left_quick_access_rail"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // 1. Flash / Torch Popover Trigger
        val flashActive = state.flashTorchMode != FlashTorchMode.OFF || isFlashPopoverOpen
        val flashIcon = when (state.flashTorchMode) {
            FlashTorchMode.OFF -> Icons.Default.FlashOff
            FlashTorchMode.AUTO -> Icons.Default.FlashAuto
            FlashTorchMode.ON -> Icons.Default.FlashOn
            FlashTorchMode.TORCH -> Icons.Default.FlashlightOn
        }
        SideRailButton(
            active = flashActive,
            label = state.flashTorchMode.shortLabel,
            contentDesc = stringResource(R.string.cd_flash_torch_toggle),
            testTag = "left_rail_flash_toggle",
            onClick = onToggleFlashPopover
        ) {
            Icon(
                imageVector = flashIcon,
                contentDescription = null,
                tint = if (flashActive) PixiPitchBlack else PixiPureWhite,
                modifier = Modifier.size(14.dp)
            )
        }

        // 2. Self-Timer Cycle
        val timerActive = state.selfTimer != SelfTimerOption.OFF
        SideRailButton(
            active = timerActive,
            label = state.selfTimer.label,
            contentDesc = stringResource(R.string.cd_self_timer_toggle),
            testTag = "left_rail_timer_toggle",
            onClick = onCycleSelfTimer
        ) {
            Icon(
                imageVector = if (timerActive) Icons.Filled.Timer else Icons.Outlined.Timer,
                contentDescription = null,
                tint = if (timerActive) PixiPitchBlack else PixiPureWhite,
                modifier = Modifier.size(14.dp)
            )
        }

        // 3. AE / AWB Lock
        SideRailButton(
            active = state.aeAfLocked,
            label = "AE-L",
            contentDesc = stringResource(R.string.cd_ae_af_lock),
            testTag = "left_rail_ae_lock_toggle",
            onClick = onToggleAeAfLock
        ) {
            Icon(
                imageVector = if (state.aeAfLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                contentDescription = null,
                tint = if (state.aeAfLocked) PixiPitchBlack else PixiPureWhite,
                modifier = Modifier.size(13.dp)
            )
        }

        // 4. Split-Screen Wipe (RAW | GRADED)
        SideRailButton(
            active = state.splitWipeEnabled,
            label = "SPLIT",
            contentDesc = stringResource(R.string.cd_split_wipe_toggle),
            testTag = "left_rail_split_wipe_toggle",
            onClick = onToggleSplitWipe
        ) {
            Icon(
                imageVector = Icons.Default.Compare,
                contentDescription = null,
                tint = if (state.splitWipeEnabled) PixiPitchBlack else PixiPureWhite,
                modifier = Modifier.size(13.dp)
            )
        }

        HorizontalDivider(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 3.dp, vertical = 1.dp),
            thickness = 1.dp,
            color = PixiBorderHairline
        )

        // 5. Quick Memory Slots (C1, C2, C3 vertical pills)
        listOf(1, 2, 3).forEach { slot ->
            val isOccupied = state.memorySlots.containsKey(slot)
            val isActive = state.activeMemorySlot == slot
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (isActive) PixiPureWhite else PixiObsidianElevated.copy(alpha = 0.86f))
                    .border(
                        1.dp,
                        when {
                            isActive -> PixiPureWhite
                            isOccupied -> PixiBorderStrong
                            else -> PixiBorderHairline
                        },
                        RoundedCornerShape(3.dp)
                    )
                    .testTag("memory_slot_c$slot")
                    .combinedClickable(
                        onClick = { onLoadSlot(slot) },
                        onLongClick = { onSaveSlot(slot) }
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "C$slot",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 10.sp),
                    color = if (isActive) PixiPitchBlack else if (isOccupied) PixiPureWhite else PixiSecondarySilver
                )
                if (isOccupied) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .size(3.5.dp)
                            .clip(CircleShape)
                            .background(if (isActive) PixiPitchBlack else PixiPureWhite)
                    )
                }
            }
        }
    }
}

/**
 * Right Quick-Access Rail (`42dp` machined anodized charcoal rail at 80% alpha, `1dp` `#2C2C30` border).
 * Viewfinder Overlays & Instant Original Clear positioned along the right edge within `displayCutoutPadding()`:
 * - Instant Original Clear Button (`ORIG`)
 * - Grid / Cinema Matte Popover (`GRID` / `3x3` / `PHI` / `2.39` / `XHAIR` / `90%`)
 * - Focus Peaking (`PEAK`)
 * - Exposure Zebras (`ZEBRA`)
 * - False Color IRE (`IRE`)
 * - 2-Axis Horizon Level (`LVL`)
 */
@Composable
fun RightQuickAccessRail(
    state: CameraState,
    isGridPopoverOpen: Boolean,
    onInstantNoneClear: () -> Unit,
    onToggleGridPopover: () -> Unit,
    onToggleFocusPeaking: () -> Unit,
    onToggleExposureZebras: () -> Unit,
    onToggleFalseColor: () -> Unit,
    onToggleHorizonLevel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasActiveLook = state.activePresetId != CameraState.NONE_PRESET_ID ||
        state.activeLutId != null ||
        state.presetStack.isNotEmpty()
    val gridActive = state.gridMode != GridOverlayMode.OFF || isGridPopoverOpen
    val gridMicroLabel = when (state.gridMode) {
        GridOverlayMode.OFF -> "GRID"
        GridOverlayMode.RULE_OF_THIRDS -> "3x3"
        GridOverlayMode.GOLDEN_RATIO -> "PHI"
        GridOverlayMode.ANAMORPHIC_239 -> "2.39"
        GridOverlayMode.CROSSHAIR -> "XHAIR"
        GridOverlayMode.SAFE_AREA_90 -> "90%"
        GridOverlayMode.ASPECT_4_3 -> "4:3"
        GridOverlayMode.ASPECT_1_1 -> "1:1"
    }

    Column(
        modifier = modifier
            .displayCutoutPadding()
            .padding(end = 6.dp)
            .width(42.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(PixiObsidian.copy(alpha = 0.82f))
            .border(1.dp, PixiBorderHairline, RoundedCornerShape(4.dp))
            .padding(vertical = 4.dp, horizontal = 3.dp)
            .testTag("right_quick_access_rail"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // 1. Instant Original Clear Button (one-tap reset with Undo support)
        SideRailButton(
            active = !hasActiveLook,
            label = "ORIG",
            contentDesc = stringResource(R.string.cd_instant_none_clear),
            testTag = "right_rail_instant_none",
            onClick = onInstantNoneClear
        ) {
            Icon(
                imageVector = Icons.Default.LayersClear,
                contentDescription = null,
                tint = if (!hasActiveLook) PixiPitchBlack else PixiPureWhite,
                modifier = Modifier.size(13.dp)
            )
        }

        HorizontalDivider(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 3.dp, vertical = 1.dp),
            thickness = 1.dp,
            color = PixiBorderHairline
        )

        // 2. Grid / Cinema Matte Popover Trigger
        SideRailButton(
            active = gridActive,
            label = gridMicroLabel,
            contentDesc = stringResource(R.string.cd_grid_toggle),
            testTag = "right_rail_grid_cycle",
            onClick = onToggleGridPopover
        ) {
            Icon(
                imageVector = if (state.gridMode != GridOverlayMode.OFF) Icons.Default.GridOn else Icons.Default.GridOff,
                contentDescription = null,
                tint = if (gridActive) PixiPitchBlack else PixiPureWhite,
                modifier = Modifier.size(13.dp)
            )
        }

        // 3. Focus Peaking Toggle
        SideRailButton(
            active = state.showFocusPeaking,
            label = "PEAK",
            contentDesc = stringResource(R.string.cd_focus_peaking_toggle),
            testTag = "right_rail_focus_peaking",
            onClick = onToggleFocusPeaking
        ) {
            Icon(
                imageVector = if (state.showFocusPeaking) Icons.Filled.CenterFocusStrong else Icons.Outlined.CenterFocusStrong,
                contentDescription = null,
                tint = if (state.showFocusPeaking) PixiPitchBlack else PixiPureWhite,
                modifier = Modifier.size(13.dp)
            )
        }

        // 4. Exposure Zebras Toggle
        SideRailButton(
            active = state.showExposureZebras,
            label = "ZEBRA",
            contentDesc = stringResource(R.string.cd_exposure_zebras_toggle),
            testTag = "right_rail_zebras",
            onClick = onToggleExposureZebras
        ) {
            Icon(
                imageVector = Icons.Default.Texture,
                contentDescription = null,
                tint = if (state.showExposureZebras) PixiPitchBlack else PixiPureWhite,
                modifier = Modifier.size(13.dp)
            )
        }

        // 5. False Color IRE Toggle
        SideRailButton(
            active = state.showFalseColor,
            label = "IRE",
            contentDesc = stringResource(R.string.cd_false_color_toggle),
            testTag = "right_rail_false_color",
            onClick = onToggleFalseColor
        ) {
            Icon(
                imageVector = Icons.Default.Gradient,
                contentDescription = null,
                tint = if (state.showFalseColor) PixiPitchBlack else PixiPureWhite,
                modifier = Modifier.size(13.dp)
            )
        }

        // 6. 2-Axis Horizon Level Toggle
        SideRailButton(
            active = state.showHorizonLevel,
            label = "LVL",
            contentDesc = stringResource(R.string.cd_horizon_toggle),
            testTag = "right_rail_horizon_level",
            onClick = onToggleHorizonLevel
        ) {
            Icon(
                imageVector = if (state.showHorizonLevel) Icons.Filled.Explore else Icons.Outlined.Explore,
                contentDescription = null,
                tint = if (state.showHorizonLevel) PixiPitchBlack else PixiPureWhite,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

/**
 * Floating monochrome Flash & LED Torch popover anchored right beside the Left Rail.
 */
@Composable
fun FlashPopoverMenu(
    currentMode: FlashTorchMode,
    onSelect: (FlashTorchMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val options = listOf(
        Triple(FlashTorchMode.OFF, "Off", Icons.Default.FlashOff),
        Triple(FlashTorchMode.AUTO, "Auto Flash", Icons.Default.FlashAuto),
        Triple(FlashTorchMode.ON, "Force Flash", Icons.Default.FlashOn),
        Triple(FlashTorchMode.TORCH, "Continuous Torch (LED)", Icons.Default.FlashlightOn)
    )

    Column(
        modifier = modifier
            .width(196.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(PixiObsidian.copy(alpha = 0.96f))
            .border(1.dp, PixiBorderHairline, RoundedCornerShape(4.dp))
            .padding(6.dp)
            .testTag("flash_popover_menu"),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = "FLASH & TORCH",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = PixiSecondarySilver,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
        HorizontalDivider(thickness = 1.dp, color = PixiBorderHairline)
        options.forEach { (mode, label, icon) ->
            PopoverOptionRow(
                label = label,
                icon = icon,
                selected = currentMode == mode,
                testTag = "flash_option_${mode.name.lowercase()}",
                onClick = { onSelect(mode) }
            )
        }
    }
}

/**
 * Floating monochrome Composition Grid & Cinema Matte popover anchored right beside the Right Rail.
 */
@Composable
fun GridPopoverMenu(
    currentMode: GridOverlayMode,
    onSelect: (GridOverlayMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val options = listOf(
        Triple(GridOverlayMode.OFF, "None", Icons.Default.GridOff),
        Triple(GridOverlayMode.RULE_OF_THIRDS, "Rule of Thirds (3×3)", Icons.Default.Grid3x3),
        Triple(GridOverlayMode.GOLDEN_RATIO, "Golden Ratio", Icons.Default.ViewCompact),
        Triple(GridOverlayMode.ANAMORPHIC_239, "2.39:1 Anamorphic", Icons.Default.FilterFrames),
        Triple(GridOverlayMode.CROSSHAIR, "Crosshair", Icons.Default.MyLocation),
        Triple(GridOverlayMode.SAFE_AREA_90, "90% Safe Area", Icons.Default.CropFree)
    )

    Column(
        modifier = modifier
            .width(204.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(PixiObsidian.copy(alpha = 0.96f))
            .border(1.dp, PixiBorderHairline, RoundedCornerShape(4.dp))
            .padding(6.dp)
            .testTag("grid_popover_menu"),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = "GRID & GUIDES",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = PixiSecondarySilver,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
        HorizontalDivider(thickness = 1.dp, color = PixiBorderHairline)
        options.forEach { (mode, label, icon) ->
            PopoverOptionRow(
                label = label,
                icon = icon,
                selected = currentMode == mode,
                testTag = "grid_option_${mode.name.lowercase()}",
                onClick = { onSelect(mode) }
            )
        }
    }
}

@Composable
private fun PopoverOptionRow(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(if (selected) PixiPureWhite else PixiObsidianElevated.copy(alpha = 0.72f))
            .border(
                1.dp,
                if (selected) PixiPureWhite else PixiBorderHairline,
                RoundedCornerShape(3.dp)
            )
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) PixiPitchBlack else PixiPureWhite,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) PixiPitchBlack else PixiPureWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = PixiPitchBlack,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@Composable
private fun SideRailButton(
    active: Boolean,
    label: String?,
    contentDesc: String,
    testTag: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(if (active) PixiPureWhite else PixiObsidianElevated.copy(alpha = 0.86f))
            .border(
                1.dp,
                if (active) PixiPureWhite else PixiBorderHairline,
                RoundedCornerShape(3.dp)
            )
            .testTag(testTag)
            .semantics(mergeDescendants = true) { contentDescription = contentDesc }
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        icon()
        if (label != null) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp, lineHeight = 8.5.sp),
                color = if (active) PixiPitchBlack else PixiSecondarySilver,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
