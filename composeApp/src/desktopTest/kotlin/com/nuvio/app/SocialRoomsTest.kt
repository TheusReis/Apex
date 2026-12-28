package com.nuvio.app

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.features.party.LocalSocialParty
import kotlinx.serialization.json.*
import org.junit.Rule
import kotlin.test.*

class SocialRoomsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun hostCanBrowseAndInspectRoom() {
        val initial = Json.parseToJsonElement("""{"room":"demo","host":true,"code":"0123456789",
            "members":[{"name":"Ana","host":true},{"name":"Bia"}],
            "messages":[{"name":"Bia","body":"Vamos assistir?"}]}""").jsonObject
        var chose = false
        compose.setContent {
            val scope = rememberCoroutineScope()
            val rooms = remember { SocialRooms(-1, "demo", scope, initial) }
            NuvioTheme {
                CompositionLocalProvider(LocalSocialRooms provides rooms, LocalSocialParty provides true) {
                    Box(Modifier.size(900.dp, 520.dp).testTag("waiting")) {
                        Column {
                            RoomCapsule(1f, false) { rooms.expanded = true }
                            SocialRoomPage({}, {}, { chose = true })
                        }
                        RoomOverlay {}
                    }
                }
            }
        }
        compose.onNodeWithText("Participantes · 2").assertIsDisplayed()
        compose.onNodeWithText("Bia   Vamos assistir?").assertIsDisplayed()
        javax.imageio.ImageIO.write(compose.onNodeWithTag("waiting").captureToImage().toAwtImage(),
            "png", java.io.File("build/social-room.png"))
        compose.onNodeWithText("Escolher título").performClick()
        compose.runOnIdle { assertTrue(chose) }
        compose.onNodeWithText("Cancelar início automático").assertIsDisplayed()
        compose.onNodeWithTag("room_capsule").performClick()
        compose.onNodeWithText("Fechar").assertIsDisplayed().performClick()
    }

    @Test fun pendingInviteCanBeDismissedWithoutRejecting() {
        val initial = Json.parseToJsonElement("""{"incoming":[{"id":"abc","name":"Ana"}]}""").jsonObject
        lateinit var model: SocialRooms
        compose.setContent {
            val scope = rememberCoroutineScope()
            model = remember { SocialRooms(-1, "demo", scope, initial) }
            NuvioTheme {
                CompositionLocalProvider(LocalSocialRooms provides model) { Box { RoomOverlay {} } }
            }
        }
        compose.onNodeWithText("Aceitar").assertIsDisplayed()
        compose.onNodeWithText("Depois").performClick()
        compose.onNodeWithText("Aceitar").assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, model.incoming.size) }
    }
}
