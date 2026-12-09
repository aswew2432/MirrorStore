package com.mirrorstore.ui.catalog

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mirrorstore.R
import com.mirrorstore.data.CatalogProblem
import com.mirrorstore.data.CatalogRepository
import com.mirrorstore.domain.model.CatalogEntry
import com.mirrorstore.domain.model.CatalogEntryDto
import com.mirrorstore.ui.components.ScreenBar
import com.mirrorstore.ui.components.categoryName
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

@StringRes
internal fun catalogMessage(error: Exception) = when ((error as? CatalogProblem)?.kind) {
    CatalogProblem.Kind.NAME -> R.string.invalid_name
    CatalogProblem.Kind.PACKAGE -> R.string.invalid_package
    CatalogProblem.Kind.LINK -> R.string.invalid_mirror_link
    CatalogProblem.Kind.FORMAT -> R.string.invalid_catalog
    CatalogProblem.Kind.DUPLICATE -> R.string.duplicate_package
    CatalogProblem.Kind.LIMIT -> R.string.catalog_limit
    CatalogProblem.Kind.REMOTE_LINK -> R.string.invalid_remote_link
    null -> R.string.catalog_error
}

@HiltViewModel
internal class CatalogEditorViewModel @Inject constructor(private val repository: CatalogRepository) : ViewModel() {
    val saving = MutableStateFlow(false)
    val error = MutableStateFlow<Int?>(null)
    fun save(dto: CatalogEntryDto, id: String?, done: (String) -> Unit) = run { perform { done(repository.save(dto, id)) } }
    fun delete(id: String, done: () -> Unit) = run { perform { repository.delete(id); done() } }
    private fun perform(change: suspend () -> Unit) {
        if (saving.value) return
        saving.value = true
        viewModelScope.launch {
            error.value = null
            try { change() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { error.value = catalogMessage(e) }
            finally { saving.value = false }
        }
    }
}

@Composable
internal fun CatalogEditor(entry: CatalogEntry?, vm: CatalogEditorViewModel, back: () -> Unit, done: (String) -> Unit, deleted: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(entry?.name.orEmpty()) }
    var pkg by rememberSaveable { mutableStateOf(entry?.packageName.orEmpty()) }
    var url by rememberSaveable { mutableStateOf(entry?.apkmirrorUrl.orEmpty()) }
    var category by rememberSaveable { mutableStateOf(entry?.category ?: "Apps") }
    var notes by rememberSaveable { mutableStateOf(entry?.notes.orEmpty()) }
    var featured by rememberSaveable { mutableStateOf(entry?.featured ?: false) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val saving by vm.saving.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        ScreenBar(stringResource(if (entry == null) R.string.add_entry else R.string.edit_entry), back) {
            if (entry != null) IconButton({ deleting = true }, enabled = !saving) { Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.delete_entry)) }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(stringResource(R.string.edit_explainer), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(url, { url = it.take(2048) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.mirror_url)) },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                placeholder = { Text("https://www.apkmirror.com/…") })
            OutlinedTextField(name, { name = it.take(100) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.app_label)) }, singleLine = true)
            OutlinedTextField(pkg, { pkg = it.take(240) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.package_name)) },
                placeholder = { Text("com.example.app") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii))
            TextButton({ choosing = true }, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.choose_category, categoryName(category))) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val label = stringResource(R.string.mark_featured)
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(featured, { featured = it }, modifier = Modifier.semantics { contentDescription = label })
            }
            OutlinedTextField(notes, { notes = it.take(4000) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.notes)) }, minLines = 3)
            error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
            Button({ vm.save(CatalogEntryDto(name, pkg, url, category, featured, notes), entry?.id, done) },
                Modifier.fillMaxWidth().heightIn(min = 50.dp), enabled = !saving) { Text(stringResource(R.string.save)) }
        }
    }
    if (choosing) AlertDialog(onDismissRequest = { choosing = false }, title = { Text(stringResource(R.string.category)) },
        text = { Column {
            listOf("Apps", "Games", "Media", "Tools", "Communication", "Productivity").forEach { choice ->
                TextButton({ category = choice; choosing = false }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(categoryName(choice)) }
            }
        } }, confirmButton = { TextButton({ choosing = false }) { Text(stringResource(R.string.cancel)) } })
    if (deleting && entry != null) AlertDialog(onDismissRequest = { deleting = false },
        title = { Text(stringResource(R.string.delete_entry)) }, text = { Text(stringResource(R.string.delete_entry_hint)) },
        confirmButton = { TextButton({ deleting = false; vm.delete(entry.id, deleted) }) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton({ deleting = false }) { Text(stringResource(R.string.cancel)) } })
}
