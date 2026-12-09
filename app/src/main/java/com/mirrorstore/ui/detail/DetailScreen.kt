package com.mirrorstore.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mirrorstore.R
import com.mirrorstore.data.DeviceApps
import com.mirrorstore.domain.model.CatalogEntry
import com.mirrorstore.domain.model.InstalledApp
import com.mirrorstore.ui.components.AppIcon
import com.mirrorstore.ui.components.ScreenBar
import com.mirrorstore.ui.components.SectionHeading
import com.mirrorstore.ui.components.categoryName

@Composable
internal fun DetailScreen(entry: CatalogEntry, favorite: Boolean, deviceApps: DeviceApps, back: () -> Unit,
                          toggle: () -> Unit, openWeb: () -> Unit, pick: () -> Unit, edit: () -> Unit) {
    val revision by deviceApps.changes.collectAsStateWithLifecycle()
    val installed by produceState<InstalledApp?>(null, entry.packageName, revision) {
        value = deviceApps.installed(listOf(entry.packageName))[entry.packageName]
    }
    Column(Modifier.fillMaxSize()) {
        ScreenBar(stringResource(R.string.app_details), back) {
            IconToggleButton(favorite, { toggle() }) {
                Icon(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    stringResource(if (favorite) R.string.remove_favorite else R.string.add_favorite),
                    tint = if (favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIcon(entry, deviceApps, 88.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(categoryName(entry.category), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(entry.name, style = MaterialTheme.typography.headlineMedium)
                    Text(entry.packageName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                Text(installed?.let { stringResource(R.string.installed_version, it.versionName ?: it.versionCode.toString()) }
                    ?: stringResource(R.string.not_visible_installed), Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    style = MaterialTheme.typography.labelLarge)
            }
            Button(openWeb, Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
                Icon(Icons.Rounded.OpenInBrowser, null, Modifier.padding(end = 8.dp))
                Text(stringResource(R.string.open_mirror))
            }
            FilledTonalButton(pick, Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
                Icon(Icons.Rounded.SystemUpdateAlt, null, Modifier.padding(end = 8.dp))
                Text(stringResource(R.string.install_downloaded))
            }
            Text(stringResource(R.string.detail_web_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.padding(16.dp)) {
                    SectionHeading(stringResource(R.string.notes))
                    Text(entry.notes.ifBlank { stringResource(R.string.no_notes) }, style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(top = 6.dp))
                    TextButton(edit, Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Rounded.Edit, null, Modifier.padding(end = 6.dp)); Text(stringResource(R.string.edit_entry))
                    }
                }
            }
        }
    }
}
