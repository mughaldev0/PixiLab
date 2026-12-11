package com.example.pixizero.ui.panels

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.pixizero.state.CCLayerType
import com.example.pixizero.state.CCParamKeys
import com.example.pixizero.state.CameraCommandBus
import com.example.pixizero.state.CameraState
import com.example.pixizero.state.DockTab
import com.example.pixizero.state.PixiPreset
import com.example.ui.theme.PixiBorderHairline
import com.example.ui.theme.PixiBorderStrong
import com.example.ui.theme.PixiObsidian
import com.example.ui.theme.PixiObsidianElevated
import com.example.ui.theme.PixiPitchBlack
import com.example.ui.theme.PixiPureWhite
import com.example.ui.theme.PixiSecondarySilver

/**
 * Dedicated Full-Panel Property Inspector View for the currently selected preset.
 * Replaces the 2-column preset browse grid cleanly when the user taps `[ ADJUST PROPERTIES ]`
 * so sliders never collide or overlap thumbnails.
 *
 * Organized into 5 cleanly separated collapsible sections:
 * 1. Exposure & Contrast (Exposure, Contrast, Highlights, Shadows, Fade, Clarity)
 * 2. RGB Tone Curve (Interactive 5-Point Master/R/G/B Editor)
 * 3. Color, HSL & Split Toning (Temperature, Tint, Vibrance, Saturation, Shadow/Highlight Split Tone)
 * 4. Halation, Grain & Vignette (Halation Glow/Threshold, Vignette Radius/Softness, 35mm Grain)
 * 5. 3D LUT Mix (Active LUT readout + intensity slider + quick vault link)
 */
@Composable
fun PresetPropertyInspector(
    state: CameraState,
    commandBus: CameraCommandBus,
    activePreset: PixiPreset?,
    onBackToBrowse: () -> Unit,
    onOverwriteUserPreset: (PixiPreset) -> Unit,
    onOpenSaveAsNewDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expandedSection by remember { mutableIntStateOf(0) }

    val toneLayer = state.ccLayers.firstOrNull { it.type == CCLayerType.TONE_EXPOSURE }
    val curveLayer = state.ccLayers.firstOrNull { it.type == CCLayerType.RGB_TONE_CURVE }
    val colorLayer = state.ccLayers.firstOrNull { it.type == CCLayerType.COLOR_SPLIT_TONE }
    val opticsLayer = state.ccLayers.firstOrNull { it.type == CCLayerType.CINEMA_OPTICS }
    val lutLayer = state.ccLayers.firstOrNull { it.type == CCLayerType.LUT_3D }

    val displayName = activePreset?.name
        ?.replace(Regex("^\\d{2}\\.\\s*"), "")
        ?.uppercase()
        ?: "RAW ORIGINAL"

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        // Dedicated Inspector Header Bar: Back | Active Preset Name | Save / Save As New
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier
                    .height(28.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(PixiObsidianElevated)
                    .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
                    .testTag("inspector_back_to_presets")
                    .clickable(onClick = onBackToBrowse)
                    .padding(horizontal = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back_to_presets),
                    tint = PixiPureWhite,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = "GRID",
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiPureWhite
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.labelMedium,
                    color = PixiPureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "PROPERTY INSPECTOR • 2x TAP RESET",
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiSecondarySilver,
                    maxLines = 1
                )
            }

            // If user preset, allow direct overwrite ("SAVE"); otherwise prompt Save As New
            if (activePreset != null && !activePreset.isFactory) {
                Row(
                    modifier = Modifier
                        .height(28.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(PixiObsidianElevated)
                        .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
                        .testTag("inspector_save_changes_button")
                        .clickable { onOverwriteUserPreset(activePreset) }
                        .padding(horizontal = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Save,
                        contentDescription = null,
                        tint = PixiPureWhite,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "SAVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiPureWhite
                    )
                }
            }

            Row(
                modifier = Modifier
                    .height(28.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(PixiPureWhite)
                    .testTag("inspector_save_as_new_button")
                    .clickable(onClick = onOpenSaveAsNewDialog)
                    .padding(horizontal = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    tint = PixiPitchBlack,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = "NEW",
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiPitchBlack
                )
            }
        }

        // 5 Cleanly Separated Collapsible Parameter Sections
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("preset_property_inspector_list"),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // SECTION 1: EXPOSURE & CONTRAST (+ FADE + CLARITY)
            item(key = "sec_exposure") {
                InspectorCollapsibleSection(
                    indexLabel = "01",
                    title = "EXPOSURE & CONTRAST",
                    subtitle = "EV • CONTRAST • HL/SH • FADE • CLARITY",
                    expanded = expandedSection == 0,
                    testTag = "inspector_section_exposure",
                    onToggle = { expandedSection = if (expandedSection == 0) -1 else 0 }
                ) {
                    if (toneLayer != null) {
                        MachinedTickSlider(
                            label = "EXPOSURE",
                            value = toneLayer.param(CCParamKeys.EXPOSURE, 0f),
                            defaultValue = 0f,
                            range = -2f..2f,
                            valueText = String.format("%+.2f EV", toneLayer.param(CCParamKeys.EXPOSURE, 0f)),
                            hapticsEnabled = state.hapticsEnabled,
                            onValueChange = { commandBus.updateCCLayerParam(toneLayer.id, CCParamKeys.EXPOSURE, it) }
                        )
                        MachinedTickSlider(
                            label = "CONTRAST",
                            value = toneLayer.param(CCParamKeys.CONTRAST, 0f),
                            defaultValue = 0f,
                            range = -1f..1f,
                            valueText = String.format("%+.0f", toneLayer.param(CCParamKeys.CONTRAST, 0f) * 100f),
                            hapticsEnabled = state.hapticsEnabled,
                            onValueChange = { commandBus.updateCCLayerParam(toneLayer.id, CCParamKeys.CONTRAST, it) }
                        )
                        MachinedTickSlider(
                            label = "HIGHLIGHTS",
                            value = toneLayer.param(CCParamKeys.HIGHLIGHTS, 0f),
                            defaultValue = 0f,
                            range = -1f..1f,
                            valueText = String.format("%+.0f", toneLayer.param(CCParamKeys.HIGHLIGHTS, 0f) * 100f),
                            hapticsEnabled = state.hapticsEnabled,
                            onValueChange = { commandBus.updateCCLayerParam(toneLayer.id, CCParamKeys.HIGHLIGHTS, it) }
                        )
                        MachinedTickSlider(
                            label = "SHADOWS",
                            value = toneLayer.param(CCParamKeys.SHADOWS, 0f),
                            defaultValue = 0f,
                            range = -1f..1f,
                            valueText = String.format("%+.0f", toneLayer.param(CCParamKeys.SHADOWS, 0f) * 100f),
                            hapticsEnabled = state.hapticsEnabled,
                            onValueChange = { commandBus.updateCCLayerParam(toneLayer.id, CCParamKeys.SHADOWS, it) }
                        )
                        MachinedTickSlider(
                            label = "FADE / BLACK POINT LIFT",
                            value = toneLayer.param(CCParamKeys.FADE, 0f),
                            defaultValue = 0f,
                            range = 0f..1f,
                            valueText = "${(toneLayer.param(CCParamKeys.FADE, 0f) * 100f).toInt()}%",
                            hapticsEnabled = state.hapticsEnabled,
                            onValueChange = { commandBus.updateCCLayerParam(toneLayer.id, CCParamKeys.FADE, it) }
                        )
                        MachinedTickSlider(
                            label = "CLARITY / MICRO-CONTRAST",
                            value = toneLayer.param(CCParamKeys.CLARITY, 0f),
                            defaultValue = 0f,
                            range = -1f..1f,
                            valueText = String.format("%+.0f", toneLayer.param(CCParamKeys.CLARITY, 0f) * 100f),
                            hapticsEnabled = state.hapticsEnabled,
                            onValueChange = { commandBus.updateCCLayerParam(toneLayer.id, CCParamKeys.CLARITY, it) }
                        )
                    }
                }
            }

            // SECTION 2: RGB TONE CURVE
            item(key = "sec_curve") {
                InspectorCollapsibleSection(
                    indexLabel = "02",
                    title = "RGB TONE CURVE",
                    subtitle = "5-POINT MASTER / R / G / B SPLINE",
                    expanded = expandedSection == 1,
                    testTag = "inspector_section_curve",
                    onToggle = { expandedSection = if (expandedSection == 1) -1 else 1 }
                ) {
                    if (curveLayer != null) {
                        ToneCurveEditor(
                            layer = curveLayer,
                            onPointChange = { key, value -> commandBus.updateCCLayerParam(curveLayer.id, key, value) },
                            onResetChannel = { ch -> commandBus.resetToneCurveChannel(ch) }
                        )
                    }
                }
            }

            // SECTION 3: COLOR, HSL & SPLIT TONING
            item(key = "sec_color") {
                InspectorCollapsibleSection(
                    indexLabel = "03",
                    title = "COLOR, HSL & SPLIT TONING",
                    subtitle = "TEMP • TINT • VIBRANCE • SAT • SPLIT TONE",
                    expanded = expandedSection == 2,
                    testTag = "inspector_section_color",
                    onToggle = { expandedSection = if (expandedSection == 2) -1 else 2 }
                ) {
                    if (colorLayer != null) {
                        MachinedTickSlider(
                            label = "TEMPERATURE (COOL ↔ WARM)",
                            value = colorLayer.param(CCParamKeys.TEMPERATURE, 0f),
                            defaultValue = 0f,
                            range = -1f..1f,
                            valueText = String.format("%+.0f", colorLayer.param(CCParamKeys.TEMPERATURE, 0f) * 100f),
                            hapticsEnabled = state.hapticsEnabled,
                            onValueChange = { commandBus.updateCCLayerParam(colorLayer.id, CCParamKeys.TEMPERATURE, it) }
                        )
                        MachinedTickSlider(
                            label = "TINT (GREEN ↔ MAGENTA)",
                            value = colorLayer.param(CCParamKeys.TINT, 0f),
                            defaultValue = 0f,
                            range = -1f..1f,
                            valueText = String.format("%+.0f", colorLayer.param(CCParamKeys.TINT, 0f) * 100f),
                            hapticsEnabled = state.hapticsEnabled,
                            onValueChange = { commandBus.updateCCLayerParam(colorLayer.id, CCParamKeys.TINT, it) }
                        )
                        MachinedTickSlider(
                            label = "VIBRANCE",
                            value = colorLayer.param(CCParamKeys.VIBRANCE, 0f),
                            defaultValue = 0f,
                            range = -1f..1f,
                            valueText = String.format("%+.0f", colorLayer.param(CCParamKeys.VIBRANCE, 0f) * 100f),
                            hapticsEnabled = state.hapticsEnabled,
                            onValueChange = { commandBus.updateCCLayerParam(colorLayer.id, CCParamKeys.VIBRANCE, it) }
                        )
                        MachinedTickSlider(
                            label = "SATURATION",
                            value = colorLayer.param(CCParamKeys.SATURATION, 0f),
                            defaultValue = 0f,
                            range = -1f..1f,
                            valueText = String.format("%+.0f", colorLayer.param(CCParamKeys.SATURATION, 0f) * 100f),
                            hapticsEnabled = state.hapticsEnabled,
                            onValueChange = { commandBus.updateCCLayerParam(colorLayer.id, CCParamKeys.SATURATION, it) }
                        )
                        MachinedTickSlider(
                            label = "SHADOW TINT HUE",
                            value = colorLayer.param(CCParamKeys.SHADOW_HUE, 0.58f),
                            defaultValue = 0.58f,
                            range = 0f..1f,
                            valueText = "${(colorLayer.param(CCParamKeys.SHADOW_HUE, 0.58f) * 360f).toInt()}°",
                            hapticsEnabled = state.hapticsEnabled,
                            onValueChange = { commandBus.updateCCLayerParam(colorLayer.id, CCParamKeys.SHADOW_HUE, it) }
                        )
                        MachinedTickSlider(
                            label = "SHADOW TINT INTENSITY",
                            value = colorLayer.param(CCParamKeys.SHADOW_SAT, 0f),
                            defaultValue = 0f,
                            range = 0f..1f,
                            valueText = "${(colorLayer.param(CCParamKeys.SHADOW_SAT, 0f) * 100f).toInt()}%",
                            hapticsEnabled = state.hapticsEnabled,
                            onValueChange = { commandBus.updateCCLayerParam(colorLayer.id, CCParamKeys.SHADOW_SAT, it) }
                        )
                        MachinedTickSlider(
                            label = "HIGHLIGHT TINT HUE",
                            value = colorLayer.param(CCParamKeys.HIGHLIGHT_HUE, 0.11f),
                            defaultValue = 0.11f,
                            range = 0f..1f,
                            valueText = "${(colorLayer.param(CCParamKeys.HIGHLIGHT_HUE, 0.11f) * 360f).toInt()}°",
                            hapticsEnabled = state.hapticsEnabled,
                            onValueChange = { commandBus.updateCCLayerParam(colorLayer.id, CCParamKeys.HIGHLIGHT_HUE, it) }
                        )
                        MachinedTickSlider(
                            label = "HIGHLIGHT TINT INTENSITY",
                            value = colorLayer.param(CCParamKeys.HIGHLIGHT_SAT, 0f),
                            defaultValue = 0f,
                            range = 0f..1f,
                            valueText = "${(colorLayer.param(CCParamKeys.HIGHLIGHT_SAT, 0f) * 100f).toInt()}%",
                            hapticsEnabled = state.hapticsEnabled,
                            onValueChange = { commandBus.updateCCLayerParam(colorLayer.id, CCParamKeys.HIGHLIGHT_SAT, it) }
                        )
                    }
                }
            }

            // SECTION 4: HALATION, GRAIN & VIGNETTE
            item(key = "sec_optics") {
                InspectorCollapsibleSection(
                    indexLabel = "04",
                    title = "HALATION, GRAIN & VIGNETTE",
                    subtitle = "5-TAP GLOW • LENS VIGNETTE • 35MM GRAIN",
                    expanded = expandedSection == 3,
                    testTag = "inspector_section_optics",
                    onToggle = { expandedSection = if (expandedSection == 3) -1 else 3 }
                ) {
                    if (opticsLayer != null) {
                        MachinedTickSlider(
                            label = "HALATION GLOW",
                            value = opticsLayer.param(CCParamKeys.HALATION_INTENSITY, 0f),
                            defaultValue = 0f,
                            range = 0f..1f,
                            valueText = "${(opticsLayer.param(CCParamKeys.HALATION_INTENSITY, 0f) * 100f).toInt()}%",
                            hapticsEnabled = state.hapticsEnabled,
                            onValueChange = { commandBus.updateCCLayerParam(opticsLayer.id, CCParamKeys.HALATION_INTENSITY, it) }
                        )
                        MachinedTickSlider(
                            label = "HALATION THRESHOLD",
                            value = opticsLayer.param(CCParamKeys.HALATION_THRESHOLD, 0.82f),
                            defaultValue = 0.82f,
                            range = 0.5f..0.98f,
                            valueText = "${(opticsLayer.param(CCParamKeys.HALATION_THRESHOLD, 0.82f) * 100f).toInt()}%",
                            hapticsEnabled = state.hapticsEnabled,
                            onValueChange = { commandBus.updateCCLayerParam(opticsLayer.id, CCParamKeys.HALATION_THRESHOLD, it) }
                        )
                        MachinedTickSlider(
                            label = "VIGNETTE RADIUS",
                            value = opticsLayer.param(CCParamKeys.VIGNETTE_RADIUS, 0.85f),
                            defaultValue = 0.85f,
                            range = 0.25f..1.0f,
                            valueText = "${(opticsLayer.param(CCParamKeys.VIGNETTE_RADIUS, 0.85f) * 100f).toInt()}%",
                            hapticsEnabled = state.hapticsEnabled,
                            onValueChange = { commandBus.updateCCLayerParam(opticsLayer.id, CCParamKeys.VIGNETTE_RADIUS, it) }
                        )
                        MachinedTickSlider(
                            label = "VIGNETTE SOFTNESS",
                            value = opticsLayer.param(CCParamKeys.VIGNETTE_SOFTNESS, 0.35f),
                            defaultValue = 0.35f,
                            range = 0.05f..0.75f,
                            valueText = "${(opticsLayer.param(CCParamKeys.VIGNETTE_SOFTNESS, 0.35f) * 100f).toInt()}%",
                            hapticsEnabled = state.hapticsEnabled,
                            onValueChange = { commandBus.updateCCLayerParam(opticsLayer.id, CCParamKeys.VIGNETTE_SOFTNESS, it) }
                        )
                        MachinedTickSlider(
                            label = "35MM FILM GRAIN",
                            value = opticsLayer.param(CCParamKeys.FILM_GRAIN, 0f),
                            defaultValue = 0f,
                            range = 0f..1f,
                            valueText = "${(opticsLayer.param(CCParamKeys.FILM_GRAIN, 0f) * 100f).toInt()}%",
                            hapticsEnabled = state.hapticsEnabled,
                            onValueChange = { commandBus.updateCCLayerParam(opticsLayer.id, CCParamKeys.FILM_GRAIN, it) }
                        )
                    }
                }
            }

            // SECTION 5: 3D LUT MIX
            item(key = "sec_lut") {
                InspectorCollapsibleSection(
                    indexLabel = "05",
                    title = "3D LUT MIX",
                    subtitle = state.activeLutName ?: "NO .CUBE LUT BOUND",
                    expanded = expandedSection == 4,
                    testTag = "inspector_section_lut",
                    onToggle = { expandedSection = if (expandedSection == 4) -1 else 4 }
                ) {
                    if (lutLayer != null) {
                        MachinedTickSlider(
                            label = "3D LUT BLEND INTENSITY",
                            value = lutLayer.param(CCParamKeys.LUT_INTENSITY, 0.85f),
                            defaultValue = 0.85f,
                            range = 0f..1f,
                            valueText = "${(lutLayer.param(CCParamKeys.LUT_INTENSITY, 0.85f) * 100f).toInt()}%",
                            hapticsEnabled = state.hapticsEnabled,
                            onValueChange = { commandBus.updateCCLayerParam(lutLayer.id, CCParamKeys.LUT_INTENSITY, it) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(30.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(PixiObsidianElevated)
                                .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
                                .testTag("inspector_open_lut_vault")
                                .clickable {
                                    commandBus.setPresetInspectorOpen(false)
                                    commandBus.selectDockTab(DockTab.LUT_VAULT)
                                    commandBus.setDockExpanded(true)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "OPEN LUT VAULT",
                                style = MaterialTheme.typography.labelSmall,
                                color = PixiPureWhite
                            )
                        }
                        if (state.activeLutId != null) {
                            Box(
                                modifier = Modifier
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(PixiPitchBlack)
                                    .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
                                    .clickable { commandBus.clearLut() }
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "CLEAR LUT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PixiSecondarySilver
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InspectorCollapsibleSection(
    indexLabel: String,
    title: String,
    subtitle: String,
    expanded: Boolean,
    testTag: String,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(PixiPitchBlack)
            .border(
                width = 1.dp,
                color = if (expanded) PixiPureWhite else PixiBorderHairline,
                shape = RoundedCornerShape(3.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
                .clickable(onClick = onToggle)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (expanded) PixiPureWhite else PixiObsidianElevated)
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = indexLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (expanded) PixiPitchBlack else PixiSecondarySilver
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        color = PixiPureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiSecondarySilver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = null,
                tint = PixiPureWhite,
                modifier = Modifier.size(16.dp)
            )
        }

        if (expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PixiObsidian)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                content()
            }
        }
    }
}
