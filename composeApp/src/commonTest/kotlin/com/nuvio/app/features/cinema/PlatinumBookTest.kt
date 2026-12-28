package com.nuvio.app.features.cinema

import com.nuvio.app.core.time.EpisodeReleaseDatePlatform
import com.nuvio.app.features.watched.WatchedItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlatinumBookTest {
    private val disk = mutableMapOf<Int, String>()
    private val today = "2026-01-01"
    private val original = listOf(CinemaFilm(1, "One", "2019-01-01"), CinemaFilm(2, "Two", "2020-01-01"))
    private val sequel = CinemaFilm(3, "Three", "2027-01-01")
    private val cache = CinemaCache(
        mutableMapOf("tt01" to Membership(1, 10, 0), "2" to Membership(2, 10, 0)),
        mutableMapOf(10 to Franchise("Collection", original + sequel, "en", 0)),
    )
    private val times = mapOf("tt01" to 1_600_000_000_000L, "2" to 1_700_000_000_000L)
    private fun snapshot(profile: Int = 1, history: Map<String, Long> = times, date: String = today): FranchiseProgress {
        val book = PlatinumBook(profile, disk::get)
        val result = book.applyTo(cache.progress(history.keys, date), history, cache, date).single()
        book.saveIfChanged { id, data -> disk[id] = data }
        return result
    }

    @Test
    fun restoredAwardSurvivesReleaseRewatchAndCompletionWithoutChangingOriginalDate() {
        val first = snapshot()
        val award = requireNotNull(first.platinum)
        assertEquals(EpisodeReleaseDatePlatform.localIsoDateAtEpochMs(times.getValue("2")), award.date)
        assertEquals(setOf(1, 2), award.filmIds)
        val saved = disk.getValue(1)
        val expanded = snapshot(date = "2027-01-01")
        assertEquals(award, expanded.platinum)
        assertTrue(expanded.hasNewChapters)
        assertEquals(CinemaShelf.Platinum, expanded.shelf())
        assertFalse(expanded.qualifiesForPlatinum)
        assertEquals(2f / 3, expanded.fraction)
        val all = snapshot(history = times + ("3" to 1_810_000_000_000L) + ("2" to 1_820_000_000_000L), date = "2028-01-01")
        assertFalse(all.hasNewChapters)
        assertEquals(award, all.platinum)
        assertEquals(saved, disk.getValue(1))
    }

    @Test
    fun profilesAreIndependentAndOnlyOriginalUnmarksHideTheTrophy() {
        val first = snapshot()
        assertNull(snapshot(2, date = "2027-01-01").platinum)
        assertFalse(2 in disk)
        val other = snapshot(2, times + ("3" to 1_810_000_000_000L), "2028-01-01")
        assertEquals(3, other.platinum?.filmIds?.size)
        assertNull(snapshot(history = times - "2").platinum)
        assertEquals(first.platinum, snapshot(date = "2028-01-01").platinum)
        assertNull(snapshot(2, date = "2028-01-01").platinum)
    }

    @Test
    fun missingDateUsesRegistrationDayAndSingleReleaseDoesNotEarnAnything() {
        assertFalse(snapshot(date = "2019-06-01").hasPlatinum)
        assertTrue(disk.isEmpty())
        val award = requireNotNull(snapshot(history = times + ("2" to 0L)).platinum)
        assertTrue(award.registrationDateOnly)
        assertEquals(today, award.date)
        assertEquals(award, snapshot().platinum)
    }

    @Test
    fun duplicateAliasesUseEarliestKnownViewingForEachFilm() {
        val history = cinemaHistory(listOf(
            WatchedItem("tmdb:1", "movie", "One", markedAtEpochMs = 1_750_000_000_000L),
            WatchedItem("tt01", "movie", "One", markedAtEpochMs = times.getValue("tt01")),
            WatchedItem("tmdb:2", "movie", "Two", markedAtEpochMs = 1_740_000_000_000L),
            WatchedItem("2", "film", "Two", markedAtEpochMs = times.getValue("2")),
        ))
        assertEquals(EpisodeReleaseDatePlatform.localIsoDateAtEpochMs(times.getValue("2")), snapshot(history = history).platinum?.date)
    }

    @Test
    fun failedSaveCanRetryAndUnchangedSnapshotsDoNotRewrite() {
        val book = PlatinumBook(1, disk::get)
        val progress = cache.progress(times.keys, today)
        book.applyTo(progress, times, cache, today)
        assertFailsWith<IllegalStateException> { book.saveIfChanged { _, _ -> error("disk unavailable") } }
        book.saveIfChanged { id, data -> disk[id] = data }
        assertTrue(1 in disk)
        book.applyTo(progress, times, cache, today)
        book.saveIfChanged { _, _ -> error("unexpected write") }
    }
}
