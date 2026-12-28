package com.nuvio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.NuvioTheme
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.party_title
import org.jetbrains.compose.resources.stringResource
import org.junit.Rule
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SocialBoardTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun groupSessionOpensFromSocialOnlyWhenAvailable() {
        val available = mutableStateOf(false)
        val panel = "Convite"
        var title = ""
        compose.setContent {
            NuvioTheme {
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
            NuvioTheme {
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
            NuvioTheme {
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
