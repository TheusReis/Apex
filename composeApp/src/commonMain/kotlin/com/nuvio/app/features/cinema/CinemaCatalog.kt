package com.nuvio.app.features.cinema

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.controller.ControllerFocusEngine
import com.nuvio.app.controller.ProvideControllerRowLazyListState
import com.nuvio.app.controller.controllerFocusable
import com.nuvio.app.core.ui.NuvioAsyncImage
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.home.stableKey
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import com.nuvio.app.features.watched.WatchedItem
import com.nuvio.app.features.watchprogress.CurrentDateProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

private fun catalogKey(type: String, id: String): String? = seriesKey(type, id)
    ?: if (type.lowercase() in setOf("movie", "film")) "movie|" + id.removePrefix("imdb:").removePrefix("tmdb:").removePrefix("movie:") else null

internal fun suggestions(catalog: List<MetaPreview>, history: List<WatchedItem>, collections: List<FranchiseProgress>, today: String): List<MetaPreview> {
    val seen = history.mapNotNullTo(mutableSetOf()) { catalogKey(it.type, it.id) }
    for (item in collections) if (item.series == null) {
        (item.watched + item.remaining).forEach { seen.add("movie|${it.id}") }
    }
    val names = history.mapTo(mutableSetOf()) { it.name.trim().lowercase() }
    val titles = catalog.distinctBy { catalogKey(it.type, it.id) }
    val genres = titles.filter { catalogKey(it.type, it.id) in seen }.flatMap { it.genres }.toSet()
    return titles.filter {
        val key = catalogKey(it.type, it.id)
        key != null && key !in seen && it.name.trim().lowercase() !in names &&
            it.rawReleaseDate?.take(10)?.let { date -> date.length != 10 || date <= today } != false
    }.distinctBy { it.name.lowercase() }.sortedByDescending { it.genres.count(genres::contains) }.take(12)
}

@Composable
internal fun CinemaHint(media: MetaPreview) {
    if (com.nuvio.app.LocalDesktopTvMode.current?.enabled == true) {
        val verified = com.nuvio.app.cinemaAchievementState()
        val seal = verified.films.find(media.type, media.id)
        if (seal != null) VerifiedWatchBadge(date = seal.date)
        else {
            val id = media.id.removePrefix("imdb:").removePrefix("tmdb:")
            val collection = verified.collections.find { item ->
                item.series?.id?.removePrefix("tmdb:") == id ||
                    (item.series == null && (item.watched + item.remaining).any { it.id.toString() == id })
            }
            if (collection != null) PlatinumHint(collection)
        }
        return
    }
    val settings by TmdbSettingsRepository.uiState.collectAsStateWithLifecycle()
    val profile by ProfileRepository.state.collectAsStateWithLifecycle()
    val active = profile.activeProfile?.profileIndex ?: ProfileRepository.activeProfileId
    val state by CinemaRepository.uiState.collectAsStateWithLifecycle()
    if (!settings.enabled || !settings.useCollections) {
        if (state.profileId == active) state.films.find(media.type, media.id)?.let { FilmBadge(it) }
        return
    }
    val show = seriesKey(media.type, media.id)
    val movie = catalogKey(media.type, media.id)?.removePrefix("movie|") ?: return
    val known = remember(state, active, media.id, media.type) {
        if (state.profileId != active) null else state.collections.find { item ->
            if (show != null) item.id == seriesId(show)
            else item.series == null && (item.watched + item.remaining).any { it.id == movie.toIntOrNull() }
        }
    }
    val today = CurrentDateProvider.todayIsoDate()
    var resolved by remember(active, media.id, media.type, today) { mutableStateOf<Int?>(null) }
    LaunchedEffect(active, media.id, media.type, today, known != null) {
        if (known != null) return@LaunchedEffect
        delay(550)
        try {
            val candidate = if (show != null) {
                seriesId(show) to TmdbCinemaSource.series(show, settings.language, 0)
            } else {
                if (!movie.matches(Regex("(tt)?[0-9]+"))) return@LaunchedEffect
                val id = TmdbCinemaSource.membership(movie, 0)?.franchiseId ?: return@LaunchedEffect
                id to TmdbCinemaSource.franchise(id, settings.language, 0)
            }
            val films = candidate.second?.films ?: return@LaunchedEffect
            if (films.distinctBy { it.id }.count { it.releaseDate?.let { date -> date.length == 10 && date <= today } == true } >= 2)
                resolved = candidate.first
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // An unavailable banner hint must not block catalog browsing.
        }
    }
    val item = known ?: state.collections.find { it.id == resolved && state.profileId == active }
    if ((item?.total ?: 0) < 2 && (item != null || resolved == null)) {
        if (state.profileId == active) state.films.find(media.type, media.id)?.let { FilmBadge(it) }
        return
    }
    PlatinumHint(item)
}

@Composable
internal fun PlatinumHint(item: FranchiseProgress?) {
    val rank = item?.takeIf { it.verifiedLevel != null }?.medalRank
    if (rank != null) {
        Text(item.medalCaption(), color = ice, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        return
    }
    val earned = item?.hasPlatinum == true
    val tint = if (earned) ice else Color.White.copy(alpha = .78f)
    val label = if (earned) stringResource(Res.string.cinema_earned) else stringResource(Res.string.cinema_locked)
    val count = if (!earned && item != null) " · ${item.watched.size}/${item.total}" else ""
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(if (earned) Icons.Filled.EmojiEvents else Icons.Filled.Lock, null, Modifier.size(14.dp), tint = tint)
        Text(label + count, color = tint, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
internal fun SuggestionsRow(items: List<MetaPreview>, inset: Dp, width: Dp, default: Boolean,
    focus: (MetaPreview) -> Unit, open: (MetaPreview) -> Unit) {
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val shape = RoundedCornerShape(16.dp)
    fun id(media: MetaPreview) = "cinema_suggest_${media.stableKey()}"
    Column(Modifier.padding(top = 4.dp)) {
        Text(stringResource(Res.string.cinema_suggest), Modifier.padding(start = inset),
            color = Color.White, style = MaterialTheme.typography.titleLarge)
        ProvideControllerRowLazyListState(state) {
            LazyRow(state = state, contentPadding = PaddingValues(horizontal = inset, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                itemsIndexed(items, key = { _, media -> media.stableKey() }) { index, media ->
                    fun move(step: Int): Boolean {
                        val target = items.getOrNull(index + step) ?: return false
                        return ControllerFocusEngine.navigateLazyRowIndex(state, index + step, items.size, step > 0, scope, id(target))
                    }
                    Column(Modifier.width(width).controllerFocusable(id = id(media), groupKey = "cinema_suggest",
                        isDefaultFocus = default && index == 0, posterFocus = true, shape = shape, focusScale = 1.03f,
                        selectLabel = media.name, onFocused = { focus(media) }, onSelect = { open(media) },
                        onMoveLeft = { move(-1) }, onMoveRight = { move(1) })
                        .clip(shape).background(Color.White.copy(alpha = .08f)).clickable { open(media) }) {
                        NuvioAsyncImage(model = media.banner ?: media.landscapePoster ?: media.poster,
                            modifier = Modifier.fillMaxWidth().aspectRatio(1.94f), contentDescription = null,
                            contentScale = ContentScale.Crop)
                        Text(media.name, Modifier.padding(10.dp), color = Color.White, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}
