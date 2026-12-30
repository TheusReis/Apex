package com.apex.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.apex.app.core.ui.ApexTheme
import apex.composeapp.generated.resources.Res
import apex.composeapp.generated.resources.party_title
import org.jetbrains.compose.resources.stringResource
import org.junit.Rule
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.util.Base64
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SocialBoardTest {
    @get:Rule val compose = createComposeRule()

    @Test fun liveArtworkFollowsTheViewerAndTheCurrentMovie() {
        fun artwork(rgb: Int): String {
            val image = BufferedImage(16, 9, BufferedImage.TYPE_INT_RGB)
            for (y in 0 until image.height) for (x in 0 until image.width) image.setRGB(x, y, rgb)
            val bytes = ByteArrayOutputStream()
            ImageIO.write(image, "png", bytes)
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(bytes.toByteArray())
        }
        val red = SocialEvent("ana", "", "Assistindo agora", "Vermelho", "red", "movie", artwork = artwork(0xff0000))
        val blue = SocialEvent("bia", "", "Assistindo agora", "Azul", "blue", "movie", artwork = artwork(0x0000ff))
        val rows = mutableStateOf(listOf(red, blue))
        val people = listOf(SocialPerson("ana", "Ana", ""), SocialPerson("bia", "Bia", "")).associateBy { it.slug }
        compose.setContent {
            ApexTheme {
                Box(Modifier.size(960.dp, 480.dp)) {
                    SocialBoard(true, "Amigos mútuos", "", false, emptyList(), emptyList(), rows.value,
                        people, false, "", rememberLazyListState(), {}, {}, {}, {}, null, null, {}, { _, _, _ -> })
                }
            }
        }
        fun checkImage(title: String, expectRed: Boolean) {
            val card = compose.onNodeWithTag("social_watching_card")
            val label = compose.onNodeWithText(title, useUnmergedTree = true)
            compose.waitUntil(5_000) {
                val bounds = card.fetchSemanticsNode().boundsInRoot
                val y = (label.fetchSemanticsNode().boundsInRoot.center.y - bounds.top).toInt()
                val pixels = card.captureToImage().toPixelMap()
                (pixels.width / 2 until pixels.width).any { x ->
                    val color = pixels[x, y]
                    if (expectRed) color.red > .9f && color.blue < .1f else color.blue > .9f && color.red < .1f
                }
            }
        }
        checkImage(red.name, true)
        checkImage(blue.name, false)
        compose.runOnIdle { rows.value = listOf(blue, red) }
        checkImage(blue.name, false)
        checkImage(red.name, true)
        compose.runOnIdle { rows.value = listOf(red) }
        checkImage(red.name, true)
        compose.runOnIdle { rows.value = listOf(blue.copy(person = red.person)) }
        checkImage(blue.name, false)
    }

    @Test fun liveCardCombinesOffPageApexPresenceAndTraktTitleWithoutDuplicates() {
        val friend = SocialPerson("bia", "Bia", "")
        val active = mutableStateOf(true)
        val title = mutableStateOf(false)
        var visited = ""
        compose.setContent {
            ApexTheme {
                Box(Modifier.size(960.dp, 480.dp)) {
                    SocialBoard(
                        true, "Amigos mútuos", "", false, emptyList(), emptyList(),
                        if (title.value) listOf(SocialEvent("bia", "", "Assistindo agora", "Dark", "tt5753856", "series")) else emptyList(),
                        mapOf("bia" to friend), false, "", rememberLazyListState(),
                        {}, {}, {}, {}, null, null, { visited = it }, { _, _, _ -> },
                        apexWatching = if (active.value) mapOf("bia" to SocialPlayback("Uma série · T2 E5", title.value, "", true)) else emptyMap(),
                    )
                }
            }
        }
        compose.onNodeWithText("Uma série · T2 E5").assertIsDisplayed()
        compose.onNodeWithText("Pausado").assertDoesNotExist()
        compose.onNodeWithText("Bia").performClick()
        assertEquals("bia", visited)
        compose.runOnIdle { title.value = true }
        compose.onNodeWithText("Bia").assertIsDisplayed()
        compose.onNodeWithText("Pausado").assertIsDisplayed()
        compose.onNodeWithText("Uma série · T2 E5").assertIsDisplayed()
        compose.onNodeWithText("No player do Apex").assertDoesNotExist()
        compose.runOnIdle { active.value = false }
        compose.onNodeWithText("Dark").assertIsDisplayed()
        compose.runOnIdle { title.value = false }
        compose.onNodeWithText("Ninguém assistindo agora.").assertIsDisplayed()
    }

    @Test
    fun loadingDoesNotMoveTheWatchingCardOrFeed() {
        val busy = mutableStateOf(true)
        val event = SocialEvent("bia", "2026-12-28", "Lista", "Horizonte", "tt1", "movie")
        compose.setContent {
            ApexTheme {
                Box(Modifier.size(960.dp, 420.dp)) {
                    SocialBoard(
                        true, "", "", false, emptyList(), listOf(event), emptyList(), emptyMap(),
                        busy.value, "", rememberLazyListState(), {}, {}, {}, {}, null, null, {}, { _, _, _ -> },
                    )
                }
            }
        }
        val watching = compose.onNodeWithTag("social_watching_card")
        val title = compose.onNodeWithText("Horizonte")
        compose.onNodeWithTag("social_loading").assertIsDisplayed()
        val watchingTop = watching.fetchSemanticsNode().boundsInRoot.top
        val titleTop = title.fetchSemanticsNode().boundsInRoot.top
        compose.runOnIdle { busy.value = false }
        compose.onNodeWithTag("social_loading").assertDoesNotExist()
        assertEquals(watchingTop, watching.fetchSemanticsNode().boundsInRoot.top)
        assertEquals(titleTop, title.fetchSemanticsNode().boundsInRoot.top)
    }

    @Test
    fun newActivityAboveTheViewportKeepsTheReadingPosition() {
        val page = SocialPage()
        val friend = SocialPerson("bia", "Bia", "")
        val events = (1..20).map { index ->
            SocialEvent("bia", "2026-12-${(21-index).toString().padStart(2, '0')}", "Assistiu",
                "Filme $index", "tt$index", "movie")
        }
        page.updatePeople(listOf(friend))
        page.replace("bia", "history", events)
        compose.setContent {
            ApexTheme {
                Box(Modifier.size(960.dp, 420.dp)) {
                    SocialBoard(
                        true, "", "", false, page.people, page.events, emptyList(), mapOf("bia" to friend),
                        false, "", page.scroll, {}, {}, {}, {}, null, null, {}, { _, _, _ -> },
                    )
                }
            }
        }
        compose.runOnIdle { page.scroll.requestScrollToItem(6, 12) }
        val anchor = compose.onNodeWithText("Filme 8").assertIsDisplayed()
        val top = anchor.fetchSemanticsNode().boundsInRoot.top
        compose.runOnIdle {
            val latest = events.first().copy(date = "2026-12-26", id = "tt50", name = "Novidade")
            page.replace("bia", "history", listOf(latest) + events)
        }
        compose.waitForIdle()
        assertEquals(top, anchor.fetchSemanticsNode().boundsInRoot.top)
        compose.runOnIdle { page.scroll.requestScrollToItem(0) }
        compose.onNodeWithText("Novidade").assertIsDisplayed()
    }

    @Test
    fun groupSessionOpensFromSocialOnlyWhenAvailable() {
        val available = mutableStateOf(false)
        val panel = "Convite"
        var title = ""
        compose.setContent {
            ApexTheme {
                title = stringResource(Res.string.party_title)
                SocialBoard(
                    true, "", "", false, emptyList(), emptyList(), emptyList(), emptyMap(),
                    false, "", rememberLazyListState(), {}, {}, {}, {}, null, null, {}, { _, _, _ -> },
                    partyContent = if (available.value) ({ _ -> androidx.compose.material3.Text(panel) }) else null,
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText(title).assertDoesNotExist()
        compose.runOnIdle { available.value = true }
        compose.onNodeWithText(title).assertIsDisplayed().performClick()
        compose.onNodeWithText(panel).assertIsDisplayed()
        compose.onNodeWithText("Amigos").assertIsDisplayed()
        compose.onNodeWithText("Feed").assertIsDisplayed().performClick()
        compose.onNodeWithText(panel).assertDoesNotExist()
    }

    @Test
    fun friendshipLevelAppearsOnTheFriendCardAndOpensTheProfile() {
        val friend = SocialPerson("bia", "Bia", "")
        var visited = ""
        compose.setContent {
            ApexTheme {
                SocialBoard(
                    false, "Amigos mútuos", "", false, listOf(friend), emptyList(), emptyList(),
                    mapOf(friend.slug to friend), false, "", rememberLazyListState(), {}, {}, {}, {},
                    null, null, { visited = it }, { _, _, _ -> },
                    friendshipLevels = mapOf(friend.slug to FriendshipLevel(18_000_000, 1)),
                )
            }
        }
        compose.onNodeWithText("Nível 1").assertIsDisplayed()
        compose.onNodeWithTag("social_friend_bia").performClick()
        assertEquals("bia", visited)
    }

    @Test
    fun feedAndFriendsShareA16By9FrameWithSeparateLiveActivity() {
        val feed = mutableStateOf(true)
        val showLiveActivity = mutableStateOf(true)
        val lucas = SocialPerson("lucas", "Lucas", "")
        val clara = SocialPerson("clara", "Clara", "")
        val event = SocialEvent("clara", "2026-01-01", "Conquista", "Saga Aurora", "42", "medal", "Prata")
        val live = SocialEvent("lucas", "", "Assistindo agora", "Horizonte Perdido", "tt42", "movie")
        var visited = ""
        compose.setContent {
            ApexTheme {
                Box(Modifier.size(960.dp, 420.dp)) {
                    SocialBoard(
                        feed.value, "Amigos mútuos", "", false, listOf(lucas, clara),
                        listOf(event), if (showLiveActivity.value) listOf(live) else emptyList(),
                        listOf(lucas, clara).associateBy { it.slug }, false, "",
                        rememberLazyListState(), { feed.value = it }, {}, {}, {}, null, null,
                        { visited = it }, { _, _, _ -> },
                    )
                }
            }
        }
        val content = compose.onNodeWithTag("social_content").fetchSemanticsNode().boundsInRoot
        assertTrue(abs(content.width / content.height - 16f / 9f) < .01f)
        val card = compose.onNodeWithTag("social_watching_card").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(card.left > compose.onNodeWithText("Saga Aurora").fetchSemanticsNode().boundsInRoot.right)
        compose.onNodeWithText("Horizonte Perdido").assertIsDisplayed()
        listOf("Voltar", "Meu perfil", "Atualizar").forEach { compose.onNodeWithText(it).assertDoesNotExist() }
        compose.onNodeWithText("Amigos").performClick()
        compose.onNodeWithTag("social_watching_card").assertDoesNotExist()
        val first = compose.onNodeWithText("@lucas").fetchSemanticsNode().boundsInRoot
        val second = compose.onNodeWithText("@clara").fetchSemanticsNode().boundsInRoot
        assertEquals(first.top, second.top)
        assertTrue(first.left < second.left)
        compose.onNodeWithText("Assistindo a Horizonte Perdido").assertIsDisplayed()
        val lucasCard = compose.onNodeWithTag("social_friend_lucas")
        val claraCard = compose.onNodeWithTag("social_friend_clara")
        val liveHeight = lucasCard.fetchSemanticsNode().boundsInRoot.height
        assertEquals(liveHeight, claraCard.fetchSemanticsNode().boundsInRoot.height)
        compose.runOnIdle { showLiveActivity.value = false }
        assertEquals(liveHeight, lucasCard.fetchSemanticsNode().boundsInRoot.height)
        claraCard.performClick()
        assertEquals("clara", visited)
    }
}
