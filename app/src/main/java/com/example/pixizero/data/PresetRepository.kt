package com.example.pixizero.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.pixizero.state.MemorySlotData
import com.example.pixizero.state.PixiFullBackup
import com.example.pixizero.state.PixiPreset
import com.example.pixizero.state.PixiPresetPack
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

data class DecodedBackupPayload(
    val presets: List<PixiPreset>,
    val memorySlots: List<MemorySlotData> = emptyList(),
    val favoritePresetIds: List<String> = emptyList(),
    val isFullBackup: Boolean = false
)

/**
 * Local Preset Persistence & Portability Engine for PIXI ZERO.
 * - Stores custom user presets as structured `.pixi.json` files inside `context.filesDir/presets/`.
 * - Ships 12 curated offline pro cinema & film stock factory presets (`FactoryPresets.all`).
 * - Supports full CRUD (Save, Overwrite, Duplicate, Rename, Delete), single + multi-preset
 *   batch pack import, Android Share Sheet `.pixi.json` export via FileProvider, and C1/C2/C3 memory slots.
 */
class PresetRepository(
    private val context: Context
) {
    private val presetsDir = File(context.filesDir, "presets").apply { mkdirs() }
    private val sharedPresetsDir = File(context.cacheDir, "shared_presets").apply { mkdirs() }
    private val memoryDir = File(context.filesDir, "memory").apply { mkdirs() }

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /**
     * Loads all user-created presets (newest first) followed by all 12 curated offline Factory Presets.
     */
    fun loadAllPresets(): List<PixiPreset> {
        val userPresets = presetsDir.listFiles { f ->
            f.isFile && (f.name.endsWith(".pixi.json", ignoreCase = true) || f.extension.equals("json", ignoreCase = true))
        }
            ?.mapNotNull { file ->
                runCatching {
                    val decoded = json.decodeFromString<PixiPreset>(file.readText())
                    if (decoded.isFactory) decoded.copy(isFactory = false) else decoded
                }.getOrNull()
            }
            ?.distinctBy { it.id }
            ?.sortedByDescending { it.createdAtEpochMs }
            .orEmpty()

        return userPresets + FactoryPresets.all
    }

    /**
     * Persists a user preset as `<safe_name>_<id6>.pixi.json` inside `filesDir/presets/`,
     * automatically removing any prior file bearing the same preset ID so Rename / Overwrite stays clean.
     */
    fun savePreset(preset: PixiPreset): Result<File> = runCatching {
        val cleanPreset = preset.copy(isFactory = false)
        deletePresetFilesById(cleanPreset.id)
        val safeName = sanitizeFileSlug(cleanPreset.name)
        val file = File(presetsDir, "${safeName}_${cleanPreset.id.take(6)}.pixi.json")
        file.writeText(encodePresetToJson(cleanPreset))
        file
    }

    /**
     * Overwrites an existing user preset in place (preserving its ID, name, and category).
     */
    fun overwritePreset(existing: PixiPreset, updated: PixiPreset): Result<PixiPreset> = runCatching {
        require(!existing.isFactory) { "Factory presets cannot be overwritten; use Duplicate & Tweak." }
        val merged = updated.copy(
            id = existing.id,
            name = existing.name,
            category = existing.category,
            isFactory = false,
            createdAtEpochMs = System.currentTimeMillis()
        )
        savePreset(merged).getOrThrow()
        merged
    }

    /**
     * Renames an existing user preset and updates its `.pixi.json` filename cleanly.
     */
    fun renamePreset(existing: PixiPreset, newName: String): Result<PixiPreset> = runCatching {
        require(!existing.isFactory) { "Factory presets cannot be renamed." }
        val trimmed = newName.trim()
        require(trimmed.isNotEmpty()) { "Preset name cannot be empty." }
        val renamed = existing.copy(name = trimmed, isFactory = false)
        savePreset(renamed).getOrThrow()
        renamed
    }

    /**
     * Duplicates any factory or user preset into a new editable user preset in `MY PRESETS`.
     */
    fun duplicatePreset(source: PixiPreset, customName: String? = null): Result<PixiPreset> = runCatching {
        val baseName = source.name.replace(Regex("^\\d{2}\\.\\s*"), "").trim()
        val finalName = customName?.trim()?.takeIf { it.isNotEmpty() } ?: "$baseName Copy"
        val copy = source.copy(
            id = "user_${UUID.randomUUID().toString().take(8)}",
            name = finalName,
            isFactory = false,
            createdAtEpochMs = System.currentTimeMillis()
        )
        savePreset(copy).getOrThrow()
        copy
    }

    /**
     * Prepares a shareable `.pixi.json` file and returns a `FileProvider` content URI
     * ready for Android's native `Intent.ACTION_SEND` Share Sheet.
     */
    fun createShareablePresetUri(preset: PixiPreset): Result<Pair<Uri, String>> = runCatching {
        val slug = sanitizeFileSlug(preset.name)
        val fileName = "$slug.pixi.json"
        val shareFile = File(sharedPresetsDir, fileName)
        shareFile.writeText(encodePresetToJson(preset.copy(isFactory = false)))
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, shareFile)
        uri to fileName
    }

    /**
     * Bundles all custom user presets into a single portable `.pixi.json` pack file
     * and returns a `FileProvider` content URI for Android Share Sheet export.
     */
    fun createShareableAllPresetsPackUri(presets: List<PixiPreset>): Result<Pair<Uri, String>> = runCatching {
        val customOnly = presets.filter { !it.isFactory }
        require(customOnly.isNotEmpty()) { "No custom presets saved yet to export." }
        val fileName = "pixi_zero_custom_presets_pack.pixi.json"
        val shareFile = File(sharedPresetsDir, fileName)
        shareFile.writeText(encodePresetPackToJson("PIXI ZERO Custom Pack", customOnly))
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, shareFile)
        uri to fileName
    }

    /**
     * Bundles all custom presets, baked multi-layer mixes, C1/C2/C3 memory slots, and starred
     * favorites into a single portable `pixi_zero_full_backup.pixi.json` file for one-tap backup.
     */
    fun createShareableFullBackupUri(
        presets: List<PixiPreset>,
        memorySlots: Map<Int, MemorySlotData>,
        favoritePresetIds: Set<String>
    ): Result<Pair<Uri, String>> = runCatching {
        val customOnly = presets.filter { !it.isFactory }
        val backup = PixiFullBackup(
            exportedAtEpochMs = System.currentTimeMillis(),
            customPresets = customOnly,
            memorySlots = memorySlots.values.sortedBy { it.slot },
            favoritePresetIds = favoritePresetIds.toList().sorted()
        )
        val fileName = "pixi_zero_full_backup.pixi.json"
        val shareFile = File(sharedPresetsDir, fileName)
        shareFile.writeText(json.encodeToString(backup))
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, shareFile)
        uri to fileName
    }

    fun encodePresetToJson(preset: PixiPreset): String = json.encodeToString(preset)

    fun encodePresetPackToJson(packName: String, presets: List<PixiPreset>): String =
        json.encodeToString(PixiPresetPack(packName = packName, presets = presets))

    /**
     * Decodes a Full Backup (`PixiFullBackup`), a `PixiPresetPack`, a JSON array, or a single `.pixi.json` preset.
     */
    fun decodeFullBackupOrPresets(rawJson: String): Result<DecodedBackupPayload> = runCatching {
        val trimmed = rawJson.trim()
        require(trimmed.isNotEmpty()) { "Backup file is empty" }
        if (trimmed.contains("pixi_zero_full_backup") || trimmed.contains("\"customPresets\"") || trimmed.contains("\"memorySlots\"")) {
            val backup = runCatching { json.decodeFromString<PixiFullBackup>(trimmed) }.getOrNull()
            if (backup != null && (backup.customPresets.isNotEmpty() || backup.memorySlots.isNotEmpty() || backup.favoritePresetIds.isNotEmpty())) {
                val now = System.currentTimeMillis()
                val normalized = backup.customPresets.mapIndexed { idx, preset ->
                    normalizeImportedPreset(preset, idx, now)
                }
                return@runCatching DecodedBackupPayload(
                    presets = normalized,
                    memorySlots = backup.memorySlots.filter { it.slot in 1..3 },
                    favoritePresetIds = backup.favoritePresetIds,
                    isFullBackup = true
                )
            }
        }
        val presets = decodePresetsFromJson(trimmed).getOrThrow()
        DecodedBackupPayload(presets = presets, isFullBackup = false)
    }

    /**
     * Decodes either a single `.pixi.json` preset, a `PixiPresetPack` (`{ "presets": [...] }`),
     * or a raw JSON array (`[ {...}, {...} ]`) for seamless single & batch community pack imports.
     */
    fun decodePresetsFromJson(rawJson: String): Result<List<PixiPreset>> = runCatching {
        val trimmed = rawJson.trim()
        require(trimmed.isNotEmpty()) { "Preset file is empty" }

        val decodedList: List<PixiPreset> = when {
            trimmed.startsWith("[") -> {
                json.decodeFromString(ListSerializer(PixiPreset.serializer()), trimmed)
            }
            trimmed.contains("\"presets\"") -> {
                val packResult = runCatching { json.decodeFromString<PixiPresetPack>(trimmed) }.getOrNull()
                if (packResult != null && packResult.presets.isNotEmpty()) {
                    packResult.presets
                } else {
                    listOf(json.decodeFromString<PixiPreset>(trimmed))
                }
            }
            else -> {
                listOf(json.decodeFromString<PixiPreset>(trimmed))
            }
        }

        require(decodedList.isNotEmpty()) { "No valid PIXI presets found in file" }

        val now = System.currentTimeMillis()
        decodedList.mapIndexed { idx, preset -> normalizeImportedPreset(preset, idx, now) }
    }

    private fun normalizeImportedPreset(preset: PixiPreset, idx: Int, now: Long): PixiPreset {
        val safeId = if (preset.id.isBlank() || preset.id.startsWith("factory_") || preset.isFactory) {
            "imp_${UUID.randomUUID().toString().take(8)}"
        } else {
            preset.id
        }
        val (sHex, mHex, hHex) = if (
            preset.previewShadowHex == 0xFF14181FL &&
            preset.previewMidtoneHex == 0xFF5A5E66L &&
            preset.previewHighlightHex == 0xFFDCD8D0L
        ) {
            FactoryPresets.derivePreviewSwatch(preset.layers, preset.activeLutId)
        } else {
            Triple(preset.previewShadowHex, preset.previewMidtoneHex, preset.previewHighlightHex)
        }
        return preset.copy(
            id = safeId,
            name = preset.name.trim().ifBlank { "Imported Look ${idx + 1}" },
            createdAtEpochMs = now + idx,
            isFactory = false,
            previewShadowHex = sHex,
            previewMidtoneHex = mHex,
            previewHighlightHex = hHex
        )
    }

    fun deletePreset(id: String): Boolean {
        if (id.startsWith("factory_")) return false
        return deletePresetFilesById(id)
    }

    private fun deletePresetFilesById(id: String): Boolean {
        var deletedAny = false
        presetsDir.listFiles()?.forEach { file ->
            val matches = runCatching {
                json.decodeFromString<PixiPreset>(file.readText()).id == id
            }.getOrDefault(false)
            if (matches && file.delete()) {
                deletedAny = true
            }
        }
        return deletedAny
    }

    private fun sanitizeFileSlug(name: String): String =
        name.lowercase()
            .replace(Regex("^\\d{2}\\.\\s*"), "")
            .replace(Regex("[^a-z0-9_-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
            .take(42)
            .ifBlank { "pixi_preset" }

    fun saveMemorySlot(data: MemorySlotData): Result<File> = runCatching {
        val file = File(memoryDir, "slot_${data.slot}.json")
        file.writeText(json.encodeToString(data))
        file
    }

    fun loadAllMemorySlots(): Map<Int, MemorySlotData> {
        val map = mutableMapOf<Int, MemorySlotData>()
        for (slot in 1..3) {
            val file = File(memoryDir, "slot_$slot.json")
            if (file.exists()) {
                runCatching { json.decodeFromString<MemorySlotData>(file.readText()) }
                    .getOrNull()
                    ?.let { map[slot] = it }
            }
        }
        return map
    }
}
