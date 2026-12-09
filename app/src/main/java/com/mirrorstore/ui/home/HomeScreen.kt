package com.mirrorstore.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mirrorstore.R
import com.mirrorstore.data.DeviceApps
import com.mirrorstore.domain.model.CatalogEntry
import com.mirrorstore.ui.components.AppIcon
import com.mirrorstore.ui.components.ErrorCard
import com.mirrorstore.ui.components.LoadingCards
import com.mirrorstore.ui.components.SectionHeading
import com.mirrorstore.ui.components.SettingsAvatar
import com.mirrorstore.ui.components.StateCard
import com.mirrorstore.ui.components.categoryName

@Composable
internal fun HomeScreen(
    state: StoreState, games: Boolean, deviceApps: DeviceApps, onSearch: () -> Unit, onSettings: () -> Unit,
    onAdd: () -> Unit, onOpen: (CatalogEntry) -> Unit, onCategory: (String?) -> Unit, onRetry: () -> Unit
) {
    val section = state.section(games)
    val categories = if (games) emptyList() else section.map { it.category }.distinct().sorted().take(30)
    val activeCategory = state.selection?.takeIf { it in categories }
    val entries = if (activeCategory == null) section else state.filtered(games)
    val featured = entries.filter { it.featured }
    val favorite = entries.filter { it.packageName in state.favorites }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 22.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(onClick = onSearch, modifier = Modifier.weight(1f), shape = RoundedCornerShape(30.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Row(Modifier.heightIn(min = 52.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.search_in_store), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                }
            }
            SettingsAvatar(onSettings)
        }
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.local_catalog), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                Text(stringResource(if (games) R.string.explore_games else R.string.explore_apps), style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.semantics { heading() })
                Text(stringResource(R.string.home_subtitle), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                IconButton(onAdd, Modifier.size(48.dp)) { Icon(Icons.Rounded.Add, stringResource(R.string.add_entry), tint = MaterialTheme.colorScheme.onSecondaryContainer) }
            }
        }
        if (categories.size > 1) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(activeCategory == null, { onCategory(null) }, { Text(stringResource(R.string.all_apps)) }, modifier = Modifier.heightIn(min = 48.dp))
                categories.forEach { category ->
                    FilterChip(activeCategory == category, { onCategory(category) }, { Text(categoryName(category)) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
        }
        if (state.loading) LoadingCards(Modifier.padding(horizontal = 20.dp))
        else if (state.error && state.catalog.isEmpty()) Box(Modifier.padding(horizontal = 20.dp)) { ErrorCard(stringResource(R.string.catalog_error), onRetry) }
        else if (entries.isEmpty()) StateCard(Icons.Rounded.Add, stringResource(R.string.no_entries), stringResource(R.string.no_entries_hint),
            Modifier.padding(horizontal = 20.dp), action = stringResource(R.string.add_entry), onAction = onAdd)
        else {
            if (state.error) Box(Modifier.padding(horizontal = 20.dp)) { ErrorCard(stringResource(R.string.catalog_error), onRetry) }
            if (featured.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeading(stringResource(R.string.featured), stringResource(R.string.featured_subtitle), Modifier.padding(horizontal = 20.dp))
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val width = (maxWidth - 62.dp).coerceIn(210.dp, 390.dp)
                    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(featured, key = { it.id }) { entry -> Featured(entry, deviceApps, Modifier.width(width), { onOpen(entry) }) }
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeading(stringResource(R.string.recently_added), modifier = Modifier.padding(horizontal = 20.dp))
                AppCarousel(entries, deviceApps, onOpen)
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeading(stringResource(R.string.my_favorites), modifier = Modifier.padding(horizontal = 20.dp))
                if (favorite.isEmpty()) StateCard(Icons.Rounded.FavoriteBorder, stringResource(R.string.no_favorites), stringResource(R.string.no_favorites_hint), Modifier.padding(horizontal = 20.dp))
                else AppCarousel(favorite, deviceApps, onOpen)
            }
        }
    }
}

@Composable
private fun Featured(entry: CatalogEntry, deviceApps: DeviceApps, modifier: Modifier, click: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val alternate = entry.id.hashCode().and(1) == 0
    val bg = if (alternate) scheme.tertiaryContainer else scheme.primaryContainer
    val fg = if (alternate) scheme.onTertiaryContainer else scheme.onPrimaryContainer
    val shape = RoundedCornerShape(26.dp)
    Surface(onClick = click, modifier = modifier, shape = shape, color = bg, contentColor = fg) {
        Box(Modifier.clip(shape)) {
            Canvas(Modifier.matchParentSize()) {
                val center = Offset(size.width * 0.87f, size.height * 0.55f)
                drawCircle(fg.copy(alpha = .07f), size.height * .61f, center)
                drawCircle(fg.copy(alpha = .12f), size.height * .55f, center, style = Stroke(1.2.dp.toPx()))
                drawCircle(fg.copy(alpha = .16f), size.height * .44f, center, style = Stroke(1.dp.toPx()))
                drawCircle(fg.copy(alpha = .26f), 3.dp.toPx(), Offset(size.width * .75f, size.height * .22f))
            }
            Row(Modifier.fillMaxWidth().heightIn(min = 157.dp).padding(18.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(categoryName(entry.category), style = MaterialTheme.typography.labelMedium)
                    Text(entry.name, style = MaterialTheme.typography.headlineMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.view_app), style = MaterialTheme.typography.labelLarge)
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(16.dp))
                    }
                }
                AppIcon(entry, deviceApps, 65.dp)
            }
        }
    }
}

@Composable
private fun AppCarousel(entries: List<CatalogEntry>, deviceApps: DeviceApps, open: (CatalogEntry) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(entries, key = { it.id }) { app ->
            Surface(onClick = { open(app) }, color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(22.dp), modifier = Modifier.width(130.dp)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    AppIcon(app, deviceApps, 56.dp)
                    Text(app.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(categoryName(app.category), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
