package com.nuvio.app

import androidx.compose.foundation.background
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
import org.jetbrains.compose.resources.decodeToImageBitmap
import kotlin.test.*

class SocialRoomsTest {
    @Test fun acceptsOnlyKnownRoomInvitations() {
        kotlin.test.assertEquals("AB12345678", roomInputCode(" apex-watch://room/ab12345678 "))
        kotlin.test.assertEquals("K7M2QX", roomInputCode("https://nuvio.tv/party/K7M2QX"))
        kotlin.test.assertEquals("K7M2QX", roomInputCode("k7m-2qx"))
        listOf("https://other/party/K7M2QX", "apex-watch://room/1234567890/extra", "apex-watch://room/123456789Z")
            .forEach { kotlin.test.assertNull(roomCodeType(roomInputCode(it))) }
    }
    @get:Rule val compose = createComposeRule()

    @OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
    @Test fun groupStreamsPreview() {
        val portraits = listOf("TheusReis","Kaye","Kevin Schaub").mapIndexedNotNull { i, name ->
            val file = java.io.File("../build/demo-avatars/avatar-$i.png")
            if (file.isFile) name to file.readBytes().decodeToImageBitmap() else null
        }.toMap()
        val demo = Json.parseToJsonElement("""{"room":"r","groupId":"g","groups":[{"id":"g","name":"Cinema"}],
            "members":[{"name":"TheusReis","self":true,"stream":{"title":"Supernatural · T1 E7","playback":"ABC234"}},
            {"name":"Kaye","stream":{"title":"Homem-Aranha","playback":"DEF567"}},{"name":"Kevin Schaub"}]}""").jsonObject
        compose.setContent {
            val scope = rememberCoroutineScope()
            val rooms = remember { SocialRooms(-1,"demo",scope,demo).apply { expanded = true } }
            CompositionLocalProvider(LocalDemoPortraits provides portraits, LocalSocialRooms provides rooms, LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                NuvioTheme {
                    Box(Modifier.size(426.dp, 530.dp).testTag("streams")) {
                        RoomCapsule(1f, false) {}
                        RoomOverlay {}
                    }
                }
            }
        }
        compose.onAllNodesWithText("Assistir").assertCountEquals(2)
        compose.onNodeWithText("Sair da sessão").assertIsDisplayed()
        javax.imageio.ImageIO.write(compose.onNodeWithTag("streams").captureToImage().toAwtImage(),
            "png", java.io.File("build/social-group-streams.png"))
        compose.onAllNodesWithText("Assistir")[1].performClick()
        compose.onNodeWithText("Trocar").assertIsDisplayed()
    }

    @Test fun groupCoverFollowsLiveStreams() {
        val demo = Json.parseToJsonElement("""{"id":"g","name":"Cinema","room":"r","accepted":true,
            "members":[{"name":"TheusReis","accepted":true,"stream":{"title":"Supernatural · T1 E7","art":"tt0460681"}},
            {"name":"Kaye","accepted":true,"stream":{"title":"Homem-Aranha","art":"tt0145487"}}]}""").jsonObject
        val preview = System.getenv("NUVIO_GROUP_PREVIEW") == "1"
        var live by mutableStateOf(true)
        compose.setContent {
            val scope = rememberCoroutineScope()
            val rooms = remember { SocialRooms(-1,"demo",scope) }
            val group = if (live) demo else Json.parseToJsonElement("""{"name":"Cinema","id":"g","accepted":true,
                "cover":"tt0816692","progress":{"media":"tt5753856"},"members":[{"name":"TheusReis","accepted":true},
                {"name":"Kaye","accepted":true}]}""").jsonObject
            NuvioTheme {
                Box(Modifier.width(640.dp).testTag("cover")) {
                    GroupHeader(rooms, if (preview) group else Json.parseToJsonElement(group.toString().replace("tt","xx")).jsonObject,
                        hero = true, actions = { RoomAction(if (live) "Entrar na sessão" else "Assistir juntos", true) {} })
                }
            }
        }
        fun capture(name: String) {
            if (preview) repeat(10) { Thread.sleep(250); compose.waitForIdle() }
            javax.imageio.ImageIO.write(compose.onNodeWithTag("cover").captureToImage().toAwtImage(),
                "png", java.io.File("build/social-cover-$name.png"))
        }
        compose.onNodeWithText("Supernatural", substring = true).assertIsDisplayed()
        capture("first")
        compose.mainClock.advanceTimeBy(8100)
        compose.onNodeWithText("Homem-Aranha", substring = true).assertIsDisplayed()
        capture("next")
        compose.runOnIdle { live = false }
        compose.onNodeWithText("Homem-Aranha", substring = true).assertDoesNotExist()
        capture("idle")
    }

    @Test fun privacyDefaultsHonorOptOutAndHidePause() {
        val empty = buildJsonObject {}
        assertEquals(PresencePrivacy(true, true, true), PresencePrivacy.read(empty, null))
        assertFalse(PresencePrivacy.read(empty, false).playback)
        assertFalse(PresencePrivacy.read(buildJsonObject { put("showPlayback", false) }, true).playback)
        val masked = buildJsonObject {
            put("status", "watching")
            put("activity", buildJsonObject { put("title", "Dark"); put("state", "active") })
        }
        assertEquals("Dark", masked.socialPlayback()?.label)
    }

    @Test fun socialPrivacyAndActivation() {
        var initial by mutableStateOf(true)
        var cancelled = false
        compose.setContent {
            CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                NuvioTheme {
                    Box(Modifier.size(1024.dp, 768.dp).testTag("privacy")) {
                        SocialStatusPage {
                            key(initial) {
                                SocialEditor(buildJsonObject {
                                    put("active", !initial)
                                    put("prefs", buildJsonObject { put("share", !initial) })
                                }, -1, "ana", { cancelled = true }, {})
                            }
                        }
                    }
                }
            }
        }
        fun capture(name: String) {
            compose.waitForIdle()
            javax.imageio.ImageIO.write(compose.onNodeWithTag("privacy").captureToImage().toAwtImage(),
                "png", java.io.File("build/social-$name.png"))
        }
        compose.onNodeWithText("Ativar Social").assertIsDisplayed()
        compose.onNodeWithText("Mostrar quando estou online").assertIsOn()
        compose.onNodeWithText("Mostrar o que estou assistindo").assertIsOn()
        compose.onNodeWithText("Mostrar quando pauso o vídeo").assertIsOn()
        capture("activation")
        compose.onNodeWithText("Agora não").performClick()
        assertTrue(cancelled)
        compose.runOnIdle { initial = false }
        compose.onNodeWithText("Salvar alterações").assertIsDisplayed()
        capture("privacy")
        compose.onNodeWithText("Mostrar quando estou online").performClick()
        compose.onNodeWithText("Mostrar o que estou assistindo").assertIsOff().assertIsNotEnabled()
        compose.onNodeWithText("Mostrar quando pauso o vídeo").assertIsOff().assertIsNotEnabled()
        capture("privacy-hidden")
        compose.onNodeWithText("Mostrar quando estou online").performClick()
        compose.onNodeWithText("Mostrar quando pauso o vídeo").assertIsOn()
        compose.onNodeWithText("Mostrar o que estou assistindo").performClick()
        compose.onNodeWithText("Mostrar quando pauso o vídeo").assertIsNotEnabled()
    }

    @Test fun playbackPresenceOnlySharesDisplayMetadata() {
        val media = com.nuvio.app.features.party.PartyMedia("series", "tt5753856", "series",
            "secret-video", 2, 5, "Dark", poster = "https://example.invalid")
        val activity = assertNotNull(media.socialPlayback(paused = true))
        assertEquals("Pausado · Dark · T2 E5", activity.label)
        val info = buildJsonObject {
            put("activity", activity.payload())
            put("status", "room")
        }
        assertEquals(activity, info.socialPlayback())
        assertFalse("secret-video" in info.toString())
        assertFalse("https:" in info.toString())
        assertNull(media.copy(title = "https://example.invalid").socialPlayback(false))
        assertNull(JsonObject(info + ("status" to JsonPrimitive("offline"))).socialPlayback())
        assertNull(buildJsonObject { put("status", "watching") }.socialPlayback())
    }

    @Test fun searchAndInboxCirclesFlankDockAndCollapseWithIt() {
        com.nuvio.app.controller.ControllerManager.forceDeactivateController()
        compose.mainClock.autoAdvance = false
        try {
            compose.setContent {
                val scope = rememberCoroutineScope()
                val rooms = remember { SocialRooms(-1, "demo", scope) }
                NuvioTheme {
                    CompositionLocalProvider(LocalSocialRooms provides rooms) {
                        TvModernSidebar(HtpcTab.Home, {}, collapseAfterMillis = 400)
                    }
                }
            }
            val dock = compose.onNodeWithTag("htpc_icon_dock", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val button = compose.onNodeWithTag("htpc_inbox_button", useUnmergedTree = true)
            val circle = button.fetchSemanticsNode().boundsInRoot
            val search = compose.onNodeWithTag("htpc_search_surface", useUnmergedTree = true)
            val left = search.fetchSemanticsNode().boundsInRoot
            assertTrue(left.right < dock.left && circle.left > dock.right)
            assertEquals(circle.left - dock.right, dock.left - left.right, 1f)
            assertEquals(circle.width, left.width, 1f)
            assertEquals(circle.height, left.height, 1f)
            assertEquals(circle.center.y, left.center.y, 1f)
            assertEquals(circle.width, circle.height, 1f)
            assertEquals(dock.height, circle.height, 1f)
            assertEquals(dock.center.y, circle.center.y, 1f)
            compose.mainClock.advanceTimeBy(950)
            button.assertDoesNotExist()
            search.assertDoesNotExist()
        } finally { compose.mainClock.autoAdvance = true }
    }

    @OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
    @Test fun groupsAndQuickSessionShareNavigation() {
        val preview = System.getenv("NUVIO_GROUP_PREVIEW") == "1"
        val portraits = listOf("Ana", "Bia", "João").mapIndexedNotNull { index, person ->
            val file = java.io.File("../build/demo-avatars/avatar-$index.png")
            if (!preview || !file.isFile) null else person to file.readBytes().decodeToImageBitmap()
        }.toMap()
        val data = """{"unread":true,"inbox":[
            {"id":"f","kind":"follow","actor":"marina","slug":"marina","minutes":1,"follower":"42"},
            {"id":"a","kind":"session","title":"Cinema de sexta","actor":"Bia","minutes":2,"active":true},
            {"id":"b","kind":"group","title":"Clube do terror","actor":"João","minutes":48,"active":true},
            {"id":"c","kind":"session","actor":"Ana","minutes":210,"read":true}
        ],"groups":[
            {"id":"1","name":"Cinema de sexta","owner":true,"accepted":true,"cover":"tt0816692","picture":"tt1375666",
             "members":[{"name":"Ana","self":true,"owner":true,"accepted":true,"online":true},
              {"name":"Bia","memberId":"b","accepted":true,"online":true},{"name":"João","memberId":"j","accepted":true},{"name":"Pedro","accepted":false}],
             "progress":{"name":"Dark","media":"tt5753856","kind":"series","season":2,"episode":5,"position":"1934000","duration":"3300000"},
             "titles":[{"kind":"movie","media":"tt1160419","name":"Duna"},
                       {"kind":"series","media":"tt0944947","name":"Game of Thrones"},
                       {"kind":"movie","media":"tt1856101","name":"Blade Runner 2049"},
                       {"kind":"movie","media":"tt6751668","name":"Parasita"},
                       {"kind":"series","media":"tt2861424","name":"Rick e Morty"},
                       {"kind":"movie","media":"tt0816692","name":"Interestelar"},
                       {"kind":"movie","media":"tt0133093","name":"Matrix"}]},
            {"id":"2","name":"Clube do terror","accepted":true,"room":"active","title":"Alien","cover":"tt0078748","picture":"tt1396484",
             "members":[{"name":"Bia","accepted":true,"online":true,"stream":{"title":"Supernatural · T1 E7","art":"tt0460681"}},
             {"name":"Ana","accepted":true,"online":true,"stream":{"title":"Homem-Aranha","art":"tt0145487"}}]},
            {"id":"3","name":"Família","accepted":true,"cover":"tt0910970","picture":"tt1049413",
             "members":[{"name":"João","accepted":true},{"name":"Bia","accepted":true,"online":true},{"name":"Ana","accepted":true},{"name":"Pedro","accepted":true}]}
        ]}"""
        val sample = Json.parseToJsonElement(if (preview) data else data.replace("tt", "demo")).jsonObject
        compose.setContent {
            val scope = rememberCoroutineScope()
            val rooms = remember { SocialRooms(-1, "demo", scope, sample) }
            NuvioTheme {
                CompositionLocalProvider(LocalSocialRooms provides rooms, LocalDemoPortraits provides portraits) {
                    Box(Modifier.size(1140.dp, 874.dp).testTag("groups")) {
                        SocialTabsFrame(HtpcChromeHeight, true, {}, partyContent = { SocialRoomPage(it, {}, {}) },
                            groupContent = { SocialGroupsPage(rooms, it, mapOf("bia" to FriendshipLevel(108000000, 6), "joão" to FriendshipLevel(270000000, 15))) }) {}
                        var tab by remember { mutableStateOf(HtpcTab.Social) }
                        val search = remember { com.nuvio.app.features.search.DockSearchState(mutableStateOf("")) }
                        TvModernSidebar(tab, { tab = it }, collapseAfterMillis = 120_000, dockSearch = search)
                        InboxOverlay(rooms)
                    }
                }
            }
        }
        fun capture(name: String) {
            if (preview) {
                repeat(if (name in listOf("group-detail", "group-appearance", "groups")) 16 else 2) {
                    compose.waitForIdle()
                    Thread.sleep(300L)
                }
            }
            javax.imageio.ImageIO.write(compose.onNodeWithTag("groups").captureToImage().toAwtImage(),
                "png", java.io.File("build/social-$name.png"))
        }
        compose.onNodeWithContentDescription("Não lida", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Caixa de entrada").performClick()
        compose.onNodeWithText("Seguir de volta").assertIsDisplayed()
        compose.onNodeWithText("3 notificações não lidas").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Marcar como lida").assertCountEquals(3)
        val bell = compose.onNodeWithTag("htpc_inbox_button", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val inbox = compose.onNodeWithTag("inbox_popover", useUnmergedTree = true)
        val panel = inbox.fetchSemanticsNode().boundsInRoot
        assertTrue(panel.top > bell.bottom)
        assertEquals(bell.center.x, panel.center.x, 1f)
        capture("inbox")
        compose.onNodeWithContentDescription("Fechar caixa de entrada").performClick()
        inbox.assertDoesNotExist()
        compose.onNodeWithContentDescription("Não lida", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Grupos").performClick()
        compose.onNodeWithText("Cinema de sexta").assertIsDisplayed()
        capture("groups")
        capture("inbox-circle")
        fun captureDock(name: String) {
            compose.waitForIdle()
            javax.imageio.ImageIO.write(compose.onNodeWithTag("htpc_navigation_header").captureToImage().toAwtImage(),
                "png", java.io.File("build/social-dock-$name.png"))
        }
        captureDock("circles")
        compose.onNodeWithTag("tv_sidebar_search").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("Interestelar")
        compose.onNodeWithText("Interestelar").assertIsDisplayed()
        captureDock("expanded")
        compose.onNodeWithTag("tv_sidebar_social").performClick()
        compose.onNodeWithTag("tv_sidebar_search").assertIsDisplayed()
        compose.onNodeWithContentDescription("Caixa de entrada").performClick()
        capture("followers")
        compose.onNodeWithContentDescription("Fechar caixa de entrada").performClick()
        inbox.assertDoesNotExist()
        compose.onNodeWithContentDescription("Não lida", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("social_group_card_1").performClick()
        compose.onNodeWithText("Retomar").assertIsDisplayed()
        capture("group-detail")
        compose.onNodeWithText("Lista do grupo").assertDoesNotExist()
        compose.onNodeWithText("Adicionar título").assertDoesNotExist()
        compose.onNodeWithText("Integrantes").performClick()
        compose.onNodeWithText("Convites pendentes · 1").assertIsDisplayed()
        capture("group-people")
        compose.onNodeWithContentDescription("Opções de Pedro").performScrollTo().performClick()
        compose.onNodeWithText("Cancelar convite").performClick()
        compose.onNodeWithText("Convidar amigos").performClick()
        compose.onNodeWithText("Convidar amigos mútuos").assertIsDisplayed()
        compose.onNodeWithText("Voltar").performClick()
        compose.onNodeWithContentDescription("Opções de Bia").performClick()
        compose.onNodeWithText("Remover do grupo").performClick()
        compose.onNodeWithText("Remover Bia do grupo?").assertIsDisplayed()
        compose.onNodeWithText("Só você poderá convidá-la de volta", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Confirmar remoção").assertIsDisplayed()
        capture("group-remove")
        compose.onNodeWithText("Cancelar").performClick()
        compose.onNodeWithContentDescription("Opções de Bia").assertIsDisplayed()
        compose.onNodeWithText("Voltar").performClick()
        compose.onNodeWithContentDescription("Opções do grupo").performClick()
        compose.onNodeWithText("Excluir grupo").performClick()
        compose.onNodeWithText("Excluir").assertIsDisplayed()
        compose.onNodeWithText("Cancelar").performClick()
        compose.onNodeWithContentDescription("Opções do grupo").performClick()
        compose.onNodeWithText("Personalizar").performClick()
        if (preview) capture("group-appearance")
        compose.onNodeWithText("Foto do grupo").assertIsDisplayed()
        compose.onNodeWithText("Escolher foto ou GIF do computador").assertIsDisplayed()
        capture("group-local-photo")
        compose.onNodeWithText("Restaurar padrão").performClick()
        compose.onNodeWithText("Cancelar").performClick()
        compose.onNodeWithContentDescription("Alterar capa").assertDoesNotExist()
        compose.onNodeWithTag("group_edit_photo").performClick()
        compose.onNodeWithText("Escolher foto ou GIF do computador").assertIsDisplayed()
        compose.onNodeWithText("Cancelar").performClick()
        compose.onNodeWithText("Meus grupos").performClick()
        compose.onNodeWithTag("social_group_card_2").performClick()
        compose.onNodeWithText("Entrar na sessão").assertIsDisplayed()
        compose.onNodeWithContentDescription("Alterar capa").assertDoesNotExist()
        compose.onNodeWithTag("group_edit_photo").assertDoesNotExist()
        compose.onNodeWithText("Integrantes").performClick()
        compose.onNodeWithText("Convidar amigos").assertIsDisplayed()
        compose.onNodeWithContentDescription("Opções de Bia").assertDoesNotExist()
        compose.onNodeWithText("Voltar").performClick()
        compose.onNodeWithContentDescription("Opções do grupo").performClick()
        compose.onNodeWithText("Personalizar").assertDoesNotExist()
        compose.onNodeWithText("Excluir grupo").assertDoesNotExist()
        compose.onNodeWithText("Sair do grupo").performClick()
        compose.onNodeWithText("Sair deste grupo?").assertIsDisplayed()
        compose.onNodeWithText("Cancelar").performClick()
        compose.onNodeWithText("Sessão rápida").performClick()
        compose.onNodeWithText("Criar sala").assertIsDisplayed()
        val area = compose.onNodeWithTag("quick_session_area").fetchSemanticsNode().boundsInRoot
        val card = compose.onNodeWithTag("quick_session_card").fetchSemanticsNode().boundsInRoot
        assertEquals(area.center.x, card.center.x, 1f)
        assertEquals(area.center.y, card.center.y, 1f)
        assertTrue(card.height < area.height)
        capture("quick80")
    }

    @Test fun waitingRoomVoteAndTransferAreOptional() {
        val initial = Json.parseToJsonElement("""{"room":"demo","code":"0123456789","host":true,
            "members":[{"name":"Ana","host":true,"seat":"a"},{"name":"Bia","seat":"b",
            "option":"opt","suggestion":"Duna","votes":1,"selected":true}]}""").jsonObject
        compose.setContent {
            val scope = rememberCoroutineScope()
            val rooms = remember { SocialRooms(-1, "demo", scope, initial) }
            NuvioTheme {
                CompositionLocalProvider(LocalSocialRooms provides rooms) {
                    Box(Modifier.size(360.dp, 580.dp)) { SocialRoomPage({}, {}, {}) }
                }
            }
        }
        compose.onNodeWithContentDescription("Copiar link da sala").assertIsDisplayed()
        compose.onNodeWithText("Votação · 1").performClick()
        compose.onNodeWithText("Duna").assertIsDisplayed()
        compose.onNodeWithText("Retirar voto").assertIsDisplayed()
        compose.onNodeWithText("Chat da sala").performClick()
        compose.onNodeWithText("Amigos e participantes").performClick()
        compose.onNodeWithText("Transferir").performClick()
        compose.onNodeWithText("Confirmar").assertIsDisplayed()
        compose.onNodeWithText("Cancelar").performClick()
        compose.onNodeWithText("Confirmar").assertDoesNotExist()
    }

    @Test fun compactRoomKeepsCodeVisibleAndOpensPeopleSeparately() {
        val initial = Json.parseToJsonElement("""{"room":"demo","code":"0123456789",
            "members":[{"name":"Ana","host":true},{"name":"Bia"}]}""").jsonObject
        compose.setContent {
            val scope = rememberCoroutineScope()
            val rooms = remember { SocialRooms(-1, "demo", scope, initial) }
            NuvioTheme {
                CompositionLocalProvider(LocalSocialRooms provides rooms) {
                    Box(Modifier.size(360.dp, 520.dp)) { SocialRoomPage({}, {}, {}) }
                }
            }
        }
        compose.onNodeWithText("0123456789").assertIsDisplayed()
        compose.onNodeWithText("Sair").assertIsDisplayed()
        compose.onNodeWithText("Amigos e participantes").performClick()
        compose.onNodeWithText("Participantes · 2").assertIsDisplayed()
        compose.onNodeWithText("Voltar à sala").performClick()
        compose.onNodeWithText("Chat da sala").assertIsDisplayed()
    }

    @Test fun roomPopoverCentersBelowOffsetCapsule() {
        val initial = Json.parseToJsonElement("""{"room":"demo","host":true,"code":"0123456789",
            "members":[{"name":"Ana","host":true}]}""").jsonObject
        compose.setContent {
            val scope = rememberCoroutineScope()
            val rooms = remember { SocialRooms(-1, "demo", scope, initial) }
            NuvioTheme {
                CompositionLocalProvider(LocalSocialRooms provides rooms) {
                    Box(Modifier.size(1100.dp, 580.dp).background(ProfileBackground).testTag("popover_preview")) {
                        Box(Modifier.fillMaxSize().padding(horizontal = 24.dp).padding(top = HtpcChromeHeight)) {
                            SocialRoomPage({}, {}, {})
                        }
                        TvModernSidebar(HtpcTab.Social, {}, collapseAfterMillis = 120_000)
                        RoomOverlay {}
                    }
                }
            }
        }
        val button = compose.onNodeWithTag("room_capsule")
        val bounds = button.fetchSemanticsNode().boundsInRoot
        button.performClick()
        val panel = compose.onNodeWithTag("room_popover", useUnmergedTree = true)
        val popup = panel.fetchSemanticsNode().boundsInRoot
        assertTrue(popup.top > bounds.bottom)
        assertEquals(bounds.center.x, popup.center.x, 1f)
        val inPanel = hasAnyAncestor(hasTestTag("room_popover"))
        val leave = compose.onNode(hasText("Encerrar sala") and inPanel, useUnmergedTree = true)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val heading = compose.onNode(hasText("Participantes · 1") and inPanel, useUnmergedTree = true)
        assertTrue(leave.top > heading.fetchSemanticsNode().boundsInRoot.bottom)
        javax.imageio.ImageIO.write(compose.onNodeWithTag("popover_preview").captureToImage().toAwtImage(),
            "png", java.io.File("build/social-popover.png"))
        compose.onNodeWithText("Fechar").performClick()
        panel.assertDoesNotExist()
    }

    @Test fun hostCanBrowseAndInspectRoom() {
        val initial = Json.parseToJsonElement("""{"room":"demo","host":true,"code":"0123456789",
            "members":[{"name":"Ana","host":true},{"name":"Bia"}],
            "messages":[{"name":"Bia","body":"Vamos assistir?"}]}""").jsonObject
        compose.setContent {
            val scope = rememberCoroutineScope()
            val rooms = remember { SocialRooms(-1, "demo", scope, initial) }
            NuvioTheme {
                CompositionLocalProvider(LocalSocialRooms provides rooms, LocalSocialParty provides true) {
                    Box(Modifier.size(900.dp, 520.dp).testTag("waiting")) {
                        Column {
                            RoomCapsule(1f, false) { rooms.expanded = true }
                            SocialRoomPage({}, {}, {})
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
        compose.onNodeWithText("Escolher título").assertDoesNotExist()
        compose.onNodeWithContentDescription("Copiar código").assertIsDisplayed()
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
