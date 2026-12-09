package com.mirrorstore.ui.settings

import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mirrorstore.BuildConfig
import com.mirrorstore.R
import com.mirrorstore.domain.model.AppSettings
import com.mirrorstore.domain.model.DownloadLocation
import com.mirrorstore.domain.model.LinkTarget
import com.mirrorstore.domain.model.ThemeMode
import com.mirrorstore.ui.components.ScreenBar
import com.mirrorstore.ui.theme.accents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class Dialog { THEME, ACCENT, LANGUAGE, LOCATION, INSTALLER, ABI, LINK_TARGET, REMOTE, RESET, HISTORY, WEB_DATA, LICENSE }

@Composable
internal fun SettingsScreen(app: AppSettings, vm: SettingsViewModel, back: () -> Unit) {
    var dialog by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedDialog = dialog?.let(Dialog::valueOf)
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val lang = if (Build.VERSION.SDK_INT >= 33) remember(configuration) {
        AppCompatDelegate.getApplicationLocales().get(0)?.language ?: "system"
    } else app.languageTag
    val messages by vm.message.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::import) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(vm::export) }
    val open: (Dialog) -> Unit = { dialog = it.name }
    val close = { dialog = null }
    LaunchedEffect(messages) {
        messages?.let { notice ->
            snackbar.showSnackbar(if (notice.count != null) context.getString(notice.text, notice.count) else context.getString(notice.text))
            vm.messageShown()
        }
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ScreenBar(stringResource(R.string.settings), back)
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Group(stringResource(R.string.appearance)) {
                    Setting(stringResource(R.string.theme), stringResource(themeLabel(app.themeMode))) { open(Dialog.THEME) }
                    Toggle(stringResource(R.string.dynamic_color), stringResource(R.string.dynamic_hint), app.dynamicColor,
                        enabled = Build.VERSION.SDK_INT >= 31) { checked -> vm.update { it.copy(dynamicColor = checked) } }
                    Setting(stringResource(R.string.accent), stringResource(R.string.accent_hint)) { open(Dialog.ACCENT) }
                    Toggle(stringResource(R.string.amoled), stringResource(R.string.amoled_hint), app.amoledBlack) { checked -> vm.update { it.copy(amoledBlack = checked) } }
                    Setting(stringResource(R.string.language), stringResource(langLabel(lang))) { open(Dialog.LANGUAGE) }
                }
                Group(stringResource(R.string.downloads)) {
                    Setting(stringResource(R.string.download_location), stringResource(locationLabel(app.downloadLocation))) { open(Dialog.LOCATION) }
                    Toggle(stringResource(R.string.auto_delete), stringResource(R.string.auto_delete_hint), app.autoDeleteAfterInstall) { checked -> vm.update { it.copy(autoDeleteAfterInstall = checked) } }
                    Toggle(stringResource(R.string.wifi_warning), stringResource(R.string.wifi_warning_hint), app.wifiOnlyWarning) { checked -> vm.update { it.copy(wifiOnlyWarning = checked) } }
                    if (Build.VERSION.SDK_INT >= 33) Setting(stringResource(R.string.notifications), stringResource(R.string.notifications_hint)) {
                        runCatching { context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)) }
                    }
                }
                Group(stringResource(R.string.installer)) {
                    Setting(stringResource(R.string.method), stringResource(R.string.standard)) { open(Dialog.INSTALLER) }
                    Setting(stringResource(R.string.preferred_abi), app.preferredAbi.takeUnless { it == "auto" } ?: stringResource(R.string.automatic)) { open(Dialog.ABI) }
                    Toggle(stringResource(R.string.keep_after_failure), stringResource(R.string.keep_after_failure_hint), app.keepFileAfterFailedInstall) { checked -> vm.update { it.copy(keepFileAfterFailedInstall = checked) } }
                }
                Group(stringResource(R.string.catalog)) {
                    Setting(stringResource(R.string.import_json), stringResource(R.string.import_hint), enabled = !busy) { import.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
                    Setting(stringResource(R.string.export_json), stringResource(R.string.export_hint), enabled = !busy) { export.launch("mirrorstore-catalog.json") }
                    Setting(stringResource(R.string.remote_catalog), app.remoteCatalogUrl.ifBlank { stringResource(R.string.remote_unset) }) { open(Dialog.REMOTE) }
                    if (app.remoteCatalogUrl.isNotBlank()) Setting(stringResource(R.string.fetch_catalog), stringResource(R.string.fetch_catalog_hint), enabled = !busy) { vm.fetch(app.remoteCatalogUrl) }
                    Setting(stringResource(R.string.reset_catalog), stringResource(R.string.reset_catalog_hint), enabled = !busy) { open(Dialog.RESET) }
                }
                Group(stringResource(R.string.web)) {
                    Setting(stringResource(R.string.open_links), stringResource(linkLabel(app.openLinksIn))) { open(Dialog.LINK_TARGET) }
                    Toggle(stringResource(R.string.desktop_site), stringResource(R.string.desktop_site_hint), app.desktopSite) { checked -> vm.update { it.copy(desktopSite = checked) } }
                    Setting(stringResource(R.string.clear_web), stringResource(R.string.clear_web_hint)) { open(Dialog.WEB_DATA) }
                }
                Group(stringResource(R.string.privacy_security)) {
                    Toggle(stringResource(R.string.signature_verification), stringResource(R.string.signature_hint), app.signatureVerification) { checked -> vm.update { it.copy(signatureVerification = checked) } }
                    Information(stringResource(R.string.no_analytics), stringResource(R.string.no_analytics_hint))
                    Setting(stringResource(R.string.clear_history), stringResource(R.string.clear_history_hint), enabled = !busy) { open(Dialog.HISTORY) }
                }
                Group(stringResource(R.string.about)) {
                    Information(stringResource(R.string.app_name), stringResource(R.string.version_value, BuildConfig.VERSION_NAME))
                    Setting(stringResource(R.string.licenses), stringResource(R.string.licenses_hint)) { open(Dialog.LICENSE) }
                    Information(stringResource(R.string.not_affiliated), stringResource(R.string.disclaimer))
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
    when (selectedDialog) {
        Dialog.THEME -> Choice(stringResource(R.string.theme), ThemeMode.entries, app.themeMode, { stringResource(themeLabel(it)) }, close) { mode -> vm.update { it.copy(themeMode = mode) } }
        Dialog.ACCENT -> AlertDialog(onDismissRequest = close, title = { Text(stringResource(R.string.accent)) }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val names = listOf(R.string.accent_iris, R.string.accent_mint, R.string.accent_rose, R.string.accent_amber)
                accents.forEachIndexed { index, accent ->
                    val label = stringResource(names[index])
                    Surface(onClick = { vm.update { it.copy(accentSeed = accent, dynamicColor = false) }; close() },
                        color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(16.dp)) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Surface(color = Color(accent), shape = RoundedCornerShape(50), modifier = Modifier.size(24.dp)) {}
                            Text(label, Modifier.weight(1f))
                            if (!app.dynamicColor && (app.accentSeed ?: accents.first()) == accent) Icon(Icons.Rounded.Check, stringResource(R.string.selected))
                        }
                    }
                }
            }
        }, confirmButton = { TextButton(close) { Text(stringResource(R.string.cancel)) } })
        Dialog.LANGUAGE -> Choice(stringResource(R.string.language), listOf("system", "en", "es"), lang, { stringResource(langLabel(it)) }, close) { tag ->
            vm.update { it.copy(languageTag = tag) }
            if (Build.VERSION.SDK_INT >= 33) AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag.takeUnless { it == "system" }.orEmpty()))
        }
        Dialog.LOCATION -> {
            val locations = if (Build.VERSION.SDK_INT >= 29) DownloadLocation.entries else listOf(DownloadLocation.PRIVATE)
            Choice(stringResource(R.string.download_location), locations, app.downloadLocation, { stringResource(locationLabel(it)) }, close) { loc -> vm.update { it.copy(downloadLocation = loc) } }
        }
        Dialog.INSTALLER -> AlertDialog(onDismissRequest = close, title = { Text(stringResource(R.string.method)) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.standard), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.standard_hint))
                HorizontalDivider()
                Text(stringResource(R.string.privileged_disabled), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } }, confirmButton = { TextButton(close) { Text(stringResource(R.string.done)) } })
        Dialog.ABI -> Choice(stringResource(R.string.preferred_abi), listOf("auto") + Build.SUPPORTED_ABIS.toList(), app.preferredAbi,
            { if (it == "auto") stringResource(R.string.automatic) else it }, close) { abi -> vm.update { it.copy(preferredAbi = abi) } }
        Dialog.LINK_TARGET -> Choice(stringResource(R.string.open_links), LinkTarget.entries, app.openLinksIn, { stringResource(linkLabel(it)) }, close) { target -> vm.update { it.copy(openLinksIn = target) } }
        Dialog.REMOTE -> {
            var draft by rememberSaveable { mutableStateOf(app.remoteCatalogUrl) }
            val valid = draft.isBlank() || com.mirrorstore.web.StoreLinks.isRemoteCatalog(draft.trim())
            AlertDialog(onDismissRequest = close, title = { Text(stringResource(R.string.remote_catalog)) }, text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.remote_dialog_hint))
                    OutlinedTextField(draft, { draft = it.take(2048) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.json_url)) },
                        singleLine = true, isError = !valid, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
                    if (!valid) Text(stringResource(R.string.invalid_remote_link), color = MaterialTheme.colorScheme.error)
                }
            }, confirmButton = { TextButton({ vm.setRemote(draft); close() }, enabled = valid) { Text(stringResource(R.string.save)) } },
                dismissButton = { TextButton(close) { Text(stringResource(R.string.cancel)) } })
        }
        Dialog.RESET -> Confirm(R.string.reset_catalog, R.string.reset_confirm, close, vm::reset)
        Dialog.HISTORY -> Confirm(R.string.clear_history, R.string.clear_history_hint, close, vm::clearHistory)
        Dialog.WEB_DATA -> Confirm(R.string.clear_web, R.string.clear_web_confirm, close) {
            val cleared = runCatching { WebView(context).apply { clearCache(true); clearHistory(); destroy() }; WebStorage.getInstance().deleteAllData() }.isSuccess
            if (!cleared) vm.feedback(R.string.settings_error) else {
                CookieManager.getInstance().removeAllCookies {
                    CookieManager.getInstance().flush()
                    vm.feedback(R.string.web_data_cleared)
                }
            }
        }
        Dialog.LICENSE -> LicenseDialog(close)
        null -> Unit
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(title, Modifier.padding(start = 12.dp).semantics { heading() }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(24.dp)) { Column { content() } }
    }
}

@Composable
private fun Setting(title: String, detail: String, enabled: Boolean = true, action: () -> Unit) {
    Surface(onClick = action, enabled = enabled, color = Color.Transparent) {
        SettingRow(title, detail) { Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun Toggle(title: String, detail: String, checked: Boolean, enabled: Boolean = true, action: (Boolean) -> Unit) {
    SettingRow(title, detail) { Switch(checked, action, enabled = enabled, modifier = Modifier.semantics { contentDescription = title }) }
}

@Composable
private fun Information(title: String, detail: String) = SettingRow(title, detail) {}

@Composable
private fun SettingRow(title: String, detail: String, trailing: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 15.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
    }
}

@Composable
private fun <T> Choice(title: String, options: List<T>, current: T, label: @Composable (T) -> String,
                       close: () -> Unit, select: (T) -> Unit) {
    AlertDialog(onDismissRequest = close, title = { Text(title) }, text = {
        Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState())) {
            options.forEach { option ->
                Surface(onClick = { select(option); close() }, color = Color.Transparent, shape = RoundedCornerShape(16.dp)) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(10.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        RadioButton(selected = current == option, onClick = null)
                        Text(label(option))
                    }
                }
            }
        }
    }, confirmButton = { TextButton(close) { Text(stringResource(R.string.cancel)) } })
}

@Composable
private fun Confirm(title: Int, body: Int, close: () -> Unit, action: () -> Unit) {
    AlertDialog(onDismissRequest = close, title = { Text(stringResource(title)) }, text = { Text(stringResource(body)) },
        confirmButton = { TextButton({ close(); action() }) { Text(stringResource(R.string.confirm)) } },
        dismissButton = { TextButton(close) { Text(stringResource(R.string.cancel)) } })
}

@Composable
private fun LicenseDialog(close: () -> Unit) {
    val context = LocalContext.current
    var license by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { license = withContext(Dispatchers.IO) { context.assets.open("apache-2.0.txt").bufferedReader().use { it.readText() } } }
    AlertDialog(onDismissRequest = close, title = { Text(stringResource(R.string.licenses)) }, text = {
        Column(Modifier.heightIn(max = 370.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.licenses_hint)); Text(license, style = MaterialTheme.typography.bodySmall)
        }
    }, confirmButton = { TextButton(close) { Text(stringResource(R.string.done)) } })
}

private fun themeLabel(theme: ThemeMode) = when (theme) { ThemeMode.SYSTEM -> R.string.system; ThemeMode.LIGHT -> R.string.light; ThemeMode.DARK -> R.string.dark }
private fun langLabel(tag: String) = when (tag) { "en" -> R.string.english; "es" -> R.string.spanish; else -> R.string.system }
private fun locationLabel(location: DownloadLocation) = if (location == DownloadLocation.PRIVATE) R.string.app_storage else R.string.shared_downloads
private fun linkLabel(target: LinkTarget) = if (target == LinkTarget.WEBVIEW) R.string.in_app_browser else R.string.external_browser
