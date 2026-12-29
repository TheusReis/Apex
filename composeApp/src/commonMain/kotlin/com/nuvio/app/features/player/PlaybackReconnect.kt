package com.nuvio.app.features.player

import com.nuvio.app.core.network.NetworkCondition
import com.nuvio.app.core.network.NetworkStatusRepository
import com.nuvio.app.features.servers.ServerStreams
import com.nuvio.app.isWindows
import kotlinx.coroutines.delay

internal data class PendingReconnect(
    val key: PlaybackKey,
    val message: String,
    val resumeMs: Long,
    val snapshot: PlayerPlaybackSnapshot,
)

private val httpFailure = Regex("""(?im)\bHTTP(?:/\d(?:\.\d)?)?\s+(\d{3})\b""")
private val networkFailure = Regex(
    "timed out|timeout|connection (reset|aborted|refused)|network is unreachable|name resolution|" +
        "failed to resolve|could not resolve|temporary failure|broken pipe",
    RegexOption.IGNORE_CASE,
)

internal fun transientPlaybackFailure(message: String): Boolean {
    val status = httpFailure.find(message)?.groupValues?.get(1)?.toInt()
    return if (status != null) status in listOf(408, 502, 503, 504) else networkFailure.containsMatchIn(message)
}

internal fun PlayerScreenRuntime.resumePoint(): Long {
    if (!initialLoadCompleted || playbackSnapshotKey != activePlaybackKey) return activeInitialPositionMs
    return playbackSnapshot.positionMs.takeIf { it > 0L }
        ?: lastPlayablePositionMs.takeIf { it > 0L } ?: activeInitialPositionMs
}

private fun PlayerScreenRuntime.canReconnect(): Boolean =
    shouldPlay && !isScrubbingTimeline && scrubbingPositionMs == null &&
        !showSourcesPanel && !showEpisodesPanel && openingNextEpisode == null &&
        !playerReleaseSurfaceRetention.inFlight && !playbackSnapshot.isEnded &&
        followingPartyId == null && !isPartySynced && activeTorrentInfoHash == null &&
        usenetFallbackSession == null && !ServerStreams.isServerSourceId(activeProviderAddonId) &&
        (activeSourceUrl.startsWith("https://", true) || activeSourceUrl.startsWith("http://", true))

internal fun PlayerScreenRuntime.queueReconnect(
    message: String,
    offline: Boolean = isNetworkOffline(),
    fromFallback: Boolean = false,
): Boolean {
    if (!isWindows || !canReconnect()) return false
    if (pendingReconnect?.key == activePlaybackKey) return true
    if (reopenedKey == activePlaybackKey || (!offline && !transientPlaybackFailure(message))) return false
    if (credentialRefreshJob?.isActive == true || usenetFallbackJob?.isActive == true ||
        (!fromFallback && sourceFallbackJob?.isActive == true)) return false
    pendingReconnect = PendingReconnect(activePlaybackKey, message, resumePoint(), playbackSnapshot)
    return true
}

// A failed source is not a failed provider while connectivity is down. Poll only during recovery.
internal suspend fun awaitPlaybackNetwork(
    condition: () -> NetworkCondition = { NetworkStatusRepository.uiState.value.condition },
    refresh: () -> Unit = { NetworkStatusRepository.requestRefresh() },
    checking: () -> Boolean = { NetworkStatusRepository.checkingConnection },
): Boolean {
    refresh()
    delay(1_500L)
    repeat(45) { second ->
        if (!checking() && condition() != NetworkCondition.NoInternet) return true
        delay(1_000L)
        if (second < 44 && second % 5 == 4 && !checking() && condition() == NetworkCondition.NoInternet) refresh()
    }
    return !checking() && condition() != NetworkCondition.NoInternet
}

internal fun PlayerScreenRuntime.finishReconnect(request: PendingReconnect, connected: Boolean) {
    if (pendingReconnect !== request) return
    pendingReconnect = null
    if (activePlaybackKey != request.key || playerReleaseSurfaceRetention.inFlight ||
        followingPartyId != null || isPartySynced || showSourcesPanel || showEpisodesPanel) return
    // A frame after the failure may have already recovered without our help.
    if (playbackSnapshot.isPlaying && !playbackSnapshot.isLoading &&
        playbackSnapshot.positionMs != request.snapshot.positionMs) return
    if (!connected || !canReconnect()) {
        if (!playbackSnapshot.isEnded) {
            errorMessage = request.message
            controlsVisible = !playerControlsLocked
        }
        return
    }
    if (request.resumeMs > 0L) {
        activeInitialPositionMs = request.resumeMs
        activeInitialProgressFraction = null
    }
    errorMessage = null
    initialLoadCompleted = false
    reopenedKey = request.key
}

internal fun PlayerScreenRuntime.canWatchFrozenClock(): Boolean =
    playbackSnapshot.isPlaying && !playbackSnapshot.isLoading && playbackSnapshot.durationMs > 0 &&
        playbackSnapshot.positionMs > 0 && canMonitorAutomaticSource()

internal class PlaybackStallWatch {
    private var previous: PlayerPlaybackSnapshot? = null
    private var seconds = 0

    fun observe(current: PlayerPlaybackSnapshot?): Int {
        val before = previous
        previous = current
        seconds = if (before != null && current != null && samePlaybackClock(before, current)) seconds + 1 else 0
        return seconds
    }
}

internal fun samePlaybackClock(a: PlayerPlaybackSnapshot, b: PlayerPlaybackSnapshot): Boolean =
    a.positionMs == b.positionMs && a.bufferedPositionMs == b.bufferedPositionMs &&
        a.isLoading == b.isLoading && a.isPlaying == b.isPlaying
