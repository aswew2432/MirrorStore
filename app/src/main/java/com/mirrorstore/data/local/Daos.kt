package com.mirrorstore.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogDao {
    @Query("SELECT * FROM catalog_entries ORDER BY addedAt DESC, name COLLATE NOCASE")
    fun observeAll(): Flow<List<CatalogEntryEntity>>

    @Query("SELECT * FROM catalog_entries WHERE id = :id")
    suspend fun getById(id: String): CatalogEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CatalogEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<CatalogEntryEntity>)

    @Query("DELETE FROM catalog_entries WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM catalog_entries")
    suspend fun deleteAll()

    @Query("SELECT * FROM catalog_entries ORDER BY addedAt DESC, name COLLATE NOCASE")
    suspend fun getAllOnce(): List<CatalogEntryEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM catalog_state)")
    suspend fun seeded(): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun putSeed(state: CatalogState)
}

@Dao
interface FavoriteDao {
    @Query("SELECT packageName FROM favorites")
    fun observeAll(): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE packageName = :pkg)")
    suspend fun has(pkg: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE packageName = :pkg")
    suspend fun remove(pkg: String)

    @Query("DELETE FROM favorites WHERE packageName NOT IN (SELECT packageName FROM catalog_entries)")
    suspend fun prune()
}

@Dao
interface DownloadsDao {
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE id = :id")
    suspend fun get(id: String): DownloadEntity?

    @Insert
    suspend fun insert(entity: DownloadEntity)

    @Update
    suspend fun update(entity: DownloadEntity)

    @Query("UPDATE downloads SET bytes = :bytes, total = :total, status = 'RUNNING' WHERE id = :id")
    suspend fun progress(id: String, bytes: Long, total: Long)

    @Query("SELECT id FROM downloads WHERE status IN ('QUEUED', 'RUNNING')")
    suspend fun interruptedIds(): List<String>

    @Query("UPDATE downloads SET status = 'FAILED', error = 'INTERRUPTED' WHERE status IN ('QUEUED', 'RUNNING')")
    suspend fun markInterrupted()

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface InstallerDao {
    @Query("SELECT * FROM install_attempts ORDER BY sessionId DESC")
    fun observeAttempts(): Flow<List<InstallAttempt>>

    @Query("SELECT * FROM install_attempts WHERE downloadId = :downloadId")
    suspend fun attemptForDownload(downloadId: String): InstallAttempt?

    @Query("SELECT * FROM install_attempts WHERE sessionId = :sessionId")
    suspend fun attempt(sessionId: Int): InstallAttempt?

    @Insert
    suspend fun insertAttempt(entity: InstallAttempt)

    @Query("DELETE FROM install_attempts WHERE sessionId = :sessionId")
    suspend fun removeAttempt(sessionId: Int)

    @Query("SELECT * FROM install_history ORDER BY id DESC LIMIT 200")
    fun observeHistory(): Flow<List<InstallHistoryEntity>>

    @Query("SELECT * FROM install_history WHERE downloadId = :id ORDER BY id DESC LIMIT 1")
    fun observeLatestResult(id: String): Flow<InstallHistoryEntity?>

    @Insert
    suspend fun insertHistory(entity: InstallHistoryEntity)

    @Query("DELETE FROM install_history WHERE id NOT IN (SELECT id FROM install_history ORDER BY id DESC LIMIT 200)")
    suspend fun pruneHistory()

    @Query("DELETE FROM install_history")
    suspend fun clearHistory()
}
