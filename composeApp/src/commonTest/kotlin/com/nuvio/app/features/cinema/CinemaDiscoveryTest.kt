package com.nuvio.app.features.cinema

import com.nuvio.app.features.watched.WatchedItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CinemaDiscoveryTest {
    private val today = "2026-01-02"
    private val films = listOf(
        CinemaFilm(1, "First", "2020-01-01"),
        CinemaFilm(2, "Second", today),
        CinemaFilm(2, "Duplicate", today),
        CinemaFilm(3, "Future", "2027-01-01"),
        CinemaFilm(4, "Unknown", null),
    )
    private val history = setOf("tt01", "1", "2", "5")
    private var lookups = 0
    private var requests = 0
    private val source = object : CinemaSource {
        override suspend fun membership(id: String, now: Long): Membership {
            lookups++
            return Membership(id.removePrefix("tt").toInt(), if (id == "5") null else 10, now)
        }

        override suspend fun franchise(id: Int, language: String, now: Long): Franchise {
            requests++
            return Franchise("Series", films, language, now)
        }
    }

    @Test
    fun filtersEpisodesAndNormalizesMovieAliases() {
        fun item(id: String, type: String) = WatchedItem(id, type, "Title", markedAtEpochMs = 1)
        val items = listOf(
            item("tmdb:movie:1", "movie"), item("1", "film"), item("imdb:tt01", "movie"),
            item("tmdb:2", "series"), item("3", "movie").copy(episode = 2), item("mal:44", "movie"),
        )
        assertEquals(setOf("1", "tt01"), cinemaHistory(items).keys)
    }

    @Test
    fun retroactiveProgressDeduplicatesAndRespondsToUnmarkAndRelease() = runTest {
        val cache = CinemaCache()
        assertFalse(cache.discover(history, "pt", 0, source) {})
        val complete = cache.progress(history, today).single()
        assertEquals(listOf(1, 2), complete.watched.map { it.id })
        assertTrue(complete.qualifiesForPlatinum)
        val partial = cache.progress(setOf("tt01"), today).single()
        assertEquals(0.5f, partial.fraction)
        assertEquals(listOf(2), partial.remaining.map { it.id })
        assertFalse(cache.progress(history, "2025-01-01").single().qualifiesForPlatinum)
        assertEquals(3, cache.progress(history, "2027-01-01").single().total)
        assertTrue(cache.progress(emptySet(), today).isEmpty())
        assertTrue(CinemaCache().progress(history, today).isEmpty())
    }

    @Test
    fun persistedCacheIncludesStandaloneMoviesAndRefreshesOnlyStaleEntries() = runTest {
        val cache = CinemaCache()
        cache.discover(history, "pt", 0, source) {}
        val restored = Json.decodeFromString<CinemaCache>(Json.encodeToString(cache))
        restored.discover(history, "pt", 100, source) { error("unexpected write") }
        assertEquals(4, lookups)
        assertEquals(1, requests)
        restored.discover(history, "en", 200, source) {}
        restored.discover(history, "en", 90_000_000L, source) {}
        assertEquals(3, requests)
        assertEquals(4, lookups)
    }

    @Test
    fun updatesIncrementallyAndRetriesMissingMemberships() = runTest {
        val cache = CinemaCache()
        val incomplete = object : CinemaSource by source {
            override suspend fun membership(id: String, now: Long): Membership? =
                if (id == "tt01") null else source.membership(id, now)
        }
        val ids = setOf("tt01", "2")
        assertTrue(cache.discover(ids, "pt", 0, incomplete) {})
        assertEquals(listOf(1), cache.progress(ids, today).single().remaining.map { it.id })
        assertFalse(cache.discover(ids, "pt", 1, source) {})
        assertEquals(2, lookups)
        assertEquals(1, requests)
        assertTrue(cache.progress(ids, today).single().qualifiesForPlatinum)
        val extended = ids + "3"
        cache.discover(extended, "pt", 2, source) {}
        assertEquals(3, lookups)
        assertEquals(1, requests)
        assertEquals(3, cache.progress(extended, "2027-01-01").single().watched.size)
    }

    @Test
    fun failedRefreshKeepsLastGoodDataAndRespectsCancellation() = runTest {
        val cache = CinemaCache()
        cache.discover(history, "pt", 0, source) {}
        val offline = object : CinemaSource by source {
            override suspend fun franchise(id: Int, language: String, now: Long): Franchise = error("offline")
        }
        assertTrue(cache.discover(history, "pt", 90_000_000L, offline) {})
        assertTrue(cache.progress(history, today).single().qualifiesForPlatinum)
        val cancelled = object : CinemaSource by source {
            override suspend fun membership(id: String, now: Long): Membership = throw CancellationException()
        }
        assertFailsWith<CancellationException> { cache.discover(setOf("9"), "pt", 0, cancelled) {} }
    }
}
