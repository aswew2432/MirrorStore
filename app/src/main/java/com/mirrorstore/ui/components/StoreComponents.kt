package com.mirrorstore.ui.components

import android.graphics.drawable.Drawable
import androidx.annotation.StringRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.mirrorstore.R
import com.mirrorstore.data.DeviceApps
import com.mirrorstore.domain.model.CatalogEntry

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScreenBar(title: String, back: (() -> Unit)? = null, actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {}) {
    TopAppBar(title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = { if (back != null) IconButton(onClick = back) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back))
        } }, actions = actions, windowInsets = WindowInsets(0, 0, 0, 0))
}

@Composable
internal fun SettingsAvatar(onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(36.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.PersonOutline, stringResource(R.string.settings), Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer) }
        }
    }
}

@Composable
internal fun AppIcon(entry: CatalogEntry, deviceApps: DeviceApps, size: Dp = 56.dp) {
    val revision by deviceApps.changes.collectAsStateWithLifecycle()
    val drawable by produceState<Drawable?>(null, entry.packageName, revision) { value = deviceApps.icon(entry.packageName) }
    val scheme = MaterialTheme.colorScheme
    val (bg, fg) = when (entry.packageName.hashCode().and(Int.MAX_VALUE) % 3) {
        0 -> scheme.primaryContainer to scheme.onPrimaryContainer
        1 -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        else -> scheme.secondaryContainer to scheme.onSecondaryContainer
    }
    Surface(shape = RoundedCornerShape(28), color = bg, modifier = Modifier.size(size).clearAndSetSemantics {}) {
        Box(contentAlignment = Alignment.Center) {
            val initials = entry.name.trim().split(Regex("\\s+")).take(2).joinToString("") { it.take(1) }.uppercase()
            if (drawable == null) Text(initials, color = fg, style = if (size >= 68.dp) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold, maxLines = 1)
            else AsyncImage(model = drawable, contentDescription = null, modifier = Modifier.size(size))
        }
    }
}

@Composable
internal fun SectionHeading(title: String, supporting: String? = null, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        if (supporting != null) Text(supporting, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun StateCard(icon: ImageVector, title: String, detail: String, modifier: Modifier = Modifier,
                       action: String? = null, onAction: () -> Unit = {}) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(horizontal = 22.dp, vertical = 26.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(16.dp)) {
                Icon(icon, null, modifier = Modifier.padding(11.dp).size(24.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            Text(title, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
            Text(detail, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            if (action != null) FilledTonalButton(onAction, Modifier.heightIn(min = 48.dp)) { Text(action) }
        }
    }
}

@Composable
internal fun ErrorCard(detail: String, onRetry: () -> Unit) = StateCard(Icons.Rounded.ErrorOutline,
    stringResource(R.string.something_wrong), detail, action = stringResource(R.string.retry), onAction = onRetry)

@Composable
internal fun LoadingCards(modifier: Modifier = Modifier) {
    val label = stringResource(R.string.loading)
    val transition = rememberInfiniteTransition(label = "catalog-loading")
    val phase by transition.animateFloat(-400f, 1300f,
        infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart), label = "highlight")
    val colors = MaterialTheme.colorScheme
    val brush = Brush.linearGradient(listOf(colors.surfaceContainer, colors.surfaceContainerHighest, colors.surfaceContainer),
        start = Offset(phase - 340f, 0f), end = Offset(phase, 220f))
    Column(modifier.semantics { contentDescription = label }, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.fillMaxWidth().height(179.dp).clip(RoundedCornerShape(26.dp)).background(brush))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(3) { Box(Modifier.weight(1f).height(88.dp).clip(RoundedCornerShape(22.dp)).background(brush)) }
        }
    }
}

@StringRes
internal fun categoryLabel(category: String): Int? = when (category) {
    "Apps" -> R.string.apps
    "Games" -> R.string.games
    "Media" -> R.string.category_media
    "Tools" -> R.string.category_tools
    "Communication" -> R.string.category_communication
    "Productivity" -> R.string.category_productivity
    else -> null
}

@Composable
internal fun categoryName(category: String) = categoryLabel(category)?.let { stringResource(it) } ?: category
