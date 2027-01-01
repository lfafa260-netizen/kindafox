package com.kindafox.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.kindafox.app.R
import com.kindafox.app.data.AudioPlayback
import com.kindafox.app.data.BackBehavior
import com.kindafox.app.data.DefaultLaunch
import com.kindafox.app.data.FullscreenBehavior
import com.kindafox.app.data.DisplayFx
import com.kindafox.app.data.HardwareAcceleration
import com.kindafox.app.data.InstalledApp
import com.kindafox.app.data.KindaSettings
import com.kindafox.app.data.OrientationChoice
import com.kindafox.app.data.PhysicalKeyboard
import com.kindafox.app.data.RuntimeInfo
import com.kindafox.app.data.RuntimeLog
import com.kindafox.app.data.ThemeMode
import com.kindafox.app.data.ViewportScaling
import com.kindafox.app.util.PureUtils

@Composable
fun SettingsScreen(
    settings: KindaSettings,
    onSettingsChange: (KindaSettings) -> Unit,
    apps: List<InstalledApp>,
    onOpenAbout: () -> Unit,
    onRescan: () -> Unit,
    onClearWebViewCache: () -> Unit,
    onClearTemporaryData: () -> Unit,
    onClearRecentHistory: () -> Unit,
    onRemoveAll: () -> Unit,
    onClearAppData: (InstalledApp) -> Unit,
    onUninstallRequest: (InstalledApp) -> Unit,
    onAppInfo: (InstalledApp) -> Unit,
    onAppDiagnostics: (InstalledApp) -> Unit,
    onResetSettings: () -> Unit
) {
    val context = LocalContext.current
    var confirmClearCache by remember { mutableStateOf(false) }
    var confirmClearTemp by remember { mutableStateOf(false) }
    var confirmClearRecent by remember { mutableStateOf(false) }
    var confirmRemoveAll by remember { mutableStateOf(false) }
    var confirmRemoveAllAgain by remember { mutableStateOf(false) }
    var confirmClearLogs by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var showManageApps by remember { mutableStateOf(false) }
    var showDiagnosticsApps by remember { mutableStateOf(false) }
    var showLogs by remember { mutableStateOf(false) }
    var logVersion by remember { mutableIntStateOf(0) }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                stringResource(R.string.settings_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenAbout() }
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_fox),
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = androidx.compose.ui.graphics.Color.Unspecified
                    )
                    Spacer(Modifier.size(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.about_kindfox),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            stringResource(R.string.about_kindfox_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            stringResource(R.string.about_version) + " " + RuntimeInfo.appVersionName(context) +
                                " (" + RuntimeInfo.appVersionCode(context) + ")",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text("›", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item {
            SettingsSection(stringResource(R.string.cat_general)) {
                ChoiceSettingRow(
                    title = stringResource(R.string.theme),
                    currentLabel = themeLabel(settings.themeMode),
                    options = listOf(
                        ThemeMode.SYSTEM.name to stringResource(R.string.theme_system),
                        ThemeMode.LIGHT.name to stringResource(R.string.theme_light),
                        ThemeMode.DARK.name to stringResource(R.string.theme_dark)
                    ),
                    selected = settings.themeMode.name,
                    onSelect = { onSettingsChange(settings.copy(themeMode = ThemeMode.valueOf(it))) }
                )
                RowDivider()
                SwitchSettingRow(
                    title = stringResource(R.string.dynamic_color),
                    description = stringResource(R.string.dynamic_color_desc),
                    checked = settings.dynamicColor,
                    onChecked = { onSettingsChange(settings.copy(dynamicColor = it)) }
                )
                RowDivider()
                ChoiceSettingRow(
                    title = stringResource(R.string.language),
                    currentLabel = languageLabel(settings.language),
                    options = listOf(
                        "system" to stringResource(R.string.language_system),
                        "en" to stringResource(R.string.language_en),
                        "in" to stringResource(R.string.language_id)
                    ),
                    selected = settings.language,
                    onSelect = { onSettingsChange(settings.copy(language = it)) }
                )
                RowDivider()
                ChoiceSettingRow(
                    title = stringResource(R.string.default_launch),
                    currentLabel = defaultLaunchLabel(settings.defaultLaunch),
                    options = listOf(
                        DefaultLaunch.HOME.name to stringResource(R.string.launch_home),
                        DefaultLaunch.LAST_APP.name to stringResource(R.string.launch_last_app),
                        DefaultLaunch.RECENT_APP.name to stringResource(R.string.launch_recent_app)
                    ),
                    selected = settings.defaultLaunch.name,
                    onSelect = { onSettingsChange(settings.copy(defaultLaunch = DefaultLaunch.valueOf(it))) }
                )
                RowDivider()
                SwitchSettingRow(
                    title = stringResource(R.string.confirm_before_uninstall),
                    checked = settings.confirmBeforeUninstall,
                    onChecked = { onSettingsChange(settings.copy(confirmBeforeUninstall = it)) }
                )
                RowDivider()
                SwitchSettingRow(
                    title = stringResource(R.string.show_recently_played),
                    checked = settings.showRecentlyPlayed,
                    onChecked = { onSettingsChange(settings.copy(showRecentlyPlayed = it)) }
                )
                RowDivider()
                ActionSettingRow(
                    title = stringResource(R.string.clear_recent_history),
                    onClick = { confirmClearRecent = true }
                )
            }
        }

        item {
            SettingsSection(stringResource(R.string.cat_runtime)) {
                Text(
                    stringResource(R.string.per_app_priority_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
                ChoiceSettingRow(
                    title = stringResource(R.string.default_orientation),
                    currentLabel = orientationLabel(settings.defaultOrientation),
                    options = listOf(
                        OrientationChoice.AUTO.name to stringResource(R.string.orientation_auto),
                        OrientationChoice.PORTRAIT.name to stringResource(R.string.orientation_portrait),
                        OrientationChoice.LANDSCAPE.name to stringResource(R.string.orientation_landscape),
                        OrientationChoice.SENSOR.name to stringResource(R.string.orientation_sensor)
                    ),
                    selected = settings.defaultOrientation.name,
                    onSelect = { onSettingsChange(settings.copy(defaultOrientation = OrientationChoice.valueOf(it))) }
                )
                RowDivider()
                ChoiceSettingRow(
                    title = stringResource(R.string.fullscreen_behavior),
                    currentLabel = fullscreenLabel(settings.fullscreenBehavior),
                    options = listOf(
                        FullscreenBehavior.NEVER.name to stringResource(R.string.fullscreen_never),
                        FullscreenBehavior.FOLLOW_MANIFEST.name to stringResource(R.string.fullscreen_auto),
                        FullscreenBehavior.ALWAYS.name to stringResource(R.string.fullscreen_always)
                    ),
                    selected = settings.fullscreenBehavior.name,
                    onSelect = { onSettingsChange(settings.copy(fullscreenBehavior = FullscreenBehavior.valueOf(it))) }
                )
                RowDivider()
                SwitchSettingRow(
                    title = stringResource(R.string.show_status_bar),
                    description = stringResource(R.string.show_status_bar_desc),
                    checked = settings.showStatusBar,
                    onChecked = { onSettingsChange(settings.copy(showStatusBar = it)) }
                )
                RowDivider()
                SwitchSettingRow(
                    title = stringResource(R.string.show_navigation_bar),
                    description = stringResource(R.string.show_navigation_bar_desc),
                    checked = settings.showNavigationBar,
                    onChecked = { onSettingsChange(settings.copy(showNavigationBar = it)) }
                )
                RowDivider()
                SwitchSettingRow(
                    title = stringResource(R.string.webview_zoom),
                    description = stringResource(R.string.webview_zoom_desc),
                    checked = settings.zoomSupport,
                    onChecked = { onSettingsChange(settings.copy(zoomSupport = it)) }
                )
                RowDivider()
                ChoiceSettingRow(
                    title = stringResource(R.string.viewport_scaling),
                    currentLabel = viewportLabel(settings.viewportScaling),
                    options = listOf(
                        ViewportScaling.FIT.name to stringResource(R.string.scaling_fit),
                        ViewportScaling.ORIGINAL.name to stringResource(R.string.scaling_original),
                        ViewportScaling.LARGE.name to stringResource(R.string.scaling_large)
                    ),
                    selected = settings.viewportScaling.name,
                    onSelect = { onSettingsChange(settings.copy(viewportScaling = ViewportScaling.valueOf(it))) }
                )
                RowDivider()
                ChoiceSettingRow(
                    title = stringResource(R.string.display_fx),
                    currentLabel = displayFxLabel(settings.displayFx),
                    options = listOf(
                        DisplayFx.OFF.name to stringResource(R.string.fx_off),
                        DisplayFx.CRT.name to stringResource(R.string.fx_crt),
                        DisplayFx.PIXEL_SHARP.name to stringResource(R.string.fx_pixel_sharp),
                        DisplayFx.VIVID.name to stringResource(R.string.fx_vivid),
                        DisplayFx.GAMEBOY.name to stringResource(R.string.fx_gameboy)
                    ),
                    selected = settings.displayFx.name,
                    onSelect = { onSettingsChange(settings.copy(displayFx = DisplayFx.valueOf(it))) }
                )
                RowDivider()
                SwitchSettingRow(
                    title = stringResource(R.string.stretch_canvas),
                    description = stringResource(R.string.stretch_canvas_desc),
                    checked = settings.stretchCanvas,
                    onChecked = { onSettingsChange(settings.copy(stretchCanvas = it)) }
                )
                RowDivider()
                SwitchSettingRow(
                    title = stringResource(R.string.show_fps),
                    description = stringResource(R.string.show_fps_desc),
                    checked = settings.showFps,
                    onChecked = { onSettingsChange(settings.copy(showFps = it)) }
                )
                RowDivider()
                ChoiceSettingRow(
                    title = stringResource(R.string.hardware_acceleration),
                    currentLabel = accelLabel(settings.hardwareAcceleration),
                    options = listOf(
                        HardwareAcceleration.AUTO.name to stringResource(R.string.accel_auto),
                        HardwareAcceleration.ON.name to stringResource(R.string.accel_on),
                        HardwareAcceleration.OFF.name to stringResource(R.string.accel_off)
                    ),
                    selected = settings.hardwareAcceleration.name,
                    onSelect = { onSettingsChange(settings.copy(hardwareAcceleration = HardwareAcceleration.valueOf(it))) }
                )
                RowDivider()
                ChoiceSettingRow(
                    title = stringResource(R.string.audio_playback),
                    currentLabel = audioLabel(settings.audioPlayback),
                    options = listOf(
                        AudioPlayback.REQUIRE_GESTURE.name to stringResource(R.string.audio_gesture),
                        AudioPlayback.ALLOW_AUTOPLAY.name to stringResource(R.string.audio_autoplay),
                        AudioPlayback.BLOCK.name to stringResource(R.string.audio_blocked)
                    ),
                    selected = settings.audioPlayback.name,
                    onSelect = { onSettingsChange(settings.copy(audioPlayback = AudioPlayback.valueOf(it))) }
                )
                RowDivider()
                SwitchSettingRow(
                    title = stringResource(R.string.vibration_support),
                    description = stringResource(R.string.vibration_support_desc),
                    checked = settings.vibrationSupport,
                    onChecked = { onSettingsChange(settings.copy(vibrationSupport = it)) }
                )
                RowDivider()
                SwitchSettingRow(
                    title = stringResource(R.string.javascript_execution),
                    checked = settings.javaScriptEnabled,
                    onChecked = { onSettingsChange(settings.copy(javaScriptEnabled = it)) }
                )
                RowDivider()
                SwitchSettingRow(
                    title = stringResource(R.string.runtime_debugging),
                    description = stringResource(R.string.runtime_debugging_desc),
                    checked = settings.runtimeDebugging,
                    onChecked = { onSettingsChange(settings.copy(runtimeDebugging = it)) }
                )
                RowDivider()
                SwitchSettingRow(
                    title = stringResource(R.string.compat_master),
                    description = stringResource(R.string.compat_master_desc),
                    checked = settings.compatibilityMaster,
                    onChecked = { onSettingsChange(settings.copy(compatibilityMaster = it)) }
                )
            }
        }

        item {
            SettingsSection(stringResource(R.string.cat_input)) {
                SwitchSettingRow(
                    title = stringResource(R.string.touchscreen_input),
                    checked = settings.touchscreenInput,
                    onChecked = { onSettingsChange(settings.copy(touchscreenInput = it)) }
                )
                RowDivider()
                SwitchSettingRow(
                    title = stringResource(R.string.keyboard_input),
                    checked = settings.keyboardInput,
                    onChecked = { onSettingsChange(settings.copy(keyboardInput = it)) }
                )
                RowDivider()
                ChoiceSettingRow(
                    title = stringResource(R.string.physical_keyboard),
                    currentLabel = physicalKeyboardLabel(settings.physicalKeyboard),
                    options = listOf(
                        PhysicalKeyboard.AUTO.name to stringResource(R.string.phys_auto),
                        PhysicalKeyboard.CAPTURE.name to stringResource(R.string.phys_capture),
                        PhysicalKeyboard.PASS_THROUGH.name to stringResource(R.string.phys_pass)
                    ),
                    selected = settings.physicalKeyboard.name,
                    onSelect = { onSettingsChange(settings.copy(physicalKeyboard = PhysicalKeyboard.valueOf(it))) }
                )
                RowDivider()
                ChoiceSettingRow(
                    title = stringResource(R.string.back_behavior),
                    currentLabel = backBehaviorLabel(settings.backBehavior),
                    options = listOf(
                        BackBehavior.MENU.name to stringResource(R.string.back_menu),
                        BackBehavior.EXIT.name to stringResource(R.string.back_exit),
                        BackBehavior.HISTORY.name to stringResource(R.string.back_history)
                    ),
                    selected = settings.backBehavior.name,
                    onSelect = { onSettingsChange(settings.copy(backBehavior = BackBehavior.valueOf(it))) }
                )
                RowDivider()
                Text(
                    stringResource(R.string.touch_preferences),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
                SwitchSettingRow(
                    title = stringResource(R.string.tap_highlight),
                    description = stringResource(R.string.tap_highlight_desc),
                    checked = settings.tapHighlight,
                    onChecked = { onSettingsChange(settings.copy(tapHighlight = it)) }
                )
                RowDivider()
                SwitchSettingRow(
                    title = stringResource(R.string.virtual_controls),
                    description = stringResource(R.string.virtual_controls_desc),
                    checked = settings.virtualControls,
                    onChecked = { onSettingsChange(settings.copy(virtualControls = it)) }
                )
            }
        }

        item {
            SettingsSection(stringResource(R.string.cat_storage)) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (settings.showAppCount) {
                        InfoRow(
                            stringResource(R.string.show_app_count),
                            if (apps.size == 1) stringResource(R.string.apps_count_one)
                            else stringResource(R.string.apps_count, apps.size)
                        )
                    }
                    if (settings.showStorageUsage) {
                        InfoRow(stringResource(R.string.storage_used, ""), PureUtils.formatBytes(apps.sumOf { it.sizeBytes }))
                    }
                }
                SwitchSettingRow(
                    title = stringResource(R.string.show_app_count),
                    checked = settings.showAppCount,
                    onChecked = { onSettingsChange(settings.copy(showAppCount = it)) }
                )
                RowDivider()
                SwitchSettingRow(
                    title = stringResource(R.string.show_storage_usage),
                    checked = settings.showStorageUsage,
                    onChecked = { onSettingsChange(settings.copy(showStorageUsage = it)) }
                )
                RowDivider()
                ActionSettingRow(title = stringResource(R.string.clear_webview_cache), onClick = { confirmClearCache = true })
                RowDivider()
                ActionSettingRow(title = stringResource(R.string.clear_temp_runtime), onClick = { confirmClearTemp = true })
                RowDivider()
                ActionSettingRow(
                    title = stringResource(R.string.manage_app_data),
                    description = stringResource(R.string.manage_app_data_desc),
                    onClick = { showManageApps = true }
                )
                RowDivider()
                ActionSettingRow(
                    title = stringResource(R.string.remove_all_apps),
                    danger = true,
                    onClick = { confirmRemoveAll = true }
                )
                RowDivider()
                ActionSettingRow(
                    title = stringResource(R.string.rescan_library),
                    icon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                    onClick = onRescan
                )
                Text(
                    stringResource(R.string.cache_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        item {
            SettingsSection(stringResource(R.string.cat_compat)) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    InfoRow(stringResource(R.string.engine_info), RuntimeInfo.engineLabel(context))
                    InfoRow(stringResource(R.string.webview_version), RuntimeInfo.webViewVersion(context))
                    InfoRow(stringResource(R.string.about_android), RuntimeInfo.androidPlatformLabel())
                }
                Text(
                    stringResource(R.string.supported_apis),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
                ApiStatusRow("Fullscreen API / requestFullscreen", stringResource(R.string.api_status_supported))
                ApiStatusRow("Gamepad API", stringResource(R.string.api_status_supported))
                ApiStatusRow("Canvas / WebGL / WebAudio", stringResource(R.string.api_status_supported))
                ApiStatusRow("localStorage / IndexedDB (file origin)", stringResource(R.string.api_status_supported))
                ApiStatusRow("navigator.mozApps (shim)", stringResource(R.string.api_status_limited))
                ApiStatusRow("Screen Wake Lock (shim)", stringResource(R.string.api_status_limited))
                SwitchSettingRow(
                    title = stringResource(R.string.shim_mozapps),
                    description = stringResource(R.string.shim_mozapps_desc),
                    checked = settings.shimMozApps,
                    enabled = settings.compatibilityMaster,
                    onChecked = { onSettingsChange(settings.copy(shimMozApps = it)) }
                )
                RowDivider()
                SwitchSettingRow(
                    title = stringResource(R.string.shim_orientation),
                    description = stringResource(R.string.shim_orientation_desc),
                    checked = settings.shimOrientationLock,
                    enabled = settings.compatibilityMaster,
                    onChecked = { onSettingsChange(settings.copy(shimOrientationLock = it)) }
                )
                RowDivider()
                SwitchSettingRow(
                    title = stringResource(R.string.shim_wakelock),
                    description = stringResource(R.string.shim_wakelock_desc),
                    checked = settings.shimWakeLock,
                    enabled = settings.compatibilityMaster,
                    onChecked = { onSettingsChange(settings.copy(shimWakeLock = it)) }
                )
                RowDivider()
                SwitchSettingRow(
                    title = stringResource(R.string.shim_gamepad),
                    description = stringResource(R.string.shim_gamepad_desc),
                    checked = settings.shimGamepad,
                    enabled = settings.compatibilityMaster,
                    onChecked = { onSettingsChange(settings.copy(shimGamepad = it)) }
                )
                Text(
                    stringResource(R.string.unsupported_warnings),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
                WarningText("• " + stringResource(R.string.warn_mozapps))
                WarningText("• " + stringResource(R.string.warn_push))
                WarningText("• " + stringResource(R.string.warn_sms))
                WarningText("• " + stringResource(R.string.warn_bluetooth))
                RowDivider()
                ActionSettingRow(
                    title = stringResource(R.string.per_app_diagnostics),
                    onClick = { showDiagnosticsApps = true }
                )
            }
        }

        item {
            SettingsSection(stringResource(R.string.cat_advanced)) {
                SwitchSettingRow(
                    title = stringResource(R.string.developer_diagnostics),
                    description = stringResource(R.string.developer_diagnostics_desc),
                    checked = settings.developerDiagnostics,
                    onChecked = { onSettingsChange(settings.copy(developerDiagnostics = it)) }
                )
                RowDivider()
                SwitchSettingRow(
                    title = stringResource(R.string.remote_debugging),
                    description = stringResource(R.string.remote_debugging_desc),
                    checked = settings.webViewDebugging,
                    onChecked = { onSettingsChange(settings.copy(webViewDebugging = it)) }
                )
                RowDivider()
                ActionSettingRow(title = stringResource(R.string.view_runtime_logs), onClick = { showLogs = true })
                RowDivider()
                ActionSettingRow(title = stringResource(R.string.clear_runtime_logs), onClick = { confirmClearLogs = true })
                RowDivider()
                ActionSettingRow(
                    title = stringResource(R.string.reset_settings),
                    danger = true,
                    onClick = { confirmReset = true }
                )
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (confirmClearCache) {
        ConfirmDialog(
            title = stringResource(R.string.confirm_clear_cache_title),
            body = stringResource(R.string.confirm_clear_cache_body),
            confirmLabel = stringResource(R.string.clear),
            onDismiss = { confirmClearCache = false },
            onConfirm = { confirmClearCache = false; onClearWebViewCache() }
        )
    }
    if (confirmClearTemp) {
        ConfirmDialog(
            title = stringResource(R.string.confirm_clear_temp_title),
            body = stringResource(R.string.confirm_clear_temp_body),
            confirmLabel = stringResource(R.string.clear),
            onDismiss = { confirmClearTemp = false },
            onConfirm = { confirmClearTemp = false; onClearTemporaryData() }
        )
    }
    if (confirmClearRecent) {
        ConfirmDialog(
            title = stringResource(R.string.confirm_clear_recent_title),
            body = stringResource(R.string.confirm_clear_recent_body),
            confirmLabel = stringResource(R.string.clear),
            onDismiss = { confirmClearRecent = false },
            onConfirm = { confirmClearRecent = false; onClearRecentHistory() }
        )
    }
    if (confirmRemoveAll) {
        ConfirmDialog(
            title = stringResource(R.string.confirm_remove_all_title),
            body = stringResource(R.string.confirm_remove_all_body),
            confirmLabel = stringResource(R.string.delete),
            onDismiss = { confirmRemoveAll = false },
            onConfirm = { confirmRemoveAll = false; confirmRemoveAllAgain = true }
        )
    }
    if (confirmRemoveAllAgain) {
        ConfirmDialog(
            title = stringResource(R.string.confirm_remove_all_title),
            body = stringResource(R.string.confirm_remove_all_body),
            confirmLabel = stringResource(R.string.confirm),
            onDismiss = { confirmRemoveAllAgain = false },
            onConfirm = { confirmRemoveAllAgain = false; onRemoveAll() }
        )
    }
    if (confirmClearLogs) {
        ConfirmDialog(
            title = stringResource(R.string.confirm_clear_logs_title),
            body = stringResource(R.string.logs_title),
            confirmLabel = stringResource(R.string.clear),
            onDismiss = { confirmClearLogs = false },
            onConfirm = {
                confirmClearLogs = false
                RuntimeLog.clear()
                logVersion++
            }
        )
    }
    if (confirmReset) {
        ConfirmDialog(
            title = stringResource(R.string.confirm_reset_title),
            body = stringResource(R.string.confirm_reset_body),
            confirmLabel = stringResource(R.string.reset),
            onDismiss = { confirmReset = false },
            onConfirm = { confirmReset = false; onResetSettings() }
        )
    }
    if (showManageApps) {
        ManageAppsDialog(
            apps = apps,
            onDismiss = { showManageApps = false },
            onClearData = { app -> showManageApps = false; onClearAppData(app) },
            onUninstall = { app -> showManageApps = false; onUninstallRequest(app) },
            onInfo = { app -> showManageApps = false; onAppInfo(app) }
        )
    }
    if (showDiagnosticsApps) {
        ChooseAppDialog(
            title = stringResource(R.string.per_app_diagnostics),
            apps = apps,
            onDismiss = { showDiagnosticsApps = false },
            onChoose = { app -> showDiagnosticsApps = false; onAppDiagnostics(app) }
        )
    }
    if (showLogs) {
        val logs = remember(logVersion, showLogs) { RuntimeLog.readLast() }
        val clipboard = LocalClipboardManager.current
        Dialog(onDismissRequest = { showLogs = false }) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        stringResource(R.string.logs_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        logs.ifBlank { stringResource(R.string.logs_empty) },
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                            .verticalScroll(rememberScrollState())
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = {
                            clipboard.setText(AnnotatedString(logs))
                        }) { Text(stringResource(R.string.copy)) }
                        TextButton(onClick = { showLogs = false }) { Text(stringResource(R.string.close)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
            Column(content = content)
        }
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
}

@Composable
private fun SwitchSettingRow(
    title: String,
    description: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onChecked: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!description.isNullOrBlank()) {
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onChecked, enabled = enabled)
    }
}

@Composable
private fun ChoiceSettingRow(
    title: String,
    currentLabel: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { open = true }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                currentLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (open) {
        ChoiceDialog(
            title = title,
            options = options,
            selectedValue = selected,
            onDismiss = { open = false },
            onSelect = { value -> open = false; onSelect(value) }
        )
    }
}

@Composable
private fun ActionSettingRow(
    title: String,
    description: String? = null,
    danger: Boolean = false,
    icon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            icon()
            Spacer(Modifier.size(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
            if (!description.isNullOrBlank()) {
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text("›", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ApiStatusRow(name: String, status: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(status, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun WarningText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 3.dp)
    )
}

@Composable
private fun ManageAppsDialog(
    apps: List<InstalledApp>,
    onDismiss: () -> Unit,
    onClearData: (InstalledApp) -> Unit,
    onUninstall: (InstalledApp) -> Unit,
    onInfo: (InstalledApp) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    stringResource(R.string.manage_app_data),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                if (apps.isEmpty()) {
                    Text(stringResource(R.string.no_apps_desc), style = MaterialTheme.typography.bodyMedium)
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        apps.forEach { app ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                AppIcon(app = app, size = 40.dp)
                                Spacer(Modifier.size(10.dp))
                                Text(app.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                                IconButton(onClick = { onInfo(app) }) {
                                    Icon(Icons.Filled.Info, contentDescription = stringResource(R.string.app_info))
                                }
                                IconButton(onClick = { onClearData(app) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.clear_app_data))
                                }
                                TextButton(onClick = { onUninstall(app) }) {
                                    Text(stringResource(R.string.uninstall), color = MaterialTheme.colorScheme.error)
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
                }
            }
        }
    }
}

@Composable
private fun ChooseAppDialog(
    title: String,
    apps: List<InstalledApp>,
    onDismiss: () -> Unit,
    onChoose: (InstalledApp) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                if (apps.isEmpty()) {
                    Text(stringResource(R.string.no_apps_desc), style = MaterialTheme.typography.bodyMedium)
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        apps.forEach { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onChoose(app) }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppIcon(app = app, size = 40.dp)
                                Spacer(Modifier.size(10.dp))
                                Text(app.name, style = MaterialTheme.typography.bodyLarge)
                            }
                            HorizontalDivider()
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
                }
            }
        }
    }
}

// Label helpers (all user-visible setting values come from string resources).

@Composable
private fun themeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
    ThemeMode.LIGHT -> stringResource(R.string.theme_light)
    ThemeMode.DARK -> stringResource(R.string.theme_dark)
}

@Composable
private fun languageLabel(language: String): String = when (language) {
    "en" -> stringResource(R.string.language_en)
    "in", "id" -> stringResource(R.string.language_id)
    else -> stringResource(R.string.language_system)
}

@Composable
private fun defaultLaunchLabel(mode: DefaultLaunch): String = when (mode) {
    DefaultLaunch.HOME -> stringResource(R.string.launch_home)
    DefaultLaunch.LAST_APP -> stringResource(R.string.launch_last_app)
    DefaultLaunch.RECENT_APP -> stringResource(R.string.launch_recent_app)
}

@Composable
private fun orientationLabel(mode: OrientationChoice): String = when (mode) {
    OrientationChoice.AUTO -> stringResource(R.string.orientation_auto)
    OrientationChoice.PORTRAIT -> stringResource(R.string.orientation_portrait)
    OrientationChoice.LANDSCAPE -> stringResource(R.string.orientation_landscape)
    OrientationChoice.SENSOR -> stringResource(R.string.orientation_sensor)
}

@Composable
private fun displayFxLabel(fx: DisplayFx): String = when (fx) {
    DisplayFx.OFF -> stringResource(R.string.fx_off)
    DisplayFx.CRT -> stringResource(R.string.fx_crt)
    DisplayFx.PIXEL_SHARP -> stringResource(R.string.fx_pixel_sharp)
    DisplayFx.VIVID -> stringResource(R.string.fx_vivid)
    DisplayFx.GAMEBOY -> stringResource(R.string.fx_gameboy)
}

@Composable
private fun fullscreenLabel(mode: FullscreenBehavior): String = when (mode) {
    FullscreenBehavior.NEVER -> stringResource(R.string.fullscreen_never)
    FullscreenBehavior.FOLLOW_MANIFEST -> stringResource(R.string.fullscreen_auto)
    FullscreenBehavior.ALWAYS -> stringResource(R.string.fullscreen_always)
}

@Composable
private fun viewportLabel(mode: ViewportScaling): String = when (mode) {
    ViewportScaling.FIT -> stringResource(R.string.scaling_fit)
    ViewportScaling.ORIGINAL -> stringResource(R.string.scaling_original)
    ViewportScaling.LARGE -> stringResource(R.string.scaling_large)
}

@Composable
private fun accelLabel(mode: HardwareAcceleration): String = when (mode) {
    HardwareAcceleration.AUTO -> stringResource(R.string.accel_auto)
    HardwareAcceleration.ON -> stringResource(R.string.accel_on)
    HardwareAcceleration.OFF -> stringResource(R.string.accel_off)
}

@Composable
private fun audioLabel(mode: AudioPlayback): String = when (mode) {
    AudioPlayback.REQUIRE_GESTURE -> stringResource(R.string.audio_gesture)
    AudioPlayback.ALLOW_AUTOPLAY -> stringResource(R.string.audio_autoplay)
    AudioPlayback.BLOCK -> stringResource(R.string.audio_blocked)
}

@Composable
private fun physicalKeyboardLabel(mode: PhysicalKeyboard): String = when (mode) {
    PhysicalKeyboard.AUTO -> stringResource(R.string.phys_auto)
    PhysicalKeyboard.CAPTURE -> stringResource(R.string.phys_capture)
    PhysicalKeyboard.PASS_THROUGH -> stringResource(R.string.phys_pass)
}

@Composable
private fun backBehaviorLabel(mode: BackBehavior): String = when (mode) {
    BackBehavior.MENU -> stringResource(R.string.back_menu)
    BackBehavior.EXIT -> stringResource(R.string.back_exit)
    BackBehavior.HISTORY -> stringResource(R.string.back_history)
}
