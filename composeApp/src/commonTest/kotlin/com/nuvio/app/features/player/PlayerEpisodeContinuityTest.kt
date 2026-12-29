package com.nuvio.app.features.player

import com.nuvio.app.features.details.MetaVideo
import com.nuvio.app.features.player.skip.PlayerNextEpisodeRules
import com.nuvio.app.features.player.skip.PlayerNextEpisodeRules.Availability
import com.nuvio.app.features.watchprogress.WatchProgressEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlayerEpisodeContinuityTest {
    private val rules = PlayerNextEpisodeRules
    private val current = MetaVideo("one", "Pilot", season = 1, episode = 1)

    @Test
    fun completedProgressNeverResumesInCredits() {
        val entry = WatchProgressEntry(
            contentType = "series", parentMetaId = "series", parentMetaType = "series",
            videoId = "one", title = "Pilot", seasonNumber = 1, episodeNumber = 1,
            lastPositionMs = 600_000L, durationMs = 1_200_000L, lastUpdatedEpochMs = 1L,
        )
        assertEquals(EpisodeResume(600_000L, null), entry.episodeResume())
        assertEquals(EpisodeResume(0L, 0.5f), entry.copy(lastPositionMs = 0L, progressPercent = 50f).episodeResume())
        assertEquals(EpisodeResume(0L, null), entry.copy(lastPositionMs = 1_180_000L).episodeResume())
        assertEquals(EpisodeResume(0L, null), entry.copy(progressPercent = 100f).episodeResume())
        assertEquals(EpisodeResume(0L, null), entry.copy(isCompleted = true).episodeResume())
    }

    @Test
    fun duplicatesNeverLoopAndSeasonChangesStillWork() {
        val alternate = current.copy(id = "alternate")
        val next = current.copy(id = "next", season = 2)
        val videos = listOf(next, current, alternate)
        assertEquals(next, rules.resolveNextEpisode(videos, 1, 1))
        assertNull(rules.resolveNextEpisode(videos, 2, 1))
        assertNull(rules.resolveNextEpisode(videos, 3, 1))
    }

    @Test
    fun unavailableEpisodeIsNotSkippedOrPlayed() {
        val missing = current.copy(id = "two", episode = 2, available = false)
        val later = current.copy(id = "three", episode = 3)
        assertEquals(missing, rules.resolveNextEpisode(listOf(current, later, missing), 1, 1))
        assertEquals(Availability.UNAVAILABLE, rules.availability(missing))
        assertEquals(Availability.PLAYABLE, rules.availability(current))
    }

    @Test
    fun releaseTimeRespectsProviderOffset() {
        val upcoming = current.copy(released = "2025-01-01T00:00:00-03:00")
        val premiere = 1_735_700_400_000L
        assertEquals(Availability.UPCOMING, rules.availability(upcoming, premiere - 1))
        assertEquals(Availability.PLAYABLE, rules.availability(upcoming, premiere))
    }

    @Test
    fun countdownRequiresActiveCreditsOrEndOfFile() {
        assertFalse(rules.canAdvanceFromCredits(false, true, false, false))
        assertFalse(rules.canAdvanceFromCredits(false, true, true, true))
        assertFalse(rules.canAdvanceFromCredits(false, false, true, false))
        assertTrue(rules.canAdvanceFromCredits(false, true, true, false))
        assertTrue(rules.canAdvanceFromCredits(true, false, false, false))
    }
}
