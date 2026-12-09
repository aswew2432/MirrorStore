package com.mirrorstore.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.mirrorstore.R
import com.mirrorstore.domain.model.CatalogEntry
import com.mirrorstore.ui.components.ScreenBar
import com.mirrorstore.ui.components.SectionHeading
import com.mirrorstore.ui.components.SettingsAvatar
import com.mirrorstore.ui.home.StoreState
import com.mirrorstore.web.StoreLinks

@Composable
internal fun SearchScreen(state: StoreState, openLink: (String) -> Unit, onDetail: (CatalogEntry) -> Unit, settings: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val submit = { if (query.isNotBlank()) { focus.clearFocus(); openLink(StoreLinks.search(query)) } }
    val localMatches = if (query.isBlank()) emptyList() else state.catalog.filter {
        it.name.contains(query.trim(), ignoreCase = true) || it.packageName.contains(query.trim(), ignoreCase = true)
    }.take(8)
    Column(Modifier.fillMaxSize()) {
        ScreenBar(stringResource(R.string.search), actions = { SettingsAvatar(settings) })
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Language, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(stringResource(R.string.search_mirror), color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.headlineMedium)
                    Text(stringResource(R.string.search_explainer), color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            OutlinedTextField(query, { query = it.take(160) }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.search_query)) }, singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, null) }, shape = RoundedCornerShape(24.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { submit() }))
            Button(submit, Modifier.fillMaxWidth().heightIn(min = 50.dp), enabled = query.isNotBlank()) { Text(stringResource(R.string.search_on_mirror)) }
            if (localMatches.isNotEmpty()) {
                SectionHeading(stringResource(R.string.in_your_catalog))
                localMatches.forEach { item ->
                    Surface(onClick = { onDetail(item) }, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column { Text(item.name, style = MaterialTheme.typography.titleMedium); Text(item.packageName, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
            }
        }
    }
}
