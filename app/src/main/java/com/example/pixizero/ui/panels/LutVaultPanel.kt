package com.example.pixizero.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.pixizero.state.CCLayerType
import com.example.pixizero.state.CCParamKeys
import com.example.pixizero.state.CameraCommandBus
import com.example.pixizero.state.CameraState
import com.example.pixizero.state.DefaultCCLayers
import com.example.pixizero.state.LutItem
import com.example.ui.theme.PixiBorderHairline
import com.example.ui.theme.PixiBorderStrong
import com.example.ui.theme.PixiObsidian
import com.example.ui.theme.PixiObsidianElevated
import com.example.ui.theme.PixiPitchBlack
import com.example.ui.theme.PixiPureWhite
import com.example.ui.theme.PixiSecondarySilver

/**
 * Tab 3 — LUT VAULT (Built-In Direct GitHub Raw `.cube` Downloader & Local Vault).
 * Includes 5 instant offline procedural LUTs plus direct OkHttp streaming downloads from
 * any configurable GitHub Raw `catalog.json` URL with zero browser redirects.
 */
@Composable
fun LutVaultPanel(
    state: CameraState,
    commandBus: CameraCommandBus,
    onCatalogUrlChange: (String) -> Unit,
    onRefreshCatalog: () -> Unit,
    onImportLocalCube: () -> Unit,
    onDownloadLut: (LutItem) -> Unit,
    onDeleteLut: (LutItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        // Configurable GitHub Raw catalog.json Bar + Fetch Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(3.dp))
                .background(PixiObsidianElevated)
                .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = state.catalogUrl,
                onValueChange = onCatalogUrlChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(color = PixiPureWhite),
                cursorBrush = SolidColor(PixiPureWhite),
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 7.dp)
                    .testTag("lut_catalog_url_input")
            )

            Spacer(modifier = Modifier.width(6.dp))

            val refreshCd = stringResource(R.string.cd_refresh_catalog)
            Box(
                modifier = Modifier
                    .height(32.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(PixiPureWhite)
                    .testTag("lut_fetch_catalog_button")
                    .semantics(mergeDescendants = true) { contentDescription = refreshCd }
                    .clickable(enabled = !state.isCatalogLoading, onClick = onRefreshCatalog)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        tint = PixiPitchBlack,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = if (state.isCatalogLoading) "SYNC..." else "FETCH",
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiPitchBlack
                    )
                }
            }

            Spacer(modifier = Modifier.width(5.dp))

            val importCubeCd = stringResource(R.string.cd_import_local_cube)
            Box(
                modifier = Modifier
                    .height(32.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(PixiPitchBlack)
                    .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
                    .testTag("lut_import_local_cube_button")
                    .semantics(mergeDescendants = true) { contentDescription = importCubeCd }
                    .clickable(onClick = onImportLocalCube)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.FolderOpen,
                        contentDescription = null,
                        tint = PixiPureWhite,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = ".CUBE",
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiPureWhite
                    )
                }
            }
        }

        if (state.isCatalogLoading) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .height(2.dp),
                color = PixiPureWhite,
                trackColor = PixiBorderHairline
            )
        }

        // LUT Category Filter Pills + Search Toggle
        var showLutSearch by remember { mutableStateOf(state.lutSearchQuery.isNotBlank()) }
        val lutCategories = remember {
            listOf("All", "Film", "Cinema", "Monochrome", "Creative", "Local")
        }
        val lutQuery = state.lutSearchQuery.trim()
        val filteredLuts = remember(state.lutCatalog, state.selectedLutCategory, lutQuery) {
            state.lutCatalog.filter { item ->
                val catMatch = when (state.selectedLutCategory.uppercase()) {
                    "ALL" -> true
                    "LOCAL" -> !item.isBuiltIn && item.isDownloaded
                    else -> item.category.equals(state.selectedLutCategory, ignoreCase = true)
                }
                val queryMatch = lutQuery.isEmpty() ||
                    item.name.contains(lutQuery, ignoreCase = true) ||
                    item.description.contains(lutQuery, ignoreCase = true) ||
                    item.category.contains(lutQuery, ignoreCase = true)
                catMatch && queryMatch
            }
        }
        val builtInCount = remember(state.lutCatalog) { state.lutCatalog.count { it.isBuiltIn } }

        Spacer(modifier = Modifier.height(5.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                lutCategories.forEach { cat ->
                    val isSelected = state.selectedLutCategory.equals(cat, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .height(24.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (isSelected) PixiPureWhite else PixiObsidianElevated)
                            .border(
                                1.dp,
                                if (isSelected) PixiPureWhite else PixiBorderHairline,
                                RoundedCornerShape(3.dp)
                            )
                            .testTag("lut_filter_${cat.lowercase()}")
                            .clickable { commandBus.selectLutCategory(cat) }
                            .padding(horizontal = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = cat,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) PixiPitchBlack else PixiSecondarySilver
                        )
                    }
                }
            }

            val searchActive = showLutSearch || state.lutSearchQuery.isNotBlank()
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (searchActive) PixiPureWhite else PixiObsidianElevated)
                    .border(
                        1.dp,
                        if (searchActive) PixiPureWhite else PixiBorderStrong,
                        RoundedCornerShape(3.dp)
                    )
                    .testTag("lut_search_toggle_button")
                    .clickable {
                        if (showLutSearch) {
                            commandBus.setLutSearchQuery("")
                            showLutSearch = false
                        } else {
                            showLutSearch = true
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (searchActive) Icons.Default.Close else Icons.Default.Search,
                    contentDescription = "Search LUTs",
                    tint = if (searchActive) PixiPitchBlack else PixiPureWhite,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        if (showLutSearch) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(PixiPitchBlack)
                    .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = PixiSecondarySilver,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (state.lutSearchQuery.isEmpty()) {
                        Text(
                            text = "Search 3D LUTs by stock or look...",
                            style = MaterialTheme.typography.bodySmall,
                            color = PixiSecondarySilver,
                            maxLines = 1
                        )
                    }
                    BasicTextField(
                        value = state.lutSearchQuery,
                        onValueChange = { commandBus.setLutSearchQuery(it) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = PixiPureWhite),
                        cursorBrush = SolidColor(PixiPureWhite),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lut_search_input")
                    )
                }
            }
        }

        // Status line + Active LUT Clear option
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 5.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = state.catalogStatusMessage
                    ?: "${filteredLuts.size} / ${state.lutCatalog.size} LUTs ($builtInCount offline)",
                style = MaterialTheme.typography.labelSmall,
                color = PixiSecondarySilver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (state.activeLutId != null) {
                Text(
                    text = "CLEAR LUT",
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiPureWhite,
                    modifier = Modifier
                        .testTag("clear_active_lut_button")
                        .clickable { commandBus.clearLut() }
                        .padding(start = 8.dp, top = 2.dp, bottom = 2.dp)
                )
            }
        }

        // Instant LUT Intensity Slider whenever a 3D LUT is active
        if (state.activeLutId != null) {
            val lutLayer = state.ccLayers.firstOrNull { it.type == CCLayerType.LUT_3D }
            val lutLayerId = lutLayer?.id ?: DefaultCCLayers.ID_LUT
            val intensity = lutLayer?.param(CCParamKeys.LUT_INTENSITY, 0.85f) ?: 0.85f
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(PixiObsidianElevated)
                    .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp)
                    .testTag("lut_vault_intensity_slider")
            ) {
                MachinedTickSlider(
                    label = "LUT INTENSITY",
                    value = intensity,
                    defaultValue = 0.85f,
                    range = 0f..1f,
                    valueText = "${(intensity * 100f).toInt()}%",
                    hapticsEnabled = state.hapticsEnabled,
                    onValueChange = { v ->
                        commandBus.updateCCLayerParam(lutLayerId, CCParamKeys.LUT_INTENSITY, v)
                    }
                )
            }
        }

        // LUT List (with pinned Original bypass item at the very top)
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            item(key = "lut_none_bypass") {
                val isNoneActive = state.activeLutId == null && state.activeLutBindings.isEmpty()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (isNoneActive) PixiObsidianElevated else PixiPitchBlack)
                        .border(
                            width = 1.dp,
                            color = if (isNoneActive) PixiPureWhite else PixiBorderStrong,
                            shape = RoundedCornerShape(3.dp)
                        )
                        .testTag("lut_item_none_bypass")
                        .clickable { commandBus.clearLut() }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Original",
                            style = MaterialTheme.typography.labelLarge,
                            color = PixiPureWhite,
                            maxLines = 1
                        )
                        Text(
                            text = "No 3D LUT applied",
                            style = MaterialTheme.typography.labelSmall,
                            color = PixiSecondarySilver,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (isNoneActive) PixiPureWhite else PixiObsidianElevated)
                            .border(
                                1.dp,
                                if (isNoneActive) PixiPureWhite else PixiBorderHairline,
                                RoundedCornerShape(3.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (isNoneActive) "ACTIVE" else "BYPASS",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isNoneActive) PixiPitchBlack else PixiPureWhite
                        )
                    }
                }
            }

            items(filteredLuts, key = { it.id }) { item ->
                val isActive = state.activeLutId == item.id ||
                    state.activeLutBindings.any { it.lutId == item.id }
                LutVaultRow(
                    item = item,
                    isActive = isActive,
                    onActivate = {
                        when {
                            item.isBuiltIn -> commandBus.applyBuiltInLut(item.id, item.name)
                            item.localPath != null -> commandBus.applyLutFromFile(item.localPath, item.id, item.name)
                            else -> onDownloadLut(item)
                        }
                    },
                    onDownload = { onDownloadLut(item) },
                    onDelete = { onDeleteLut(item) }
                )
            }
        }
    }
}

@Composable
private fun LutVaultRow(
    item: LutItem,
    isActive: Boolean,
    onActivate: () -> Unit,
    onDownload: () -> Unit,
    onDelete: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(if (isActive) PixiObsidianElevated else PixiPitchBlack)
            .border(
                width = 1.dp,
                color = if (isActive) PixiPureWhite else PixiBorderHairline,
                shape = RoundedCornerShape(3.dp)
            )
            .testTag("lut_item_${item.id}")
            .clickable(onClick = onActivate)
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = PixiPureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .border(1.dp, PixiBorderHairline, RoundedCornerShape(2.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = item.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = PixiSecondarySilver
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.labelSmall,
                    color = PixiSecondarySilver,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            when {
                item.isDownloading -> {
                    Text(
                        text = "${(item.downloadProgress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = PixiPureWhite
                    )
                }

                item.isDownloaded -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isActive) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(PixiPureWhite)
                                    .padding(horizontal = 7.dp, vertical = 4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = PixiPitchBlack,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "ACTIVE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PixiPitchBlack
                                    )
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "APPLY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PixiPureWhite
                                )
                            }
                        }

                        if (!item.isBuiltIn) {
                            val delCd = stringResource(R.string.cd_delete_lut)
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .semantics(mergeDescendants = true) { contentDescription = delCd }
                                    .clickable(onClick = onDelete),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = null,
                                    tint = PixiSecondarySilver,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                else -> {
                    val dlCd = stringResource(R.string.cd_download_lut)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(PixiPureWhite)
                            .semantics(mergeDescendants = true) { contentDescription = dlCd }
                            .clickable(onClick = onDownload)
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudDownload,
                            contentDescription = null,
                            tint = PixiPitchBlack,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "DOWNLOAD",
                            style = MaterialTheme.typography.labelSmall,
                            color = PixiPitchBlack
                        )
                    }
                }
            }
        }

        if (item.isDownloading) {
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { item.downloadProgress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = PixiPureWhite,
                trackColor = PixiBorderHairline
            )
        }
    }
}
