package com.nuvio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.dp
import com.nuvio.app.features.player.OpeningOverlay
import com.nuvio.app.features.player.subtitleLoadingStatusMessage
import com.nuvio.app.features.streams.StreamLaunch
import com.nuvio.app.features.streams.StreamsUiState
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.debrid_resolving_stream
import nuvio.composeapp.generated.resources.player_loading_preparing
import nuvio.composeapp.generated.resources.streams_finding_source
import nuvio.composeapp.generated.resources.streams_loading_subtitles
import nuvio.composeapp.generated.resources.youtube_resolving_stream
import org.jetbrains.compose.resources.stringResource

// Lives above navigation so search and native startup share one image request
// and one composition. Only the status crossfades when the route changes.
internal val LocalSharedPlaybackOpening = compositionLocalOf<SharedPlaybackOpening?> { null }

internal class SharedPlaybackOpening {
    var launch by mutableStateOf<StreamLaunch?>(null)
    var playerMessage by mutableStateOf<String?>(null)
    var searchMessage by mutableStateOf<String?>(null)

    @Composable
    fun Render(openingPlayer: Boolean, showStatus: Boolean) {
        val media = launch ?: return
        val display by com.nuvio.app.features.tmdb.rememberPlaybackText(
            media.parentMetaId, media.parentMetaType ?: media.type, media.seasonNumber, media.episodeNumber,
            com.nuvio.app.features.tmdb.PlaybackText(media.title, media.logo, media.episodeTitle, media.pauseDescription),
        )
        OpeningOverlay(
            artwork = media.episodeThumbnail ?: media.background ?: media.poster,
            logo = display.logo,
            title = display.title,
            onBack = {}, // Back and Esc are owned by the current navigation entry.
            horizontalSafePadding = 0.dp,
            modifier = Modifier.zIndex(18f),
            message = when {
                !showStatus -> null
                openingPlayer -> playerMessage ?: stringResource(Res.string.player_loading_preparing)
                else -> searchMessage ?: stringResource(Res.string.streams_finding_source)
            },
        )
    }
}

@Composable
internal fun StreamLoadingScreen(
    launch: StreamLaunch,
    state: StreamsUiState,
    showStatus: Boolean,
    resolvingDebridStream: Boolean,
    resolvingYouTubeStream: Boolean = false,
    onBack: () -> Unit,
    preparingPlayback: Boolean = false,
    /** Replaces the generic preparing text, such as the release automatic fallback is trying. */
    preparingMessage: String? = null,
) {
    val message = when {
        !showStatus -> null
        resolvingDebridStream -> stringResource(Res.string.debrid_resolving_stream)
        resolvingYouTubeStream -> stringResource(Res.string.youtube_resolving_stream)
        preparingPlayback -> preparingMessage ?: stringResource(Res.string.player_loading_preparing)
        state.overlayMessage == stringResource(Res.string.streams_loading_subtitles) -> subtitleLoadingStatusMessage()
        state.overlayMessage != null -> state.overlayMessage
        state.autoPlayStream != null -> stringResource(Res.string.player_loading_preparing)
        isDesktop -> stringResource(Res.string.player_loading_preparing)
        else -> stringResource(Res.string.streams_finding_source)
    }
    OpeningOverlay(
        artwork = (if (isDesktop) launch.episodeThumbnail else null) ?: launch.background ?: launch.poster,
        logo = launch.logo,
        title = launch.title,
        onBack = onBack,
        horizontalSafePadding = 0.dp,
        message = message,
    )
}
