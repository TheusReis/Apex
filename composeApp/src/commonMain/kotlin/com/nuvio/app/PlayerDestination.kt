package com.nuvio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.nuvio.app.core.ui.NuvioToastController
import com.nuvio.app.features.party.PartyMedia
import com.nuvio.app.features.party.PartyRepository
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.player.resumeWithContext
import com.nuvio.app.features.watchprogress.WatchProgressRepository
import com.nuvio.app.features.player.ExternalPlayerIntentResult
import com.nuvio.app.features.player.ExternalPlayerPlatform
import com.nuvio.app.features.player.LocalPlayerRouteActive
import com.nuvio.app.features.player.PlayerLaunch
import com.nuvio.app.features.player.PlayerLaunchStore
import com.nuvio.app.features.player.PlayerScreen
import com.nuvio.app.features.watchprogress.ResumePromptRepository
import com.nuvio.app.navigation.NuvioNavigator
import com.nuvio.app.navigation.DetailRoute
import com.nuvio.app.navigation.PlayerRoute

@Composable
internal fun PlayerDestination(
    route: PlayerRoute,
    navController: NuvioNavigator,
    externalPlayerId: String?,
    externalPlayerNotConfiguredText: String,
    externalPlayerFailedText: String,
    onExternalPlayerLaunch: (PlayerLaunch) -> Unit,
    launchExternalPlayer: (ExternalPlayerIntentResult.Success) -> Boolean,
    openExternalStreamUrl: (String) -> Boolean,
    onSystemBackHandlerChanged: (PlayerRoute, (() -> Unit)?) -> Unit,
    onOpenPartyMedia: (PartyMedia) -> Unit,
) {
    val popBack = rememberGuardedPopBackStack(
        navController = navController,
        route = route,
        beforePop = ResumePromptRepository::markPlayerExitedNormally,
    )
    val launch = remember(route.launchId) { PlayerLaunchStore.get(route.launchId) }
    if (launch == null) {
        LaunchedEffect(route.launchId) {
            popBack()
        }
        Box(modifier = Modifier.fillMaxSize())
        return
    }
    val currentFullscreen = com.nuvio.app.core.ui.isFullscreenActionActive()
    val initialFullscreen = remember { currentFullscreen }
    val onBackBase = rememberGuardedPlayerPopBackStack(
        navController = navController,
        route = route,
        beforePop = ResumePromptRepository::markPlayerExitedNormally,
    )
    val goToSeries = remember(navController, route, launch) {
        {
            val existing = navController.routes.dropLast(1).indexOfLast {
                it is DetailRoute && it.id == launch.parentMetaId && it.type == launch.parentMetaType
            }
            if (existing >= 0) {
                repeat(navController.routes.lastIndex - existing) { navController.popBackStack() }
                true
            } else if (navController.popBackStack(expectedRoute = route)) {
                navController.navigate(DetailRoute(launch.parentMetaType, launch.parentMetaId, launch.title))
                true
            } else false
        }
    }
    val onBackToSeriesBase = rememberGuardedPlayerPopBackStack(
        navController, route, ResumePromptRepository::markPlayerExitedNormally, goToSeries,
    )
    val onBack = remember(onBackBase, initialFullscreen, currentFullscreen) {
        { releaseBeforeBack: com.nuvio.app.features.player.PlayerReleaseBeforeBack ->
            if (currentFullscreen != initialFullscreen) {
                com.nuvio.app.core.ui.toggleFullscreenAction()
            }
            onBackBase(releaseBeforeBack)
        }
    }
    val registerSystemBack = remember(route, onSystemBackHandlerChanged) {
        { handler: (() -> Unit)? -> onSystemBackHandlerChanged(route, handler) }
    }
    LaunchedEffect(launch.videoId) {
        launch.videoId?.let { ResumePromptRepository.markPlayerEntered(it) }
    }
    // Apply once after source selection has resolved the most recent progress.
    val startMs = remember(route.launchId) {
        val position = launch.initialPositionMs
        val videoId = launch.videoId
        if (position <= 0L || videoId == null || !PlayerSettingsRepository.uiState.value.smartResume ||
            PartyRepository.state.value.party != null
        ) position else WatchProgressRepository.progressForVideo(
            videoId, launch.parentMetaId, launch.seasonNumber, launch.episodeNumber,
        ).resumeWithContext(position)
    }
    val routeActive = remember(navController, route) { { navController.currentRoute == route } }
    CompositionLocalProvider(
        LocalPlayerRouteActive provides routeActive,
        com.nuvio.app.features.player.LocalStartupTiming provides launch.startupTiming,
    ) {
        PlayerScreen(
            profileId = launch.profileId,
            title = launch.title,
            sourceUrl = launch.sourceUrl,
            sourceAudioUrl = launch.sourceAudioUrl,
            sourceHeaders = launch.sourceHeaders,
            sourceResponseHeaders = launch.sourceResponseHeaders,
            externalSubtitles = launch.externalSubtitles,
            streamType = launch.streamType,
            logo = launch.logo,
            poster = launch.poster,
            background = launch.background,
            seasonNumber = launch.seasonNumber,
            episodeNumber = launch.episodeNumber,
            episodeTitle = launch.episodeTitle,
            episodeThumbnail = launch.episodeThumbnail,
            streamTitle = launch.streamTitle,
            streamSubtitle = launch.streamSubtitle,
            initialBingeGroup = launch.bingeGroup,
            pauseDescription = launch.pauseDescription,
            providerName = launch.providerName,
            providerAddonId = launch.providerAddonId,
            contentType = launch.contentType,
            videoId = launch.videoId,
            parentMetaId = launch.parentMetaId,
            parentMetaType = launch.parentMetaType,
            torrentInfoHash = launch.torrentInfoHash,
            torrentFileIdx = launch.torrentFileIdx,
            torrentFilename = launch.torrentFilename,
            torrentTrackers = launch.torrentTrackers,
            initialPositionMs = startMs,
            initialProgressFraction = launch.initialProgressFraction,
            contentLanguage = launch.contentLanguage,
            subtitleExtras = launch.subtitleExtras,
            launchId = route.launchId,
            sourceFilename = launch.sourceFilename,
            stream = launch.stream,
            sourceFromLinkCache = launch.sourceFromLinkCache,
            sourceAutoSelected = launch.sourceAutoSelected,
            failedSourceKeys = launch.failedSourceKeys,
            onBack = onBack,
            onBackToSeries = { release ->
                if (currentFullscreen != initialFullscreen) com.nuvio.app.core.ui.toggleFullscreenAction()
                onBackToSeriesBase(release)
            },
            onSystemBackHandlerChanged = registerSystemBack,
            onOpenInExternalPlayer = if (externalPlayerSupported) { { request ->
                val playerLaunch = PlayerLaunch(
                    profileId = launch.profileId,
                    title = launch.title,
                    sourceUrl = request.sourceUrl,
                    sourceHeaders = request.sourceHeaders,
                    logo = launch.logo,
                    poster = launch.poster,
                    background = launch.background,
                    seasonNumber = launch.seasonNumber,
                    episodeNumber = launch.episodeNumber,
                    episodeTitle = launch.episodeTitle,
                    episodeThumbnail = launch.episodeThumbnail,
                    streamTitle = request.streamTitle ?: launch.streamTitle,
                    streamSubtitle = launch.streamSubtitle,
                    bingeGroup = launch.bingeGroup,
                    pauseDescription = launch.pauseDescription,
                    providerName = launch.providerName,
                    providerAddonId = launch.providerAddonId,
                    contentType = launch.contentType,
                    videoId = launch.videoId,
                    parentMetaId = launch.parentMetaId,
                    parentMetaType = launch.parentMetaType,
                    initialPositionMs = request.resumePositionMs,
                    subtitleExtras = launch.subtitleExtras,
                )
                onExternalPlayerLaunch(playerLaunch)
                val intentResult = ExternalPlayerPlatform.buildIntent(
                    request = request,
                    playerId = externalPlayerId,
                )
                when (intentResult) {
                    is ExternalPlayerIntentResult.Success -> {
                        val launched = launchExternalPlayer(intentResult)
                        if (!launched) {
                            NuvioToastController.show(externalPlayerFailedText)
                        } else if (externalPlayerId == "infuse") {
                            popBack()
                        }
                    }
                    ExternalPlayerIntentResult.NotConfigured -> {
                        NuvioToastController.show(externalPlayerNotConfiguredText)
                    }
                    ExternalPlayerIntentResult.Failed -> {
                        NuvioToastController.show(externalPlayerFailedText)
                    }
                }
            } } else null,
            onOpenExternalUrl = { url ->
                openExternalStreamUrl(url)
            },
            onOpenPartyMedia = onOpenPartyMedia,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
