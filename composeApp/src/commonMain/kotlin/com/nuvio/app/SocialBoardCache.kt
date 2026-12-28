package com.nuvio.app

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.JsonObject
import kotlin.time.TimeMark
import kotlin.time.TimeSource

// Accessed on the Compose dispatcher. A screen may stop waiting without cancelling
// a shared request. Disposing the account scope cancels all outstanding work.
internal class SocialRefresh(private val interval: Long) {
    private var completed: TimeMark? = null
    private var flight: Deferred<Result<Unit>>? = null
    val remaining: Long get() = completed?.let {
        (interval - it.elapsedNow().inWholeMilliseconds).coerceAtLeast(0)
    } ?: 0

    fun invalidate() {
        completed = null
        flight?.cancel()
        flight = null
    }

    suspend fun run(scope: CoroutineScope, work: suspend () -> Unit) {
        if (remaining > 0) return
        val request = flight?.takeUnless { it.isCompleted } ?: scope.async {
            try {
                work()
                ensureActive()
                completed = TimeSource.Monotonic.markNow()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }.also { flight = it }
        request.await().getOrThrow()
    }
}

internal data class SocialPageKey(val path: String, val number: Int, val query: String = "")

// Only complete reads are reusable. Time is measured from the read, not the last visit.
internal class VisitorProfile {
    private var loadedAt: TimeMark? = null
    private var snapshot: OwnProfileSnapshot? = null
    var genres: List<GenreTime>? = null
    var ranking: List<FriendshipRankEntry>? = null
    var followStatus: SocialData.FollowStatus? = null

    fun recent(): OwnProfileSnapshot? = snapshot?.takeIf {
        (loadedAt?.elapsedNow()?.inWholeSeconds ?: 30) < 30
    }

    fun save(value: OwnProfileSnapshot, now: TimeMark = TimeSource.Monotonic.markNow()) {
        snapshot = value
        loadedAt = now
    }
}

internal class SocialBoardCache(val scope: CoroutineScope) {
    private val visitors = mutableMapOf<String, VisitorProfile>()

    fun visitor(slug: String): VisitorProfile {
        val key = slug.lowercase()
        val entry = visitors.remove(key)?.takeIf { it.recent() != null } ?: VisitorProfile()
        if (visitors.size >= 8) visitors.remove(visitors.keys.first())
        visitors[key] = entry
        return entry
    }

    fun forgetVisitor(slug: String) { visitors.remove(slug.lowercase()) }

    private val pages = mutableMapOf<SocialPageKey, SocialPage>()
    val activation = SocialRefresh(180_000)
    val activitySlots = Semaphore(3)
    val awardSlots = Semaphore(1)
    private var recentFeed: SocialPage? = null
    private var recentAt: TimeMark? = null
    private var lastCheck: TimeMark? = null
    private var pending: Job? = null

    fun trackFeed(page: SocialPage) {
        recentFeed = page
        recentAt = TimeSource.Monotonic.markNow()
    }

    fun hints(): JsonObject? {
        val page = recentFeed ?: return null
        if ((recentAt?.elapsedNow()?.inWholeMinutes ?: 15) >= 15 ||
            (lastCheck?.elapsedNow()?.inWholeSeconds ?: 15) < 15 ||
            pending?.isActive == true || awardSlots.availablePermits == 0) return null
        val hints = page.awards.hints().takeIf { it.isNotEmpty() } ?: return null
        lastCheck = TimeSource.Monotonic.markNow()
        return hints
    }

    fun receive(sent: JsonObject, result: JsonObject, profile: Int, username: String) {
        val page = recentFeed ?: return
        if (pending?.isActive == true || page.awards.changed(sent, result).isEmpty()) return
        pending = scope.launch {
            awardSlots.withPermit {
                if (page !== recentFeed) return@withPermit
                val changed = page.awards.changed(sent, result)
                page.awards.refresh(changed, page.number, profile, username, publish = page::replace)
            }
        }
    }
    private val liveSlots = Semaphore(3)
    private val watching = androidx.compose.runtime.mutableStateMapOf<String, WatchingStatus>()

    // A friend can appear on several pages. Only the visible page schedules polls.
    private class WatchingStatus {
        val refresh = SocialRefresh(30_000)
        var event: SocialEvent? by mutableStateOf(null)
    }

    fun liveEvents(users: List<SocialPerson>) = users.mapNotNull { watching[it.slug]?.event }

    suspend fun monitor(
        user: SocialPerson,
        fetch: suspend (String) -> kotlinx.serialization.json.JsonElement = ::fetchWatching,
    ) {
        val status = watching.getOrPut(user.slug) { WatchingStatus() }
        while (currentCoroutineContext().isActive) {
            delay(status.refresh.remaining)
            status.refresh.run(scope) {
                refreshWatching(listOf(user), fetch, liveSlots) { _, event -> status.event = event }
            }
        }
    }

    fun page(key: SocialPageKey): SocialPage {
        val page = pages.remove(key) ?: SocialPage(key.number)
        if (pages.size >= 8) {
            val old = pages.remove(pages.keys.first())
            if (old === recentFeed) recentFeed = null
            old?.dispose()
            val retained = pages.values.flatMap { it.people }.mapTo(mutableSetOf()) { it.slug }
            watching.keys.filterNot { it in retained }.forEach { watching.remove(it) }
        }
        pages[key] = page
        return page
    }

    fun invalidatePeople() = pages.values.forEach { it.directory.invalidate() }
}

internal class SocialPage(val number: Int = 1) {
    val awards = SocialFeedUpdates()
    val scroll = LazyListState()
    val peopleScroll = LazyListState()
    val directory = SocialRefresh(30_000)
    val feed = SocialRefresh(60_000)
    val friendships = SocialRefresh(30_000)
    var people by mutableStateOf(emptyList<SocialPerson>())
        private set
    var loaded by mutableStateOf(false)
        private set
    var events by mutableStateOf(emptyList<SocialEvent>())
        private set
    var levels by mutableStateOf(emptyMap<String, FriendshipLevel>())
    var partial by mutableStateOf(false)
    private val sources = mutableMapOf<Pair<String, String>, List<SocialEvent>>()

    fun dispose() {
        awards.reset()
        directory.invalidate()
        feed.invalidate()
        friendships.invalidate()
    }

    fun updatePeople(users: List<SocialPerson>) {
        val slugs = users.map { it.slug }.toSet()
        if (slugs != people.map { it.slug }.toSet()) {
            awards.reset()
            feed.invalidate()
            friendships.invalidate()
            levels = levels.filterKeys { it in slugs }
            sources.keys.removeAll { it.first !in slugs }
            events = events.filter { it.person in slugs }
            partial = false
        }
        people = users
        loaded = true
    }

    // Empty responses remove old entries. A slow or failed source cannot erase another.
    fun replace(slug: String, source: String, rows: List<SocialEvent>) {
        if (people.none { it.slug == slug } || sources.put(slug to source, rows) == rows) return
        val next = groupedFeed(sources.values.flatten())
        if (next == events) return
        val atTop = scroll.firstVisibleItemIndex == 0 && scroll.firstVisibleItemScrollOffset == 0
        events = next
        if (atTop && !scroll.isScrollInProgress) scroll.requestScrollToItem(0)
    }
}
