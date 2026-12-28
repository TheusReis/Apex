package com.nuvio.app

import com.nuvio.app.features.party.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import kotlin.test.*

class ApexSessionTest {
    private val movie = PartyMedia("movie", "tt1", "movie", title = "Primeiro")
    private val next = movie.copy(metaId = "tt2", title = "Segundo")
    private val room = ActiveParty("room", "ABC123", "guest", "host",
        listOf(PartyMember("guest", "G"), PartyMember("host", "H")), emptyMap(), movie, 8, true)

    @Test fun newPlayerPublishesOnlyLoadedHostTitle() {
        val host = room.copy(memberId = "host")
        assertTrue(PartySync.shouldPublishTitle(host, next.key, true))
        assertFalse(PartySync.shouldPublishTitle(host, next.key, false))
        assertFalse(PartySync.shouldPublishTitle(host, movie.key, true))
        assertFalse(PartySync.shouldPublishTitle(room, next.key, true))
    }

    @Test fun lateJoinNeverOpensPreviousMovieDuringTransition() {
        val changing = room.copy(presence = mapOf("host" to PartyPresence("host", PartyMemberStatus.Ready, next.key)))
        val play = PartyPlayback(2, "host", false, 5_000, at = 1_000, mediaKey = next.key)
        assertNull(PartySync.watchTarget(changing, room.id))
        assertFalse(PartySync.playingElsewhere(changing, play))
        val ready = changing.copy(media = next)
        assertEquals(next, PartySync.watchTarget(ready, room.id))
        assertNull(PartySync.watchTarget(ready, "other"))
        assertTrue(PartySync.playingElsewhere(ready, play))
        assertFalse(PartySync.playingElsewhere(ready, play.copy(paused = true)))
        assertFalse(PartySync.playingElsewhere(ready.copy(connected = false), play))
        assertEquals(7500L, PartySync.expectedPositionMs(play, 3500))
    }

    @Test fun presenceCarriesOnlyAnAvatarReference() {
        val ref = "noto:1f525"
        val status = PartyPresence("host", avatarRef = ref)
        assertEquals(status, Json.decodeFromString(PartyPresence.serializer(), Json.encodeToString(PartyPresence.serializer(), status)))
        assertNotNull(SocialProfileAvatar(ref).photo(emptyList()))
        assertNull(SocialProfileAvatar("https://example.com/image").photo(emptyList()))
        assertNull(Json.decodeFromString(PartyPresence.serializer(), """{"member_id":"host"}""").avatarRef)
    }

    @Test fun watchingUpdatesProgressivelyWithBoundedConcurrency() = runTest {
        var active = 0
        var peak = 0
        val done = mutableListOf<String>()
        refreshWatching((1..10).map { SocialPerson(it.toString(), "", "") }, { slug ->
            active++
            peak = maxOf(active, peak)
            delay(if (slug == "1") 1000 else 100)
            active--
            if (slug == "3") error("Unavailable")
            JsonNull
        }) { slug, event -> assertNull(event); done.add(slug) }
        assertEquals(3, peak)
        assertEquals(9, done.size)
        assertEquals("1", done.last())
    }
}
