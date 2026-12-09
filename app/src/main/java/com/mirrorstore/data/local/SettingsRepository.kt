package com.mirrorstore.data.local

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mirrorstore.domain.model.AppSettings
import com.mirrorstore.domain.model.DownloadLocation
import com.mirrorstore.domain.model.LinkTarget
import com.mirrorstore.domain.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "settings")
private val K_THEME = stringPreferencesKey("theme_mode")
private val K_DYNAMIC = booleanPreferencesKey("dynamic_color")
private val K_ACCENT = longPreferencesKey("accent_seed")
private val K_AMOLED = booleanPreferencesKey("amoled_black")
private val K_LANG = stringPreferencesKey("language_tag")
private val K_DL_LOC = stringPreferencesKey("download_location")
private val K_AUTO_DELETE = booleanPreferencesKey("auto_delete")
private val K_WIFI_WARN = booleanPreferencesKey("wifi_only_warning")
private val K_ABI = stringPreferencesKey("preferred_abi")
private val K_KEEP_FAILED = booleanPreferencesKey("keep_failed")
private val K_REMOTE = stringPreferencesKey("remote_catalog_url")
private val K_LINKS = stringPreferencesKey("open_links_in")
private val K_DESKTOP = booleanPreferencesKey("desktop_site")
private val K_SIG = booleanPreferencesKey("signature_verification")
private val K_TREE = stringPreferencesKey("download_tree")

private inline fun <reified E : Enum<E>> enumOr(value: String?, fallback: E) =
    enumValues<E>().firstOrNull { it.name == value } ?: fallback

private fun Preferences.readSettings() = AppSettings(
    themeMode = enumOr(this[K_THEME], ThemeMode.SYSTEM),
    dynamicColor = this[K_DYNAMIC] ?: true,
    accentSeed = this[K_ACCENT],
    amoledBlack = this[K_AMOLED] ?: false,
    languageTag = this[K_LANG] ?: "system",
    downloadLocation = enumOr(this[K_DL_LOC], DownloadLocation.PRIVATE),
    autoDeleteAfterInstall = this[K_AUTO_DELETE] ?: false,
    wifiOnlyWarning = this[K_WIFI_WARN] ?: true,
    preferredAbi = this[K_ABI] ?: "auto",
    keepFileAfterFailedInstall = this[K_KEEP_FAILED] ?: true,
    remoteCatalogUrl = this[K_REMOTE].orEmpty(),
    openLinksIn = enumOr(this[K_LINKS], LinkTarget.WEBVIEW),
    desktopSite = this[K_DESKTOP] ?: false,
    signatureVerification = this[K_SIG] ?: true
)

@Singleton
class SettingsRepository @Inject constructor(@ApplicationContext context: Context) {
    private val store = context.settingsDataStore
    private val preferences = store.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }
    val settings = preferences.map { it.readSettings() }
    val downloadTree = preferences.map { it[K_TREE] }

    suspend fun setDownloadTree(uri: String?) {
        store.edit { if (uri == null) it.remove(K_TREE) else it[K_TREE] = uri }
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        store.edit { p ->
            val next = transform(p.readSettings())
            p[K_THEME] = next.themeMode.name
            p[K_DYNAMIC] = next.dynamicColor
            next.accentSeed?.let { p[K_ACCENT] = it } ?: p.remove(K_ACCENT)
            p[K_AMOLED] = next.amoledBlack
            p[K_LANG] = next.languageTag
            p[K_DL_LOC] = next.downloadLocation.name
            p[K_AUTO_DELETE] = next.autoDeleteAfterInstall
            p[K_WIFI_WARN] = next.wifiOnlyWarning
            p[K_ABI] = next.preferredAbi
            p[K_KEEP_FAILED] = next.keepFileAfterFailedInstall
            p[K_REMOTE] = next.remoteCatalogUrl
            p[K_LINKS] = next.openLinksIn.name
            p[K_DESKTOP] = next.desktopSite
            p[K_SIG] = next.signatureVerification
        }
    }
}
