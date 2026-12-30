package com.apex.app.features.cinema

import com.apex.app.features.details.MetaVideo

private val episodeImdb = Regex("tt[0-9]+")
internal fun MetaVideo.episodeIdentity(parent: String, showImdb: String?): String? {
    val stable = (imdbId ?: id).takeIf {
        it.matches(episodeImdb) && it != parent && it != showImdb && !id.startsWith("$it:")
    }
    if (stable != null) return stable
    episodeCode(imdbSeason, imdbEpisode)?.let { return "imdb-position:$it" }
    // With no external identity, require all four fields. Ignore short placeholder descriptions.
    val description = overview?.trim()?.takeIf { it.length >= 64 } ?: return null
    val minutes = runtime?.takeIf { it > 0 } ?: return null
    val day = released?.take(10) ?: return null
    if (title.isBlank()) return null
    return "metadata:$day:$minutes:${title.trim().lowercase()}:${description.lowercase()}"
}

// Remember retired positions only. Never transfer credit onto a reused slot.
internal fun Franchise.rememberPositions(old: Franchise?): Franchise {
    if (old == null || old.series?.id != series?.id) return this
    val previous = old.previousEpisodes.toMutableMap()
    old.films.forEach { film -> film.episodeIdentity?.let { previous[film.id] = it } }
    films.forEach { previous.remove(it.id) }
    return copy(previousEpisodes = previous)
}

internal fun FranchiseProgress.withEpisodeCredit(
    films: List<CinemaFilm>,
    seen: Set<Int>,
    previous: Map<Int, String> = emptyMap(),
): FranchiseProgress {
    val aliases = mutableMapOf<Int, Int>()
    val current = films.associateBy { it.id }
    // Failure to Communicate is listed in production order or broadcast order.
    if (series?.id?.removePrefix("tmdb:") in setOf("2692", "tt0273855")) {
        val old = checkNotNull(episodeCode(1, 12))
        val aired = checkNotNull(episodeCode(2, 19))
        if (aired in current) aliases[old] = aired
        else if (old in current) aliases[aired] = old
    }
    val identities = mutableMapOf<String, Int>()
    for (film in films) {
        val identity = film.episodeIdentity ?: continue
        val target = identities.getOrPut(identity) { aliases[film.id] ?: film.id }
        if (target != film.id && film.id !in aliases) aliases[film.id] = target
    }
    for ((position, identity) in previous) {
        if (position !in current && position !in aliases) identities[identity]?.let { aliases[position] = it }
    }
    val credited = mutableMapOf<Int, Int>()
    for ((position, target) in aliases) {
        if (position in seen && target !in seen) credited[target] = position
    }
    val (alternate, unique) = films.partition { it.id in aliases }
    val (watched, remaining) = unique.partition { it.id in seen || it.id in credited }
    return copy(watched = watched, remaining = remaining, alternateEpisodes = alternate,
        episodeAliases = aliases, creditedBy = credited)
}
