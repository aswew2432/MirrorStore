package com.mirrorstore.installer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.core.content.IntentCompat
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@AndroidEntryPoint
class InstallResultReceiver : BroadcastReceiver() {
    @Inject lateinit var installer: InstallerRepository

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != InstallerRepository.ACTION_RESULT || !intent.hasExtra(PackageInstaller.EXTRA_STATUS)) return
        val id = intent.data?.lastPathSegment?.toIntOrNull() ?: return
        if (intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, id) != id) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                    val confirmation = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                    if (confirmation != null) installer.pending(id, confirmation)
                    else installer.result(id, PackageInstaller.STATUS_FAILURE, null)
                } else installer.result(id, status, intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE))
            } finally {
                result.finish()
            }
        }
    }
}
