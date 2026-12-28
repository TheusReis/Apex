package com.nuvio.app.features.cinema

import com.nuvio.app.core.time.EpisodeReleaseDatePlatform
import com.nuvio.app.features.watched.WatchedItem

internal val filmGoals = listOf(5, 10, 25, 50, 100, 250, 500, 1000)

private fun movieKey(id: String): String {
    val raw = id.trim()
    val key = raw.lowercase().removePrefix("imdb:").removePrefix("tmdb:").removePrefix("movie:")
        .substringBefore(':').substringBefore('/')
    return if (movieId.matches(key)) key else raw
}

internal fun movieHistory(items: List<WatchedItem>): Map<String, Long> = buildMap {
    for (item in items) {
        if (item.season != null || item.episode != null || item.type.trim().lowercase() !in movieTypes) continue
        val id = movieKey(item.id)
        if (id.isBlank()) continue
        val previous = get(id)
        val time = item.markedAtEpochMs
        if (previous == null || previous <= 0 || time in 1 until previous) put(id, time)
    }
}

data class FilmCompletions(
    val dates: Map<String, String?> = emptyMap(),
    val aliases: Map<String, String> = emptyMap(),
) {
    val count get() = dates.size

    internal fun find(type: String, id: String, imdbId: String? = null): FilmSeal? {
        if (type.lowercase() !in movieTypes) return null
        for (ref in listOfNotNull(id, imdbId)) {
            val key = movieKey(ref)
            val canonical = aliases[key] ?: key
            if (canonical in dates) return FilmSeal(dates[canonical])
        }
        return null
    }

    internal fun milestoneDates(): Map<Int, String?> {
        val ordered = dates.values.filterNotNull().sorted()
        // Unknown timestamps cannot tell us which day a threshold was crossed.
        return filmGoals.filter { it <= count }.associateWith { goal ->
            if (ordered.size == count) ordered[goal - 1] else null
        }
    }
}

internal data class FilmSeal(val date: String?)

internal fun CinemaCache.completions(history: Map<String, Long>, today: String): FilmCompletions {
    val aliases = movies.mapValues { it.value.movieId.toString() }
    val dates = mutableMapOf<String, String?>()
    for ((key, time) in history) {
        val canonical = aliases[key] ?: key
        val date = time.takeIf { it >= 86_400_000L }?.let(EpisodeReleaseDatePlatform::localIsoDateAtEpochMs)
            ?.takeIf { it <= today }
        val old = dates[canonical]
        if (old == null || date != null && date < old) dates[canonical] = date
    }
    return FilmCompletions(dates, aliases)
}
