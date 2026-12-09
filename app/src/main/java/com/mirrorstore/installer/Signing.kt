package com.mirrorstore.installer

import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest

@Suppress("DEPRECATION")
internal val signatureFlags get() = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES

@Suppress("DEPRECATION")
internal fun PackageInfo.signers(current: Boolean = true): Set<String> {
    val values = if (Build.VERSION.SDK_INT >= 28) signingInfo?.let {
        if (current) it.apkContentsSigners else if (it.hasMultipleSigners()) null else it.signingCertificateHistory
    } else if (current) signatures else null
    return values.orEmpty().map { signature ->
        MessageDigest.getInstance("SHA-256").digest(signature.toByteArray()).joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }.toSet()
}
