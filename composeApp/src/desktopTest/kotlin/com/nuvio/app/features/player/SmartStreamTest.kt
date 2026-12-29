package com.nuvio.app.features.player

import androidx.compose.ui.Modifier
import com.nuvio.app.core.network.NetworkCondition
import com.nuvio.app.features.streams.*
import com.nuvio.app.features.streams.StreamAutoPlayMode.*
import kotlinx.coroutines.*
import kotlin.test.*

class SmartStreamTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val failedUrl = "https://example.com/failed.mkv"
    private val candidates = (1..5).map { index ->
        StreamItem(name = "Source $index", url = "https://example.com/source-$index.mkv", addonName = "Test", addonId = "test")
    }
    private val high = candidates[0].copy(title = "4K REMUX HDR 66 GB")
    private val mid = candidates[1].copy(title = "1080p WEB-DL 5 GB PT-BR")
    private val fast = candidates[2].copy(title = "720p 900 MB")
    private val all = listOf(high, mid, fast)
    private fun pick(mode: StreamAutoPlayMode, sources: List<StreamItem> = all) =
        StreamAutoPlaySelector.evaluateAutoPlayStream(sources, mode, "", StreamAutoPlaySource.ALL_SOURCES,
            setOf("Test"), emptySet(), emptySet(), debridEnabled = false)

    @AfterTest fun close() = scope.cancel()

    @Test fun failedReplacementIsRememberedEvenWhenAlreadyInTriedKeys() {
        if (!com.nuvio.app.isWindows) return
        val r = runtime()
        val config = settings().copy(streamAutoPlayMode = SMART_QUALITY)
        r.playerSettingsUiState = config
        r.sourceFallbackAttempts = config.streamAutoPlayFallbackMaxSources
        r.sourceFallbackTriedKeys.add("url:$failedUrl")
        recentSources.clear()
        try {
            assertFalse(r.tryFallbackToNextSourceAfterError("failed"))
            assertTrue(failedUrl in recentSources.snapshot(1, emptyList()).failed)
            val failed = high.copy(url = failedUrl)
            assertEquals(mid, nextSourceFallbackCandidate(listOf(failed, mid), config, emptySet()))
            assertTrue(recentSources.snapshot(2, emptyList()).failed.isEmpty())
        } finally {
            recentSources.clear()
        }
    }

    @Test fun automaticResolutionLimitAppliesToSelectionAndFallback() {
        val defaults = PlayerSettingsUiState()
        assertEquals(SMART_QUALITY, defaults.streamAutoPlayMode)
        assertEquals(2160, defaults.maxAutoResolution)
        val eight = high.copy(title = "8K HDR", url = "https://example.com/eight.mkv")
        assertEquals(high, pick(SMART_QUALITY, listOf(eight, high)).stream)
        val fullHd = settings().copy(streamAutoPlayMode = SMART_QUALITY, maxAutoResolution = 1080)
        assertEquals(mid, nextSourceFallbackCandidate(all, fullHd, emptySet()))
        assertEquals(eight, nextSourceFallbackCandidate(listOf(eight, high), fullHd.copy(maxAutoResolution = 0), emptySet()))
    }

    @Test fun oversizedVideoOnlyRejectedDuringAutoOpening() {
        val frame = PlayerPlaybackSnapshot(isLoading = false, videoWidth = 7680, videoHeight = 3208)
        assertFalse(runtime(autoSelected = false).rejectOversizedSource(frame, "limit"))
        val r = runtime()
        r.playerSettingsUiState = settings().copy(streamAutoPlayMode = SMART_QUALITY, streamAutoPlayFallbackOnFailure = false)
        assertFalse(r.rejectOversizedSource(frame.copy(videoWidth = 3840, videoHeight = 1600), "limit"))
        assertTrue(r.rejectOversizedSource(frame, "limit"))
        assertEquals("limit", r.errorMessage)
    }

    @Test fun startupDefaultCanBeSelectedInSettings() {
        assertEquals(8, PlayerSettingsUiState().streamAutoPlayFallbackStartupTimeoutSeconds)
        assertTrue(8 in (SOURCE_STARTUP_TIMEOUT_SECONDS_RANGE step SOURCE_STARTUP_TIMEOUT_SECONDS_STEP))
    }

    @Test fun profilesRespectQualityLanguageAndSize() {
        assertEquals(high, pick(SMART_QUALITY).stream)
        assertEquals(mid, pick(SMART_BALANCED).stream)
        assertEquals(mid, pick(SMART_PT_BR).stream)
        assertEquals(fast, pick(SMART_FAST, listOf(high, fast)).stream)
        assertEquals(high, pick(FIRST_STREAM).stream)
        assertNull(pick(MANUAL).stream)
    }

    @Test fun compareFirstPlayableReleaseFromEachAddon() {
        val dubbed = mid.copy(title = "1080p PT-BR")
        val other = high.copy(addonId = "other", title = "4K HDR")
        val result = pick(SMART_QUALITY, listOf(dubbed, high, other))
        assertEquals(listOf(other, dubbed, high), result.readyStreams)
    }

    @Test fun avoidsBadCopiesAndSubtitleOnlyTags() {
        val sub = high.copy(title = "2160p HDR | Legendas: PT-BR")
        val dub = fast.copy(title = "720p Dublado")
        assertEquals(dub, pick(SMART_PT_BR, listOf(sub, dub)).stream)
        assertEquals(mid, pick(SMART_QUALITY, listOf(high.copy(title = "4K HDCAM"), mid)).stream)
        assertEquals(mid, pick(SMART_QUALITY, listOf(high.copy(url = null), mid)).stream)
        assertEquals(candidates, pick(SMART_BALANCED, candidates).readyStreams)
    }

    @Test fun smartFallbackSkipsDuplicatesAndRespectsFilters() {
        val config = settings().copy(streamAutoPlayMode = SMART_QUALITY, streamAutoPlaySelectedAddons = setOf("Test"))
        val duplicate = high.copy(behaviorHints = StreamBehaviorHints(videoHash = "other"))
        assertEquals(mid, nextSourceFallbackCandidate(all + duplicate, config, setOf("url:" + high.url)))
        assertNull(nextSourceFallbackCandidate(all, config.copy(streamAutoPlaySelectedAddons = setOf("other")), emptySet()))
    }

    @Test fun qualityFallbackPrefersFreshProvidersBeforeAnotherLinkFromTheFailedOne() {
        val settings = settings().copy(streamAutoPlayMode = SMART_QUALITY)
        val another = mid.copy(addonId = "another")
        val fresh = fast.copy(addonId = "fresh")
        val sources = listOf(high, another, fresh)
        assertEquals(another, nextSourceFallbackCandidate(sources, settings, emptySet()))
        assertEquals(fresh, nextSourceFallbackCandidate(sources, settings, setOf("failed-addon:another")))
        assertEquals(high, nextSourceFallbackCandidate(listOf(high), settings, emptySet()))
        assertNull(nextSourceFallbackCandidate(listOf(high), settings, setOf("clip-addon:test")))
    }

    @Test fun timeoutOnlyAppliesToAutomaticInternalPlayback() {
        val s = settings().copy(streamAutoPlayMode = SMART_BALANCED)
        assertTrue(canTimeOutAutoSource(s, failedUrl, failedUrl))
        assertFalse(canTimeOutAutoSource(s, failedUrl, null))
        assertFalse(canTimeOutAutoSource(s, failedUrl, "changed"))
        assertFalse(canTimeOutAutoSource(s.copy(streamAutoPlayMode = MANUAL), failedUrl, failedUrl))
        assertFalse(canTimeOutAutoSource(s.copy(streamAutoPlayFallbackOnFailure = false), failedUrl, failedUrl))
    }

    @Test
    fun replacementBeforePlaybackStartedKeepsTheResumePosition() {
        val runtime = runtime(initialPositionMs = 120_000L)

        runtime.playReplacementSource(candidates[0], candidates[0].url!!, "tt2026")

        assertEquals(candidates[0].url, runtime.activeSourceUrl)
        assertEquals(120_000L, runtime.activeInitialPositionMs)
        assertEquals(candidates[0].url, runtime.autoSelectedSourceUrl)
    }

    @Test
    fun noFallbackAfterTheConfiguredNumberOfSources() {
        val runtime = runtime()
        runtime.playerSettingsUiState = runtime.playerSettingsUiState.copy(streamAutoPlayFallbackMaxSources = 2)
        runtime.sourceFallbackAttempts = 2

        assertFalse(runtime.tryFallbackToNextSourceAfterError("failed"))
    }

    @Test
    fun sourcePickedByTheUserNeverFallsBack() {
        assertFalse(runtime(autoSelected = false).tryFallbackToNextSourceAfterError("failed"))
    }

    @Test
    fun failureAfterPlaybackStartedNeverFallsBack() {
        val runtime = runtime()
        runtime.initialLoadCompleted = true

        assertFalse(runtime.tryFallbackToNextSourceAfterError("failed"))
    }

    @Test
    fun manualSourceSelectionModeNeverFallsBack() {
        val runtime = runtime()
        runtime.playerSettingsUiState = runtime.playerSettingsUiState.copy(streamAutoPlayMode = StreamAutoPlayMode.MANUAL)

        assertFalse(runtime.tryFallbackToNextSourceAfterError("failed"))
    }

    @Test
    fun theNextEpisodeAutoPlayPickedStartsTheFallbackOver() {
        val runtime = runtime()
        runtime.sourceFallbackAttempts = 2
        runtime.sourceFallbackTriedKeys += "earlier episode"
        val nextUrl = "https://example.com/next-episode.mkv"
        runtime.activeSourceUrl = nextUrl

        runtime.restartSourceFallback(nextUrl, PlayerSourceFallbackTried(keys = setOf("tried while resolving"), attempts = 1))

        assertEquals(nextUrl, runtime.autoSelectedSourceUrl)
        assertEquals(1, runtime.sourceFallbackAttempts)
        assertEquals(setOf("tried while resolving"), runtime.sourceFallbackTriedKeys)
    }

    @Test
    fun anEpisodeTheUserPickedHasNothingToFallBackFrom() {
        val runtime = runtime()
        val pickedUrl = "https://example.com/picked-episode.mkv"
        runtime.activeSourceUrl = pickedUrl

        runtime.restartSourceFallback(pickedUrl, autoSelection = null)

        assertNull(runtime.autoSelectedSourceUrl)
        assertEquals(0, runtime.sourceFallbackAttempts)
        assertFalse(runtime.tryFallbackToNextSourceAfterError("failed"))
    }

    @Test fun warningClipExcludesTheAddonAndKeepsTheOriginalResumePoint() {
        val r = runtime(initialPositionMs = 500_000L)
        r.playerSettingsUiState = settings().copy(streamAutoPlayMode = SMART_QUALITY, streamAutoPlayFallbackOnFailure = false)
        assertFalse(r.rejectProviderClip(0L, "clip"))
        assertFalse(r.rejectProviderClip(7_200_000L, "clip"))
        assertTrue(r.rejectProviderClip(10_000L, "clip"))
        val other = mid.copy(addonId = "other")
        assertEquals(other, nextSourceFallbackCandidate(all + other, r.playerSettingsUiState, r.sourceFallbackTriedKeys))
        assertEquals(500_000L, r.activeInitialPositionMs)
        assertEquals("clip", r.errorMessage)
        val manual = runtime(autoSelected = false)
        manual.playerSettingsUiState = r.playerSettingsUiState
        assertFalse(manual.rejectProviderClip(10_000L, "clip"))
    }

    @Test fun deadlineChecksPlaybackAndSourceAgain() = runBlocking {
        val r = runtime(initialPositionMs = 5400000L)
        r.playerSettingsUiState = settings().copy(streamAutoPlayMode = SMART_BALANCED)
        assertTrue(r.awaitSourceDeadline(25))
        val stale = async(start = CoroutineStart.UNDISPATCHED) { r.awaitSourceDeadline(25) }
        r.playReplacementSource(mid, mid.url!!, "tt2026")
        assertFalse(stale.await())
        assertEquals(5400000L, r.activeInitialPositionMs)
        val started = async(start = CoroutineStart.UNDISPATCHED) { r.awaitSourceDeadline(25) }
        r.initialLoadCompleted = true
        assertFalse(started.await())
    }

    @Test fun stalledSourceKeepsLastPositionIfEngineLosesItsClock() {
        val r = runtime()
        r.playerSettingsUiState = settings().copy(streamAutoPlayMode = SMART_PT_BR)
        r.initialLoadCompleted = true
        r.initialSeekApplied = true
        r.updatePlaybackSnapshot(PlayerPlaybackSnapshot(positionMs = 300_000L, isLoading = false, isPlaying = true))
        assertFalse(r.canWatchSourceStall())
        r.updatePlaybackSnapshot(PlayerPlaybackSnapshot(positionMs = 0L, isLoading = true))
        assertTrue(r.canWatchSourceStall())
        val stalled = r.playbackSnapshot
        r.updatePlaybackSnapshot(stalled.copy(bufferedPositionMs = 305_000L))
        assertFalse(r.stillStalledAt(stalled))
        r.shouldPlay = false
        assertFalse(r.canWatchSourceStall())
        r.shouldPlay = true
        r.isScrubbingTimeline = true
        assertFalse(r.canWatchSourceStall())
        r.isScrubbingTimeline = false
        r.followingPartyId = "party"
        assertFalse(r.canWatchSourceStall())
        r.followingPartyId = null
        r.playReplacementSource(mid, mid.url!!, "tt2026")
        assertEquals(300_000L, r.activeInitialPositionMs)
        assertFalse(r.canWatchSourceStall())
    }

    @Test fun replacementRetainsProgressAndRejectsOldSnapshots() {
        val r = runtime(initialPositionMs = 200_000L)
        val oldKey = r.activePlaybackKey
        r.initialLoadCompleted = true
        r.updatePlaybackSnapshot(PlayerPlaybackSnapshot(positionMs = 300_000L, isLoading = false))
        r.playReplacementSource(mid, mid.url!!, "tt2026")
        assertEquals(300_000L, r.activeInitialPositionMs)
        assertFalse(r.updatePlaybackSnapshot(PlayerPlaybackSnapshot(positionMs = 0L), oldKey))
        r.updatePlaybackSnapshot(PlayerPlaybackSnapshot(positionMs = 0L))
        r.playReplacementSource(fast, fast.url!!, "tt2026")
        assertEquals(300_000L, r.activeInitialPositionMs)
    }

    @Test fun firstDirectFallbackIsAcceptedAndItsCopiesAreSkipped() {
        val r = runtime()
        assertTrue(r.recordFallbackAttempt(mid, mid.url))
        assertFalse(r.recordFallbackAttempt(mid.copy(name = "Duplicate"), mid.url))
        assertFalse(r.recordFallbackAttempt(fast, mid.url))
        assertTrue(r.recordFallbackAttempt(high, high.url))
    }

    @Test fun retryOnlyTransientFailures() {
        assertTrue(transientPlaybackFailure("mpv: HTTP/1.1 503 Service Unavailable"))
        assertTrue(transientPlaybackFailure("Connection reset by peer"))
        assertTrue(transientPlaybackFailure("Operation timed out"))
        for (code in listOf(401, 403, 404, 410, 429)) {
            assertFalse(transientPlaybackFailure("HTTP $code\nconnection reset"))
        }
        assertFalse(transientPlaybackFailure("unsupported video codec"))
    }

    @Test fun reconnectManualSourceOnceWithoutSpendingAnotherSource() {
        if (!com.nuvio.app.isWindows) return
        val r = runtime(autoSelected = false)
        r.initialLoadCompleted = true
        r.updatePlaybackSnapshot(PlayerPlaybackSnapshot(positionMs = 300_000L, isLoading = false, isPlaying = true))
        r.updatePlaybackSnapshot(PlayerPlaybackSnapshot(positionMs = 0L))
        assertTrue(r.queueReconnect("timeout", offline = false))
        val request = assertNotNull(r.pendingReconnect)
        assertTrue(r.queueReconnect("timeout", offline = false))
        assertSame(request, r.pendingReconnect)
        r.finishReconnect(request, connected = true)
        assertEquals(300_000L, r.activeInitialPositionMs)
        assertEquals(r.activePlaybackKey, r.reopenedKey)
        assertEquals(failedUrl, r.activeSourceUrl)
        assertNull(r.autoSelectedSourceUrl)
        assertEquals(0, r.sourceFallbackAttempts)
        assertFalse(r.queueReconnect("timeout", offline = false))
    }

    @Test fun reconnectRespectsEpisodeChangesAndRecoveryByEngine() {
        if (!com.nuvio.app.isWindows) return
        val r = runtime(initialPositionMs = 20_000L)
        assertTrue(r.queueReconnect("unavailable", offline = true))
        val request = assertNotNull(r.pendingReconnect)
        assertEquals(20_000L, request.resumeMs)
        r.activeVideoId = "another"
        r.finishReconnect(request, connected = false)
        assertNull(r.errorMessage)
        assertNull(r.reopenedKey)
        assertTrue(r.queueReconnect("timeout", offline = false))
        r.updatePlaybackSnapshot(PlayerPlaybackSnapshot(positionMs = 21_000L, isPlaying = true, isLoading = false))
        r.finishReconnect(assertNotNull(r.pendingReconnect), connected = true)
        assertNull(r.reopenedKey)
        assertNull(r.pendingReconnect)
    }

    @Test fun offlineFailureDoesNotSpendSources() {
        if (!com.nuvio.app.isWindows) return
        val r = runtime()
        assertTrue(r.queueReconnect("offline", offline = true))
        r.finishReconnect(assertNotNull(r.pendingReconnect), connected = false)
        assertEquals("offline", r.errorMessage)
        assertNull(r.reopenedKey)
        assertEquals(0, r.sourceFallbackAttempts)
    }

    @Test fun frozenClockRequiresContinuousInactivity() {
        val watch = PlaybackStallWatch()
        val frame = PlayerPlaybackSnapshot(positionMs = 20_000L, isPlaying = true, isLoading = false, durationMs = 90_000L)
        repeat(31) { assertEquals(it, watch.observe(frame)) }
        assertEquals(0, watch.observe(frame.copy(bufferedPositionMs = 50_000L)))
        assertEquals(0, watch.observe(frame.copy(positionMs = 21_000L)))
        watch.observe(null)
        assertEquals(0, watch.observe(frame.copy(positionMs = 21_000L)))
        val r = runtime()
        r.playerSettingsUiState = settings().copy(streamAutoPlayMode = SMART_QUALITY)
        r.initialLoadCompleted = true
        r.initialSeekApplied = true
        r.updatePlaybackSnapshot(frame)
        assertTrue(r.canWatchFrozenClock())
        r.shouldPlay = false
        assertFalse(r.canWatchFrozenClock())
        assertFalse(r.queueReconnect("timeout", offline = true))
        r.shouldPlay = true
        r.isScrubbingTimeline = true
        assertFalse(r.canWatchFrozenClock())
        assertFalse(r.queueReconnect("timeout", offline = true))
        r.isScrubbingTimeline = false
        r.followingPartyId = "party"
        assertFalse(r.canWatchFrozenClock())
        assertFalse(r.queueReconnect("timeout", offline = true))
    }

    @Test fun simulatedNetworkRecoversOrTimesOut() = kotlinx.coroutines.test.runTest {
        var probes = 0
        assertTrue(awaitPlaybackNetwork(
            condition = { if (probes < 3) NetworkCondition.NoInternet else NetworkCondition.Online },
            refresh = { probes++ }, checking = { false },
        ))
        assertEquals(3, probes)
        probes = 0
        assertFalse(awaitPlaybackNetwork({ NetworkCondition.NoInternet }, { probes++ }, { false }))
        assertEquals(9, probes)
        assertTrue(awaitPlaybackNetwork({ NetworkCondition.ServersUnreachable }, {}, { false }))
        assertFalse(awaitPlaybackNetwork({ NetworkCondition.Online }, {}, { true }))
    }

    private fun settings() = PlayerSettingsUiState(
        streamAutoPlayMode = StreamAutoPlayMode.FIRST_STREAM,
        streamAutoPlayFallbackOnFailure = true,
        autoSwitchPlaybackEngineOnError = false,
        streamReuseLastLinkEnabled = false,
    )

    private fun nextSourceFallbackCandidate(
        streams: List<StreamItem>,
        settings: PlayerSettingsUiState,
        triedKeys: Set<String>,
        failedInfoHash: String? = null,
    ) = nextSourceFallbackCandidate(
        streams = streams,
        settings = settings,
        triedKeys = triedKeys,
        failedAddonId = "test",
        failedInfoHash = failedInfoHash,
        installedAddonNames = setOf("Test"),
        debridEnabled = false,
        activeResolverProviderId = null,
    )

    private fun runtime(autoSelected: Boolean = true, initialPositionMs: Long = 0L) = PlayerScreenRuntime(
        PlayerScreenArgs(
            profileId = 1,
            title = "Movie",
            sourceUrl = failedUrl,
            sourceAudioUrl = null,
            sourceHeaders = emptyMap(),
            sourceResponseHeaders = emptyMap(),
            streamType = null,
            providerName = "Test",
            streamTitle = "Failed",
            streamSubtitle = null,
            initialBingeGroup = null,
            pauseDescription = null,
            onBack = {},
            onOpenInExternalPlayer = null,
            onOpenExternalUrl = null,
            modifier = Modifier,
            logo = null,
            poster = null,
            background = null,
            seasonNumber = null,
            episodeNumber = null,
            episodeTitle = null,
            episodeThumbnail = null,
            contentType = "movie",
            videoId = "tt2026",
            parentMetaId = "tt2026",
            parentMetaType = "movie",
            providerAddonId = "test",
            torrentInfoHash = null,
            torrentFileIdx = null,
            torrentFilename = null,
            torrentTrackers = emptyList(),
            initialPositionMs = initialPositionMs,
            initialProgressFraction = null,
            stream = StreamItem(name = "Failed", url = failedUrl, addonName = "Test", addonId = "test"),
            sourceAutoSelected = autoSelected,
        ),
    ).apply {
        scope = this@SmartStreamTest.scope
        playerSettingsUiState = settings()
    }

    private companion object {
        const val HASH = "0123456789abcdef0123456789abcdef01234567"
    }
}
