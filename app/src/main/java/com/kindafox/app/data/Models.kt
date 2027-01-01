package com.kindafox.app.data

import android.content.Context
import android.content.SharedPreferences
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class OrientationChoice { AUTO, PORTRAIT, LANDSCAPE, SENSOR }

enum class FullscreenBehavior { NEVER, FOLLOW_MANIFEST, ALWAYS }

enum class ViewportScaling { FIT, ORIGINAL, LARGE }

/** Emulator-style display post-processing presets applied as CSS/SVG-style filters. */
enum class DisplayFx { OFF, CRT, PIXEL_SHARP, VIVID, GAMEBOY }

enum class HardwareAcceleration { AUTO, ON, OFF }

enum class AudioPlayback { REQUIRE_GESTURE, ALLOW_AUTOPLAY, BLOCK }

enum class PhysicalKeyboard { AUTO, CAPTURE, PASS_THROUGH }

enum class BackBehavior { MENU, EXIT, HISTORY }

enum class DefaultLaunch { HOME, LAST_APP, RECENT_APP }

/**
 * Every KindaFox setting. Defaults live here and in [SettingsStore]; the UI has no
 * decorative toggles — each field is read by MainActivity or RuntimeActivity.
 */
data class KindaSettings(
    // General
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    /** "system", "en" or "in" (Indonesian). Applied via attachBaseContext + recreate. */
    val language: String = "system",
    val defaultLaunch: DefaultLaunch = DefaultLaunch.HOME,
    val confirmBeforeUninstall: Boolean = true,
    val showRecentlyPlayed: Boolean = true,
    // Runtime
    val defaultOrientation: OrientationChoice = OrientationChoice.AUTO,
    val fullscreenBehavior: FullscreenBehavior = FullscreenBehavior.FOLLOW_MANIFEST,
    val showStatusBar: Boolean = false,
    val showNavigationBar: Boolean = true,
    val zoomSupport: Boolean = true,
    val viewportScaling: ViewportScaling = ViewportScaling.FIT,
    val displayFx: DisplayFx = DisplayFx.OFF,
    val stretchCanvas: Boolean = false,
    val showFps: Boolean = false,
    val hardwareAcceleration: HardwareAcceleration = HardwareAcceleration.AUTO,
    val audioPlayback: AudioPlayback = AudioPlayback.REQUIRE_GESTURE,
    val vibrationSupport: Boolean = true,
    val javaScriptEnabled: Boolean = true,
    val runtimeDebugging: Boolean = false,
    val compatibilityMaster: Boolean = true,
    // Input
    val touchscreenInput: Boolean = true,
    val keyboardInput: Boolean = true,
    val physicalKeyboard: PhysicalKeyboard = PhysicalKeyboard.AUTO,
    val backBehavior: BackBehavior = BackBehavior.MENU,
    val tapHighlight: Boolean = true,
    val virtualControls: Boolean = false,
    // Storage & applications
    val showAppCount: Boolean = true,
    val showStorageUsage: Boolean = true,
    // Compatibility shims
    val shimMozApps: Boolean = true,
    val shimOrientationLock: Boolean = true,
    val shimWakeLock: Boolean = true,
    val shimGamepad: Boolean = true,
    // Advanced
    val developerDiagnostics: Boolean = false,
    val webViewDebugging: Boolean = false
) {
    val effectiveDebugging: Boolean get() = runtimeDebugging || webViewDebugging
}

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): KindaSettings {
        val d = KindaSettings()
        fun bool(key: String, def: Boolean) = prefs.getBoolean(key, def)
        fun <E : Enum<E>> enum(key: String, def: E, values: Array<E>): E {
            val raw = prefs.getString(key, def.name) ?: def.name
            return values.firstOrNull { it.name == raw } ?: def
        }
        return KindaSettings(
            themeMode = enum("themeMode", d.themeMode, ThemeMode.values()),
            dynamicColor = bool("dynamicColor", d.dynamicColor),
            language = prefs.getString("language", d.language) ?: d.language,
            defaultLaunch = enum("defaultLaunch", d.defaultLaunch, DefaultLaunch.values()),
            confirmBeforeUninstall = bool("confirmBeforeUninstall", d.confirmBeforeUninstall),
            showRecentlyPlayed = bool("showRecentlyPlayed", d.showRecentlyPlayed),
            defaultOrientation = enum("defaultOrientation", d.defaultOrientation, OrientationChoice.values()),
            fullscreenBehavior = enum("fullscreenBehavior", d.fullscreenBehavior, FullscreenBehavior.values()),
            showStatusBar = bool("showStatusBar", d.showStatusBar),
            showNavigationBar = bool("showNavigationBar", d.showNavigationBar),
            zoomSupport = bool("zoomSupport", d.zoomSupport),
            viewportScaling = enum("viewportScaling", d.viewportScaling, ViewportScaling.values()),
            displayFx = enum("displayFx", d.displayFx, DisplayFx.values()),
            stretchCanvas = bool("stretchCanvas", d.stretchCanvas),
            showFps = bool("showFps", d.showFps),
            hardwareAcceleration = enum("hardwareAcceleration", d.hardwareAcceleration, HardwareAcceleration.values()),
            audioPlayback = boolToAudio(prefs.getString("audioPlayback", null), d.audioPlayback),
            vibrationSupport = bool("vibrationSupport", d.vibrationSupport),
            javaScriptEnabled = bool("javaScriptEnabled", d.javaScriptEnabled),
            runtimeDebugging = bool("runtimeDebugging", d.runtimeDebugging),
            compatibilityMaster = bool("compatibilityMaster", d.compatibilityMaster),
            touchscreenInput = bool("touchscreenInput", d.touchscreenInput),
            keyboardInput = bool("keyboardInput", d.keyboardInput),
            physicalKeyboard = enum("physicalKeyboard", d.physicalKeyboard, PhysicalKeyboard.values()),
            backBehavior = enum("backBehavior", d.backBehavior, BackBehavior.values()),
            tapHighlight = bool("tapHighlight", d.tapHighlight),
            virtualControls = bool("virtualControls", d.virtualControls),
            showAppCount = bool("showAppCount", d.showAppCount),
            showStorageUsage = bool("showStorageUsage", d.showStorageUsage),
            shimMozApps = bool("shimMozApps", d.shimMozApps),
            shimOrientationLock = bool("shimOrientationLock", d.shimOrientationLock),
            shimWakeLock = bool("shimWakeLock", d.shimWakeLock),
            shimGamepad = bool("shimGamepad", d.shimGamepad),
            developerDiagnostics = bool("developerDiagnostics", d.developerDiagnostics),
            webViewDebugging = bool("webViewDebugging", d.webViewDebugging)
        )
    }

    private fun boolToAudio(raw: String?, def: AudioPlayback): AudioPlayback =
        try {
            if (raw == null) def else enumValueOf<AudioPlayback>(raw)
        } catch (_: IllegalArgumentException) {
            def
        }

    fun save(settings: KindaSettings) {
        prefs.edit().apply {
            putString("themeMode", settings.themeMode.name)
            putBoolean("dynamicColor", settings.dynamicColor)
            putString("language", settings.language)
            putString("defaultLaunch", settings.defaultLaunch.name)
            putBoolean("confirmBeforeUninstall", settings.confirmBeforeUninstall)
            putBoolean("showRecentlyPlayed", settings.showRecentlyPlayed)
            putString("defaultOrientation", settings.defaultOrientation.name)
            putString("fullscreenBehavior", settings.fullscreenBehavior.name)
            putBoolean("showStatusBar", settings.showStatusBar)
            putBoolean("showNavigationBar", settings.showNavigationBar)
            putBoolean("zoomSupport", settings.zoomSupport)
            putString("viewportScaling", settings.viewportScaling.name)
            putString("displayFx", settings.displayFx.name)
            putBoolean("stretchCanvas", settings.stretchCanvas)
            putBoolean("showFps", settings.showFps)
            putString("hardwareAcceleration", settings.hardwareAcceleration.name)
            putString("audioPlayback", settings.audioPlayback.name)
            putBoolean("vibrationSupport", settings.vibrationSupport)
            putBoolean("javaScriptEnabled", settings.javaScriptEnabled)
            putBoolean("runtimeDebugging", settings.runtimeDebugging)
            putBoolean("compatibilityMaster", settings.compatibilityMaster)
            putBoolean("touchscreenInput", settings.touchscreenInput)
            putBoolean("keyboardInput", settings.keyboardInput)
            putString("physicalKeyboard", settings.physicalKeyboard.name)
            putString("backBehavior", settings.backBehavior.name)
            putBoolean("tapHighlight", settings.tapHighlight)
            putBoolean("virtualControls", settings.virtualControls)
            putBoolean("showAppCount", settings.showAppCount)
            putBoolean("showStorageUsage", settings.showStorageUsage)
            putBoolean("shimMozApps", settings.shimMozApps)
            putBoolean("shimOrientationLock", settings.shimOrientationLock)
            putBoolean("shimWakeLock", settings.shimWakeLock)
            putBoolean("shimGamepad", settings.shimGamepad)
            putBoolean("developerDiagnostics", settings.developerDiagnostics)
            putBoolean("webViewDebugging", settings.webViewDebugging)
        }.apply()
    }

    fun resetToDefaults() {
        prefs.edit().clear().apply()
    }

    companion object {
        const val PREFS_NAME = "kindafox_settings"
    }
}

/** Returned by [SettingsStore.load] in attachBaseContext before the store wrapper exists. */
object LocaleSettingsReader {
    fun languageOf(context: Context): String =
        context.getSharedPreferences(SettingsStore.PREFS_NAME, Context.MODE_PRIVATE)
            .getString("language", "system") ?: "system"
}

object RuntimeLog {
    private var logFile: File? = null
    private val lock = Any()
    private val format = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

    @Synchronized
    fun init(context: Context) {
        logFile = File(context.applicationContext.filesDir, "logs/kindafox.log").apply {
            parentFile?.mkdirs()
        }
    }

    fun log(tag: String, message: String) {
        val file = logFile ?: return
        val line = "${format.format(Date())} [$tag] $message\n"
        synchronized(lock) {
            runCatching {
                file.appendText(line)
                // Keep the log bounded so the About/diagnostics view stays fast.
                if (file.length() > 512 * 1024) {
                    val tail = file.readText().takeLast(256 * 1024)
                    file.writeText(tail)
                }
            }
        }
    }

    fun readLast(maxChars: Int = 60_000): String {
        val file = logFile ?: return ""
        return synchronized(lock) {
            runCatching {
                if (!file.exists()) "" else file.readText().takeLast(maxChars)
            }.getOrDefault("")
        }
    }

    fun readForApp(appId: String, maxChars: Int = 8_000): String {
        val all = readLast(120_000)
        if (all.isBlank()) return all
        val lines = all.lines().filter { it.contains(appId) }
        return (if (lines.isEmpty()) all else lines.joinToString("\n")).takeLast(maxChars)
    }

    fun clear() {
        val file = logFile ?: return
        synchronized(lock) {
            runCatching { file.writeText("") }
        }
    }
}
