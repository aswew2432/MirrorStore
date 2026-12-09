package com.mirrorstore.download

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.mirrorstore.MainActivity
import com.mirrorstore.R
import com.mirrorstore.installer.extension
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@AndroidEntryPoint
class ApkDownloadService : Service() {
    @Inject lateinit var downloads: DownloadRepository
    @Inject lateinit var transfer: DirectTransfer
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val jobs = mutableMapOf<String, Job>()
    private val canceled = mutableSetOf<String>()
    private var timedOut = false
    private val manager by lazy { getSystemService(NotificationManager::class.java) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        manager.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.downloads), NotificationManager.IMPORTANCE_LOW))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val input = intent ?: return START_NOT_STICKY
        val id = input.getStringExtra(ID)
        if (input.action == CANCEL && id != null) {
            jobs[id]?.let { canceled.add(id); it.cancel(); transfer.cancel(id) }
            if (jobs.isEmpty()) stopSelf(startId)
            return START_NOT_STICKY
        }
        val url = input.getStringExtra(URL)
        if (id == null || url == null) {
            if (jobs.isEmpty()) stopSelf(startId)
            return START_NOT_STICKY
        }
        try {
            ServiceCompat.startForeground(this, NOTIFICATION, notification(),
                if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0)
        } catch (_: RuntimeException) {
            scope.launch { downloads.fail(id, TransferError.START); if (jobs.isEmpty()) stopSelf(startId) }
            return START_NOT_STICKY
        }
        if (id in jobs) return START_NOT_STICKY
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val row = downloads.item(id)?.takeIf { it.active } ?: return@launch
                val file = withContext(Dispatchers.IO) {
                    val dir = downloads.directory(id)
                    if (!dir.mkdirs() && !dir.isDirectory) throw TransferProblem(TransferError.FILE)
                    File(dir, "0.${extension(row.displayName)}")
                }
                val request = WebDownload(url, row.displayName, input.getStringExtra(AGENT), input.getStringExtra(REFERRER))
                transfer.fetch(id, request, file) { bytes, total ->
                    downloads.progress(id, bytes, total)
                    withContext(Dispatchers.Main.immediate) {
                        if (jobs.size == 1 && (Build.VERSION.SDK_INT < 33 ||
                                ContextCompat.checkSelfPermission(this@ApkDownloadService, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)) {
                            runCatching { manager.notify(NOTIFICATION, notification(id, row.displayName, bytes, total)) }
                        }
                    }
                }
                // Once file publishing begins, finish recording the single owner copy even if the UI cancels.
                withContext(NonCancellable) {
                    try { downloads.finish(row, file) }
                    catch (_: IOException) { throw TransferProblem(TransferError.FILE) }
                }
            } catch (e: CancellationException) {
                val error = if (id in canceled && !timedOut) TransferError.CANCELED else TransferError.INTERRUPTED
                withContext(NonCancellable) { downloads.fail(id, error) }
                throw e
            } catch (e: Exception) {
                val error = if (id in canceled) TransferError.CANCELED else (e as? TransferProblem)?.error ?: TransferError.NETWORK
                withContext(NonCancellable) { downloads.fail(id, error) }
            } finally {
                jobs.remove(id)
                canceled.remove(id)
                if (jobs.isEmpty()) stopSelf()
            }
        }
        jobs[id] = job
        job.start()
        return START_NOT_STICKY
    }

    // Android 15+ dataSync FGS time budget exhausted: release foreground immediately.
    override fun onTimeout(startId: Int, fgsType: Int) {
        timedOut = true
        jobs.toMap().forEach { (id, job) -> job.cancel(); transfer.cancel(id) }
        stopSelf()
    }

    override fun onDestroy() {
        jobs.keys.toList().forEach(transfer::cancel)
        scope.cancel()
        super.onDestroy()
    }

    private fun notification(id: String? = null, name: String? = null, bytes: Long = 0, total: Long = -1): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).setAction(MainActivity.ACTION_DOWNLOADS), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_status).setContentTitle(getString(R.string.downloading))
            .setContentText(name ?: getString(R.string.download_running))
            .setOnlyAlertOnce(true).setOngoing(true).setContentIntent(open)
            .setProgress(100, if (total > 0) (bytes * 100 / total).toInt().coerceIn(0, 100) else 0, total <= 0)
            .apply {
                if (id != null) {
                    val cancel = Intent(this@ApkDownloadService, ApkDownloadService::class.java).apply {
                        action = CANCEL
                        data = android.net.Uri.parse("mirrorstore://cancel/$id")
                        putExtra(ID, id)
                    }
                    addAction(0, getString(R.string.cancel), PendingIntent.getService(this@ApkDownloadService, 0, cancel, PendingIntent.FLAG_IMMUTABLE))
                }
            }.build()
    }

    companion object {
        internal const val ID = "id"
        internal const val URL = "url"
        internal const val AGENT = "agent"
        internal const val REFERRER = "referrer"
        internal const val CANCEL = "com.mirrorstore.CANCEL_TRANSFER"
        private const val CHANNEL = "transfers"
        private const val NOTIFICATION = 100
    }
}
