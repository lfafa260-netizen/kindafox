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

    /** Monotonic versionCode for a semver tag, e.g. 1.2.3 -> 10203. */
    fun versionCodeForSemver(semver: String): Int? {
        val (major, minor, patch) = parseSemver(semver) ?: return null
        return major * 10_000 + minor * 100 + patch
    }
}
