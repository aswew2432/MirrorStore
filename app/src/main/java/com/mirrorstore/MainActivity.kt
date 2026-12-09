package com.mirrorstore

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.core.os.LocaleListCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mirrorstore.data.DeviceApps
import com.mirrorstore.data.local.SettingsRepository
import com.mirrorstore.domain.model.AppSettings
import com.mirrorstore.ui.navigation.StoreNavigation
import com.mirrorstore.ui.theme.MirrorTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var deviceApps: DeviceApps
    private val openDownloads = MutableStateFlow(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handle(intent)
        setContent {
            val saved by settings.settings.collectAsStateWithLifecycle(initialValue = null)
            val visitor by openDownloads.collectAsStateWithLifecycle()
            val preferences = saved ?: AppSettings()
            val language = saved?.languageTag
            // Android 13+ owns per-app locales in system settings; do not override them from DataStore.
            LaunchedEffect(language) {
                if (Build.VERSION.SDK_INT < 33 && language != null) {
                    val locale = LocaleListCompat.forLanguageTags(language.takeUnless { it == "system" }.orEmpty())
                    if (AppCompatDelegate.getApplicationLocales() != locale) AppCompatDelegate.setApplicationLocales(locale)
                }
            }
            MirrorTheme(preferences) { dark ->
                SideEffect {
                    val bars = WindowCompat.getInsetsController(window, window.decorView)
                    bars.isAppearanceLightStatusBars = !dark
                    bars.isAppearanceLightNavigationBars = !dark
                }
                StoreNavigation(preferences, deviceApps, visitor)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    override fun onResume() { super.onResume(); deviceApps.refresh() }

    private fun handle(intent: Intent?) {
        if (intent?.action == ACTION_DOWNLOADS) openDownloads.update { it + 1 }
    }

    companion object { const val ACTION_DOWNLOADS = "com.mirrorstore.SHOW_DOWNLOADS" }
}
