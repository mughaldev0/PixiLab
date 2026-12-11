package com.example.pixizero.ui.components

import android.net.Uri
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.ui.theme.PixiObsidian
import com.example.ui.theme.PixiObsidianElevated
import com.example.ui.theme.PixiPitchBlack
import com.example.ui.theme.PixiPureWhite
import com.example.ui.theme.PixiRecordingRed
import com.example.ui.theme.PixiSecondarySilver

/**
 * Zone 5: Bottom Shutter Deck.
 * Left: Square-framed last-captured media thumbnail (opens zoomable EXIF viewer).
 * Center: Machined monochrome Shutter / Record button + live monospace timer.
 * Right: Focal length / lens selector (0.6x / 1x / 2x / FRONT) + Reset All CC button.
 */
@Composable
fun BottomCaptureBar(
    state: CameraState,
    onShutterClick: () -> Unit,
    onOpenMediaViewer: () -> Unit,
    onSelectLens: (LensOption) -> Unit,
    onResetCC: () -> Unit,
    onToggleMode: (CameraMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(PixiPitchBlack)
            .border(1.dp, PixiBorderHairline)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Mode Switch + Focal Length Selector Row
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

            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LensOption.entries.forEach { lens ->
                    val isSelected = state.activeLens == lens
                    Box(
                        modifier = Modifier
                            .height(26.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (isSelected) PixiPureWhite else PixiObsidianElevated)
                            .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
                            .testTag("lens_${lens.name.lowercase()}")
                            .clickable(enabled = !state.isRecording) { onSelectLens(lens) }
                            .padding(horizontal = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = lens.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) PixiPitchBlack else PixiPureWhite
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Main Shutter Deck: Square Thumbnail | Machined Shutter | Reset All CC
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Square-Framed Last Captured Media Thumbnail
            val mediaCd = stringResource(R.string.cd_last_media)
            Box(
                modifier = Modifier
                    .size(50.dp)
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
                }

                MachinedShutterButton(
                    isVideoMode = state.cameraMode == CameraMode.VIDEO,
                    isRecording = state.isRecording,
                    isCapturing = state.isCapturingPhoto,
                    onClick = onShutterClick
                )
            }

            // Right: Square Machined Reset All CC Button
            val resetCd = stringResource(R.string.cd_reset_cc)
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(PixiObsidianElevated)
                    .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
                    .testTag("quick_reset_cc_button")
                    .semantics(mergeDescendants = true) { contentDescription = resetCd }
                    .clickable(onClick = onResetCC),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.RestartAlt,
                        contentDescription = null,
                        tint = PixiPureWhite,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "RESET",
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiSecondarySilver
                    )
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
    onClick: () -> Unit
) {
    val cd = stringResource(if (isVideoMode) R.string.cd_shutter_record else R.string.cd_shutter_photo)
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
            .clickable(enabled = !isCapturing, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        when {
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
