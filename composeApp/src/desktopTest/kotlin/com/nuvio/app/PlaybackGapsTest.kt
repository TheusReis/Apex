package com.nuvio.app

import kotlin.test.*
import kotlinx.serialization.json.*

class PlaybackGapsTest {
    @Test fun reportsOnlyUnverifiedIntervalsForMatchingEpisode() {
        val input = Json.parseToJsonElement("""{"aliases":{"tt123":"tv:1"},"gaps":{
            "tv:1:1:3":{"duration":1380,"ranges":[[301,495],[1296,1380]]},
            "movie:1":{"duration":120,"ranges":[[30,120]]}
        }}""").jsonObject
        val data = verifiedCinema(input, 1, "test")
        assertNull(data.gapsFor("tt123", null, 1, 2))
        assertEquals(78, data.gapsFor("tmdb:1")?.remaining)
        val gaps = assertNotNull(data.gapsFor("tt123", null, 1, 3))
        assertEquals(1102, gaps.recorded)
        assertEquals("02:20", gapTime(gaps.remaining))
        assertEquals("05:01", gapTime(gaps.ranges.first().start))
        assertEquals("08:15", gapTime(gaps.ranges.first().endExclusive))
        assertEquals("1:01:01", gapTime(3661))
        val after = gaps.record(listOf(350..400, 360..420))
        assertEquals(70, after.remaining)
        assertEquals(listOf(PlaybackGap(301,350), PlaybackGap(420,495), PlaybackGap(1296,1380)), after.ranges)
        assertNull(data.copy(verified = setOf("tv:1:1:3")).gapsFor("tt123", null, 1, 3))
    }

    @Test fun rejectsMalformedRanges() {
        val input = Json.parseToJsonElement("""{"gaps":{"movie:2":{"duration":100,"ranges":[[50,110]]}}}""").jsonObject
        assertTrue(input.playbackGaps().isEmpty())
    }
}
