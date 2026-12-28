package com.nuvio.app

import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.*

internal suspend fun fetchWatching(slug: String) =
    SocialData.request(SocialData.user(slug) + "/watching?extended=full,images")

// Live requests have their own slots so a slow activity endpoint cannot block the status strip.
internal suspend fun refreshWatching(
    users: List<SocialPerson>,
    fetch: suspend (String) -> JsonElement = ::fetchWatching,
    slots: Semaphore = Semaphore(3),
    publish: (String, SocialEvent?) -> Unit,
) = coroutineScope {
    users.forEach { user ->
        launch {
            try {
                val current = slots.withPermit { withTimeoutOrNull(8_000) { fetch(user.slug) } } ?: return@launch
                publish(user.slug, (current as? JsonObject)?.let { SocialData.media(it, user.slug, "Assistindo agora") })
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: SocialAccessDenied) { publish(user.slug, null) }
            catch (_: Exception) { /* Retain the previous status on a transient failure. */ }
        }
    }
}

internal suspend fun loadFeed(
    users: List<SocialPerson>, board: SocialBoardCache,
    activity: suspend (String, String, String) -> List<SocialEvent> = SocialData::activityRows,
    awards: (suspend () -> Boolean)? = null,
    publish: (String, String, List<SocialEvent>) -> Unit,
): Boolean {
    var complete = true
    fun CoroutineScope.fetch(slug: String, source: String, slots: Semaphore, request: suspend () -> List<SocialEvent>) {
        launch {
            val rows = try {
                slots.withPermit { request() }
            } catch (e: CancellationException) { throw e }
            catch (_: SocialAccessDenied) { emptyList() }
            catch (_: Exception) { complete = false; return@launch }
            ensureActive()
            publish(slug, source, rows)
        }
    }
    coroutineScope {
        // Keep Trakt bounded across pages, with an independent single slot for Social.
        for ((path, kind) in SocialData.activitySources) {
            for (user in users) fetch(user.slug, path, board.activitySlots) { activity(user.slug, path, kind) }
        }
        if (awards != null) launch {
            if (!board.awardSlots.withPermit { awards() }) complete = false
        }
    }
    return complete
}
