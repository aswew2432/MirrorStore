package com.mirrorstore.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mirrorstore.data.local.SettingsRepository
import com.mirrorstore.download.DownloadRepository
import com.mirrorstore.download.FoundPackage
import com.mirrorstore.download.WebDownload
import com.mirrorstore.installer.InstallerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
internal class LibraryViewModel @Inject constructor(
    private val downloads: DownloadRepository,
    private val installer: InstallerRepository,
    settings: SettingsRepository
) : ViewModel() {
    val items = downloads.items.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val attempts = installer.attempts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val history = installer.history.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val folder = settings.downloadTree.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val found = MutableStateFlow<List<FoundPackage>>(emptyList())
    val folderError = MutableStateFlow(false)
    val busy = MutableStateFlow(false)
    private var scan: Job? = null

    fun refresh() {
        scan?.cancel()
        scan = viewModelScope.launch {
            folderError.value = false
            try { found.value = downloads.detect() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { found.value = emptyList(); folderError.value = true }
        }
    }

    fun pick(uris: List<Uri>, result: (Result<String>) -> Unit) {
        if (uris.isEmpty() || busy.value) return
        busy.value = true
        viewModelScope.launch {
            try { result(execute { downloads.import(uris) }) }
            finally { busy.value = false }
        }
    }

    fun start(request: WebDownload, result: (Boolean) -> Unit) {
        viewModelScope.launch { result(execute { downloads.enqueue(request) }.isSuccess) }
    }

    fun cancel(id: String) = downloads.cancel(id)

    fun remove(id: String, result: (Boolean) -> Unit) {
        viewModelScope.launch { result(execute { downloads.remove(id) }.isSuccess); refresh() }
    }

    fun link(uri: Uri?, result: (Boolean) -> Unit) {
        viewModelScope.launch { result(execute { downloads.linkFolder(uri) }.isSuccess); refresh() }
    }

    private suspend fun <T> execute(block: suspend () -> T): Result<T> = try { Result.success(block()) }
    catch (e: CancellationException) { throw e }
    catch (e: Exception) { Result.failure(e) }
}
