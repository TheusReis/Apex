package com.apex.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apex.app.features.cinema.CinemaFilm
import com.apex.app.features.cinema.CinemaRepository
import com.apex.app.features.cinema.CinemaSeries
import com.apex.app.features.cinema.CinemaState
import com.apex.app.features.cinema.FilmCompletions
import com.apex.app.features.cinema.FranchiseProgress
import com.apex.app.features.cinema.PlatinumNotice
import com.apex.app.features.cinema.withEpisodeCredit
import com.apex.app.features.cinema.episodeCode
import com.apex.app.features.cinema.episodeNumber
import com.apex.app.features.cinema.episodeSeason
import com.apex.app.features.cinema.medalProgress
import com.apex.app.features.cinema.medalRank
import com.apex.app.features.cinema.seriesId
import com.apex.app.features.cinema.seriesKey
import com.apex.app.features.profiles.ProfileRepository
import com.apex.app.features.trakt.TraktAuthRepository
import com.apex.app.features.trakt.TraktConnectionMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlin.coroutines.coroutineContext

internal data class VerifiedCinema(
    val profileId: Int,
    val username: String,
    val verified: Set<String>,
    val aliases: Map<String, String>,
    val cinema: CinemaState,
    val medals: JsonArray = JsonArray(emptyList()),
    val gaps: Map<String, PlaybackGaps> = emptyMap(),
) {
    val watchCounts: SocialProfileCounts = countVerifiedWatches(verified)

    fun hasSeal(id: String, imdbId: String?, episode: Boolean, season: Int?, number: Int?): Boolean {
        val kind = if (episode) "tv" else "movie"
        return listOfNotNull(id, imdbId).any { reference ->
            val key = reference.removePrefix("imdb:").removePrefix("tmdb:").removePrefix("movie:")
                .substringBefore(':')
            val media = aliases[key] ?: "$kind:$key"
            media.startsWith("$kind:") &&
                if (episode) season != null && number != null && "$media:$season:$number" in verified else media in verified
        }
    }
}

private val verifiedMovieKey = Regex("movie:[0-9]+")
private val verifiedEpisodeKey = Regex("tv:[0-9]+:[0-9]+:[0-9]+")

internal fun countVerifiedWatches(keys: Set<String>): SocialProfileCounts =
    SocialProfileCounts(films = keys.count(verifiedMovieKey::matches), episodes = keys.count(verifiedEpisodeKey::matches))

private fun JsonObject.verifiedKeys(): Set<String>? =
    (this["verified"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }?.toSet()

internal fun JsonObject?.socialVerifiedCounts(): SocialProfileCounts {
    if (this == null || str("active") != "true") return SocialProfileCounts()
    val counts = this["verifiedCounts"] as? JsonObject
    if (counts != null) {
        return SocialProfileCounts(
            films = counts.str("films").toIntOrNull()?.takeIf { it >= 0 },
            episodes = counts.str("episodes").toIntOrNull()?.takeIf { it >= 0 },
        )
    }
    return verifiedKeys()?.let(::countVerifiedWatches) ?: SocialProfileCounts()
}

internal fun verifiedCinema(data: JsonObject, profileId: Int, username: String): VerifiedCinema {
    val verified = data.verifiedKeys().orEmpty()
    val aliases = data.obj("aliases").mapNotNull { (key, value) ->
        (value as? JsonPrimitive)?.contentOrNull?.let { key to it }
    }.toMap()
    val gaps = data.playbackGaps()
    val gapAliases = gaps.keys.mapNotNull { key ->
        val media = key.split(':').take(2).joinToString(":")
        SocialSync.imdbFor(media)?.let { it to media }
    }.toMap()
    val dates = data.obj("dates")
    val films = FilmCompletions(
        dates = verified.filter(verifiedMovieKey::matches).associate { it.substringAfter(':') to dates.str(it).take(10).ifBlank { null } },
        aliases = aliases.filterValues { it.startsWith("movie:") }.mapValues { it.value.substringAfter(':') },
    )
    val verifiedEpisodes = verified.filter { it.startsWith("tv:") }.groupBy { it.substringBeforeLast(':').substringBeforeLast(':') }
    val collections = (data["collections"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>().mapNotNull { group ->
        val key = group.str("id")
        val name = group.str("name")
        val episodic = key.startsWith("series:")
        val genres = (group["genres"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
        val kind = when {
            "Animation" in genres -> "cartoon"
            else -> "series"
        }
        val series = if (episodic) CinemaSeries(kind, group.str("imdb").ifBlank { key.removePrefix("series:") }, name) else null
        val id = if (series == null) key.toIntOrNull() else seriesKey(series.type, series.id)?.let(::seriesId)
        if (id == null || name.isBlank()) return@mapNotNull null
        val parts = (group["parts"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>().mapNotNull parts@{ part ->
            val season = part.str("season").toIntOrNull()
            val episode = part.str("episode").toIntOrNull()
            val partId = if (episodic) episodeCode(season, episode) else part.str("id").toIntOrNull()
            if (partId == null) return@parts null
            val title = if (episodic) "T$season · E$episode  ${part.str("title")}" else part.str("title")
            part.str("key") to CinemaFilm(partId, title, part.str("date"),
                part.str("poster").ifBlank { null }, part.str("backdrop").ifBlank { null },
                series?.let { "${it.id}:$season:$episode" },
                series?.let { part.str("id").toLongOrNull()?.takeIf { it > 0 }?.toString() })
        }.sortedBy { (_, part) -> part.releaseDate }
        val prefix = key.removePrefix("series:tmdb:")
        val seen = if (episodic) verifiedEpisodes["tv:$prefix"].orEmpty().mapNotNullTo(mutableSetOf<Int>()) { media ->
            episodeCode(media.substringBeforeLast(':').substringAfterLast(':').toIntOrNull(),
                media.substringAfterLast(':').toIntOrNull())
        } else mutableSetOf()
        parts.filter { it.first in verified }.mapTo(seen) { it.second.id }
        val award = FranchiseProgress(id, name, emptyList(), emptyList(),
            artworkPath = group.str("artwork").ifBlank { null }, series = series,
            verifiedLevel = group.str("level").toIntOrNull() ?: 0).withEpisodeCredit(parts.map { it.second }, seen)
        val rank = award.medalRank ?: return@mapNotNull award
        val progress = award.medalProgress()
        val threshold = if (episodic && progress.available == 1) 1 else progress.threshold(rank)
        val creditedParts = parts.filter { it.second.id !in award.episodeAliases }.map { (media, film) ->
            val candidates = award.episodeAliases.filterValues { it == film.id }.keys.map { source ->
                "tv:$prefix:${episodeSeason(source)}:${episodeNumber(source)}"
            }
            val first = (candidates + media).filter { it in verified }
                .minByOrNull { dates.str(it).ifBlank { "9999" } }
            (first ?: media) to film
        }
        val completions = creditedParts.groupBy { (_, film) -> if (episodic) episodeSeason(film.id) else film.id }
            .values.filter { unit -> unit.all { it.first in verified } }
            .mapNotNull { unit ->
                val days = unit.map { dates.str(it.first).take(10) }
                if (days.all { it.length == 10 }) days.maxOrNull() else null
            }.sorted()
        if (completions.size == progress.completed) award.copy(earnedOn = completions.getOrNull(threshold - 1))
        else award
    }
    return VerifiedCinema(profileId, username, verified, gapAliases + aliases, CinemaState(profileId, collections, films = films),
        data["medals"] as? JsonArray ?: JsonArray(emptyList()), gaps)
}

internal object VerifiedCinemaRepository {
    private val mutex = Mutex()
    val snapshots = MutableStateFlow<VerifiedCinema?>(null)
    val notices = MutableStateFlow<List<PlatinumNotice>>(emptyList())

    suspend fun refresh(profileId: Int, username: String, celebrate: Boolean = false) = mutex.withLock {
        if (!isCurrent(profileId, username)) return@withLock
        val data = try {
            SocialSync.call("read", profileId, username) { put("includeCollectionItems", JsonPrimitive(true)); put("includeGaps", JsonPrimitive(true)) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return@withLock
        }
        coroutineContext.ensureActive()
        if (!isCurrent(profileId, username)) return@withLock
        if (data.str("active") == "false") {
            snapshots.value = null
            notices.value = emptyList()
            return@withLock
        }
        if (data.str("active") != "true" || data["verified"] !is JsonArray) return@withLock
        val previous = snapshots.value?.takeIf { it.profileId == profileId && it.username == username }
        val fresh = verifiedCinema(data, profileId, username)
        snapshots.value = fresh
        if (previous == null) notices.value = emptyList()
        if (celebrate && previous != null) {
            val priorRanks = previous.cinema.collections.associate { it.id to (it.verifiedLevel ?: 0) }
            fresh.cinema.collections.filter { (it.verifiedLevel ?: 0) > (priorRanks[it.id] ?: 0) }
                .forEach { replay(profileId, it.id) }
        }
    }

    fun resolveGap(source: VerifiedCinema, imdb: String, media: String) {
        if (!isCurrent(source.profileId, source.username)) return
        SocialSync.rememberImdb(media, imdb)
        snapshots.update { state ->
            if (state == null || state.profileId != source.profileId || state.username != source.username) state
            else state.copy(aliases = state.aliases + (imdb to media))
        }
    }

    fun acknowledged(profile: Int, name: String, key: String, imdb: String, duration: Int, segments: List<IntRange>) {
        if (key.isBlank() || duration <= 0) return
        snapshots.update { state ->
            if (state == null || state.profileId != profile || state.username != name || key in state.verified) return@update state
            val current = state.gaps[key]?.takeIf { it.duration == duration }
                ?: PlaybackGaps(duration, listOf(PlaybackGap(0, duration)))
            val media = key.split(':').take(2).joinToString(":")
            state.copy(gaps = state.gaps + (key to current.record(segments)),
                aliases = if (imdb.startsWith("tt")) state.aliases + (imdb to media) else state.aliases)
        }
    }

    fun replay(profileId: Int, collection: Int) {
        val snapshot = snapshots.value?.takeIf { it.profileId == profileId && isCurrent(profileId, it.username) } ?: return
        val item = snapshot.cinema.collections.find { it.id == collection && (it.verifiedLevel ?: 0) > 0 } ?: return
        val notice = PlatinumNotice(profileId, item.id, item.name)
        notices.update { (it + notice).distinct() }
    }

    fun dismiss(notice: PlatinumNotice) { notices.update { it - notice } }

    private fun isCurrent(profileId: Int, username: String): Boolean =
        SocialSync.configured && ProfileRepository.activeProfileId == profileId &&
            TraktAuthRepository.storedAuthenticatedUsername(profileId).equals(username, ignoreCase = true)
}

@Composable
internal fun verifiedCinemaForActiveProfile(): VerifiedCinema? {
    if (LocalDesktopTvMode.current?.enabled != true) return null
    val profile by ProfileRepository.state.collectAsStateWithLifecycle()
    val auth by TraktAuthRepository.uiState.collectAsStateWithLifecycle()
    val server by VerifiedCinemaRepository.snapshots.collectAsStateWithLifecycle()
    return server?.takeIf { it.profileId == profile.activeProfile?.profileIndex &&
        auth.mode == TraktConnectionMode.CONNECTED && auth.username == it.username }
}

@Composable
internal fun cinemaAchievementState(): CinemaState =
    if (LocalDesktopTvMode.current?.enabled == true) verifiedCinemaForActiveProfile()?.cinema ?: CinemaState()
    else CinemaRepository.uiState.collectAsStateWithLifecycle().value
