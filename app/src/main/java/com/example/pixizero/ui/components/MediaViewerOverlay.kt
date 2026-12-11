package com.example.pixizero.ui.components

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.R
import com.example.pixizero.state.CapturedMedia
import com.example.ui.theme.PixiBorderHairline
import com.example.ui.theme.PixiObsidian
import com.example.ui.theme.PixiObsidianElevated
import com.example.ui.theme.PixiPitchBlack
import com.example.ui.theme.PixiPureWhite
import com.example.ui.theme.PixiSecondarySilver

/**
 * Full-screen in-app media viewer supporting pinch-to-zoom, double-tap zoom,
 * EXIF metadata inspection, Dual-Save (CC Graded vs Clean Original) switching,
 * and MP4 cinema video playback.
 */
@Composable
fun MediaViewerOverlay(
    media: CapturedMedia,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    var showCleanOriginal by remember(media.uriString) { mutableStateOf(false) }
    var scale by remember(media.uriString) { mutableFloatStateOf(1f) }
    var offset by remember(media.uriString) { mutableStateOf(Offset.Zero) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PixiPitchBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PixiObsidian)
                .border(1.dp, PixiBorderHairline)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (media.isVideo) "CINEMA PLAYBACK" else "CAPTURE INSPECTOR",
                    style = MaterialTheme.typography.titleSmall,
                    color = PixiPureWhite
                )
                Text(
                    text = media.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiSecondarySilver
                )
            }

            val closeCd = stringResource(R.string.cd_close_viewer)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .testTag("close_media_viewer_button")
                    .semantics(mergeDescendants = true) { contentDescription = closeCd }
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = null,
                    tint = PixiPureWhite
                )
            }
        }

        // Main Zoomable Image or Video Area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(0.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (media.isVideo) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            val controller = MediaController(ctx)
                            controller.setAnchorView(this)
                            setMediaController(controller)
                            setVideoURI(Uri.parse(media.uriString))
                            setOnPreparedListener { mp ->
                                mp.isLooping = true
                                start()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val activeUri = if (showCleanOriginal && media.cleanOriginalUriString != null) {
                    media.cleanOriginalUriString
                } else {
                    media.uriString
                }
                AsyncImage(
                    model = Uri.parse(activeUri),
                    contentDescription = media.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (scale * zoom).coerceIn(1f, 5f)
                                scale = nextScale
                                offset = if (nextScale > 1.01f) {
                                    offset + pan
                                } else {
                                    Offset.Zero
                                }
                            }
                        }
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1.1f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        scale = 2.5f
                                    }
                                }
                            )
                        }
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                )
            }
        }

        // EXIF Metadata Plate + Dual-Save Comparison Switcher
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PixiObsidian)
                .border(1.dp, PixiBorderHairline)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (media.exifSummary.isNotBlank()) {
                Text(
                    text = "EXIF // ${media.exifSummary}",
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiSecondarySilver
                )
            }

            if (!media.isVideo && media.cleanOriginalUriString != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ViewerTogglePill(
                        label = "CC GRADED",
                        selected = !showCleanOriginal,
                        onClick = { showCleanOriginal = false }
                    )
                    Spacer(modifier = Modifier.size(10.dp))
                    ViewerTogglePill(
                        label = "CLEAN ORIGINAL",
                        selected = showCleanOriginal,
                        onClick = { showCleanOriginal = true }
                    )
                }
            }
        }
    }
}

@Composable
private fun ViewerTogglePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(if (selected) PixiPureWhite else PixiObsidianElevated)
            .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) PixiPitchBlack else PixiPureWhite
        )
    }
}
