package com.mirrorstore.web

import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

object StoreLinks {
    const val HOME = "https://www.apkmirror.com/"

    fun httpsHost(raw: String): String? {
        val uri = runCatching { URI(raw) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true) || uri.userInfo != null) return null
        return uri.host?.lowercase(Locale.ROOT)?.trimEnd('.')
    }

    private fun isMirrorHost(host: String) = host == "apkmirror.com" || host.endsWith(".apkmirror.com")

    /** Catalog bookmarks stay on the real site; lookalike domains aren't accepted. */
    fun isCatalogLink(raw: String): Boolean = httpsHost(raw) in setOf("apkmirror.com", "www.apkmirror.com") &&
        standardPort(raw)

    /** Direct transfers may use APKMirror-owned subdomains. Never forward across that boundary. */
    fun isDownloadLink(raw: String): Boolean = httpsHost(raw)?.let(::isMirrorHost) == true && standardPort(raw)

    fun isRemoteCatalog(raw: String): Boolean = httpsHost(raw)?.let { !isMirrorHost(it) } == true

    private fun standardPort(raw: String): Boolean = URI(raw).port in setOf(-1, 443)

    fun search(query: String): String = HOME + "?s=" +
        URLEncoder.encode(query.trim(), StandardCharsets.UTF_8.name())
}
