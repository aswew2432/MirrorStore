package com.mirrorstore.ui.library

import android.content.pm.PackageInstaller
import androidx.annotation.StringRes
import com.mirrorstore.R
import com.mirrorstore.installer.ApkProblem

@StringRes
internal fun apkError(error: Throwable?) = when ((error as? ApkProblem)?.reason) {
    ApkProblem.Reason.STORAGE -> R.string.error_storage
    ApkProblem.Reason.ABI -> R.string.error_abi
    ApkProblem.Reason.SDK -> R.string.error_sdk
    ApkProblem.Reason.LOW_TARGET -> R.string.error_low_target
    ApkProblem.Reason.MISSING_BASE -> R.string.error_base
    ApkProblem.Reason.SPLIT_SET -> R.string.error_split_set
    ApkProblem.Reason.LIMIT -> R.string.error_file_limit
    ApkProblem.Reason.PERMISSION -> R.string.error_unknown_apps
    ApkProblem.Reason.SESSION -> R.string.error_session
    ApkProblem.Reason.PARSE -> R.string.error_parse
    null -> R.string.error_file
}

@StringRes
internal fun installStatus(status: Int) = when (status) {
    PackageInstaller.STATUS_SUCCESS -> R.string.install_success
    PackageInstaller.STATUS_FAILURE_ABORTED -> R.string.install_aborted
    PackageInstaller.STATUS_FAILURE_BLOCKED -> R.string.install_blocked
    PackageInstaller.STATUS_FAILURE_CONFLICT -> R.string.install_conflict
    PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> R.string.install_incompatible
    PackageInstaller.STATUS_FAILURE_INVALID -> R.string.error_parse
    PackageInstaller.STATUS_FAILURE_STORAGE -> R.string.error_storage
    PackageInstaller.STATUS_FAILURE_TIMEOUT -> R.string.install_timed_out
    else -> R.string.install_failed
}

@StringRes
internal fun downloadError(error: String?) = when (error) {
    "INTERRUPTED" -> R.string.download_interrupted
    "CANCELED" -> R.string.download_canceled
    "STORAGE" -> R.string.error_storage
    "LIMIT" -> R.string.error_file_limit
    "NOT_PACKAGE" -> R.string.download_not_package
    "FILE" -> R.string.error_file
    "START" -> R.string.download_start_failed
    else -> R.string.download_failed
}
