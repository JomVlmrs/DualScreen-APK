package com.example.plugins

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.SourceType
import com.example.data.StudioRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlin.math.max
import kotlin.math.min

data class InstalledLutProfile(
    val name: String,
    val presetId: String,
    val saturation: Float,
    val contrast: Float,
    val warmth: Float,
    val brightness: Float
)

data class InstalledObsPlugin(
    val id: String,
    val name: String,
    val version: String,
    val author: String,
    val category: String,
    val enabled: Boolean = true,
    val installedAt: Long = System.currentTimeMillis(),
    val overlayPaths: List<String> = emptyList(),
    val lutProfiles: List<InstalledLutProfile> = emptyList(),
    val importedSceneCount: Int = 0,
    val audioPresetSummary: String? = null,
    val skippedBinaryCount: Int = 0,
    val summaryText: String = ""
)

/**
 * Automatic OBS Studio .zip Plugin Manager:
 * Reads uploaded .zip archives via SAF (zero storage permissions), safely validates paths,
 * rejects executable desktop binaries (.dll/.so/.dylib/.exe/.dex/.jar), and automatically
 * installs manifests, .cube 3D LUT color grades, overlay PNG/WebP graphics, audio DSP presets,
 * and OBS Studio .json scene collections.
 */
object ObsZipPluginManager {
    private const val ROOT_DIR = "obs_plugins"
    private const val REGISTRY_FILE = "registry.json"
    private const val MAX_ENTRY_BYTES = 16L * 1024L * 1024L

    private val _plugins = MutableStateFlow<List<InstalledObsPlugin>>(emptyList())
    val plugins: StateFlow<List<InstalledObsPlugin>> = _plugins.asStateFlow()

    @Volatile
    private var loaded = false

    suspend fun ensureLoaded(context: Context) = withContext(Dispatchers.IO) {
        if (loaded) return@withContext
        _plugins.value = readRegistry(context)
        loaded = true
    }

    suspend fun installFromZipUri(
        context: Context,
        uri: Uri,
        repository: StudioRepository,
        currentConfig: ObsPluginConfig,
        onApplyConfig: suspend (ObsPluginConfig) -> Unit
    ): Result<InstalledObsPlugin> = withContext(Dispatchers.IO) {
        runCatching {
            ensureLoaded(context)
            val displayName = resolveDisplayName(context, uri)
            val baseName = displayName.substringBeforeLast('.').ifBlank { "OBS Plugin" }
            val pluginId = "obs_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
            val pluginDir = File(File(context.filesDir, ROOT_DIR), pluginId).apply { mkdirs() }
            val assetsDir = File(pluginDir, "assets").apply { mkdirs() }

            var manifestName: String? = null
            var manifestVersion = "1.0.0"
            var manifestAuthor = "OBS Community"
            var manifestCategory: String? = null
            var audioSummary: String? = null
            var updatedConfig = currentConfig
            var configChanged = false

            val overlayPaths = mutableListOf<String>()
            val lutProfiles = mutableListOf<InstalledLutProfile>()
            var importedScenesTotal = 0
            var skippedBinaries = 0
            var totalFilesProcessed = 0

            val canonicalAssets = assetsDir.canonicalPath + File.separator

            val stream = context.contentResolver.openInputStream(uri)
                ?: error("Could not open selected zip file")

            stream.use { rawIn ->
                ZipInputStream(rawIn).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            val entryName = entry.name.replace('\\', '/')
                            val fileName = entryName.substringAfterLast('/')
                            val lower = fileName.lowercase(Locale.US)

                            // Ignore macOS AppleDouble / hidden metadata files
                            if (fileName.isNotBlank() && !fileName.startsWith("._") && !entryName.contains("__MACOSX")) {
                                when {
                                    isBlockedExecutableExtension(lower) -> {
                                        skippedBinaries++
                                    }

                                    lower.endsWith(".cube") -> {
                                        val content = readLimitedText(zis)
                                        val parsed = parseCubeLut(fileName.substringBeforeLast('.'), content)
                                        lutProfiles += parsed
                                        totalFilesProcessed++
                                    }

                                    lower.endsWith(".png") || lower.endsWith(".jpg") ||
                                        lower.endsWith(".jpeg") || lower.endsWith(".webp") -> {
                                        val safeName = sanitizeFileName("${overlayPaths.size}_$fileName")
                                        val outFile = File(assetsDir, safeName)
                                        if (outFile.canonicalPath.startsWith(canonicalAssets)) {
                                            copyLimitedToFile(zis, outFile)
                                            if (outFile.length() > 0L) {
                                                overlayPaths += Uri.fromFile(outFile).toString()
                                                totalFilesProcessed++
                                            }
                                        }
                                    }

                                    lower.endsWith(".json") -> {
                                        val jsonText = readLimitedText(zis)
                                        totalFilesProcessed++
                                        if (lower == "manifest.json" || lower == "plugin.json" || lower == "dualscreen-plugin.json") {
                                            val root = runCatching { JSONObject(jsonText) }.getOrNull()
                                            if (root != null) {
                                                manifestName = root.optString("name", "").takeIf { it.isNotBlank() }
                                                manifestVersion = root.optString("version", manifestVersion).ifBlank { manifestVersion }
                                                manifestAuthor = root.optString("author", manifestAuthor).ifBlank { manifestAuthor }
                                                manifestCategory = root.optString("category", "").takeIf { it.isNotBlank() }

                                                root.optJSONObject("audio")?.let { aud ->
                                                    val hp = aud.optBoolean("voiceHighPassEnabled", updatedConfig.voiceHighPassEnabled)
                                                    val eq = aud.optBoolean("voiceClarityEqEnabled", updatedConfig.voiceClarityEqEnabled)
                                                    val duck = aud.optBoolean("storytellingAutoDuckEnabled", updatedConfig.storytellingAutoDuckEnabled)
                                                    updatedConfig = updatedConfig.copy(
                                                        voiceHighPassEnabled = hp,
                                                        voiceClarityEqEnabled = eq,
                                                        storytellingAutoDuckEnabled = duck
                                                    )
                                                    configChanged = true
                                                    audioSummary = buildList {
                                                        if (hp) add("80Hz HPF")
                                                        if (eq) add("Voice EQ")
                                                        if (duck) add("Auto-Duck")
                                                    }.joinToString(" + ").ifBlank { "Custom Audio DSP" }
                                                }

                                                root.optJSONObject("video")?.let { vid ->
                                                    val lutId = vid.optString("lutPreset", "")
                                                    val vig = vid.optDouble("vignetteStrength", updatedConfig.vignetteStrength.toDouble())
                                                        .toFloat().coerceIn(0f, 0.75f)
                                                    updatedConfig = updatedConfig.copy(
                                                        videoLutPreset = if (lutId.isNotBlank()) VideoLutPreset.fromId(lutId) else updatedConfig.videoLutPreset,
                                                        vignetteStrength = vig
                                                    )
                                                    configChanged = true
                                                }
                                            }
                                        } else {
                                            // Check if it is an OBS Studio scene collection JSON
                                            val imported = runCatching { ObsSceneCollectionCodec.importFromObsJson(jsonText) }.getOrNull()
                                            if (imported != null && imported.scenes.isNotEmpty()) {
                                                repository.importObsCollection(imported)
                                                importedScenesTotal += imported.scenes.size
                                                imported.pluginConfig?.let { pc ->
                                                    updatedConfig = pc
                                                    configChanged = true
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }

            if (totalFilesProcessed == 0 && skippedBinaries == 0) {
                pluginDir.deleteRecursively()
                error("No supported OBS assets (.json, .cube, .png, .webp) found in $displayName")
            }

            // If plugin only carried desktop binaries (.dll/.so) without portable assets, clean up empty dir cleanly
            if (totalFilesProcessed == 0 && skippedBinaries > 0) {
                pluginDir.deleteRecursively()
                error("Zip only contained desktop binaries (.dll/.so). Upload OBS .json scenes, .cube LUTs, or overlay packs.")
            }

            // Auto-apply first parsed LUT if one was bundled
            if (lutProfiles.isNotEmpty()) {
                val firstLut = lutProfiles.first()
                updatedConfig = updatedConfig.copy(
                    videoLutPreset = VideoLutPreset.fromId(firstLut.presetId)
                )
                configChanged = true
            }

            if (configChanged) {
                onApplyConfig(updatedConfig)
            }

            val category = manifestCategory ?: when {
                importedScenesTotal > 0 && overlayPaths.isNotEmpty() -> "OBS Bundle"
                importedScenesTotal > 0 -> "Scene Pack"
                lutProfiles.isNotEmpty() -> "Color LUT"
                overlayPaths.isNotEmpty() -> "Overlay Pack"
                audioSummary != null -> "Audio DSP"
                else -> "OBS Plugin"
            }

            val summaryParts = buildList {
                if (lutProfiles.isNotEmpty()) add("${lutProfiles.size} LUT${if (lutProfiles.size == 1) "" else "s"}")
                if (overlayPaths.isNotEmpty()) add("${overlayPaths.size} Overlay${if (overlayPaths.size == 1) "" else "s"}")
                if (importedScenesTotal > 0) add("$importedScenesTotal Scene${if (importedScenesTotal == 1) "" else "s"}")
                if (audioSummary != null) add(audioSummary!!)
                if (skippedBinaries > 0) add("$skippedBinaries desktop bin skipped")
            }

            val installed = InstalledObsPlugin(
                id = pluginId,
                name = manifestName ?: baseName,
                version = manifestVersion,
                author = manifestAuthor,
                category = category,
                enabled = true,
                overlayPaths = overlayPaths,
                lutProfiles = lutProfiles,
                importedSceneCount = importedScenesTotal,
                audioPresetSummary = audioSummary,
                skippedBinaryCount = skippedBinaries,
                summaryText = summaryParts.joinToString(" • ").ifBlank { "Installed & Active" }
            )

            val updatedList = listOf(installed) + _plugins.value
            _plugins.value = updatedList
            writeRegistry(context, updatedList)
            installed
        }
    }

    suspend fun toggleEnabled(context: Context, pluginId: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        ensureLoaded(context)
        val updated = _plugins.value.map {
            if (it.id == pluginId) it.copy(enabled = enabled) else it
        }
        _plugins.value = updated
        writeRegistry(context, updated)
    }

    suspend fun uninstall(context: Context, pluginId: String) = withContext(Dispatchers.IO) {
        ensureLoaded(context)
        runCatching { File(File(context.filesDir, ROOT_DIR), pluginId).deleteRecursively() }
        val updated = _plugins.value.filterNot { it.id == pluginId }
        _plugins.value = updated
        writeRegistry(context, updated)
    }

    private fun parseCubeLut(name: String, content: String): InstalledLutProfile {
        var title = name
        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        var count = 0
        var minLum = 1.0
        var maxLum = 0.0

        content.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.startsWith("TITLE", ignoreCase = true)) {
                title = line.substringAfter(' ').trim().removeSurrounding("\"").ifBlank { name }
            } else if (line.isNotEmpty() && !line.startsWith("#") && !line[0].isLetter()) {
                val parts = line.split(Regex("\\s+"))
                if (parts.size >= 3) {
                    val r = parts[0].toDoubleOrNull()
                    val g = parts[1].toDoubleOrNull()
                    val b = parts[2].toDoubleOrNull()
                    if (r != null && g != null && b != null) {
                        sumR += r
                        sumG += g
                        sumB += b
                        val lum = 0.299 * r + 0.587 * g + 0.114 * b
                        minLum = min(minLum, lum)
                        maxLum = max(maxLum, lum)
                        count++
                    }
                }
            }
        }

        val avgR = if (count > 0) (sumR / count).toFloat() else 0.5f
        val avgG = if (count > 0) (sumG / count).toFloat() else 0.5f
        val avgB = if (count > 0) (sumB / count).toFloat() else 0.5f
        val warmth = (avgR - avgB).coerceIn(-0.08f, 0.09f)
        val spread = if (count > 0) (maxLum - minLum).toFloat() else 1.0f

        val matchedPreset = when {
            warmth > 0.03f -> VideoLutPreset.CINEMATIC_WARM
            spread > 0.92f && warmth < 0f -> VideoLutPreset.STORY_NOIR
            avgG > 0.53f && avgR > 0.52f -> VideoLutPreset.CRISP_DAYLIGHT
            else -> VideoLutPreset.YOUTUBE_POP
        }

        return InstalledLutProfile(
            name = title,
            presetId = matchedPreset.id,
            saturation = matchedPreset.saturation,
            contrast = matchedPreset.contrast,
            warmth = warmth,
            brightness = matchedPreset.brightness
        )
    }

    private fun isBlockedExecutableExtension(lowerName: String): Boolean =
        lowerName.endsWith(".dll") ||
            lowerName.endsWith(".so") ||
            lowerName.endsWith(".dylib") ||
            lowerName.endsWith(".exe") ||
            lowerName.endsWith(".dex") ||
            lowerName.endsWith(".jar") ||
            lowerName.endsWith(".apk")

    private fun sanitizeFileName(raw: String): String =
        raw.replace(Regex("[^A-Za-z0-9._-]"), "_")

    private fun readLimitedText(zis: ZipInputStream): String {
        val baos = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = zis.read(buf)
            if (read <= 0) break
            total += read
            if (total > MAX_ENTRY_BYTES) break
            baos.write(buf, 0, read)
        }
        return baos.toString(Charsets.UTF_8.name())
    }

    private fun copyLimitedToFile(zis: ZipInputStream, outFile: File) {
        FileOutputStream(outFile).use { fos ->
            val buf = ByteArray(8192)
            var total = 0L
            while (true) {
                val read = zis.read(buf)
                if (read <= 0) break
                total += read
                if (total > MAX_ENTRY_BYTES) break
                fos.write(buf, 0, read)
            }
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val v = c.getString(idx)
                        if (!v.isNullOrBlank()) return v
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "obs_plugin.zip"
    }

    private fun readRegistry(context: Context): List<InstalledObsPlugin> {
        val file = File(File(context.filesDir, ROOT_DIR), REGISTRY_FILE)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val overlays = buildList {
                        val ovArr = o.optJSONArray("overlayPaths") ?: JSONArray()
                        for (j in 0 until ovArr.length()) {
                            ovArr.optString(j).takeIf { it.isNotBlank() }?.let(::add)
                        }
                    }
                    val luts = buildList {
                        val lutArr = o.optJSONArray("lutProfiles") ?: JSONArray()
                        for (j in 0 until lutArr.length()) {
                            val lo = lutArr.optJSONObject(j) ?: continue
                            add(
                                InstalledLutProfile(
                                    name = lo.optString("name", "LUT"),
                                    presetId = lo.optString("presetId", VideoLutPreset.YOUTUBE_POP.id),
                                    saturation = lo.optDouble("saturation", 1.0).toFloat(),
                                    contrast = lo.optDouble("contrast", 1.0).toFloat(),
                                    warmth = lo.optDouble("warmth", 0.0).toFloat(),
                                    brightness = lo.optDouble("brightness", 0.0).toFloat()
                                )
                            )
                        }
                    }
                    add(
                        InstalledObsPlugin(
                            id = o.getString("id"),
                            name = o.getString("name"),
                            version = o.optString("version", "1.0.0"),
                            author = o.optString("author", "OBS Community"),
                            category = o.optString("category", "OBS Plugin"),
                            enabled = o.optBoolean("enabled", true),
                            installedAt = o.optLong("installedAt", System.currentTimeMillis()),
                            overlayPaths = overlays,
                            lutProfiles = luts,
                            importedSceneCount = o.optInt("importedSceneCount", 0),
                            audioPresetSummary = o.optString("audioPresetSummary", "").takeIf { it.isNotBlank() },
                            skippedBinaryCount = o.optInt("skippedBinaryCount", 0),
                            summaryText = o.optString("summaryText", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeRegistry(context: Context, list: List<InstalledObsPlugin>) {
        val dir = File(context.filesDir, ROOT_DIR).apply { mkdirs() }
        val file = File(dir, REGISTRY_FILE)
        val arr = JSONArray()
        list.forEach { plugin ->
            val ovArr = JSONArray().apply { plugin.overlayPaths.forEach { put(it) } }
            val lutArr = JSONArray().apply {
                plugin.lutProfiles.forEach { lut ->
                    put(
                        JSONObject()
                            .put("name", lut.name)
                            .put("presetId", lut.presetId)
                            .put("saturation", lut.saturation.toDouble())
                            .put("contrast", lut.contrast.toDouble())
                            .put("warmth", lut.warmth.toDouble())
                            .put("brightness", lut.brightness.toDouble())
                    )
                }
            }
            arr.put(
                JSONObject()
                    .put("id", plugin.id)
                    .put("name", plugin.name)
                    .put("version", plugin.version)
                    .put("author", plugin.author)
                    .put("category", plugin.category)
                    .put("enabled", plugin.enabled)
                    .put("installedAt", plugin.installedAt)
                    .put("overlayPaths", ovArr)
                    .put("lutProfiles", lutArr)
                    .put("importedSceneCount", plugin.importedSceneCount)
                    .put("audioPresetSummary", plugin.audioPresetSummary ?: "")
                    .put("skippedBinaryCount", plugin.skippedBinaryCount)
                    .put("summaryText", plugin.summaryText)
            )
        }
        file.writeText(arr.toString(2))
    }
}
