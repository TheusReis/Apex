package com.nuvio.app.features.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.nuvio.app.SocialSync
import com.nuvio.app.core.network.ServerConfigurationRepository
import com.nuvio.app.features.party.ActiveParty
import com.nuvio.app.features.party.PartyRepository
import com.nuvio.app.features.party.PartySync
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.trakt.TraktAuthRepository
import com.nuvio.app.features.trakt.TraktConnectionMode
import com.nuvio.app.str
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.math.abs
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

private data class FriendshipPlaybackPoint(
    val position: Long,
    val duration: Long,
    val rate: Float,
    val elapsedMs: Long,
    val playbackSequence: Long,
    val playbackMember: String?,
) {
    fun follows(previous: FriendshipPlaybackPoint): Boolean {
        val delta = elapsedMs - previous.elapsedMs
        if (delta !in 1..1_500 || playbackSequence != previous.playbackSequence || playbackMember != previous.playbackMember) return false
        return abs(position - previous.position - delta * previous.rate) <= PartySync.SEEK_THRESHOLD_MS
    }
}

private data class FriendshipPlaybackTicket(val ticket: String, val proof: String, val durationMs: Long)

@Composable
internal fun PlayerScreenRuntime.BindFriendshipPlayback(party: ActiveParty?) {
    if (party == null || !SocialSync.configured) return
    val server by ServerConfigurationRepository.active.collectAsState()
    if (server.isCustom || !server.isSecure) return
    val account by TraktAuthRepository.uiState.collectAsState()
    val profiles by ProfileRepository.state.collectAsState()
    val profile = profiles.activeProfile?.profileIndex ?: return
    val username = account.username?.takeIf { account.mode == TraktConnectionMode.CONNECTED } ?: return
    val room = party.id
    val member = party.memberId
    val media = partyKey
    val title = parentMetaId.removePrefix("imdb:")
    val season = activeSeasonNumber
    val episode = activeEpisodeNumber

    LaunchedEffect(room, member, media, profile, username) {
        val clock = TimeSource.Monotonic.markNow()
        var segment = Random.nextLong(1L shl 50)
        var sequence = 0L
        var previous: FriendshipPlaybackPoint? = null
        var nextSend = 0L
        var request: Job? = null
        var ticket: FriendshipPlaybackTicket? = null
        var ticketRenewal = 0L

        fun currentAccount() = ProfileRepository.activeProfileId == profile &&
            TraktAuthRepository.uiState.value.username == username &&
            TraktAuthRepository.uiState.value.mode == TraktConnectionMode.CONNECTED

        while (isActive && currentAccount()) {
            val elapsed = clock.elapsedNow().inWholeMilliseconds
            val point = friendshipPoint(room, member, media, elapsed)
            val last = previous
            if (last != null && (point == null || !point.follows(last))) segment++
            previous = point

            if (point != null && elapsed >= nextSend && request?.isActive != true) {
                val candidateSegment = segment
                nextSend = elapsed + 15.seconds.inWholeMilliseconds
                request = launch {
                    try {
                        if (ticket == null || elapsed >= ticketRenewal) {
                            val renewed = SocialSync.call("friendship_session", profile, username) {
                                put("room", room)
                                put("member", member)
                                put("media", title)
                                season?.let { put("season", it) }
                                episode?.let { put("episode", it) }
                                ticket?.let { put("previous", it.ticket) }
                            }
                            val duration = renewed.str("seconds").toLongOrNull()
                            val capability = renewed.str("ticket")
                            val proof = renewed.str("proof")
                            ticket = if (duration != null && duration > 0 && capability.isNotBlank() && proof.isNotBlank()) {
                                FriendshipPlaybackTicket(capability, proof, duration * 1000)
                            } else null
                            ticketRenewal = clock.elapsedNow().inWholeMilliseconds + 240.seconds.inWholeMilliseconds
                        }
                        val activeTicket = ticket
                        val now = clock.elapsedNow().inWholeMilliseconds
                        val latest = friendshipPoint(room, member, media, now)
                        if (activeTicket == null) {
                            nextSend = ticketRenewal
                        } else if (latest != null && currentAccount() && candidateSegment == segment &&
                            abs(latest.duration - activeTicket.durationMs) < 120_000) {
                            PartyRepository.publishFriendshipProof(room, member, media, activeTicket.proof)
                            val peerProofs = PartyRepository.friendshipPeerProofs(room, media)
                            if (peerProofs.isEmpty()) return@launch
                            val payload = buildJsonObject {
                                put("p_ticket", activeTicket.ticket)
                                put("p_seq", ++sequence)
                                put("p_segment", candidateSegment)
                                put("p_position", latest.position)
                                put("p_rate", latest.rate)
                                put("p_duration", latest.duration)
                                put("p_peers", buildJsonArray { peerProofs.forEach { add(JsonPrimitive(it)) } })
                            }
                            SocialSync.submitFriendshipSample(payload)
                        }
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        nextSend = clock.elapsedNow().inWholeMilliseconds + 60.seconds.inWholeMilliseconds
                    }
                }
            }
            delay(250)
        }
        request?.cancel()
    }
}

private fun PlayerScreenRuntime.friendshipPoint(
    room: String,
    member: String,
    media: String,
    elapsedMs: Long,
): FriendshipPlaybackPoint? {
    val active = PartyRepository.state.value.party ?: return null
    val playback = PartyRepository.playback.value ?: return null
    val snapshot = playbackSnapshot
    if (active.id != room || active.memberId != member || !active.connected || active.members.size < 2 ||
        active.media.key != media || partyKey != media || playback.paused || playback.waiting ||
        playback.mediaKey?.let { it != media } == true || partyBehind || isScrubbingTimeline ||
        !initialLoadCompleted || errorMessage != null || !snapshot.isPlaying || snapshot.isLoading || snapshot.isEnded ||
        (partyAppInBackground && (playerController as? PlayerSystemControlSource)?.keepsPlaybackInBackground != true)
    ) return null
    val position = currentPlaybackPositionMs()
    val expected = PartySync.expectedPositionMs(playback, PartyRepository.nowMs(), snapshot.durationMs)
    if (abs(position - expected) > PartySync.SEEK_THRESHOLD_MS || snapshot.playbackSpeed !in 0.25f..2f ||
        snapshot.durationMs <= 0) return null
    return FriendshipPlaybackPoint(position, snapshot.durationMs, snapshot.playbackSpeed, elapsedMs, playback.seq, playback.memberId)
}
