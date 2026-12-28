package com.nuvio.app

import kotlinx.coroutines.*
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class SocialBoardCacheTest {
    private val user = SocialPerson("bia", "Bia", "")
    private val event = SocialEvent(user.slug, "2026-12-20", "Lista", "A", "tt1", "movie")

    @Test fun returningDuringARequestReusesItAndLaterVisitsUseItsResult() = runTest {
        val cache = SocialBoardCache(this)
        val key = SocialPageKey("following", 1)
        val page = cache.page(key)
        var calls = 0
        val started = CompletableDeferred<Unit>()
        val first = launch {
            page.directory.run(this@runTest) {
                calls++
                started.complete(Unit)
                delay(500)
                page.updatePeople(listOf(user))
            }
        }
        started.await()
        first.cancelAndJoin()
        val again = cache.page(key)
        repeat(2) { again.directory.run(this) { calls++ } }
        assertEquals(1, calls)
        assertSame(page.scroll, again.scroll)
        assertEquals(listOf(user), again.people)
        cache.invalidatePeople()
        again.directory.run(this) { calls++ }
        assertEquals(2, calls)
        assertNotSame(page, cache.page(key.copy(number = 2)))
        assertNotSame(page, SocialBoardCache(this).page(key))
    }

    @Test fun switchingFromFeedToFriendsReusesLiveRequests() = runTest {
        val cache = SocialBoardCache(this)
        var calls = 0
        val first = CompletableDeferred<Unit>()
        val done = CompletableDeferred<Unit>()
        val fetch: suspend (String) -> kotlinx.serialization.json.JsonElement = {
            calls++
            first.complete(Unit)
            delay(250)
            done.complete(Unit)
            kotlinx.serialization.json.JsonNull
        }
        val feed = launch { cache.monitor(user, fetch) }
        first.await()
        feed.cancelAndJoin()
        val friends = launch { cache.monitor(user, fetch) }
        done.await()
        friends.cancelAndJoin()
        assertEquals(1, calls)
    }

    @Test fun failedRequestsCanRetryAndAccountSwitchCancelsWork() = runTest {
        val refresh = SocialRefresh(60_000)
        assertFailsWith<IllegalStateException> { refresh.run(this) { error("offline") } }
        val session = CoroutineScope(coroutineContext + SupervisorJob())
        val started = CompletableDeferred<Unit>()
        val waiting = launch { refresh.run(session) { started.complete(Unit); awaitCancellation() } }
        started.await()
        session.cancel()
        waiting.join()
        assertTrue(waiting.isCancelled)
        var done = false
        refresh.run(this) { done = true }
        assertTrue(done)
    }

    @Test fun independentSourcesStartTogetherAndDoNotEraseEachOther() = runTest {
        val cache = SocialBoardCache(this)
        val page = SocialPage()
        page.updatePeople(listOf(user))
        val old = event.copy(kind = "Assistiu")
        page.replace(user.slug, "history", listOf(old))
        val times = mutableListOf<Long>()
        val start = testScheduler.currentTime
        val complete = loadFeed(page.people, cache, activity = { _, path, _ ->
            delay(300)
            if (path == "history") error("offline")
            if (path == "watchlist") listOf(event) else emptyList()
        }, awards = {
            delay(1000)
            times += testScheduler.currentTime - start
            page.replace(user.slug, "medals", listOf(event.copy(kind = "Conquista", type = "medal")))
            true
        }) { slug, source, rows ->
            page.replace(slug, source, rows)
            if (rows.isNotEmpty()) times += testScheduler.currentTime - start
        }
        assertFalse(complete)
        assertEquals(listOf(300L, 1000L), times)
        assertEquals(3, page.events.size)
        page.replace(user.slug, "history", emptyList())
        assertFalse(old in page.events)
        page.updatePeople(emptyList())
        page.replace(user.slug, "history", listOf(old))
        assertTrue(page.events.isEmpty())
    }

    @Test fun concurrencyIsBoundedAcrossPages() = runTest {
        val cache = SocialBoardCache(this)
        var active = 0
        var peak = 0
        var medals = 0
        var peakMedals = 0
        coroutineScope {
            repeat(2) {
                launch {
                    loadFeed(List(10) { user.copy(slug = "user$it") }, cache,
                        activity = { _, _, _ ->
                            peak = maxOf(peak, ++active)
                            delay(5)
                            active--
                            emptyList()
                        }, awards = {
                            peakMedals = maxOf(peakMedals, ++medals)
                            delay(10)
                            medals--
                            true
                        }) { _, _, _ -> }
                }
            }
        }
        assertEquals(3, peak)
        assertEquals(1, peakMedals)
    }

    @Test fun accessRevocationRemovesCachedActivityAndAwards() = runTest {
        val board = SocialBoardCache(this)
        val page = board.page(SocialPageKey("following", 1))
        page.updatePeople(listOf(user))
        page.replace(user.slug, "watchlist", listOf(event))
        page.replace(user.slug, "medals", listOf(event.copy(kind = "Conquista", type = "medal")))
        assertEquals(2, page.events.size)
        loadFeed(page.people, board,
            activity = { _, _, _ -> throw SocialAccessDenied() },
            awards = {
                page.awards.refresh(listOf(user.slug), 1, 1, "me",
                    fetch = { throw SocialAccessDenied() }, publish = page::replace)
            },
            publish = page::replace,
        )
        assertTrue(page.events.isEmpty())
    }

    @Test fun pagesAreBoundedAndSeparateSearchAndProfileData() = runTest {
        val session = OwnProfileSession(1, "me", this)
        assertNull(session.forOwner(1, "other", true))
        assertNull(session.forOwner(2, "me", true))
        val board = requireNotNull(session.forOwner(1, "me", true)?.board)
        val first = SocialPageKey("search", 1, "a")
        val original = board.page(first)
        original.updatePeople(listOf(user))
        repeat(8) { assertTrue(board.page(first.copy(query = "b$it")).people.isEmpty()) }
        assertTrue(board.page(first).people.isEmpty())
    }
}
