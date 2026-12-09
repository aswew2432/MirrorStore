package com.mirrorstore.di

import android.content.Context
import androidx.room.Room
import com.mirrorstore.data.CatalogRepository
import com.mirrorstore.data.local.AppDatabase
import com.mirrorstore.domain.CatalogStore
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "mirrorstore.db").build()

    @Provides @Singleton
    fun client(): OkHttpClient = OkHttpClient.Builder()
        .followRedirects(false).followSslRedirects(false)
        .connectTimeout(20, TimeUnit.SECONDS).readTimeout(35, TimeUnit.SECONDS)
        .build()

    @Provides @Singleton
    fun json(): Json = Json { prettyPrint = true; encodeDefaults = true; ignoreUnknownKeys = true }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class StoreBindings {
    @Binds abstract fun catalogStore(repository: CatalogRepository): CatalogStore
}
