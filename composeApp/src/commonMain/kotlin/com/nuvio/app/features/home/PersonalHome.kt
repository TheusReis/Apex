package com.nuvio.app.features.home

import androidx.compose.runtime.*
import com.nuvio.app.core.storage.ProfileScopedKey
import com.nuvio.app.features.catalog.CatalogTarget
import com.nuvio.app.features.trakt.ApexFeed
import com.nuvio.app.features.trakt.ApexTrakt
import com.nuvio.app.features.watched.WatchedUiState
import com.nuvio.app.features.watched.watchedItemKey
import com.nuvio.app.features.watched.watchedItemKeys
import com.nuvio.app.features.watchprogress.WatchProgressEntry
import com.nuvio.app.features.watchprogress.ContinueWatchingItem
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal const val BECAUSE_ROW = "apex-because"

internal fun newEpisodeIndices(items: List<ContinueWatchingItem>): List<Int> =
    items.indices.filter { index ->
        val item = items[index]
        item.isNextUp && item.isReleaseAlert && !item.isWatched && !item.shufflePlayback
    }.distinctBy { items[it].parentMetaId }

@Serializable
internal data class PersonalHome(
    val order: List<String> = emptyList(),
    val hidden: Set<String> = emptySet(),
    val hideWatched: Boolean = true,
    val episodeAlerts: Boolean = true,
    val useHistory: Boolean = true,
    val hiddenRecommendations: Set<String> = emptySet(),
    val hiddenProgress: Set<String> = emptySet(),
    val visuals: com.nuvio.app.ApexVisuals = com.nuvio.app.ApexVisuals(),
) {
    fun toggleTitle(key: String, progress: Boolean): PersonalHome {
        val current = if (progress) hiddenProgress else hiddenRecommendations
        val updated = if (key in current) current - key else current + key
        return if (progress) copy(hiddenProgress = updated) else copy(hiddenRecommendations = updated)
    }

    fun arrange(items: List<HomeCatalogSettingsItem>): List<HomeCatalogSettingsItem> {
        if (order.isEmpty()) return items
        val priority = order.withIndex().associate { it.value to it.index }
        return items.sortedBy { priority[it.key] ?: Int.MAX_VALUE }
    }

    fun move(keys: List<String>, key: String, delta: Int): PersonalHome {
        val from = keys.indexOf(key)
        if (from < 0 || from + delta !in keys.indices) return this
        val next = keys.toMutableList()
        next.add(from + delta, next.removeAt(from))
        return copy(order = next + order.filterNot { it in keys })
    }

    fun toggle(keys: List<String>, key: String): PersonalHome {
        if (key in hidden) return copy(hidden = hidden - key)
        if (keys.none { it != key && it != BECAUSE_ROW && it !in hidden }) return this
        return copy(hidden = hidden + key)
    }
}

// Store presentation preferences separately from add-on catalogs synced to other devices.
internal class PersonalHomeStore(
    private val read: (String) -> String?,
    private val write: (String, String) -> Unit,
) {
    private val states = mutableMapOf<Int, MutableState<PersonalHome>>()
    private fun key(profile: Int) = ProfileScopedKey.of("apex_home_layout", profile)
    fun state(profile: Int): State<PersonalHome> = states.getOrPut(profile) {
        val raw = read(key(profile))
        mutableStateOf(raw?.let { runCatching { Json.decodeFromString<PersonalHome>(it) }.getOrNull() } ?: PersonalHome())
    }
    fun save(profile: Int, value: PersonalHome) {
        write(key(profile), Json.encodeToString(value))
        states.getOrPut(profile) { mutableStateOf(value) }.value = value
    }
}

internal var personalHomeStore = PersonalHomeStore({ null }, { _, _ -> })

internal data class HistoryTitle(val type: String, val id: String, val title: String, val time: Long) {
    val series get() = type == "series"
    fun feed() = ApexFeed((if (series) "shows" else "movies") + "/$id/related", series)
}

private val imdb = Regex("tt[0-9]{1,12}")

internal fun recentHistory(
    watched: WatchedUiState, progress: List<WatchProgressEntry>, hidden: Set<String>,
    dropped: (String) -> Boolean,
): HistoryTitle? {
    fun title(type: String, id: String, name: String, time: Long): HistoryTitle? {
        if (time <= 0 || name.isBlank() || id in hidden || !imdb.matches(id)) return null
        val kind = when (type.lowercase()) {
            "movie", "film" -> "movie"
            "series", "tv", "tvshow", "anime", "show" -> "series"
            else -> return null
        }
        return HistoryTitle(kind, id, name.trim(), time)
    }
    val completed = progress.asSequence().filter { it.isEffectivelyCompleted }.mapNotNull {
        title(it.parentMetaType, it.parentMetaId, it.title, it.lastUpdatedEpochMs)
    }
    val marks = watched.items.asSequence().mapNotNull { title(it.type, it.id, it.name, it.markedAtEpochMs) }
    val ignored = mutableSetOf<String>()
    var latest: HistoryTitle? = null
    for (item in completed + marks) {
        if (item.time <= (latest?.time ?: 0) || item.id in ignored) continue
        if (item.series && dropped(item.id)) ignored += item.id else latest = item
    }
    return latest
}

@Composable
internal fun rememberRelated(profile: Int, seed: HistoryTitle?, online: Boolean): List<MetaPreview> {
    if (seed == null) return emptyList()
    var result by remember(profile, seed.type, seed.id) { mutableStateOf<List<MetaPreview>>(emptyList()) }
    LaunchedEffect(profile, seed.type, seed.id, online) {
        if (online) try {
            result = ApexTrakt.page(seed.feed(), 1).items
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // A missing related feed must never prevent opening the other shelves.
        }
    }
    return result
}

internal fun completedMovieKeys(entries: List<WatchProgressEntry>): Set<String> =
    entries.asSequence().filter { it.isEffectivelyCompleted && it.parentMetaType.lowercase() in setOf("movie", "film") }
        .map { watchedItemKey(it.parentMetaType.lowercase(), it.parentMetaId) }.toSet()

internal fun HomeCatalogSection.isRecommendation(): Boolean {
    if (ApexHome.feeds[key]?.personal == true || key == BECAUSE_ROW) return true
    if (!addonName.contains("xperience", ignoreCase = true)) return false
    val label = (title + " " + (target as? CatalogTarget.Addon)?.catalogId.orEmpty()).lowercase()
    return listOf("recomend", "recommend", "para você", "for you").any { it in label }
}

internal fun PersonalHome.eligibleRecommendation(
    item: MetaPreview, watched: Set<String>, complete: Set<String>, movies: Set<String>,
) = item.stableKey() !in hiddenRecommendations &&
    (!hideWatched || watchedItemKeys(item.type, item.id).none { it in watched || it in complete || it in movies })

internal fun PersonalHome.recommend(
    rows: List<HomeCatalogSection>, seed: HistoryTitle?, related: List<MetaPreview>,
    watched: Set<String>, complete: Set<String>, movies: Set<String>,
): List<HomeCatalogSection> {
    fun eligible(item: MetaPreview) = eligibleRecommendation(item, watched, complete, movies)
    val matches = if (seed == null || !useHistory || BECAUSE_ROW in hidden) emptyList() else
        related.filter { it.type == seed.type && it.id != seed.id && eligible(it) }.distinctBy { it.id }
    val matchIds = matches.mapTo(mutableSetOf()) { it.stableKey() }
    // Favor genres shared by several related titles. Preserve provider order for ties.
    val affinity = if (!useHistory || seed == null) emptyMap() else
        related.asSequence().filter { it.id != seed.id }.flatMap { it.genres.distinct() }
            .groupingBy { it }.eachCount().filterValues { it >= 2 }
    val relatedIds = if (!useHistory || seed == null) emptySet() else related.mapTo(mutableSetOf()) { it.stableKey() }
    val result = rows.mapNotNull { row ->
        if (row.key in hidden) return@mapNotNull null
        if (!row.isRecommendation()) return@mapNotNull row
        val items = row.items.filter { eligible(it) && it.stableKey() !in matchIds }
            .sortedByDescending { item ->
                if (item.stableKey() in relatedIds) Int.MAX_VALUE
                else item.genres.maxOfOrNull { affinity[it] ?: 0 } ?: 0
            }
        if (items.isEmpty()) null else row.copy(items = items, availableItemCount = items.size)
    }.toMutableList()
    if (seed != null && matches.isNotEmpty()) {
        val position = result.indexOfFirst { !it.isRecommendation() }.let { if (it < 0) result.size else it }
        result.add(position, HomeCatalogSection(BECAUSE_ROW, "Porque você assistiu a ${seed.title}",
            "", "Trakt", CatalogTarget.CollectionSource(ApexHome.id, BECAUSE_ROW, BECAUSE_ROW, seed.type),
            matches))
    }
    return result
}
