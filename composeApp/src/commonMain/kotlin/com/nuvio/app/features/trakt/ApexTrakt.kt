package com.nuvio.app.features.trakt

import com.nuvio.app.features.addons.RawHttpResponse
import com.nuvio.app.features.addons.httpRequestRaw
import com.nuvio.app.features.catalog.CatalogPage
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.MetaVideo
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.tmdb.TmdbHomeTranslation
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.*

internal data class ApexFeed(val path: String, val series: Boolean, val personal: Boolean = false) {
    val type get() = if (series) "series" else "movie"
    val paged get() = !personal && path != "movies/boxoffice"
    val fallback get() = if (series) "shows/trending" else "movies/trending"
}

private fun JsonObject.value(key: String) = (get(key) as? JsonPrimitive)?.contentOrNull
private fun JsonObject.image(key: String) =
    (((get("images") as? JsonObject)?.get(key) as? JsonArray)?.firstOrNull() as? JsonPrimitive)
        ?.contentOrNull?.toTraktImageUrl()?.takeIf { it.startsWith("https://") }

internal fun traktCards(raw: JsonArray, series: Boolean): List<MetaPreview> = raw.mapNotNull { entry ->
    val obj = entry as? JsonObject ?: return@mapNotNull null
    val title = obj[if (series) "show" else "movie"] as? JsonObject ?: obj
    val ids = title["ids"] as? JsonObject ?: return@mapNotNull null
    val id = ids.value("imdb")?.takeIf { it.startsWith("tt") }
        ?: ids.value("tmdb")?.toIntOrNull()?.let { "tmdb:$it" } ?: return@mapNotNull null
    val name = title.value("title")?.takeIf(String::isNotBlank) ?: return@mapNotNull null
    val backdrop = title.image("fanart") ?: title.image("thumb") ?: title.image("banner")
    val poster = title.image("poster") ?: backdrop ?: return@mapNotNull null
    MetaPreview(
        id = id, type = if (series) "series" else "movie", name = name, poster = poster,
        banner = backdrop ?: poster, logo = title.image("logo") ?: title.image("clearart"),
        description = title.value("overview"), releaseInfo = title.value("year"),
        catalogRating = title.value("rating")?.toDoubleOrNull(),
        voteCount = title.value("votes")?.toIntOrNull(),
        rawReleaseDate = title.value(if (series) "first_aired" else "released")?.take(10),
        genres = (title["genres"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull },
        runtime = title.value("runtime")?.let { "$it min" }, ageRating = title.value("certification"),
        status = title.value("status"),
    )
}.distinctBy { it.id }

internal class ApexTraktClient(
    private val request: suspend (String, Map<String,String>) -> RawHttpResponse,
    private val now: () -> Long = TraktPlatformClock::nowEpochMs,
) {
    private data class Key(val path: String, val page: Int, val account: String?)
    private data class Entry(val time: Long, val page: CatalogPage)
    private val cache = linkedMapOf<Key, Entry>()
    private val lock = Mutex()
    private val publicHeaders get() = mapOf("trakt-api-key" to TraktConfig.CLIENT_ID, "trakt-api-version" to "2")

    suspend fun page(feed: ApexFeed, page: Int, account: String?, auth: Map<String,String>?): CatalogPage {
        val personalized = feed.personal && account != null && auth != null
        val path = if (feed.personal && !personalized) feed.fallback else feed.path
        val key = Key(path, page, if (personalized) account else null)
        val old = lock.withLock { cache[key] }
        if (old != null && now() - old.time in 0 until 900_000L) return old.page
        val connector = if ('?' in path) "&" else "?"
        val query = if (path == "movies/boxoffice") "" else "&limit=30" + if (feed.paged) "&page=$page" else ""
        val result = try {
            withTimeoutOrNull(10_000) {
                val response = request("$path${connector}extended=full,images$query", if (personalized) requireNotNull(auth) else publicHeaders)
                check(response.status == 200)
                val raw = Json.parseToJsonElement(response.body).jsonArray
                val pages = response.headers.entries.firstOrNull { it.key.equals("x-pagination-page-count", true) }
                    ?.value?.toIntOrNull() ?: page
                CatalogPage(traktCards(raw, feed.series), raw.size, (page+1).takeIf { feed.paged && page < pages && raw.isNotEmpty() })
            }
        } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
        if (result == null || result.items.isEmpty()) {
            if (result == null && old != null && now() - old.time < 3600_000L) return old.page
            if (personalized) return this.page(feed, 1, null, null)
            return result ?: error("Não foi possível consultar o Trakt.")
        }
        lock.withLock {
            cache[key] = Entry(now(), result)
            while (cache.size > 64) cache.remove(cache.keys.first())
        }
        return result
    }

    private val translations = linkedMapOf<String, TmdbHomeTranslation>()

    // A single translation for the focused title. Never look up translations for an entire shelf.
    suspend fun portuguese(type: String, id: String): TmdbHomeTranslation? {
        if (!id.matches(Regex("tt[0-9]+"))) return null
        val key = "$type:$id"
        lock.withLock {
            translations[key]?.let { return it }
            if (cache.values.none { e -> e.page.items.any { it.id == id && it.type == type } }) return null
        }
        val kind = if (type == "series") "shows" else "movies"
        val text = try {
            val response = request("$kind/$id/translations/pt", publicHeaders)
            if (response.status != 200) return null
            val options = Json.parseToJsonElement(response.body).jsonArray.filterIsInstance<JsonObject>()
            val match = options.find { it.value("country") == "br" } ?: options.firstOrNull()
            TmdbHomeTranslation(match?.value("title")?.takeIf(String::isNotBlank),
                match?.value("overview")?.takeIf(String::isNotBlank))
        } catch (e: CancellationException) { throw e } catch (_: Exception) { return null }
        lock.withLock {
            translations[key] = text
            while (translations.size > 100) translations.remove(translations.keys.first())
        }
        return text
    }

    suspend fun details(type: String, id: String): MetaDetails? {
        val preview = lock.withLock {
            cache.values.firstNotNullOfOrNull { entry -> entry.page.items.find { it.type == type && it.id == id } }
        } ?: return null
        val videos = if (type == "series" && id.matches(Regex("tt[0-9]+"))) {
            try {
                withTimeoutOrNull(9000) {
                    val response = request("shows/$id/seasons?extended=full,episodes,images", publicHeaders)
                    check(response.status == 200)
                    Json.parseToJsonElement(response.body).jsonArray.flatMap { season ->
                        (season.jsonObject["episodes"] as? JsonArray).orEmpty().mapNotNull { row ->
                            val ep = row.jsonObject
                            val s = ep.value("season")?.toIntOrNull() ?: return@mapNotNull null
                            val n = ep.value("number")?.toIntOrNull() ?: return@mapNotNull null
                            MetaVideo("$id:$s:$n", ep.value("title") ?: "T$s · E$n",
                                released = ep.value("first_aired"), season = s, episode = n,
                                thumbnail = ep.image("screenshot"), overview = ep.value("overview"),
                                runtime = ep.value("runtime")?.toIntOrNull())
                        }
                    }
                }.orEmpty()
            } catch (e: CancellationException) { throw e } catch (_: Exception) { emptyList() }
        } else emptyList()
        val local = lock.withLock { translations["$type:$id"] }
        return MetaDetails(id, type, local?.title ?: preview.name, imdbId = id.takeIf { it.startsWith("tt") },
            poster = preview.poster, background = preview.banner, logo = preview.logo, description = local?.overview ?: preview.description,
            releaseInfo = preview.releaseInfo, genres = preview.genres, videos = videos, runtime = preview.runtime,
            ageRating = preview.ageRating, status = preview.status)
    }
}

internal object ApexTrakt {
    val client = ApexTraktClient({ path, headers ->
        httpRequestRaw("GET", "https://api.trakt.tv/$path", headers, "", false)
    })

    suspend fun page(feed: ApexFeed, page: Int, useHistory: Boolean = true): CatalogPage = withContext(Dispatchers.Default) {
        val profile = ProfileRepository.activeProfileId
        val user = if (feed.personal && useHistory) TraktAuthRepository.snapshot(profile).username else null
        val headers = if (user.isNullOrBlank()) null else try {
            TraktAuthRepository.authorizedHeaders(profile)
        } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
        val result = client.page(feed, page, user?.let { "$profile:$user" }, headers)
        if (feed.personal && useHistory && (profile != ProfileRepository.activeProfileId ||
            TraktAuthRepository.snapshot(profile).username != user)) throw CancellationException("Profile changed")
        result
    }
}
