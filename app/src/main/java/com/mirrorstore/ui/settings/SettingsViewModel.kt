package com.mirrorstore.ui.settings

import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mirrorstore.R
import com.mirrorstore.data.CatalogRepository
import com.mirrorstore.data.local.SettingsRepository
import com.mirrorstore.domain.model.AppSettings
import com.mirrorstore.installer.InstallerRepository
import com.mirrorstore.ui.catalog.catalogMessage
import com.mirrorstore.web.StoreLinks
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

internal data class SettingsMessage(@get:StringRes val text: Int, val count: Int? = null)

@HiltViewModel
internal class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val catalog: CatalogRepository,
    private val installer: InstallerRepository
) : ViewModel() {
    val busy = MutableStateFlow(false)
    val message = MutableStateFlow<SettingsMessage?>(null)

    fun update(transform: (AppSettings) -> AppSettings) { viewModelScope.launch {
        try { repository.update(transform) }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { feedback(R.string.settings_error) }
    } }

    fun feedback(@StringRes id: Int) { message.value = SettingsMessage(id) }
    fun messageShown() { message.value = null }
    fun setRemote(url: String) {
        val trimmed = url.trim()
        if (trimmed.isNotEmpty() && !StoreLinks.isRemoteCatalog(trimmed)) feedback(R.string.invalid_remote_link)
        else update { it.copy(remoteCatalogUrl = trimmed) }
    }

    fun import(uri: Uri) = perform { SettingsMessage(R.string.catalog_imported, catalog.import(uri)) }
    fun export(uri: Uri) = perform { catalog.export(uri); SettingsMessage(R.string.catalog_exported) }
    fun fetch(url: String) = perform { SettingsMessage(R.string.catalog_imported, catalog.fetch(url)) }
    fun reset() = perform { catalog.reset(); SettingsMessage(R.string.catalog_reset) }
    fun clearHistory() = perform { installer.clearHistory(); SettingsMessage(R.string.history_cleared) }

    private fun perform(block: suspend () -> SettingsMessage) {
        if (busy.value) return
        busy.value = true
        viewModelScope.launch {
            try { message.value = block() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { feedback(catalogMessage(e)) }
            finally { busy.value = false }
        }
    }
}
