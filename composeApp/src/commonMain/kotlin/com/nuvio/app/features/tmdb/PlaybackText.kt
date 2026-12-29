package com.nuvio.app.features.tmdb

import androidx.compose.runtime.*
import androidx.compose.ui.text.intl.Locale
import com.nuvio.app.features.details.MetaDetailsRepository
import com.nuvio.app.isDesktop
import kotlinx.coroutines.withTimeoutOrNull

internal data class PlaybackText(
    val title: String,
    val logo: String?,
    val episodeTitle: String?,
    val description: String?,
) {
    fun localized(series: TmdbPortugueseTitle?, episode: TmdbHomeTranslation?, episodic: Boolean) = copy(
        title = series?.name ?: title,
        logo = if (series != null) series.localizedLogo(logo) else logo,
        episodeTitle = episode?.title ?: episodeTitle,
        description = if (episodic) episode?.overview ?: description else series?.overview ?: description,
    )
}

// Resolve display fields independently of source selection and playback identity.
@Composable
internal fun rememberPlaybackText(
    id: String?, type: String?, season: Int?, episode: Int?, original: PlaybackText,
): State<PlaybackText> {
    if (!isDesktop || Locale.current.language != "pt" || id.isNullOrBlank() ||
        (type != "series" && type != "movie" && type != "tv")) return rememberUpdatedState(original)
    val cachedTitle = remember(type, id) { com.nuvio.app.core.ui.cachedContinueWatchingTitle(type, id) }
    val episodic = season != null && episode != null
    val imdb = remember(id, type) { MetaDetailsRepository.peek(type, id)?.imdbId }
    val settings by TmdbSettingsRepository.uiState.collectAsState()
    var resolved by remember(id, type, settings.apiKey) { mutableStateOf(false) }
    var facts by remember(id, type, settings.apiKey) { mutableStateOf<TmdbPortugueseTitle?>(null) }
    var translation by remember(id, type, season, episode, settings.apiKey) { mutableStateOf<TmdbHomeTranslation?>(null) }
    LaunchedEffect(id, type, settings.apiKey) {
        facts = withTimeoutOrNull(5000) { TmdbMetadataService.fetchPortugueseTitle(id, type, imdb) }
        resolved = true
    }
    LaunchedEffect(id, type, season, episode, settings.apiKey) {
        if (episodic) translation = withTimeoutOrNull(5000) {
            TmdbMetadataService.fetchPortugueseHomeTranslation(id, type, season, episode, imdb)
        }
    }
    val base = if (resolved) original else original.copy(title = cachedTitle ?: original.title, logo = null)
    return rememberUpdatedState(base.localized(facts, translation, episodic))
}
