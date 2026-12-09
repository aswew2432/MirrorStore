package com.mirrorstore.ui.library

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageInstaller
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mirrorstore.R
import com.mirrorstore.installer.SigningCheck
import com.mirrorstore.ui.components.ScreenBar
import com.mirrorstore.ui.components.SectionHeading
import com.mirrorstore.ui.components.StateCard

@Composable
internal fun InstallScreen(vm: InstallViewModel, back: () -> Unit, notifications: () -> Unit) {
    val review by vm.prepared.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    val sending by vm.sending.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val result by vm.latest.collectAsStateWithLifecycle()
    val attempt by vm.attempt.collectAsStateWithLifecycle()
    val revision by vm.confirmationChanges.collectAsStateWithLifecycle()
    val confirmation = remember(attempt, revision) { attempt?.let { vm.confirmation(it.sessionId) } }
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(vm.canInstall()) }
    var cancel by rememberSaveable { mutableStateOf(false) }
    var launchError by rememberSaveable { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { allowed = vm.canInstall() }
    Column(Modifier.fillMaxSize()) {
        ScreenBar(stringResource(R.string.review_install), back)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (sending || loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            val active = attempt
            val prepared = review
            val outcome = result
            if (active != null) {
                SectionHeading(active.appName, active.packageName)
                StateCard(Icons.Rounded.Security, stringResource(R.string.install_pending), stringResource(R.string.install_pending_hint))
                Button({
                    if (confirmation != null) {
                        launchError = runCatching {
                            val activity = context.findActivity() ?: throw IllegalStateException("Missing activity")
                            activity.startIntentSenderForResult(confirmation.intentSender, 0, null, 0, 0, 0)
                        }.isFailure
                    }
                }, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = confirmation != null && !sending) {
                    Text(stringResource(R.string.continue_install))
                }
                Text(stringResource(if (launchError) R.string.install_confirmation_unavailable else R.string.install_pending_recovery),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton({ cancel = true }, Modifier.heightIn(min = 48.dp), enabled = !sending) { Text(stringResource(R.string.cancel_session)) }
                error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
            } else {
                if (outcome != null) {
                    val success = outcome.status == PackageInstaller.STATUS_SUCCESS
                    StateCard(if (success) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                        stringResource(installStatus(outcome.status)), outcome.detail?.takeIf { it.isNotBlank() } ?: outcome.appName)
                }
                if (prepared != null) {
                    SectionHeading(prepared.appName, prepared.packageName)
                    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(prepared.fileName, style = MaterialTheme.typography.titleMedium)
                            prepared.versionName?.let { Text(stringResource(R.string.version_value, it)) }
                            Text(stringResource(R.string.sdk_value, prepared.minSdk))
                            Text(stringResource(R.string.install_size, prepared.fileCount, Formatter.formatFileSize(context, prepared.bytes)))
                            prepared.abi?.let { Text(stringResource(R.string.abi_value, it)) }
                        }
                    }
                    vm.expected?.takeIf { it != prepared.packageName }?.let { expected ->
                        Text(stringResource(R.string.different_package, expected), color = MaterialTheme.colorScheme.error)
                    }
                    if (prepared.hasObb) Text(stringResource(R.string.obb_warning),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    val signing = signingLabel(prepared.signing)
                    Text(stringResource(signing), style = MaterialTheme.typography.bodyMedium,
                        color = if (prepared.signing == SigningCheck.MISMATCH) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!allowed) {
                        Text(stringResource(R.string.error_unknown_apps))
                        FilledTonalButton({ launchError = runCatching { context.startActivity(vm.permissionIntent()) }.isFailure },
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.allow_unknown_apps)) }
                    } else Button({ vm.submit(); notifications() }, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !sending && !loading) {
                        Text(stringResource(R.string.install))
                    }
                    if (launchError) Text(stringResource(R.string.install_confirmation_unavailable), color = MaterialTheme.colorScheme.error)
                }
                if (!loading && prepared == null && outcome != null && error == null && outcome.status != PackageInstaller.STATUS_SUCCESS) {
                    FilledTonalButton(vm::prepare, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.retry)) }
                }
                if (loading && prepared == null) Text(stringResource(R.string.checking_package), style = MaterialTheme.typography.bodyMedium)
                error?.takeIf { outcome == null || prepared != null }?.let {
                    StateCard(Icons.Rounded.ErrorOutline, stringResource(R.string.something_wrong), stringResource(it),
                        action = stringResource(R.string.retry), onAction = vm::prepare)
                }
                TextButton(back, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.done)) }
            }
        }
    }
    if (cancel && attempt != null) AlertDialog(onDismissRequest = { cancel = false }, title = { Text(stringResource(R.string.cancel_session)) },
        text = { Text(stringResource(R.string.cancel_session_hint)) },
        confirmButton = { TextButton({ cancel = false; attempt?.let { vm.cancel(it.sessionId) } }) { Text(stringResource(R.string.cancel_session)) } },
        dismissButton = { TextButton({ cancel = false }) { Text(stringResource(R.string.dismiss)) } })
}

private fun signingLabel(check: SigningCheck) = when (check) {
    SigningCheck.NEW_OR_NOT_VISIBLE -> R.string.signature_no_installed
    SigningCheck.MATCH -> R.string.signature_match
    SigningCheck.ROTATION -> R.string.signature_rotation
    SigningCheck.MISMATCH -> R.string.signature_mismatch
    SigningCheck.UNKNOWN -> R.string.signature_unknown
    SigningCheck.DISABLED -> R.string.signature_disabled
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
