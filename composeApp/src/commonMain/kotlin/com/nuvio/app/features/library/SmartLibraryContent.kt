package com.nuvio.app.features.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.ProfileAction
import com.nuvio.app.ProfileActionBackground
import com.nuvio.app.ProfileControlFill
import com.nuvio.app.ProfileMuted
import com.nuvio.app.ProfileWhite
import com.nuvio.app.htpcText
import com.nuvio.app.core.i18n.localizedMediaTypeLabel
import com.nuvio.app.core.poster.withCustomPosterUrl
import com.nuvio.app.core.ui.*
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.home.components.PosterGridRow
import com.nuvio.app.features.home.stableKey
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.watched.WatchedUiState
import com.nuvio.app.features.watchprogress.WatchProgressRepository

@Composable
internal fun rememberLibraryHistory(profile: Int, watched: WatchedUiState, complete: Set<String>): LibraryHistory {
    val progress by WatchProgressRepository.uiState.collectAsStateWithLifecycle()
    val snapshot by LibraryEpisodes.snapshot.collectAsStateWithLifecycle()
    return remember(profile, progress, watched, complete, snapshot) {
        val same = watched.profileId == null || watched.profileId == profile
        LibraryHistory(progress, if (same) watched else WatchedUiState(), if (same) complete else emptySet(),
            snapshot?.takeIf { it.first == profile }?.second.orEmpty())
    }
}

@Composable
internal fun smartLibraryContent(
    state: LibraryUiState, watched: WatchedUiState, complete: Set<String>, columns: Int, pattern: String,
    open: ((LibraryItem) -> Unit)?, actions: ((MetaPreview) -> Unit)?, retry: () -> Unit,
): LazyListScope.() -> Unit {
    val profiles by ProfileRepository.state.collectAsStateWithLifecycle()
    val profile = profiles.activeProfile?.profileIndex ?: ProfileRepository.activeProfileId
    val history = rememberLibraryHistory(profile, watched, complete)
    val cards = remember(history, state.sections) { history.cards(state.sections) }
    return key(profile, state.sourceMode) {
        var lists by remember { mutableStateOf(savedCollectionStore.load(profile, state.sourceMode)) }
        SmartLibraryRows(cards, lists, state.isLoading, state.errorMessage != null, columns, pattern,
            watched.watchedKeys, complete, open, actions, retry) { updated ->
            if (ProfileRepository.activeProfileId == profile && LibraryRepository.uiState.value.sourceMode == state.sourceMode) {
                savedCollectionStore.save(profile, state.sourceMode, updated)
                lists = updated
            }
        }
    }
}

@Composable
internal fun SmartLibraryRows(
    cards: List<SavedCard>, lists: List<SavedCollection>, loading: Boolean, error: Boolean,
    columns: Int, pattern: String, watched: Set<String>, complete: Set<String>,
    open: ((LibraryItem) -> Unit)?, actions: ((MetaPreview) -> Unit)?, retry: () -> Unit,
    save: (List<SavedCollection>) -> Unit,
): LazyListScope.() -> Unit {
    val byKey = remember(cards) { cards.associateBy { it.key } }
    var selection by remember { mutableStateOf<String?>(null) }
    val list = lists.firstOrNull { it.name == selection }
    val base = remember(list, cards) { list?.resolve(byKey) ?: cards }
    val initial = SavedFilters(order = if (list == null) SavedOrder.Added else SavedOrder.Manual)
    var filters by remember(selection) { mutableStateOf(initial) }
    val visible = remember(base, filters) { filters.apply(base) }
    var editing by remember { mutableStateOf<SavedCollection?>(null) }
    editing?.let { original ->
        CollectionEditor(original, lists, byKey, { editing = null }) { result ->
            val updated = lists.toMutableList()
            if (result == null) updated.remove(original)
            else if (original in updated) updated[updated.indexOf(original)] = result
            else updated.add(result)
            save(updated)
            selection = result?.name
            editing = null
        }
    }
    return {
        item("smart_controls") {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                var expanded by remember(selection) { mutableStateOf(false) }
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val all = htpcText("Todos os salvos", "All saved")
                        if (lists.isNotEmpty()) Choice(htpcText("Lista local", "Local list"), list?.name,
                            listOf(NuvioDropdownOption("", all)) + lists.map { NuvioDropdownOption(it.name, it.name) }) {
                            selection = it.ifEmpty { null }
                        } else Text(all, color = ProfileWhite, style = MaterialTheme.typography.titleMedium)
                        if (list != null) ProfileAction("smart_edit", htpcText("Editar lista", "Edit list"),
                            icon = Icons.Rounded.Edit) { editing = list }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ProfileAction("smart_filters", if (filters == initial) htpcText("Filtros", "Filters")
                            else htpcText("Filtros ativos", "Filters active"), icon = Icons.Rounded.Tune,
                            background = if (expanded) ProfileActionBackground.Primary else ProfileActionBackground.Subtle) {
                            expanded = !expanded
                        }
                        ProfileAction("smart_create", htpcText("Nova lista local", "New local list"), icon = Icons.Rounded.Add,
                            background = ProfileActionBackground.Clear) { editing = SavedCollection() }
                    }
                }
                if (expanded) SavedControls(base, filters, initial) { filters = it }
            }
        }
        if (error) item {
            ProfileAction("smart_retry", htpcText("Falha ao atualizar. Tentar novamente", "Refresh failed. Retry"),
                Modifier.padding(horizontal = 16.dp), action = retry)
        }
        when {
            error && cards.isEmpty() -> Unit
            loading && cards.isEmpty() -> libraryVerticalSkeletonItems(columns)
            visible.isEmpty() -> item {
                Text(when {
                    cards.isEmpty() -> htpcText("Salve um filme ou uma série para começar.", "Save a movie or series to get started.")
                    base.isEmpty() -> htpcText("Edite a lista para incluir títulos salvos.", "Edit this list to add saved titles.")
                    else -> htpcText("Nenhum título corresponde aos filtros.", "No titles match these filters.")
                }, Modifier.padding(16.dp), color = ProfileMuted)
            }
            else -> items(visible.chunked(columns), key = { "smart_" + it.first().key }) { row ->
                val previews = remember(row, pattern) {
                    row.map { card -> card.item.toMetaPreview().let { if (pattern.isBlank()) it else it.withCustomPosterUrl(pattern) } }
                }
                val entries = remember(row, previews) { previews.mapIndexed { i, item -> item.stableKey() to row[i] }.toMap() }
                PosterGridRow(previews, columns, Modifier.padding(horizontal = 16.dp),
                    watchedKeys = watched, fullyWatchedSeriesKeys = complete,
                    onPosterClick = open?.let { callback -> { item -> entries[item.stableKey()]?.let { callback(it.item) } } },
                    onPosterLongClick = actions, focusId = { "smart_card_" + it.stableKey() },
                    simplifiedCards = true, hoverPreview = true, footer = { item -> entries[item.stableKey()]?.let { SavedProgress(it) } })
            }
        }
    }
}

@Composable
private fun Choice(title: String, value: String?, options: List<NuvioDropdownOption>, change: (String) -> Unit) {
    val selected = options.firstOrNull { it.key == value } ?: options.first()
    NuvioDropdownChip(title, selected.label, selected.key, options, profileStyle = true,
        modifier = Modifier.widthIn(max = 240.dp), onSelected = { change(it.key) })
}

@Composable
private fun SavedControls(cards: List<SavedCard>, filters: SavedFilters, initial: SavedFilters, change: (SavedFilters) -> Unit) {
    val types = remember(cards) { cards.map { it.item.type }.distinct() }
    val years = remember(cards) { cards.mapNotNull { libraryReleaseYear(it.item) }.distinct().sortedDescending() }
    val genres = remember(cards) { cards.flatMap { it.item.genres }.filter { it.isNotBlank() }.distinctBy { it.lowercase() }.sorted() }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically) {
        SavedStatus.entries.forEach { status ->
            val count = remember(cards, status) { cards.count { status == SavedStatus.All || it.status == status ||
                status == SavedStatus.NewEpisodes && it.newEpisode } }
            if (status != SavedStatus.NewEpisodes || count > 0 || filters.status == status) {
                val label = when (status) {
                    SavedStatus.All -> htpcText("Todos", "All")
                    SavedStatus.Planned -> htpcText("Quero assistir", "Watch later")
                    SavedStatus.InProgress -> htpcText("Assistindo", "Watching")
                    SavedStatus.Finished -> htpcText("Concluídos", "Finished")
                    SavedStatus.NewEpisodes -> htpcText("Novos episódios", "New episodes")
                }
                ProfileAction("smart_status_$status", "$label · $count", groupKey = "smart_status",
                    background = if (filters.status == status) ProfileActionBackground.Primary else ProfileActionBackground.Subtle) {
                    change(filters.copy(status = status))
                }
            }
        }
        if (filters != initial) ProfileAction("smart_reset", htpcText("Limpar", "Reset")) { change(initial) }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (types.size > 1 || filters.type != null) Choice(htpcText("Tipo", "Type"), filters.type,
            listOf(NuvioDropdownOption("", htpcText("Todos os tipos", "All types"))) +
                types.map { NuvioDropdownOption(it, localizedMediaTypeLabel(it)) }) { change(filters.copy(type = it.ifEmpty { null })) }
        if (genres.isNotEmpty() || filters.genre != null) Choice(htpcText("Gênero", "Genre"), filters.genre,
            listOf(NuvioDropdownOption("", htpcText("Todos os gêneros", "All genres"))) +
                genres.map { NuvioDropdownOption(it, it) }) { change(filters.copy(genre = it.ifEmpty { null })) }
        if (years.isNotEmpty() || filters.year != null) Choice(htpcText("Ano", "Year"), filters.year?.toString(),
            listOf(NuvioDropdownOption("", htpcText("Qualquer ano", "Any year"))) +
                years.map { NuvioDropdownOption(it.toString(), it.toString()) }) { change(filters.copy(year = it.toIntOrNull())) }
        Choice(htpcText("Ordenar", "Sort"), filters.order.name, SavedOrder.entries.filter {
            it != SavedOrder.Manual || initial.order == SavedOrder.Manual
        }.map { order -> NuvioDropdownOption(order.name, when (order) {
            SavedOrder.Added -> htpcText("Adicionados recentemente", "Recently added")
            SavedOrder.Activity -> htpcText("Atividade recente", "Recent activity")
            SavedOrder.Released -> htpcText("Lançamento", "Release year")
            SavedOrder.Rating -> htpcText("Maior nota", "Top rated")
            SavedOrder.Title -> htpcText("Título", "Title")
            SavedOrder.Manual -> htpcText("Ordem da lista", "List order")
        }) }) { change(filters.copy(order = SavedOrder.valueOf(it))) }
    }
}

@Composable
private fun SavedProgress(card: SavedCard) {
    val resume = card.resume
    if (resume == null && !card.newEpisode && !card.upcoming && card.status == SavedStatus.Planned) return
    val episode = if (resume?.seasonNumber != null && resume.episodeNumber != null)
        htpcText("T", "S") + resume.seasonNumber + " E" + resume.episodeNumber else null
    val label = when {
        card.newEpisode -> listOfNotNull(htpcText("Novo", "New"), episode).joinToString(" · ")
        resume?.isNextUp == true -> listOfNotNull(htpcText("Próximo", "Next"), episode).joinToString(" · ")
        resume != null -> listOfNotNull(episode, card.minutesLeft?.let { htpcText("Faltam $it min", "$it min left") }
            ?: "${(resume.progressFraction * 100).toInt()}%").joinToString(" · ")
        card.upcoming -> htpcText("Aguardando estreia", "Coming soon")
        card.status == SavedStatus.Finished -> htpcText("Concluído", "Finished")
        card.status == SavedStatus.InProgress -> htpcText("Assistindo", "Watching")
        else -> htpcText("Quero assistir", "Watch later")
    }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (resume != null && resume.progressFraction > 0f && !resume.isNextUp) Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(ProfileControlFill)) {
            val fraction = if (card.status == SavedStatus.Finished) 1f else resume?.progressFraction ?: 0f
            if (fraction > 0) Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceAtMost(1f)).background(ProfileWhite))
        }
        Text(label, color = if (card.newEpisode) ProfileWhite else ProfileMuted, style = MaterialTheme.typography.labelMedium,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
