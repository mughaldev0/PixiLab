package com.example.pixizero.ui.panels

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.pixizero.gl.ToneCurveBaker
import com.example.pixizero.state.CCLayer
import com.example.pixizero.state.CCParamKeys
import com.example.pixizero.state.ToneCurveChannel
import com.example.ui.theme.PixiBorderHairline
import com.example.ui.theme.PixiHistogramBlue
import com.example.ui.theme.PixiHistogramGreen
import com.example.ui.theme.PixiHistogramRed
import com.example.ui.theme.PixiObsidian
import com.example.ui.theme.PixiObsidianElevated
import com.example.ui.theme.PixiPitchBlack
import com.example.ui.theme.PixiPureWhite
import com.example.ui.theme.PixiSecondarySilver
import kotlin.math.abs

/**
 * Interactive 5-point monotonic RGB Tone Curve Editor for Master / R / G / B channels.
 * Dragging any of the 5 points bakes a 256x1 `GL_TEXTURE_2D` LUT in real time on the GL thread.
 * Double-tapping the curve canvas resets the active channel to linear identity.
 */
@Composable
fun ToneCurveEditor(
    layer: CCLayer,
    onPointChange: (key: String, value: Float) -> Unit,
    onResetChannel: (ToneCurveChannel) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeChannel by remember { mutableStateOf(ToneCurveChannel.MASTER) }
    var activePointIndex by remember { mutableIntStateOf(-1) }

    val channelColor = when (activeChannel) {
        ToneCurveChannel.MASTER -> PixiPureWhite
        ToneCurveChannel.RED -> PixiHistogramRed
        ToneCurveChannel.GREEN -> PixiHistogramGreen
        ToneCurveChannel.BLUE -> PixiHistogramBlue
    }

    val keys = CCParamKeys.curveKeysFor(activeChannel)
    val pointsY = ToneCurveBaker.extractChannelY(layer, activeChannel)
    val sampledLut = ToneCurveBaker.sampleMonotonicSpline(pointsY)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Channel selector + Reset hint
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ToneCurveChannel.entries.forEach { ch ->
                    val isSelected = ch == activeChannel
                    Box(
                        modifier = Modifier
                            .height(24.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (isSelected) PixiPureWhite else PixiObsidianElevated)
                            .border(1.dp, PixiBorderHairline, RoundedCornerShape(2.dp))
                            .testTag("curve_channel_${ch.name.lowercase()}")
                            .clickable { activeChannel = ch }
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = ch.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) PixiPitchBlack else PixiPureWhite
                        )
                    }
                }
            }

            Text(
                text = "2x TAP RESET",
                style = MaterialTheme.typography.labelSmall,
                color = PixiSecondarySilver,
                modifier = Modifier
                    .clickable { onResetChannel(activeChannel) }
                    .padding(horizontal = 4.dp)
            )
        }

        // 5-Point Spline Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(PixiPitchBlack)
                .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
                .testTag("tone_curve_canvas")
                .pointerInput(activeChannel) {
                    detectTapGestures(
                        onDoubleTap = { onResetChannel(activeChannel) }
                    )
                }
                .pointerInput(activeChannel) {
                    detectDragGestures(
                        onDragStart = { startOffset ->
                            val normX = (startOffset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            var bestIdx = 0
                            var bestDist = Float.MAX_VALUE
                            for (i in 0 until 5) {
                                val dist = abs(normX - i * 0.25f)
                                if (dist < bestDist) {
                                    bestDist = dist
                                    bestIdx = i
                                }
                            }
                            activePointIndex = bestIdx
                            val normY = (1f - startOffset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            onPointChange(keys[bestIdx], normY)
                        },
                        onDragEnd = { activePointIndex = -1 },
                        onDragCancel = { activePointIndex = -1 },
                        onDrag = { change, _ ->
                            change.consume()
                            val idx = activePointIndex
                            if (idx in 0..4) {
                                val normY = (1f - change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                onPointChange(keys[idx], normY)
                            }
                        }
                    )
                }
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
            ) {
                val w = size.width
                val h = size.height

                // 4x4 precision reference grid
                for (i in 1..3) {
                    val f = i * 0.25f
                    drawLine(PixiBorderHairline, Offset(w * f, 0f), Offset(w * f, h), 1.dp.toPx())
                    drawLine(PixiBorderHairline, Offset(0f, h * f), Offset(w, h * f), 1.dp.toPx())
                }

                // Linear identity diagonal reference
                drawLine(
                    color = PixiSecondarySilver.copy(alpha = 0.25f),
                    start = Offset(0f, h),
                    end = Offset(w, 0f),
                    strokeWidth = 1.dp.toPx()
                )

                // Baked 256-sample monotonic curve path
                val path = Path().apply {
                    for (i in 0 until 256) {
                        val px = (i / 255f) * w
                        val py = (1f - sampledLut[i]) * h
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                }
                drawPath(path = path, color = channelColor, style = Stroke(width = 1.8.dp.toPx()))

                // 5 Draggable Control Nodes
                for (i in 0 until 5) {
                    val cx = (i * 0.25f) * w
                    val cy = (1f - pointsY[i]) * h
                    val isDragging = activePointIndex == i
                    drawCircle(
                        color = PixiObsidian,
                        radius = if (isDragging) 6.dp.toPx() else 4.5.dp.toPx(),
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = channelColor,
                        radius = if (isDragging) 6.dp.toPx() else 4.5.dp.toPx(),
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
            }
        }
    }
}
