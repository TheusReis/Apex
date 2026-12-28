package com.nuvio.app.features.cinema

import com.nuvio.app.core.time.EpisodeReleaseDatePlatform
import com.nuvio.app.features.watched.WatchedItem
import kotlin.test.*

class FilmCompletionsTest {
    private fun mark(id: String, day: Int, type: String = "movie") =
        WatchedItem(id, type, "Same title", markedAtEpochMs = requireNotNull(
            EpisodeReleaseDatePlatform.localDateTimeToEpochMs("2025-05-${day.toString().padStart(2, '0')}T12:00:00")
        ))

    @Test
    fun countsStandaloneAndCollectionMoviesOnceAndExcludesEpisodes() {
        val cache = CinemaCache(movies = mutableMapOf(
            "tt123" to Membership(22, null, 0), "tt456" to Membership(33, 50, 0)))
        val marks = listOf(mark("imdb:tt123", 1), mark("tmdb:movie:22", 3), mark("tt123", 2),
            mark("tt456", 4, "film"), mark("addon:xyz", 5), mark("tt123", 4, "series"),
            mark("tt789", 1).copy(episode = 1, season = 1), mark(" ", 1))
        val result = cache.completions(movieHistory(marks), "2025-06-01")
        assertEquals(3, result.count)
        assertEquals(FilmSeal("2025-05-01"), result.find("movie", "22"))
        assertEquals(result.find("film", "tt123"), result.find("movie", "tmdb:22"))
        assertEquals(FilmSeal("2025-05-04"), result.find("movie", "tmdb:33"))
        assertEquals(FilmSeal("2025-05-05"), result.find("movie", "addon:xyz"))
        assertNull(result.find("series", "tt123"))
        assertNull(result.find("movie", "tt789"))
        assertNull(cache.completions(emptyMap(), "2025-06-01").find("movie", "tt123"))
    }

    @Test
    fun reconstructsMilestonesFromUnorderedHistoryAndRespondsToUnmark() {
        val cache = CinemaCache()
        val marks = (10 downTo 1).map { mark("tt$it", it) }
        val history = movieHistory(marks)
        val ledger = cache.completions(history, "2025-06-01")
        assertEquals(mapOf(5 to "2025-05-05", 10 to "2025-05-10"), ledger.milestoneDates())
        assertEquals(mapOf(5 to "2025-05-06"), cache.completions(history - "tt1", "2025-06-01").milestoneDates())
        val unknown = cache.completions(history + ("tt1" to 0L), "2025-06-01")
        assertEquals(FilmSeal(null), unknown.find("movie", "tt1"))
        assertEquals(mapOf<Int, String?>(5 to null, 10 to null), unknown.milestoneDates())
        assertEquals(FilmSeal(null), cache.completions(history, "2025-05-05").find("movie", "tt10"))
    }
}
