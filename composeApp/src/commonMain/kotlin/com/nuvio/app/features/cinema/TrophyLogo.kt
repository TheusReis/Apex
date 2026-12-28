package com.nuvio.app.features.cinema

import com.nuvio.app.features.tmdb.TmdbImage
import com.nuvio.app.features.tmdb.selectBestLocalizedImagePath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.Serializable

@Serializable
internal data class TrophyLogo(val language: String, val checkedAt: Long, val path: String?)

private val collectionWords = Regex("""\b(collection|coleção|trilogia|trilogy|saga)\b""")
private val punctuation = Regex("""[^\p{L}\p{N}]+""")
private fun String.brand() = lowercase().replace(collectionWords, "").replace(punctuation, " ").trim()

// TMDB identifies the movie, not the lettering inside a logo. Avoid numbered sequels.
internal fun FranchiseProgress.brandFilm(): CinemaFilm? {
    val films = (watched + remaining).sortedBy { it.releaseDate }
    val brand = name.brand()
    return films.firstOrNull { brand.isNotEmpty() && it.title.brand() == brand } ?: films.firstOrNull()
}

internal fun List<TmdbImage>.trophyPath(language: String) = filter {
    it.filePath?.endsWith(".png", ignoreCase = true) == true
}.selectBestLocalizedImagePath(language)

internal suspend fun CinemaCache.refreshLogos(
    items: List<FranchiseProgress>, language: String, now: Long,
    fetch: suspend (Int, String) -> String?, checkpoint: () -> Unit,
) {
    var changes = 0
    var failures = 0
    for (item in items) {
        if (item.total < 2 || item.series != null || item.id in trophyCatalog || item.id in worldArt) continue
        val cached = logos[item.id]
        val lifetime = if (cached?.path == null) 7 else 30
        if (cached?.language == language && now - cached.checkedAt in 0L until lifetime * 86_400_000L) continue
        val film = item.brandFilm() ?: continue
        currentCoroutineContext().ensureActive()
        val path = try {
            fetch(film.id, language)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            if (++failures >= 3) break
            continue
        }
        failures = 0
        logos[item.id] = TrophyLogo(language, now, path)
        if (++changes % 5 == 0) checkpoint()
    }
    if (changes % 5 != 0) checkpoint()
}
