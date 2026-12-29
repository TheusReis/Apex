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
import com.nuvio.app.features.party.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO
import kotlin.test.*

/** Real Social RPCs over loopback. Only Trakt and the upstream playback service are simulated. */
class SocialRoomClientsTest {
    @get:Rule val compose = createComposeRule()

    private class Client(val user: String, val url: String, val host: Client? = null) : RoomServices {
        override val state = MutableStateFlow(PartyUiState())
        override val canUse = true
        val joined = mutableListOf<String>()
        val removed = mutableListOf<String>()
        override suspend fun disconnect(id: String) {
            assertEquals(id, state.value.party?.id)
            state.value = PartyUiState()
        }
        override fun removedFromParty(partyId: String) {
            assertEquals(state.value.party?.id, partyId)
            removed += partyId
            state.value = PartyUiState()
        }
        val opened = mutableListOf<PartyMedia>()
        override fun current(profile: Int, user: String) = user == this.user

        private suspend fun post(path: String, data: JsonObject) = withContext(Dispatchers.IO) {
            val conn = URI("$url/$path").toURL().openConnection(java.net.Proxy.NO_PROXY) as HttpURLConnection
            try {
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 3000
                conn.readTimeout = 8000
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.setRequestProperty("x-trakt-token", "local-$user")
                conn.outputStream.use { it.write(data.toString().toByteArray()) }
                check(conn.responseCode == 200) { "Local RPC $path returned ${conn.responseCode}" }
                Json.parseToJsonElement(conn.inputStream.bufferedReader().use { it.readText() }).jsonObject
            } finally { conn.disconnect() }
        }
        fun mutual(enabled: Boolean) = kotlinx.coroutines.runBlocking {
            post("fixture/mutual", buildJsonObject { put("enabled", enabled) })
        }
        override suspend fun session(profile: Int, user: String) = post("functions/v1/social", buildJsonObject {
            put("action", "room_session")
            put("username", user)
        })
        override suspend fun request(ticket: String, action: String, data: JsonObject) =
            post(if (action.startsWith("group_")) "rest/v1/rpc/social_group" else "rest/v1/rpc/social_room", buildJsonObject {
                put("p_ticket", ticket)
                put("p_action", action)
                put("p_data", data)
            })

        override suspend fun join(code: String): PartyError? {
            joined += code
            val source = host?.state?.value?.party ?: return PartyError.NotFound
            if (code != source.code) return PartyError.NotFound
            val party = source.copy(members = source.members + PartyMember(user, user))
            host.state.value = PartyUiState(party)
            state.value = PartyUiState(party.copy(memberId = user))
            return null
        }
    }

    @Test fun codeCompatibility() {
        assertEquals(6, roomCodeType("ABC234"))
        assertEquals(10, roomCodeType("0ABCDEF789"))
        assertNull(roomCodeType("000000"))
        assertNull(roomCodeType("123456789X"))
        assertNull(roomCodeType("ABCD"))
    }

    @Test fun createInviteAcceptChatAndStart() {
        val deno = System.getenv("NUVIO_TEST_DENO")
        assumeTrue("Run scripts/test-social-rooms.ps1 for the loopback test", !deno.isNullOrBlank())
        val process = ProcessBuilder(deno, "run", "--cached-only", "--allow-env", "--allow-sys",
            "--allow-read", "--allow-write", "--allow-net=127.0.0.1", "--no-lock", "--config", "social/deno.json",
            "social/friendship_local_test.mjs", "--room-clients")
            .directory(File("..")).redirectError(ProcessBuilder.Redirect.INHERIT).start()
        try {
            val reader = process.inputStream.bufferedReader()
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(25)
            while (!reader.ready() && process.isAlive && System.nanoTime() < deadline) Thread.sleep(50)
            check(reader.ready()) { "Local database did not start" }
            val url = reader.readLine()
            check(url.matches(Regex("http://127[.]0[.]0[.]1:[0-9]+")))
            exercise(url)
        } finally {
            process.outputStream.close()
            if (!process.waitFor(5, TimeUnit.SECONDS)) process.destroyForcibly()
        }
    }

    private fun exercise(url: String) {
        val ana = Client("ana", url)
        val bia = Client("bia", url, ana)
        var active by mutableStateOf(ana)
        var home by mutableStateOf(false)
        lateinit var a: SocialRooms
        lateinit var b: SocialRooms
        compose.setContent {
            NuvioTheme {
                a = rememberRooms(true, 1, "ana", false, { ana.opened += it }, ana)!!
                b = rememberRooms(true, 2, "bia", false, { bia.opened += it }, bia)!!
                val model = if (active == ana) a else b
                key(active) {
                    CompositionLocalProvider(LocalSocialRooms provides model, LocalSocialParty provides true) {
                        Box(Modifier.size(920.dp, 520.dp).testTag("client").background(ProfileBackground).padding(12.dp)) {
                            Column {
                                RoomCapsule(1f, false) { model.expanded = true }
                                if (!home && active.state.collectAsState().value.party == null) {
                                    SocialRoomPage({}, { active.opened += it }) { home = true }
                                }
                            }
                            RoomOverlay { active.opened += it }
                        }
                    }
                }
            }
        }
        fun waitFor(condition: () -> Boolean) {
            compose.waitUntil(timeoutMillis = 24000) {
                check(!a.offline && !b.offline) { "Local RPC failed" }
                check(a.problem.isEmpty() && b.problem.isEmpty()) { "Host ${a.problem}, guest ${b.problem}" }
                condition()
            }
            compose.waitForIdle()
        }
        fun capture(name: String) {
            ImageIO.write(compose.onNodeWithTag("client").captureToImage().toAwtImage(), "png",
                File("build/social-$name.png"))
        }

        waitFor { a.snapshot.isNotEmpty() && b.snapshot.isNotEmpty() && !a.refreshingFriends }
        assertTrue(a.friends.isEmpty() && b.friends.isEmpty())
        // Both tickets predate the follow-back. Opening invitations must renew authorization.
        ana.mutual(true)
        compose.runOnIdle { b.directory(true) }
        waitFor { !b.refreshingFriends && b.friends.singleOrNull()?.slug == "ana-canonical" }
        compose.runOnIdle { b.directory(false) }
        compose.runOnIdle { a.refreshFriends() }
        waitFor { !a.refreshingFriends && a.friends.singleOrNull()?.slug == "bia-canonical" }
        compose.runOnIdle { b.act("group_create", "name", "Cinema") }
        waitFor { !b.busy && b.selectedGroup.isNotEmpty() }
        val group = b.selectedGroup
        compose.runOnIdle { b.act("group_invite", "group", group, mapOf("slug" to "ana")) }
        waitFor { !b.busy && b.groups.single().roomRows("members").size == 2 }
        compose.runOnIdle { a.inboxVisible = true; a.act("poll") }
        waitFor { !a.busy && a.unread && a.inbox.singleOrNull()?.str("group") == group }
        val inviteId = a.inbox.single().str("id")
        compose.runOnIdle { a.act("inbox_read", "ids", inviteId) }
        waitFor { !a.busy && !a.unread && a.inbox.single().str("active") == "true" }
        compose.runOnIdle { a.inboxVisible = false; a.act("group_accept", "group", group, mapOf("invite" to inviteId)) }
        waitFor { !a.busy && a.groups.singleOrNull()?.str("accepted") == "true" }
        val playing = PartyMedia("movie", "tt001", "movie", title = "Grupo")
        compose.runOnIdle {
            a.startPlayerGroup("not-a-member") { fail("Unknown group") }
            a.startPlayerGroup(group) {
                ana.state.value = PartyUiState(ActiveParty("group-party", "ABC234", "ana", "ana",
                    listOf(PartyMember("ana", "ana")), emptyMap(), playing, 8, true))
                true
            }
        }
        waitFor { !a.busy && a.ownStream == "ABC234" }
        compose.runOnIdle { b.act("poll") }
        waitFor { !b.busy }
        assertTrue(b.incoming.isEmpty())
        compose.runOnIdle { b.act("group_join", "group", group) }
        waitFor { !b.busy && b.activeGroup == group }
        assertNull(bia.state.value.party)
        compose.runOnIdle {
            b.startPlayerGroup(group) {
                bia.state.value = PartyUiState(ActiveParty("bia-party", "DEF567", "bia", "bia",
                    listOf(PartyMember("bia", "bia")), emptyMap(), playing.copy(title = "Outro"), 8, true))
                true
            }
        }
        waitFor { !b.busy && b.ownStream == "DEF567" }
        assertEquals(2, b.snapshot.roomRows("members").count { it.obj("stream").isNotEmpty() })
        compose.runOnIdle { b.selectStream("ABC234") {} }
        waitFor { !b.busy && bia.state.value.party?.id == "group-party" }
        assertEquals(b.room, a.room)
        assertEquals(group, b.activeGroup)
        assertEquals(playing, bia.state.value.party?.media)
        compose.runOnIdle {
            val member = b.groups.single().roomRows("members").single { it.str("self") == "false" }
            b.act("group_remove_member", "group", group, mapOf("memberId" to member.str("memberId")))
        }
        waitFor { !b.busy && b.host && a.room.isEmpty() && ana.state.value.party == null }
        assertEquals(listOf("group-party"), ana.removed)
        assertEquals(group, b.activeGroup)
        waitFor { bia.state.value.party == null }
        compose.runOnIdle {
            b.act("leave")
            bia.joined.clear()
            bia.state.value = PartyUiState()
        }
        waitFor { !b.busy && b.room.isEmpty() && a.room.isEmpty() }
        assertEquals("", b.activeGroup)
        assertEquals(group, b.groups.single().str("id"))
        compose.onNodeWithText("Código da sessão").assertDoesNotExist()
        compose.onNodeWithText("Para criar uma sessão, abra o player.").assertDoesNotExist()
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        compose.onNodeWithText("Amigos mútuos").assertDoesNotExist()
        compose.onNodeWithContentDescription("Atualizar amigos").assertDoesNotExist()
        capture("entry")
        compose.onNodeWithText("Entrar na sala").performClick()
        compose.onNodeWithText("Criar sala").assertDoesNotExist()
        compose.onNode(hasSetTextAction()).performTextReplacement("abc 234")
        compose.onNodeWithText("Entrar").assertIsEnabled()
        compose.onNode(hasSetTextAction()).performTextReplacement("A1234BC567")
        compose.onNodeWithText("Entrar").assertIsEnabled()
        capture("code")
        compose.onNodeWithText("Voltar").performClick()
        ana.mutual(false)
        compose.runOnIdle { a.refreshFriends() }
        waitFor { !a.refreshingFriends && a.friends.isEmpty() }
        ana.mutual(true)
        compose.onNodeWithText("Criar sala").performClick()
        waitFor { a.waiting && !a.busy && !a.refreshingFriends && a.friends.size == 1 }
        compose.onNodeWithContentDescription("Atualizar amigos").performClick()
        waitFor { !a.refreshingFriends }
        compose.onNodeWithText("Convidar").performClick()
        waitFor { !a.busy && a.snapshot["sent"] is JsonArray }
        compose.runOnIdle { active = bia; home = true }
        waitFor { b.incoming.size == 1 }
        capture("invite")
        compose.onNodeWithText("Aceitar").performClick()
        waitFor { b.waiting && !b.busy && b.expanded }
        assertEquals(a.room, b.room)
        assertTrue(a.host && !b.host)
        compose.onNodeWithText("Participantes · 2").assertIsDisplayed()
        compose.onNodeWithText("Fechar").performClick()
        compose.runOnIdle { home = false }
        compose.onNode(hasSetTextAction()).performTextReplacement("Vamos assistir?")
        compose.onNodeWithText("Enviar").performClick()
        waitFor { a.snapshot.roomRows("messages").singleOrNull()?.str("body") == "Vamos assistir?" }
        compose.runOnIdle { active = ana }
        compose.onNodeWithText("Participantes · 2").assertIsDisplayed()
        capture("together")
        compose.onNodeWithText("Votação · 0").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("Duna")
        compose.onNodeWithText("Sugerir").performClick()
        waitFor { b.snapshot.roomRows("members").any { it.str("suggestion") == "Duna" } }
        compose.runOnIdle { active = bia }
        compose.onNodeWithText("Votação · 1").performClick()
        compose.onNodeWithText("Votar").performClick()
        waitFor { a.snapshot.roomRows("members").any { it.str("votes") == "1" } }
        capture("vote")
        compose.runOnIdle { active = ana }
        compose.onNodeWithText("Transferir").performClick()
        compose.onNodeWithText("Confirmar").performClick()
        waitFor { !a.host && b.host }
        compose.runOnIdle { active = bia }
        compose.onNodeWithText("Transferir").performClick()
        compose.onNodeWithText("Confirmar").performClick()
        waitFor { a.host && !b.host }
        compose.runOnIdle { active = ana }
        compose.onNodeWithText("Escolher título").assertDoesNotExist()
        val media = PartyMedia("movie", "tmdb:1", "movie", title = "Filme de teste")
        var starts = 0
        compose.runOnIdle {
            home = true
            assertTrue(ana.joined.isEmpty() && bia.joined.isEmpty())
            a.startSelectedTitle(true, ana.state.value, null) { fail("Started an existing player") }
            a.startSelectedTitle(true, ana.state.value, "previous") { fail("Started a different room") }
            a.startSelectedTitle(false, ana.state.value, a.room) { fail("Started before loading") }
            b.startSelectedTitle(true, bia.state.value, b.room) { fail("Guest started playback") }
            repeat(2) {
                a.startSelectedTitle(true, ana.state.value, a.room) {
                    starts++
                    ana.state.value = PartyUiState(ActiveParty("local", "XYZ789", "ana", "ana",
                        listOf(PartyMember("ana", "ana")), emptyMap(), media, 8, true))
                }
            }
        }
        waitFor { bia.state.value.party != null }
        assertEquals(1, starts)
        assertEquals(listOf("XYZ789"), bia.joined)
        assertTrue(bia.opened.isEmpty())
        assertEquals(media, bia.state.value.party?.media)
        assertEquals(ana.state.value.party?.id, bia.state.value.party?.id)
        assertEquals(2, bia.state.value.party?.members?.size)
        val play = PartyPlayback(1, "ana", false, 5000, at = 1000, mediaKey = media.key)
        val expected = PartySync.expectedPositionMs(play, 3500)
        assertEquals(PartyCorrection.Seek(7500), PartySync.correction(0, expected, play, false))
        assertEquals(7500L, PartySync.expectedPositionMs(play.copy(paused = true, positionMs = expected), 9000))
        val second = media.copy(metaId = "tt002", title = "Outro filme")
        compose.runOnIdle {
            active = bia
            val guest = requireNotNull(bia.state.value.party)
            bia.state.value = PartyUiState(guest.copy(media = second))
            b.expanded = true
        }
        compose.waitForIdle()
        compose.onNodeWithText("Outro filme").assertIsDisplayed()
        capture("changed-title")
        compose.onNodeWithText("Assistir com a sessão").performClick()
        compose.runOnIdle {
            assertEquals(listOf(second), bia.opened)
            ana.state.value = PartyUiState()
        }
        waitFor { a.room.isEmpty() && b.room.isEmpty() }
        assertEquals(1, bia.joined.size)
        assertEquals(listOf(second), bia.opened)
    }
}
