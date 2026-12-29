package com.nuvio.app.features.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay

// The desktop controller is reused. Each attachment needs its own polling
// coroutine so that in-flight reads and callbacks expire together on a switch.
@Composable
internal fun DesktopPlaybackSnapshots(
    sourceUrl: String,
    playbackHeaders: Map<String, String>,
    clearKeys: String?,
    attachmentKey: String? = null,
    read: suspend () -> Pair<PlayerPlaybackSnapshot, Boolean>?,
    onSnapshot: (PlayerPlaybackSnapshot) -> Unit,
    onPaused: (Boolean) -> Unit,
) {
    LaunchedEffect(sourceUrl, playbackHeaders, clearKeys, attachmentKey) {
        while (true) {
            read()?.let { (snapshot, paused) ->
                onSnapshot(snapshot)
                onPaused(paused)
            }
            delay(250L)
        }
    }
}
