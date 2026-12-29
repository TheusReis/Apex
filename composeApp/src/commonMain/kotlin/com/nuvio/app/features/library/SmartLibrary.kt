package com.nuvio.app.features.library

import com.nuvio.app.features.home.isUpcoming
import com.nuvio.app.features.watched.*
import com.nuvio.app.features.watchprogress.*
import kotlinx.coroutines.flow.MutableStateFlow

internal enum class SavedStatus { All, Planned, InProgress, Finished, NewEpisodes }
internal enum class SavedOrder { Added, Activity, Released, Rating, Title, Manual }

internal data class SavedCard(
    val item: LibraryItem,
    val status: SavedStatus,
    val activity: Long,
    val resume: ContinueWatchingItem?,
    val upcoming: Boolean,
) {
    val key get() = libraryDisplayItemKey(item)
    val newEpisode get() = resume?.let { it.isNextUp && it.isReleaseAlert } == true
    val minutesLeft: Long? get() = resume?.run {
        if (isNextUp || durationMs <= 0 || resumePositionMs !in 1 until durationMs) null
        else (durationMs - resumePositionMs + 59999) / 60000
    }
}

internal object LibraryEpisodes {
    val snapshot = MutableStateFlow<Pair<Int, List<ContinueWatchingItem>>?>(null)
    fun publish(profile: Int, cards: List<ContinueWatchingItem>) {
        snapshot.value = profile to cards.filter { it.isNextUp && !it.isWatched && !it.shufflePlayback }
    }
}

private fun key(type: String, id: String) = watchedItemTypeAliases(type).first() + ":" + id.trim()

// Use one index for all lists, including series where only an episode has a watched mark.
internal class LibraryHistory(
    progress: WatchProgressUiState, private val watched: WatchedUiState,
    private val complete: Set<String>, episodes: List<ContinueWatchingItem>,
) {
    private val latest = progress.entries.filter { it.isEffectivelyCompleted || it.lastPositionMs > 0 || it.progressFraction > 0 }
        .groupBy { key(it.parentMetaType, it.parentMetaId) }.mapValues { it.value.maxBy { row -> row.lastUpdatedEpochMs } }
    private val marks = watched.items.groupBy { key(it.type, it.id) }.mapValues { it.value.maxOf { row -> row.markedAtEpochMs } }
    private val next = episodes.filter { it.isNextUp && !it.isWatched && !it.shufflePlayback }
        .associateBy { key(it.parentMetaType, it.parentMetaId) }
    private val hidden = progress.hiddenContentIds

    fun card(item: LibraryItem): SavedCard {
        val ids = listOfNotNull(item.id, item.imdbId, item.tmdbId?.let { "tmdb:$it" }).distinct()
        val keys = ids.map { key(item.type, it) }
        val entry = keys.mapNotNull { latest[it] }.maxByOrNull { it.lastUpdatedEpochMs }
        val mark = keys.mapNotNull { marks[it] }.maxOrNull() ?: 0L
        val series = "series" in watchedItemTypeAliases(item.type)
        val watchedKeys = ids.flatMap { watchedItemKeys(item.type, it) }
        val finished = watchedKeys.any { it in watched.watchedKeys || series && it in complete } ||
            (!series && entry?.isEffectivelyCompleted == true)
        val hiddenItem = ids.any { it in hidden }
        val episode = if (series && !hiddenItem) keys.firstNotNullOfOrNull { next[it] } else null
        val future = episode?.isUpcoming() == true
        val active = entry?.takeIf { !hiddenItem && it.isResumable && it.lastUpdatedEpochMs >= mark }
        val resume = when {
            active != null -> active.toContinueWatchingItem()
            !future && (episode?.isReleaseAlert == true || !finished) -> episode
            else -> null
        }
        val status = when {
            resume != null -> SavedStatus.InProgress
            finished -> SavedStatus.Finished
            entry != null || mark > 0 || future -> SavedStatus.InProgress
            else -> SavedStatus.Planned
        }
        return SavedCard(item, status, maxOf(mark, entry?.lastUpdatedEpochMs ?: 0), resume, future)
    }

    fun cards(sections: List<LibrarySection>): List<SavedCard> = sections.flatMap { it.items }
        .distinctBy(::libraryDisplayItemKey).map(::card)
}

// Compute expensive keys once per item, keeping equal keys in their original order.
private inline fun <K : Comparable<K>> List<SavedCard>.byDescendingKey(
    key: (SavedCard) -> K?,
): List<SavedCard> = map { it to key(it) }.sortedByDescending { it.second }.map { it.first }

internal data class SavedFilters(
    val status: SavedStatus = SavedStatus.All,
    val type: String? = null,
    val genre: String? = null,
    val year: Int? = null,
    val order: SavedOrder = SavedOrder.Added,
) {
    fun apply(cards: List<SavedCard>): List<SavedCard> {
        val selected = cards.filter { card ->
            (status == SavedStatus.All || status == card.status || status == SavedStatus.NewEpisodes && card.newEpisode) &&
                (type == null || type == card.item.type) &&
                (genre == null || card.item.genres.any { it.equals(genre, true) }) &&
                (year == null || year == libraryReleaseYear(card.item))
        }
        return when (order) {
            SavedOrder.Manual -> selected
            SavedOrder.Added -> selected.sortedByDescending { it.item.savedAtEpochMs }
            SavedOrder.Activity -> selected.sortedByDescending { it.activity }
            SavedOrder.Title -> selected.map { it to it.item.name.lowercase() }.sortedBy { it.second }.map { it.first }
            SavedOrder.Released -> selected.byDescendingKey { libraryReleaseYear(it.item) }
            SavedOrder.Rating -> selected.byDescendingKey {
                it.item.imdbRating?.trim()?.replace(',', '.')?.toDoubleOrNull()?.takeIf { n -> n in 0.0..10.0 }
            }
        }
    }
}
