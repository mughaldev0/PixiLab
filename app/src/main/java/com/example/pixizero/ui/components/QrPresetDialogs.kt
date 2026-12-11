package com.example.pixizero.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.pixizero.state.PixiPreset
import com.example.ui.theme.PixiBorderHairline
import com.example.ui.theme.PixiBorderStrong
import com.example.ui.theme.PixiObsidian
import com.example.ui.theme.PixiObsidianElevated
import com.example.ui.theme.PixiPitchBlack
import com.example.ui.theme.PixiPureWhite
import com.example.ui.theme.PixiSecondarySilver
import kotlinx.coroutines.delay

/**
 * Monochrome modal displaying a crisp GZIP + Base64 QR code encoding the photographer's
 * active 5-layer CC stack, 5-point RGB Tone Curves, and active LUT metadata.
 */
@Composable
fun SharePresetQrDialog(
    initialName: String,
    activeLutName: String?,
    onGenerateQr: (String) -> Result<Pair<String, Bitmap>>,
    onDismiss: () -> Unit
) {
    var lookName by remember { mutableStateOf(initialName) }
    var qrPayload by remember { mutableStateOf("") }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(lookName) {
        val result = onGenerateQr(lookName)
        result.onSuccess { (payload, bmp) ->
            qrPayload = payload
            qrBitmap = bmp
            errorMsg = null
        }.onFailure { err ->
            errorMsg = err.localizedMessage ?: "Failed to encode QR"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PixiObsidian,
        titleContentColor = PixiPureWhite,
        textContentColor = PixiSecondarySilver,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.QrCode2,
                    contentDescription = null,
                    tint = PixiPureWhite,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("SHARE PIXI GRADE QR", style = MaterialTheme.typography.titleSmall)
            }
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = lookName,
                    onValueChange = { lookName = it.take(32) },
                    singleLine = true,
                    label = { Text("LOOK NAME", style = MaterialTheme.typography.labelSmall) },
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
                        .testTag("qr_share_name_input")
                )

                val bmp = qrBitmap
                if (bmp != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.86f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(3.dp))
                            .background(PixiPureWhite)
                            .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "PIXI ZERO preset QR code",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Text(
                        text = "GZIP+B64 (${qrPayload.length} CHARS) • 5 CC LAYERS + RGB CURVE" +
                            (activeLutName?.let { " • LUT: $it" } ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiSecondarySilver,
                        textAlign = TextAlign.Center
                    )
                } else if (errorMsg != null) {
                    Text(
                        text = errorMsg ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = PixiPureWhite
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("qr_share_close_button")
            ) {
                Text("DONE", color = PixiPureWhite)
            }
        }
    )
}

/**
 * Live camera QR scanning overlay positioned over the hardware viewfinder.
 * Polls lightweight GPU snapshots at ~3.5Hz while open and imports any valid `PIXI0:` QR code offline.
 */
@Composable
fun ScanPresetQrOverlay(
    onScanTick: suspend () -> PixiPreset?,
    onPresetScanned: (PixiPreset) -> Unit,
    onPickQrPhoto: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(Unit) {
        while (true) {
            delay(280L)
            val found = onScanTick()
            if (found != null) {
                onPresetScanned(found)
                break
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PixiPitchBlack.copy(alpha = 0.45f))
            .testTag("qr_scanner_overlay")
    ) {
        // Center architectural viewfinder reticle brackets
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(210.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val len = 28.dp.toPx()
                val stroke = 2.dp.toPx()
                val w = size.width
                val h = size.height
                // Top-left
                drawLine(PixiPureWhite, Offset(0f, 0f), Offset(len, 0f), stroke)
                drawLine(PixiPureWhite, Offset(0f, 0f), Offset(0f, len), stroke)
                // Top-right
                drawLine(PixiPureWhite, Offset(w, 0f), Offset(w - len, 0f), stroke)
                drawLine(PixiPureWhite, Offset(w, 0f), Offset(w, len), stroke)
                // Bottom-left
                drawLine(PixiPureWhite, Offset(0f, h), Offset(len, h), stroke)
                drawLine(PixiPureWhite, Offset(0f, h), Offset(0f, h - len), stroke)
                // Bottom-right
                drawLine(PixiPureWhite, Offset(w, h), Offset(w - len, h), stroke)
                drawLine(PixiPureWhite, Offset(w, h), Offset(w, h - len), stroke)
            }
        }

        // Top Instruction Strip
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 14.dp, start = 14.dp, end = 14.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(PixiObsidian.copy(alpha = 0.94f))
                .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.QrCodeScanner,
                contentDescription = null,
                tint = PixiPureWhite,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "ALIGN PIXI ZERO PRESET QR CODE",
                style = MaterialTheme.typography.labelSmall,
                color = PixiPureWhite
            )
        }

        // Bottom Actions: Import from Photo OR Cancel
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .height(38.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(PixiObsidianElevated)
                    .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
                    .testTag("qr_scan_from_photo_button")
                    .clickable(onClick = onPickQrPhoto)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.PhotoLibrary,
                    contentDescription = null,
                    tint = PixiPureWhite,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "SCAN FROM PHOTO",
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiPureWhite
                )
            }

            Row(
                modifier = Modifier
                    .height(38.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(PixiPureWhite)
                    .testTag("qr_scan_close_button")
                    .clickable(onClick = onClose)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = null,
                    tint = PixiPitchBlack,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "CLOSE",
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiPitchBlack
                )
            }
        }
    }
}
