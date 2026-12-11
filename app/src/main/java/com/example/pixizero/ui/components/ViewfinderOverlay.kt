package com.example.pixizero.ui.components

import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.pixizero.state.AnamorphicDesqueeze
import com.example.pixizero.state.CameraState
import com.example.pixizero.state.CaptureAspectRatio
import com.example.pixizero.state.FlashTorchMode
import com.example.pixizero.state.GridOverlayMode
import com.example.pixizero.state.HistogramData
import com.example.pixizero.state.HistogramDisplayMode
import com.example.pixizero.state.HorizonState
import com.example.ui.theme.PixiBorderHairline
import com.example.ui.theme.PixiBorderStrong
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

private enum class RailPopover {
    FLASH,
    GRID
}

/**
 * Zone 2 — Center Full-Bleed OpenGL ES 3.0 Viewfinder with Ergonomic Left & Right Quick-Access Rails.
 * Hosts the hardware-accelerated CameraX PreviewView with:
 * - Left Quick-Access Rail (Flash/Torch Popover, Self-Timer, AE/AWB Lock, Split Wipe, C1/C2/C3 slots)
 * - Right Quick-Access Rail (Instant Original Clear, Grid/Matte Popover, Focus Peaking, Zebras, IRE, Horizon)
 * - Interactive Tap-to-Focus reticle with attached live vertical EV exposure bias drag handle
 * - Clickable Live Histogram (cycles RGB -> LUMA -> MINIMIZED pill)
 * - Draggable Vertical Split-Screen Wipe (RAW | GRADED) synced 1:1 in screen space
 */
@Composable
fun ViewfinderZone(
    state: CameraState,
    histogram: HistogramData,
    horizon: HorizonState,
    onPreviewViewReady: (PreviewView) -> Unit,
    onTapToFocus: (Float, Float) -> Unit,
    onExposureBiasChange: (Float) -> Unit,
    onCycleHistogramMode: () -> Unit,
    onPinchZoom: (Float) -> Unit,
    onSwipePreset: (Int) -> Unit,
    onDoubleTapFlipLens: () -> Unit,
    onSelectFlashTorch: (FlashTorchMode) -> Unit,
    onCycleSelfTimer: () -> Unit,
    onToggleAeAfLock: () -> Unit,
    onToggleSplitWipe: () -> Unit,
    onLoadSlot: (Int) -> Unit,
    onSaveSlot: (Int) -> Unit,
    onInstantNoneClear: () -> Unit,
    onSelectGrid: (GridOverlayMode) -> Unit,
    onToggleFocusPeaking: () -> Unit,
    onToggleExposureZebras: () -> Unit,
    onToggleFalseColor: () -> Unit,
    onToggleHorizonLevel: () -> Unit,
    onSplitWipeDrag: (Float) -> Unit,
    onLoupeChanged: (enabled: Boolean, normX: Float, normY: Float) -> Unit,
    onCancelTimer: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var focusCounter by remember { mutableStateOf(0) }
    var isDraggingEvSlider by remember { mutableStateOf(false) }
    var isEdgeSwipingEv by remember { mutableStateOf(false) }
    var edgeEvHudVisible by remember { mutableStateOf(false) }
    var edgeEvCounter by remember { mutableStateOf(0) }
    var showShutterFlash by remember { mutableStateOf(false) }
    var openPopover by remember { mutableStateOf<RailPopover?>(null) }

    LaunchedEffect(focusCounter, isDraggingEvSlider) {
        if (focusPoint != null && !isDraggingEvSlider) {
            delay(2400L)
            focusPoint = null
        }
    }

    LaunchedEffect(edgeEvCounter, isEdgeSwipingEv) {
        if (edgeEvHudVisible && !isEdgeSwipingEv) {
            delay(1200L)
            edgeEvHudVisible = false
        }
    }

    LaunchedEffect(state.cleanViewfinderMode, state.showAiDrawer) {
        if (state.cleanViewfinderMode || state.showAiDrawer) {
            openPopover = null
        }
    }

    LaunchedEffect(state.shutterFlashToken) {
        if (state.shutterFlashToken > 0L) {
            showShutterFlash = true
            delay(85L)
            showShutterFlash = false
        }
    }

    val railsVisible = !state.cleanViewfinderMode && state.showQuickAccessRail && !state.showAiDrawer
    val sideInsetDp = if (railsVisible) 54.dp else 10.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(PixiPitchBlack)
            .clipToBounds()
    ) {
        val density = LocalDensity.current
        val viewportWidthPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
        val viewportHeightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }

        // Stable GPU Viewfinder surface — zero recomposition when sliders drag
        CameraPreviewHost(
            swipePresetsEnabled = state.swipePresetsEnabled && !state.splitWipeEnabled && !state.loupeEnabled && openPopover == null,
            doubleTapFlipLens = state.doubleTapFlipLens,
            onPreviewViewReady = onPreviewViewReady,
            onTapToFocus = { offset ->
                if (state.loupeEnabled) {
                    onLoupeChanged(false, 0.5f, 0.5f)
                } else if (openPopover != null) {
                    openPopover = null
                } else {
                    focusPoint = offset
                    focusCounter++
                    onTapToFocus(offset.x, offset.y)
                }
            },
            onLoupeChanged = { active, offset ->
                if (active) {
                    openPopover = null
                    focusPoint = null
                    val nx = (offset.x / viewportWidthPx).coerceIn(0.05f, 0.95f)
                    val ny = (offset.y / viewportHeightPx).coerceIn(0.05f, 0.95f)
                    onLoupeChanged(true, nx, ny)
                } else {
                    onLoupeChanged(false, 0.5f, 0.5f)
                }
            },
            onPinchZoom = onPinchZoom,
            onSwipePreset = onSwipePreset,
            onDoubleTapFlipLens = onDoubleTapFlipLens,
            modifier = Modifier.fillMaxSize()
        )

        // Vertical Edge Swipe Zone (Right side of viewfinder) for instant EV Exposure Compensation
        val latestExposureEv by rememberUpdatedState(state.optics.exposureEv)
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = sideInsetDp)
                .width(56.dp)
                .fillMaxHeight(0.72f)
                .testTag("viewfinder_ev_edge_swipe_zone")
                .pointerInput(viewportHeightPx) {
                    var currentEv = latestExposureEv
                    detectVerticalDragGestures(
                        onDragStart = {
                            currentEv = latestExposureEv
                            isEdgeSwipingEv = true
                            edgeEvHudVisible = true
                            edgeEvCounter++
                        },
                        onDragEnd = {
                            isEdgeSwipingEv = false
                            edgeEvCounter++
                        },
                        onDragCancel = {
                            isEdgeSwipingEv = false
                            edgeEvCounter++
                        },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            val sensitivity = (viewportHeightPx * 0.45f).coerceAtLeast(120f)
                            val deltaEv = (-dragAmount / sensitivity) * 6.0f
                            val next = (((currentEv + deltaEv).coerceIn(-3.0f, 3.0f)) * 10f).roundToInt() / 10f
                            currentEv = next
                            edgeEvCounter++
                            onExposureBiasChange(next)
                        }
                    )
                }
        )

        // Composition Grid & Cinema Aspect Matte Guides
        val effectiveGridMode = when {
            state.gridMode != GridOverlayMode.OFF -> state.gridMode
            state.captureAspectRatio == CaptureAspectRatio.RATIO_1_1 -> GridOverlayMode.ASPECT_1_1
            else -> GridOverlayMode.OFF
        }
        if (effectiveGridMode != GridOverlayMode.OFF) {
            CompositionMatteOverlay(
                mode = effectiveGridMode,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 90% Cinema Action / Title Safe Area Guide
        if (state.showSafeAreaGuide || effectiveGridMode == GridOverlayMode.SAFE_AREA_90) {
            SafeAreaGuideOverlay(modifier = Modifier.fillMaxSize())
        }

        // Center Optical Crosshair Guide
        if (state.showCenterCrosshair || effectiveGridMode == GridOverlayMode.CROSSHAIR) {
            CenterCrosshairOverlay(modifier = Modifier.fillMaxSize())
        }

        // 2-Axis Hardware Horizon Level Crosshair
        if (state.showHorizonLevel && !state.cleanViewfinderMode) {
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
                sideInsetDp = sideInsetDp,
                onWipeDrag = onSplitWipeDrag,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Tap-to-Focus Architectural Reticle + Attached Live EV Exposure Bias Slider
        focusPoint?.let { pt ->
            val placeSliderOnLeft = pt.x > viewportWidthPx * 0.68f
            val squarePx = with(density) { 52.dp.toPx() }
            val sliderWidthPx = with(density) { 40.dp.toPx() }
            val totalHeightPx = with(density) { 124.dp.toPx() }
            val anchorX = if (placeSliderOnLeft) {
                (pt.x - squarePx / 2f - sliderWidthPx).coerceIn(8f, (viewportWidthPx - squarePx - sliderWidthPx - 8f).coerceAtLeast(8f))
            } else {
                (pt.x - squarePx / 2f).coerceIn(8f, (viewportWidthPx - squarePx - sliderWidthPx - 8f).coerceAtLeast(8f))
            }
            val anchorY = (pt.y - totalHeightPx / 2f).coerceIn(8f, (viewportHeightPx - totalHeightPx - 8f).coerceAtLeast(8f))

            SquareFocusReticleWithEvSlider(
                exposureEv = state.optics.exposureEv,
                placeSliderOnLeft = placeSliderOnLeft,
                onExposureBiasChange = { newEv ->
                    focusCounter++
                    onExposureBiasChange(newEv)
                },
                onDragStateChanged = { dragging ->
                    isDraggingEvSlider = dragging
                    if (!dragging) focusCounter++
                },
                modifier = Modifier.offset { IntOffset(anchorX.roundToInt(), anchorY.roundToInt()) }
            )
        }

        // Floating 2.5x Focus Assist Loupe Badge anchored cleanly above the GPU loupe ring
        if (state.loupeEnabled) {
            val minDimPx = minOf(viewportWidthPx, viewportHeightPx)
            val radiusPx = minDimPx * 0.21f
            val badgeW = with(density) { 142.dp.toPx() }
            val badgeH = with(density) { 24.dp.toPx() }
            val cx = state.loupeCenterX * viewportWidthPx
            val cy = state.loupeCenterY * viewportHeightPx
            val labelX = (cx - badgeW / 2f).coerceIn(10f, (viewportWidthPx - badgeW - 10f).coerceAtLeast(10f))
            val aboveY = cy - radiusPx - badgeH - with(density) { 8.dp.toPx() }
            val labelY = if (aboveY >= 10f) aboveY else (cy + radiusPx + with(density) { 8.dp.toPx() }).coerceAtMost(viewportHeightPx - badgeH - 10f)

            Box(
                modifier = Modifier
                    .offset { IntOffset(labelX.roundToInt(), labelY.roundToInt()) }
                    .clip(RoundedCornerShape(3.dp))
                    .background(PixiPitchBlack.copy(alpha = 0.90f))
                    .border(1.dp, PixiPureWhite, RoundedCornerShape(3.dp))
                    .testTag("loupe_magnifier_badge")
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "2.5x LOUPE · PEAKING",
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiPureWhite
                )
            }
        }

        // Floating Monospace EV Exposure HUD Readout during Right-Edge Vertical Swipe
        AnimatedVisibility(
            visible = edgeEvHudVisible,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(240)),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = sideInsetDp + 12.dp)
        ) {
            val ev = state.optics.exposureEv
            val evNorm = ((ev + 3.0f) / 6.0f).coerceIn(0f, 1f)
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(3.dp))
                    .background(PixiPitchBlack.copy(alpha = 0.92f))
                    .border(1.dp, PixiPureWhite, RoundedCornerShape(3.dp))
                    .testTag("edge_ev_hud_readout")
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "EV",
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiSecondarySilver
                )
                Text(
                    text = String.format("%+.1f", ev),
                    style = MaterialTheme.typography.labelLarge,
                    color = PixiPureWhite
                )
                Canvas(
                    modifier = Modifier
                        .width(14.dp)
                        .height(76.dp)
                ) {
                    val cx = size.width / 2f
                    val topY = 4.dp.toPx()
                    val botY = size.height - 4.dp.toPx()
                    val midY = (topY + botY) / 2f
                    val thumbY = botY - (botY - topY) * evNorm
                    drawLine(PixiPureWhite.copy(alpha = 0.25f), Offset(cx, topY), Offset(cx, botY), 1.5.dp.toPx())
                    drawLine(PixiPureWhite.copy(alpha = 0.65f), Offset(cx - 4.dp.toPx(), midY), Offset(cx + 4.dp.toPx(), midY), 1.dp.toPx())
                    drawLine(PixiPureWhite, Offset(cx, midY), Offset(cx, thumbY), 2.5.dp.toPx())
                    drawCircle(PixiPureWhite, radius = 3.5.dp.toPx(), center = Offset(cx, thumbY))
                }
            }
        }

        // Top-Left Floating Live Histogram & Active Look Badges (smoothly fades out in Clean Mode)
        AnimatedVisibility(
            visible = !state.cleanViewfinderMode,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(220)),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = sideInsetDp, top = 8.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (state.showHistogram) {
                    LiveRgbHistogramCard(
                        data = histogram,
                        mode = state.histogramMode,
                        gpuPassMs = state.telemetry.gpuPassMs,
                        onCycleMode = onCycleHistogramMode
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
                            text = "LUT · ${state.activeLutName}",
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
                            text = "Anamorphic ${state.anamorphicDesqueeze.label}",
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
                            text = "Solo Layer",
                            style = MaterialTheme.typography.labelSmall,
                            color = PixiPitchBlack
                        )
                    }
                }
            }
        }

        // Top-Right Original / Status Banner Readouts
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = sideInsetDp, top = 8.dp),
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
                        text = "Original",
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

        // False Color IRE Reference Legend (offset safely left of Right Rail)
        AnimatedVisibility(
            visible = state.showFalseColor && !state.cleanViewfinderMode && openPopover != RailPopover.GRID,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(200)),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = sideInsetDp)
        ) {
            FalseColorIreLegend()
        }

        // Tap-outside scrim for floating side-rail popovers
        if (openPopover != null && railsVisible) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { openPopover = null }
                    )
            )
        }

        // LEFT QUICK-ACCESS RAIL (Hardware & Exposure Controls + C1/C2/C3 Slots)
        AnimatedVisibility(
            visible = railsVisible,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(220)),
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            LeftQuickAccessRail(
                state = state,
                isFlashPopoverOpen = openPopover == RailPopover.FLASH,
                onToggleFlashPopover = {
                    openPopover = if (openPopover == RailPopover.FLASH) null else RailPopover.FLASH
                },
                onCycleSelfTimer = {
                    openPopover = null
                    onCycleSelfTimer()
                },
                onToggleAeAfLock = {
                    openPopover = null
                    onToggleAeAfLock()
                },
                onToggleSplitWipe = {
                    openPopover = null
                    onToggleSplitWipe()
                },
                onLoadSlot = { slot ->
                    openPopover = null
                    onLoadSlot(slot)
                },
                onSaveSlot = { slot ->
                    openPopover = null
                    onSaveSlot(slot)
                }
            )
        }

        // RIGHT QUICK-ACCESS RAIL (Instant Original Clear + Viewfinder Overlays)
        AnimatedVisibility(
            visible = railsVisible,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(220)),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            RightQuickAccessRail(
                state = state,
                isGridPopoverOpen = openPopover == RailPopover.GRID,
                onInstantNoneClear = {
                    openPopover = null
                    onInstantNoneClear()
                },
                onToggleGridPopover = {
                    openPopover = if (openPopover == RailPopover.GRID) null else RailPopover.GRID
                },
                onToggleFocusPeaking = {
                    openPopover = null
                    onToggleFocusPeaking()
                },
                onToggleExposureZebras = {
                    openPopover = null
                    onToggleExposureZebras()
                },
                onToggleFalseColor = {
                    openPopover = null
                    onToggleFalseColor()
                },
                onToggleHorizonLevel = {
                    openPopover = null
                    onToggleHorizonLevel()
                }
            )
        }

        // Anchored Floating Flash Popover beside Left Rail
        AnimatedVisibility(
            visible = openPopover == RailPopover.FLASH && railsVisible,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 54.dp)
        ) {
            FlashPopoverMenu(
                currentMode = state.flashTorchMode,
                onSelect = { mode ->
                    onSelectFlashTorch(mode)
                    openPopover = null
                }
            )
        }

        // Anchored Floating Grid Popover beside Right Rail
        AnimatedVisibility(
            visible = openPopover == RailPopover.GRID && railsVisible,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 54.dp)
        ) {
            GridPopoverMenu(
                currentMode = state.gridMode,
                onSelect = { mode ->
                    onSelectGrid(mode)
                    openPopover = null
                }
            )
        }

        // Tactile 85ms Monochrome Shutter Flash Feedback
        if (showShutterFlash) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PixiPureWhite.copy(alpha = 0.55f))
            )
        }

        // Centered Monochrome Self-Timer Countdown Overlay (Tap to Cancel)
        val countdown = state.timerCountdownRemaining
        if (countdown != null) {
            val cancelCd = stringResource(R.string.cd_cancel_timer)
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(6.dp))
                    .background(PixiPitchBlack.copy(alpha = 0.78f))
                    .border(1.dp, PixiBorderStrong, RoundedCornerShape(6.dp))
                    .testTag("viewfinder_timer_countdown_overlay")
                    .semantics(mergeDescendants = true) { contentDescription = cancelCd }
                    .clickable(onClick = onCancelTimer)
                    .padding(horizontal = 32.dp, vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = countdown.toString(),
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 72.sp,
                            fontWeight = FontWeight.Light
                        ),
                        color = PixiPureWhite
                    )
                    Text(
                        text = "TAP TO CANCEL",
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiSecondarySilver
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
        "55" to Color(0xFFF585AD),
        "45" to Color(0xFF2ED64D),
        "20" to Color(0xFF0DB8D9),
        "10" to Color(0xFF1447E0),
        "<5" to Color(0xFF6B14C7)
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
private fun CenterCrosshairOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.testTag("center_crosshair_overlay")) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val arm = 12.dp.toPx()
        val gap = 4.dp.toPx()
        val stroke = 1.dp.toPx()
        val color = PixiPureWhite.copy(alpha = 0.65f)
        drawLine(color, Offset(cx - arm, cy), Offset(cx - gap, cy), stroke)
        drawLine(color, Offset(cx + gap, cy), Offset(cx + arm, cy), stroke)
        drawLine(color, Offset(cx, cy - arm), Offset(cx, cy - gap), stroke)
        drawLine(color, Offset(cx, cy + gap), Offset(cx, cy + arm), stroke)
        drawCircle(color, radius = 1.2.dp.toPx(), center = Offset(cx, cy))
    }
}

@Composable
private fun SafeAreaGuideOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.testTag("safe_area_guide_overlay")) {
        val padX = size.width * 0.05f
        val padY = size.height * 0.05f
        val stroke = 1.dp.toPx()
        val color = PixiPureWhite.copy(alpha = 0.28f)
        drawRect(
            color = color,
            topLeft = Offset(padX, padY),
            size = Size(size.width - padX * 2f, size.height - padY * 2f),
            style = Stroke(width = stroke)
        )
    }
}

@Composable
private fun CameraPreviewHost(
    swipePresetsEnabled: Boolean,
    doubleTapFlipLens: Boolean,
    onPreviewViewReady: (PreviewView) -> Unit,
    onTapToFocus: (Offset) -> Unit,
    onLoupeChanged: (active: Boolean, offset: Offset) -> Unit,
    onPinchZoom: (Float) -> Unit,
    onSwipePreset: (Int) -> Unit,
    onDoubleTapFlipLens: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnTapToFocus by rememberUpdatedState(onTapToFocus)
    val latestOnLoupeChanged by rememberUpdatedState(onLoupeChanged)
    AndroidView(
        factory = { ctx ->
            val previewView = PreviewView(ctx).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                scaleType = PreviewView.ScaleType.FILL_CENTER
                setBackgroundColor(android.graphics.Color.parseColor("#050505"))
                clipChildren = true
                clipToPadding = true
                outlineProvider = ViewOutlineProvider.BOUNDS
                clipToOutline = true
            }
            FrameLayout(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(android.graphics.Color.parseColor("#050505"))
                clipChildren = true
                clipToPadding = true
                outlineProvider = ViewOutlineProvider.BOUNDS
                clipToOutline = true
                addView(previewView)
                onPreviewViewReady(previewView)
            }
        },
        modifier = modifier
            .clipToBounds()
            .pointerInput(Unit) {
                detectTransformGestures { _, _, zoom, _ ->
                    if (zoom != 1f) onPinchZoom(zoom)
                }
            }
            .pointerInput(Unit) {
                var loupePos = Offset.Zero
                detectDragGesturesAfterLongPress(
                    onDragStart = { startOffset ->
                        loupePos = startOffset
                        latestOnLoupeChanged(true, loupePos)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        loupePos += dragAmount
                        latestOnLoupeChanged(true, loupePos)
                    },
                    onDragEnd = {
                        latestOnLoupeChanged(false, Offset.Zero)
                    },
                    onDragCancel = {
                        latestOnLoupeChanged(false, Offset.Zero)
                    }
                )
            }
            .pointerInput(swipePresetsEnabled) {
                if (swipePresetsEnabled) {
                    var totalDragX = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { totalDragX = 0f },
                        onHorizontalDrag = { _, dragAmount -> totalDragX += dragAmount },
                        onDragEnd = {
                            if (totalDragX > 110f) {
                                onSwipePreset(-1)
                            } else if (totalDragX < -110f) {
                                onSwipePreset(1)
                            }
                            totalDragX = 0f
                        }
                    )
                }
            }
            .pointerInput(doubleTapFlipLens) {
                detectTapGestures(
                    onTap = { offset -> latestOnTapToFocus(offset) },
                    onDoubleTap = if (doubleTapFlipLens) {
                        { onDoubleTapFlipLens() }
                    } else null
                )
            }
    )
}

@Composable
private fun SplitScreenWipeOverlay(
    wipePosition: Float,
    viewportWidthPx: Float,
    sideInsetDp: androidx.compose.ui.unit.Dp,
    onWipeDrag: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestWipePosition by rememberUpdatedState(wipePosition)
    val dividerX = (wipePosition * viewportWidthPx).roundToInt()
    val handleHalfPx = with(LocalDensity.current) { 24.dp.toPx().roundToInt() }

    Box(modifier = modifier) {
        // Left RAW / Right GRADED crisp monochrome corner labels
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = sideInsetDp, vertical = 10.dp),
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
                        onWipeDrag((latestWipePosition + delta).coerceIn(0.05f, 0.95f))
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
            GridOverlayMode.CROSSHAIR,
            GridOverlayMode.SAFE_AREA_90,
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

        val innerGap = 24.dp.toPx()
        val outerSpan = 56.dp.toPx()
        drawLine(PixiSecondarySilver.copy(alpha = 0.45f), Offset(cx - outerSpan, cy), Offset(cx - outerSpan + 10.dp.toPx(), cy), 1.dp.toPx())
        drawLine(PixiSecondarySilver.copy(alpha = 0.45f), Offset(cx + outerSpan - 10.dp.toPx(), cy), Offset(cx + outerSpan, cy), 1.dp.toPx())

        val pitchOffsetY = (horizon.pitchDeg * 1.1f).coerceIn(-36f, 36f)

        rotate(degrees = -horizon.rollDeg, pivot = Offset(cx, cy)) {
            drawLine(levelColor, Offset(cx - outerSpan + 14.dp.toPx(), cy + pitchOffsetY), Offset(cx - innerGap * 0.45f, cy + pitchOffsetY), stroke)
            drawLine(levelColor, Offset(cx + innerGap * 0.45f, cy + pitchOffsetY), Offset(cx + outerSpan - 14.dp.toPx(), cy + pitchOffsetY), stroke)
            drawCircle(levelColor, radius = 2.dp.toPx(), center = Offset(cx, cy + pitchOffsetY))
        }
    }
}

/**
 * Monochrome architectural tap-to-focus square with an attached vertical sun/exposure drag slider.
 * Dragging up/down adjusts EV bias (-3.0..+3.0 EV) live without opening the dock.
 */
@Composable
private fun SquareFocusReticleWithEvSlider(
    exposureEv: Float,
    placeSliderOnLeft: Boolean,
    onExposureBiasChange: (Float) -> Unit,
    onDragStateChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var localEv by remember(exposureEv) { mutableFloatStateOf(exposureEv) }
    val normalized = ((localEv + 3f) / 6f).coerceIn(0f, 1f) // 0 = -3EV (bottom), 1 = +3EV (top)

    val evSliderTrack: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .width(34.dp)
                .height(124.dp)
                .testTag("reticle_ev_slider")
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { onDragStateChanged(true) },
                        onDragEnd = { onDragStateChanged(false) },
                        onDragCancel = { onDragStateChanged(false) },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            val trackPx = size.height.toFloat().coerceAtLeast(1f) * 0.72f
                            val deltaEv = (-dragAmount / trackPx) * 6f
                            val next = (((localEv + deltaEv).coerceIn(-3f, 3f)) * 10f).roundToInt() / 10f
                            localEv = next
                            onExposureBiasChange(next)
                        }
                    )
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(2.dp))
                    .background(PixiPitchBlack.copy(alpha = 0.85f))
                    .border(1.dp, PixiBorderHairline, RoundedCornerShape(2.dp))
                    .padding(horizontal = 3.dp, vertical = 1.dp)
            ) {
                Text(
                    text = String.format("%+.1f", localEv),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                    color = PixiPureWhite
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Box(
                modifier = Modifier
                    .width(24.dp)
                    .height(94.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val topY = 8.dp.toPx()
                    val bottomY = size.height - 8.dp.toPx()
                    val thumbY = bottomY - (bottomY - topY) * normalized
                    drawLine(
                        color = PixiPureWhite.copy(alpha = 0.38f),
                        start = Offset(cx, topY),
                        end = Offset(cx, bottomY),
                        strokeWidth = 1.2.dp.toPx()
                    )
                    // Center 0.0 EV tick
                    val midY = (topY + bottomY) / 2f
                    drawLine(
                        color = PixiPureWhite.copy(alpha = 0.7f),
                        start = Offset(cx - 4.dp.toPx(), midY),
                        end = Offset(cx + 4.dp.toPx(), midY),
                        strokeWidth = 1.dp.toPx()
                    )
                    // Active segment from center to thumb
                    drawLine(
                        color = PixiPureWhite,
                        start = Offset(cx, midY),
                        end = Offset(cx, thumbY),
                        strokeWidth = 1.8.dp.toPx()
                    )
                }
                val thumbOffsetDp = (74f * (1f - normalized)).dp
                Box(
                    modifier = Modifier
                        .offset(y = thumbOffsetDp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(PixiPitchBlack.copy(alpha = 0.90f))
                        .border(1.dp, PixiPureWhite, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.WbSunny,
                        contentDescription = null,
                        tint = PixiPureWhite,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
        }
    }

    val focusSquare: @Composable () -> Unit = {
        Canvas(modifier = Modifier.size(52.dp)) {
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

    Row(
        modifier = modifier.height(124.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (placeSliderOnLeft) {
            evSliderTrack()
            focusSquare()
        } else {
            focusSquare()
            evSliderTrack()
        }
    }
}

@Composable
private fun LiveRgbHistogramCard(
    data: HistogramData,
    mode: HistogramDisplayMode,
    gpuPassMs: Float,
    onCycleMode: () -> Unit
) {
    val toggleCd = stringResource(R.string.cd_histogram_mode_toggle)

    if (mode == HistogramDisplayMode.MINIMIZED) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(3.dp))
                .background(PixiObsidian.copy(alpha = 0.84f))
                .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
                .testTag("live_rgb_histogram")
                .semantics(mergeDescendants = true) { contentDescription = toggleCd }
                .clickable(onClick = onCycleMode)
                .padding(horizontal = 7.dp, vertical = 4.dp)
        ) {
            Text(
                text = "HIST · ${String.format("%.1fms", gpuPassMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = PixiPureWhite
            )
        }
        return
    }

    Column(
        modifier = Modifier
            .width(116.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(PixiObsidian.copy(alpha = 0.84f))
            .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
            .testTag("live_rgb_histogram")
            .semantics(mergeDescendants = true) { contentDescription = toggleCd }
            .clickable(onClick = onCycleMode)
            .padding(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (mode == HistogramDisplayMode.RGB) "RGB HIST" else "LUMA HIST",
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
                .height(32.dp)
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

            if (mode == HistogramDisplayMode.LUMA) {
                drawChannel(data.luma, PixiPureWhite, PixiPureWhite.copy(alpha = 0.24f))
            } else {
                drawChannel(data.luma, PixiHistogramLuma, PixiHistogramLuma.copy(alpha = 0.14f))
                drawChannel(data.red, PixiHistogramRed, PixiHistogramRed.copy(alpha = 0.16f))
                drawChannel(data.green, PixiHistogramGreen, PixiHistogramGreen.copy(alpha = 0.16f))
                drawChannel(data.blue, PixiHistogramBlue, PixiHistogramBlue.copy(alpha = 0.16f))
            }
        }
    }
}
