package com.nuvio.app.features.cinema

import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.MetaVideo
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.watched.WatchedItem
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class CinemaEpisodesTest {
    @Test
    fun collectionPlaybackUsesTheSelectedVideo() = runTest {
        val launches = mutableListOf<String>()
        val play: com.nuvio.app.ContentPlayAction = { type, video, parent, _, _, _, _, _, season, number, _, _, _, _ ->
            launches.add("$type|$video|$parent|$season|$number")
        }
        playCollectionItem(CinemaFilm(42, "Movie", null), null, play) { _, _ -> "tt42" }
        val show = CinemaSeries("series", "tt123", "Show")
        val episode = CinemaFilm(episodeCode(2, 7)!!, "Episode", null)
        playCollectionItem(episode, show, play)
        playCollectionItem(episode.copy(videoId = "provider-id"), show, play)
        assertEquals(listOf("movie|tt42|tt42|null|null", "series|tt123:2:7|tt123|2|7",
            "series|provider-id|tt123|2|7"), launches)
    }

    private val today = "2025-02-01"
    private fun mark(id: String, type: String, n: Int) = WatchedItem(id, type, id, season = 1, episode = n, markedAtEpochMs = 100)
    private val videos = listOf(
        MetaVideo("special", "Special", "2024-01-01", season = 0, episode = 1),
        MetaVideo("1", "Pilot", "2025-01-01T00:00:00Z", season = 1, episode = 1),
        MetaVideo("2", "Finale", "2025-01-02", season = 1, episode = 2),
        MetaVideo("3", "New season", "2026-01-01", season = 2, episode = 1),
    )

    @Test
    fun episodeHistoryIsScopedByShowAndKeepsAwardsAfterNewSeasons() = runTest {
        val history = cinemaHistory(listOf(mark("tt1","series",1), mark("tt1","series",2),
            mark("kitsu:1","anime",1), mark("tt2","cartoon",2), mark("tt1","series",2)))
        val cache = CinemaCache()
        var calls = 0
        val source = object : CinemaSource {
            override suspend fun membership(id: String, now: Long): Membership? = fail()
            override suspend fun franchise(id: Int, language: String, now: Long): Franchise? = fail()
            override suspend fun series(key: String, language: String, now: Long): Franchise? {
                calls++
                return MetaDetails(key,"series",key,videos = videos).episodeCollection(key,language,now)
            }
        }
        repeat(2) { assertFalse(cache.discover(history.keys,"pt",1,source) {}) }
        assertEquals(3,calls)
        val items = cache.progress(history.keys,today)
        assertEquals(listOf(2,1,1),items.map { it.watched.size })
        assertTrue(items.all { it.total == 2 })
        assertEquals("1",items.last().remaining.single().videoId)
        val book = PlatinumBook(1) { null }
        val awarded = book.applyTo(items,history,cache,today)
        assertEquals(1,awarded.count { it.hasPlatinum })
        val later = book.applyTo(cache.progress(history.keys,"2026-01-02"), history,cache,"2026-01-02")
        assertTrue(later.first().hasNewChapters)
        assertEquals(awarded.first().platinum,later.first().platinum)
        assertEquals("3",later.first().remaining.single().videoId)
    }

    @Test
    fun recommendationsPreferFamiliarGenresWithoutRepeatingWatchedTitles() {
        val watched = listOf(mark("tt1","series",1))
        val first = MetaPreview("tt1","series","One", genres = listOf("Drama"))
        val second = MetaPreview("tt2","movie","Two")
        val third = first.copy(id = "tt3", name = "Three")
        val catalog = listOf(first,second,third,third,first.copy(id = "tt4", rawReleaseDate = "2029-01-01"))
        assertEquals(listOf(third,second),suggestions(catalog,watched,emptyList(),today))
    }
}
