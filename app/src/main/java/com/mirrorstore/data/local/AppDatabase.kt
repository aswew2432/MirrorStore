package com.mirrorstore.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [CatalogEntryEntity::class, CatalogState::class, FavoriteEntity::class,
        DownloadEntity::class, InstallAttempt::class, InstallHistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun catalogDao(): CatalogDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun downloadsDao(): DownloadsDao
    abstract fun installerDao(): InstallerDao
}
