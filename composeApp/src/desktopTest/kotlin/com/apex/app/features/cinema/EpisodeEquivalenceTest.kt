package com.apex.app.features.cinema

import com.apex.app.features.details.MetaDetails
import com.apex.app.features.details.MetaVideo
import com.apex.app.verifiedCinema
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.*

class EpisodeEquivalenceTest {
    private val old = episodeCode(1, 12)!!
    private val aired = episodeCode(2, 19)!!
    private val pilot = episodeCode(1, 1)!!
    private val key = "series|tt0273855"
    private val show = CinemaSeries("series", "tt0273855", "Show")
    private fun film(id: Int) = CinemaFilm(id, "Same title", "2001-01-01")

    @Test fun eitherPositionCountsOnceAndKeepsTheOriginalDate() {
        for (catalog in listOf(listOf(old, aired), listOf(old), listOf(aired))) {
            for (positions in listOf(listOf(old), listOf(aired), listOf(old, aired))) {
                val cache = CinemaCache()
                cache.franchises[seriesId(key)] = Franchise("Show", (catalog + pilot).map(::film), "pt", 0, series = show)
                val history = (positions + pilot).associate { "$key|$it" to 1735732800000L }
                val progress = cache.progress(history.keys, "2025-02-01")
                val item = PlatinumBook(1) { null }.applyTo(progress, history, cache, "2025-02-01").single()
                assertEquals(2, item.total)
                assertTrue(item.qualifiesForPlatinum)
                assertFalse(item.platinum!!.registrationDateOnly)
                assertEquals(catalog.size - 1, item.alternateEpisodes.size)
                assertEquals(positions.size + 1, history.size)
            }
        }
    }

    @Test fun otherShowsNeedIdentityAndRetainRetiredPositionsAfterRefresh() {
        fun catalog(vararg videos: MetaVideo) = MetaDetails("tt9", "series", "Show", videos = videos.toList())
            .episodeCollection("series|tt9", "pt", 0)!!
        val a = MetaVideo("a", "Pilot", "2001-01-01", season = 1, episode = 12, imdbId = "tt42")
        val b = a.copy(id = "b", season = 2, episode = 19)
        val progress = FranchiseProgress(-1, "Show", emptyList(), emptyList(), series = show.copy(id = "tt9"))
        assertEquals(2, progress.withEpisodeCredit(catalog(a, b.copy(imdbId = "tt43")).films, setOf(old)).total)
        assertEquals(1, progress.withEpisodeCredit(catalog(a, b).films, setOf(aired)).total)
        val refreshed = catalog(b).rememberPositions(catalog(a))
        val moved = progress.withEpisodeCredit(refreshed.films, setOf(old), refreshed.previousEpisodes)
        assertEquals(aired, moved.watched.single().id)
        assertEquals(old, moved.creditedBy[aired])
    }

    @Test fun missingIdsRequireMatchingDescriptionRuntimeTitleAndDate() {
        val video = MetaVideo("a", "Pilot", "2001-01-01", runtime = 22, overview = "A full episode synopsis. ".repeat(4))
        val identity = assertNotNull(video.episodeIdentity("tt9", null))
        assertEquals(identity, video.copy(id = "b").episodeIdentity("tt9", null))
        assertNotEquals(identity, video.copy(runtime = 23).episodeIdentity("tt9", null))
        assertNull(video.copy(overview = null).episodeIdentity("tt9", null))
        assertNull(video.copy(overview = null, imdbId = "tt9").episodeIdentity("tt9", null))
    }

    @Test fun verifiedCreditDoesNotCreateAnotherVerifiedWatch() {
        val data = Json.parseToJsonElement("""{"verified":["tv:2692:2:19"],"collections":[
            {"id":"series:tmdb:2692","name":"Show","imdb":"tt0273855","level":1,"parts":[
            {"key":"tv:2692:1:12","id":5,"season":1,"episode":12},
            {"key":"tv:2692:2:19","id":6,"season":2,"episode":19}]}]}""").jsonObject
        val snapshot = verifiedCinema(data, 1, "test")
        val item = snapshot.cinema.collections.single()
        assertEquals(aired, item.watched.single().id)
        assertEquals(old, item.alternateEpisodes.single().id)
        assertTrue(item.remaining.isEmpty())
        assertEquals(1, item.total)
    }
}
