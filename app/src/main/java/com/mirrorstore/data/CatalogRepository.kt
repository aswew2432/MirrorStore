package com.mirrorstore.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.mirrorstore.data.local.AppDatabase
import com.mirrorstore.data.local.CatalogEntryEntity
import com.mirrorstore.data.local.CatalogState
import com.mirrorstore.data.local.FavoriteEntity
import com.mirrorstore.domain.CatalogStore
import com.mirrorstore.domain.model.CatalogEntryDto
import com.mirrorstore.web.StoreLinks
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

@Singleton
class CatalogRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val database: AppDatabase,
    json: Json,
    private val client: OkHttpClient
) : CatalogStore {
    private val codec = CatalogCodec(json)
    private val catalog = database.catalogDao()
    private val favoriteDao = database.favoriteDao()
    override val entries = flow {
        seed()
        emitAll(catalog.observeAll().map { rows -> rows.map { it.toModel() } })
    }
    override val favorites = favoriteDao.observeAll().map { it.toSet() }

    override suspend fun toggleFavorite(packageName: String) = database.withTransaction {
        if (favoriteDao.has(packageName)) favoriteDao.remove(packageName)
        else if (catalog.getById(packageName) != null) favoriteDao.add(FavoriteEntity(packageName))
    }

    private suspend fun defaults() = withContext(Dispatchers.IO) { context.assets.open("catalog.json").use(codec::decode) }

    private suspend fun seed() {
        if (catalog.seeded()) return
        val starter = defaults()
        database.withTransaction {
            if (!catalog.seeded()) {
                catalog.upsertAll(starter.mapIndexed { index, dto -> dto.entity(starter.size.toLong() - index) })
                catalog.putSeed(CatalogState())
            }
        }
    }

    suspend fun reset() {
        val starter = defaults()
        database.withTransaction {
            catalog.deleteAll()
            catalog.upsertAll(starter.mapIndexed { index, dto -> dto.entity(starter.size.toLong() - index) })
            favoriteDao.prune()
            catalog.putSeed(CatalogState())
        }
    }

    suspend fun save(input: CatalogEntryDto, oldId: String? = null): String {
        val dto = codec.validate(input)
        seed()
        database.withTransaction {
            val old = oldId?.let { catalog.getById(it) }
            if (dto.packageName != oldId && catalog.getById(dto.packageName) != null) {
                throw CatalogProblem(CatalogProblem.Kind.DUPLICATE)
            }
            // Keep every saved catalog small enough to round-trip through import.
            codec.encode(catalog.getAllOnce().filterNot { it.id == oldId }.map { it.toModel().toDto() } + dto)
            catalog.upsert(dto.entity(old?.addedAt ?: System.currentTimeMillis()))
            if (old != null && old.id != dto.packageName) {
                if (favoriteDao.has(old.packageName)) favoriteDao.add(FavoriteEntity(dto.packageName))
                favoriteDao.remove(old.packageName)
                catalog.deleteById(old.id)
            }
        }
        return dto.packageName
    }

    suspend fun delete(id: String) = database.withTransaction {
        catalog.deleteById(id)
        favoriteDao.remove(id)
    }

    suspend fun import(uri: Uri): Int = withContext(Dispatchers.IO) {
        val rows = context.contentResolver.openInputStream(uri)?.use(codec::decode) ?: throw IOException()
        merge(rows, preserveNotes = false)
    }

    suspend fun export(uri: Uri) = withContext(Dispatchers.IO) {
        seed()
        val data = codec.encode(catalog.getAllOnce().map { it.toModel().toDto() })
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(data) }
            ?: throw IOException()
    }

    suspend fun fetch(url: String): Int = withContext(Dispatchers.IO) {
        if (!StoreLinks.isRemoteCatalog(url) || url.length > 2048) throw CatalogProblem(CatalogProblem.Kind.REMOTE_LINK)
        val request = Request.Builder().url(url).header("Accept", "application/json").build()
        val rows = client.newBuilder().callTimeout(40, java.util.concurrent.TimeUnit.SECONDS).build()
            .newCall(request).execute().use { result ->
                if (!result.isSuccessful) throw IOException()
                result.body?.byteStream()?.use(codec::decode) ?: throw IOException()
            }
        merge(rows, preserveNotes = true)
    }

    private suspend fun merge(rows: List<CatalogEntryDto>, preserveNotes: Boolean): Int {
        seed()
        database.withTransaction {
            val existing = catalog.getAllOnce().associateBy { it.id }
            val now = System.currentTimeMillis()
            val changed = rows.mapIndexed { index, dto ->
                val old = existing[dto.packageName]
                val row = dto.entity(old?.addedAt ?: now - index)
                if (preserveNotes && old != null) row.copy(notes = old.notes) else row
            }
            codec.encode((existing + changed.associateBy { it.id }).values.map { it.toModel().toDto() })
            catalog.upsertAll(changed)
        }
        return rows.size
    }

    private fun CatalogEntryDto.entity(time: Long) = CatalogEntryEntity(
        packageName, name, packageName, apkmirrorUrl, category, featured, time, notes
    )
}
