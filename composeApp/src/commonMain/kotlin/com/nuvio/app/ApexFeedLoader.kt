package com.nuvio.app

import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.*

internal data class SocialPage(
    val people: List<SocialPerson>, val events: List<SocialEvent>, val watching: List<SocialEvent>,
    val feedTime: kotlin.time.TimeMark?,
)

// Live requests have their own slots so a slow activity endpoint cannot block the status strip.
internal suspend fun refreshWatching(
    users: List<SocialPerson>,
    fetch: suspend (String) -> JsonElement = { SocialData.request(SocialData.user(it) + "/watching?extended=full,images") },
    publish: (String, SocialEvent?) -> Unit,
) = coroutineScope {
    val slots = Semaphore(3)
    users.forEach { user ->
        launch {
            try {
                val current = slots.withPermit { withTimeoutOrNull(8_000) { fetch(user.slug) } } ?: return@launch
                publish(user.slug, (current as? JsonObject)?.let { SocialData.media(it, user.slug, "Assistindo agora") })
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { /* Retain the previous status on a transient failure. */ }
        }
    }
}

internal suspend fun loadFeed(
    users: List<SocialPerson>, profile: Int, username: String, partial: () -> Unit,
    publish: (String, List<SocialEvent>) -> Unit,
) = coroutineScope {
    val slots = Semaphore(3)
    val medals = Semaphore(1)
    users.forEach { user ->
        launch {
            val slug = user.slug
            try {
                val activity = slots.withPermit { SocialData.activity(slug) }
                publish(slug, activity)
                if (!SocialSync.configured) return@launch
                val other = medals.withPermit {
                    SocialSync.call("read", profile, username) { put("slug", slug); put("eventsOnly", true) }
                }
                val awards = other.roomRows("events").map { row ->
                    SocialEvent(slug, row.str("happened"), "Conquista", row.str("name"), row.str("collection"),
                        "medal", socialRank(row.str("rank")), medalLevel = row.str("rank").toIntOrNull())
                }
                if (awards.isNotEmpty()) publish(slug, activity + awards)
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { partial() }
        }
    }
}
