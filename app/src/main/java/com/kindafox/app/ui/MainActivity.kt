package com.kindafox.app.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kindafox.app.R
import com.kindafox.app.data.DefaultLaunch
import com.kindafox.app.data.InstalledApp
import com.kindafox.app.data.KindaSettings
import com.kindafox.app.data.LibraryManager
import com.kindafox.app.data.LocaleSettingsReader
import com.kindafox.app.data.RuntimeInfo
import com.kindafox.app.data.RuntimeLog
import com.kindafox.app.data.SettingsStore
import com.kindafox.app.util.PureUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/** Wraps the base context with the user's chosen language (system / en / in). */
fun wrapWithLanguage(context: Context, language: String): Context {
    val tag = when (language) {
        "en" -> "en"
        "in", "id" -> "in"
        else -> return context
    }
    val locale = Locale.forLanguageTag(tag)
    Locale.setDefault(locale)
    val config = Configuration(context.resources.configuration)
    config.setLocale(locale)
    config.setLocales(android.os.LocaleList(locale))
    return context.createConfigurationContext(config)
}

private enum class Destination { HOME, APPS, SETTINGS, ABOUT }

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(wrapWithLanguage(newBase, LocaleSettingsReader.languageOf(newBase)))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KindaFoxRoot()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KindaFoxRoot() {
    val context = LocalContext.current
    val activity = context as? Activity
    val store = remember { SettingsStore(context) }
    var settings by remember { mutableStateOf(store.load()) }
    val library = remember { LibraryManager(context) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var apps by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
    var libraryLoaded by remember { mutableStateOf(false) }
    var destinationName by rememberSaveable { mutableStateOf(Destination.HOME.name) }
    val destination = Destination.valueOf(destinationName)

    var menuApp by remember { mutableStateOf<InstalledApp?>(null) }
    var infoApp by remember { mutableStateOf<InstalledApp?>(null) }
    var diagnosticsApp by remember { mutableStateOf<InstalledApp?>(null) }
    var uninstallApp by remember { mutableStateOf<InstalledApp?>(null) }
    var clearDataApp by remember { mutableStateOf<InstalledApp?>(null) }

    fun showMessage(message: String) {
        scope.launch { snackbar.showSnackbar(message) }
    }

    suspend fun reloadApps() {
        val refreshed = withContext(Dispatchers.IO) { library.scanApps() }
        apps = refreshed
        libraryLoaded = true
    }

    fun updateSettings(newSettings: KindaSettings) {
        val languageChanged = newSettings.language != settings.language
        settings = newSettings
        store.save(newSettings)
        if (languageChanged) {
            RuntimeLog.log("settings", "Language changed to ${newSettings.language}; recreating activity")
            activity?.recreate()
        }
    }

    fun launchApp(app: InstalledApp) {
        if (app.entryRelative.isBlank()) {
            showMessage(context.getString(R.string.no_entry_point))
            RuntimeLog.log("launch", "No entry point for ${app.id}")
            return
        }
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching { library.touchLastPlayed(app.id) }
                runCatching {
                    context.getSharedPreferences("kindafox_runtime", Context.MODE_PRIVATE)
                        .edit().putString("last_app_id", app.id).apply()
                }
            }
            reloadApps()
            val intent = Intent(context, RuntimeActivity::class.java)
                .putExtra(RuntimeActivity.EXTRA_APP_ID, app.id)
            context.startActivity(intent)
        }
    }

    fun requestUninstall(app: InstalledApp) {
        menuApp = null
        if (settings.confirmBeforeUninstall) {
            uninstallApp = app
        } else {
            scope.launch {
                withContext(Dispatchers.IO) { library.deleteApp(app.id) }
                reloadApps()
                showMessage(context.getString(R.string.uninstall_done, app.name))
            }
        }
    }

    fun doUninstall(app: InstalledApp) {
        scope.launch {
            withContext(Dispatchers.IO) { library.deleteApp(app.id) }
            reloadApps()
            showMessage(context.getString(R.string.uninstall_done, app.name))
        }
    }

    fun doClearAppData(app: InstalledApp) {
        scope.launch {
            withContext(Dispatchers.IO) { library.clearAppData(app.id) }
            showMessage(context.getString(R.string.app_data_cleared, app.name))
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                showMessage(context.getString(R.string.import_started))
                try {
                    val installed = withContext(Dispatchers.IO) { library.importZip(uri) }
                    reloadApps()
                    showMessage(context.getString(R.string.import_success, installed.name))
                } catch (t: Throwable) {
                    RuntimeLog.log("import", "Import failed: ${t.message}")
                    showMessage(context.getString(R.string.import_failed, t.message ?: t.javaClass.simpleName))
                }
            }
        }
    }

    fun startImport() {
        importLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream", "*/*"))
    }

    LaunchedEffect(Unit) {
        reloadApps()
    }

    // Default launch behaviour: only once per fresh activity creation.
    var autoLaunchChecked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(libraryLoaded) {
        if (libraryLoaded && !autoLaunchChecked) {
            autoLaunchChecked = true
            if (settings.defaultLaunch != DefaultLaunch.HOME) {
                val target = pickAutoLaunchApp(context, apps, settings.defaultLaunch)
                if (target != null) launchApp(target)
            }
        }
    }

    BackHandler(enabled = destination == Destination.ABOUT) {
        destinationName = Destination.SETTINGS.name
    }

    val currentSettings = settings
    KindaFoxTheme(themeMode = currentSettings.themeMode, dynamicColor = currentSettings.dynamicColor) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp
            val scaffoldContent: @Composable (PaddingValues) -> Unit = { padding ->
                Surface(modifier = Modifier.fillMaxSize().padding(padding)) {
                    when (destination) {
                        Destination.HOME -> HomeScreen(
                            apps = apps,
                            settings = currentSettings,
                            libraryLoaded = libraryLoaded,
                            onImport = { startImport() },
                            onViewAll = { destinationName = Destination.APPS.name },
                            onLaunch = { launchApp(it) },
                            onMenu = { menuApp = it }
                        )
                        Destination.APPS -> AppsScreen(
                            apps = apps,
                            settings = currentSettings,
                            libraryLoaded = libraryLoaded,
                            onLaunch = { launchApp(it) },
                            onMenu = { menuApp = it },
                            onRescan = {
                                scope.launch {
                                    reloadApps()
                                    showMessage(context.getString(R.string.library_rescanned, apps.size))
                                }
                            },
                            onImport = { startImport() }
                        )
                        Destination.SETTINGS -> SettingsScreen(
                            settings = currentSettings,
                            onSettingsChange = { updateSettings(it) },
                            apps = apps,
                            onOpenAbout = { destinationName = Destination.ABOUT.name },
                            onRescan = {
                                scope.launch {
                                    reloadApps()
                                    showMessage(context.getString(R.string.library_rescanned, apps.size))
                                }
                            },
                            onClearWebViewCache = {
                                scope.launch(Dispatchers.Main) {
                                    RuntimeInfo.clearWebViewCache(context)
                                    showMessage(context.getString(R.string.cache_cleared))
                                }
                            },
                            onClearTemporaryData = {
                                scope.launch {
                                    withContext(Dispatchers.Main) { RuntimeInfo.clearWebViewCache(context) }
                                    withContext(Dispatchers.IO) { library.clearTemporaryData() }
                                    showMessage(context.getString(R.string.temp_cleared))
                                }
                            },
                            onClearRecentHistory = {
                                scope.launch {
                                    withContext(Dispatchers.IO) { library.clearRecentHistory() }
                                    reloadApps()
                                    showMessage(context.getString(R.string.recent_cleared))
                                }
                            },
                            onRemoveAll = {
                                scope.launch {
                                    withContext(Dispatchers.IO) { library.removeAllApps() }
                                    reloadApps()
                                    showMessage(context.getString(R.string.all_removed))
                                }
                            },
                            onClearAppData = { doClearAppData(it) },
                            onUninstallRequest = { requestUninstall(it) },
                            onAppInfo = { infoApp = it },
                            onAppDiagnostics = { diagnosticsApp = it },
                            onResetSettings = {
                                scope.launch {
                                    store.resetToDefaults()
                                    settings = store.load()
                                    reloadApps()
                                    showMessage(context.getString(R.string.settings_reset))
                                    activity?.recreate()
                                }
                            }
                        )
                        Destination.ABOUT -> AboutScreen(onBack = { destinationName = Destination.SETTINGS.name })
                    }
                }
            }

            val topBar: @Composable () -> Unit = {
                TopAppBar(
                    title = {
                        Text(
                            when (destination) {
                                Destination.HOME -> stringResource(R.string.home_greeting)
                                Destination.APPS -> stringResource(R.string.apps_title)
                                Destination.SETTINGS -> stringResource(R.string.settings_title)
                                Destination.ABOUT -> stringResource(R.string.about_title)
                            }
                        )
                    },
                    navigationIcon = {
                        if (destination == Destination.ABOUT) {
                            IconButton(onClick = { destinationName = Destination.SETTINGS.name }) {
                                Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                            }
                        }
                    },
                    actions = {
                        when (destination) {
                            Destination.APPS -> {
                                IconButton(onClick = {
                                    scope.launch {
                                        reloadApps()
                                        showMessage(context.getString(R.string.library_rescanned, apps.size))
                                    }
                                }) {
                                    Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.rescan))
                                }
                            }
                            else -> Unit
                        }
                    }
                )
            }

            val navDestinations = listOf(
                Triple(Destination.HOME, R.string.nav_home, Icons.Filled.Home),
                Triple(Destination.APPS, R.string.nav_apps, Icons.AutoMirrored.Filled.List),
                Triple(Destination.SETTINGS, R.string.nav_settings, Icons.Filled.Settings)
            )

            if (useRail) {
                Row(modifier = Modifier.fillMaxSize()) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        header = {
                            IconButton(onClick = { startImport() }) {
                                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.import_zip))
                            }
                        }
                    ) {
                        navDestinations.forEach { (dest, labelRes, icon) ->
                            NavigationRailItem(
                                selected = destination == dest || (destination == Destination.ABOUT && dest == Destination.SETTINGS),
                                onClick = { destinationName = dest.name },
                                icon = { Icon(icon, contentDescription = stringResource(labelRes)) },
                                label = { Text(stringResource(labelRes)) }
                            )
                        }
                    }
                    Scaffold(
                        topBar = topBar,
                        snackbarHost = { SnackbarHost(snackbar) },
                        floatingActionButton = {
                            if (destination == Destination.HOME || destination == Destination.APPS) {
                                ExtendedFloatingActionButton(onClick = { startImport() }) {
                                    Icon(Icons.Filled.Add, contentDescription = null)
                                    Text(stringResource(R.string.import_zip))
                                }
                            }
                        }
                    ) { padding -> scaffoldContent(padding) }
                }
            } else {
                Scaffold(
                    topBar = topBar,
                    snackbarHost = { SnackbarHost(snackbar) },
                    bottomBar = {
                        NavigationBar {
                            navDestinations.forEach { (dest, labelRes, icon) ->
                                NavigationBarItem(
                                    selected = destination == dest || (destination == Destination.ABOUT && dest == Destination.SETTINGS),
                                    onClick = { destinationName = dest.name },
                                    icon = { Icon(icon, contentDescription = stringResource(labelRes)) },
                                    label = { Text(stringResource(labelRes)) }
                                )
                            }
                        }
                    },
                    floatingActionButton = {
                        if (destination == Destination.HOME || destination == Destination.APPS) {
                            ExtendedFloatingActionButton(onClick = { startImport() }) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Text(stringResource(R.string.import_zip))
                            }
                        }
                    }
                ) { padding -> scaffoldContent(padding) }
            }
        }

        // Shared app dialogs (opened from Home, Apps or Settings management).
        menuApp?.let { app ->
            AppMenuSheet(
                app = app,
                onDismiss = { menuApp = null },
                onLaunch = { menuApp = null; launchApp(app) },
                onInfo = { menuApp = null; infoApp = app },
                onDiagnostics = { menuApp = null; diagnosticsApp = app },
                onClearData = { menuApp = null; clearDataApp = app },
                onUninstall = { requestUninstall(app) }
            )
        }
        infoApp?.let { app ->
            val liveApp = apps.firstOrNull { it.id == app.id } ?: app
            AppInfoDialog(
                app = liveApp,
                onDismiss = { infoApp = null },
                onOverridesChanged = { orientation, fullscreen ->
                    scope.launch {
                        withContext(Dispatchers.IO) { library.setOverrides(app.id, orientation, fullscreen) }
                        reloadApps()
                    }
                }
            )
        }
        diagnosticsApp?.let { app ->
            val liveApp = apps.firstOrNull { it.id == app.id } ?: app
            AppDiagnosticsDialog(app = liveApp, library = library, settings = currentSettings, onDismiss = { diagnosticsApp = null })
        }
        uninstallApp?.let { app ->
            ConfirmDialog(
                title = stringResource(R.string.confirm_uninstall_title, app.name),
                body = stringResource(R.string.confirm_uninstall_body),
                confirmLabel = stringResource(R.string.uninstall),
                onDismiss = { uninstallApp = null },
                onConfirm = { uninstallApp = null; doUninstall(app) }
            )
        }
        clearDataApp?.let { app ->
            ConfirmDialog(
                title = stringResource(R.string.confirm_clear_data_title, app.name),
                body = stringResource(R.string.confirm_clear_data_body),
                confirmLabel = stringResource(R.string.clear),
                onDismiss = { clearDataApp = null },
                onConfirm = { clearDataApp = null; doClearAppData(app) }
            )
        }
    }
}

private fun pickAutoLaunchApp(context: Context, apps: List<InstalledApp>, mode: DefaultLaunch): InstalledApp? {
    val launchable = apps.filter { it.entryRelative.isNotBlank() }
    if (launchable.isEmpty()) return null
    return when (mode) {
        DefaultLaunch.LAST_APP -> {
            val lastId = context.getSharedPreferences("kindafox_runtime", Context.MODE_PRIVATE)
                .getString("last_app_id", null)
            launchable.firstOrNull { it.id == lastId }
                ?: launchable.maxByOrNull { it.lastPlayedAt }
                ?: launchable.maxByOrNull { it.installedAt }
        }
        DefaultLaunch.RECENT_APP -> launchable.maxByOrNull { it.lastPlayedAt }
            ?.takeIf { it.lastPlayedAt > 0 }
            ?: launchable.maxByOrNull { it.installedAt }
        DefaultLaunch.HOME -> null
    }
}

// ---------------- Home ----------------

@Composable
private fun HomeScreen(
    apps: List<InstalledApp>,
    settings: KindaSettings,
    libraryLoaded: Boolean,
    onImport: () -> Unit,
    onViewAll: () -> Unit,
    onLaunch: (InstalledApp) -> Unit,
    onMenu: (InstalledApp) -> Unit
) {
    val recentPlayed = apps.filter { it.lastPlayedAt > 0 }.sortedByDescending { it.lastPlayedAt }.take(8)
    val recentInstalled = apps.sortedByDescending { it.installedAt }.take(8)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(androidx.compose.material3.MaterialTheme.colorScheme.surface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_fox),
                            contentDescription = null,
                            modifier = Modifier.size(56.dp),
                            tint = androidx.compose.ui.graphics.Color.Unspecified
                        )
                    }
                    Spacer(Modifier.size(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.home_greeting),
                            style = androidx.compose.material3.MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            stringResource(R.string.home_subtitle),
                            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                            color = androidx.compose.material3.MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        if (!libraryLoaded) {
            item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        } else if (apps.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_fox),
                            contentDescription = null,
                            modifier = Modifier.size(72.dp),
                            tint = androidx.compose.ui.graphics.Color.Unspecified
                        )
                        Text(
                            stringResource(R.string.no_apps_title),
                            style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            stringResource(R.string.no_apps_desc),
                            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            item {
                LibraryStatsRow(apps = apps, settings = settings)
            }
            if (settings.showRecentlyPlayed) {
                item {
                    SectionHeader(
                        title = stringResource(R.string.recently_played),
                        actionLabel = stringResource(R.string.view_all),
                        onAction = onViewAll
                    )
                }
                if (recentPlayed.isEmpty()) {
                    item { EmptyHintCard(stringResource(R.string.no_recent_title), stringResource(R.string.no_recent_desc)) }
                } else {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(recentPlayed, key = { "played-${it.id}" }) { app ->
                                QuickAppCard(app = app, onLaunch = { onLaunch(app) }, onMenu = { onMenu(app) })
                            }
                        }
                    }
                }
            }
            item {
                SectionHeader(
                    title = stringResource(R.string.recently_installed),
                    actionLabel = stringResource(R.string.view_all),
                    onAction = onViewAll
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(recentInstalled, key = { "installed-${it.id}" }) { app ->
                        QuickAppCard(app = app, onLaunch = { onLaunch(app) }, onMenu = { onMenu(app) })
                    }
                }
            }
            item {
                SectionHeader(
                    title = stringResource(R.string.your_library),
                    actionLabel = stringResource(R.string.view_all),
                    onAction = onViewAll
                )
            }
            items(apps.take(5), key = { "home-${it.id}" }) { app ->
                AppListRow(app = app, onLaunch = { onLaunch(app) }, onMenu = { onMenu(app) })
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun LibraryStatsRow(apps: List<InstalledApp>, settings: KindaSettings) {
    val parts = mutableListOf<String>()
    if (settings.showAppCount) {
        parts.add(
            if (apps.size == 1) stringResource(R.string.apps_count_one)
            else stringResource(R.string.apps_count, apps.size)
        )
    }
    if (settings.showStorageUsage) {
        parts.add(stringResource(R.string.storage_used, PureUtils.formatBytes(apps.sumOf { it.sizeBytes })))
    }
    if (parts.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        parts.forEach { label ->
            Card(colors = CardDefaults.cardColors(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainer)) {
                Text(
                    label,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = androidx.compose.material3.MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, actionLabel: String, onAction: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        androidx.compose.material3.TextButton(onClick = onAction) { Text(actionLabel) }
    }
}

@Composable
private fun EmptyHintCard(title: String, body: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = androidx.compose.material3.MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                body,
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun QuickAppCard(app: InstalledApp, onLaunch: () -> Unit, onMenu: () -> Unit) {
    Card(
        modifier = Modifier
            .size(width = 168.dp, height = 132.dp)
            .clickable { onLaunch() }
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(app = app, size = 48.dp)
                Spacer(Modifier.size(8.dp))
                IconButton(onClick = onMenu, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.app_info))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                app.name,
                style = androidx.compose.material3.MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                if (app.lastPlayedAt > 0) stringResource(R.string.last_played, formatShortDateOnly(app.lastPlayedAt))
                else stringResource(R.string.never_played),
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AppListRow(app: InstalledApp, onLaunch: () -> Unit, onMenu: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onLaunch() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(app = app, size = 52.dp)
            Spacer(Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    app.name,
                    style = androidx.compose.material3.MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    app.entryRelative.ifBlank { stringResource(R.string.unknown) },
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    PureUtils.formatBytes(app.sizeBytes),
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onMenu) {
                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.app_info))
            }
        }
    }
}

// ---------------- Apps tab ----------------

@Composable
private fun AppsScreen(
    apps: List<InstalledApp>,
    settings: KindaSettings,
    libraryLoaded: Boolean,
    onLaunch: (InstalledApp) -> Unit,
    onMenu: (InstalledApp) -> Unit,
    onRescan: () -> Unit,
    onImport: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = if (query.isBlank()) apps else apps.filter {
        it.name.contains(query, ignoreCase = true) || it.entryRelative.contains(query, ignoreCase = true)
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(stringResource(R.string.search_apps)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp)
            )
        }
        if (!libraryLoaded) {
            item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        } else {
            if (settings.showAppCount || settings.showStorageUsage) {
                item { LibraryStatsRow(apps = apps, settings = settings) }
            }
            if (apps.isEmpty()) {
                item {
                    EmptyHintCard(stringResource(R.string.no_apps_title), stringResource(R.string.no_apps_desc))
                }
            } else if (filtered.isEmpty()) {
                item {
                    EmptyHintCard(stringResource(R.string.no_results_title), stringResource(R.string.no_results_desc))
                }
            } else {
                items(filtered, key = { it.id }) { app ->
                    AppListRow(app = app, onLaunch = { onLaunch(app) }, onMenu = { onMenu(app) })
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

// ---------------- App menu / info / diagnostics ----------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppMenuSheet(
    app: InstalledApp,
    onDismiss: () -> Unit,
    onLaunch: () -> Unit,
    onInfo: () -> Unit,
    onDiagnostics: () -> Unit,
    onClearData: () -> Unit,
    onUninstall: () -> Unit
) {
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(app = app, size = 56.dp)
                Spacer(Modifier.size(12.dp))
                Column {
                    Text(app.name, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        app.entryRelative.ifBlank { stringResource(R.string.no_entry_point) },
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            MenuSheetItem(icon = { Icon(Icons.Filled.PlayArrow, null) }, label = stringResource(R.string.launch), onClick = onLaunch)
            MenuSheetItem(icon = { Icon(Icons.Filled.Info, null) }, label = stringResource(R.string.app_info), onClick = onInfo)
            MenuSheetItem(icon = { Icon(Icons.Filled.Share, null) }, label = stringResource(R.string.diagnostics), onClick = onDiagnostics)
            MenuSheetItem(icon = { Icon(Icons.Filled.Delete, null) }, label = stringResource(R.string.clear_app_data), onClick = onClearData)
            MenuSheetItem(
                icon = { Icon(Icons.Filled.Delete, null, tint = androidx.compose.material3.MaterialTheme.colorScheme.error) },
                label = stringResource(R.string.uninstall),
                onClick = onUninstall,
                danger = true
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun MenuSheetItem(icon: @Composable () -> Unit, label: String, onClick: () -> Unit, danger: Boolean = false) {
    ListItem(
        headlineContent = {
            Text(
                label,
                color = if (danger) androidx.compose.material3.MaterialTheme.colorScheme.error
                else androidx.compose.material3.MaterialTheme.colorScheme.onSurface
            )
        },
        leadingContent = icon,
        modifier = Modifier
            .fillMaxWidth()
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .clickable { onClick() }
    )
}

@Composable
private fun AppInfoDialog(
    app: InstalledApp,
    onDismiss: () -> Unit,
    onOverridesChanged: (orientation: String, fullscreen: String) -> Unit
) {
    var showOrientationChoices by remember { mutableStateOf(false) }
    var showFullscreenChoices by remember { mutableStateOf(false) }
    val orientationOptions = listOf(
        "default" to stringResource(R.string.override_default),
        "auto" to stringResource(R.string.orientation_auto),
        "portrait" to stringResource(R.string.orientation_portrait),
        "landscape" to stringResource(R.string.orientation_landscape)
    )
    val fullscreenOptions = listOf(
        "default" to stringResource(R.string.override_default),
        "on" to stringResource(R.string.fullscreen_on),
        "off" to stringResource(R.string.fullscreen_off)
    )
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(app = app, size = 56.dp)
                    Spacer(Modifier.size(12.dp))
                    Text(
                        app.name,
                        style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                }
                InfoRow(stringResource(R.string.entry_point), app.entryRelative.ifBlank { stringResource(R.string.no_entry_point) })
                InfoRow(stringResource(R.string.app_size), PureUtils.formatBytes(app.sizeBytes))
                InfoRow(stringResource(R.string.installed_on), formatShortDateOnly(app.installedAt))
                InfoRow(
                    stringResource(R.string.last_played),
                    if (app.lastPlayedAt > 0) formatShortDate(app.lastPlayedAt) else stringResource(R.string.never_played)
                )
                InfoRow(stringResource(R.string.manifest_orientation), app.manifestOrientation ?: stringResource(R.string.unknown))
                InfoRow(
                    stringResource(R.string.manifest_fullscreen),
                    if (app.manifestFullscreen) stringResource(R.string.yes) else stringResource(R.string.no)
                )
                InfoRow(
                    stringResource(R.string.icon),
                    if (app.iconRelative != null) app.iconRelative else stringResource(R.string.no_icon)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.per_app_runtime),
                    style = androidx.compose.material3.MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    stringResource(R.string.per_app_override_hint),
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                )
                androidx.compose.material3.TextButton(onClick = { showOrientationChoices = true }) {
                    Text(
                        stringResource(R.string.override_orientation) + ": " +
                            (orientationOptions.firstOrNull { it.first == app.overrideOrientation }?.second ?: app.overrideOrientation)
                    )
                }
                androidx.compose.material3.TextButton(onClick = { showFullscreenChoices = true }) {
                    Text(
                        stringResource(R.string.override_fullscreen) + ": " +
                            (fullscreenOptions.firstOrNull { it.first == app.overrideFullscreen }?.second ?: app.overrideFullscreen)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    androidx.compose.material3.TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
                }
            }
        }
    }
    if (showOrientationChoices) {
        ChoiceDialog(
            title = stringResource(R.string.override_orientation),
            options = orientationOptions,
            selectedValue = app.overrideOrientation,
            onDismiss = { showOrientationChoices = false },
            onSelect = { value ->
                showOrientationChoices = false
                onOverridesChanged(value, app.overrideFullscreen)
            }
        )
    }
    if (showFullscreenChoices) {
        ChoiceDialog(
            title = stringResource(R.string.override_fullscreen),
            options = fullscreenOptions,
            selectedValue = app.overrideFullscreen,
            onDismiss = { showFullscreenChoices = false },
            onSelect = { value ->
                showFullscreenChoices = false
                onOverridesChanged(app.overrideOrientation, value)
            }
        )
    }
}

@Composable
private fun AppDiagnosticsDialog(
    app: InstalledApp,
    library: LibraryManager,
    settings: KindaSettings,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var fileCount by remember(app.id) { mutableStateOf(-1) }
    LaunchedEffect(app.id) {
        fileCount = withContext(Dispatchers.IO) { library.countFiles(app) }
    }
    val userAgent = remember { RuntimeInfo.peekUserAgent(context) }
    val logText = remember(app.id) { RuntimeLog.readForApp(app.id) }
    val entryExists = remember(app.id, app.entryRelative) {
        app.entryRelative.isNotBlank() && java.io.File(library.appDir(app.id), app.entryRelative).isFile
    }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    stringResource(R.string.per_app_diagnostics) + " — " + app.name,
                    style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                InfoRow(stringResource(R.string.diag_entry_exists), if (entryExists) stringResource(R.string.yes) else stringResource(R.string.no))
                InfoRow(stringResource(R.string.diag_manifest_found), if (app.manifestFound) stringResource(R.string.yes) else stringResource(R.string.no))
                InfoRow(stringResource(R.string.diag_icon_found), if (app.iconRelative != null) stringResource(R.string.yes) else stringResource(R.string.no))
                InfoRow(stringResource(R.string.diag_file_count), if (fileCount < 0) "…" else fileCount.toString())
                InfoRow(stringResource(R.string.app_size), PureUtils.formatBytes(app.sizeBytes))
                InfoRow(stringResource(R.string.entry_point), app.entryRelative.ifBlank { stringResource(R.string.no_entry_point) })
                InfoRow(stringResource(R.string.engine_info), RuntimeInfo.engineLabel(context))
                InfoRow(stringResource(R.string.webview_version), RuntimeInfo.webViewVersion(context))
                if (settings.developerDiagnostics || settings.effectiveDebugging) {
                    InfoRow(stringResource(R.string.diag_user_agent), userAgent.ifBlank { stringResource(R.string.unknown) })
                    Text(
                        stringResource(R.string.diag_recent_log),
                        style = androidx.compose.material3.MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        logText.ifBlank { stringResource(R.string.logs_empty) },
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    androidx.compose.material3.TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
                }
            }
        }
    }
}
