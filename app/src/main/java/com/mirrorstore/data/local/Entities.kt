package com.mirrorstore.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mirrorstore.domain.model.CatalogEntry

@Entity(tableName = "catalog_entries")
data class CatalogEntryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val packageName: String,
    val apkmirrorUrl: String,
    val category: String,
    val featured: Boolean,
    val addedAt: Long,
    val notes: String
) {
    fun toModel() = CatalogEntry(id, name, packageName, apkmirrorUrl, category, featured, addedAt, notes)
}

@Entity(tableName = "catalog_state")
data class CatalogState(@PrimaryKey val key: String = "seed-v1")

@Entity(tableName = "favorites")
data class FavoriteEntity(@PrimaryKey val packageName: String)

enum class DownloadStatus { QUEUED, RUNNING, READY, FAILED }

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val status: String = DownloadStatus.QUEUED.name,
    val bytes: Long = 0,
    val total: Long = -1,
    val sharedUri: String? = null,
    val error: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    val ready get() = status == DownloadStatus.READY.name
    val active get() = status == DownloadStatus.QUEUED.name || status == DownloadStatus.RUNNING.name
}

@Entity(tableName = "install_attempts", indices = [Index(value = ["downloadId"], unique = true)])
data class InstallAttempt(
    @PrimaryKey val sessionId: Int,
    val downloadId: String,
    val packageName: String,
    val appName: String,
    val versionName: String?,
    val fileName: String,
    val autoDelete: Boolean,
    val keepFailed: Boolean
)

@Entity(tableName = "install_history", indices = [Index("downloadId")])
data class InstallHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val downloadId: String,
    val packageName: String,
    val appName: String,
    val versionName: String?,
    val fileName: String,
    val status: Int,
    val detail: String?,
    val timestamp: Long = System.currentTimeMillis()
)
