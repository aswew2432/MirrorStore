package com.mirrorstore.ui.web

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.webkit.WebResourceErrorCompat
import androidx.webkit.WebViewClientCompat
import com.mirrorstore.R
import com.mirrorstore.domain.model.AppSettings
import com.mirrorstore.download.DownloadNames
import com.mirrorstore.download.WebDownload
import com.mirrorstore.ui.components.ScreenBar
import com.mirrorstore.ui.components.StateCard
import com.mirrorstore.web.StoreLinks

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun WebScreen(
    url: String, settings: AppSettings, back: () -> Unit, openBrowser: (String) -> Unit,
    openLibrary: () -> Unit, download: (WebDownload, (Boolean) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var view by remember { mutableStateOf<WebView?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var generation by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<WebError?>(null) }
    var canBack by remember { mutableStateOf(false) }
    var current by rememberSaveable(url) { mutableStateOf(url) }
    val history = rememberSaveable(url, settings.desktopSite) { Bundle() }
    var request by remember { mutableStateOf<WebDownload?>(null) }
    var queued by rememberSaveable { mutableStateOf(false) }
    var downloadError by remember { mutableStateOf(false) }
    val goBack = { if (view?.canGoBack() == true) view?.goBack() else back() }
    val onRequest by rememberUpdatedState { direct: WebDownload? ->
        if (direct == null) downloadError = true else request = direct
    }
    BackHandler(enabled = canBack) { goBack() }
    DisposableEffect(view, lifecycle) {
        val web = view
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> web?.onResume()
                Lifecycle.Event.ON_PAUSE -> { web?.onPause(); if (error == null) web?.saveState(history) }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    fun reload() {
        val previous = error
        error = null
        progress = 0
        if (view == null || previous == WebError.RENDERER) {
            history.clear()
            generation++
        } else view?.reload()
    }
    Column(Modifier.fillMaxSize()) {
        ScreenBar(stringResource(R.string.apkmirror), { goBack() }) {
            IconButton({ reload() }) { Icon(Icons.Rounded.Refresh, stringResource(R.string.reload_page)) }
            IconButton(openLibrary) { Icon(Icons.Rounded.Download, stringResource(R.string.downloads)) }
        }
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Language, null, tint = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.powered_by_mirror), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                TextButton({ openBrowser(current) }, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.open_browser)) }
            }
        }
        if (progress < 100 && error == null) LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
        else HorizontalDivider()
        if (queued || downloadError) {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer) {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(if (downloadError) R.string.web_download_fallback else R.string.transfer_started),
                        Modifier.weight(1f).padding(vertical = 8.dp), color = MaterialTheme.colorScheme.onSecondaryContainer,
                        style = MaterialTheme.typography.bodySmall)
                    TextButton({ if (downloadError) openBrowser(current) else openLibrary() }) {
                        Text(stringResource(if (downloadError) R.string.browser_short else R.string.library))
                    }
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (error != WebError.RENDERER) key(generation, settings.desktopSite) {
                AndroidView(factory = { ctx ->
                    WebView(ctx).apply webContext@ {
                        // Ordinary WebView rendering: never intercept resources or inject JavaScript/CSS.
                        this.settings.javaScriptEnabled = true
                        this.settings.domStorageEnabled = true
                        this.settings.allowFileAccess = false
                        this.settings.allowContentAccess = false
                        this.settings.javaScriptCanOpenWindowsAutomatically = false
                        this.settings.setSupportMultipleWindows(false)
                        this.settings.safeBrowsingEnabled = true
                        if (settings.desktopSite) {
                            this.settings.userAgentString = this.settings.userAgentString
                                .replace(Regex("\\(Linux; Android[^)]*\\)"), "(X11; Linux x86_64)")
                                .replace(" Mobile", "").replace(" wv", "")
                            this.settings.useWideViewPort = true
                            this.settings.loadWithOverviewMode = true
                        }
                        CookieManager.getInstance().apply {
                            setAcceptCookie(true)
                            setAcceptThirdPartyCookies(this@webContext, true)
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(web: WebView, newProgress: Int) { progress = newProgress }
                        }
                        webViewClient = object : WebViewClientCompat() {
                            override fun shouldOverrideUrlLoading(web: WebView, target: WebResourceRequest): Boolean =
                                target.isForMainFrame && StoreLinks.httpsHost(target.url.toString()) == null

                            override fun onPageStarted(web: WebView, link: String, favicon: android.graphics.Bitmap?) {
                                if (StoreLinks.httpsHost(link) != null) current = link
                                error = null
                            }
                            override fun doUpdateVisitedHistory(web: WebView, link: String, isReload: Boolean) {
                                if (StoreLinks.httpsHost(link) != null) current = link
                                canBack = web.canGoBack()
                            }
                            override fun onPageFinished(web: WebView, link: String) {
                                canBack = web.canGoBack()
                                if (error == null) web.saveState(history)
                            }
                            override fun onReceivedError(web: WebView, target: WebResourceRequest, failure: WebResourceErrorCompat) {
                                if (target.isForMainFrame) error = WebError.NETWORK
                            }
                            override fun onRenderProcessGone(web: WebView, detail: RenderProcessGoneDetail): Boolean {
                                view = null
                                canBack = false
                                error = WebError.RENDERER
                                return true
                            }
                        }
                        setDownloadListener { link, userAgent, disposition, mime, _ ->
                            if (link.isNullOrBlank()) { onRequest(null); return@setDownloadListener }
                            val name = DownloadNames.guess(link, disposition, mime)
                            val source = this@webContext.url ?: current
                            onRequest(if (name != null && StoreLinks.isDownloadLink(source) && StoreLinks.isDownloadLink(link))
                                WebDownload(link, name, userAgent, source) else null)
                        }
                        view = this
                        if (history.isEmpty || restoreState(history) == null) loadUrl(current)
                    }
                }, modifier = Modifier.fillMaxSize(), onReset = null, onRelease = { web ->
                    if (view === web) view = null
                    web.stopLoading()
                    web.destroy()
                })
            }
            error?.let { failure ->
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    Box(Modifier.padding(20.dp), contentAlignment = Alignment.Center) {
                        StateCard(Icons.Rounded.ErrorOutline, stringResource(R.string.page_not_loaded), stringResource(failure.detail),
                            action = stringResource(R.string.retry), onAction = { reload() })
                    }
                }
            }
        }
    }
    request?.let { file ->
        val wifiWarning = settings.wifiOnlyWarning && !onWifi(context)
        AlertDialog(onDismissRequest = { request = null }, title = { Text(stringResource(R.string.save_download)) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(file.name)
                if (wifiWarning) Text(stringResource(R.string.not_on_wifi))
                Text(stringResource(R.string.web_download_consent))
            } },
            confirmButton = { TextButton({
                request = null
                downloadError = false
                download(file) { success -> queued = success; downloadError = !success }
            }) { Text(stringResource(R.string.download)) } },
            dismissButton = { TextButton({ request = null }) { Text(stringResource(R.string.cancel)) } })
    }
}

private enum class WebError(@get:StringRes val detail: Int) {
    NETWORK(R.string.web_error_hint), RENDERER(R.string.web_render_hint)
}

private fun onWifi(context: Context): Boolean {
    val manager = context.getSystemService(ConnectivityManager::class.java)
    return manager.getNetworkCapabilities(manager.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
}
