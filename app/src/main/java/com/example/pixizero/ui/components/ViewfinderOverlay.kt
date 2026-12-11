package com.example.pixizero.ui.components

import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.pixizero.state.AnamorphicDesqueeze
import com.example.pixizero.state.CameraState
import com.example.pixizero.state.GridOverlayMode
import com.example.pixizero.state.HistogramData
import com.example.pixizero.state.HorizonState
import com.example.ui.theme.PixiBorderHairline
import com.example.ui.theme.PixiHistogramBlue
import com.example.ui.theme.PixiHistogramGreen
import com.example.ui.theme.PixiHistogramLuma
import com.example.ui.theme.PixiHistogramRed
import com.example.ui.theme.PixiObsidian
import com.example.ui.theme.PixiPitchBlack
import com.example.ui.theme.PixiPureWhite
import com.example.ui.theme.PixiSecondarySilver
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Zone 2: Center Full-Bleed Viewfinder.
 * Hosts the hardware-accelerated OpenGL ES 3.0 CameraX PreviewView with:
 * - Grid & Cinema Matte Guides (`3x3`, `PHI`, `2.39:1` Anamorphic, `4:3`, `1:1`)
 * - 2-Axis Gyroscope/Accelerometer Horizon Level crosshair (snaps crisp white when level)
 * - Draggable Vertical Split-Screen Wipe (`RAW | GRADED`) divider synced directly to the shader
 * - Square Tap-to-Focus reticle & Pinch-to-Zoom
 * - Compact Live RGB Histogram Canvas
 */
@Composable
fun ViewfinderZone(
    state: CameraState,
    histogram: HistogramData,
    horizon: HorizonState,
    onPreviewViewReady: (PreviewView) -> Unit,
    onTapToFocus: (Float, Float) -> Unit,
    onPinchZoom: (Float) -> Unit,
    onSplitWipeDrag: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var focusCounter by remember { mutableStateOf(0) }

    LaunchedEffect(focusCounter) {
        if (focusPoint != null) {
            delay(1300L)
            focusPoint = null
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(PixiPitchBlack)
    ) {
        val viewportWidthPx = with(LocalDensity.current) { maxWidth.toPx().coerceAtLeast(1f) }

        // Stable GPU Viewfinder surface — zero recomposition when sliders drag!
        CameraPreviewHost(
            onPreviewViewReady = onPreviewViewReady,
            onTapToFocus = { offset ->
                focusPoint = offset
                focusCounter++
                onTapToFocus(offset.x, offset.y)
            },
            onPinchZoom = onPinchZoom,
            modifier = Modifier.fillMaxSize()
        )

        // Composition Grid & Cinema Aspect Matte Guides
        if (state.gridMode != GridOverlayMode.OFF) {
            CompositionMatteOverlay(
                mode = state.gridMode,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 2-Axis Hardware Horizon Level Crosshair
        if (state.showHorizonLevel) {
            HorizonLevelOverlay(
                horizon = horizon,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(160.dp)
            )
        }

        // Draggable Vertical Split-Screen Wipe (RAW | GRADED)
        if (state.splitWipeEnabled) {
            SplitScreenWipeOverlay(
                wipePosition = state.splitWipePosition,
                viewportWidthPx = viewportWidthPx,
                onWipeDrag = onSplitWipeDrag,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Square Tap-to-Focus Architectural Reticle
        focusPoint?.let { pt ->
            val halfPx = with(LocalDensity.current) { 26.dp.toPx() }
            SquareFocusReticle(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (pt.x - halfPx).roundToInt(),
                            (pt.y - halfPx).roundToInt()
                        )
                    }
                    .size(52.dp)
            )
        }

        // Top-Left Floating Live RGB Histogram & Active LUT Tag
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (state.showHistogram) {
                LiveRgbHistogramCard(
                    data = histogram,
                    gpuPassMs = state.telemetry.gpuPassMs
                )
            }
            if (state.activeLutName != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .background(PixiObsidian.copy(alpha = 0.88f))
                        .border(1.dp, PixiBorderHairline, RoundedCornerShape(2.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "LUT // ${state.activeLutName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiPureWhite
                    )
                }
            }
            if (state.anamorphicDesqueeze != AnamorphicDesqueeze.NONE) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .background(PixiObsidian.copy(alpha = 0.88f))
                        .border(1.dp, PixiBorderHairline, RoundedCornerShape(2.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "ANAMORPHIC ${state.anamorphicDesqueeze.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiPureWhite
                    )
                }
            }
            if (state.soloLayerId != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .background(PixiPureWhite)
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "SOLO LAYER ACTIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiPitchBlack
                    )
                }
            }
        }

        // Right-Edge Razor-Thin Vertical False Color IRE Reference Legend
        if (state.showFalseColor) {
            FalseColorIreLegend(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp)
            )
        }

        // Top-Right RAW Sensor / Status Banner Readouts
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (state.compareOriginal) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .background(PixiPureWhite)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "RAW SENSOR // BYPASS",
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiPitchBlack
                    )
                }
            }

            if (state.statusBanner != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .background(PixiObsidian.copy(alpha = 0.94f))
                        .border(1.dp, PixiBorderHairline, RoundedCornerShape(2.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = state.statusBanner,
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiPureWhite
                    )
                }
            }
        }
    }
}

@Composable
private fun FalseColorIreLegend(modifier: Modifier = Modifier) {
    val bands = listOf(
        "95+" to Color(0xFFF21A24),
        "90" to Color(0xFFFF7A14),
        "80" to Color(0xFFFADB24),
        "55" to Color(0xFFF585AD), // Skin tone
        "45" to Color(0xFF2ED64D), // 18% Middle gray
        "20" to Color(0xFF0DB8D9),
        "10" to Color(0xFF1447E0),
        "<5" to Color(0xFF6B14C7)  // Crushed blacks
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(2.dp))
            .background(PixiPitchBlack.copy(alpha = 0.88f))
            .border(1.dp, PixiBorderHairline, RoundedCornerShape(2.dp))
            .padding(horizontal = 4.dp, vertical = 5.dp)
            .testTag("false_color_ire_legend"),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = "IRE",
            style = MaterialTheme.typography.labelSmall,
            color = PixiSecondarySilver
        )
        bands.forEach { (label, swatchColor) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiPureWhite
                )
                Box(
                    modifier = Modifier
                        .size(width = 6.dp, height = 12.dp)
                        .background(swatchColor)
                )
            }
        }
    }
}

@Composable
private fun CameraPreviewHost(
    onPreviewViewReady: (PreviewView) -> Unit,
    onTapToFocus: (Offset) -> Unit,
    onPinchZoom: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { ctx ->
            PreviewView(ctx).apply {
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                scaleType = PreviewView.ScaleType.FILL_CENTER
                setBackgroundColor(android.graphics.Color.parseColor("#050505"))
                onPreviewViewReady(this)
            }
        },
        modifier = modifier
            .pointerInput(Unit) {
                detectTransformGestures { _, _, zoom, _ ->
                    if (zoom != 1f) onPinchZoom(zoom)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(onTap = { offset -> onTapToFocus(offset) })
            }
    )
}

@Composable
private fun SplitScreenWipeOverlay(
    wipePosition: Float,
    viewportWidthPx: Float,
    onWipeDrag: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val dividerX = (wipePosition * viewportWidthPx).roundToInt()
    val handleHalfPx = with(LocalDensity.current) { 24.dp.toPx().roundToInt() }

    Box(modifier = modifier) {
        // Left RAW / Right GRADED crisp monochrome corner labels
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .background(PixiPitchBlack.copy(alpha = 0.85f))
                    .border(1.dp, PixiBorderHairline, RoundedCornerShape(2.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text("RAW", style = MaterialTheme.typography.labelSmall, color = PixiSecondarySilver)
            }
            Box(
                modifier = Modifier
                    .background(PixiPitchBlack.copy(alpha = 0.85f))
                    .border(1.dp, PixiBorderHairline, RoundedCornerShape(2.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text("GRADED", style = MaterialTheme.typography.labelSmall, color = PixiPureWhite)
            }
        }

        // Draggable vertical hairline + center grip tab
        Box(
            modifier = Modifier
                .offset { IntOffset(dividerX - handleHalfPx, 0) }
                .width(48.dp)
                .fillMaxHeight()
                .testTag("split_wipe_handle")
                .pointerInput(viewportWidthPx) {
                    detectHorizontalDragGestures { change, dragAmount ->
                        change.consume()
                        val delta = dragAmount / viewportWidthPx
                        onWipeDrag((wipePosition + delta).coerceIn(0.05f, 0.95f))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(1.5.dp)
                    .fillMaxHeight()
                    .background(PixiPureWhite)
            )
            Box(
                modifier = Modifier
                    .size(width = 18.dp, height = 34.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(PixiPitchBlack)
                    .border(1.dp, PixiPureWhite, RoundedCornerShape(2.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("‖", style = MaterialTheme.typography.labelSmall, color = PixiPureWhite)
            }
        }
    }
}

@Composable
private fun CompositionMatteOverlay(
    mode: GridOverlayMode,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val lineColor = Color.White.copy(alpha = 0.25f)
        val strokePx = 1.dp.toPx()

        when (mode) {
            GridOverlayMode.RULE_OF_THIRDS -> {
                val ratios = listOf(1f / 3f, 2f / 3f)
                ratios.forEach { r ->
                    drawLine(lineColor, Offset(size.width * r, 0f), Offset(size.width * r, size.height), strokePx)
                    drawLine(lineColor, Offset(0f, size.height * r), Offset(size.width, size.height * r), strokePx)
                }
            }
            GridOverlayMode.GOLDEN_RATIO -> {
                val ratios = listOf(0.382f, 0.618f)
                ratios.forEach { r ->
                    drawLine(lineColor, Offset(size.width * r, 0f), Offset(size.width * r, size.height), strokePx)
                    drawLine(lineColor, Offset(0f, size.height * r), Offset(size.width, size.height * r), strokePx)
                }
            }
            GridOverlayMode.ANAMORPHIC_239,
            GridOverlayMode.ASPECT_4_3,
            GridOverlayMode.ASPECT_1_1 -> {
                val targetAspect = when (mode) {
                    GridOverlayMode.ANAMORPHIC_239 -> 2.39f
                    GridOverlayMode.ASPECT_4_3 -> 4f / 3f
                    else -> 1f
                }
                val currentAspect = size.width / size.height.coerceAtLeast(1f)
                val matteColor = PixiPitchBlack.copy(alpha = 0.82f)
                if (targetAspect > currentAspect) {
                    val frameH = size.width / targetAspect
                    val barH = ((size.height - frameH) / 2f).coerceAtLeast(0f)
                    drawRect(matteColor, Offset.Zero, Size(size.width, barH))
                    drawRect(matteColor, Offset(0f, size.height - barH), Size(size.width, barH))
                    drawLine(PixiBorderHairline, Offset(0f, barH), Offset(size.width, barH), strokePx)
                    drawLine(PixiBorderHairline, Offset(0f, size.height - barH), Offset(size.width, size.height - barH), strokePx)
                } else {
                    val frameW = size.height * targetAspect
                    val barW = ((size.width - frameW) / 2f).coerceAtLeast(0f)
                    drawRect(matteColor, Offset.Zero, Size(barW, size.height))
                    drawRect(matteColor, Offset(size.width - barW, 0f), Size(barW, size.height))
                    drawLine(PixiBorderHairline, Offset(barW, 0f), Offset(barW, size.height), strokePx)
                    drawLine(PixiBorderHairline, Offset(size.width - barW, 0f), Offset(size.width - barW, size.height), strokePx)
                }
            }
            GridOverlayMode.OFF -> Unit
        }
    }
}

@Composable
private fun HorizonLevelOverlay(
    horizon: HorizonState,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.testTag("horizon_level_crosshair")) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val levelColor = if (horizon.isLevel) PixiPureWhite else PixiSecondarySilver.copy(alpha = 0.65f)
        val stroke = if (horizon.isLevel) 1.5.dp.toPx() else 1.dp.toPx()

        // Fixed reference side ticks
        val innerGap = 24.dp.toPx()
        val outerSpan = 56.dp.toPx()
        drawLine(PixiSecondarySilver.copy(alpha = 0.45f), Offset(cx - outerSpan, cy), Offset(cx - outerSpan + 10.dp.toPx(), cy), 1.dp.toPx())
        drawLine(PixiSecondarySilver.copy(alpha = 0.45f), Offset(cx + outerSpan - 10.dp.toPx(), cy), Offset(cx + outerSpan, cy), 1.dp.toPx())

        // Pitch offset vertically (clamped within crosshair)
        val pitchOffsetY = (horizon.pitchDeg * 1.1f).coerceIn(-36f, 36f)

        rotate(degrees = -horizon.rollDeg, pivot = Offset(cx, cy)) {
            drawLine(levelColor, Offset(cx - outerSpan + 14.dp.toPx(), cy + pitchOffsetY), Offset(cx - innerGap * 0.45f, cy + pitchOffsetY), stroke)
            drawLine(levelColor, Offset(cx + innerGap * 0.45f, cy + pitchOffsetY), Offset(cx + outerSpan - 14.dp.toPx(), cy + pitchOffsetY), stroke)
            drawCircle(levelColor, radius = 2.dp.toPx(), center = Offset(cx, cy + pitchOffsetY))
        }
    }
}

@Composable
private fun SquareFocusReticle(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = 1.5.dp.toPx()
        val w = size.width
        val h = size.height
        val tick = 7.dp.toPx()

        drawRect(
            color = PixiPureWhite,
            topLeft = Offset.Zero,
            size = Size(w, h),
            style = Stroke(width = stroke)
        )
        drawLine(PixiPureWhite, Offset(w / 2f, 0f), Offset(w / 2f, tick), stroke)
        drawLine(PixiPureWhite, Offset(w / 2f, h), Offset(w / 2f, h - tick), stroke)
        drawLine(PixiPureWhite, Offset(0f, h / 2f), Offset(tick, h / 2f), stroke)
        drawLine(PixiPureWhite, Offset(w, h / 2f), Offset(w - tick, h / 2f), stroke)
        drawCircle(PixiPureWhite, radius = 1.5.dp.toPx(), center = Offset(w / 2f, h / 2f))
    }
}

@Composable
private fun LiveRgbHistogramCard(
    data: HistogramData,
    gpuPassMs: Float
) {
    Column(
        modifier = Modifier
            .width(122.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(PixiObsidian.copy(alpha = 0.88f))
            .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
            .padding(6.dp)
            .testTag("live_rgb_histogram")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "RGB HIST",
                style = MaterialTheme.typography.labelSmall,
                color = PixiSecondarySilver
            )
            Text(
                text = String.format("%.1fms", gpuPassMs),
                style = MaterialTheme.typography.labelSmall,
                color = PixiPureWhite
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
        ) {
            fun drawChannel(bins: FloatArray, strokeColor: Color, fillColor: Color) {
                if (bins.isEmpty()) return
                val stepX = size.width / (bins.size - 1).coerceAtLeast(1)
                val path = Path().apply {
                    moveTo(0f, size.height)
                    bins.forEachIndexed { idx, value ->
                        val x = idx * stepX
                        val y = size.height * (1f - value.coerceIn(0f, 1f))
                        lineTo(x, y)
                    }
                    lineTo(size.width, size.height)
                    close()
                }
                drawPath(path = path, color = fillColor)
                drawPath(path = path, color = strokeColor, style = Stroke(width = 1.dp.toPx()))
            }

            drawChannel(data.luma, PixiHistogramLuma, PixiHistogramLuma.copy(alpha = 0.14f))
            drawChannel(data.red, PixiHistogramRed, PixiHistogramRed.copy(alpha = 0.16f))
            drawChannel(data.green, PixiHistogramGreen, PixiHistogramGreen.copy(alpha = 0.16f))
            drawChannel(data.blue, PixiHistogramBlue, PixiHistogramBlue.copy(alpha = 0.16f))
        }
    }
}
