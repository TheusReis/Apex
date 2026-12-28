package com.nuvio.app.features.cinema

import kotlin.test.*

class MedalRankTest {
    private val films = (1..10).map { CinemaFilm(it, "Film", null) }
    private fun saga(n: Int) = FranchiseProgress(1241, "Harry Potter", films.take(n), films.drop(n))

    @Test
    fun ranksDependOnWatchedFilmsWithoutRequiringCompletion() {
        val expected = listOf(null, null, MedalRank.Silver, MedalRank.Silver, MedalRank.Gold,
            MedalRank.Sapphire, MedalRank.Sapphire, MedalRank.Diamond, MedalRank.Diamond, MedalRank.Master, MedalRank.Imperial)
        expected.forEachIndexed { n, rank -> assertEquals(rank, saga(n).medalRank) }
        assertFalse(saga(2).hasPlatinum)
        assertTrue(saga(10).hasPlatinum)
    }

    @Test
    fun imperialNeedsAtLeastEightAndEveryUnit() {
        val caps = listOf(null, null, MedalRank.Silver, MedalRank.Gold, MedalRank.Sapphire,
            MedalRank.Diamond, MedalRank.Master, MedalRank.Master, MedalRank.Imperial)
        caps.forEachIndexed { size, cap -> assertEquals(cap, MedalProgress(size, size).rank) }
        for (total in 8..100) {
            assertNotEquals(MedalRank.Imperial, MedalProgress(total - 1, total).rank)
            assertEquals(MedalRank.Imperial, MedalProgress(total, total).rank)
        }
        assertEquals(listOf(4, 8, 12, 16, 20, 24), MedalRank.entries.map { MedalProgress(0, 24).threshold(it) })
        assertEquals(listOf(2, 3, 4, 5, 6, 8), MedalRank.entries.map { MedalProgress(0, 8).threshold(it) })
        val expanded = saga(8).copy(platinum = Platinum("2026-01-01", (1..8).toSet()))
        assertTrue(expanded.hasPlatinum)
        assertEquals(MedalRank.Diamond, expanded.medalRank)
    }

    @Test
    fun ninthReleaseSuspendsImperialUntilCaughtUpEvenAfterRestart() {
        var stored: String? = null
        fun read(n: Int, available: Int): FranchiseProgress {
            val book = PlatinumBook(1) { stored }
            val item = saga(n).copy(remaining = films.subList(n, available))
            val result = book.applyTo(listOf(item), emptyMap(), CinemaCache(), "2026-01-01").single()
            book.saveIfChanged { _, data -> stored = data }
            return result
        }
        assertEquals(MedalRank.Gold, read(3, 3).medalRank)
        assertEquals(MedalRank.Imperial, read(8, 8).medalRank)
        assertEquals(MedalRank.Master, read(8, 9).medalRank)
        assertEquals(MedalRank.Diamond, read(8, 10).medalRank)
        assertEquals(MedalRank.Master, read(9, 10).medalRank)
        assertEquals(MedalRank.Imperial, read(10, 10).medalRank)
    }

    @Test
    fun aSeasonRequiresEveryReleasedEpisode() {
        val episodes = (1..8).flatMap { season ->
            (1..10).map { CinemaFilm(episodeCode(season, it)!!, "Episode", null) }
        }
        fun show(n: Int) = FranchiseProgress(-1, "Series", episodes.take(n), episodes.drop(n),
            series = CinemaSeries("series", "tt123", "Series"))
        assertNull(show(9).medalRank)
        assertNull(show(10).medalRank)
        assertEquals(MedalRank.Silver, show(29).medalRank)
        assertEquals(MedalRank.Gold, show(30).medalRank)
        assertEquals(MedalRank.Imperial, show(80).medalRank)
    }

    @Test
    fun multipleSeasonReleasesCanDropSeveralRanksDespiteAnOldPlatinum() {
        val seasons = (1..24).map { CinemaFilm(episodeCode(it, 1)!!, "Episode", null) }
        val watched = seasons.take(8)
        val show = FranchiseProgress(-1, "Series", watched, emptyList(),
            platinum = Platinum("2026-01-01", watched.map { it.id }.toSet()),
            series = CinemaSeries("series", "tt123", "Series"))
        assertEquals(MedalRank.Imperial, show.medalRank)
        assertEquals(MedalRank.Master, show.copy(remaining = seasons.subList(8, 9)).medalRank)
        assertEquals(MedalRank.Gold, show.copy(remaining = seasons.drop(8)).medalRank)
        assertEquals(MedalRank.Imperial, show.copy(watched = seasons).medalRank)
    }

    @Test
    fun secondFilmCelebratesOnceWithoutPlatinum() {
        val queue = PlatinumCelebrations()
        val history = mapOf("2" to 100L)
        fun refresh() = queue.update(1, history, CinemaCache(), listOf(saga(2)), emptySet())
        refresh()
        assertTrue(queue.notices.value.isEmpty())
        queue.record(1, history)
        refresh()
        val notice = queue.notices.value.single()
        assertEquals(1241, notice.collection)
        queue.dismiss(notice)
        refresh()
        assertTrue(queue.notices.value.isEmpty())
    }
}
