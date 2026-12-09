package com.mirrorstore.installer

import android.app.Activity
import android.content.Intent
import android.widget.Toast
import androidx.core.content.IntentCompat
import com.mirrorstore.R

/** Private entrypoint for the immutable, user-tapped confirmation PendingIntent. */
class InstallConfirmationActivity : Activity() {
    override fun onPostResume() {
        super.onPostResume()
        if (intent.action == InstallerRepository.ACTION_CONFIRM) {
            IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)?.let {
                if (runCatching { startActivity(it) }.isFailure) {
                    Toast.makeText(this, R.string.install_confirmation_unavailable, Toast.LENGTH_LONG).show()
                }
            }
        }
        finish()
    }
}
