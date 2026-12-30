package com.apex.app.features.cinema

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apex.app.core.ui.apexFocusBorder
import com.apex.app.LocalDesktopTvMode
import com.apex.app.cinemaAchievementState
import com.apex.app.features.details.MetaDetails
import com.apex.app.features.profiles.ProfileRepository
import com.apex.app.features.watched.watchedItemKey
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import apex.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

internal class CinemaDetail(val item: FranchiseProgress, val open: () -> Unit) {
    // The poster rail uses TMDB keys even when the active tracker stored IMDb IDs.
    val watchedKeys = item.watched.filter { it.id > 0 }.mapTo(mutableSetOf()) { watchedItemKey("movie", "tmdb:${it.id}") }
}

internal val LocalCinemaDetail = compositionLocalOf<CinemaDetail?> { null }

internal fun CinemaState.collectionFor(meta: MetaDetails, activeProfile: Int): FranchiseProgress? {
    if (profileId != activeProfile) return null
    seriesKey(meta.type, meta.id)?.let { key ->
        val id = seriesId(key)
        val imdb = meta.imdbId?.let { seriesKey(meta.type, it) }?.let(::seriesId)
        val art = worldArt[id] ?: imdb?.let(worldArt::get)
        return collections.find { item ->
            item.id == id || item.id == imdb || (art != null && worldArt[item.id] == art) ||
                (item.verifiedLevel != null && item.series?.id?.let {
                it == meta.id || it == meta.imdbId || it.removePrefix("imdb:") == meta.id.removePrefix("imdb:")
            } == true)
        }
    }
    if (meta.type.lowercase() !in setOf("movie", "film")) return null
    meta.tmdbCollectionId?.let { id -> return collections.firstOrNull { it.id == id } }
    // Older metadata can lack the collection ID. Never match by translated title.
    val movie = meta.id.removePrefix("tmdb:").removePrefix("movie:").toIntOrNull()
    val parts = meta.collectionItems.mapNotNullTo(mutableSetOf()) { it.id.removePrefix("tmdb:").toIntOrNull() }
    if (movie == null && parts.isEmpty()) return null
    return collections.firstOrNull { item ->
        if (item.series != null || item.id < 0) return@firstOrNull false
        fun matches(film: CinemaFilm) = film.id == movie || film.id in parts
        item.watched.any(::matches) || item.remaining.any(::matches)
    }
}

@Composable
internal fun rememberCinemaDetail(meta: MetaDetails, onOpen: (Int, Int) -> Unit): CinemaDetail? {
    val profile by ProfileRepository.state.collectAsStateWithLifecycle()
    val active = profile.activeProfile?.profileIndex ?: ProfileRepository.activeProfileId
    val latestOpen by rememberUpdatedState(onOpen)
    if (LocalDesktopTvMode.current?.enabled == true) {
        return cinemaAchievementState().collectionFor(meta, active)?.let { item ->
            CinemaDetail(item) { latestOpen(active, item.id) }
        }
    }
    return key(active, meta.id, meta.imdbId, meta.type, meta.tmdbCollectionId, meta.collectionItems) {
        val stream = CinemaRepository.uiState
        val selected = remember { stream.map { it.collectionFor(meta, active) }.distinctUntilChanged() }
        val item by selected.collectAsStateWithLifecycle(initialValue = stream.value.collectionFor(meta, active))
        remember(item) { item?.let { CinemaDetail(it) { latestOpen(active, it.id) } } }
    }
}

@Composable
internal fun CinemaDetailLink(detail: CinemaDetail, compact: Boolean) {
    val item = detail.item
    val shape = RoundedCornerShape(16.dp)
    val progress = stringResource(Res.string.cinema_progress, item.watched.size, item.total)
    val status = when {
        item.hasNewChapters -> stringResource(Res.string.cinema_chapters)
        item.hasPlatinum -> stringResource(Res.string.cinema_earned)
        item.total == 1 -> stringResource(Res.string.cinema_single)
        item.remaining.size == 1 -> stringResource(if (item.series != null) Res.string.cinema_episode_last else Res.string.cinema_last)
        else -> stringResource(if (item.series != null) Res.string.cinema_episode_left else Res.string.cinema_left, item.remaining.size)
    }
    val accent = if (item.hasPlatinum) ice else Color.White
    val title = if (compact) item.name else item.name + "   •   " + progress
    val percent = "${(item.fraction * 100).roundToInt()}%"
    Row(Modifier.fillMaxWidth().apexFocusBorder(shape).clip(shape)
        .background(Brush.horizontalGradient(listOf(
            if (item.hasPlatinum) Color(0xF0253B53) else Color(0xEB27282F), Color(0xDA15161C),
        )))
        .clickable(role = Role.Button, onClick = detail.open)
        .padding(start = 8.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PlatinumEmblem(item, Modifier.size(if (compact) 48.dp else 68.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold)
            val caption = when {
                compact -> "${item.watched.size}/${item.total}   •   $status"
                item.platinum != null -> item.platinum.caption() +
                    if (item.hasNewChapters) "   •   $status" else ""
                else -> status
            }
            Text(caption, color = accent, maxLines = if (compact) 1 else 2, overflow = TextOverflow.Ellipsis,
                style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium)
            if (!compact) {
                Box(Modifier.widthIn(max = 360.dp).fillMaxWidth().height(4.dp).clip(CircleShape)
                    .background(Color.White.copy(alpha = .18f))) {
                    Box(Modifier.fillMaxWidth(item.fraction).fillMaxHeight().background(accent))
                }
            }
        }
        if (!compact) Text(percent, color = accent, style = MaterialTheme.typography.titleMedium)
        Icon(Icons.AutoMirrored.Filled.ArrowForward, stringResource(Res.string.cinema_title),
            Modifier.size(20.dp), tint = accent)
    }
}
