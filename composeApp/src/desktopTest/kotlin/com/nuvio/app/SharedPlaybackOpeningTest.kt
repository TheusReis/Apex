package com.nuvio.app

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.features.streams.StreamLaunch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.player_loading_preparing
import nuvio.composeapp.generated.resources.streams_finding_source
import org.jetbrains.compose.resources.stringResource
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SharedPlaybackOpeningTest {
    @Test fun playbackKeepsTheSameTitleWhileOnlyStatusChanges() =
        runDesktopComposeUiTest(width = 1720, height = 720) {
            val opening = SharedPlaybackOpening().apply {
                launch = StreamLaunch(1, "movie", "test", null, null, "Movie title",
                    null, null, null, null, null, null, null)
            }
            var player by mutableStateOf(false)
            var search = ""
            var preparing = ""
            setContent {
                NuvioTheme {
                    search = stringResource(Res.string.streams_finding_source)
                    preparing = stringResource(Res.string.player_loading_preparing)
                    opening.Render(player, true)
                }
            }
            waitForIdle()
            onNodeWithText(search).assertIsDisplayed()
            val title = onNodeWithText("Movie title").fetchSemanticsNode()
            val id = title.id
            val bounds = title.boundsInRoot
            mainClock.autoAdvance = false
            runOnIdle { player = true }
            repeat(20) {
                mainClock.advanceTimeByFrame()
                val current = onNodeWithText("Movie title").fetchSemanticsNode()
                assertEquals(id, current.id)
                assertEquals(bounds.center.x, current.boundsInRoot.center.x, 0.5f)
                assertEquals(bounds.center.y, current.boundsInRoot.center.y, 0.5f)
            }
            mainClock.autoAdvance = true
            onNodeWithText(preparing).assertIsDisplayed()
            onNodeWithText(search).assertDoesNotExist()
            runOnIdle { opening.playerMessage = "Buscando outra fonte…" }
            onNodeWithText("Buscando outra fonte…").assertIsDisplayed()
            assertEquals(id, onNodeWithText("Movie title").fetchSemanticsNode().id)
            runOnIdle { opening.launch = null }
            onNodeWithText("Movie title").assertDoesNotExist()
        }
}
