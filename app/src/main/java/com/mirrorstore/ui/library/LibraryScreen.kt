package com.mirrorstore.ui.library

import android.Manifest
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.DateFormat
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mirrorstore.R
import com.mirrorstore.data.DeviceApps
import com.mirrorstore.data.local.DownloadEntity
import com.mirrorstore.domain.model.CatalogEntry
import com.mirrorstore.domain.model.InstalledApp
import com.mirrorstore.download.FoundPackage
import com.mirrorstore.ui.components.AppIcon
import com.mirrorstore.ui.components.ScreenBar
import com.mirrorstore.ui.components.SectionHeading
import com.mirrorstore.ui.components.SettingsAvatar
import com.mirrorstore.ui.components.StateCard
import java.util.Date

@Composable
internal fun LibraryScreen(
    vm: LibraryViewModel, catalog: List<CatalogEntry>, device: DeviceApps, settings: () -> Unit,
    detail: (CatalogEntry) -> Unit, pick: () -> Unit, pickFound: (FoundPackage) -> Unit,
    link: () -> Unit, unlink: () -> Unit, review: (String) -> Unit, remove: (String) -> Unit,
    downloadsFirst: Int = 0
) {
    var tab by rememberSaveable { mutableIntStateOf(if (downloadsFirst > 0) 1 else 0) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    val items by vm.items.collectAsStateWithLifecycle()
    val attempts by vm.attempts.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val revision by device.changes.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val detected by vm.found.collectAsStateWithLifecycle()
    val folder by vm.folder.collectAsStateWithLifecycle()
    val failedFolder by vm.folderError.collectAsStateWithLifecycle()
    val installed by produceState<Map<String, InstalledApp>>(emptyMap(), catalog, revision) {
        value = device.installed(catalog.map { it.packageName })
    }
    val context = LocalContext.current
    var legacyAllowed by rememberSaveable { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED) }
    val oldPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { legacyAllowed = it; vm.refresh() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refresh() }
    LaunchedEffect(downloadsFirst) { if (downloadsFirst > 0) tab = 1 }
    LaunchedEffect(tab, folder) { if (tab == 1) vm.refresh() }
    Column(Modifier.fillMaxSize()) {
        ScreenBar(stringResource(R.string.library), actions = { SettingsAvatar(settings) })
        TabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.surface) {
            listOf(R.string.installed, R.string.downloads, R.string.history).forEachIndexed { index, label ->
                Tab(selected = index == tab, onClick = { tab = index }, text = { Text(stringResource(label), maxLines = 1, overflow = TextOverflow.Ellipsis) })
            }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (tab) {
                0 -> {
                    val apps = catalog.filter { it.packageName in installed }
                    item { SectionHeading(stringResource(R.string.from_catalog), stringResource(R.string.installed_catalog_hint)) }
                    if (apps.isEmpty()) item { StateCard(Icons.Rounded.Apps, stringResource(R.string.no_installed), stringResource(R.string.no_installed_hint)) }
                    items(apps, key = { it.id }) { app ->
                        Surface(onClick = { detail(app) }, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                AppIcon(app, device, 48.dp)
                                Column {
                                    Text(app.name, style = MaterialTheme.typography.titleMedium)
                                    val version = installed[app.packageName]
                                    Text(version?.let { stringResource(R.string.installed_version, it.versionName ?: it.versionCode.toString()) }.orEmpty(),
                                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                1 -> {
                    item { SectionHeading(stringResource(R.string.install_queue), stringResource(R.string.downloads_hint)) }
                    item {
                        FilledTonalButton(pick, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !busy) {
                            Icon(Icons.Rounded.FolderOpen, null, Modifier.padding(end = 8.dp)); Text(stringResource(R.string.pick_download))
                        }
                        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    if (items.isEmpty() && attempts.isEmpty()) item { StateCard(Icons.Rounded.Download, stringResource(R.string.no_downloads), stringResource(R.string.no_downloads_hint)) }
                    items(attempts, key = { "session-${it.sessionId}" }) { attempt ->
                        Surface(onClick = { review(attempt.downloadId) }, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                                Text(attempt.appName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text(stringResource(R.string.install_pending), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                    }
                    items(items, key = { it.id }) { row ->
                        val pending = attempts.any { it.downloadId == row.id }
                        DownloadRow(row, pending, { review(row.id) }, if (busy) null else ({ vm.cancel(row.id) }), { deleting = row.id })
                    }
                    item {
                        SectionHeading(stringResource(R.string.detected_downloads), stringResource(R.string.folder_help), Modifier.padding(top = 12.dp))
                        FilledTonalButton(link, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.link_folder)) }
                        if (folder != null) TextButton(unlink, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.unlink_folder)) }
                        if (Build.VERSION.SDK_INT < 29 && !legacyAllowed && folder == null) TextButton({ oldPermission.launch(Manifest.permission.READ_EXTERNAL_STORAGE) }, Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.enable_legacy_detection))
                        }
                        if (failedFolder) Text(stringResource(R.string.folder_error), color = MaterialTheme.colorScheme.error)
                    }
                    items(detected, key = { it.uri.toString() }) { file ->
                        Surface(onClick = { pickFound(file) }, enabled = !busy, color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(16.dp)) {
                            Column(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 9.dp)) {
                                Text(file.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(stringResource(R.string.copy_to_review), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                2 -> {
                    item { SectionHeading(stringResource(R.string.install_history), stringResource(R.string.history_hint)) }
                    if (history.isEmpty()) item { StateCard(Icons.Rounded.History, stringResource(R.string.no_history), stringResource(R.string.no_history_hint)) }
                    items(history, key = { it.id }) { item ->
                        val ok = item.status == PackageInstaller.STATUS_SUCCESS
                        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                            Row(Modifier.fillMaxWidth().padding(13.dp), horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                                Icon(if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline, null,
                                    tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(item.appName, style = MaterialTheme.typography.titleMedium)
                                    Text(stringResource(installStatus(item.status)), style = MaterialTheme.typography.bodyMedium)
                                    Text(DateFormat.getDateFormat(context).format(Date(item.timestamp)), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    deleting?.let { id ->
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text(stringResource(R.string.delete_file)) },
            text = { Text(stringResource(R.string.delete_file_hint)) },
            confirmButton = { TextButton({ deleting = null; remove(id) }) { Text(stringResource(R.string.delete)) } },
            dismissButton = { TextButton({ deleting = null }) { Text(stringResource(R.string.cancel)) } })
    }
}

@Composable
private fun DownloadRow(row: DownloadEntity, pending: Boolean, open: () -> Unit, cancel: (() -> Unit)?, remove: () -> Unit) {
    val context = LocalContext.current
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 5.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(row.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(when {
                        row.ready -> Formatter.formatFileSize(context, row.bytes)
                        row.active && row.bytes > 0 -> Formatter.formatFileSize(context, row.bytes)
                        row.active -> stringResource(R.string.downloading)
                        else -> stringResource(downloadError(row.error))
                    }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (!pending && row.active && cancel != null) IconButton(cancel) { Icon(Icons.Rounded.Close, stringResource(R.string.cancel_download)) }
                if (!pending && !row.active) IconButton(remove) { Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.delete_file)) }
            }
            if (row.active) {
                if (row.total > 0) LinearProgressIndicator(progress = { (row.bytes.toFloat() / row.total).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(end = 8.dp))
                else LinearProgressIndicator(Modifier.fillMaxWidth().padding(end = 8.dp))
            } else if (row.ready && !pending) TextButton(open, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.review_install)) }
        }
    }
}
