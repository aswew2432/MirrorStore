package com.mirrorstore.download

import com.mirrorstore.installer.extension
import java.net.URI
import java.net.URLDecoder

internal val packageExtensions = setOf("apk", "apkm", "xapk")

object DownloadNames {
    fun isPackage(name: String): Boolean = extension(name) in packageExtensions

    fun guess(url: String, disposition: String?, mime: String?): String? {
        val encoded = disposition?.let { utf8Name.find(it) }?.groupValues?.get(1)
        val plain = disposition?.let { plainName.find(it) }?.let { it.groups[1]?.value ?: it.groups[2]?.value }
        val path = runCatching { URI(url).path.orEmpty().substringAfterLast('/') }.getOrNull()
        val ext = when (mime?.substringBefore(';')?.trim()?.lowercase()) {
            "application/vnd.android.package-archive" -> "apk"
            "application/x-apkm", "application/vnd.apkmirror.package-archive" -> "apkm"
            "application/x-xapk" -> "xapk"
            else -> null
        }
        return listOfNotNull(encoded?.let { decode(it) }, plain, path).map { it.trim() }
            .firstOrNull(::isPackage)?.let(::safe) ?: ext?.let { "package.$it" }
    }

    internal fun safe(name: String): String {
        val suffix = extension(name)
        val stem = name.substringBeforeLast('.').replace(Regex("[\\p{C}/\\\\]"), "_")
            .trim(' ', '.').take(100).ifEmpty { "package" }
        return "$stem.$suffix"
    }

    private fun decode(raw: String) = runCatching { URLDecoder.decode(raw.replace("+", "%2B"), "UTF-8") }.getOrNull()
    private val utf8Name = Regex("(?i)(?:^|;)\\s*filename\\*\\s*=\\s*UTF-8'[^']*'([^;]+)")
    private val plainName = Regex("(?i)(?:^|;)\\s*filename\\s*=\\s*(?:\"([^\"]+)\"|([^;]+))")
}
