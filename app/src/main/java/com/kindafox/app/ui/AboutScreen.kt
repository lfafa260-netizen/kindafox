package com.kindafox.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.kindafox.app.BuildConfig
import com.kindafox.app.R
import com.kindafox.app.data.RuntimeInfo
import com.kindafox.app.util.PureUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val GITHUB_REPO_URL = "https://github.com/lfafa260-netizen/kindafox"
private const val GITHUB_ISSUES_URL = "https://github.com/lfafa260-netizen/kindafox/issues"
private const val GITHUB_RELEASES_URL = "https://github.com/lfafa260-netizen/kindafox/releases"
private const val GITHUB_LATEST_API = "https://api.github.com/repos/lfafa260-netizen/kindafox/releases/latest"

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var textDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    var checking by remember { mutableStateOf(false) }
    var updateMessage by remember { mutableStateOf<String?>(null) }
    val licensesLabel = stringResource(R.string.licenses)
    val privacyLabel = stringResource(R.string.privacy_info)
    val dependenciesLabel = stringResource(R.string.dependencies_info)
    var updateAvailable by remember { mutableStateOf(false) }

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    fun checkForUpdates() {
        if (checking) return
        checking = true
        updateAvailable = false
        scope.launch {
            val result = withContext(Dispatchers.IO) { fetchLatestReleaseTag() }
            checking = false
            if (result == null) {
                updateMessage = context.getString(R.string.update_failed)
                updateAvailable = false
            } else if (PureUtils.isNewerVersion(result, BuildConfig.VERSION_NAME)) {
                updateMessage = context.getString(R.string.update_available, result)
                updateAvailable = true
            } else {
                updateMessage = context.getString(R.string.update_current, BuildConfig.VERSION_NAME)
                updateAvailable = false
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_fox),
                        contentDescription = stringResource(R.string.app_name),
                        modifier = Modifier.size(96.dp),
                        tint = androidx.compose.ui.graphics.Color.Unspecified
                    )
                }
                Text(
                    stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    stringResource(R.string.about_tagline),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    stringResource(R.string.about_version) + " " + BuildConfig.VERSION_NAME +
                        "  •  " + stringResource(R.string.about_build) + " " + BuildConfig.VERSION_CODE,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    InfoRow(stringResource(R.string.about_version), BuildConfig.VERSION_NAME)
                    InfoRow(stringResource(R.string.about_build), BuildConfig.VERSION_CODE.toString())
                    InfoRow(stringResource(R.string.about_runtime_engine), RuntimeInfo.engineLabel(context))
                    InfoRow(stringResource(R.string.webview_version), RuntimeInfo.webViewVersion(context))
                    InfoRow(stringResource(R.string.about_android), RuntimeInfo.androidPlatformLabel())
                    InfoRow(stringResource(R.string.about_device), RuntimeInfo.deviceLabel())
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        stringResource(R.string.about_kindfox),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.not_mozilla_disclaimer),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column {
                    AboutLinkRow(stringResource(R.string.licenses)) {
                        textDialog = licensesLabel to context.getString(R.string.licenses_body)
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    AboutLinkRow(stringResource(R.string.privacy_info)) {
                        textDialog = privacyLabel to context.getString(R.string.privacy_body)
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    AboutLinkRow(stringResource(R.string.dependencies_info)) {
                        textDialog = dependenciesLabel to context.getString(R.string.dependencies_body)
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    AboutLinkRow(stringResource(R.string.github_repo)) { openUrl(GITHUB_REPO_URL) }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    AboutLinkRow(stringResource(R.string.report_issue)) { openUrl(GITHUB_ISSUES_URL) }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    AboutLinkRow(stringResource(R.string.check_updates)) { checkForUpdates() }
                    if (checking) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(10.dp))
                            Text(stringResource(R.string.checking_updates), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    updateMessage?.let { message ->
                        Text(
                            message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                        if (updateAvailable) {
                            TextButton(
                                onClick = { openUrl(GITHUB_RELEASES_URL) },
                                modifier = Modifier.padding(horizontal = 8.dp)
                            ) { Text(stringResource(R.string.open_releases)) }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    textDialog?.let { (title, body) ->
        AlertDialog(
            onDismissRequest = { textDialog = null },
            title = { Text(title) },
            text = {
                Text(
                    body,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            },
            confirmButton = {
                TextButton(onClick = { textDialog = null }) { Text(stringResource(R.string.close)) }
            }
        )
    }
}

@Composable
private fun AboutLinkRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text("›", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Returns the latest release tag (e.g. "v1.2.3") from the GitHub API, or null on any failure. */
private fun fetchLatestReleaseTag(): String? {
    return runCatching {
        val connection = (URL(GITHUB_LATEST_API).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "KindaFox/${BuildConfig.VERSION_NAME}")
        }
        try {
            if (connection.responseCode !in 200..299) return@runCatching null
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            JSONObject(body).optString("tag_name").takeIf { it.isNotBlank() }
        } finally {
            connection.disconnect()
        }
    }.getOrNull()
}
