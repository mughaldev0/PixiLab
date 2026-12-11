package com.example.pixizero.data

import android.content.Context
import com.example.pixizero.gl.CubeLutParser
import com.example.pixizero.state.LutItem
import com.example.pixizero.state.RemoteLutCatalogEntry
import com.example.pixizero.state.RemoteLutCatalogWrapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

/**
 * Direct GitHub Raw `.cube` LUT downloader & local cache manager (`context.filesDir/luts/`).
 * Ships 5 procedural built-in 3D LUTs so PIXI ZERO grades immediately offline on first launch,
 * while supporting zero-redirect OkHttp streaming downloads from any GitHub Raw `catalog.json`.
 */
class LutRepository(
    context: Context
) {
    private val lutsDir: File = File(context.filesDir, "luts").apply { mkdirs() }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun builtInLuts(): List<LutItem> = listOf(
        LutItem(
            id = CubeLutParser.BUILTIN_MONO_400,
            name = "PIXI MONO 400",
            author = "PIXI ZERO CORE",
            category = "MONOCHROME",
            description = "High-contrast Tri-X silver halide curve with subtle selenium shadow depth.",
            isBuiltIn = true,
            isDownloaded = true
        ),
        LutItem(
            id = CubeLutParser.BUILTIN_KODAK_2383,
            name = "KODAK 2383 PRINT",
            author = "PIXI ZERO CORE",
            category = "CINEMA",
            description = "Classic 35mm theatrical print stock with teal shadows and creamy highlights.",
            isBuiltIn = true,
            isDownloaded = true
        ),
        LutItem(
            id = CubeLutParser.BUILTIN_TOKYO_800T,
            name = "TOKYO NEON 800T",
            author = "PIXI ZERO CORE",
            category = "NIGHT",
            description = "Tungsten-balanced nocturnal cyan/crimson look built for street neon.",
            isBuiltIn = true,
            isDownloaded = true
        ),
        LutItem(
            id = CubeLutParser.BUILTIN_BLEACH_BYPASS,
            name = "NOIR BLEACH BYPASS",
            author = "PIXI ZERO CORE",
            category = "CINEMA",
            description = "Silver-retention desaturated high-contrast cinema grade.",
            isBuiltIn = true,
            isDownloaded = true
        ),
        LutItem(
            id = CubeLutParser.BUILTIN_DESERT_AMBER,
            name = "DESERT AMBER LOG",
            author = "PIXI ZERO CORE",
            category = "EDITORIAL",
            description = "Warm ochre highlights with gentle matte shadow roll-off.",
            isBuiltIn = true,
            isDownloaded = true
        )
    )

    fun scanLocalCubeFiles(): List<LutItem> {
        val files = lutsDir.listFiles { f -> f.isFile && f.extension.equals("cube", ignoreCase = true) }
            ?: return emptyList()
        return files.sortedBy { it.name.lowercase() }.map { file ->
            val id = file.nameWithoutExtension
            LutItem(
                id = id,
                name = id.replace('_', ' ').replace('-', ' ').uppercase(),
                author = "LOCAL VAULT",
                category = "CACHED .CUBE",
                description = "Cached in local filesDir/luts (${file.length() / 1024} KB)",
                localPath = file.absolutePath,
                isBuiltIn = false,
                isDownloaded = true
            )
        }
    }

    /**
     * Fetches a remote GitHub Raw `catalog.json` (or GitHub API folder listing of `.cube` files).
     * Parses either `[{id, name, url, ...}]`, `{"luts": [...]}`, or GitHub Contents API arrays.
     */
    suspend fun fetchRemoteCatalog(catalogUrl: String): Result<List<LutItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = catalogUrl.trim()
            require(trimmed.startsWith("https://")) { "Catalog URL must use HTTPS" }

            val request = Request.Builder()
                .url(trimmed)
                .header("Accept", "application/json")
                .header("User-Agent", "PIXI-ZERO-Android/1.0")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("HTTP ${response.code} fetching catalog")
                }
                val body = response.body?.string().orEmpty().trim()
                if (body.isEmpty()) throw IllegalStateException("Empty catalog response")

                val entries = parseCatalogPayload(body)
                entries.map { entry ->
                    val localFile = fileForLutId(entry.id)
                    LutItem(
                        id = entry.id,
                        name = entry.name.uppercase(),
                        author = entry.author.uppercase(),
                        category = entry.category.uppercase(),
                        description = entry.description.ifBlank { "Remote .cube 3D LUT" },
                        remoteUrl = entry.url,
                        localPath = if (localFile.exists()) localFile.absolutePath else null,
                        isBuiltIn = false,
                        isDownloaded = localFile.exists()
                    )
                }
            }
        }
    }

    private fun parseCatalogPayload(body: String): List<RemoteLutCatalogEntry> {
        val element = json.parseToJsonElement(body)
        if (element is JsonArray) {
            // Check if standard RemoteLutCatalogEntry list or GitHub Contents API directory listing
            val firstObj = element.firstOrNull()?.jsonObject
            if (firstObj != null && firstObj.containsKey("download_url")) {
                return element.jsonArray.mapNotNull { item ->
                    val obj = item.jsonObject
                    val fileName = obj["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val downloadUrl = obj["download_url"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    if (!fileName.endsWith(".cube", ignoreCase = true)) return@mapNotNull null
                    val cleanId = sanitizeId(fileName.removeSuffix(".cube"))
                    RemoteLutCatalogEntry(
                        id = cleanId,
                        name = fileName.removeSuffix(".cube").replace('_', ' ').replace('-', ' '),
                        author = "GITHUB RAW",
                        category = "REMOTE .CUBE",
                        url = downloadUrl,
                        description = "Direct GitHub .cube stream"
                    )
                }
            }
            return json.decodeFromString<List<RemoteLutCatalogEntry>>(body)
        }
        return json.decodeFromString<RemoteLutCatalogWrapper>(body).luts
    }

    /**
     * Streams a `.cube` file directly from GitHub Raw into `context.filesDir/luts/` with
     * linear progress reporting and validates that it parses cleanly as a 3D `.cube` LUT.
     */
    suspend fun downloadLut(
        item: LutItem,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val url = item.remoteUrl ?: throw IllegalArgumentException("No remote URL for ${item.name}")
            require(url.startsWith("https://")) { "Only HTTPS .cube downloads are permitted" }

            val targetFile = fileForLutId(item.id)
            val tempFile = File(lutsDir, "${sanitizeId(item.id)}.cube.tmp")

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "PIXI-ZERO-Android/1.0")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Download failed: HTTP ${response.code}")
                }
                val body = response.body ?: throw IllegalStateException("Empty .cube body")
                val totalBytes = body.contentLength()

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(8192)
                        var bytesRead = 0L
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            bytesRead += read
                            val progress = if (totalBytes > 0L) {
                                (bytesRead.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.98f)
                            } else {
                                // Smooth asymptotic progress when GitHub raw omits Content-Length
                                (1f - 1f / (1f + bytesRead / 180_000f)).coerceIn(0.05f, 0.95f)
                            }
                            onProgress(progress)
                        }
                        output.flush()
                    }
                }
            }

            // Verify the downloaded file is a valid 3D .cube before committing
            val validation = CubeLutParser.parseFile(tempFile, item.id)
            if (validation.isFailure) {
                tempFile.delete()
                throw validation.exceptionOrNull()
                    ?: IllegalArgumentException("Downloaded file is not a valid 3D .cube LUT")
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            onProgress(1f)
            targetFile
        }
    }

    fun deleteLocalLut(id: String): Boolean {
        val file = fileForLutId(id)
        return if (file.exists()) file.delete() else false
    }

    fun fileForLutId(id: String): File = File(lutsDir, "${sanitizeId(id)}.cube")

    private fun sanitizeId(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9_-]"), "_").take(64).ifBlank { "lut_custom" }
}
