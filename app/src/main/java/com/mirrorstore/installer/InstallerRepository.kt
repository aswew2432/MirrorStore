package com.mirrorstore.installer

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.room.withTransaction
import com.mirrorstore.R
import com.mirrorstore.data.DeviceApps
import com.mirrorstore.data.local.AppDatabase
import com.mirrorstore.data.local.InstallAttempt
import com.mirrorstore.data.local.InstallHistoryEntity
import com.mirrorstore.data.local.SettingsRepository
import com.mirrorstore.download.DownloadRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.Closeable
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class PreparedInstall internal constructor(
    val downloadId: String,
    val fileName: String,
    val appName: String,
    val packageName: String,
    val versionName: String?,
    val minSdk: Int,
    val abi: String?,
    val signing: SigningCheck,
    val hasObb: Boolean,
    internal val parts: List<File>,
    private val staging: File
) : Closeable {
    val bytes get() = parts.sumOf { it.length() }
    val fileCount get() = parts.size
    override fun close() { staging.deleteRecursively() }
}

@Singleton
class InstallerRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val db: AppDatabase,
    private val settingsRepository: SettingsRepository,
    private val downloads: DownloadRepository,
    private val deviceApps: DeviceApps
) {
    private val dao = db.installerDao()
    private val packageManager = context.packageManager
    private val installer = packageManager.packageInstaller
    private val journal = Mutex()
    private val submissions = Mutex()
    private val stagingLock = Mutex()
    private var stagingCleaned = false
    private val stagingRoot get() = File(context.cacheDir, "install-review")
    val attempts = dao.observeAttempts()
    val history = dao.observeHistory()
    val confirmationChanges = MutableStateFlow(0)
    private val liveConfirmations = mutableMapOf<Int, PendingIntent>()

    fun latestResult(id: String) = dao.observeLatestResult(id)
    suspend fun pendingInstall(id: String) = dao.attemptForDownload(id) != null
    suspend fun clearHistory() = dao.clearHistory()
    fun allowed(): Boolean = packageManager.canRequestPackageInstalls()
    fun permissionIntent() = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))

    @Suppress("DEPRECATION")
    suspend fun prepare(id: String): PreparedInstall = withContext(Dispatchers.IO) {
        val row = downloads.item(id)?.takeIf { it.ready } ?: throw ApkProblem(ApkProblem.Reason.PARSE)
        val settings = settingsRepository.settings.first()
        val dir = stagingLock.withLock {
            if (!stagingCleaned) {
                stagingRoot.deleteRecursively()
                stagingRoot.mkdirs()
                stagingCleaned = true
            }
            java.nio.file.Files.createTempDirectory(stagingRoot.toPath(), "review-").toFile()
        }
        try {
            val sources: List<File> = if (row.sharedUri != null) {
                if (row.bytes > MAX_PAYLOAD) throw ApkProblem(ApkProblem.Reason.LIMIT)
                requireSpace(dir, row.bytes.coerceAtLeast(0))
                val input = File(dir, "shared.${extension(row.displayName)}")
                downloads.open(Uri.parse(row.sharedUri)).use { copyApkBytes(it, input) }
                listOf(input)
            } else {
                downloads.directory(id).listFiles()?.filter { it.isFile }?.sortedBy { it.name }.orEmpty()
            }
            if (sources.isEmpty()) throw ApkProblem(ApkProblem.Reason.PARSE)
            val archiveContents = if (sources.size == 1 && extension(sources.single().name) in setOf("xapk", "apkm")) {
                PackageArchives.unpack(sources.single(), dir)
            } else ArchiveContents(sources)
            val plan = selectParts(archiveContents.apks.map(PackageArchives::readPart), Build.VERSION.SDK_INT,
                Build.SUPPORTED_ABIS.toList(), settings.preferredAbi)
            val files = plan.parts.map { it.file }
            requireSpace(context.filesDir, files.sumOf { it.length() })
            val manifest = plan.base.manifest
            val archive = packageManager.getPackageArchiveInfo(plan.base.file.absolutePath, if (settings.signatureVerification) signatureFlags else 0)
            val installed = try { packageManager.getPackageInfo(manifest.packageName, if (settings.signatureVerification) signatureFlags else 0) }
                catch (_: PackageManager.NameNotFoundException) { null }
            val targetFloor = when { Build.VERSION.SDK_INT >= 35 -> 24; Build.VERSION.SDK_INT == 34 -> 23; else -> 0 }
            if (installed == null && (manifest.targetSdk ?: manifest.minSdk) < targetFloor) {
                throw ApkProblem(ApkProblem.Reason.LOW_TARGET)
            }
            val signing = when {
                !settings.signatureVerification -> SigningCheck.DISABLED
                installed == null -> SigningCheck.NEW_OR_NOT_VISIBLE
                archive == null -> SigningCheck.UNKNOWN
                else -> compareSigners(installed.signers(), archive.signers(), archive.signers(current = false))
            }
            val label = archive?.applicationInfo?.let { info ->
                info.sourceDir = plan.base.file.absolutePath
                info.publicSourceDir = plan.base.file.absolutePath
                runCatching { packageManager.getApplicationLabel(info).toString().take(128) }.getOrNull()
            } ?: manifest.packageName
            coroutineContext.ensureActive()
            PreparedInstall(id, row.displayName, label, manifest.packageName, archive?.versionName ?: manifest.versionName,
                plan.parts.maxOf { it.manifest.minSdk }, plan.abi, signing, archiveContents.hasObb, files, dir)
        } catch (e: Exception) {
            dir.deleteRecursively()
            when (e) {
                is CancellationException, is ApkProblem -> throw e
                else -> throw ApkProblem(ApkProblem.Reason.PARSE)
            }
        }
    }

    suspend fun commit(prepared: PreparedInstall): Int = withContext(Dispatchers.IO) {
        submissions.withLock {
            if (!allowed()) throw ApkProblem(ApkProblem.Reason.PERMISSION)
            if (pendingInstall(prepared.downloadId)) throw ApkProblem(ApkProblem.Reason.SESSION)
            val bytes = prepared.bytes
            if (bytes <= 0) throw ApkProblem(ApkProblem.Reason.PARSE)
            requireSpace(context.filesDir, bytes)
            val settings = settingsRepository.settings.first()
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(prepared.packageName)
                setSize(bytes)
                if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
                if (Build.VERSION.SDK_INT >= 33) setPackageSource(PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE)
            }
            val id = try { installer.createSession(params) }
                catch (_: IOException) { throw ApkProblem(ApkProblem.Reason.SESSION) }
                catch (_: SecurityException) { throw ApkProblem(ApkProblem.Reason.PERMISSION) }
            try {
                installer.openSession(id).use { session ->
                    prepared.parts.forEachIndexed { index, file ->
                        session.openWrite(if (index == 0) "base.apk" else "split_$index.apk", 0, file.length()).use { out ->
                            file.inputStream().use { input ->
                                val buffer = ByteArray(64 * 1024)
                                while (true) {
                                    coroutineContext.ensureActive()
                                    val n = input.read(buffer)
                                    if (n < 0) break
                                    out.write(buffer, 0, n)
                                }
                            }
                            session.fsync(out)
                        }
                    }
                    // Do not hold the callback lock while copying large files into a session.
                    journal.withLock {
                        dao.insertAttempt(InstallAttempt(id, prepared.downloadId, prepared.packageName, prepared.appName,
                            prepared.versionName, prepared.fileName, settings.autoDeleteAfterInstall, settings.keepFileAfterFailedInstall))
                        val result = Intent(context, InstallResultReceiver::class.java).setAction(ACTION_RESULT)
                            .setData(Uri.parse("mirrorstore://install/$id"))
                        val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                        session.commit(PendingIntent.getBroadcast(context, id, result, flags).intentSender)
                    }
                }
            } catch (e: Exception) {
                withContext(NonCancellable) {
                    runCatching { installer.abandonSession(id) }
                    dao.removeAttempt(id)
                }
                if (e is CancellationException) throw e
                if (e is SecurityException && !allowed()) throw ApkProblem(ApkProblem.Reason.PERMISSION)
                requireSpace(context.filesDir, bytes)
                throw ApkProblem(ApkProblem.Reason.SESSION)
            }
            id
        }
    }

    /** Only launched in response to a visible Continue button or a system notification tap. */
    fun confirmation(sessionId: Int): PendingIntent? = synchronized(liveConfirmations) {
        liveConfirmations[sessionId] ?: PendingIntent.getActivity(context, sessionId, confirmationIntent(sessionId),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun confirmationIntent(id: Int) = Intent(context, InstallConfirmationActivity::class.java)
        .setAction(ACTION_CONFIRM).setData(Uri.parse("mirrorstore://confirm/$id"))

    internal suspend fun pending(sessionId: Int, confirmation: Intent) = journal.withLock {
        val attempt = dao.attempt(sessionId) ?: return@withLock
        val launch = PendingIntent.getActivity(context, sessionId, confirmationIntent(sessionId).putExtra(Intent.EXTRA_INTENT, confirmation),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        synchronized(liveConfirmations) { liveConfirmations[sessionId] = launch }
        confirmationChanges.update { it + 1 }
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.installation), NotificationManager.IMPORTANCE_DEFAULT))
        val notifications = NotificationManagerCompat.from(context)
        if (notifications.areNotificationsEnabled() && (Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)) runCatching {
            notifications.notify(TAG, sessionId, NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_status).setContentTitle(context.getString(R.string.continue_install))
                .setContentText(attempt.appName).setAutoCancel(true).setContentIntent(launch).build())
        }
        Unit
    }

    suspend fun cancel(sessionId: Int) = withContext(Dispatchers.IO) {
        journal.withLock {
            val attempt = dao.attempt(sessionId) ?: return@withLock
            val info = installer.getSessionInfo(sessionId)
            if (info != null) installer.abandonSession(sessionId)
            complete(attempt, PackageInstaller.STATUS_FAILURE_ABORTED, null)
        }
    }

    internal suspend fun result(sessionId: Int, status: Int, message: String?) = journal.withLock {
        val attempt = dao.attempt(sessionId) ?: return@withLock
        complete(attempt, status, message)
    }

    private suspend fun complete(attempt: InstallAttempt, status: Int, message: String?) {
        db.withTransaction {
            dao.insertHistory(InstallHistoryEntity(downloadId = attempt.downloadId, packageName = attempt.packageName,
                appName = attempt.appName, versionName = attempt.versionName, fileName = attempt.fileName,
                status = status, detail = message?.take(300)?.replace(Regex("[\\p{Cntrl}]"), " ")))
            dao.removeAttempt(attempt.sessionId)
            dao.pruneHistory()
        }
        confirmation(attempt.sessionId)?.cancel()
        synchronized(liveConfirmations) { liveConfirmations.remove(attempt.sessionId) }
        confirmationChanges.update { it + 1 }
        context.getSystemService(NotificationManager::class.java).cancel(TAG, attempt.sessionId)
        deviceApps.refresh()
        val success = status == PackageInstaller.STATUS_SUCCESS
        if ((success && attempt.autoDelete) || (!success && !attempt.keepFailed)) {
            try { downloads.remove(attempt.downloadId) } catch (e: CancellationException) { throw e } catch (_: Exception) { /* library keeps the copy */ }
        }
    }

    companion object {
        internal const val ACTION_RESULT = "com.mirrorstore.INSTALL_RESULT"
        internal const val ACTION_CONFIRM = "com.mirrorstore.CONFIRM_INSTALL"
        private const val CHANNEL = "installs"
        private const val TAG = "install-confirmation"
    }
}
