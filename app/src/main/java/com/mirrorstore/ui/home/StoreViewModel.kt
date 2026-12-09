package com.mirrorstore.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mirrorstore.domain.CatalogStore
import com.mirrorstore.domain.model.CatalogEntry
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class StoreState(
    val loading: Boolean = true,
    val error: Boolean = false,
    val catalog: List<CatalogEntry> = emptyList(),
    val favorites: Set<String> = emptySet(),
    val selection: String? = null
) {
    fun section(games: Boolean) = catalog.filter { (it.category == "Games") == games }
    fun filtered(games: Boolean) = section(games).filter { selection == null || it.category == selection }
}

@HiltViewModel
internal class StoreViewModel @Inject constructor(private val repository: CatalogStore) : ViewModel() {
    private val attempts = MutableStateFlow(0)
    private val selection = MutableStateFlow<String?>(null)
    private val actionError = MutableStateFlow(false)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state = attempts.flatMapLatest {
        combine(repository.entries, repository.favorites, selection, actionError) { apps, favorites, filter, failed ->
            StoreState(false, failed, apps, favorites, filter)
        }.catch { emit(StoreState(loading = false, error = true)) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StoreState())

    fun select(category: String?) { selection.value = category }
    fun retry() { actionError.value = false; attempts.update { it + 1 } }
    fun favorite(packageName: String) { viewModelScope.launch {
        try { repository.toggleFavorite(packageName) }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { actionError.value = true }
    } }
}
