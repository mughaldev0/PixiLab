package com.example.pixizero.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.pixizero.state.CameraState
import com.example.ui.theme.PixiBorderHairline
import com.example.ui.theme.PixiBorderStrong
import com.example.ui.theme.PixiMutedDim
import com.example.ui.theme.PixiObsidian
import com.example.ui.theme.PixiObsidianElevated
import com.example.ui.theme.PixiPitchBlack
import com.example.ui.theme.PixiPureWhite
import com.example.ui.theme.PixiSecondarySilver

/**
 * Zone 3: Quick Memory Bar (`C1` / `C2` / `C3` + `SPLIT` + `RAW` Before/After).
 * Thin machined strip positioned directly above the fixed-height modular dock.
 * - Tap `C1`/`C2`/`C3` to recall saved Optics + CC Stack + LUT.
 * - Long-press `C1`/`C2`/`C3` to save current setup into that memory slot.
 * - Tap `SPLIT` to toggle the draggable vertical RAW | GRADED wipe.
 * - Hold `RAW` to bypass all CC uniforms immediately.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QuickMemoryBar(
    state: CameraState,
    onLoadSlot: (Int) -> Unit,
    onSaveSlot: (Int) -> Unit,
    onOpenPresets: () -> Unit,
    onUndoCC: () -> Unit,
    onToggleCleanView: () -> Unit,
    onToggleSplitWipe: () -> Unit,
    onCompareHoldChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .background(PixiObsidian)
            .border(1.dp, PixiBorderHairline)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left: C1 / C2 / C3 Quick Memory Buttons
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(1, 2, 3).forEach { slot ->
                val isOccupied = state.memorySlots.containsKey(slot)
                val isActive = state.activeMemorySlot == slot
                Row(
                    modifier = Modifier
                        .height(28.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (isActive) PixiPureWhite else PixiObsidianElevated)
                        .border(
                            1.dp,
                            if (isActive) PixiPureWhite else if (isOccupied) PixiBorderStrong else PixiBorderHairline,
                            RoundedCornerShape(3.dp)
                        )
                        .testTag("memory_slot_c$slot")
                        .combinedClickable(
                            onClick = { onLoadSlot(slot) },
                            onLongClick = { onSaveSlot(slot) }
                        )
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "C$slot",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isActive) PixiPitchBlack else if (isOccupied) PixiPureWhite else PixiSecondarySilver
                    )
                    if (isOccupied) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(if (isActive) PixiPitchBlack else PixiPureWhite)
                        )
                    }
                }
            }
        }

        // Center: Active Preset Quick-Jump Pill
        val activePresetName = when (state.activePresetId) {
            null -> null
            CameraState.NONE_PRESET_ID -> "RAW ORIGINAL"
            else -> state.savedPresets
                .firstOrNull { it.id == state.activePresetId }
                ?.name
                ?.replace(Regex("^\\d{2}\\.\\s*"), "")
                ?.uppercase()
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 6.dp)
                .height(26.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(if (activePresetName != null) PixiObsidianElevated else PixiPitchBlack)
                .border(
                    1.dp,
                    if (activePresetName != null) PixiBorderStrong else PixiBorderHairline,
                    RoundedCornerShape(3.dp)
                )
                .testTag("quick_bar_active_preset_pill")
                .clickable(onClick = onOpenPresets)
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = activePresetName ?: "PRESETS (${state.savedPresets.size})",
                style = MaterialTheme.typography.labelSmall,
                color = if (activePresetName != null) PixiPureWhite else PixiSecondarySilver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Right: UNDO + CLEAN VIEW + SPLIT Wipe Toggle + Hold-to-Compare RAW Button
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val undoCd = stringResource(R.string.cd_undo_cc)
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (state.canUndoCC) PixiObsidianElevated else PixiPitchBlack)
                    .border(
                        1.dp,
                        if (state.canUndoCC) PixiBorderStrong else PixiBorderHairline,
                        RoundedCornerShape(3.dp)
                    )
                    .testTag("quick_bar_undo_button")
                    .semantics(mergeDescendants = true) { contentDescription = undoCd }
                    .clickable(enabled = state.canUndoCC, onClick = onUndoCC),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = null,
                    tint = if (state.canUndoCC) PixiPureWhite else PixiMutedDim,
                    modifier = Modifier.size(14.dp)
                )
            }

            val cleanCd = stringResource(R.string.cd_clean_view_toggle)
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (state.cleanViewfinderMode) PixiPureWhite else PixiObsidianElevated)
                    .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
                    .testTag("quick_bar_clean_view_button")
                    .semantics(mergeDescendants = true) { contentDescription = cleanCd }
                    .clickable(onClick = onToggleCleanView),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.VisibilityOff,
                    contentDescription = null,
                    tint = if (state.cleanViewfinderMode) PixiPitchBlack else PixiPureWhite,
                    modifier = Modifier.size(14.dp)
                )
            }

            Box(
                modifier = Modifier
                    .height(28.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (state.splitWipeEnabled) PixiPureWhite else PixiObsidianElevated)
                    .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
                    .testTag("split_wipe_toggle_button")
                    .clickable(onClick = onToggleSplitWipe)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "SPLIT",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.splitWipeEnabled) PixiPitchBlack else PixiPureWhite
                )
            }

            val compareCd = stringResource(R.string.cd_compare_hold)
            Box(
                modifier = Modifier
                    .height(28.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (state.compareOriginal) PixiPureWhite else PixiObsidianElevated)
                    .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
                    .testTag("hold_compare_button")
                    .semantics(mergeDescendants = true) { contentDescription = compareCd }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                onCompareHoldChanged(true)
                                tryAwaitRelease()
                                onCompareHoldChanged(false)
                            }
                        )
                    }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (state.compareOriginal) "BEFORE" else "RAW",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.compareOriginal) PixiPitchBlack else PixiPureWhite
                )
            }
        }
    }
}
