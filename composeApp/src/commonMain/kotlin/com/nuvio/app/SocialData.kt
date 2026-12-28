package com.nuvio.app

import com.nuvio.app.features.addons.httpRequestRaw
import com.nuvio.app.features.trakt.TraktAuthRepository
import com.nuvio.app.features.trakt.toTraktImageUrl
import io.ktor.http.encodeURLPathPart
import kotlinx.serialization.json.*
import kotlinx.coroutines.CancellationException

internal fun JsonObject.str(k:String) = (get(k) as? JsonPrimitive)?.contentOrNull.orEmpty()
internal fun JsonObject.obj(k:String) = get(k) as? JsonObject ?: JsonObject(emptyMap())
internal data class SocialProfileCounts(val films: Int? = null, val episodes: Int? = null)
internal class SocialAccessDenied : IllegalStateException("Social access denied")
internal data class SocialEvent(val person:String,val date:String,val kind:String,val name:String,
    val id:String,val type:String,val note:String="",val genres:List<String> = emptyList(),
    val episode:String="",val items:List<SocialEvent> = emptyList(), val artwork: String? = null,
    val medalLevel: Int? = null)

internal fun SocialEvent.feedKey(): String {
    val batch = kind == "Lista" || kind == "Conquista"
    return listOf(person, date.take(10), kind, if (batch) "" else type + ":" + id).joinToString("|")
}

internal fun groupedFeed(events:List<SocialEvent>):List<SocialEvent> {
    val sorted=events.sortedByDescending { it.date }
    fun SocialEvent.titleKey() = listOf(person, date.take(10), type, id, episode)
    val ratings = sorted.filter { it.kind == "Nota" }.groupBy { it.titleKey() }
        .mapValues { it.value.first() }.toMutableMap()
    val merged = sorted.filterNot { it.kind == "Nota" }.map { event ->
        val rating = if (event.kind == "Assistiu") ratings.remove(event.titleKey()) else null
        if (rating == null) event else event.copy(
            note = listOf(event.note, rating.note).filter { it.isNotBlank() }.joinToString(" · "),
            date = maxOf(event.date, rating.date)
        )
    } + ratings.values
    return merged.sortedByDescending { it.date }.groupBy { it.feedKey() }.values.map { group ->
        if (group.size == 1) group.first() else group.first().copy(items = group)
    }
}

internal object SocialData {
    enum class FollowStatus { Following, Pending, None }

    suspend fun followStatus(slug: String): FollowStatus {
        return followStatuses(setOf(slug.lowercase())).getValue(slug.lowercase())
    }

    suspend fun followStatuses(slugs: Set<String>): Map<String, FollowStatus> {
        val following = matchingUsers("users/me/following", slugs)
        val pending = matchingUsers("users/requests/following", slugs - following)
        return slugs.associateWith {
            when (it) {
                in following -> FollowStatus.Following
                in pending -> FollowStatus.Pending
                else -> FollowStatus.None
            }
        }
    }

    private suspend fun matchingUsers(path: String, slugs: Set<String>): Set<String> {
        val found = mutableSetOf<String>()
        if (slugs.isEmpty()) return found
        for (page in 1..1000) {
            val response = traktRequest("$path?page=$page&limit=100")
            check(response.status == 200)
            val entries = Json.parseToJsonElement(response.body).jsonArray
            for (entry in entries) {
                val row = entry.jsonObject
                val user = row.obj("user").ifEmpty { row }
                val slug = user.obj("ids").str("slug").ifBlank { user.str("username") }.lowercase()
                if (slug in slugs) found.add(slug)
            }
            if (found.size == slugs.size) return found
            val pageCount = response.headers.entries.firstOrNull {
                it.key.equals("x-pagination-page-count", ignoreCase = true)
            }?.value?.substringBefore(',')?.trim()?.toIntOrNull()
            if (entries.isEmpty() || (pageCount != null && page >= pageCount)) return found
            if (pageCount == null && entries.size < 100) return found
        }
        error("Trakt follow pagination limit")
    }

    suspend fun changeFollow(slug: String, follow: Boolean, validAccount: () -> Boolean = { true }) {
        val res = traktRequest(user(slug) + "/follow", if (follow) "POST" else "DELETE", validAccount = validAccount)
        check(res.status in 200..299 || (follow && res.status == 409))
    }

    suspend fun findUser(input: String): List<JsonObject> {
        val slug = input.trim().removePrefix("@")
        if (slug.isBlank()) return emptyList()
        val response = traktRequest(user(slug) + "?extended=full")
        if (response.status == 404) return emptyList()
        check(response.status == 200)
        val profile = Json.parseToJsonElement(response.body).jsonObject
        return listOf(profile).filter { it.obj("ids").str("slug").isNotBlank() }
    }

    private suspend fun traktRequest(path: String, method: String = "GET", maxBytes: Int = 1024 * 1024, validAccount: () -> Boolean = { true }): com.nuvio.app.features.addons.RawHttpResponse {
        val h=TraktAuthRepository.authorizedHeaders() ?: error("Trakt")
        check(validAccount())
        return httpRequestRaw(method,"https://api.trakt.tv/"+path,h+("Content-Type" to "application/json"),if(method=="POST") "{}" else "",false,maxBytes)
    }

    suspend fun request(path:String,method:String="GET"): JsonElement {
        val res = traktRequest(path, method)
        if(res.status==204) return JsonNull
        if (res.status == 401 || res.status == 403 || res.status == 404) throw SocialAccessDenied()
        check(res.status in 200..299)
        return if(res.body.isBlank()) JsonNull else Json.parseToJsonElement(res.body)
    }
    fun user(slug:String)="users/"+slug.encodeURLPathPart()
    suspend fun rows(path:String)=request(path).jsonArray.map { it.jsonObject }
    fun media(row:JsonObject,person:String,kind:String):SocialEvent? {
        val movie=row.obj("movie")
        val item=movie.ifEmpty { row.obj("show") }.let { JsonObject(it) }
        val name=item.str("title").ifBlank { return null }
        val id=item.obj("ids").str("imdb").ifBlank { item.obj("ids").str("tmdb").let { if(it.isBlank()) return null else "tmdb:"+it } }
        val date=listOf("rated_at","watched_at","listed_at","started_at").map { row.str(it) }.firstOrNull { it.isNotEmpty() }.orEmpty()
        val ep=row.obj("episode")
        val episode = if (ep.isEmpty()) "" else "T"+ep.str("season")+" E"+ep.str("number")
        val note=when {
            kind=="Nota" -> row.str("rating")+"/10"
            ep.isNotEmpty() -> episode
            else -> ""
        }
        val artwork = sequenceOf(
            ep.obj("images")["thumb"], item.obj("images")["fanart"], item.obj("images")["thumb"],
        ).filterIsInstance<JsonArray>().flatMap { it.asSequence() }.mapNotNull {
            (it as? JsonPrimitive)?.contentOrNull?.toTraktImageUrl()?.takeIf { url -> url.startsWith("https://") }
        }.firstOrNull()
        return SocialEvent(person,date,kind,name,id,if(movie.isEmpty()) "series" else "movie",note,
            genres=(item["genres"] as? JsonArray).orEmpty().map {it.jsonPrimitive.content},episode=episode, artwork=artwork)
    }
    val activitySources = listOf("history" to "Assistiu", "ratings" to "Nota", "watchlist" to "Lista")

    suspend fun activityRows(slug: String, path: String, kind: String): List<SocialEvent> =
        rows(user(slug)+"/"+path+"?limit=20&extended=full").mapNotNull { media(it,slug,kind) }

    suspend fun activity(slug:String):List<SocialEvent> {
        val result=mutableListOf<SocialEvent>()
        var ok=false
        for((path,kind) in activitySources) {
            try {
                result += activityRows(slug, path, kind)
                ok=true
            } catch(e:CancellationException){ throw e } catch(_:Exception){ continue }
        }
        check(ok)
        return result
    }
}
