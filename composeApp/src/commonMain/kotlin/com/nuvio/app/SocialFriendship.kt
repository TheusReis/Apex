package com.nuvio.app

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put

internal data class FriendshipLevel(val watchedMs: Long, val level: Int) {
    val isMax: Boolean get() = level == 20
    val trophyCount: Int get() = if (watchedMs >= MINUTE_MS) level + 1 else 0
    val progress: Float get() = if (isMax) 1f else (watchedMs % LEVEL_MS).toFloat() / LEVEL_MS
    val watchedText: String get() = friendshipTime(watchedMs / MINUTE_MS)
    val remainingText: String
        get() = friendshipTime((LEVEL_MS - watchedMs % LEVEL_MS + MINUTE_MS - 1) / MINUTE_MS)

    companion object {
        private const val MINUTE_MS = 60_000L
        private const val LEVEL_MS = 300 * MINUTE_MS

        fun fromJson(value: JsonObject): FriendshipLevel? {
            val watched = value.str("watched_ms").toLongOrNull()?.takeIf { it >= 0 } ?: return null
            val level = value.str("level").toIntOrNull() ?: return null
            if (level != (watched / LEVEL_MS).coerceAtMost(20).toInt()) return null
            return FriendshipLevel(watched, level)
        }

        private fun friendshipTime(totalMinutes: Long): String {
            val hours = totalMinutes / 60
            val minutes = totalMinutes % 60
            return when {
                hours == 0L -> "$minutes min"
                minutes == 0L -> "$hours h"
                else -> "$hours h $minutes min"
            }
        }
    }
}

internal data class FriendshipRankEntry(val name: String, val avatar: SocialProfileAvatar, val friendship: FriendshipLevel, val username: String = "", val slug: String = "")

internal suspend fun fetchFriendshipRanking(profile: Int, username: String, slug: String): List<FriendshipRankEntry>? {
    val result = SocialSync.call("friendship_ranking", profile, username) { put("slug", slug) }
    val ranking = result["ranking"] as? JsonArray ?: return null
    return ranking.filterIsInstance<JsonObject>().take(3).mapNotNull { row ->
        val friendship = FriendshipLevel.fromJson(row) ?: return@mapNotNull null
        FriendshipRankEntry(row.str("name"), SocialProfileAvatar(row.str("avatar"), row.obj("trakt").traktProfileAvatarUrl()), friendship, row.str("username"), row.str("slug"))
    }
}

internal suspend fun fetchFriendshipLevels(
    profile: Int,
    username: String,
    slugs: List<String>,
): Map<String, FriendshipLevel> {
    val result = SocialSync.call("friendship_levels", profile, username) {
        put("slugs", buildJsonArray { slugs.forEach { add(JsonPrimitive(it)) } })
    }
    return result.obj("levels").entries.mapNotNull { (slug, value) ->
        (value as? JsonObject)?.let(FriendshipLevel::fromJson)?.let { slug to it }
    }.toMap()
}
