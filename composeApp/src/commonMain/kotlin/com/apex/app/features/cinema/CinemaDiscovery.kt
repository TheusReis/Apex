package com.apex.app.features.cinema

import com.apex.app.features.watched.WatchedItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.Serializable

@Serializable
data class CinemaFilm(
    val id: Int,
    val title: String,
    val releaseDate: String?,
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val videoId: String? = null,
    val episodeIdentity: String? = null,
)

data class FranchiseProgress(
    val id: Int,
    val name: String,
    val watched: List<CinemaFilm>,
    val remaining: List<CinemaFilm>,
    val platinum: Platinum? = null,
    val logoPath: String? = null,
    val artworkPath: String? = null,
    val series: CinemaSeries? = null,
    val verifiedLevel: Int? = null,
    val earnedOn: String? = null,
    val alternateEpisodes: List<CinemaFilm> = emptyList(),
    val episodeAliases: Map<Int, Int> = emptyMap(),
    val creditedBy: Map<Int, Int> = emptyMap(),
) {
    val total: Int get() = watched.size + remaining.size
    val fraction: Float get() = if (total == 0) 0f else watched.size.toFloat() / total
    val qualifiesForPlatinum: Boolean get() = total >= 2 && remaining.isEmpty()
    val hasPlatinum: Boolean get() = verifiedLevel?.let { it == MedalRank.entries.size } ?: (platinum != null || qualifiesForPlatinum)
    val hasNewChapters: Boolean get() = platinum != null && remaining.isNotEmpty()
}

@Serializable
internal data class Membership(val movieId: Int, val franchiseId: Int?, val checkedAt: Long)

@Serializable
internal data class Franchise(
    val name: String,
    val films: List<CinemaFilm>,
    val language: String,
    val checkedAt: Long,
    val artworkPath: String? = null,
    val series: CinemaSeries? = null,
    val previousEpisodes: Map<Int, String> = emptyMap(),
)

@Serializable
internal data class CinemaCache(
    val movies: MutableMap<String, Membership> = mutableMapOf(),
    val franchises: MutableMap<Int, Franchise> = mutableMapOf(),
    val logos: MutableMap<Int, TrophyLogo> = mutableMapOf(),
)

internal fun cinemaHistory(items: List<WatchedItem>): Map<String, Long> = buildMap {
    for (item in items) {
        val show = seriesKey(item.type, item.id)
        val id = if (show != null) {
            val code = episodeCode(item.season, item.episode) ?: continue
            "$show|$code"
        } else {
            if (item.season != null || item.episode != null || item.type.trim().lowercase() !in movieTypes) continue
            item.id.trim().lowercase().removePrefix("imdb:").removePrefix("tmdb:").removePrefix("movie:")
                .substringBefore(':').substringBefore('/').takeIf(movieId::matches) ?: continue
        }
        val time = item.markedAtEpochMs
        val previous = get(id)
        if (previous == null || previous <= 0 || time in 1 until previous) put(id, time)
    }
}

internal val movieTypes = setOf("movie", "film")
internal val movieId = Regex("(tt)?[0-9]+")
private const val day = 86_400_000L

internal fun CinemaCache.progress(ids: Set<String>, today: String): List<FranchiseProgress> {
    val known = ids.mapNotNull(::member)
    val episodes = known.filter { it.movieId < 0 }.groupBy { it.franchiseId }
    val seen = known.mapTo(mutableSetOf()) { it.movieId }
    ids.mapNotNullTo(seen) { it.toIntOrNull() }
    return known.mapNotNull { it.franchiseId }.distinct().mapNotNull { id ->
        val franchise = franchises[id] ?: return@mapNotNull null
        val released = franchise.films.distinctBy { it.id }
            .filter { it.releaseDate != null && it.releaseDate.length == 10 && it.releaseDate <= today }
            .sortedBy { it.releaseDate }
        val localSeen = if (id < 0) episodes[id].orEmpty().mapTo(mutableSetOf()) { it.movieId } else seen
        FranchiseProgress(id, franchise.name, emptyList(), emptyList(),
            series = franchise.series, logoPath = franchise.series?.logo ?: logos[id]?.path,
            artworkPath = franchise.artworkPath ?: released.firstNotNullOfOrNull { it.backdropPath ?: it.posterPath })
            .withEpisodeCredit(released, localSeen, franchise.previousEpisodes)
            .takeIf { it.watched.isNotEmpty() }
    }
}

internal interface CinemaSource {
    suspend fun series(key: String, language: String, now: Long): Franchise? = null
    suspend fun membership(id: String, now: Long): Membership?
    suspend fun franchise(id: Int, language: String, now: Long): Franchise?
}

// Keep stale data on transport errors. A successful lookup with no franchise is cacheable.
internal suspend fun CinemaCache.discover(
    ids: Set<String>,
    language: String,
    now: Long,
    source: CinemaSource,
    checkpoint: () -> Unit,
): Boolean {
    val requested = mutableSetOf<Int>()
    var failures = 0
    var pending = false
    var changes = 0
    suspend fun <T> lookup(request: suspend () -> T?): T? {
        currentCoroutineContext().ensureActive()
        // Slow down during outages without letting a few unmappable IDs block older history.
        if (failures >= 4) delay(60_000L)
        val result = try {
            request()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
        if (result == null) {
            failures++
            pending = true
        } else {
            failures = 0
            changes++
        }
        return result
    }
    val titles = ids.mapTo(linkedSetOf()) { if ('|' in it) it.substringBeforeLast('|') else it }
    for (id in titles) {
        if ('|' in id) {
            val key = seriesId(id)
            val old = franchises[key]
            if (old == null || old.language != language || now - old.checkedAt !in 0L until day) {
                // A catalog without episode metadata is not a TMDB outage.
                try {
                    source.series(id, language, now)?.let {
                        franchises[key] = it.rememberPositions(old)
                        changes++
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    pending = true
                }
            }
        } else {
            val previous = movies[id]
            if (previous == null || now - previous.checkedAt !in 0L until 30 * day) {
                lookup { source.membership(id, now) }?.let { movies[id] = it }
            }
            val key = movies[id]?.franchiseId
            if (key != null && requested.add(key)) {
                val old = franchises[key]
                if (old == null || old.language != language || now - old.checkedAt !in 0L until day) {
                    lookup { source.franchise(key, language, now) }?.let { franchises[key] = it }
                }
            }
        }
        if (changes >= 10) {
            checkpoint()
            changes = 0
        }
    }
    if (changes > 0) checkpoint()
    return pending
}
