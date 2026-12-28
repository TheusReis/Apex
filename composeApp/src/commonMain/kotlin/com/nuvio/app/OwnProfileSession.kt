package com.nuvio.app

import kotlinx.serialization.json.JsonObject

internal data class OwnProfileSnapshot(
    val data: JsonObject,
    val name: String,
    val about: String,
    val avatar: String?,
)

// Owned by the app shell, scoped to the current local profile and Trakt session.
internal class OwnProfileSession(
    private val profile: Int?, private val user: String?, scope: kotlinx.coroutines.CoroutineScope? = null,
) {
    val board = scope?.let { SocialBoardCache(it) }
    var genresTime: kotlin.time.TimeMark? = null
    var rankingTime: kotlin.time.TimeMark? = null

    fun forOwner(id: Int, username: String, own: Boolean): OwnProfileSession? =
        takeIf { own && profile == id && username.isNotBlank() && username.equals(user, true) }

    var snapshot: OwnProfileSnapshot? = null
    val logos = mutableMapOf<Pair<String, String>, String?>()
    var genres: List<GenreTime> = emptyList()
    var ranking: List<FriendshipRankEntry>? = null
}
