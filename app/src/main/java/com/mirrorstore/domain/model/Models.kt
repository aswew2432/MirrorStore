package com.mirrorstore.domain.model

import kotlinx.serialization.Serializable

/** Editable, local metadata. This never represents a scraped search result. */
data class CatalogEntry(
    val id: String,
    val name: String,
    val packageName: String,
    val apkmirrorUrl: String,
    val category: String = "Apps",
    val featured: Boolean = false,
    val addedAt: Long = 0L,
    val notes: String = ""
) {
    fun toDto() = CatalogEntryDto(name, packageName, apkmirrorUrl, category, featured, notes)
}

@Serializable
data class CatalogFile(val version: Int = 1, val entries: List<CatalogEntryDto>)

@Serializable
data class CatalogEntryDto(
    val name: String,
    val packageName: String,
    val apkmirrorUrl: String,
    val category: String = "Apps",
    val featured: Boolean = false,
    val notes: String = ""
)

data class InstalledApp(val versionName: String?, val versionCode: Long)

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class LinkTarget { WEBVIEW, EXTERNAL_BROWSER }
enum class DownloadLocation { PRIVATE, SHARED }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val accentSeed: Long? = null,
    val amoledBlack: Boolean = false,
    val languageTag: String = "system",
    val downloadLocation: DownloadLocation = DownloadLocation.PRIVATE,
    val autoDeleteAfterInstall: Boolean = false,
    val wifiOnlyWarning: Boolean = true,
    val preferredAbi: String = "auto",
    val keepFileAfterFailedInstall: Boolean = true,
    val remoteCatalogUrl: String = "",
    val openLinksIn: LinkTarget = LinkTarget.WEBVIEW,
    val desktopSite: Boolean = false,
    val signatureVerification: Boolean = true
)
