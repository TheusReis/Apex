package com.nuvio.app.features.search

import com.nuvio.app.core.ui.tvFocusScroll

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

import com.nuvio.app.htpcText
import com.nuvio.app.ProfileAction
import com.nuvio.app.ProfileActionBackground
import androidx.compose.ui.text.intl.Locale
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Shuffle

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
    home: List<MetaPreview> = emptyList(),
    recent: List<String> = emptyList(),
    refine: DiscoveryFilters = DiscoveryFilters(),
    onRefine: (DiscoveryFilters) -> Unit = {},
    onQuery: (String) -> Unit = {},
    onRemove: (String) -> Unit = {},
    onRecord: (String) -> Unit = {},
) {
    val browsing = query.isBlank()
    val scope = rememberCoroutineScope()
    // Reserve the zoomed poster and its ring, plus the list fade when scrolled.
    val posterInset = 20.dp
    val gridRevealInset = with(androidx.compose.ui.platform.LocalDensity.current) { (posterInset + 18.dp).roundToPx() }
    var gridMove by remember(list) { mutableStateOf<Job?>(null) }
    val fallback = discover.items.isEmpty() && home.isNotEmpty() && discover.emptyStateReason in
        listOf(DiscoverEmptyStateReason.NoActiveAddons, DiscoverEmptyStateReason.NoDiscoverCatalogs)
    val portuguese = Locale.current.language == "pt"
    val index = if (browsing) null else remember(home, discover.items, portuguese) {
        TitleIndex(home + discover.items) {
            if (portuguese) cachedContinueWatchingTitle(it.type, it.id) else null
        }
    }
    val titles = remember(results.sections, discover.items, query, waiting, index, fallback, home) {
        if (browsing) tvResults(if (fallback) home else discover.items, "")
        else tvResults(if (waiting) emptyList() else results.sections.flatMap { it.items }, query, index)
    }
    val hints = remember(query, recent, titles, index, waiting, results.isLoading) {
        suggestions(query, recent, titles).ifEmpty {
            if (titles.isEmpty() && !waiting && !results.isLoading) index?.alternatives(query).orEmpty()
            else emptyList()
        }
    }
    var expanded by remember(browsing) { mutableStateOf(false) }
    val refined = browsing && refine != DiscoveryFilters()
    var filter by remember(query) { mutableStateOf<String?>(null) }
    val types = remember(titles) { titles.map { it.type }.distinct() }
    val cards = remember(titles, filter, browsing, refine) {
        val typed = if (filter == null || filter !in types) titles else titles.filter { it.type == filter }
        if (refined) refine.applyTo(typed) else typed
    }
    val busy = waiting || (loadingSources && titles.isEmpty()) ||
        (if (browsing) discover.isLoading else results.isLoading)
    val positionKey = listOf(query.trim(), filter, refine, discover.selectedCatalogKey, discover.selectedGenre)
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
        onRecord(query.trim())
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
            if (start >= cards.size) return !discover.canLoadMore
            val id = posterId(cards[minOf(start + column, cards.lastIndex)])
            val layout = list.layoutInfo
            val item = layout.visibleItemsInfo.firstOrNull { it.index == targetRow }
            val safeTop = layout.viewportStartOffset + if (list.canScrollBackward) gridRevealInset else 0
            if (item != null && item.offset >= safeTop && item.offset + item.size + layout.beforeContentPadding <= layout.viewportEndOffset &&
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
            // Keep results reachable when expanded filters wrap in short windows.
            Column(Modifier.fillMaxWidth().heightIn(max = this@BoxWithConstraints.maxHeight * .6f).verticalScroll(rememberScrollState())) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = screenPadding, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(if (browsing && fallback) htpcText("Da tela inicial", "From home") else if (browsing) stringResource(Res.string.compose_search_discover_title)
                            else stringResource(Res.string.collections_editor_tmdb_search_results),
                            color = ProfileWhite, style = heading)
                        if (busy && titles.isEmpty()) CircularProgressIndicator(Modifier.size(18.dp), color = ProfileWhite, strokeWidth = 2.dp)
                    }
                    if (browsing) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!fallback || titles.isNotEmpty()) {
                                ProfileAction("discover_expand",
                                    if (refined || discover.selectedGenre != null) htpcText("Filtros ativos", "Filters active")
                                    else htpcText("Filtros", "Filters"),
                                    icon = Icons.Rounded.Tune,
                                    background = if (expanded) ProfileActionBackground.Primary else ProfileActionBackground.Subtle,
                                ) { expanded = !expanded }
                            }
                            if (cards.isNotEmpty() && onPosterClick != null) {
                                ProfileAction("discover_pick", htpcText("Surpreenda-me", "Surprise me"),
                                    icon = Icons.Rounded.Shuffle, iconOnly = this@BoxWithConstraints.maxWidth < 520.dp) {
                                    surprisePool(cards, watched, completed).randomOrNull()?.let(onPosterClick)
                                }
                            }
                        }
                    } else if (types.size > 1) {
                        Row(Modifier.tvFocusScroll(rememberScrollState()).padding(vertical = TvFocusGutter),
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
                if (browsing && expanded) {
                    TvSearchControlsTheme {
                        if (!fallback) DiscoverFilterRow(discover, SearchRepository::selectDiscoverType,
                            SearchRepository::selectDiscoverCatalog, SearchRepository::selectDiscoverGenre,
                            modifier = Modifier.padding(horizontal = screenPadding, vertical = 4.dp), profileStyle = true)
                        if (titles.isNotEmpty() || refined) DiscoveryActions(titles, refine, onRefine,
                            screenPadding, discover.genreOptions.isEmpty())
                    }
                } else if (hints.isNotEmpty() && (browsing || titles.isEmpty())) {
                    HintRow(hints, browsing, screenPadding, onQuery, onRemove)
                }
            }
            NuvioScreen(
                Modifier.weight(1f).padding(top = 4.dp).listTopFade(list, ProfileBackground),
                horizontalPadding = screenPadding, topPadding = posterInset,
                listState = list, transparentBackground = true,
            ) {
                when {
                    cards.isNotEmpty() -> {
                        items((cards.size + columns - 1) / columns) { row ->
                            PosterGridRow(
                                cards.subList(row * columns, minOf((row + 1) * columns, cards.size)),
                                columns, watchedKeys = watched, fullyWatchedSeriesKeys = completed,
                                onPosterClick = onPosterClick?.let { open -> { card ->
                                    if (!browsing) onRecord(query.trim())
                                    open(card)
                                } }, onPosterLongClick = onPosterLongClick, focusId = ::posterId,
                                onVerticalMove = { column, direction -> movePoster(row, column, direction) },
                                simplifiedCards = true, hoverPreview = browsing,
                            )
                        }
                        if (browsing && discover.isLoading) {
                            item(key = "discover_loading_more") { PosterGridSkeletonRow(columns) }
                        }
                    }
                    busy -> items(2) { PosterGridSkeletonRow(columns, simplifiedCards = true) }
                    refined && titles.isNotEmpty() -> item {
                        Text(htpcText("Nenhum título carregado atende aos filtros.", "No loaded titles match the filters."),
                            color = ProfileMuted, modifier = Modifier.padding(vertical = 12.dp))
                    }
                    browsing -> item { TvSearchControlsTheme {
                        DiscoverEmptyStateCard(discover.emptyStateReason, discover.errorMessage, network, onRetry)
                    } }
                    else -> item { TvSearchControlsTheme {
                        Column {
                            SearchEmptyStateCard(results.emptyStateReason, results.errorMessage, network, onRetry)
                            ProfileAction("search_explore", htpcText("Explorar catálogo", "Explore catalog")) { onQuery("") }
                        }
                    } }
                }
                if (browsing && discover.canLoadMore && !busy) item {
                    ProfileAction("discover_more", htpcText("Carregar mais", "Load more")) { SearchRepository.loadMoreDiscover() }
                }
            }
        }
    }
}

@Composable
private fun HintRow(
    hints: List<String>, browsing: Boolean, padding: Dp, onQuery: (String) -> Unit, onRemove: (String) -> Unit,
) {
    val scroll = rememberScrollState()
    LaunchedEffect(hints) { scroll.scrollTo(0) }
    Row(Modifier.fillMaxWidth().padding(horizontal = padding).nuvioDesktopDragScroll(scroll).tvFocusScroll(scroll)
        .padding(vertical = TvFocusGutter), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(if (browsing) htpcText("Recentes", "Recent") else htpcText("Sugestões", "Suggestions"),
            color = ProfileMuted, style = MaterialTheme.typography.bodyMedium)
        hints.forEachIndexed { i, term ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ProfileAction("search_hint_$i", term, Modifier.widthIn(max = 235.dp), groupKey = "search_hints") {
                    onQuery(term)
                }
                if (browsing) ProfileAction("search_remove_$i", htpcText("Remover $term", "Remove $term"),
                    icon = Icons.Rounded.Close, iconOnly = true, groupKey = "search_hints") { onRemove(term) }
            }
        }
    }
}

@Composable
private fun DiscoveryActions(
    titles: List<MetaPreview>, filters: DiscoveryFilters,
    change: (DiscoveryFilters) -> Unit, padding: Dp, localGenres: Boolean,
) {
    val years = remember(titles) { titles.mapNotNull { it.firstYear() }.distinct().sortedDescending() }
    val rated = remember(titles) { titles.any { it.rating() != null } }
    val popular = remember(titles) { titles.any { it.popularity != null || it.voteCount != null } }
    val active = filters != DiscoveryFilters()
    FlowRow(Modifier.fillMaxWidth().padding(horizontal = padding, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically) {
        if (localGenres) {
            val genres = remember(titles) { titles.flatMap { it.genres }.filter { it.isNotBlank() }
                .distinctBy { it.lowercase() }.sorted() }
            if (genres.isNotEmpty()) {
                val all = htpcText("Todos os gêneros", "All genres")
                val pt = Locale.current.language == "pt"
                val options = remember(genres, pt, all) {
                    listOf(NuvioDropdownOption("", all)) + genres.map {
                        NuvioDropdownOption(it, if (pt) com.nuvio.app.genreLabel(it.lowercase()).first else it)
                    }.sortedBy { it.label }
                }
                NuvioDropdownChip(htpcText("Gênero", "Genre"),
                    options.firstOrNull { it.key == filters.genre }?.label ?: all, filters.genre.orEmpty(),
                    options, profileStyle = true, onSelected = { change(filters.copy(genre = it.key.ifEmpty { null })) })
            }
        }
        val anyYear = htpcText("Qualquer ano", "Any year")
        NuvioDropdownChip(htpcText("Ano", "Year"), filters.year ?: anyYear, filters.year.orEmpty(),
            listOf(NuvioDropdownOption("", anyYear)) + years.map { NuvioDropdownOption(it, it) },
            enabled = years.isNotEmpty(), profileStyle = true,
            onSelected = { change(filters.copy(year = it.key.ifEmpty { null })) })
        val rating = htpcText("Nota mínima", "Minimum rating")
        val any = htpcText("Qualquer nota", "Any rating")
        NuvioDropdownChip(rating, if (filters.minimum == 0) any else "$rating · ${filters.minimum}",
            filters.minimum.toString(), listOf(NuvioDropdownOption("0", any)) +
                (5..9).map { NuvioDropdownOption(it.toString(), "$it+") },
            enabled = rated, profileStyle = true, onSelected = { change(filters.copy(minimum = it.key.toInt())) })
        val orders = listOfNotNull(
            NuvioDropdownOption("Source", htpcText("Ordem original", "Default order")),
            if (popular) NuvioDropdownOption("Popularity", htpcText("Popularidade", "Popularity")) else null,
            if (rated) NuvioDropdownOption("Rating", htpcText("Maior nota", "Top rated")) else null,
            if (years.isNotEmpty()) NuvioDropdownOption("Recent", htpcText("Mais recentes", "Latest")) else null,
        )
        NuvioDropdownChip(htpcText("Ordenar", "Sort"), orders.firstOrNull { it.key == filters.order.name }?.label
            ?: orders.first().label, filters.order.name, orders, enabled = orders.size > 1, profileStyle = true,
            onSelected = { change(filters.copy(order = DiscoveryOrder.valueOf(it.key))) })
        if (active) ProfileAction("discover_clear", htpcText("Limpar extras", "Reset extra filters")) {
            change(DiscoveryFilters())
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
