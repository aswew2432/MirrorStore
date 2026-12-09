package com.mirrorstore.ui.navigation

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mirrorstore.R
import com.mirrorstore.data.DeviceApps
import com.mirrorstore.domain.model.AppSettings
import com.mirrorstore.domain.model.CatalogEntry
import com.mirrorstore.domain.model.LinkTarget
import com.mirrorstore.ui.catalog.CatalogEditor
import com.mirrorstore.ui.components.LoadingCards
import com.mirrorstore.ui.components.SettingsAvatar
import com.mirrorstore.ui.components.StateCard
import com.mirrorstore.ui.detail.DetailScreen
import com.mirrorstore.ui.home.HomeScreen
import com.mirrorstore.ui.home.StoreViewModel
import com.mirrorstore.ui.library.InstallScreen
import com.mirrorstore.ui.library.LibraryScreen
import com.mirrorstore.ui.library.LibraryViewModel
import com.mirrorstore.ui.library.apkError
import com.mirrorstore.ui.search.SearchScreen
import com.mirrorstore.ui.settings.SettingsScreen
import com.mirrorstore.ui.web.WebScreen
import com.mirrorstore.web.StoreLinks
import kotlinx.coroutines.launch

private enum class Destination(val route: String, @get:StringRes val label: Int, val icon: ImageVector) {
    APPS("apps", R.string.apps, Icons.Rounded.Apps),
    GAMES("games", R.string.games, Icons.Rounded.SportsEsports),
    SEARCH("search", R.string.search, Icons.Rounded.Search),
    LIBRARY("library", R.string.library, Icons.Rounded.Inventory2)
}
private const val DETAIL = "detail/{pkg}"
private const val EDIT = "edit/{pkg}"
private const val WEB = "web/{url}"
private const val REVIEW = "install/{id}?expected={expected}"
private const val SETTINGS = "settings"
private const val ADD = "add"

@Composable
internal fun StoreNavigation(preferences: AppSettings, device: DeviceApps, externalDownloadRequest: Int) {
    val nav = rememberNavController()
    val current by nav.currentBackStackEntryAsState()
    val route = current?.destination?.route
    val store: StoreViewModel = hiltViewModel()
    val library: LibraryViewModel = hiltViewModel()
    val state by store.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var libraryCounter by rememberSaveable { mutableIntStateOf(0) }
    var externalSeen by remember { mutableIntStateOf(0) }
    var expected by rememberSaveable { mutableStateOf<String?>(null) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val notify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val notifications = {
        if (!asked && Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            asked = true
            notify.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    fun report(@StringRes id: Int) { scope.launch { snackbar.showSnackbar(context.getString(id)) } }
    fun tab(target: Destination) {
        if (target == Destination.APPS && route != target.route) store.select(null)
        nav.navigate(target.route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    fun downloads() {
        libraryCounter++
        if (nav.currentDestination?.route != Destination.LIBRARY.route) {
            nav.navigate(Destination.LIBRARY.route) { launchSingleTop = true }
        }
    }
    LaunchedEffect(externalDownloadRequest) {
        if (externalDownloadRequest > externalSeen) {
            externalSeen = externalDownloadRequest
            downloads()
        }
    }
    fun browser(url: String) {
        if (StoreLinks.httpsHost(url) == null || runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }.isFailure) {
            report(R.string.browser_failed)
        }
    }
    fun openWeb(url: String) {
        if (!StoreLinks.isCatalogLink(url)) { report(R.string.invalid_mirror_link); return }
        if (preferences.openLinksIn == LinkTarget.EXTERNAL_BROWSER) browser(url)
        else nav.navigate("web/${Uri.encode(url)}")
    }
    fun review(id: String, from: String? = null) {
        nav.navigate("install/${Uri.encode(id)}" + if (from == null) "" else "?expected=${Uri.encode(from)}") { launchSingleTop = true }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val from = expected
        expected = null
        library.pick(uris) { result ->
            result.onSuccess { review(it, from) }.onFailure { report(apkError(it)) }
        }
    }
    val folder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) library.link(uri) { ok -> if (!ok) report(R.string.folder_error) }
    }
    fun pick(pkg: String? = null) { expected = pkg; picker.launch(arrayOf("*/*")) }
    fun detail(entry: CatalogEntry) { nav.navigate("detail/${Uri.encode(entry.id)}") { launchSingleTop = true } }
    fun back() { nav.popBackStack() }
    fun settings() { nav.navigate(SETTINGS) { launchSingleTop = true } }
    val inTabs = Destination.entries.any { it.route == route }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 720.dp
        Scaffold(Modifier.fillMaxSize().imePadding(), containerColor = MaterialTheme.colorScheme.surface, snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                if (!wide && inTabs) NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    Destination.entries.forEach { dest ->
                        NavigationBarItem(route == dest.route, { tab(dest) },
                            icon = { Icon(dest.icon, null) }, label = { Text(stringResource(dest.label)) })
                    }
                }
            }) { pad ->
            Row(Modifier.fillMaxSize().padding(pad).consumeWindowInsets(pad), horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                if (wide && inTabs) NavigationRail(Modifier.fillMaxHeight(), containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    header = { SettingsAvatar(::settings) }, windowInsets = WindowInsets(0, 0, 0, 0)) {
                    Destination.entries.forEach { dest ->
                        NavigationRailItem(route == dest.route, { tab(dest) },
                            icon = { Icon(dest.icon, null) }, label = { Text(stringResource(dest.label)) })
                    }
                }
                NavHost(nav, startDestination = Destination.APPS.route, modifier = Modifier.fillMaxSize()) {
                    composable(Destination.APPS.route) {
                        HomeScreen(state, false, device, { tab(Destination.SEARCH) }, ::settings,
                            { nav.navigate(ADD) }, ::detail, store::select, store::retry)
                    }
                    composable(Destination.GAMES.route) {
                        HomeScreen(state.copy(selection = null), true, device, { tab(Destination.SEARCH) }, ::settings,
                            { nav.navigate(ADD) }, ::detail, store::select, store::retry)
                    }
                    composable(Destination.SEARCH.route) { SearchScreen(state, ::openWeb, ::detail, ::settings) }
                    composable(Destination.LIBRARY.route) {
                        LibraryScreen(library, state.catalog, device, ::settings, ::detail, { pick() },
                            { file -> library.pick(listOf(file.uri)) { result -> result.onSuccess { review(it) }.onFailure { report(apkError(it)) } } },
                            { folder.launch(null) }, { library.link(null) { if (!it) report(R.string.folder_error) } },
                            { review(it) }, { id -> library.remove(id) { if (!it) report(R.string.error_file) } },
                            downloadsFirst = libraryCounter)
                    }
                    composable(DETAIL) { entry ->
                        val app = state.catalog.find { it.id == entry.arguments?.getString("pkg") }
                        if (app != null) DetailScreen(app, app.packageName in state.favorites, device, ::back,
                            { store.favorite(app.packageName) }, { openWeb(app.apkmirrorUrl) }, { pick(app.packageName) },
                            { nav.navigate("edit/${Uri.encode(app.id)}") })
                        else MissingCatalog(state.loading, ::back)
                    }
                    composable(ADD) {
                        CatalogEditor(null, hiltViewModel(), ::back, { id ->
                            nav.navigate("detail/${Uri.encode(id)}") { popUpTo(ADD) { inclusive = true } }
                        }, ::back)
                    }
                    composable(EDIT) { entry ->
                        val app = state.catalog.find { it.id == entry.arguments?.getString("pkg") }
                        if (app == null) MissingCatalog(state.loading, ::back) else {
                            CatalogEditor(app, hiltViewModel(), ::back, { id ->
                                if (id == app.id) back()
                                else {
                                    nav.popBackStack()
                                    nav.popBackStack()
                                    nav.navigate("detail/${Uri.encode(id)}")
                                }
                            }, { nav.popBackStack(); nav.popBackStack() })
                        }
                    }
                    composable(WEB) { entry ->
                        val url = entry.arguments?.getString("url")
                        if (url != null && StoreLinks.isCatalogLink(url)) WebScreen(url, preferences, ::back, ::browser, ::downloads) { request, result ->
                            library.start(request) { success -> result(success); if (success) notifications() }
                        } else MissingCatalog(false, ::back)
                    }
                    composable(REVIEW, arguments = listOf(
                        navArgument("id") { type = NavType.StringType },
                        navArgument("expected") { type = NavType.StringType; nullable = true; defaultValue = null }
                    )) { InstallScreen(hiltViewModel(), ::back, notifications) }
                    composable(SETTINGS) { SettingsScreen(preferences, hiltViewModel(), ::back) }
                }
            }
        }
    }
}

@Composable
private fun MissingCatalog(loading: Boolean, back: () -> Unit) {
    if (loading) LoadingCards(Modifier.padding(20.dp)) else StateCard(Icons.Rounded.ErrorOutline,
        stringResource(R.string.missing_entry), stringResource(R.string.catalog_error), Modifier.padding(20.dp),
        action = stringResource(R.string.back), onAction = back)
}
