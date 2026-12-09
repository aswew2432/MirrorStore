package com.mirrorstore.download

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import com.mirrorstore.data.local.AppDatabase
import com.mirrorstore.data.local.DownloadEntity
import com.mirrorstore.data.local.DownloadStatus
import com.mirrorstore.data.local.SettingsRepository
import com.mirrorstore.domain.model.DownloadLocation
import com.mirrorstore.installer.ApkProblem
import com.mirrorstore.installer.MAX_PAYLOAD
import com.mirrorstore.installer.MAX_SPLITS
import com.mirrorstore.installer.copyApkBytes
import com.mirrorstore.installer.extension
import com.mirrorstore.installer.requireSpace
import com.mirrorstore.web.StoreLinks
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal enum class TransferError { INTERRUPTED, CANCELED, NETWORK, STORAGE, NOT_PACKAGE, LIMIT, START, FILE }

data class WebDownload(val url: String, val name: String, val userAgent: String?, val referrer: String?)
data class FoundPackage(val uri: Uri, val name: String, val bytes: Long)

@Singleton
class DownloadRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val db: AppDatabase,
    private val settings: SettingsRepository
) {
    private val dao = db.downloadsDao()
    private val init = Mutex()
    private var initialized = false
    val items = flow { initialize(); emitAll(dao.observeAll()) }

    private suspend fun initialize() = init.withLock {
        if (!initialized) {
            withContext(Dispatchers.IO) { dao.interruptedIds().forEach { directory(it).deleteRecursively() } }
            dao.markInterrupted()
            initialized = true
        }
    }

    internal fun directory(id: String): File {
        require(runCatching { UUID.fromString(id).toString() }.getOrNull() == id)
        return File(context.filesDir, "packages/$id")
    }

    suspend fun enqueue(request: WebDownload): String {
        require(StoreLinks.isDownloadLink(request.url) && DownloadNames.isPackage(request.name))
        initialize()
        val row = DownloadEntity(UUID.randomUUID().toString(), DownloadNames.safe(request.name))
        dao.insert(row)
        val action = Intent(context, ApkDownloadService::class.java).apply {
            putExtra(ApkDownloadService.ID, row.id)
            putExtra(ApkDownloadService.URL, request.url)
            putExtra(ApkDownloadService.AGENT, request.userAgent)
            putExtra(ApkDownloadService.REFERRER, request.referrer)
        }
        try {
            withContext(Dispatchers.Main.immediate) { ContextCompat.startForegroundService(context, action) }
        } catch (e: CancellationException) {
            withContext(NonCancellable) { fail(row.id, TransferError.INTERRUPTED) }
            throw e
        } catch (e: RuntimeException) {
            fail(row.id, TransferError.START)
            throw e
        }
        return row.id
    }

    internal suspend fun item(id: String): DownloadEntity? { initialize(); return dao.get(id) }
    internal suspend fun progress(id: String, written: Long, total: Long) = dao.progress(id, written, total)

    internal suspend fun finish(row: DownloadEntity, file: File) = withContext(Dispatchers.IO) {
        val size = file.length()
        val shared = if (Build.VERSION.SDK_INT >= 29 && settings.settings.first().downloadLocation == DownloadLocation.SHARED) {
            publish(file, row.displayName)
        } else null
        try {
            dao.update(row.copy(status = DownloadStatus.READY.name, bytes = size, total = size, sharedUri = shared?.toString()))
        } catch (e: Exception) {
            shared?.let { runCatching { context.contentResolver.delete(it, null, null) } }
            throw e
        }
        if (shared != null) file.delete()
    }

    @RequiresApi(29)
    private fun publish(file: File, name: String): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, if (extension(name) == "apk") "application/vnd.android.package-archive" else "application/octet-stream")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/MirrorStore/")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: throw IOException()
        try {
            resolver.openOutputStream(uri)?.use { dest -> file.inputStream().use { it.copyTo(dest) } } ?: throw IOException()
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            return uri
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
    }

    internal suspend fun fail(id: String, reason: TransferError) = withContext(Dispatchers.IO) {
        val row = dao.get(id) ?: return@withContext
        if (row.ready) return@withContext
        directory(id).deleteRecursively()
        dao.update(row.copy(status = DownloadStatus.FAILED.name, error = reason.name))
    }

    fun cancel(id: String) {
        runCatching { context.startService(Intent(context, ApkDownloadService::class.java).apply {
            action = ApkDownloadService.CANCEL
            putExtra(ApkDownloadService.ID, id)
        }) }
    }

    /** Copies user-selected documents; never modifies the originals. A multi-selection is one split set. */
    suspend fun import(uris: List<Uri>): String = withContext(Dispatchers.IO) {
        initialize()
        if (uris.isEmpty() || uris.size > MAX_SPLITS) throw ApkProblem(ApkProblem.Reason.LIMIT)
        val sources = uris.distinct().map { source(it) }
        if (sources.any { !DownloadNames.isPackage(it.name) } ||
            (sources.size > 1 && sources.any { extension(it.name) != "apk" })) throw ApkProblem(ApkProblem.Reason.PARSE)
        val id = UUID.randomUUID().toString()
        val display = DownloadNames.safe(sources.first().name)
        val dir = directory(id)
        dao.insert(DownloadEntity(id, display))
        try {
            if (!dir.mkdirs()) throw IOException()
            var sum = 0L
            val known = sources.all { it.bytes > 0 }
            val total = if (known) {
                if (sources.any { it.bytes > MAX_PAYLOAD } || sources.sumOf { it.bytes } > MAX_PAYLOAD) {
                    throw ApkProblem(ApkProblem.Reason.LIMIT)
                }
                sources.sumOf { it.bytes }.also { requireSpace(dir, it) }
            } else -1L
            var last = 0L
            sources.forEachIndexed { index, item ->
                val output = File(dir, "$index.${extension(item.name)}")
                val bytes = open(item.uri).use { input ->
                    copyApkBytes(input, output, MAX_PAYLOAD - sum) { written ->
                        val now = android.os.SystemClock.elapsedRealtime()
                        if (now - last >= 400) { dao.progress(id, sum + written, total); last = now }
                    }
                }
                sum += bytes
            }
            dao.update(DownloadEntity(id, display, DownloadStatus.READY.name, sum, sum))
            id
        } catch (e: Exception) {
            withContext(NonCancellable) {
                dir.deleteRecursively()
                dao.delete(id)
            }
            throw e
        }
    }

    internal fun open(uri: Uri) = when (uri.scheme) {
        "file" -> legacyFile(uri).inputStream()
        "content" -> context.contentResolver.openInputStream(uri) ?: throw IOException()
        else -> throw IOException()
    }

    private fun source(uri: Uri): FoundPackage {
        if (uri.scheme == "file") {
            val file = legacyFile(uri)
            return FoundPackage(uri, file.name, file.length())
        }
        if (uri.scheme != "content") throw IOException()
        val columns = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        return context.contentResolver.query(uri, columns, null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) throw IOException()
            val name = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let { cursor.getString(it) }
                ?: throw IOException()
            val bytes = cursor.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 && !cursor.isNull(it) }?.let { cursor.getLong(it) } ?: -1L
            FoundPackage(uri, name, bytes)
        } ?: throw IOException()
    }

    suspend fun remove(id: String) = withContext(Dispatchers.IO) {
        val row = item(id) ?: return@withContext
        if (row.active || db.installerDao().attemptForDownload(id) != null) return@withContext
        row.sharedUri?.let { context.contentResolver.delete(Uri.parse(it), null, null) }
        val dir = directory(id)
        if (dir.exists() && !dir.deleteRecursively()) throw IOException()
        dao.delete(id)
    }

    @Suppress("DEPRECATION")
    private fun legacyRoot() = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).canonicalFile

    private fun legacyFile(uri: Uri): File {
        if (Build.VERSION.SDK_INT >= 29) throw IOException()
        val candidate = File(uri.path ?: throw IOException()).canonicalFile
        if (candidate.parentFile != legacyRoot() || !candidate.isFile) throw IOException()
        return candidate
    }

    suspend fun linkFolder(uri: Uri?) = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val old = settings.downloadTree.first()?.let(Uri::parse)
        if (old == uri) return@withContext
        uri?.let { resolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        settings.setDownloadTree(uri?.toString())
        old?.let { runCatching { resolver.releasePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
    }

    suspend fun detect(): List<FoundPackage> = withContext(Dispatchers.IO) {
        val tree = settings.downloadTree.first()
        val found = if (tree != null) {
            val root = DocumentFile.fromTreeUri(context, Uri.parse(tree)) ?: throw IOException()
            if (!root.canRead()) throw IOException()
            root.listFiles().asSequence().filter { it.isFile }.mapNotNull { file ->
                file.name?.takeIf(DownloadNames::isPackage)?.let { FoundPackage(file.uri, it, file.length()) }
            }.take(100).toList()
        } else if (Build.VERSION.SDK_INT < 29 && ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED) {
            legacyRoot().listFiles().orEmpty().asSequence().filter { it.isFile && DownloadNames.isPackage(it.name) }
                .filter { it.canonicalFile.parentFile == legacyRoot() }.take(100)
                .map { FoundPackage(Uri.fromFile(it), it.name, it.length()) }.toList()
        } else emptyList()
        val ownShared = dao.observeAll().first().mapNotNull { it.sharedUri }.toSet()
        found.filterNot { it.uri.toString() in ownShared }.sortedBy { it.name.lowercase() }
    }
}
