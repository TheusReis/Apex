package com.nuvio.app.features.cinema

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.ProfileCardShape
import com.nuvio.app.ProfileMuted
import com.nuvio.app.ProfilePanelBrush
import com.nuvio.app.cinemaAchievementState
import com.nuvio.app.htpcText
import com.nuvio.app.features.home.HomeRepository
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.trakt.TraktAuthRepository
import com.nuvio.app.features.trakt.TraktConnectionMode
import com.nuvio.app.features.watched.WatchedRepository
import com.nuvio.app.features.watchprogress.CurrentDateProvider

internal data class LibraryCinema(
    val state: CinemaState,
    val connected: Boolean,
    val suggestions: List<MetaPreview>,
)

@Composable
internal fun rememberLibraryCinema(): LibraryCinema {
    val state = cinemaAchievementState()
    val auth by TraktAuthRepository.uiState.collectAsStateWithLifecycle()
    val home by HomeRepository.uiState.collectAsStateWithLifecycle()
    val history by WatchedRepository.uiState.collectAsStateWithLifecycle()
    val picks = remember(state, home, history) {
        if (state.profileId != null && history.isLoaded && history.profileId == state.profileId) {
            suggestions(home.heroItems + home.sections.flatMap { it.items }, history.items, state.collections,
                CurrentDateProvider.todayIsoDate())
        } else emptyList()
    }
    return LibraryCinema(state, auth.mode == TraktConnectionMode.CONNECTED, picks)
}

internal fun LazyListScope.libraryCinemaItems(
    cinema: LibraryCinema,
    width: Dp,
    onCollection: (Int, Int) -> Unit,
    onSuggestion: ((MetaPreview) -> Unit)?,
) {
    val state = cinema.state
    val groups = state.collections.groupBy(FranchiseProgress::shelf)
    val shelves = CinemaShelf.entries.mapNotNull { shelf -> groups[shelf]?.let { shelf to it } }
    val cardWidth = (width * .22f).coerceIn(135.dp, 225.dp)
    if (shelves.isEmpty()) item("library_cinema_empty") {
        Text(
            if (cinema.connected) htpcText("As coleções aparecem aqui conforme suas reproduções forem verificadas.",
                "Collections appear here as your viewing is verified.")
            else htpcText("Conecte o Trakt para acompanhar seu progresso.", "Connect Trakt to track your progress."),
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).background(ProfilePanelBrush, ProfileCardShape).padding(14.dp),
            color = ProfileMuted, style = MaterialTheme.typography.bodyMedium,
        )
    }
    items(shelves, key = { "library_cinema_${it.first.name}" }) { (shelf, collections) ->
        CinemaRow(shelf, collections, 16.dp, cardWidth, null, onFocus = {}, onOpen = { collection ->
            state.profileId?.let { onCollection(it, collection) }
        }, libraryStyle = true)
    }
    if (cinema.suggestions.isNotEmpty() && onSuggestion != null) item("library_cinema_suggestions") {
        SuggestionsRow(cinema.suggestions, 16.dp, cardWidth, false, {}, onSuggestion)
    }
}
