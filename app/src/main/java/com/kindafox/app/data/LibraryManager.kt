package com.kindafox.app.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.kindafox.app.util.PureUtils
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.ZipFile

data class InstalledApp(
    val id: String,
    val name: String,
    /** Directory holding the extracted package, relative to the apps root (= id). */
    val dirName: String,
    /** Entry file path relative to the app directory (forward slashes), or "" when none found. */
    val entryRelative: String,
    val iconRelative: String?,
    val installedAt: Long,
    val lastPlayedAt: Long,
    val sizeBytes: Long,
    val manifestOrientation: String?,
    val manifestFullscreen: Boolean,
    val manifestFound: Boolean,
    /** Per-app overrides: "default" | "auto" | "portrait" | "landscape" / "default" | "on" | "off". */
    val overrideOrientation: String = "default",
    val overrideFullscreen: String = "default"
) {
    fun iconKey(): String = iconRelative ?: ""
}

data class ParsedManifest(
    val name: String?,
    val entryRelative: String?,
    val iconRelative: String?,
    val orientation: String?,
    val fullscreen: Boolean,
    val found: Boolean,
    val manifestDirRelative: String
)

/**
 * Owns the on-device library under internal storage:
 *   files/apps/<id>/           extracted package contents (served to the WebView)
 *   files/app-meta/<id>.json   KindaFox metadata (timestamps, per-app overrides)
 *   files/webdata/<id>/        per-app runtime working data (clearable separately)
 * All functions block; callers run them on Dispatchers.IO.
 */
class LibraryManager(context: Context) {
    private val appContext = context.applicationContext
    val appsRoot: File = File(appContext.filesDir, "apps").apply { mkdirs() }
    private val metaRoot: File = File(appContext.filesDir, "app-meta").apply { mkdirs() }
    val webDataRoot: File = File(appContext.filesDir, "webdata").apply { mkdirs() }
    val tempRoot: File = File(appContext.filesDir, "runtime-temp").apply { mkdirs() }

    fun appDir(id: String): File = File(appsRoot, id)
    fun webDataDir(id: String): File = File(webDataRoot, id).apply { mkdirs() }

    // ---------- Scanning ----------

    fun scanApps(): List<InstalledApp> {
        val dirs = appsRoot.listFiles()?.filter { it.isDirectory && !it.name.startsWith(".") } ?: return emptyList()
        return dirs.map { dir ->
            val meta = readMeta(dir.name)
            val parsed = parseManifestIn(dir)
            val entry = resolveEntryRelative(dir, parsed)
            val icon = parsed.iconRelative?.takeIf { rel -> File(dir, rel).isFile }
                ?: findFallbackIcon(dir, parsed.manifestDirRelative)
            InstalledApp(
                id = dir.name,
                name = parsed.name?.takeIf { it.isNotBlank() } ?: meta.optString("name").ifBlank { dir.name },
                dirName = dir.name,
                entryRelative = entry,
                iconRelative = icon,
                installedAt = meta.optLong("installedAt", 0L),
                lastPlayedAt = meta.optLong("lastPlayedAt", 0L),
                sizeBytes = sizeOf(dir),
                manifestOrientation = parsed.orientation,
                manifestFullscreen = parsed.fullscreen,
                manifestFound = parsed.found,
                overrideOrientation = meta.optString("overrideOrientation", "default"),
                overrideFullscreen = meta.optString("overrideFullscreen", "default")
            )
        }.sortedBy { it.name.lowercase() }
    }

    fun appById(id: String): InstalledApp? = scanApps().firstOrNull { it.id == id }

    fun countFiles(app: InstalledApp): Int {
        val dir = appDir(app.id)
        var count = 0
        dir.walkTopDown().forEach { if (it.isFile) count++ }
        return count
    }

    // ---------- Import ----------

    /**
     * Extracts [uri] (a .zip) safely into the library, parsing its Firefox OS
     * manifest.webapp (or Chromium-style manifest.json) when present.
     */
    fun importZip(uri: Uri): InstalledApp {
        val displayName = queryDisplayName(uri) ?: "application"
        val staging = File(appsRoot, ".incoming-${System.currentTimeMillis()}")
        if (staging.exists()) staging.deleteRecursively()
        staging.mkdirs()
        val tempZip = File(appContext.cacheDir, "import-${System.currentTimeMillis()}.zip")
        try {
            // Copy the picked file to a seekable temp file first: extraction below
            // uses ZipFile (central directory), because real Firefox Marketplace
            // packages rebuilt by zip.js contain STORED *directory* entries that
            // carry data-descriptor flags. Sequential readers such as Android's
            // ZipInputStream reject those ("only DEFLATED entries can have EXT
            // descriptor") and would abort the whole import at the first folder
            // entry — which made every real ffapps package fail to install.
            val inputStream = appContext.contentResolver.openInputStream(uri)
                ?: throw IOException("Could not open the selected file.")
            var copiedBytes = 0L
            inputStream.use { ins ->
                FileOutputStream(tempZip).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val readCount = ins.read(buf)
                        if (readCount < 0) break
                        out.write(buf, 0, readCount)
                        copiedBytes += readCount
                        if (copiedBytes > MAX_EXTRACTED_BYTES) {
                            throw IOException("Package is too large to import safely.")
                        }
                    }
                }
            }
            var totalBytes = 0L
            var entries = 0
            ZipFile(tempZip).use { zip ->
                val enumeration = zip.entries()
                while (enumeration.hasMoreElements()) {
                    val entry = enumeration.nextElement()
                    entries++
                    val name = PureUtils.normalizeZipEntryName(entry.name)
                    if (name.isBlank() || name.endsWith("/")) continue
                    if (!PureUtils.isSafeZipEntry(staging, name)) {
                        RuntimeLog.log("import", "Blocked unsafe zip entry: $name")
                        continue
                    }
                    if (entry.size > 0) {
                        totalBytes += entry.size
                        if (totalBytes > MAX_EXTRACTED_BYTES) {
                            throw IOException("Package is too large to import safely.")
                        }
                    }
                    val outFile = File(staging, name)
                    outFile.parentFile?.mkdirs()
                    runCatching {
                        zip.getInputStream(entry).use { ins ->
                            FileOutputStream(outFile).use { out -> ins.copyTo(out, bufferSize = 64 * 1024) }
                        }
                    }.onFailure { t ->
                        RuntimeLog.log("import", "Skipped unreadable entry $name: ${t.message}")
                        outFile.delete()
                    }
                }
            }
            if (entries == 0) throw IOException("That file is not a readable ZIP archive.")

            val parsed = parseManifestIn(staging)
            val baseName = parsed.name?.takeIf { it.isNotBlank() }
                ?: displayName.substringBeforeLast('.', displayName).replace('_', ' ')
            val id = uniqueId(PureUtils.slugify(baseName))
            val destination = File(appsRoot, id)
            if (destination.exists()) destination.deleteRecursively()
            if (!staging.renameTo(destination)) {
                staging.copyRecursively(destination, overwrite = true)
                staging.deleteRecursively()
            }
            val installed = InstalledApp(
                id = id,
                name = baseName,
                dirName = id,
                entryRelative = resolveEntryRelative(destination, parsed),
                iconRelative = parsed.iconRelative?.takeIf { rel -> File(destination, rel).isFile }
                    ?: findFallbackIcon(destination, parsed.manifestDirRelative),
                installedAt = System.currentTimeMillis(),
                lastPlayedAt = 0L,
                sizeBytes = sizeOf(destination),
                manifestOrientation = parsed.orientation,
                manifestFullscreen = parsed.fullscreen,
                manifestFound = parsed.found
            )
            writeMeta(installed)
            RuntimeLog.log("import", "Installed ${installed.id} (${installed.name}) entry=${installed.entryRelative} manifest=${parsed.found}")
            return installed
        } catch (t: Throwable) {
            staging.deleteRecursively()
            throw t
        } finally {
            runCatching { tempZip.delete() }
        }
    }

    // ---------- Mutation ----------

    fun touchLastPlayed(id: String) {
        val app = appById(id) ?: return
        writeMeta(app.copy(lastPlayedAt = System.currentTimeMillis()))
    }

    fun setOverrides(id: String, orientation: String, fullscreen: String) {
        val app = appById(id) ?: return
        writeMeta(app.copy(overrideOrientation = orientation, overrideFullscreen = fullscreen))
    }

    fun deleteApp(id: String) {
        appDir(id).deleteRecursively()
        File(webDataRoot, id).deleteRecursively()
        File(metaRoot, "$id.json").delete()
        RuntimeLog.log("library", "Uninstalled $id")
    }

    fun removeAllApps() {
        appsRoot.listFiles()?.forEach { it.deleteRecursively() }
        webDataRoot.listFiles()?.forEach { it.deleteRecursively() }
        metaRoot.listFiles()?.forEach { it.delete() }
        RuntimeLog.log("library", "Removed all applications")
    }

    fun clearAppData(id: String) {
        File(webDataRoot, id).deleteRecursively()
        File(tempRoot, id).deleteRecursively()
        RuntimeLog.log("library", "Cleared runtime data for $id")
    }

    fun clearTemporaryData() {
        tempRoot.deleteRecursively()
        tempRoot.mkdirs()
        val cacheTemp = File(appContext.cacheDir, "kindafox-temp")
        cacheTemp.deleteRecursively()
        RuntimeLog.log("library", "Cleared temporary runtime data")
    }

    fun clearRecentHistory() {
        scanApps().forEach { writeMeta(it.copy(lastPlayedAt = 0L)) }
        RuntimeLog.log("library", "Cleared recent activity history")
    }

    // ---------- Manifest parsing ----------

    fun parseManifestIn(appRootDir: File): ParsedManifest {
        val manifestFile = findManifestFile(appRootDir)
            ?: return ParsedManifest(null, null, null, null, false, false, "")
        return parseManifestFile(manifestFile, appRootDir)
    }

    private fun findManifestFile(root: File): File? {
        if (!root.exists()) return null
        val candidates = root.walkTopDown()
            .maxDepth(3)
            .filter { it.isFile && (it.name.equals("manifest.webapp", true) || it.name.equals("manifest.json", true)) }
            .toList()
        return candidates.firstOrNull { it.name.equals("manifest.webapp", true) }
            ?: candidates.firstOrNull()
    }

    fun parseManifestFile(manifestFile: File, appRootDir: File): ParsedManifest {
        // Marketplace manifests sometimes carry a UTF-8 BOM, which org.json rejects.
        val text = PureUtils.stripBom(runCatching { manifestFile.readText() }.getOrDefault(""))
        if (text.isBlank()) return ParsedManifest(null, null, null, null, false, false, "")
        val json = runCatching { JSONObject(text) }.getOrNull()
            ?: return ParsedManifest(null, null, null, null, false, false, "")
        val manifestDir = manifestFile.parentFile ?: appRootDir
        val dirRel = relativePath(appRootDir, manifestDir)

        val name = localizedString(json.opt("name"), json.optString("default_locale"))
            ?: localizedString(json.opt("short_name"), json.optString("default_locale"))
            ?: json.optJSONObject("developer")?.optString("name")?.takeIf { it.isNotBlank() }

        fun resolveRel(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            val clean = PureUtils.stripQueryAndFragment(raw.trim()).trimStart('/')
            if (clean.isBlank()) return null
            val combined = if (dirRel.isBlank()) clean else "$dirRel/$clean"
            val normalized = normalizeRelative(combined) ?: return null
            return normalized
        }

        val entryRaw = listOf("launch_path", "start_url", "url", "entrypoint", "main")
            .firstNotNullOfOrNull { key -> json.optString(key).takeIf { it.isNotBlank() } }
        val entry = resolveRel(entryRaw)

        val icon = resolveIcon(json, manifestDir, appRootDir, dirRel)
        // Firefox OS writes orientation as a string OR an array, e.g. ["portrait"].
        val orientation = listOf("orientation", "screen_orientation")
            .firstNotNullOfOrNull { key -> orientationString(json.opt(key)) }
        val fullscreen = json.optBoolean("fullscreen", false) ||
            json.optString("display").equals("fullscreen", true)

        return ParsedManifest(name, entry, icon, orientation, fullscreen, true, dirRel)
    }

    /** Reads a possibly-localized name: plain string, {"en-US": ...} object, or [string] array. */
    private fun localizedString(value: Any?, defaultLocale: String): String? {
        return when (value) {
            is String -> value.takeIf { it.isNotBlank() }
            is JSONObject -> {
                val keys = listOf(defaultLocale, "en-US", "en").filter { it.isNotBlank() }
                keys.firstNotNullOfOrNull { key -> value.optString(key).takeIf { it.isNotBlank() } }
                    ?: value.keys().asSequence()
                        .firstNotNullOfOrNull { key -> value.optString(key).takeIf { it.isNotBlank() } }
            }
            is org.json.JSONArray -> (0 until value.length())
                .firstNotNullOfOrNull { i -> value.optString(i).takeIf { it.isNotBlank() } }
            else -> null
        }
    }

    private fun orientationString(value: Any?): String? {
        return when (value) {
            is String -> value.takeIf { it.isNotBlank() }
            is org.json.JSONArray -> (0 until value.length())
                .firstNotNullOfOrNull { i -> value.optString(i).takeIf { it.isNotBlank() } }
            else -> null
        }
    }

    /**
     * Finds a usable icon inside the package when the manifest icon is missing
     * or unparsable (e.g. BOM manifests). Prefers shallow, icon/logo-named,
     * large bitmaps; skips screenshots/previews.
     */
    fun findFallbackIcon(appRootDir: File, manifestDirRelative: String): String? {
        if (!appRootDir.isDirectory) return null
        val roots = listOfNotNull(
            manifestDirRelative.takeIf { it.isNotBlank() },
            ""
        ).distinct()
        var bestRel: String? = null
        var bestScore = Int.MIN_VALUE
        for (rootRel in roots) {
            val rootDir = if (rootRel.isBlank()) appRootDir else File(appRootDir, rootRel)
            if (!rootDir.isDirectory) continue
            rootDir.walkTopDown().maxDepth(3).forEach { file ->
                if (!file.isFile) return@forEach
                val ext = file.extension.lowercase()
                if (ext !in setOf("png", "jpg", "jpeg", "webp")) return@forEach
                val rel = relativePath(appRootDir, file)
                val lower = rel.lowercase()
                if (lower.contains("screenshot") || lower.contains("preview")) return@forEach
                val name = file.name.lowercase()
                var score = 0
                if ("128" in name) score += 50
                if ("icon" in name) score += 40
                if ("logo" in name) score += 25
                if (name.startsWith("apple-touch")) score += 30
                score -= rel.count { it == '/' } * 5
                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                runCatching { android.graphics.BitmapFactory.decodeFile(file.absolutePath, bounds) }
                val area = if (bounds.outWidth > 0 && bounds.outHeight > 0) bounds.outWidth * bounds.outHeight else 0
                score += minOf(area / 4096, 20)
                if (score > bestScore) { bestScore = score; bestRel = rel }
            }
            if (bestRel != null && bestScore >= 50) break
        }
        return bestRel
    }

    private fun resolveIcon(json: JSONObject, manifestDir: File, appRootDir: File, dirRel: String): String? {
        fun resolveRel(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            val clean = PureUtils.stripQueryAndFragment(raw.trim()).trimStart('/')
            if (clean.isBlank()) return null
            val combined = if (dirRel.isBlank()) clean else "$dirRel/$clean"
            return normalizeRelative(combined)
        }
        // Firefox OS: {"icons": {"128": "icon.png", ...}}
        val iconsObject = json.optJSONObject("icons")
        if (iconsObject != null) {
            val keys = iconsObject.keys()
            val sized = mutableListOf<Pair<Int, String>>()
            while (keys.hasNext()) {
                val key = keys.next()
                val size = key.toIntOrNull() ?: 0
                val value = iconsObject.opt(key)
                val src = when (value) {
                    is String -> value
                    is JSONObject -> value.optString("src")
                    else -> ""
                }
                if (src.isNotBlank()) sized.add(size to src)
            }
            // Try sizes from largest down; some real manifests reference icon
            // files that are not shipped in the package (e.g. Cut the Rope points
            // at /fb.png), so keep the first candidate that exists on disk.
            for ((_, src) in sized.sortedByDescending { it.first }) {
                val rel = resolveRel(src) ?: continue
                if (File(appRootDir, rel).isFile) return rel
            }
            sized.sortedByDescending { it.first }.firstOrNull()?.second
                ?.let { resolveRel(it) }?.let { return it }
        }
        // Chromium: {"icons": [{"src": "...", "sizes": "192x192"}, ...]}
        val iconsArray = json.optJSONArray("icons")
        if (iconsArray != null && iconsArray.length() > 0) {
            val parsed = (0 until iconsArray.length()).mapNotNull { i ->
                val obj = iconsArray.optJSONObject(i) ?: return@mapNotNull null
                val src = obj.optString("src").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val size = obj.optString("sizes").substringBefore('x').toIntOrNull() ?: 0
                size to src
            }
            for ((_, src) in parsed.sortedByDescending { it.first }) {
                val rel = resolveRel(src) ?: continue
                if (File(appRootDir, rel).isFile) return rel
            }
            resolveRel(parsed.sortedByDescending { it.first }.firstOrNull()?.second)?.let { return it }
        }
        resolveRel(json.optString("icon").takeIf { it.isNotBlank() })?.let { return it }
        // Common fallbacks shipped by many Firefox OS packages.
        for (fallback in listOf("icon.png", "icons/icon.png", "icon-128.png", "apple-touch-icon.png")) {
            val rel = if (dirRel.isBlank()) fallback else "$dirRel/$fallback"
            if (File(appRootDir, rel).isFile) return rel
            if (File(manifestDir, fallback).isFile) return rel
        }
        return null
    }

    fun resolveEntryRelative(appRootDir: File, parsed: ParsedManifest): String {
        parsed.entryRelative?.let { rel ->
            if (File(appRootDir, rel).isFile) return rel
        }
        if (parsed.manifestDirRelative.isNotBlank()) {
            val inManifestDir = "${parsed.manifestDirRelative}/index.html"
            if (File(appRootDir, inManifestDir).isFile) return inManifestDir
        }
        if (File(appRootDir, "index.html").isFile) return "index.html"
        // Shallow search for an index.html, preferring shallower paths.
        val found = appRootDir.walkTopDown()
            .maxDepth(3)
            .filter { it.isFile && it.name.equals("index.html", true) }
            .minByOrNull { relativePath(appRootDir, it.parentFile ?: appRootDir).count { c -> c == '/' } }
        if (found != null) return relativePath(appRootDir, found)
        // Last resort: first HTML file near the top.
        val html = appRootDir.walkTopDown()
            .maxDepth(2)
            .filter { it.isFile && it.extension.equals("html", true) }
            .firstOrNull()
        return html?.let { relativePath(appRootDir, it) } ?: ""
    }

    // ---------- Helpers ----------

    private fun relativePath(root: File, file: File): String {
        val rootPath = root.canonicalPath
        var path = file.canonicalPath
        if (path.startsWith(rootPath)) path = path.substring(rootPath.length).trimStart('/', '\\')
        return path.replace('\\', '/')
    }

    /** Collapses "." and ".." segments; returns null if the path would escape the app root. */
    private fun normalizeRelative(path: String): String? {
        val parts = mutableListOf<String>()
        for (segment in path.replace('\\', '/').split('/')) {
            when (segment) {
                "", "." -> Unit
                ".." -> {
                    if (parts.isEmpty()) return null
                    parts.removeAt(parts.lastIndex)
                }
                else -> parts.add(segment)
            }
        }
        return parts.joinToString("/").takeIf { it.isNotBlank() }
    }

    private fun uniqueId(base: String): String {
        var candidate = base
        var suffix = 2
        while (File(appsRoot, candidate).exists()) {
            candidate = "$base-${suffix++}"
        }
        return candidate
    }

    private fun sizeOf(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        var total = 0L
        file.walkTopDown().forEach { if (it.isFile) total += it.length() }
        return total
    }

    private fun metaFile(id: String): File = File(metaRoot, "$id.json")

    private fun readMeta(id: String): JSONObject {
        val file = metaFile(id)
        if (!file.isFile) return JSONObject()
        return runCatching { JSONObject(file.readText()) }.getOrDefault(JSONObject())
    }

    private fun writeMeta(app: InstalledApp) {
        val json = JSONObject().apply {
            put("name", app.name)
            put("installedAt", app.installedAt)
            put("lastPlayedAt", app.lastPlayedAt)
            put("overrideOrientation", app.overrideOrientation)
            put("overrideFullscreen", app.overrideFullscreen)
        }
        runCatching { metaFile(app.id).writeText(json.toString()) }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }

    companion object {
        private const val MAX_EXTRACTED_BYTES = 1024L * 1024 * 1024
    }
}
