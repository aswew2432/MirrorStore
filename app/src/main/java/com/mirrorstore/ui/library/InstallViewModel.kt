package com.mirrorstore.ui.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mirrorstore.R
import com.mirrorstore.installer.InstallerRepository
import com.mirrorstore.installer.PreparedInstall
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
internal class InstallViewModel @Inject constructor(state: SavedStateHandle, private val installer: InstallerRepository) : ViewModel() {
    private val id = checkNotNull(state.get<String>("id"))
    val expected = state.get<String>("expected")
    val prepared = MutableStateFlow<PreparedInstall?>(null)
    val loading = MutableStateFlow(false)
    val error = MutableStateFlow<Int?>(null)
    val sending = MutableStateFlow(false)
    val attempt = installer.attempts.map { attempts -> attempts.firstOrNull { it.downloadId == id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val latest = installer.latestResult(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val confirmationChanges = installer.confirmationChanges

    init { prepare() }

    fun permissionIntent() = installer.permissionIntent()
    fun canInstall() = installer.allowed()
    fun confirmation(sessionId: Int) = installer.confirmation(sessionId)

    fun prepare() {
        if (loading.value || sending.value) return
        loading.value = true
        viewModelScope.launch {
            error.value = null
            prepared.value?.close()
            prepared.value = null
            try { if (!installer.pendingInstall(id)) prepared.value = installer.prepare(id) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { error.value = apkError(e) }
            finally { loading.value = false }
        }
    }

    fun submit() {
        val review = prepared.value ?: return
        if (sending.value || attempt.value != null || loading.value) return
        sending.value = true
        viewModelScope.launch {
            error.value = null
            try { installer.commit(review) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { error.value = apkError(e) }
            finally { sending.value = false }
        }
    }

    fun cancel(sessionId: Int) {
        if (sending.value) return
        sending.value = true
        viewModelScope.launch {
            try { installer.cancel(sessionId) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { error.value = R.string.error_session }
            finally { sending.value = false }
        }
    }

    override fun onCleared() { prepared.value?.close(); super.onCleared() }
}
