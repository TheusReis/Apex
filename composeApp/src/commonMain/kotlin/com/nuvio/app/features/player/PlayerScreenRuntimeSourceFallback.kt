package com.nuvio.app.features.player

import co.touchlab.kermit.Logger
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.addons.enabledAddons
import com.nuvio.app.features.debrid.DebridSettingsRepository
import com.nuvio.app.features.debrid.DirectDebridPlayableResult
import com.nuvio.app.features.debrid.DirectDebridPlaybackResolver
import com.nuvio.app.features.streams.StreamAutoPlayMode
import com.nuvio.app.features.streams.StreamAutoPlaySelector
import com.nuvio.app.features.streams.streamPreferences
import com.nuvio.app.features.streams.recentSources
import com.nuvio.app.core.ui.NuvioToastController
import com.nuvio.app.features.streams.StreamItem
import com.nuvio.app.isDesktop
import com.nuvio.app.features.usenet.UsenetPlayback
import com.nuvio.app.isWindows
import com.nuvio.app.isIos
import kotlinx.coroutines.CancellationException
import com.nuvio.app.features.servers.ServerPlayback
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// A provider can return a playable warning clip with HTTP 200. Reject it before
// publishing any snapshot so it cannot advance the episode or overwrite a resume point.
internal fun PlayerScreenRuntime.rejectProviderClip(durationMs: Long, message: String): Boolean {
    if (durationMs !in 1L..30_000L || (contentType ?: parentMetaType) !in listOf("movie", "series")) return false
    if (playerSettingsUiState.streamAutoPlayMode != StreamAutoPlayMode.SMART_QUALITY ||
        activeSourceUrl.isBlank() || activeSourceUrl != autoSelectedSourceUrl) return false
    if (playbackSnapshotKey == activePlaybackKey && playbackSnapshot.durationMs > 30_000L) return false
    if (sourceFallbackJob?.isActive == true || errorMessage != null) return true
    initialLoadCompleted = false
    activeProviderAddonId?.let { sourceFallbackTriedKeys.add("clip-addon:$it") }
    log.i { "Ignoring short automatic source (${durationMs}ms), excluding its add-on for this playback" }
    if (!tryFallbackToNextSourceAfterError(message)) {
        errorMessage = message
        controlsVisible = !playerControlsLocked
    }
    playerController?.pause()
    return true
}

// Check once at startup. Never interrupt a playing film when settings change.
internal fun PlayerScreenRuntime.rejectOversizedSource(snapshot: PlayerPlaybackSnapshot, message: String): Boolean {
    val url = activeSourceUrl
    if (url.isBlank() || url != autoSelectedSourceUrl) return false
    if ("oversized:$url" in sourceFallbackTriedKeys) return true
    if (initialLoadCompleted && playbackSnapshot.videoWidth > 0 && playbackSnapshot.videoHeight > 0) return false
    if (snapshot.videoWidth <= 0 || snapshot.videoHeight <= 0) return false
    val limit = playerSettingsUiState.maxAutoResolution
    if (!com.nuvio.app.features.streams.SmartStreamRanking.exceedsLimit(snapshot.videoWidth, snapshot.videoHeight, limit)) return false
    if (sourceFallbackJob?.isActive == true) return true
    com.nuvio.app.features.streams.SmartStreamRanking.recordSize(url, snapshot.videoWidth, snapshot.videoHeight)
    sourceFallbackTriedKeys.add("oversized:$url")
    initialLoadCompleted = false
    log.i { "Above automatic resolution limit provider=$activeProviderName limit=$limit size=" +
        snapshot.videoWidth + "x" + snapshot.videoHeight }
    playerController?.pause()
    if (!tryFallbackToNextSourceAfterError(message)) {
        errorMessage = message
        controlsVisible = !playerControlsLocked
    }
    return true
}

internal fun canTimeOutAutoSource(settings: PlayerSettingsUiState, url: String, autoUrl: String?): Boolean =
    settings.streamAutoPlayFallbackActive && url.isNotBlank() && url == autoUrl

internal suspend fun PlayerScreenRuntime.awaitSourceDeadline(timeoutMs: Long): Boolean {
    val url = activeSourceUrl
    val video = activeVideoId
    delay(timeoutMs)
    val expired = !initialLoadCompleted && errorMessage == null && activeSourceUrl == url && activeVideoId == video &&
        (!isWindows || reopenedKey == activePlaybackKey || canTimeOutAutoSource(playerSettingsUiState, url, autoSelectedSourceUrl))
    if (expired) log.i { "Startup timeout provider=$activeProviderName timeoutMs=$timeoutMs" }
    return expired
}

// For direct streams the candidate identity is the URL itself. Check before recording it.
internal fun PlayerScreenRuntime.recordFallbackAttempt(candidate: StreamItem, resolvedUrl: String?): Boolean {
    val alreadyTried = resolvedUrl != null && "url:$resolvedUrl" in sourceFallbackTriedKeys
    candidate.playerSourceIdentityKey()?.let(sourceFallbackTriedKeys::add)
    return !alreadyTried && !resolvedUrl.isNullOrBlank()
}

internal fun PlayerScreenRuntime.canWatchSourceStall(): Boolean =
    playbackSnapshot.isLoading && !playbackSnapshot.isPlaying && canMonitorAutomaticSource()

internal fun PlayerScreenRuntime.canMonitorAutomaticSource(): Boolean =
    initialLoadCompleted && initialSeekApplied && shouldPlay && !isScrubbingTimeline &&
        scrubbingPositionMs == null && playbackSnapshotKey == activePlaybackKey &&
        pendingReconnect == null && !playbackSnapshot.isEnded && !playerReleaseSurfaceRetention.inFlight &&
        lastPlayablePositionMs > 0L && errorMessage == null && activeTorrentInfoHash == null &&
        !showSourcesPanel && !showEpisodesPanel && openingNextEpisode == null &&
        credentialRefreshJob?.isActive != true && usenetFallbackJob?.isActive != true &&
        playerSettingsUiState.streamAutoPlayMode.smart &&
        canTimeOutAutoSource(playerSettingsUiState, activeSourceUrl, autoSelectedSourceUrl) &&
        followingPartyId == null && !isPartySynced

internal fun PlayerScreenRuntime.stillStalledAt(before: PlayerPlaybackSnapshot): Boolean =
    (canWatchSourceStall() || canWatchFrozenClock()) && !isNetworkOffline() &&
        samePlaybackClock(before, playbackSnapshot)

private const val SOURCE_FALLBACK_POLL_COUNT = 30
private const val SOURCE_FALLBACK_POLL_INTERVAL_MS = 500L

private val log = Logger.withTag("PlayerSourceFallback")

/**
 * Plays [stream] at [url] in place of the current source. Before playback has started the
 * pending resume position is kept, otherwise playback continues from the current position.
 */
internal fun PlayerScreenRuntime.playReplacementSource(stream: StreamItem, url: String, videoId: String) {
    if (playerSettingsUiState.streamReuseLastLinkEnabled) {
        saveDirectStreamForReuse(stream, url, videoId, activeSeasonNumber, activeEpisodeNumber)
    }
    if (activeSourceUrl == autoSelectedSourceUrl) autoSelectedSourceUrl = url
    pendingReconnect = null
    reopenedKey = null
    val position = resumePoint()
    if (initialLoadCompleted && playbackSnapshotKey == activePlaybackKey && position > 0L) {
        activeInitialPositionMs = position
        activeInitialProgressFraction = null
    }
    flushWatchProgress()
    stopActiveP2pStream()
    // A newer engine session has already replaced it; otherwise the source it played is left.
    UsenetPlayback.release(activeSourceUrl)
    externalSubtitles = stream.externalSubtitles
    activeSourceUrl = url
    activeSourceAudioUrl = null
    activeSourceHeaders = sanitizePlaybackHeaders(stream.behaviorHints.proxyHeaders?.request)
    activeSourceResponseHeaders = sanitizePlaybackResponseHeaders(stream.behaviorHints.proxyHeaders?.response)
    activeStreamType = stream.streamType
    activeSourceIdentityKey = stream.playerSourceIdentityKey() ?: activeSourceIdentityKey
    activeSourceFilename = stream.behaviorHints.filename
    activeStreamTitle = stream.streamLabel
    activeStreamSubtitle = stream.streamSubtitle
    activeStreamFilename = streamPlaybackFilename(stream, url)
    activeProviderName = stream.addonName
    activeProviderAddonId = stream.addonId
    activeStream = stream
    currentStreamBingeGroup = stream.behaviorHints.bingeGroup
    activeSubtitleExtras = SubtitleRequestExtras.from(stream.behaviorHints, url)
    currentStreamFilename = stream.behaviorHints.filename
    currentStreamInfoHash = stream.infoHash
    showSourcesPanel = false
    controlsVisible = true
}

/** Shows [message] as the playback error unless the next matching source is tried instead. */
internal fun PlayerScreenRuntime.showErrorUnlessSourceFallback(message: String?) {
    if (tryNextUsenetReleaseAfterError(message)) return
    if (tryFallbackToNextSourceAfterError(message)) return
    errorMessage = message
    controlsVisible = !playerControlsLocked
}

/**
 * When the engine gave up on the Usenet release playing now, plays the next release of its
 * automatic Usenet fallback, from the current position. It applies to releases the user picked
 * too, and only while Automatic Usenet fallback is on.
 *
 * Returns `true` when a fallback was started and the error must not be shown yet.
 */
internal fun PlayerScreenRuntime.tryNextUsenetReleaseAfterError(message: String?): Boolean {
    if (usenetFallbackJob?.isActive == true) return true
    val failedUrl = activeSourceUrl
    if (!UsenetPlayback.failedForGood(failedUrl)) return false
    val session = usenetFallbackSession?.takeIf { it.ownsPlayback(failedUrl) }
        ?: UsenetPlayback.takeFallback(failedUrl)?.also { usenetFallbackSession = it }
        ?: return false
    if (!session.canFallbackFrom(failedUrl)) return false
    val videoId = activeVideoId ?: return false
    val season = activeSeasonNumber
    val episode = activeEpisodeNumber
    session.playbackFailed()
    errorMessage = null

    usenetFallbackJob = scope.launch {
        val next = session.resolveNext { candidate, attempt ->
            NuvioToastController.show(UsenetPlayback.nextReleaseMessage(attempt, session.lastFailureReason))
            UsenetPlayback.prepare(candidate, season, episode)
        }
        // The user switched source or left meanwhile; that choice wins.
        if (activeSourceUrl != failedUrl || usenetFallbackSession !== session) return@launch
        val url = next?.playableDirectUrl
        if (next == null || url.isNullOrBlank()) {
            errorMessage = UsenetPlayback.exhaustedMessage(session, otherwise = message)
            controlsVisible = !playerControlsLocked
            return@launch
        }
        log.i { "Usenet release failed, falling back to the next release from ${next.addonName}" }
        playReplacementSource(next, url, videoId)
    }
    return true
}

/**
 * When the auto-selected source fails, quietly plays the next source that
 * auto source selection would pick, up to the configured number of further sources. It never
 * applies to a source the user picked, and it excludes the engine switch on error.
 *
 * Returns `true` when a fallback was started and the error must not be shown yet.
 */
internal fun PlayerScreenRuntime.tryFallbackToNextSourceAfterError(
    message: String?,
    stalledAt: PlayerPlaybackSnapshot? = null,
): Boolean {
    if (sourceFallbackJob?.isActive == true) return true
    if (isWindows && (isNetworkOffline() || pendingReconnect != null)) return false
    val settings = playerSettingsUiState
    if (!settings.streamAutoPlayFallbackActive) return false
    if (!isIos && !isDesktop && settings.autoSwitchPlaybackEngineOnError) return false
    val started = initialLoadCompleted
    if (started && (message == null || !settings.streamAutoPlayMode.smart)) return false
    if (isWindows && started && (followingPartyId != null || isPartySynced)) return false
    val failedKey = activePlaybackKey
    val failedUrl = activeSourceUrl
    if (failedUrl.isBlank() || failedUrl != autoSelectedSourceUrl) return false
    if (isWindows && settings.streamAutoPlayMode.smart && !isPartySynced && followingPartyId == null &&
        "oversized:$failedUrl" !in sourceFallbackTriedKeys && "reported:$failedUrl" !in sourceFallbackTriedKeys &&
        (stalledAt == null || stillStalledAt(stalledAt))) {
        sourceFallbackTriedKeys.add("reported:$failedUrl")
        recentSources.record(profileId, activeProviderAddonId ?: activeStream?.addonId, failedUrl, failed = true)
    }
    if (sourceFallbackAttempts >= settings.streamAutoPlayFallbackMaxSources) return false
    val videoId = activeVideoId ?: return false

    sourceFallbackTriedKeys.add("url:$failedUrl")
    activeSourceIdentityKey?.let(sourceFallbackTriedKeys::add)
    activeStream?.playerSourceIdentityKey()?.let(sourceFallbackTriedKeys::add)
    val failedInfoHash = activeStream?.p2pInfoHash ?: currentStreamInfoHash
    val failedAddonId = activeProviderAddonId ?: activeStream?.addonId
    if (settings.streamAutoPlayMode.smart && !failedAddonId.isNullOrBlank()) {
        sourceFallbackTriedKeys.add("failed-addon:$failedAddonId")
    }
    val season = activeSeasonNumber
    val episode = activeEpisodeNumber
    errorMessage = null

    fun stillOpening(): Boolean {
        if (activePlaybackKey != failedKey || activeSourceUrl != failedUrl ||
            !canTimeOutAutoSource(playerSettingsUiState, failedUrl, autoSelectedSourceUrl) ||
            playerReleaseSurfaceRetention.inFlight || showSourcesPanel || openingNextEpisode != null) return false
        if (started && isWindows && (followingPartyId != null || isPartySynced)) return false
        if (initialLoadCompleted != started) return false
        if (isWindows && isNetworkOffline()) {
            if (message != null && !queueReconnect(message, offline = true, fromFallback = true)) {
                errorMessage = message
                controlsVisible = !playerControlsLocked
            }
            return false
        }
        return stalledAt == null || stillStalledAt(stalledAt)
    }

    sourceFallbackJob = scope.launch {
        findingReplacement = true
        try {
            // Joins the shared source search, so results the stream screen already found are reused.
            PlayerStreamsRepository.loadSources(
                type = contentType ?: parentMetaType,
                parentMetaId = parentMetaId,
                videoId = videoId,
                season = season,
                episode = episode,
            )
            var polls = 0
            while (sourceFallbackAttempts < playerSettingsUiState.streamAutoPlayFallbackMaxSources) {
                if (!stillOpening()) return@launch
                val state = PlayerStreamsRepository.sourceState.value
                val next = nextSourceFallbackCandidate(
                    streams = state.groups.flatMap { it.streams },
                    settings = playerSettingsUiState,
                    triedKeys = sourceFallbackTriedKeys,
                    preferences = settings.streamPreferences(profileId, contentLanguage),
                    failedAddonId = failedAddonId,
                    failedInfoHash = failedInfoHash,
                )
                // The shared results can arrive one group at a time. Give other
                // providers a chance to populate before retrying the failed one.
                val waitingForAlternative = settings.streamAutoPlayMode.smart &&
                    next != null && next.addonId == failedAddonId && state.isAnyLoading && polls < 2
                if (next == null || waitingForAlternative) {
                    val searchDone = state.emptyStateReason != null || (!state.isAnyLoading && state.groups.isNotEmpty())
                    if (searchDone || polls >= SOURCE_FALLBACK_POLL_COUNT) break
                    delay(SOURCE_FALLBACK_POLL_INTERVAL_MS)
                    polls++
                    continue
                }
                val playable = try {
                    withTimeoutOrNull(settings.streamAutoPlayFallbackStartupTimeoutSeconds * 1_000L) {
                        when {
                            next.needsUsenetPreparation -> UsenetPlayback.prepare(next, season, episode)
                            next.needsServerPreparation -> ServerPlayback.prepare(next)
                            else -> (DirectDebridPlaybackResolver.resolveToPlayableStream(next, season, episode)
                                as? DirectDebridPlayableResult.Success)?.stream
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
                if (!stillOpening()) return@launch
                sourceFallbackAttempts++
                val url = playable?.playableDirectUrl
                if (!recordFallbackAttempt(next, url) || playable == null || url.isNullOrBlank()) {
                    if (settings.streamAutoPlayMode.smart) {
                        sourceFallbackTriedKeys.add("failed-addon:${next.addonId}")
                    }
                    log.d { "Fallback source from ${next.addonName} has no playable link, trying the next one" }
                    continue
                }
                log.i { "Source failed, falling back to ${playable.streamLabel} from ${playable.addonName}" }
                playReplacementSource(playable, url, videoId)
                return@launch
            }
        } finally {
            findingReplacement = false
            if (!showSourcesPanel) PlayerStreamsRepository.stopSourcesLoading()
        }
        if (!stillOpening()) return@launch
        // The last source that failed may have been saved for reuse.
        removeFailedStreamFromCache()
        errorMessage = message
        controlsVisible = !playerControlsLocked
    }
    return true
}

/**
 * The best stream auto source selection would pick from [streams], leaving out the sources
 * already tried and other copies of the torrent that failed.
 */
internal fun nextSourceFallbackCandidate(
    streams: List<StreamItem>,
    settings: PlayerSettingsUiState,
    triedKeys: Set<String>,
    failedAddonId: String?,
    failedInfoHash: String?,
    installedAddonNames: Set<String> = AddonRepository.uiState.value.addons.enabledAddons().map { it.displayTitle }.toSet() +
        UsenetPlayback.autoPlayAddonNames(),
    debridEnabled: Boolean = DebridSettingsRepository.snapshot().canResolvePlayableLinks,
    activeResolverProviderId: String? = DebridSettingsRepository.snapshot().activeResolverProviderId,
    preferences: com.nuvio.app.features.streams.StreamPreferences? = null,
): StreamItem? {
    val untried = streams.filterNot { stream ->
        val key = stream.playerSourceIdentityKey()
        "clip-addon:${stream.addonId}" in triedKeys ||
            (key != null && key in triedKeys) ||
            stream.playableDirectUrl?.let { "url:$it" in triedKeys } == true ||
            (failedInfoHash != null && stream.addonId == failedAddonId &&
                stream.p2pInfoHash.equals(failedInfoHash, ignoreCase = true))
    }
    val ready = StreamAutoPlaySelector.evaluateAutoPlayStream(
        maxAutoResolution = settings.maxAutoResolution,
        streams = untried,
        preferences = if (settings.streamAutoPlayMode.smart) preferences ?: settings.streamPreferences() else null,
        mode = settings.streamAutoPlayMode,
        regexPattern = settings.streamAutoPlayRegex,
        source = settings.streamAutoPlaySource,
        installedAddonNames = installedAddonNames,
        selectedAddons = settings.streamAutoPlaySelectedAddons,
        selectedPlugins = settings.streamAutoPlaySelectedPlugins,
        debridEnabled = debridEnabled,
        activeResolverProviderId = activeResolverProviderId,
    ).readyStreams
    if (!settings.streamAutoPlayMode.smart) return ready.firstOrNull()
    return ready.firstOrNull { it.addonId != failedAddonId && "failed-addon:${it.addonId}" !in triedKeys }
        ?: ready.firstOrNull { it.addonId != failedAddonId }
        ?: ready.firstOrNull()
}
