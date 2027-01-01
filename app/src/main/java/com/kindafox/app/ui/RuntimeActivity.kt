package com.kindafox.app.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.MediaScannerConnection
import android.os.Environment
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.ConsoleMessage
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import android.webkit.JavascriptInterface
import java.io.FileOutputStream
import org.json.JSONObject
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.webkit.WebViewCompat
import com.kindafox.app.R
import com.kindafox.app.data.AudioPlayback
import com.kindafox.app.data.BackBehavior
import com.kindafox.app.data.CompatShims
import com.kindafox.app.data.HardwareAcceleration
import com.kindafox.app.data.InstalledApp
import com.kindafox.app.data.KindaSettings
import com.kindafox.app.data.LibraryManager
import com.kindafox.app.data.LocaleSettingsReader
import com.kindafox.app.data.OrientationChoice
import com.kindafox.app.data.FullscreenBehavior
import com.kindafox.app.data.RuntimeInfo
import com.kindafox.app.data.RuntimeLog
import com.kindafox.app.data.SettingsStore
import com.kindafox.app.data.ViewportScaling
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.kindafox.app.util.PureUtils
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream

class RuntimeActivity : ComponentActivity() {

    private var settings: KindaSettings = KindaSettings()
    private var webView: WebView? = null
    private var app: InstalledApp? = null
    private var entryUrl: String = ""

    private var appState by mutableStateOf<InstalledApp?>(null)
    private var appMissing by mutableStateOf(false)
    private var menuOpen by mutableStateOf(false)
    private var loadError by mutableStateOf<String?>(null)
    private var currentUrl by mutableStateOf("")
    private var pageProgress by mutableIntStateOf(0)
    private var customViewState by mutableStateOf<View?>(null)
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var effectiveFullscreen by mutableStateOf(false)
    private var effectiveOrientationLabel by mutableStateOf("")

    // Packaged apps are served from https://<appId>.kindafox/ (intercepted locally),
    // giving each app a secure, persistent, isolated origin. file:// breaks ES
    // modules, fetch()/XHR data loading and per-app storage for many games.
    private var appHost: String = ""
    private var appRootDir: File? = null
    /** Directory of the entry file inside the extracted zip ("" for root packages).
     *  FxOS internal paths are absolute from the app origin (= manifest dir), so
     *  absolute requests are also retried under this prefix for nested zips. */
    private var servePrefix: String = ""

    private var fullscreenContainer: FrameLayout? = null

    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uris = runCatching {
            WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
        }.getOrNull()
        filePathCallback?.onReceiveValue(uris)
        filePathCallback = null
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(wrapWithLanguage(newBase, LocaleSettingsReader.languageOf(newBase)))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        settings = SettingsStore(this).load()
        WebView.setWebContentsDebuggingEnabled(settings.effectiveDebugging)

        val appId = intent.getStringExtra(EXTRA_APP_ID) ?: ""
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED

        setContent {
            KindaFoxTheme(themeMode = settings.themeMode, dynamicColor = settings.dynamicColor) {
                Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
                    RuntimeContent()
                }
            }
        }

        Thread {
            val manager = LibraryManager(applicationContext)
            val found = runCatching { manager.appById(appId) }.getOrNull()
            runOnUiThread {
                if (found == null) {
                    appMissing = true
                    RuntimeLog.log("runtime", "App not found: $appId")
                } else {
                    app = found
                    appState = found
                    applyRuntimeConfiguration(found, manager)
                    RuntimeLog.log("runtime", "Launching ${found.id} entry=${found.entryRelative}")
                }
            }
        }.start()
    }

    override fun onResume() {
        super.onResume()
        webView?.onResume()
    }

    override fun onPause() {
        super.onPause()
        webView?.onPause()
    }

    override fun onDestroy() {
        hideCustomViewIfPresent()
        webView?.let { view ->
            (view.parent as? ViewGroup)?.removeView(view)
            view.stopLoading()
            view.destroy()
        }
        webView = null
        super.onDestroy()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // ESC / F12 / MENU provide a consistent exit mechanism even when keyboard
        // input to the game itself is disabled.
        if (event.action == KeyEvent.ACTION_DOWN) {
            if (event.keyCode == KeyEvent.KEYCODE_ESCAPE || event.keyCode == KeyEvent.KEYCODE_F12) {
                if (customViewState == null) {
                    menuOpen = true
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    // ---------- Configuration resolution (per-app override > manifest > user default) ----------

    private fun resolveOrientation(currentApp: InstalledApp): Int {
        fun fromString(value: String?, fallback: Int): Int {
            val v = value?.lowercase() ?: return fallback
            return when {
                v.contains("landscape") -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                v.contains("portrait") -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                v.contains("sensor") || v.contains("auto") -> ActivityInfo.SCREEN_ORIENTATION_SENSOR
                else -> fallback
            }
        }
        val label: String
        val code: Int
        when (currentApp.overrideOrientation) {
            "portrait" -> { code = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT; label = "portrait (app override)" }
            "landscape" -> { code = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE; label = "landscape (app override)" }
            "auto" -> { code = ActivityInfo.SCREEN_ORIENTATION_SENSOR; label = "sensor (app override)" }
            else -> {
                val manifestCode = fromString(currentApp.manifestOrientation, ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)
                if (manifestCode != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) {
                    code = manifestCode; label = "manifest (${currentApp.manifestOrientation})"
                } else {
                    code = when (settings.defaultOrientation) {
                        OrientationChoice.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                        OrientationChoice.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        OrientationChoice.SENSOR -> ActivityInfo.SCREEN_ORIENTATION_SENSOR
                        OrientationChoice.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    }
                    label = settings.defaultOrientation.name.lowercase()
                }
            }
        }
        effectiveOrientationLabel = label
        return code
    }

    private fun resolveFullscreen(currentApp: InstalledApp): Boolean {
        return when (currentApp.overrideFullscreen) {
            "on" -> true
            "off" -> false
            else -> when (settings.fullscreenBehavior) {
                FullscreenBehavior.NEVER -> false
                FullscreenBehavior.ALWAYS -> true
                FullscreenBehavior.FOLLOW_MANIFEST -> currentApp.manifestFullscreen
            }
        }
    }

    private fun applyRuntimeConfiguration(currentApp: InstalledApp, manager: LibraryManager) {
        requestedOrientation = resolveOrientation(currentApp)
        effectiveFullscreen = resolveFullscreen(currentApp)
        val entryFile = if (currentApp.entryRelative.isBlank()) null
            else File(manager.appDir(currentApp.id), currentApp.entryRelative)
        if (entryFile == null || !entryFile.isFile) {
            appMissing = true
            RuntimeLog.log("runtime", "Entry point missing for ${currentApp.id}: ${currentApp.entryRelative}")
            return
        }
        appRootDir = manager.appDir(currentApp.id)
        servePrefix = currentApp.entryRelative.substringBeforeLast('/', "")
        appHost = currentApp.id.lowercase() + ".kindafox"
        entryUrl = Uri.Builder()
            .scheme("https")
            .authority(appHost)
            .path("/" + currentApp.entryRelative)
            .build()
            .toString()
        currentUrl = entryUrl
        applySystemBars()
    }

    private fun applySystemBars() {
        val hideStatus = (effectiveFullscreen || customViewState != null) && !settings.showStatusBar
        val hideNav = (effectiveFullscreen || customViewState != null) && !settings.showNavigationBar
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        if (hideStatus) {
            window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            controller.hide(WindowInsetsCompat.Type.statusBars())
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            controller.show(WindowInsetsCompat.Type.statusBars())
        }
        if (hideNav) {
            controller.hide(WindowInsetsCompat.Type.navigationBars())
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            controller.show(WindowInsetsCompat.Type.navigationBars())
        }
    }

    private fun hideCustomViewIfPresent() {
        customViewState?.let { view ->
            (view.parent as? ViewGroup)?.removeView(view)
        }
        customViewCallback?.onCustomViewHidden()
        customViewState = null
        customViewCallback = null
        applySystemBars()
    }

    // ---------- WebView ----------

    private fun createWebView(context: Context): WebView {
        val currentApp = app
        val manager = LibraryManager(context)
        @Suppress("DEPRECATION")
        val view = WebView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            if (this@RuntimeActivity.settings.hardwareAcceleration == HardwareAcceleration.OFF) {
                setLayerType(View.LAYER_TYPE_SOFTWARE, null)
            } else {
                setLayerType(View.LAYER_TYPE_HARDWARE, null)
            }
            settings.apply {
                javaScriptEnabled = this@RuntimeActivity.settings.javaScriptEnabled
                domStorageEnabled = true
                databaseEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                @Suppress("DEPRECATION")
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                mediaPlaybackRequiresUserGesture =
                    this@RuntimeActivity.settings.audioPlayback != AudioPlayback.ALLOW_AUTOPLAY
                setSupportZoom(this@RuntimeActivity.settings.zoomSupport)
                builtInZoomControls = this@RuntimeActivity.settings.zoomSupport
                displayZoomControls = false
                when (this@RuntimeActivity.settings.viewportScaling) {
                    ViewportScaling.FIT -> {
                        useWideViewPort = true
                        loadWithOverviewMode = true
                        textZoom = 100
                    }
                    ViewportScaling.ORIGINAL -> {
                        useWideViewPort = false
                        loadWithOverviewMode = false
                        textZoom = 100
                    }
                    ViewportScaling.LARGE -> {
                        useWideViewPort = false
                        loadWithOverviewMode = false
                        textZoom = 125
                    }
                }
                loadsImagesAutomatically = true
                cacheMode = WebSettings.LOAD_DEFAULT
                @Suppress("DEPRECATION")
                setGeolocationEnabled(false)
            }

            // Touch / keyboard preferences are enforced here so the rest of the
            // overlay continues to work even when game input is restricted.
            setOnTouchListener { _, _ -> !this@RuntimeActivity.settings.touchscreenInput }
            setOnKeyListener { v, keyCode, event ->
                if (event.action == KeyEvent.ACTION_DOWN && keyCode != KeyEvent.KEYCODE_BACK &&
                    keyCode != KeyEvent.KEYCODE_ESCAPE
                ) {
                    if (!this@RuntimeActivity.settings.keyboardInput) return@setOnKeyListener true
                    if (this@RuntimeActivity.settings.physicalKeyboard ==
                        com.kindafox.app.data.PhysicalKeyboard.CAPTURE
                    ) {
                        v.requestFocus()
                    }
                }
                false
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(v: WebView?, progress: Int) {
                    pageProgress = progress
                }

                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                    if (consoleMessage != null) {
                        val level = consoleMessage.messageLevel()
                        if (level == ConsoleMessage.MessageLevel.ERROR ||
                            level == ConsoleMessage.MessageLevel.WARNING
                        ) {
                            RuntimeLog.log(
                                "console",
                                "${consoleMessage.sourceId()}:${consoleMessage.lineNumber()} ${consoleMessage.message()}"
                            )
                        }
                    }
                    return false
                }

                override fun onReceivedTitle(v: WebView?, title: String?) {
                    if (!title.isNullOrBlank()) RuntimeLog.log("runtime", "Title: $title")
                }

                override fun onShowCustomView(customView: View?, callback: CustomViewCallback?) {
                    if (customView == null) return
                    customViewCallback = callback
                    customViewState = customView
                    applySystemBars()
                }

                override fun onHideCustomView() {
                    hideCustomViewIfPresent()
                }

                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallbackIn: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?
                ): Boolean {
                    filePathCallback?.onReceiveValue(null)
                    filePathCallback = filePathCallbackIn
                    return runCatching {
                        val intent = fileChooserParams?.createIntent()
                            ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                                type = "*/*"
                                addCategory(Intent.CATEGORY_OPENABLE)
                            }
                        fileChooserLauncher.launch(intent)
                        true
                    }.getOrDefault(false)
                }

                override fun onCreateWindow(
                    v: WebView?,
                    isDialog: Boolean,
                    isUserGesture: Boolean,
                    resultMsg: android.os.Message?
                ): Boolean {
                    // Load target=_blank popups in the same view instead of dropping them.
                    val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                    val popup = WebView(this@RuntimeActivity)
                    popup.webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val url = request?.url?.toString() ?: return false
                            v?.loadUrl(url)
                            return true
                        }
                    }
                    transport.webView = popup
                    // WebViewTransport.sendToTarget() is not exposed to Kotlin; call it reflectively.
                    runCatching {
                        transport.javaClass.getMethod("sendToTarget").invoke(transport)
                    }
                    return true
                }
            }

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val url = request?.url?.toString() ?: return false
                    return when {
                        url.startsWith("file:") || url.startsWith("http://") ||
                            url.startsWith("https://") || url.startsWith("about:") ||
                            url.startsWith("data:") || url.startsWith("blob:") -> false
                        url.startsWith("intent://") || url.startsWith("market://") -> {
                            runCatching { this@RuntimeActivity.startActivity(Intent.parseUri(url, Intent.URI_INTENT_SCHEME)) }
                            true
                        }
                        else -> false
                    }
                }

                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    return serveLocalApp(request)
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                    currentUrl = url ?: currentUrl
                    loadError = null
                    pageProgress = 0
                    injectCompatibility(view)
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    currentUrl = url ?: currentUrl
                    pageProgress = 100
                    injectCompatibility(view)
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    if (request?.isForMainFrame == true) {
                        val description = error?.description?.toString() ?: "Unknown error"
                        RuntimeLog.log("runtime", "Page error (${currentApp?.id}): $description at ${request.url}")
                        loadError = description
                    }
                }

                override fun onReceivedHttpError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    errorResponse: WebResourceResponse?
                ) {
                    RuntimeLog.log(
                        "runtime",
                        "HTTP ${errorResponse?.statusCode} for ${request?.url}"
                    )
                }

                override fun onRenderProcessGone(view: WebView?, detail: android.webkit.RenderProcessGoneDetail?): Boolean {
                    RuntimeLog.log("runtime", "Render process gone; recreating runtime")
                    runCatching { view?.destroy() }
                    webView = null
                    recreate()
                    return true
                }
            }
        }

        // Native bridge used only by KindaFox quick-save (localStorage snapshot export).
        view.addJavascriptInterface(SaveStateBridge { json -> handleSaveDataExport(json) }, "KindaFoxNative")

        // Document-start shims (AndroidX WebKit) with the onPageStarted injection as fallback.
        if (currentApp != null) {
            val script = buildCompatScript(currentApp)
            runCatching {
                WebViewCompat.addDocumentStartJavaScript(view, script, setOf("*"))
            }
        }
        return view
    }

    private fun serveLocalApp(request: WebResourceRequest?): WebResourceResponse? {
        val uri = request?.url ?: return null
        if (appHost.isBlank() || !uri.host.equals(appHost, ignoreCase = true)) return null
        val root = appRootDir ?: return null
        return runCatching {
            val relPath = uri.pathSegments.filter { it.isNotBlank() }.joinToString("/")
            val rootCanonical = root.canonicalFile
            // Try the path as-is, then under the entry/manifest directory. The
            // fallback covers FxOS absolute-from-origin paths ("/js/game.js")
            // inside nested packages (e.g. GitHub zipballs with a top folder).
            val wanted = relPath.ifBlank { "index.html" }
            val candidates = listOfNotNull(
                wanted.takeIf { it.isNotBlank() },
                if (servePrefix.isBlank()) null else "$servePrefix/$wanted"
            ).distinct()
            var resolvedTarget: File? = null
            for (candidate in candidates) {
                val f = File(root, candidate).canonicalFile
                if (f.isFile) { resolvedTarget = f; break }
                if (f.isDirectory) {
                    val idx = File(f, "index.html").canonicalFile
                    if (idx.isFile) { resolvedTarget = idx; break }
                }
            }
            val targetCanonical = resolvedTarget ?: File(root, wanted).canonicalFile
            if (!targetCanonical.path.startsWith(rootCanonical.path + File.separator) &&
                targetCanonical.path != rootCanonical.path
            ) {
                return localResponse(403, "Forbidden", "text/plain", "UTF-8",
                    ByteArrayInputStream(ByteArray(0)), emptyMap())
            }
            if (!targetCanonical.isFile) {
                return localResponse(404, "Not Found", "text/plain", "UTF-8",
                    ByteArrayInputStream("Not Found: $relPath".toByteArray()), emptyMap())
            }
            val mime = PureUtils.mimeTypeForPath(targetCanonical.name)
            val encoding = if (PureUtils.isTextMime(mime)) "UTF-8" else null
            val length = targetCanonical.length()
            val isHead = request.method.equals("HEAD", ignoreCase = true)
            val range = if (!isHead) PureUtils.parseByteRange(
                request.requestHeaders?.get("Range") ?: request.requestHeaders?.get("range"),
                length
            ) else null
            if (range != null) {
                val sliceLength = (range.last - range.first + 1)
                val bytes = ByteArrayOutputStream(sliceLength.toInt().coerceIn(0, 8 * 1024 * 1024))
                FileInputStream(targetCanonical).use { input ->
                    var toSkip = range.first
                    while (toSkip > 0) {
                        val skipped = input.skip(toSkip)
                        if (skipped <= 0) break
                        toSkip -= skipped
                    }
                    val buffer = ByteArray(8192)
                    var remaining = sliceLength
                    while (remaining > 0) {
                        val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                        if (read < 0) break
                        bytes.write(buffer, 0, read)
                        remaining -= read
                    }
                }
                val slice = bytes.toByteArray()
                localResponse(
                    206, "Partial Content", mime, encoding, ByteArrayInputStream(slice),
                    mapOf(
                        "Content-Range" to "bytes ${range.first}-${range.last}/$length",
                        "Content-Length" to slice.size.toString(),
                        "Accept-Ranges" to "bytes"
                    )
                )
            } else {
                val stream: InputStream = if (isHead) ByteArrayInputStream(ByteArray(0))
                    else FileInputStream(targetCanonical)
                localResponse(
                    if (isHead) 200 else 200, "OK", mime, encoding, stream,
                    mapOf(
                        "Content-Length" to length.toString(),
                        "Accept-Ranges" to "bytes"
                    )
                )
            }
        }.getOrElse { t ->
            RuntimeLog.log("runtime", "Local serve failed for ${uri}: ${t.message}")
            null
        }
    }

    private fun localResponse(
        status: Int,
        reason: String,
        mime: String,
        encoding: String?,
        stream: InputStream,
        headers: Map<String, String>
    ): WebResourceResponse {
        return WebResourceResponse(mime, encoding, stream).apply {
            setStatusCodeAndReasonPhrase(status, reason)
            responseHeaders = headers
        }
    }

    private fun buildCompatScript(currentApp: InstalledApp): String {
        fun originPath(rel: String?): String? {
            if (rel.isNullOrBlank()) return null
            val prefix = servePrefix
            val stripped = if (prefix.isNotBlank() && rel.startsWith("$prefix/")) {
                rel.removePrefix("$prefix/")
            } else {
                rel
            }
            return "/" + stripped
        }
        val compat = CompatShims.buildScript(
            settings = settings,
            appName = currentApp.name,
            entryPoint = currentApp.entryRelative,
            orientation = currentApp.manifestOrientation,
            fullscreen = currentApp.manifestFullscreen,
            iconPath = originPath(currentApp.iconRelative),
            installedAt = currentApp.installedAt,
            launchPath = originPath(currentApp.entryRelative)
        )
        val fx = CompatShims.buildFxScript(settings)
        return if (fx.isBlank()) compat else compat + "\n" + fx
    }

    private fun injectCompatibility(view: WebView?) {
        val target = view ?: return
        val currentApp = app ?: return
        val script = buildCompatScript(currentApp)
        target.evaluateJavascript(script, null)
        if (!settings.tapHighlight) {
            val css = CompatShims.tapHighlightCss().replace("'", "\\'")
            target.evaluateJavascript(
                "(function(){var s=document.createElement('style');s.textContent='$css';(document.head||document.documentElement).appendChild(s);})();",
                null
            )
        }
    }

    private fun restartApp() {
        loadError = null
        val view = webView
        if (view != null && entryUrl.isNotBlank()) {
            view.clearHistory()
            view.loadUrl(entryUrl)
        } else if (entryUrl.isNotBlank()) {
            recreate()
        }
    }

    /** Bridge receiving the localStorage snapshot JSON from quick-save. */
    private class SaveStateBridge(private val callback: (String) -> Unit) {
        @JavascriptInterface
        fun onSaveData(json: String) {
            runCatching { callback(json) }
        }
    }

    private fun saveStateFile(): File =
        File(File(filesDir, "savestates"), (app?.id ?: "unknown") + ".json")

    private fun toast(resId: Int) {
        Toast.makeText(this, resId, Toast.LENGTH_SHORT).show()
    }

    private fun handleSaveDataExport(json: String) {
        Thread {
            val result = runCatching {
                check(json.isNotBlank() && json != "{}")
                val file = saveStateFile().apply { parentFile?.mkdirs() }
                file.writeText(json)
            }
            runOnUiThread {
                toast(if (result.isSuccess) R.string.save_state_saved else R.string.save_state_failed)
            }
        }.start()
    }

    /** Emulator-style quick save: snapshots the game's localStorage. */
    private fun quickSaveState() {
        val view = webView ?: return
        view.evaluateJavascript(
            "(function(){try{var o={};for(var i=0;i<localStorage.length;i++){var k=localStorage.key(i);if(k!==null)o[k]=localStorage.getItem(k);}window.KindaFoxNative.onSaveData(JSON.stringify(o));}catch(e){try{window.KindaFoxNative.onSaveData('');}catch(_){}}})();",
            null
        )
    }

    /** Restores the quick-save snapshot and reloads the game into that state. */
    private fun quickLoadState() {
        val view = webView ?: return
        val file = saveStateFile()
        if (!file.isFile) {
            toast(R.string.save_state_none)
            return
        }
        Thread {
            val content = runCatching { if (file.length() <= 5L * 1024 * 1024) file.readText() else null }.getOrNull()
            runOnUiThread {
                if (content.isNullOrBlank()) {
                    toast(R.string.save_state_failed)
                    return@runOnUiThread
                }
                val quoted = JSONObject.quote(content)
                view.evaluateJavascript(
                    "(function(){try{var d=JSON.parse($quoted);Object.keys(d).forEach(function(k){try{localStorage.setItem(k,String(d[k]));}catch(e){}});}catch(e){}})();"
                ) { view.reload() }
                toast(R.string.save_state_loaded)
            }
        }.start()
    }

    /** Captures the current game frame to Pictures/KindaFox. */
    private fun captureScreenshot() {
        val view = webView ?: return
        val width = view.width
        val height = view.height
        if (width <= 0 || height <= 0) return
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        Thread {
            val ok = runCatching {
                val root = getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: filesDir
                val dir = File(root, "KindaFox").apply { mkdirs() }
                val file = File(dir, "screenshot-" + System.currentTimeMillis() + ".png")
                FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
                MediaScannerConnection.scanFile(this, arrayOf(file.absolutePath), arrayOf("image/png"), null)
                true
            }.getOrDefault(false)
            bitmap.recycle()
            runOnUiThread { toast(if (ok) R.string.screenshot_saved else R.string.screenshot_failed) }
        }.start()
    }

    /** Quick force-fullscreen toggle; persists as the per-app fullscreen override. */
    private fun toggleFullscreen() {
        val currentApp = appState ?: app ?: return
        val target = !effectiveFullscreen
        val updated = currentApp.copy(overrideFullscreen = if (target) "on" else "off")
        runCatching {
            LibraryManager(this).setOverrides(
                updated.id,
                updated.overrideOrientation,
                updated.overrideFullscreen
            )
        }
        app = updated
        appState = updated
        effectiveFullscreen = resolveFullscreen(updated)
        RuntimeLog.log("runtime", "Fullscreen override for " + updated.id + ": " + updated.overrideFullscreen)
    }

    private fun sendVirtualKey(keyCode: Int) {
        val view = webView ?: return
        val now = SystemClock.uptimeMillis()
        view.requestFocus()
        view.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
        view.dispatchKeyEvent(KeyEvent(now, now + 30, KeyEvent.ACTION_UP, keyCode, 0))
    }

    // ---------- UI ----------

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun RuntimeContent() {
        val currentApp = appState
        LaunchedEffect(customViewState) { applySystemBars() }
        LaunchedEffect(effectiveFullscreen) { applySystemBars() }

        BackHandler {
            when {
                customViewState != null -> hideCustomViewIfPresent()
                menuOpen -> menuOpen = false
                else -> when (settings.backBehavior) {
                    BackBehavior.MENU -> menuOpen = true
                    BackBehavior.EXIT -> finish()
                    BackBehavior.HISTORY -> {
                        val view = webView
                        if (view != null && view.canGoBack()) view.goBack() else finish()
                    }
                }
            }
        }

        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            if (appMissing) {
                MissingAppContent(
                    onExit = { finish() },
                    onRestart = { recreate() }
                )
                return@Box
            }

            if (currentApp != null && entryUrl.isNotBlank()) {
                AndroidView(
                    factory = { ctx ->
                        val created = webView ?: createWebView(ctx).also { webView = it }
                        created.apply {
                            if (url.isNullOrBlank()) loadUrl(entryUrl)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (pageProgress in 1..99 && loadError == null && customViewState == null) {
                LinearProgressIndicator(
                    progress = { pageProgress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                )
            }

            if (!settings.javaScriptEnabled && customViewState == null) {
                Card(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(top = 48.dp, start = 16.dp, end = 16.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        stringResource(R.string.javascript_disabled_notice),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // HTML5 fullscreen (e.g. video) layer.
            customViewState?.let { custom ->
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            fullscreenContainer = this
                            (custom.parent as? ViewGroup)?.removeView(custom)
                            addView(custom, FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            ))
                        }
                    },
                    update = { frame ->
                        fullscreenContainer = frame
                        if (custom.parent !== frame) {
                            frame.removeAllViews()
                            (custom.parent as? ViewGroup)?.removeView(custom)
                            frame.addView(custom)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Unobtrusive overlay affordance — small, translucent, top-end.
            if (customViewState == null && currentApp != null && !appMissing) {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(top = 12.dp, end = 12.dp)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.45f))
                ) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.runtime_menu),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (settings.virtualControls && customViewState == null && currentApp != null && !appMissing) {
                VirtualControlsBar(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 20.dp)
                )
            }

            if (currentApp == null && !appMissing) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        stringResource(R.string.loading_app, "…"),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }

        loadError?.let { error ->
            AlertDialog(
                onDismissRequest = { loadError = null },
                title = { Text(stringResource(R.string.page_load_error_title)) },
                text = { Text(stringResource(R.string.page_load_error_body, error)) },
                confirmButton = {
                    TextButton(onClick = { loadError = null; restartApp() }) {
                        Text(stringResource(R.string.restart_app))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { finish() }) {
                        Text(stringResource(R.string.exit_to_kindfox))
                    }
                }
            )
        }

        if (menuOpen && currentApp != null) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(onDismissRequest = { menuOpen = false }, sheetState = sheetState) {
                RuntimeMenuSheet(
                    app = currentApp,
                    fullscreenOn = effectiveFullscreen,
                    onResume = { menuOpen = false },
                    onRestart = { menuOpen = false; restartApp() },
                    onToggleFullscreen = { menuOpen = false; toggleFullscreen() },
                    onQuickSave = { menuOpen = false; quickSaveState() },
                    onQuickLoad = { menuOpen = false; quickLoadState() },
                    onScreenshot = { menuOpen = false; captureScreenshot() },
                    onExit = { menuOpen = false; finish() }
                )
            }
        }
    }

    @Composable
    private fun MissingAppContent(onExit: () -> Unit, onRestart: () -> Unit) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                stringResource(R.string.runtime_not_found_title),
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.runtime_not_found_body),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f)
            )
            Spacer(Modifier.height(20.dp))
            Button(onClick = onExit) { Text(stringResource(R.string.exit_to_kindfox)) }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onRestart) { Text(stringResource(R.string.restart_app)) }
        }
    }

    @Composable
    private fun RuntimeMenuSheet(
        app: InstalledApp,
        fullscreenOn: Boolean,
        onResume: () -> Unit,
        onRestart: () -> Unit,
        onToggleFullscreen: () -> Unit,
        onQuickSave: () -> Unit,
        onQuickLoad: () -> Unit,
        onScreenshot: () -> Unit,
        onExit: () -> Unit
    ) {
        var showInfo by remember { mutableStateOf(false) }
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(
                stringResource(R.string.now_running) + ": " + app.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.entry_point) + ": " + app.entryRelative,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            SheetAction(icon = { Icon(Icons.Filled.PlayArrow, null) }, label = stringResource(R.string.resume), onClick = onResume)
            SheetAction(icon = { Icon(Icons.Filled.Refresh, null) }, label = stringResource(R.string.restart_app), onClick = onRestart)
            SheetAction(
                icon = {
                    Icon(
                        painterResource(if (fullscreenOn) R.drawable.ic_fullscreen_exit else R.drawable.ic_fullscreen),
                        null
                    )
                },
                label = stringResource(if (fullscreenOn) R.string.exit_fullscreen else R.string.force_fullscreen),
                onClick = onToggleFullscreen
            )
            SheetAction(
                icon = { Icon(painterResource(R.drawable.ic_save), null) },
                label = stringResource(R.string.quick_save_state),
                onClick = onQuickSave
            )
            SheetAction(
                icon = { Icon(painterResource(R.drawable.ic_folder_open), null) },
                label = stringResource(R.string.quick_load_state),
                onClick = onQuickLoad
            )
            SheetAction(
                icon = { Icon(painterResource(R.drawable.ic_camera_alt), null) },
                label = stringResource(R.string.screenshot),
                onClick = onScreenshot
            )
            SheetAction(
                icon = { Icon(Icons.Filled.Info, null) },
                label = stringResource(R.string.runtime_info),
                onClick = { showInfo = !showInfo }
            )
            if (showInfo) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                    InfoRow(stringResource(R.string.app_name) + " / " + stringResource(R.string.engine_info), RuntimeInfo.engineLabel(this@RuntimeActivity))
                    InfoRow(stringResource(R.string.webview_version), RuntimeInfo.webViewVersion(this@RuntimeActivity))
                    InfoRow(stringResource(R.string.current_url), currentUrl.ifBlank { stringResource(R.string.unknown) })
                    InfoRow(stringResource(R.string.effective_orientation), effectiveOrientationLabel.ifBlank { stringResource(R.string.unknown) })
                    InfoRow(
                        stringResource(R.string.fullscreen_effective),
                        if (effectiveFullscreen) stringResource(R.string.yes) else stringResource(R.string.no)
                    )
                    InfoRow(
                        stringResource(R.string.javascript_execution),
                        if (settings.javaScriptEnabled) stringResource(R.string.on) else stringResource(R.string.off)
                    )
                }
            }
            SheetAction(
                icon = { Icon(Icons.Filled.ExitToApp, null) },
                label = stringResource(R.string.exit_to_kindfox),
                onClick = onExit,
                danger = true
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    @Composable
    private fun SheetAction(icon: @Composable () -> Unit, label: String, onClick: () -> Unit, danger: Boolean = false) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { onClick() }
                .padding(horizontal = 8.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (danger) MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                contentAlignment = Alignment.Center
            ) { icon() }
            Spacer(Modifier.size(14.dp))
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge,
                color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
        }
    }

    @Composable
    private fun VirtualControlsBar(modifier: Modifier = Modifier) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            // D-pad (sends DPAD key events, which HTML5 games commonly listen for)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                VirtualButton("▲") { sendVirtualKey(KeyEvent.KEYCODE_DPAD_UP) }
                Row {
                    VirtualButton("◀") { sendVirtualKey(KeyEvent.KEYCODE_DPAD_LEFT) }
                    VirtualButton("●") { sendVirtualKey(KeyEvent.KEYCODE_ENTER) }
                    VirtualButton("▶") { sendVirtualKey(KeyEvent.KEYCODE_DPAD_RIGHT) }
                }
                VirtualButton("▼") { sendVirtualKey(KeyEvent.KEYCODE_DPAD_DOWN) }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row {
                    VirtualButton(stringResource(R.string.btn_b)) { sendVirtualKey(KeyEvent.KEYCODE_Z) }
                    VirtualButton(stringResource(R.string.btn_a)) { sendVirtualKey(KeyEvent.KEYCODE_X) }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.virtual_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
        }
    }

    @Composable
    private fun VirtualButton(label: String, onPress: () -> Unit) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .padding(4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.4f))
                .pointerInput(label) {
                    detectTapGestures(
                        onPress = {
                            onPress()
                            tryAwaitRelease()
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                label,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                style = MaterialTheme.typography.titleMedium
            )
        }
    }

    companion object {
        const val EXTRA_APP_ID = "com.kindafox.app.EXTRA_APP_ID"
    }
}
