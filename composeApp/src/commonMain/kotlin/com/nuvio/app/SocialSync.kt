package com.nuvio.app

import com.nuvio.app.features.addons.httpRequestRaw
import com.nuvio.app.features.trakt.TraktAuthRepository
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.watchprogress.WatchProgressPlaybackSession
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal object SocialSync {
    // The desktop installation supplies the project reference. Never obtain a destination from an add-on.
    private var projectRef=""
    private var publishableKey=""
    private var load:(String)->String?={null}
    private var save:(String,String)->Unit={_,_->}
    fun configure(ref:String,key:String,read:(String)->String?,write:(String,String)->Unit){
        projectRef=ref
        publishableKey=key
        load=read
        save=write
    }

    fun imdbFor(media: String): String? = load("imdb:$media")

    fun legacyPlayback(profile: Int, user: String) =
        load("playback-presence:$projectRef:$profile:${user.lowercase()}")?.toBooleanStrictOrNull()

    fun firstPrivacyNotice(profile: Int, user: String): Boolean {
        val key = "presence-notice:$projectRef:$profile:${user.lowercase()}"
        if (load(key) == "true") return false
        save(key, "true")
        return true
    }

    fun rememberImdb(media: String, imdb: String) {
        if (imdbFor(media) != imdb) runCatching { save("imdb:$media", imdb) }
    }

    val configured get()=projectRef.matches(Regex("[a-z]{20}")) && publishableKey.startsWith("sb_publishable_")
    fun readAvatarCache(profile: Int, user: String): String? = load("avatar:$projectRef:$profile:${user.lowercase()}")
    fun writeAvatarCache(profile: Int, user: String, payload: String) =
        save("avatar:$projectRef:$profile:${user.lowercase()}", payload)
    private val url get()="https://"+projectRef+".supabase.co"
    private val photoId = Regex("r2:[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}")
    private val photoHost = Regex("https://ik[.]imagekit[.]io/[A-Za-z0-9_-]+")
    fun photoUrl(ref: String): String? {
        if (!configured || !photoId.matches(ref)) return null
        val host = load("photo-host:$projectRef")?.takeIf { photoHost.matches(it) } ?: return null
        return "$host/avatars/${ref.removePrefix("r2:")}.webp?tr=orig-true"
    }
    private suspend fun post(path:String,body:JsonObject,token:String?=null):JsonElement {
        check(configured)
        val h=mutableMapOf("apikey" to publishableKey,"Content-Type" to "application/json")
        if(token!=null) h["x-trakt-token"]=token
        val response=httpRequestRaw("POST",url+path,h,body.toString(),false)
        if (response.status == 401 || response.status == 403) throw SocialAccessDenied()
        check(response.status in 200..299)
        return Json.parseToJsonElement(response.body)
    }
    suspend fun call(action:String,profile:Int,username:String,fields:JsonObjectBuilder.()->Unit={}):JsonObject {
        check(configured && profile==ProfileRepository.activeProfileId && username.isNotBlank())
        val token=TraktAuthRepository.authorizedHeaders(profile)?.get("Authorization")?.removePrefix("Bearer ") ?: error("Trakt")
        check(TraktAuthRepository.snapshot(profile).username==username)
        val response = post("/functions/v1/social",buildJsonObject {
            put("action",action); put("username",username); fields()
        },token).jsonObject
        // Only the service supplies the origin. Never use a URL from another user's preferences.
        val host = response.str("avatarOrigin")
        if (photoHost.matches(host) && load("photo-host:$projectRef") != host) save("photo-host:$projectRef", host)
        return response
    }

    suspend fun saveGroupPhoto(ticket: String, group: String, cover: String, bytes: ByteArray?) =
        post("/functions/v1/social", buildJsonObject {
            put("action", "save_group_photo")
            put("ticket", ticket)
            put("group", group)
            put("cover", cover)
            put("photoWebp", bytes?.let { kotlin.io.encoding.Base64.encode(it) })
        }).jsonObject.str("saved").toBoolean()

    suspend fun room(ticket: String, action: String, data: JsonObject) =
        if (action == "poll" && "feed" in data) post("/rest/v1/rpc/social_room_poll", buildJsonObject {
            put("p_ticket", ticket)
            put("p_data", data)
        }).jsonObject else if (action.startsWith("group_")) post("/rest/v1/rpc/social_group", buildJsonObject {
            put("p_ticket", ticket)
            put("p_action", action)
            put("p_data", data)
        }).jsonObject else post("/rest/v1/rpc/social_room", buildJsonObject {
            put("p_ticket", ticket)
            put("p_action", action)
            put("p_data", data)
        }).jsonObject

    suspend fun submitFriendshipSample(sample: JsonObject): Boolean =
        post("/rest/v1/rpc/social_friendship_sample", sample).jsonPrimitive.booleanOrNull == true

    // Starting a new session replaces the previous server ticket for this account.
    private val playbackLock = Mutex()

    suspend fun track(item: WatchProgressPlaybackSession, sample: () -> Triple<Long, Long, Boolean>) {
        if (!configured) return
        val profile = item.profileId
        val name = TraktAuthRepository.snapshot(profile).username ?: return
        fun current() = ProfileRepository.activeProfileId == profile &&
            TraktAuthRepository.snapshot(profile).username == name
        try {
            if (call("read", profile, name) { put("statusOnly", true) }.str("active") != "true") return
            playbackLock.withLock {
                while (currentCoroutineContext().isActive && current()) {
                    while (!sample().third) delay(1000)
                    if (!current()) return
                    val session = call("start", profile, name) {
                        put("media", item.parentMetaId.removePrefix("imdb:"))
                        item.seasonNumber?.let { put("season", it) }
                        item.episodeNumber?.let { put("episode", it) }
                    }
                    val ticket = session.str("ticket")
                    val key = session.str("media")
                    val imdb = item.parentMetaId.removePrefix("imdb:")
                    if (key.isNotBlank() && imdb.startsWith("tt")) {
                        val media = key.split(':').take(2).joinToString(":")
                        rememberImdb(media, imdb)
                    }
                    val verified = trackVerifiedSegments(
                        duration = session.str("seconds").toInt(),
                        sample = sample,
                        current = ::current,
                        submit = { seq, segments ->
                            post("/rest/v1/rpc/social_tick", buildJsonObject {
                                put("token", ticket)
                                put("step", seq)
                                put("segments", buildJsonArray {
                                    segments.forEach { add(buildJsonArray { add(it.first); add(it.last) }) }
                                })
                            }).jsonPrimitive.content.also { answer ->
                                if (answer == "ok") VerifiedCinemaRepository.acknowledged(
                                    profile, name, key, imdb, session.str("seconds").toInt(), segments)
                            }
                        },
                        onVerified = { VerifiedCinemaRepository.refresh(profile, name, celebrate = true) },
                    )
                    if (verified) return
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Social availability must not interrupt playback.
        }
    }
}
