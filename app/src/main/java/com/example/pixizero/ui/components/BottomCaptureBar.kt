package com.example.pixizero.ui.components

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.pixizero.state.CameraMode
import com.example.pixizero.state.CameraState
import com.example.pixizero.state.LensOption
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
 * Zone 5 — Bottom Shutter Deck.
 * Strictly respects `navigationBarsPadding()` so Android gesture/3-button bars never clip controls.
 * - Normal Mode: Mode + Lens selector strip above Square Thumbnail | Machined Shutter | Undo + Hold-RAW.
 * - Clean Viewfinder Mode: Smoothly fades out secondary rows/buttons so only the live viewfinder
 *   and centered machined Shutter button remain visible.
 */
@Composable
fun BottomCaptureBar(
    state: CameraState,
    onShutterClick: () -> Unit,
    onOpenMediaViewer: () -> Unit,
    onSelectLens: (LensOption) -> Unit,
    onSelectFocalSnap: (Float) -> Unit,
    onToggleMode: (CameraMode) -> Unit,
    onUndoCC: () -> Unit,
    onCompareHoldChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val cleanMode = state.cleanViewfinderMode
    val bgColor by animateColorAsState(
        targetValue = if (cleanMode) Color.Transparent else PixiPitchBlack,
        animationSpec = tween(220),
        label = "shutter_deck_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (cleanMode) Color.Transparent else PixiBorderHairline,
        animationSpec = tween(220),
        label = "shutter_deck_border"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(bgColor)
            .border(1.dp, borderColor)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Mode Switch + Focal Length Selector Row (fades out in Clean Viewfinder Mode)
        AnimatedVisibility(
            visible = !cleanMode,
            enter = fadeIn(tween(220)) + expandVertically(tween(220)),
            exit = fadeOut(tween(220)) + shrinkVertically(tween(220))
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(PixiObsidianElevated)
                            .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
                    ) {
                        ModeChip(
                            label = "PHOTO",
                            selected = state.cameraMode == CameraMode.PHOTO,
                            testTag = "mode_photo_button",
                            onClick = { onToggleMode(CameraMode.PHOTO) }
                        )
                        ModeChip(
                            label = "VIDEO",
                            selected = state.cameraMode == CameraMode.VIDEO,
                            testTag = "mode_video_button",
                            onClick = { onToggleMode(CameraMode.VIDEO) }
                        )
                    }

                    val focalStops = listOf(
                        0.6f to "0.6x",
                        1.0f to "1x",
                        2.0f to "2x",
                        3.0f to "3x",
                        5.0f to "5x"
                    )
                    val isFront = state.activeLens.isFront
                    val closestStop = if (!isFront) {
                        focalStops.minByOrNull { kotlin.math.abs(it.first - state.optics.zoomRatio) }?.first
                    } else null

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        focalStops.forEach { (zoomVal, label) ->
                            val isSelected = !isFront && closestStop == zoomVal
                            val displayText = if (isSelected && kotlin.math.abs(state.optics.zoomRatio - zoomVal) > 0.14f) {
                                String.format("%.1fx", state.optics.zoomRatio)
                            } else {
                                label
                            }
                            Box(
                                modifier = Modifier
                                    .height(26.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (isSelected) PixiPureWhite else PixiObsidianElevated)
                                    .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
                                    .testTag("focal_snap_${label.replace(".", "_")}")
                                    .clickable(enabled = !state.isRecording || !isFront) {
                                        onSelectFocalSnap(zoomVal)
                                    }
                                    .padding(horizontal = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = displayText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) PixiPitchBlack else PixiPureWhite
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .height(26.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (isFront) PixiPureWhite else PixiObsidianElevated)
                                .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
                                .testTag("lens_front")
                                .clickable(enabled = !state.isRecording) {
                                    onSelectLens(if (isFront) LensOption.WIDE else LensOption.FRONT)
                                }
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "FRONT",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isFront) PixiPitchBlack else PixiPureWhite
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        // Main Shutter Deck: Square Thumbnail | Machined Shutter | Undo + Hold-RAW
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            // Left: Square-Framed Last Captured Media Thumbnail
            androidx.compose.animation.AnimatedVisibility(
                visible = !cleanMode,
                enter = fadeIn(tween(220)),
                exit = fadeOut(tween(220)),
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                val mediaCd = stringResource(R.string.cd_last_media)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(PixiObsidian)
                        .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
                        .testTag("last_media_thumbnail")
                        .semantics(mergeDescendants = true) { contentDescription = mediaCd }
                        .clickable(enabled = state.lastCapturedMedia != null) { onOpenMediaViewer() },
                    contentAlignment = Alignment.Center
                ) {
                    val media = state.lastCapturedMedia
                    if (media != null && !media.isVideo) {
                        AsyncImage(
                            model = Uri.parse(media.uriString),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (media != null && media.isVideo) {
                        Icon(
                            imageVector = Icons.Default.Videocam,
                            contentDescription = null,
                            tint = PixiPureWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = null,
                            tint = PixiSecondarySilver,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Center: Machined Monochrome Shutter / Record Button + Live Timer
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (state.isRecording) {
                    val mins = state.recordingSeconds / 60
                    val secs = state.recordingSeconds % 60
                    Text(
                        text = String.format("REC %02d:%02d", mins, secs),
                        style = MaterialTheme.typography.labelMedium,
                        color = PixiRecordingRed,
                        modifier = Modifier
                            .padding(bottom = 3.dp)
                            .testTag("recording_timer_text")
                    )
                } else if (state.timerCountdownRemaining != null) {
                    Text(
                        text = "TIMER ${state.timerCountdownRemaining}S • CANCEL",
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiPureWhite,
                        modifier = Modifier
                            .padding(bottom = 3.dp)
                            .testTag("shutter_timer_status_text")
                    )
                }

                MachinedShutterButton(
                    isVideoMode = state.cameraMode == CameraMode.VIDEO,
                    isRecording = state.isRecording,
                    isCapturing = state.isCapturingPhoto,
                    countdownSeconds = state.timerCountdownRemaining,
                    onClick = onShutterClick
                )
            }

            // Right: 14-Step UNDO + Hold-to-Compare RAW Button
            androidx.compose.animation.AnimatedVisibility(
                visible = !cleanMode,
                enter = fadeIn(tween(220)),
                exit = fadeOut(tween(220)),
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val undoCd = stringResource(R.string.cd_undo_cc)
                    Box(
                        modifier = Modifier
                            .size(width = 36.dp, height = 48.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (state.canUndoCC) PixiObsidianElevated else PixiObsidian)
                            .border(
                                1.dp,
                                if (state.canUndoCC) PixiBorderStrong else PixiBorderHairline,
                                RoundedCornerShape(3.dp)
                            )
                            .testTag("shutter_deck_undo_button")
                            .semantics(mergeDescendants = true) { contentDescription = undoCd }
                            .clickable(enabled = state.canUndoCC, onClick = onUndoCC),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = null,
                            tint = if (state.canUndoCC) PixiPureWhite else PixiMutedDim,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    val compareCd = stringResource(R.string.cd_compare_hold)
                    Box(
                        modifier = Modifier
                            .width(48.dp)
                            .height(48.dp)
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
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (state.compareOriginal) "ORIG" else "RAW",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.compareOriginal) PixiPitchBlack else PixiPureWhite
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(26.dp)
            .background(if (selected) PixiPureWhite else PixiObsidianElevated)
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) PixiPitchBlack else PixiSecondarySilver
        )
    }
}

@Composable
private fun MachinedShutterButton(
    isVideoMode: Boolean,
    isRecording: Boolean,
    isCapturing: Boolean,
    countdownSeconds: Int?,
    onClick: () -> Unit
) {
    val cd = stringResource(
        when {
            countdownSeconds != null -> R.string.cd_cancel_timer
            isVideoMode -> R.string.cd_shutter_record
            else -> R.string.cd_shutter_photo
        }
    )
    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(CircleShape)
            .border(
                width = 2.dp,
                color = if (isRecording) PixiRecordingRed else PixiPureWhite,
                shape = CircleShape
            )
            .padding(5.dp)
            .testTag("shutter_capture_button")
            .semantics(mergeDescendants = true) { contentDescription = cd }
            .clickable(enabled = !isCapturing || countdownSeconds != null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        when {
            countdownSeconds != null -> {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(PixiObsidianElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = countdownSeconds.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        color = PixiPureWhite
                    )
                }
            }
            isRecording -> {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(PixiRecordingRed)
                )
            }
            isVideoMode -> {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(PixiRecordingRed)
                )
            }
            else -> {
                Box(
                    modifier = Modifier
                        .size(if (isCapturing) 42.dp else 48.dp)
                        .clip(CircleShape)
                        .background(if (isCapturing) PixiSecondarySilver else PixiPureWhite)
                )
            }
        }
    }
}
