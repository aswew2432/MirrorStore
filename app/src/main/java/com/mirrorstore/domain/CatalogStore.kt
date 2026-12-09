package com.mirrorstore.domain

import com.mirrorstore.domain.model.CatalogEntry
import kotlinx.coroutines.flow.Flow

interface CatalogStore {
    val entries: Flow<List<CatalogEntry>>
    val favorites: Flow<Set<String>>
    suspend fun toggleFavorite(packageName: String)
}
