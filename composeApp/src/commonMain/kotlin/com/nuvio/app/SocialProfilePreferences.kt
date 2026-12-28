package com.nuvio.app

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal const val PROFILE_FAVORITE_PREVIEW = 3
internal const val PROFILE_PREFERENCES_LIMIT = 5000
private val tmdbImagePath = Regex("/[a-zA-Z0-9_-]{1,100}\\.(jpg|png|webp)")
internal val profileBannerZoomRange = 1f..3f

internal fun profileImagePath(path: String): String? = path.takeIf(tmdbImagePath::matches)

internal data class ProfileBannerFraming(val zoom: Float = 1f, val x: Float = 0f, val y: Float = 0f) {
    fun toJson() = buildJsonObject {
        put("zoom", zoom)
        put("x", x)
        put("y", y)
    }

    companion object {
        fun read(value: JsonObject) = ProfileBannerFraming(
            zoom = value.framingValue("zoom", profileBannerZoomRange, 1f),
            x = value.framingValue("x", -1f..1f, 0f),
            y = value.framingValue("y", -1f..1f, 0f),
        )

        private fun JsonObject.framingValue(key: String, range: ClosedFloatingPointRange<Float>, default: Float) =
            str(key).toFloatOrNull()?.takeIf { it.isFinite() }?.coerceIn(range) ?: default
    }
}

internal data class ProfileFavorite(
    val title: String,
    val tmdbId: Int? = null,
    val media: String = "",
    val image: String? = null,
) {
    val key: String get() = tmdbId?.let { "$media:$it" } ?: "legacy:$title"
    val appType: String get() = if (media == "tv") "series" else "movie"
}

// Unicode alphabets travel with the name, including on clients without a font preference.
internal enum class ProfileLetterStyle(val label: String, val start: Int) {
    Plain("Normal", 0), Bold("Negrito", 0x1D5D4), Script("Cursiva", 0x1D4D0), Mono("Monoespaçada", 0x1D670);

    fun applyTo(name: String): String = buildString {
        var i = 0
        while (i < name.length) {
            val c = name[i++]
            val index = when {
                c in 'A'..'Z' -> c - 'A'
                c in 'a'..'z' -> 26 + (c - 'a')
                c.isHighSurrogate() && i < name.length && name[i].isLowSurrogate() -> {
                    val low = name[i++]
                    val code = 0x10000 + ((c.code - 0xD800) shl 10) + low.code - 0xDC00
                    val style = entries.firstOrNull { code - it.start in 0..51 }
                    if (style == null) { append(c); append(low); continue }
                    code - style.start
                }
                else -> { append(c); continue }
            }
            if (start == 0) append(if (index < 26) 'A' + index else 'a' + (index - 26))
            else {
                val code = start + index - 0x10000
                append((0xD800 + (code shr 10)).toChar())
                append((0xDC00 + (code and 1023)).toChar())
            }
        }
    }
}

internal fun profileNameInput(value: String, previous: String): String {
    val line = value.replace('\n', ' ').replace('\r', ' ').filterNot { it.isISOControl() }
    // Reject overlong input as a whole so a paste cannot split an emoji sequence.
    return if (line.length <= 120 || line.length < previous.length) line else previous
}

internal data class ProfileDraft(
    val displayName: String,
    val bio: String,
    val avatar: String,
    val banner: String,
    val pinned: String,
    val favorites: List<ProfileFavorite>,
    val bannerFraming: ProfileBannerFraming = ProfileBannerFraming(),
    // Local edit only. update() serializes the reference, never these bytes.
    val pendingPhoto: ByteArray? = null,
) {
    fun update(prefs: JsonObject, original: ProfileDraft? = null): JsonObject = buildJsonObject {
        val bannerChanged = banner != original?.banner || bannerFraming != original?.bannerFraming
        prefs.forEach { (key, value) ->
            if (!bannerChanged || key != "bannerFraming") put(key, value)
        }
        if (displayName != original?.displayName) put("name", displayName.trim())
        if (bio != original?.bio) put("bio", bio.trim())
        if (avatar != original?.avatar) put("avatar", avatar)
        if (bannerChanged) {
            put("banner", banner)
            if (banner.isNotBlank() && bannerFraming != ProfileBannerFraming()) {
                put("bannerFraming", bannerFraming.toJson())
            }
        }
        if (pinned != original?.pinned) put("pinned", pinned)
        if (favorites != original?.favorites) {
            // Keep the name-only list readable by desktop builds that predate the profile editor.
            put("favorites", favorites.joinToString(" · ") { it.title })
            put("favoriteTitles", JsonArray(favorites.map { item ->
                if (item.tmdbId == null) JsonPrimitive(item.title)
                else buildJsonObject {
                    put("n", item.title)
                    put("i", item.tmdbId)
                    put("t", item.media)
                    item.image?.let { put("a", it) }
                }
            }))
        }
    }

    companion object {
        fun read(prefs: JsonObject) = ProfileDraft(
            displayName = prefs.str("name"),
            bio = prefs.str("bio"),
            avatar = prefs.str("avatar"),
            banner = prefs.str("banner"),
            pinned = prefs.str("pinned"),
            favorites = readProfileFavorites(prefs),
            bannerFraming = ProfileBannerFraming.read(prefs.obj("bannerFraming")),
        )
    }
}

internal fun readProfileFavorites(prefs: JsonObject): List<ProfileFavorite> {
    val value = (prefs["favoriteTitles"] as? JsonArray) ?: prefs["favorites"]
    val rows = if (value is JsonArray) {
        value.mapNotNull { item ->
            when (item) {
                is JsonPrimitive -> item.takeIf { it.isString }?.content?.let(::ProfileFavorite)
                is JsonObject -> {
                    val id = item.str("i").toIntOrNull()?.takeIf { it > 0 }
                    val media = item.str("t")
                    if (id == null || media !in setOf("movie", "tv")) null
                    else ProfileFavorite(item.str("n"), id, media, profileImagePath(item.str("a")))
                }
                else -> null
            }
        }
    } else {
        prefs.str("favorites").split(" · ").map(::ProfileFavorite)
    }
    return rows.filter { it.title.isNotBlank() }.distinctBy(ProfileFavorite::key)
}

internal fun List<ProfileFavorite>.moveProfileFavorite(index: Int, step: Int): List<ProfileFavorite> {
    val target = index + step
    if (index !in indices || target !in indices) return this
    return toMutableList().apply { add(target, removeAt(index)) }
}

internal suspend fun fetchProfileCatalog(profile: Int, username: String, query: String): List<ProfileFavorite> {
    val payload = SocialSync.call("profile_catalog", profile, username) { put("query", query) }
    return (payload["results"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>().mapNotNull { item ->
        val id = item.str("id").toIntOrNull()?.takeIf { it > 0 }
        val media = item.str("media_type")
        val title = item.str("title").ifBlank { item.str("name") }
        if (id == null || media !in setOf("movie", "tv") || title.isBlank()) null
        else ProfileFavorite(title, id, media, profileImagePath(item.str("backdrop_path"))
            ?: profileImagePath(item.str("poster_path")))
    }.distinctBy(ProfileFavorite::key).take(15)
}

internal suspend fun fetchProfileCovers(profile: Int, username: String, item: ProfileFavorite): List<String> {
    val payload = SocialSync.call("profile_covers", profile, username) {
        put("media", item.media)
        put("tmdbId", requireNotNull(item.tmdbId))
    }
    return (payload["backdrops"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
        .mapNotNull { profileImagePath(it.str("file_path")) }.distinct().take(18)
}

internal suspend fun fetchProfileFavoriteLogo(profile: Int, username: String, item: ProfileFavorite, language: String): String? {
    val id = item.tmdbId ?: return null
    val payload = SocialSync.call("profile_covers", profile, username) {
        put("media", item.media)
        put("tmdbId", id)
        put("logoOnly", true)
        put("language", language)
    }
    return profileImagePath(payload.str("logo"))
}
