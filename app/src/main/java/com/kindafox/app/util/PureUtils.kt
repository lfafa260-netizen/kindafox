package com.kindafox.app.util

import java.io.File
import java.util.Locale

/** Pure helpers (no Android APIs) so they can be unit-tested on the JVM. */
object PureUtils {

    /** Filesystem-safe slug for an app id, e.g. "My Cool Game!" -> "my-cool-game". */
    fun slugify(value: String): String {
        val slug = value
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(48)
            .trim('-')
        return slug.ifBlank { "app" }
    }

    /** True when [entryName] extracted under [destinationRoot] cannot escape the root (zip-slip guard). */
    fun isSafeZipEntry(destinationRoot: File, entryName: String): Boolean {
        val root = destinationRoot.canonicalFile
        val target = File(root, entryName.replace('\\', '/')).canonicalFile
        val rootPath = root.path
        return target.path == rootPath || target.path.startsWith(rootPath + File.separator)
    }

    /** Zip entry names on some archives use backslashes; normalise for the filesystem. */
    fun normalizeZipEntryName(name: String): String = name.replace('\\', '/').trimStart('/')

    /** Strip query/fragment from a manifest path/URL so it can be resolved to a file. */
    fun stripQueryAndFragment(path: String): String =
        path.substringBefore('#').substringBefore('?')

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unitIndex = -1
        while (value >= 1024.0 && unitIndex < units.lastIndex) {
            value /= 1024.0
            unitIndex++
        }
        return String.format(Locale.US, "%.1f %s", value, units[unitIndex])
    }

    /** Parse "v1.2.3" / "1.2.3" into (major, minor, patch), or null when not semver-ish. */
    fun parseSemver(raw: String): Triple<Int, Int, Int>? {
        val cleaned = raw.trim().removePrefix("v").substringBefore('-').substringBefore('+')
        val parts = cleaned.split('.')
        if (parts.size != 3) return null
        val nums = parts.mapNotNull { it.toIntOrNull() }
        if (nums.size != 3 || nums.any { it < 0 }) return null
        return Triple(nums[0], nums[1], nums[2])
    }

    fun isNewerVersion(candidate: String, current: String): Boolean {
        val a = parseSemver(candidate) ?: return false
        val b = parseSemver(current) ?: return false
        return when {
            a.first != b.first -> a.first > b.first
            a.second != b.second -> a.second > b.second
            else -> a.third > b.third
        }
    }

    /** Strip a leading UTF-8 BOM, which breaks org.json parsing of marketplace manifests. */
    fun stripBom(text: String): String = text.trimStart('\uFEFF')

    /** MIME type by file extension, used when serving packaged apps over a local https origin. */
    fun mimeTypeForPath(path: String): String {
        val ext = path.substringAfterLast('.', "").lowercase(Locale.US)
        return when (ext) {
            "html", "htm" -> "text/html"
            "js", "mjs" -> "text/javascript"
            "css" -> "text/css"
            "json", "map" -> "application/json"
            "webapp" -> "application/x-web-app-manifest+json"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "gif" -> "image/gif"
            "svg" -> "image/svg+xml"
            "webp" -> "image/webp"
            "ico" -> "image/x-icon"
            "bmp" -> "image/bmp"
            "avif" -> "image/avif"
            "woff" -> "font/woff"
            "woff2" -> "font/woff2"
            "ttf" -> "font/ttf"
            "otf" -> "font/otf"
            "eot" -> "application/vnd.ms-fontobject"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "ogg", "oga" -> "audio/ogg"
            "opus" -> "audio/opus"
            "m4a" -> "audio/mp4"
            "flac" -> "audio/flac"
            "mp4", "m4v" -> "video/mp4"
            "webm" -> "video/webm"
            "ogv" -> "video/ogg"
            "wasm" -> "application/wasm"
            "txt", "md" -> "text/plain"
            "xml" -> "text/xml"
            else -> "application/octet-stream"
        }
    }

    fun isTextMime(mimeType: String): Boolean =
        mimeType.startsWith("text/") || mimeType.contains("javascript") ||
            mimeType.contains("json") || mimeType == "image/svg+xml" || mimeType == "application/wasm"

    /**
     * Parses a single HTTP Range header ("bytes=start-end", "bytes=start-" or
     * suffix "bytes=-n") against [fileLength]. Returns null for absent,
     * malformed, multi-range or unsatisfiable headers (serve the full file).
     */
    fun parseByteRange(header: String?, fileLength: Long): LongRange? {
        if (header.isNullOrBlank() || fileLength <= 0) return null
        val spec = header.trim().removePrefix("bytes=").trim()
        if (spec.contains(',')) return null
        val dash = spec.indexOf('-')
        if (dash < 0) return null
        val startPart = spec.substring(0, dash).trim()
        val endPart = spec.substring(dash + 1).trim()
        return if (startPart.isEmpty()) {
            val suffix = endPart.toLongOrNull() ?: return null
            if (suffix <= 0) null else maxOf(0L, fileLength - suffix)..(fileLength - 1)
        } else {
            val start = startPart.toLongOrNull() ?: return null
            if (start < 0 || start >= fileLength) return null
            val end = endPart.toLongOrNull() ?: (fileLength - 1)
            if (end < start) return null
            start..minOf(end, fileLength - 1)
        }
    }

    /** Monotonic versionCode for a semver tag, e.g. 1.2.3 -> 10203. */
    fun versionCodeForSemver(semver: String): Int? {
        val (major, minor, patch) = parseSemver(semver) ?: return null
        return major * 10_000 + minor * 100 + patch
    }
}
