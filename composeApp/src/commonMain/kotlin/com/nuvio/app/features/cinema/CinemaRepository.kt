package com.nuvio.app.features.cinema

import co.touchlab.kermit.Logger
import com.nuvio.app.features.addons.httpGetText
import com.nuvio.app.features.tmdb.TmdbImagesResponse
import com.nuvio.app.features.tmdb.tmdbImageLanguages
import com.nuvio.app.features.tmdb.TmdbService
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import com.nuvio.app.features.tmdb.buildTmdbUrl
import com.nuvio.app.features.tmdb.normalizeTmdbLanguage
import com.nuvio.app.features.watched.WatchedClock
import com.nuvio.app.features.watched.WatchedItem
import com.nuvio.app.features.watched.WatchedStorage
import com.nuvio.app.features.watched.WatchedUiState
import com.nuvio.app.features.watchprogress.CurrentDateProvider
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class CinemaState(
    val profileId: Int? = null,
    val collections: List<FranchiseProgress> = emptyList(),
    val discovering: Boolean = false,
    val pendingRetry: Boolean = false,
    val films: FilmCompletions = FilmCompletions(),
)

private val json = Json { ignoreUnknownKeys = true }

object CinemaRepository {
    private val lock = SynchronizedObject()
    private var observer: Job? = null
    private val state = MutableStateFlow(CinemaState())
    val uiState = state.asStateFlow()
    private val log = Logger.withTag("Cinema")
    private val celebrations = PlatinumCelebrations()
    internal val notices = celebrations.notices

    internal fun recordLocalMarks(profile: Int, items: List<WatchedItem>) {
        val marks = cinemaHistory(items)
        if (marks.isNotEmpty()) synchronized(lock) { celebrations.record(profile, marks) }
    }

    internal fun dismiss(notice: PlatinumNotice) = synchronized(lock) {
        celebrations.dismiss(notice)
    }

    internal fun replay(collectionId: Int) = synchronized(lock) {
        val current = state.value
        val profile = current.profileId
        val item = current.collections.find { it.id == collectionId && it.medalRank != null }
        if (profile != null && item != null) celebrations.replay(PlatinumNotice(profile, item.id, item.name))
    }

    internal fun clear() = synchronized(lock) {
        observer?.cancel()
        observer = null
        celebrations.reset()
        state.value = CinemaState()
    }

    internal fun observe(scope: CoroutineScope, history: StateFlow<WatchedUiState>) = synchronized(lock) {
        if (observer?.isActive != true) {
            observer = scope.launch {
                TmdbSettingsRepository.ensureLoaded()
                combine(history, TmdbSettingsRepository.uiState) { watched, settings ->
                    val profile = watched.profileId?.takeIf { watched.isLoaded }
                    Triple(profile, if (profile == null) emptyList() else watched.items, settings)
                }.distinctUntilChanged().collectLatest { (profile, items, settings) ->
                    val historyTimes = if (settings.enabled && settings.useCollections) cinemaHistory(items) else emptyMap()
                    val films = movieHistory(items)
                    val ids = historyTimes.keys
                    val context = currentCoroutineContext()
                    fun publish(snapshot: CinemaState) = synchronized(lock) {
                        context.ensureActive()
                        celebrations.reset()
                        state.value = snapshot
                    }
                    if (profile == null || (ids.isEmpty() && films.isEmpty())) {
                        publish(CinemaState(profile))
                        return@collectLatest
                    }
                    val cache = runCatching {
                        WatchedStorage.loadCinema(profile)?.let { json.decodeFromString<CinemaCache>(it) }
                    }.getOrNull() ?: CinemaCache()
                    if (ids.isEmpty()) {
                        publish(CinemaState(profile, films = cache.completions(films, CurrentDateProvider.todayIsoDate())))
                        return@collectLatest
                    }
                    // Keep the award history outside the replaceable metadata cache.
                    var book: PlatinumBook? = null
                    fun snapshot(busy: Boolean, retry: Boolean = false) {
                        val today = CurrentDateProvider.todayIsoDate()
                        val progress = cache.progress(ids, today)
                        val completions = cache.completions(films, today)
                        var collections = progress
                        var storageFailed = false
                        synchronized(lock) {
                            context.ensureActive()
                            try {
                                val awards = book ?: PlatinumBook(profile, WatchedStorage::loadPlatinums).also { book = it }
                                collections = awards.applyTo(progress, historyTimes, cache, today)
                                val newIds = awards.saveIfChanged(WatchedStorage::savePlatinums)
                                celebrations.update(profile, historyTimes, cache, collections, newIds)
                            } catch (error: Exception) {
                                // Never replace unreadable history with a new, empty book.
                                storageFailed = true
                                log.w { "Platinum storage unavailable: ${error::class.simpleName}" }
                            }
                            state.value = CinemaState(profile, collections, busy, retry || storageFailed, completions)
                        }
                    }
                    val language = normalizeTmdbLanguage(settings.language)
                    snapshot(true)
                    delay(750) // Coalesce startup sync and rapid changes to the library.
                    fun persist() {
                        val payload = json.encodeToString(cache)
                        synchronized(lock) {
                            context.ensureActive()
                            try {
                                WatchedStorage.saveCinema(profile, payload)
                            } catch (error: Exception) {
                                log.w { "Cinema cache write failed: ${error::class.simpleName}" }
                            }
                        }
                    }
                    while (true) {
                        val pending = cache.discover(ids, language, WatchedClock.nowEpochMs(), TmdbCinemaSource) {
                            persist()
                            snapshot(true)
                        }
                        snapshot(false, pending)
                        cache.refreshLogos(state.value.collections, language, WatchedClock.nowEpochMs(), TmdbCinemaSource::logo) {
                            persist()
                            synchronized(lock) {
                                context.ensureActive()
                                val current = state.value
                                if (current.profileId == profile) {
                                    state.value = current.copy(collections = current.collections.map {
                                        it.copy(logoPath = it.series?.logo ?: cache.logos[it.id]?.path)
                                    })
                                }
                            }
                        }
                        delay(if (state.value.pendingRetry) 15 * 60_000L else 6 * 3_600_000L)
                    }
                }
            }
        }
    }
}

internal object TmdbCinemaSource : CinemaSource {
    @Serializable
    private data class Movie(val id: Int, @SerialName("belongs_to_collection") val collection: Reference?)
    @Serializable
    private data class Reference(val id: Int)
    @Serializable
    private data class Details(
        val name: String, val parts: List<Part>,
        @SerialName("backdrop_path") val backdrop: String? = null,
        @SerialName("poster_path") val poster: String? = null,
    )

    suspend fun logo(movieId: Int, language: String): String? {
        delay(300)
        val key = TmdbSettingsRepository.effectiveApiKey()
        require(key.isNotBlank())
        val url = buildTmdbUrl("movie/$movieId/images", key,
            mapOf("include_image_language" to tmdbImageLanguages(language)))
        return json.decodeFromString<TmdbImagesResponse>(httpGetText(url)).logos.trophyPath(language)
    }
    @Serializable
    private data class Part(
        val id: Int,
        val title: String,
        @SerialName("release_date") val release: String? = null,
        @SerialName("poster_path") val poster: String? = null,
        @SerialName("backdrop_path") val backdrop: String? = null,
    )

    private suspend inline fun <reified T> request(endpoint: String, language: String): T {
        val key = TmdbSettingsRepository.effectiveApiKey()
        require(key.isNotBlank())
        val url = buildTmdbUrl(endpoint, key, mapOf("language" to language))
        return json.decodeFromString<T>(httpGetText(url))
    }

    override suspend fun series(key: String, language: String, now: Long): Franchise? {
        delay(250)
        val type = key.substringBefore('|')
        val id = key.substringAfter('|')
        val repo = com.nuvio.app.features.details.MetaDetailsRepository
        val meta = repo.fetch(type, id, cacheResult = false)
        if (!meta?.videos.isNullOrEmpty()) return meta?.episodeCollection(key, language, now)
        val tmdb = id.removePrefix("tmdb:").toIntOrNull()
        val alias = if (tmdb != null) TmdbService.tmdbToImdb(tmdb, "tv") ?: return null else id
        if (alias == id && type == "series") return null
        return repo.fetch("series", alias, cacheResult = false)?.episodeCollection(key, language, now)
    }

    override suspend fun membership(id: String, now: Long): Membership? {
        delay(250)
        val tmdb = TmdbService.ensureTmdbId(id, "movie") ?: return null
        currentCoroutineContext().ensureActive()
        val movie = request<Movie>("movie/$tmdb", "en-US")
        return Membership(movie.id, movie.collection?.id, now)
    }

    override suspend fun franchise(id: Int, language: String, now: Long): Franchise? {
        delay(250)
        val details = request<Details>("collection/$id", language)
        if (details.parts.isEmpty()) return null
        val films = details.parts.map { CinemaFilm(it.id, it.title, it.release, it.poster, it.backdrop) }
        return Franchise(details.name, films, language, now, details.backdrop ?: details.poster)
    }
}
