package com.apex.app.features.cinema

import com.apex.app.core.time.EpisodeReleaseDatePlatform
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** The original roster is independent of subsequent changes to the TMDB collection. */
@Serializable
data class Platinum(
    val date: String,
    val filmIds: Set<Int>,
    val registrationDateOnly: Boolean = false,
)

private val awardJson = Json { ignoreUnknownKeys = true }

internal class PlatinumBook(private val profileId: Int, load: (Int) -> String?) {
    private val awards = load(profileId)?.let {
        awardJson.decodeFromString<MutableMap<Int, Platinum>>(it)
    } ?: mutableMapOf()
    private val additions = mutableSetOf<Int>()

    fun applyTo(
        collections: List<FranchiseProgress>,
        history: Map<String, Long>,
        cache: CinemaCache,
        today: String,
    ): List<FranchiseProgress> {
        // Only resolve aliases and dates when a new award is due.
        val times by lazy {
            val result = mutableMapOf<Pair<Int?, Int>, Long>()
            for ((id, time) in history) {
                val membership = cache.member(id)
                val movie = membership?.franchiseId?.takeIf { it < 0 } to (membership?.movieId ?: id.toIntOrNull() ?: continue)
                if (time > 0) result[movie] = minOf(result[movie] ?: time, time)
            }
            result
        }
        return collections.map { item ->
            if (item.qualifiesForPlatinum && item.id !in awards) {
                val dates = item.watched.mapNotNull { film ->
                    (listOf(film.id) + item.episodeAliases.filterValues { it == film.id }.keys)
                        .mapNotNull { times[item.id.takeIf { it < 0 } to it] }.minOrNull()
                        ?.let(EpisodeReleaseDatePlatform::localIsoDateAtEpochMs)
                        ?.takeIf { it <= today && it >= film.releaseDate.orEmpty() }
                }
                val reliable = dates.size == item.total
                awards[item.id] = Platinum(
                    date = if (reliable) dates.max() else today,
                    filmIds = item.watched.mapTo(linkedSetOf()) { it.id },
                    registrationDateOnly = !reliable,
                )
                additions += item.id
            }
            // A missing original film makes progress incomplete. Do not erase the record
            // during partial sync or a tracking source change.
            val award = awards[item.id]?.takeIf { original ->
                val required = original.filmIds.mapTo(mutableSetOf()) { item.episodeAliases[it] ?: it }
                item.remaining.none { it.id in required }
            }
            item.copy(platinum = award)
        }
    }

    fun saveIfChanged(save: (Int, String) -> Unit): Set<Int> {
        if (additions.isEmpty()) return emptySet()
        save(profileId, awardJson.encodeToString(awards))
        return additions.toSet().also { additions.clear() }
    }
}
