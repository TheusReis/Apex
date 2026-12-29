package com.nuvio.app.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.intl.Locale
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.features.details.MetaDetailsRepository
import com.nuvio.app.features.tmdb.TmdbMetadataService
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import com.nuvio.app.isDesktop
import kotlinx.coroutines.withTimeoutOrNull
import com.nuvio.app.features.cloud.CloudLibraryContentType
import com.nuvio.app.core.i18n.localizedEpisodeTitle
import com.nuvio.app.features.watchprogress.ContinueWatchingItem
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

private data class ContinueWatchingTitleKey(val type: String, val id: String, val season: Int? = null, val episode: Int? = null)

private val continueWatchingTitles = linkedMapOf<ContinueWatchingTitleKey, String>()

internal fun cachedContinueWatchingTitle(type: String, id: String): String? =
    continueWatchingTitles[ContinueWatchingTitleKey(type, id)]

private fun cacheContinueWatchingTitle(key: ContinueWatchingTitleKey, title: String) {
    continueWatchingTitles[key] = title
    if (continueWatchingTitles.size > 96) continueWatchingTitles.remove(continueWatchingTitles.keys.first())
}

@Composable
fun localizedContinueWatchingSubtitle(item: ContinueWatchingItem, compact: Boolean = false): String {
    val seasonNumber = item.seasonNumber
    val episodeNumber = item.episodeNumber
    val episodeTitle = rememberContinueWatchingEpisodeTitle(item)

    val base = when {
        seasonNumber != null && episodeNumber != null ->
            stringResource(Res.string.compose_player_episode_code_full, seasonNumber, episodeNumber)
        item.parentMetaType.equals(CloudLibraryContentType, ignoreCase = true) ->
            stringResource(Res.string.library_source_cloud)
        else ->
            stringResource(Res.string.media_movie)
    }

    return episodeTitle?.let { "$base • $it" } ?: base
}

@Composable
internal fun rememberContinueWatchingTitle(item: ContinueWatchingItem): String {
    return rememberHomeTitle(item.parentMetaId, item.parentMetaType, item.title)
}

@Composable
internal fun rememberHomeTitle(id: String, type: String, fallback: String): String {
    if (!isDesktop || Locale.current.language != "pt" || type !in setOf("movie", "series")) return fallback

    return rememberPortugueseTitle(id, type, fallback)
}

@Composable
internal fun rememberPortugueseTitle(id: String, type: String, fallback: String): String {
    val settings by TmdbSettingsRepository.uiState.collectAsStateWithLifecycle()
    val key = ContinueWatchingTitleKey(type, id)
    var title by remember(key, settings.apiKey) { mutableStateOf(continueWatchingTitles[key]) }
    ScreenActivityEffect(id, type, settings.apiKey) { active ->
        if (!active || title != null) return@ScreenActivityEffect
        title = try {
            withTimeoutOrNull(5_000) {
                TmdbMetadataService.fetchPortugueseTitle(id, type, MetaDetailsRepository.peek(type, id)?.imdbId)?.name
            }?.takeIf { it.isNotBlank() }?.also { cacheContinueWatchingTitle(key, it) }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }
    return title ?: fallback
}

@Composable
internal fun rememberContinueWatchingEpisodeTitle(item: ContinueWatchingItem): String? {
    val fallback = localizedEpisodeTitle(item.episodeTitle, item.episodeNumber)
    val season = item.seasonNumber ?: return fallback
    val episode = item.episodeNumber ?: return fallback
    if (item.parentMetaType != "series" || Locale.current.language != "pt") return fallback

    val settings by TmdbSettingsRepository.uiState.collectAsStateWithLifecycle()
    val id = item.parentMetaId
    val key = ContinueWatchingTitleKey("series", id, season, episode)
    var translation by remember(key, settings.apiKey) { mutableStateOf(continueWatchingTitles[key]) }
    ScreenActivityEffect(id, season, episode, settings.apiKey) { active ->
        if (!active || translation != null) return@ScreenActivityEffect
        translation = withTimeoutOrNull(3_000) {
            TmdbMetadataService.fetchPortugueseHomeTranslation(
                id = id,
                type = "series",
                season = season,
                episode = episode,
                fallbackImdbId = MetaDetailsRepository.peek("series", id)?.imdbId,
            )?.title
        }?.also { cacheContinueWatchingTitle(key, it) }
    }
    return translation ?: fallback
}
