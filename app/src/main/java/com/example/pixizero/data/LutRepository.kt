package com.example.pixizero.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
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
 * Direct GitHub Raw `.cube` LUT downloader, local `.cube` importer & cache manager (`context.filesDir/luts/`).
 * - Attaches explicit `User-Agent: PIXI-ZERO-Android/1.0` & `Accept: * / *` headers on every request
 *   and redirect so GitHub Raw downloads never fail with HTTP 403.
 * - Automatically normalizes `github.com/.../blob/...` URLs into `raw.githubusercontent.com/...`.
 * - Supports offline local `.cube` import via Storage Access Framework (`OpenDocument`).
 */
class LutRepository(
    private val context: Context
) {
    private val lutsDir: File = File(context.filesDir, "luts").apply { mkdirs() }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .addInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header("User-Agent", "PIXI-ZERO-Android/1.0")
                .header("Accept", "*/*")
                .build()
            chain.proceed(req)
        }
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun builtInLuts(): List<LutItem> = listOf(
        // Film (8)
        LutItem(
            id = CubeLutParser.BUILTIN_TOKYO_800T,
            name = "Cinestill 800T",
            author = "Pixi Zero",
            category = "Film",
            description = "Tungsten night emulsion with cool cyan shadows and warm halation highlights.",
            isBuiltIn = true,
            isDownloaded = true
        ),
        LutItem(
            id = CubeLutParser.BUILTIN_PORTRA_WARM,
            name = "Kodak Portra Warm",
            author = "Pixi Zero",
            category = "Film",
            description = "Golden skin-tone warmth with airy highlights and creamy lifted shadows.",
            isBuiltIn = true,
            isDownloaded = true
        ),
        LutItem(
            id = CubeLutParser.BUILTIN_VELVIA_50,
            name = "Fuji Velvia 50",
            author = "Pixi Zero",
            category = "Film",
            description = "High-chroma reversal slide film with vivid foliage greens and deep skies.",
            isBuiltIn = true,
            isDownloaded = true
        ),
        LutItem(
            id = CubeLutParser.BUILTIN_KODAK_GOLD_200,
            name = "Kodak Gold 200",
            author = "Pixi Zero",
            category = "Film",
            description = "Nostalgic sunlit consumer negative with amber midtones and lively reds.",
            isBuiltIn = true,
            isDownloaded = true
        ),
        LutItem(
            id = CubeLutParser.BUILTIN_EKTAR_100,
            name = "Kodak Ektar 100",
            author = "Pixi Zero",
            category = "Film",
            description = "Ultra-fine grain negative with punchy saturation and deep cyan blues.",
            isBuiltIn = true,
            isDownloaded = true
        ),
        LutItem(
            id = CubeLutParser.BUILTIN_SUPERIA_400,
            name = "Fuji Superia 400",
            author = "Pixi Zero",
            category = "Film",
            description = "Street-ready color negative with signature jade shadows and crisp contrast.",
            isBuiltIn = true,
            isDownloaded = true
        ),
        LutItem(
            id = CubeLutParser.BUILTIN_CINESTILL_50D,
            name = "Cinestill 50D",
            author = "Pixi Zero",
            category = "Film",
            description = "Daylight-balanced motion picture stock with fine latitude and warm skin tones.",
            isBuiltIn = true,
            isDownloaded = true
        ),
        LutItem(
            id = CubeLutParser.BUILTIN_LOMO_800,
            name = "Lomography 800",
            author = "Pixi Zero",
            category = "Film",
            description = "Expressive cross-processed color shift with magenta highlights and lush blues.",
            isBuiltIn = true,
            isDownloaded = true
        ),
        // Cinema (8)
        LutItem(
            id = CubeLutParser.BUILTIN_KODAK_2383,
            name = "Kodak 2383 Print",
            author = "Pixi Zero",
            category = "Cinema",
            description = "Theatrical print film emulation with deep teal shadows and warm amber highlights.",
            isBuiltIn = true,
            isDownloaded = true
        ),
        LutItem(
            id = CubeLutParser.BUILTIN_BLEACH_BYPASS,
            name = "Bleach Bypass",
            author = "Pixi Zero",
            category = "Cinema",
            description = "Silver-retention lab process with steely desaturated highlights and heavy blacks.",
            isBuiltIn = true,
            isDownloaded = true
        ),
        LutItem(
            id = CubeLutParser.BUILTIN_DESERT_AMBER,
            name = "Dune Desert Amber",
            author = "Pixi Zero",
            category = "Cinema",
            description = "Sun-baked ochre midtones, muted matte shadows, and dry sand-grade contrast.",
            isBuiltIn = true,
            isDownloaded = true
        ),
        LutItem(
            id = CubeLutParser.BUILTIN_FUJI_ETERNA,
            name = "Fuji Eterna 250D",
            author = "Pixi Zero",
            category = "Cinema",
            description = "Soft documentary cinema stock with gentle rolloff and muted natural greens.",
            isBuiltIn = true,
            isDownloaded = true
        ),
        LutItem(
            id = CubeLutParser.BUILTIN_ARRI_709,
            name = "ARRI LogC to 709",
            author = "Pixi Zero",
            category = "Cinema",
            description = "Clean Rec.709 broadcast transform with filmic highlight shoulder compression.",
            isBuiltIn = true,
            isDownloaded = true
        ),
        LutItem(
            id = CubeLutParser.BUILTIN_OPPENHEIMER_IMAX,
            name = "Oppenheimer IMAX",
            author = "Pixi Zero",
            category = "Cinema",
            description = "Large-format 65mm density with rich bronze highlights and cool charcoal shadows.",
            isBuiltIn = true,
            isDownloaded = true
        ),
        LutItem(
            id = CubeLutParser.BUILTIN_FINCHER_STEEL,
            name = "Fincher Cold Steel",
            author = "Pixi Zero",
            category = "Cinema",
            description = "Clinical cyan-slate shadows with muted tungsten highlights and tight contrast.",
            isBuiltIn = true,
            isDownloaded = true
        ),
        LutItem(
            id = CubeLutParser.BUILTIN_JOKER_EMERALD,
            name = "Emerald Shadow",
            author = "Pixi Zero",
            category = "Cinema",
            description = "Dramatic deep emerald shadow cast paired with warm sodium skin highlights.",
            isBuiltIn = true,
            isDownloaded = true
        ),
        // Monochrome (4)
        LutItem(
            id = CubeLutParser.BUILTIN_MONO_400,
            name = "Ilford Mono 400",
            author = "Pixi Zero",
            category = "Monochrome",
            description = "Classic silver-gelatin monochrome curve with rich blacks and luminous highlights.",
            isBuiltIn = true,
            isDownloaded = true
        ),
        LutItem(
            id = CubeLutParser.BUILTIN_SEPIA_PLATINUM,
            name = "Platinum Sepia",
            author = "Pixi Zero",
            category = "Monochrome",
            description = "Warm archival platinum-palladium monochrome with delicate shadow separation.",
            isBuiltIn = true,
            isDownloaded = true
        ),
        LutItem(
            id = CubeLutParser.BUILTIN_TRIX_400,
            name = "Tri-X 400 Classic",
            author = "Pixi Zero",
            category = "Monochrome",
            description = "Punchy photojournalism B&W with deep shadow bite and crisp midtone separation.",
            isBuiltIn = true,
            isDownloaded = true
        ),
        LutItem(
            id = CubeLutParser.BUILTIN_INFRARED_BW,
            name = "Infrared Foliage",
            author = "Pixi Zero",
            category = "Monochrome",
            description = "Wood-effect infrared monochrome turning skies dark obsidian and greens bright snow.",
            isBuiltIn = true,
            isDownloaded = true
        ),
        // Creative (4)
        LutItem(
            id = CubeLutParser.BUILTIN_NORDIC_FJORD,
            name = "Nordic Fjord Teal",
            author = "Pixi Zero",
            category = "Creative",
            description = "Moody Scandinavian steel-blue shadow wash with crisp frost highlights.",
            isBuiltIn = true,
            isDownloaded = true
        ),
        LutItem(
            id = CubeLutParser.BUILTIN_VAPORWAVE,
            name = "Vaporwave Neon",
            author = "Pixi Zero",
            category = "Creative",
            description = "Cyberpunk violet-blue shadow cast with electric magenta and cyan highlights.",
            isBuiltIn = true,
            isDownloaded = true
        ),
        LutItem(
            id = CubeLutParser.BUILTIN_WES_PASTEL,
            name = "Wes Pastel Warm",
            author = "Pixi Zero",
            category = "Creative",
            description = "Storybook pastel warmth with sunlit yellow highlights and soft rose midtones.",
            isBuiltIn = true,
            isDownloaded = true
        ),
        LutItem(
            id = CubeLutParser.BUILTIN_COBALT_NIGHT,
            name = "Deep Cobalt Night",
            author = "Pixi Zero",
            category = "Creative",
            description = "Nocturnal cobalt-indigo shadow depth preserving clean neutral specular lights.",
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
                category = "LOCAL .CUBE",
                description = "Cached in local filesDir/luts (${(file.length() / 1024L).coerceAtLeast(1L)} KB)",
                localPath = file.absolutePath,
                isBuiltIn = false,
                isDownloaded = true
            )
        }
    }

    /**
     * Imports a user-selected local `.cube` file from Android Storage Access Framework (`OpenDocument`),
     * validates it with [CubeLutParser], and persists it into `context.filesDir/luts/`.
     */
    suspend fun importLocalCubeFromUri(uri: Uri): Result<LutItem> = withContext(Dispatchers.IO) {
        runCatching {
            val rawFileName = resolveDisplayName(uri) ?: "imported_lut.cube"
            val baseName = rawFileName.substringBeforeLast('.').ifBlank { "imported_lut" }
            val safeId = sanitizeId("local_$baseName")
            val targetFile = fileForLutId(safeId)
            val tempFile = File(lutsDir, "$safeId.cube.tmp")

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                    output.flush()
                }
            } ?: error("Unable to open selected .cube file")

            val validation = CubeLutParser.parseFile(tempFile, safeId)
            if (validation.isFailure) {
                tempFile.delete()
                throw validation.exceptionOrNull()
                    ?: IllegalArgumentException("Selected file is not a valid 3D .cube LUT")
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }

            LutItem(
                id = safeId,
                name = baseName.replace('_', ' ').replace('-', ' ').uppercase(),
                author = "IMPORTED",
                category = "LOCAL .CUBE",
                description = "Imported .cube LUT (${(targetFile.length() / 1024L).coerceAtLeast(1L)} KB)",
                localPath = targetFile.absolutePath,
                isBuiltIn = false,
                isDownloaded = true
            )
        }
    }

    /**
     * Fetches a remote GitHub Raw `catalog.json` (or GitHub Contents API folder listing of `.cube` files,
     * or even a direct single `.cube` raw URL).
     */
    suspend fun fetchRemoteCatalog(catalogUrl: String): Result<List<LutItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedUrl = normalizeGitHubRawUrl(catalogUrl.trim())
            require(normalizedUrl.startsWith("https://")) { "Catalog URL must use HTTPS" }

            // Allow pasting a direct `.cube` raw URL straight into the bar!
            if (normalizedUrl.endsWith(".cube", ignoreCase = true)) {
                val fileName = normalizedUrl.substringAfterLast('/').substringBefore('?')
                val baseName = fileName.removeSuffix(".cube").ifBlank { "github_lut" }
                val id = sanitizeId(baseName)
                val localFile = fileForLutId(id)
                return@runCatching listOf(
                    LutItem(
                        id = id,
                        name = baseName.replace('_', ' ').replace('-', ' ').uppercase(),
                        author = "GITHUB RAW",
                        category = "DIRECT .CUBE",
                        description = "Direct raw.githubusercontent.com .cube stream",
                        remoteUrl = normalizedUrl,
                        localPath = if (localFile.exists()) localFile.absolutePath else null,
                        isBuiltIn = false,
                        isDownloaded = localFile.exists()
                    )
                )
            }

            val request = Request.Builder()
                .url(normalizedUrl)
                .header("Accept", "*/*")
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
                    val rawUrl = normalizeGitHubRawUrl(entry.url)
                    val localFile = fileForLutId(entry.id)
                    LutItem(
                        id = entry.id,
                        name = entry.name.uppercase(),
                        author = entry.author.uppercase(),
                        category = entry.category.uppercase(),
                        description = entry.description.ifBlank { "Remote .cube 3D LUT" },
                        remoteUrl = rawUrl,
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
            val rawUrl = item.remoteUrl?.let(::normalizeGitHubRawUrl)
                ?: throw IllegalArgumentException("No remote URL for ${item.name}")
            require(rawUrl.startsWith("https://")) { "Only HTTPS .cube downloads are permitted" }

            val targetFile = fileForLutId(item.id)
            val tempFile = File(lutsDir, "${sanitizeId(item.id)}.cube.tmp")

            val request = Request.Builder()
                .url(rawUrl)
                .header("User-Agent", "PIXI-ZERO-Android/1.0")
                .header("Accept", "*/*")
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

    private fun normalizeGitHubRawUrl(url: String): String {
        val trimmed = url.trim()
        // Convert https://github.com/<owner>/<repo>/blob/<branch>/<path> to raw.githubusercontent.com
        val blobRegex = Regex("^https://github\\.com/([^/]+)/([^/]+)/blob/(.+)$")
        val match = blobRegex.matchEntire(trimmed)
        return if (match != null) {
            "https://raw.githubusercontent.com/${match.groupValues[1]}/${match.groupValues[2]}/${match.groupValues[3]}"
        } else {
            trimmed
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) return cursor.getString(idx)
                    }
                }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun sanitizeId(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9_-]"), "_").take(64).ifBlank { "lut_custom" }
}
