package com.kindafox.app.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.os.Build
import android.webkit.CookieManager
import android.webkit.WebView
import androidx.webkit.WebViewCompat

/** Facts about the platform WebView provider actually backing KindaFox at runtime. */
object RuntimeInfo {

    fun webViewPackageInfo(context: Context): PackageInfo? {
        // Preferred: ask AndroidX WebKit which package is the current provider.
        runCatching {
            @Suppress("DEPRECATION")
            WebViewCompat.getCurrentWebViewPackage(context)?.let { return it }
        }
        // Fallbacks, in the usual provider priority order.
        val candidates = listOf(
            "com.google.android.webview",
            "com.android.chrome",
            "com.google.android.apps.chrome",
            "com.android.webview"
        )
        val pm = context.packageManager
        for (name in candidates) {
            try {
                @Suppress("DEPRECATION")
                return pm.getPackageInfo(name, 0)
            } catch (_: Exception) {
                continue
            }
        }
        return null
    }

    fun engineLabel(context: Context): String {
        val info = webViewPackageInfo(context)
        return if (info != null) {
            "${info.applicationInfo?.loadLabel(context.packageManager) ?: "Android System WebView"} ${info.versionName ?: ""}".trim()
        } else {
            "Android System WebView (provider not detected)"
        }
    }

    fun webViewVersion(context: Context): String {
        val info = webViewPackageInfo(context)
        return info?.versionName ?: "Unknown"
    }

    fun androidPlatformLabel(): String =
        "Android ${Build.VERSION.RELEASE ?: "?"} (API ${Build.VERSION.SDK_INT})"

    fun deviceLabel(): String =
        listOf(Build.MANUFACTURER, Build.BRAND, Build.MODEL)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" ")
            .ifBlank { "Unknown device" }

    fun appVersionName(context: Context): String =
        runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "Unknown"

    fun appVersionCode(context: Context): Long =
        runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
        }.getOrDefault(0L)

    /**
     * Peeks the WebView user-agent string using a throwaway WebView.
     * Must be called on the main thread. Cheap enough for a diagnostics dialog.
     */
    fun peekUserAgent(context: Context): String {
        return runCatching {
            val webView = WebView(context.applicationContext)
            val ua = webView.settings.userAgentString ?: ""
            webView.destroy()
            ua
        }.getOrDefault("")
    }

    /** Clears WebView HTTP cache/history/cookies. Main thread only. Never touches installed app files. */
    fun clearWebViewCache(context: Context) {
        runCatching {
            val webView = WebView(context.applicationContext)
            webView.clearCache(true)
            webView.clearHistory()
            webView.destroy()
        }
        runCatching {
            val cookies = CookieManager.getInstance()
            cookies.removeAllCookies(null)
            cookies.flush()
        }
    }

    fun appLabel(context: Context): String =
        runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getApplicationLabel(
                context.applicationInfo
            ).toString()
        }.getOrDefault("KindaFox")

    fun isProbablyEmulator(): Boolean {
        val fingerprint = listOf(Build.FINGERPRINT, Build.MODEL, Build.MANUFACTURER, Build.HARDWARE)
            .joinToString(" ").lowercase()
        return fingerprint.contains("emulator") || fingerprint.contains("sdk_gphone") ||
            fingerprint.contains("goldfish") || fingerprint.contains("ranchu") ||
            fingerprint.contains("generic")
    }

    fun applicationInfoName(): String = ApplicationInfo::class.java.simpleName
}
