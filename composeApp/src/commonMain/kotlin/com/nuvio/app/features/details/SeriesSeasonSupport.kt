package com.nuvio.app.features.details

import nuvio.composeapp.generated.resources.streams_episode_fallback_title

internal data class SeasonProgress(val total: Int, val available: Int, val watched: Int)

internal fun seasonProgress(
    episodes: List<MetaVideo>,
    nowMs: Long,
    watched: (MetaVideo) -> Boolean,
): SeasonProgress {
    val unique = episodes.groupBy { it.episode?.toString() ?: "file:${it.id}" }
    var released = 0
    var completed = 0
    for (copies in unique.values) {
        val playable = copies.firstOrNull { it.available &&
            com.nuvio.app.core.time.isEpisodeReleaseAired(it.released, nowMs) != false } ?: continue
        released++
        if (watched(playable)) completed++
    }
    return SeasonProgress(unique.size, released, completed)
}

internal fun MetaVideo.isRecentRelease(nowMs: Long, watched: Boolean): Boolean {
    if (watched || !available) return false
    val release = com.nuvio.app.core.time.parseEpisodeReleaseEpochMs(released) ?: return false
    return nowMs - release in 0L until 7 * 86_400_000L
}

@androidx.compose.runtime.Composable
internal fun protectedEpisodeTitle(number: Int?): String {
    val label = org.jetbrains.compose.resources.stringResource(
        nuvio.composeapp.generated.resources.Res.string.streams_episode_fallback_title,
    )
    return if (number == null) label else "$label $number"
}

internal const val SPECIALS_SEASON_NUMBER = 0

internal val metaVideoSeasonEpisodeComparator: Comparator<MetaVideo> =
    compareBy<MetaVideo>(
        { seasonSortKey(it.season) },
        { it.episode ?: Int.MAX_VALUE },
        { it.released ?: "" },
        { it.title },
    )

/**
 * The numbered episodes in viewing order (season, then episode; specials last), each paired with
 * its position in the original list. Addons do not always send episodes in order, so anything that
 * lists them must sort them, while keeping the original index for lookups such as episode selection.
 */
internal fun List<MetaVideo>.numberedEpisodesInViewingOrder(): List<IndexedValue<MetaVideo>> =
    withIndex()
        .filter { (_, video) -> video.season != null || video.episode != null }
        .sortedWith(compareBy<IndexedValue<MetaVideo>, MetaVideo>(metaVideoSeasonEpisodeComparator) { it.value })

internal fun normalizeSeasonNumber(seasonNumber: Int?): Int =
    if (seasonNumber == null || seasonNumber <= SPECIALS_SEASON_NUMBER) {
        SPECIALS_SEASON_NUMBER
    } else {
        seasonNumber
    }

internal fun seasonSortKey(seasonNumber: Int?): Int =
    if (seasonNumber == null || seasonNumber <= SPECIALS_SEASON_NUMBER) {
        Int.MAX_VALUE
    } else {
        seasonNumber
    }

internal fun preferredEpisodeNumberForSeason(
    displayedSeasonNumber: Int,
    preferredSeasonNumber: Int?,
    preferredEpisodeNumber: Int?,
): Int? = preferredEpisodeNumber.takeIf { displayedSeasonNumber == preferredSeasonNumber }

internal fun MetaDetails.groupedEpisodesForDisplay(): Map<Int, List<MetaVideo>> {
    val numberedEpisodes = videos.filter { it.season != null || it.episode != null }
    return when {
        numberedEpisodes.isNotEmpty() -> numberedEpisodes
            .sortedWith(metaVideoSeasonEpisodeComparator)
            .groupBy { normalizeSeasonNumber(it.season) }
        type != "series" && videos.isNotEmpty() -> mapOf(normalizeSeasonNumber(null) to videos)
        else -> emptyMap()
    }
}
