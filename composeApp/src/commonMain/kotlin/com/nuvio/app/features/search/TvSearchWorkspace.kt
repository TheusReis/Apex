package com.nuvio.app.features.search

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import com.nuvio.app.ProfileActionShape
import com.nuvio.app.ProfileBackground
import com.nuvio.app.ProfileCardShape
import com.nuvio.app.ProfileCardSurface
import com.nuvio.app.ProfileControlFill
import com.nuvio.app.ProfileMuted
import com.nuvio.app.ProfileWhite
import com.nuvio.app.controller.ControllerFocusEngine
import com.nuvio.app.controller.controllerFocusable
import com.nuvio.app.core.network.NetworkCondition
import com.nuvio.app.core.ui.*
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.home.stableKey
import com.nuvio.app.features.home.components.PosterGridRow
import com.nuvio.app.features.home.components.discoverGridColumns
import com.nuvio.app.features.home.components.discoverGridInset
import com.nuvio.app.features.home.components.PosterGridSkeletonRow
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job

internal fun tvResults(items: List<MetaPreview>, text: String): List<MetaPreview> {
    val query = text.trim()
    val distinct = items.distinctBy { it.stableKey() }
    if (query.isEmpty()) return distinct
    return distinct.sortedBy {
        when {
            it.name.equals(query, true) -> 0
            it.name.startsWith(query, true) -> 1
            else -> 2
        }
    }
}

private fun posterId(item: MetaPreview) = "search_card_" + item.stableKey()

@Composable
internal fun TvSearchWorkspace(
    query: String,
    list: LazyListState,
    results: SearchUiState,
    discover: DiscoverUiState,
    waiting: Boolean,
    loadingSources: Boolean,
    network: NetworkCondition,
    watched: Set<String>,
    completed: Set<String>,
    submitted: String?,
    onHandled: () -> Unit,
    onRetry: () -> Unit,
    onPosterClick: ((MetaPreview) -> Unit)?, onPosterLongClick: ((MetaPreview) -> Unit)?,
    topChromePadding: Dp = 0.dp,
) {
    val browsing = query.isBlank()
    val scope = rememberCoroutineScope()
    val gridRevealInset = with(androidx.compose.ui.platform.LocalDensity.current) { 20.dp.roundToPx() }
    var gridMove by remember(list) { mutableStateOf<Job?>(null) }
    val titles = remember(results.sections, discover.items, query, waiting) {
        when {
            browsing -> tvResults(discover.items, "")
            waiting -> emptyList()
            else -> tvResults(results.sections.flatMap { it.items }, query)
        }
    }
    var filter by remember(query) { mutableStateOf<String?>(null) }
    val types = remember(titles) { titles.map { it.type }.distinct() }
    val cards = remember(titles, filter) { if (filter == null || filter !in types) titles else titles.filter { it.type == filter } }
    val busy = waiting || loadingSources || if (browsing) discover.isLoading else results.isLoading
    val positionKey = listOf(query.trim(), filter, discover.selectedCatalogKey, discover.selectedGenre)
    var previous by remember { mutableStateOf(positionKey) }
    LaunchedEffect(positionKey) {
        gridMove?.cancel()
        if (previous != positionKey) list.scrollToItem(0)
        previous = positionKey
    }
    LaunchedEffect(submitted, query, waiting, cards.firstOrNull()?.id, busy) {
        if (submitted == null) return@LaunchedEffect
        if (submitted != query.trim()) { onHandled(); return@LaunchedEffect }
        if (waiting || (busy && cards.isEmpty())) return@LaunchedEffect
        cards.firstOrNull()?.let { first ->
            list.scrollToItem(0)
            repeat(6) {
                withFrameNanos { }
                if (ControllerFocusEngine.requestFocus(posterId(first), triggerScroll = false)) {
                    onHandled()
                    return@LaunchedEffect
                }
            }
        }
        onHandled()
    }
    val heading = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold)
    BoxWithConstraints(Modifier.fillMaxSize().background(ProfileBackground).padding(top = topChromePadding)) {
        val screenPadding = discoverGridInset(maxWidth)
        val columns = if (browsing) discoverGridColumns(maxWidth, maxHeight) else {
            val gridWidth = (maxWidth - screenPadding * 2).value
            val maxTile = ((maxHeight.value - 112f) / 1.5f).coerceIn(150f, 215f)
            kotlin.math.ceil((gridWidth + 20f) / (maxTile + 20f)).toInt().coerceIn(2, 8)
        }
        fun movePoster(row: Int, column: Int, direction: Int): Boolean {
            if (gridMove?.isActive == true) return true
            val targetRow = row + direction
            if (targetRow < 0) return false
            val start = targetRow * columns
            if (start >= cards.size) return true
            val id = posterId(cards[minOf(start + column, cards.lastIndex)])
            val layout = list.layoutInfo
            val item = layout.visibleItemsInfo.firstOrNull { it.index == targetRow }
            val safeTop = layout.viewportStartOffset + if (list.canScrollBackward) gridRevealInset else 0
            if (item != null && item.offset >= safeTop && item.offset + item.size <= layout.viewportEndOffset &&
                ControllerFocusEngine.requestFocus(id, triggerScroll = false)
            ) return true
            gridMove = scope.launch {
                list.scrollToItem(targetRow, if (targetRow == 0) 0 else -gridRevealInset)
                repeat(8) {
                    withFrameNanos { }
                    if (ControllerFocusEngine.requestFocus(id, triggerScroll = false)) return@launch
                }
            }
            return true
        }
        Column(Modifier.fillMaxSize().padding(top = 12.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = screenPadding, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(if (browsing) stringResource(Res.string.compose_search_discover_title)
                        else stringResource(Res.string.collections_editor_tmdb_search_results),
                        color = ProfileWhite, style = heading)
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = ProfileWhite, strokeWidth = 2.dp)
                }
                if (browsing) {
                    TvSearchControlsTheme {
                        DiscoverFilterRow(discover, SearchRepository::selectDiscoverType,
                            SearchRepository::selectDiscoverCatalog, SearchRepository::selectDiscoverGenre,
                            profileStyle = true, identifyFilters = true)
                    }
                } else if (types.size > 1) {
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(5.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (listOf<String?>(null) + types).forEach { type ->
                            val label = type?.displayTypeLabel() ?: stringResource(Res.string.search_tv_all)
                            val selected = type == filter
                            val choose = { filter = type }
                            Text(label, Modifier.controllerFocusable(id = "search_filter_$type", groupKey = "search_types",
                                shape = ProfileActionShape, onSelect = choose).clip(ProfileActionShape)
                                .background(if (selected) ProfileWhite else ProfileControlFill)
                                .border(1.dp, ProfileWhite.copy(alpha = .13f), ProfileActionShape)
                                .clickable(onClick = choose).semantics { this.selected = selected }
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                                color = if (selected) ProfileBackground else ProfileWhite, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            NuvioScreen(
                Modifier.weight(1f).padding(top = 4.dp).listTopFade(list, ProfileBackground),
                horizontalPadding = screenPadding, topPadding = 8.dp,
                listState = list, transparentBackground = true,
            ) {
                when {
                    cards.isNotEmpty() -> {
                        items((cards.size + columns - 1) / columns) { row ->
                            PosterGridRow(
                                cards.subList(row * columns, minOf((row + 1) * columns, cards.size)),
                                columns, watchedKeys = watched, fullyWatchedSeriesKeys = completed,
                                onPosterClick = onPosterClick, onPosterLongClick = onPosterLongClick, focusId = ::posterId,
                                onVerticalMove = { column, direction -> movePoster(row, column, direction) },
                                simplifiedCards = !browsing,
                            )
                        }
                        if (browsing && discover.isLoading) {
                            item(key = "discover_loading_more") { PosterGridSkeletonRow(columns) }
                        }
                    }
                    busy -> items(2) { PosterGridSkeletonRow(columns, simplifiedCards = !browsing) }
                    browsing -> item { TvSearchControlsTheme {
                        DiscoverEmptyStateCard(discover.emptyStateReason, discover.errorMessage, network, onRetry)
                    } }
                    else -> item { TvSearchControlsTheme {
                        SearchEmptyStateCard(results.emptyStateReason, results.errorMessage, network, onRetry)
                    } }
                }
            }
        }
    }
}

@Composable
private fun TvSearchControlsTheme(content: @Composable () -> Unit) {
    val tokens = MaterialTheme.nuvio
    val typography = MaterialTheme.typography
    CompositionLocalProvider(LocalNuvioThemeTokens provides tokens.copy(
        colors = tokens.colors.copy(
            surfaceCard = ProfileCardSurface,
            surfacePopover = ProfileCardSurface,
            textPrimary = ProfileWhite,
            textSecondary = ProfileMuted,
            textMuted = ProfileMuted,
            textDisabled = ProfileMuted.copy(alpha = .65f),
            accent = ProfileWhite,
            onAccent = ProfileBackground,
        ),
        shapes = tokens.shapes.copy(card = ProfileCardShape, compactCard = ProfileCardShape),
    )) {
        MaterialTheme(
            colorScheme = MaterialTheme.colorScheme.copy(onSurface = ProfileWhite, onSurfaceVariant = ProfileMuted),
            typography = typography.copy(labelLarge = typography.bodyMedium),
            content = content,
        )
    }
}
