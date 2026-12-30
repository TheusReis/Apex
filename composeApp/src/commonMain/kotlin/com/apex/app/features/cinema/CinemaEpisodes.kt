package com.apex.app.features.cinema

import com.apex.app.features.details.MetaDetails
import com.apex.app.ContentPlayAction
import com.apex.app.features.tmdb.TmdbService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable

@Serializable
data class CinemaSeries(val type: String, val id: String, val title: String, val logo: String? = null)

internal fun seriesKey(type: String, id: String): String? {
    val kind = when (type.lowercase()) {
        "series", "tv", "show" -> "series"
        "anime", "cartoon" -> type.lowercase()
        else -> return null
    }
    return "$kind|${id.removePrefix("imdb:")}".takeIf { id.isNotBlank() && '|' !in id }
}

// Negative collection keys keep episodic titles separate from numeric TMDB movie collections.
internal fun seriesId(key: String): Int {
    var hash = 0x811c9dc5.toInt()
    for (char in key) hash = (hash xor char.code) * 16777619
    return hash or Int.MIN_VALUE
}

private const val EPISODE_STRIDE = 100000

internal data class CollectionPlaybackTarget(
    val type: String, val video: String, val parent: String, val season: Int?, val number: Int?,
)

internal suspend fun resolveCollectionTarget(
    film: CinemaFilm,
    show: CinemaSeries?,
    resolve: suspend (Int, String) -> String? = { id, type -> TmdbService.tmdbToImdb(id, type) },
): CollectionPlaybackTarget {
    val sourceId = show?.id ?: "tmdb:${film.id}"
    val tmdb = sourceId.removePrefix("tmdb:").toIntOrNull()
    val imdb = if (tmdb == null) null else try {
        withTimeoutOrNull(5000) { resolve(tmdb, if (show == null) "movie" else "tv") }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
    val parent = imdb ?: sourceId
    val season = show?.let { episodeSeason(film.id) }
    val number = show?.let { episodeNumber(film.id) }
    val video = when {
        show == null -> parent
        film.videoId.isNullOrBlank() || film.videoId == "$sourceId:$season:$number" -> "$parent:$season:$number"
        else -> film.videoId
    }
    val type = show?.type ?: "movie"
    return CollectionPlaybackTarget(type, video, parent, season, number)
}

internal suspend fun playCollectionItem(
    film: CinemaFilm,
    show: CinemaSeries?,
    play: ContentPlayAction,
    resolve: suspend (Int, String) -> String? = { id, type -> TmdbService.tmdbToImdb(id, type) },
) {
    val (type, video, parent, season, number) = resolveCollectionTarget(film, show, resolve)
    val art = film.backdropPath?.let { cinemaImageUrl(it, "w1280") }
    play(type, video, parent, type, show?.title ?: film.title, show?.logo,
        film.posterPath?.let { cinemaImageUrl(it, "w500") }, art, season, number,
        show?.let { film.title }, show?.let { art }, null, null)
}

internal fun episodeNumber(code: Int): Int = -(code % EPISODE_STRIDE)
internal fun episodeSeason(code: Int): Int = -(code / EPISODE_STRIDE)

internal fun episodeCode(season: Int?, episode: Int?): Int? {
    if (season == null || episode == null || season !in 1..20000 || episode !in 1..99999) return null
    return -(season * EPISODE_STRIDE + episode)
}

internal fun CinemaCache.member(key: String): Membership? {
    if ('|' !in key) return movies[key]
    val parent = key.substringBeforeLast('|')
    val code = key.substringAfterLast('|').toIntOrNull() ?: return null
    val id = seriesId(parent)
    val show = franchises[id] ?: return null
    val ref = show.series ?: return null
    return if (seriesKey(ref.type, ref.id) == parent) Membership(code, id, show.checkedAt) else null
}

internal fun MetaDetails.episodeCollection(key: String, language: String, now: Long): Franchise? {
    val show = CinemaSeries(key.substringBefore('|'), key.substringAfter('|'), name, logo)
    val episodes = videos.mapNotNull { video ->
        val code = episodeCode(video.season, video.episode) ?: return@mapNotNull null
        if (!video.available) return@mapNotNull null
        val date = video.released?.take(10)?.takeIf { it.matches(isoDay) } ?: return null
        CinemaFilm(code, "T${video.season} · E${video.episode}  ${video.title}", date,
            video.seasonPoster ?: poster, video.thumbnail ?: background, video.id,
            video.episodeIdentity(show.id, imdbId))
    }.distinctBy { it.id }.sortedByDescending { it.id }
    if (episodes.isEmpty()) return null
    return Franchise(name, episodes, language, now, background ?: poster, show)
}

private val isoDay = Regex("""\d{4}-\d{2}-\d{2}""")

internal fun cinemaImageUrl(path: String, size: String) =
    if (path.startsWith("/")) "https://image.tmdb.org/t/p/$size$path" else path
