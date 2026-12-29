package com.nuvio.app.features.party

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource

class PartySyncTest {
    @Test fun reactionsAreLimitedToCurrentMembersAndMedia() {
        val room = party("a", "a", listOf("a", "b"))
        val gate = ReactionGate()
        val key = room.media.key
        assertFalse(gate.accept(room, "other", key, "😂", 0))
        assertFalse(gate.accept(room, "b", "previous", "😂", 0))
        assertFalse(gate.accept(room, "b", key, "anything", 0))
        assertTrue(gate.accept(room, "b", key, "😂", 0))
        assertFalse(gate.accept(room, "b", key, "👏", 1499))
        assertTrue(gate.accept(room, "b", key, "👏", 1500))
        assertFalse(gate.accept(room.copy(connected = false), "b", key, "👏", 3000))
    }

    @Test fun onlyTransientJoinFailuresRetry() {
        assertEquals(setOf(PartyError.Network, PartyError.Unavailable, PartyError.RateLimited),
            PartyError.entries.filter(::shouldRetryPartyJoin).toSet())
        assertFalse(shouldRetryPartyJoin(null))
    }
    @Test fun seekWaitsForTheCurrentPositionAndNotLateJoiners() {
        val host = party("a", "a", listOf("a", "b"))
        val key = host.media.key
        val ready = PartyPresence("a", PartyMemberStatus.Ready, key, readySeq = 9)
        val other = ready.copy(memberId = "b", readySeq = 8)
        val before = host.copy(presence = mapOf("a" to ready, "b" to other))
        val members = PartySync.viewers(before, changingTitle = false)
        assertEquals(setOf("b"), members)
        val wait = playback(seq = 9, waiting = true, paused = true).copy(mediaKey = key)
        val during = before.copy(syncViewers = members, presence = before.presence +
            ("c" to PartyPresence("c", PartyMemberStatus.Loading, key)))
        assertEquals(listOf("b"), PartySync.pendingViewers(during, wait))
        assertEquals("Sincronizando…", during.viewerLabel("b", wait))
        assertEquals("Pronto", during.viewerLabel("a", wait))
        assertEquals("Carregando…", during.viewerLabel("c", wait))
        assertEquals(null, PartySync.readySequence(wait, key, 10_000, false, true))
        assertEquals(null, PartySync.readySequence(wait, key, 40_000, false, false))
        assertEquals(null, PartySync.readySequence(wait, key, 10_000, true, false))
        assertEquals(null, PartySync.readySequence(wait, "wrong", 10_000, false, false))
        val ack = PartySync.readySequence(wait, key, 10_000, false, false)
        assertEquals(9L, ack)
        assertTrue(PartySync.pendingViewers(during.copy(presence = during.presence +
            ("b" to other.copy(readySeq = ack))), wait).isEmpty())
        assertTrue(PartySync.pendingViewers(during.copy(presence = during.presence - "b"), wait).isEmpty())
    }

    @Test fun newTitleWaitsForViewerAtEndButNotSomeoneInTheCatalog() {
        val host = party("a", "a", listOf("a", "b", "c"))
        val finished = host.copy(presence = mapOf(
            "b" to PartyPresence("b", PartyMemberStatus.Browsing, host.media.key),
            "c" to PartyPresence("c", PartyMemberStatus.Browsing, null)))
        assertTrue(PartySync.viewers(finished, changingTitle = false).isEmpty())
        assertEquals(setOf("b"), PartySync.viewers(finished, changingTitle = true))
        assertTrue(PartySync.viewers(finished.copy(memberId = "c"), changingTitle = true).isEmpty())
        val next = finished.copy(media = PartyMedia("series", "tt2", "series", season = 1, episode = 2),
            syncViewers = setOf("b"), presence = finished.presence +
                ("a" to PartyPresence("a", PartyMemberStatus.Ready, "old", readySeq = 3)))
        val wait = playback(seq = 3, waiting = true, paused = true).copy(mediaKey = next.media.key)
        assertEquals(setOf("a", "b"), PartySync.pendingViewers(next, wait).toSet())
    }

    @Test fun guestWaitsAtEndOrWhileHostBrowsesThenFollowsNewTitle() {
        val active = party("b", "a", listOf("a", "b"))
        val browsing = active.copy(presence = mapOf("a" to PartyPresence("a", PartyMemberStatus.Browsing)))
        val key = active.media.key
        assertEquals(GuestPlayback.Watching, active.guestPlayback("p", key, false))
        assertEquals(GuestPlayback.Waiting, active.guestPlayback("p", key, true))
        assertEquals(GuestPlayback.Waiting, browsing.guestPlayback("p", key, false))
        val episode = PartyMedia("series", "tt2", "series", season = 1, episode = 2)
        assertEquals(GuestPlayback.SwitchTitle, active.copy(media = episode).guestPlayback("p", key, true))
        assertEquals(GuestPlayback.SwitchTitle, active.copy(media = episode.copy(episode = 3))
            .guestPlayback("p", episode.key, true))
    }

    @Test fun onlyFollowingGuestClosesWhenStreamEnds() {
        val active = party("b", "a", listOf("a", "b"))
        val key = active.media.key
        assertEquals(GuestPlayback.Independent, active.guestPlayback(null, key, true))
        assertEquals(GuestPlayback.Independent, active.copy(memberId = "a").guestPlayback("p", key, true))
        assertEquals(GuestPlayback.Watching, active.copy(connected = false).guestPlayback("p", key, false))
        assertEquals(GuestPlayback.Close, active.guestPlayback("old", key, false))
        assertEquals(GuestPlayback.Close, (null as ActiveParty?).guestPlayback("p", key, true))
    }

    @Test fun slowViewerMustAcknowledgeEachSeekAndTitleBeforeResuming() {
        var room = party("a", "a", listOf("a", "b"))
        val first = PartyMedia("series", "tt2", "series", season = 1, episode = 1)
        room = room.copy(media = first, presence = room.presence.mapValues { (_, p) ->
            p.copy(mediaKey = first.key)
        })
        val joined = playback(positionMs = 600_000).copy(mediaKey = first.key)
        assertEquals(602_000L, PartySync.expectedPositionMs(joined, 1_002_000))
        fun transition(seq: Long, media: PartyMedia, position: Long) {
            val key = media.key
            val viewers = PartySync.viewers(room, changingTitle = key != room.media.key)
            assertEquals(setOf("b"), viewers)
            val wait = playback(seq, paused = true, positionMs = position, waiting = true).copy(mediaKey = key)
            val host = PartyPresence("a", PartyMemberStatus.Ready, key, readySeq = seq)
            room = room.copy(media = media, syncViewers = viewers, presence = room.presence + ("a" to host))
            assertEquals(listOf("b"), PartySync.pendingViewers(room, wait))
            assertEquals(position, PartySync.expectedPositionMs(wait, 1_010_000))
            assertEquals(null, PartySync.readySequence(wait, key, position, playing = false, loading = true))
            val peer = host.copy(memberId = "b", readySeq = seq - 1)
            room = room.copy(presence = room.presence + ("b" to peer))
            assertEquals(listOf("b"), PartySync.pendingViewers(room, wait))
            val ack = PartySync.readySequence(wait, key, position, playing = false, loading = false)
            room = room.copy(presence = room.presence + ("b" to peer.copy(readySeq = ack)))
            assertTrue(PartySync.pendingViewers(room, wait).isEmpty())
            val resumed = wait.copy(paused = false, waiting = false, at = 1_010_000)
            assertEquals(position + 2_000, PartySync.expectedPositionMs(resumed, 1_012_000))
        }
        transition(2, first, 480_000)
        transition(3, first, 120_000)
        transition(4, first.copy(episode = 2), 0)
        transition(5, PartyMedia("movie", "tt3", "movie"), 0)
    }

    private fun playback(
        seq: Long = 1,
        paused: Boolean = false,
        positionMs: Long = 10_000,
        rate: Float = 1f,
        at: Long = 1_000_000,
        memberId: String = "a",
        waiting: Boolean = false,
    ) = PartyPlayback(
        seq = seq,
        memberId = memberId,
        paused = paused,
        positionMs = positionMs,
        rate = rate,
        at = at,
        waiting = waiting,
    )

    @Test
    fun playingTimelineAdvancesWithRate() {
        val state = playback(rate = 1.5f)
        assertEquals(10_000 + 3_000, PartySync.expectedPositionMs(state, nowMs = 1_002_000))
    }

    @Test
    fun pausedTimelineStaysPut() {
        val state = playback(paused = true)
        assertEquals(10_000, PartySync.expectedPositionMs(state, nowMs = 1_500_000))
    }

    @Test
    fun expectedPositionIsClampedToDuration() {
        val state = playback(positionMs = 99_000)
        assertEquals(100_000, PartySync.expectedPositionMs(state, nowMs = 1_010_000, durationMs = 100_000))
    }

    @Test
    fun clockSkewBeforeAnchorDoesNotRewind() {
        val state = playback()
        assertEquals(10_000, PartySync.expectedPositionMs(state, nowMs = 999_000))
    }

    @Test
    fun higherSequenceWins() {
        assertTrue(PartySync.isNewer(playback(seq = 3), playback(seq = 2)))
        assertFalse(PartySync.isNewer(playback(seq = 2), playback(seq = 3)))
        assertTrue(PartySync.isNewer(playback(seq = 1), null))
    }

    @Test
    fun sameSequenceTieBreaksOnMemberSoEveryoneAgrees() {
        val first = playback(seq = 4, memberId = "aaa")
        val second = playback(seq = 4, memberId = "bbb")
        assertTrue(PartySync.isNewer(second, first))
        assertFalse(PartySync.isNewer(first, second))
        assertFalse(PartySync.isNewer(first, first))
    }

    @Test
    fun smallDriftIsLeftAlone() {
        val result = PartySync.correction(10_200, 10_000, playback(), nudging = false)
        assertEquals(PartyCorrection.InSync, result)
    }

    @Test
    fun aheadOfTheRoomSlowsDown() {
        val result = PartySync.correction(10_600, 10_000, playback(), nudging = false)
        val nudge = assertIs<PartyCorrection.Nudge>(result)
        assertTrue(nudge.rate < 1f)
    }

    @Test
    fun behindTheRoomSpeedsUp() {
        val result = PartySync.correction(9_400, 10_000, playback(), nudging = false)
        val nudge = assertIs<PartyCorrection.Nudge>(result)
        assertTrue(nudge.rate > 1f)
    }

    @Test
    fun nudgingKeepsGoingUntilCloseEnough() {
        assertIs<PartyCorrection.Nudge>(PartySync.correction(10_150, 10_000, playback(), nudging = true))
        assertEquals(PartyCorrection.InSync, PartySync.correction(10_050, 10_000, playback(), nudging = true))
    }

    @Test
    fun largeDriftSeeks() {
        val result = PartySync.correction(4_000, 10_000, playback(), nudging = false)
        assertEquals(PartyCorrection.Seek(10_000), result)
    }

    @Test
    fun pausedRoomOnlySeeksWhenNoticeablyOff() {
        val paused = playback(paused = true)
        assertEquals(PartyCorrection.InSync, PartySync.correction(10_300, 10_000, paused, nudging = false))
        assertEquals(PartyCorrection.Seek(10_000), PartySync.correction(12_000, 10_000, paused, nudging = false))
    }

    @Test
    fun hostCoordinatesWhenOnline() {
        val party = party(memberId = "b", hostMemberId = "a", online = listOf("a", "b"))
        assertEquals("a", PartySync.coordinatorId(party))
    }

    @Test
    fun oldestOnlineMemberCoordinatesWhenHostIsAway() {
        val party = party(memberId = "c", hostMemberId = "a", online = listOf("b", "c"))
        assertEquals("b", PartySync.coordinatorId(party))
    }

    @Test
    fun hostOnlyKeepsCoordinationWithHostWhenHostIsAway() {
        val party = party(memberId = "c", hostMemberId = "a", online = listOf("b", "c")).copy(hostOnly = true)
        assertEquals("a", PartySync.coordinatorId(party))
    }

    @Test
    fun onlyHostControlsInHostOnlyParty() {
        val party = party(memberId = "b", hostMemberId = "a", online = listOf("a", "b"))
        assertTrue(party.canControl)
        assertFalse(party.copy(hostOnly = true).canControl)
        assertTrue(party.copy(hostOnly = true, memberId = "a").canControl)
    }

    @Test
    fun actionDetectsPauseAndResume() {
        val playing = playback(seq = 1, at = 1_000_000)
        val paused = playback(seq = 2, paused = true, positionMs = 12_000, at = 1_002_000)
        assertEquals(PartyAction.Paused, PartySync.actionOf(playing, paused))
        assertEquals(PartyAction.Resumed, PartySync.actionOf(paused, paused.copy(seq = 3, paused = false)))
    }

    @Test
    fun actionDetectsSeekButNotSmallDrift() {
        val playing = playback(seq = 1, positionMs = 10_000, at = 1_000_000)
        val drifted = playback(seq = 2, positionMs = 12_400, at = 1_002_000)
        val skipped = playback(seq = 2, positionMs = 22_000, at = 1_002_000)
        assertEquals(null, PartySync.actionOf(playing, drifted))
        assertEquals(PartyAction.Seeked, PartySync.actionOf(playing, skipped))
    }

    @Test
    fun actionDetectsSpeedChange() {
        val playing = playback(seq = 1, at = 1_000_000)
        assertEquals(PartyAction.Speed, PartySync.actionOf(playing, playback(seq = 2, rate = 1.5f, at = 1_000_500)))
    }

    @Test
    fun actionIgnoresWaitingAndFirstState() {
        val playing = playback(seq = 1, at = 1_000_000)
        val waiting = playback(seq = 2, paused = true, waiting = true, at = 1_000_500)
        assertEquals(null, PartySync.actionOf(null, playing))
        assertEquals(null, PartySync.actionOf(playing, waiting))
        assertEquals(null, PartySync.actionOf(waiting, playback(seq = 3, at = 1_001_000)))
    }

    @Test
    fun waitingIgnoresOtherTitlesAndSkippedMembers() {
        val media = PartyMedia(type = "movie", metaId = "tt1", metaType = "movie")
        val party = party(memberId = "a", hostMemberId = "a", online = emptyList()).copy(
            media = media,
            presence = mapOf(
                "a" to PartyPresence("a", PartyMemberStatus.Ready, media.key),
                "b" to PartyPresence("b", PartyMemberStatus.Buffering, media.key),
                "c" to PartyPresence("c", PartyMemberStatus.Loading, "movie|tt2||"),
                "d" to PartyPresence("d", PartyMemberStatus.Loading, media.key),
            ),
        )
        assertEquals(listOf("b", "d"), PartySync.waitingMemberIds(party, ignored = emptySet()))
        assertEquals(listOf("b"), PartySync.waitingMemberIds(party, ignored = setOf("d")))
    }

    @Test
    fun clockUsesTheFastestSample() {
        val time = TestTimeSource()
        val clock = PartyClock(timeSource = time, wallClockMs = { 0L })
        val slow = clock.mark()
        time += 400.milliseconds
        clock.addSample(serverMs = 5_000_000, sentAt = slow)
        assertEquals(5_000_200, clock.nowMs())

        val fast = clock.mark()
        time += 40.milliseconds
        clock.addSample(serverMs = 5_000_500, sentAt = fast)
        assertEquals(5_000_520, clock.nowMs())

        val slower = clock.mark()
        time += 900.milliseconds
        clock.addSample(serverMs = 9_999_999, sentAt = slower)
        assertEquals(5_001_420, clock.nowMs())
    }

    @Test
    fun clockFallsBackToWallTimeUntilSynced() {
        val clock = PartyClock(timeSource = TestTimeSource(), wallClockMs = { 42L })
        assertFalse(clock.isSynced)
        assertEquals(42L, clock.nowMs())
    }

    @Test
    fun codesAreNormalizedAndFormatted() {
        assertEquals("ABC234", normalizePartyCode(" abc-234 "))
        assertTrue(isValidPartyCode("abc 234"))
        assertFalse(isValidPartyCode("ABC10"))
        assertEquals("ABC 234", formatPartyCode("abc234"))
    }

    @Test
    fun mediaKeyIgnoresSourceDetails() {
        val first = PartyMedia(type = "series", metaId = "tt9", metaType = "series", season = 1, episode = 2, source = PartySource(infoHash = "x"))
        val second = first.copy(source = PartySource(infoHash = "y"), title = "Other")
        assertEquals(first.key, second.key)
        assertFalse(first.key == first.copy(episode = 3).key)
    }

    @Test
    fun rewindingFallsBehindTheParty() {
        assertEquals(OwnSeek.Behind(50_000), PartySync.ownSeek(50_000, partyPositionMs = 60_000, behind = false))
        assertEquals(OwnSeek.Behind(55_000), PartySync.ownSeek(55_000, partyPositionMs = 60_000, behind = true))
    }

    @Test
    fun reachingThePartyCatchesUp() {
        assertEquals(OwnSeek.CatchUp, PartySync.ownSeek(59_000, partyPositionMs = 60_000, behind = true))
        assertEquals(OwnSeek.CatchUp, PartySync.ownSeek(90_000, partyPositionMs = 60_000, behind = true))
    }

    @Test
    fun skippingAheadWhileInSyncIsBlocked() {
        assertEquals(OwnSeek.Blocked, PartySync.ownSeek(70_000, partyPositionMs = 60_000, behind = false))
    }

    @Test
    fun rejoinsOnlyWhilePlayingAndClose() {
        assertTrue(PartySync.shouldRejoin(1_500, playing = true))
        assertTrue(PartySync.shouldRejoin(-4_000, playing = true))
        assertFalse(PartySync.shouldRejoin(1_500, playing = false))
        assertFalse(PartySync.shouldRejoin(10_000, playing = true))
    }

    @Test
    fun reportedGapRoundsToSteps() {
        assertEquals(5_000L, PartySync.reportedGapMs(1_200))
        assertEquals(10_000L, PartySync.reportedGapMs(8_000))
        assertEquals(80_000L, PartySync.reportedGapMs(81_900))
    }

    @Test
    fun membersBehindNeverHoldUpTheParty() {
        val media = PartyMedia(type = "movie", metaId = "tt1", metaType = "movie")
        val party = party(memberId = "a", hostMemberId = "a", online = emptyList()).copy(
            media = media,
            presence = mapOf(
                "b" to PartyPresence("b", PartyMemberStatus.Behind, media.key, behindMs = 30_000),
                "c" to PartyPresence("c", PartyMemberStatus.Buffering, media.key),
            ),
        )
        assertEquals(listOf("c"), PartySync.waitingMemberIds(party, ignored = emptySet()))
    }

    @Test
    fun behindPresenceSurvivesTheWire() {
        val presence = PartyPresence("b", PartyMemberStatus.Behind, "movie|tt1||", behindMs = 15_000)
        val encoded = PartyApi.json.encodeToString(PartyPresence.serializer(), presence)
        assertEquals(presence, PartyApi.json.decodeFromString(PartyPresence.serializer(), encoded))
    }

    @Test
    fun previewsReadTheServerReply() {
        val preview = PartyApi.json.decodeFromString(
            PartyPreview.serializer(),
            """{"host":{"id":"h","avatar_url":null,"avatar_color":"#48B461","display_name":"Aju"},""" +
                """"media":{"type":"series","title":"Ted Lasso","season":1,"episode":6,"description":"Richmond plays Everton.",""" +
                """"meta_id":"tt10986410","video_id":"tt10986410:1:6","meta_type":"series"},""" +
                """"members":1,"max_members":3}""",
        )
        assertEquals("Ted Lasso", preview.media?.title)
        assertEquals(6, preview.media?.episode)
        assertEquals("Richmond plays Everton.", preview.media?.description)
        assertEquals(null, preview.media?.source)
        assertEquals(PartyMember(id = "h", displayName = "Aju", avatarColor = "#48B461"), preview.host)
        assertFalse(preview.isFull)
        assertTrue(preview.copy(members = 3).isFull)

        val missing = PartyApi.json.decodeFromString(PartyPreview.serializer(), """{"error":"party_not_found"}""")
        assertEquals(PartyError.NotFound, partyErrorOf(missing.error))
        assertEquals(null, missing.media)
    }

    private fun party(memberId: String, hostMemberId: String, online: List<String>) = ActiveParty(
        id = "p",
        code = "ABC234",
        memberId = memberId,
        hostMemberId = hostMemberId,
        members = listOf("a", "b", "c").map { PartyMember(id = it, displayName = it.uppercase()) },
        presence = online.associateWith { PartyPresence(it, PartyMemberStatus.Ready) },
        media = PartyMedia(type = "movie", metaId = "tt1", metaType = "movie"),
        maxMembers = 3,
        connected = true,
    )
}
