package com.nuvio.app.features.party

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.nuvio.app.DesktopTvMode
import com.nuvio.app.LocalDesktopTvMode
import com.nuvio.app.core.ui.NuvioTheme
import kotlinx.coroutines.runBlocking
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.getString
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PartyScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun compactLayoutAndBack() {
        var backs = 0
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    Box(Modifier.size(850.dp, 480.dp).testTag("party")) {
                        // An incomplete code avoids initiating a companion session or preview request.
                        PartyScreen(" ", { backs++ }, {})
                    }
                }
            }
        }
        val screen = compose.onNodeWithTag("party")
        val note = compose.onNodeWithText(runBlocking { getString(Res.string.party_experimental) })
        note.assertIsDisplayed()
        assertTrue(note.fetchSemanticsNode().boundsInRoot.bottom < screen.fetchSemanticsNode().boundsInRoot.bottom)
        compose.onNodeWithText(runBlocking { getString(Res.string.party_join_action) }).assertIsNotEnabled()
        javax.imageio.ImageIO.write(screen.captureToImage().toAwtImage(), "png", java.io.File("build/party-layout.png"))
        compose.onNodeWithContentDescription(runBlocking { getString(Res.string.action_back) }).performClick()
        compose.runOnIdle { assertEquals(1, backs) }
    }

    @Test fun socialSessionKeepsTabsWithoutStandaloneHeader() {
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    Box(Modifier.size(850.dp, 480.dp).testTag("social_party")) {
                        var feed by remember { mutableStateOf(true) }
                        com.nuvio.app.SocialTabsFrame(42.dp, feed, { feed = it },
                            partyContent = { back -> PartyScreen(" ", back, {}) }
                        ) { androidx.compose.material3.Text(if (feed) "A" else "B") }
                    }
                }
            }
        }
        val tab = compose.onNodeWithText(runBlocking { getString(Res.string.party_title) })
        tab.performClick()
        tab.assertIsDisplayed()
        compose.onNodeWithContentDescription(runBlocking { getString(Res.string.action_back) }).assertDoesNotExist()
        compose.onNodeWithText(runBlocking { getString(Res.string.party_join_action) }).assertIsDisplayed()
        compose.onNodeWithText("Feed").assertIsDisplayed()
        javax.imageio.ImageIO.write(compose.onNodeWithTag("social_party").captureToImage().toAwtImage(),
            "png", java.io.File("build/social-party.png"))
        compose.onNodeWithText("Amigos").performClick()
        compose.onNodeWithText("B").assertIsDisplayed()
    }

    @Test fun invitationInputAndSubmit() {
        var submitted = ""
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    Column(Modifier.size(420.dp, 200.dp)) {
                        var code by remember { mutableStateOf("") }
                        val submit = { submitted = code }
                        CodeField(code, { code = it }, submit, remember { FocusRequester() }, true)
                        PartyJoinButton(isValidPartyCode(code), false, submit)
                    }
                }
            }
        }
        val field = compose.onNode(hasSetTextAction())
        val join = compose.onNodeWithText(runBlocking { getString(Res.string.party_join_action) })
        field.performTextInput("abc ")
        join.assertIsNotEnabled()
        field.performTextInput("2345")
        join.assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals("ABC234", submitted) }
    }
}
