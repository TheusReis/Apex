package com.apex.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.semantics.SemanticsActions
import com.apex.app.core.ui.ApexTheme
import com.apex.app.core.ui.ApexScreen
import com.apex.app.features.cinema.CinemaFilm
import com.apex.app.features.cinema.FranchiseProgress
import com.apex.app.features.cinema.MedalRank
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.coroutines.runBlocking
import apex.composeapp.generated.resources.Res
import apex.composeapp.generated.resources.compose_nav_settings
import org.jetbrains.compose.resources.getString
import org.junit.Rule
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.util.Base64
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SocialProfilePresentationTest {
    @get:Rule val compose = createComposeRule()

    private val titles = listOf("Um", "Dois", "Três", "Quatro", "Cinco")
    private val remote = Json.parseToJsonElement(
        """{"active":true,"prefs":{"bio":"Cinefilia","share":true,"progress":false,"feed":false,
           "favorites":"Um · Dois · Três · Quatro · Cinco"},"medals":[]}""",
    ).jsonObject

    @Test
    fun visitorDoesNotRenderPartialIdentityWhileLoading() {
        var loading by mutableStateOf(true)
        compose.setContent {
            ApexTheme {
                SocialProfilePage(remote, "amigo", "Amigo", "", "", SocialProfileCounts(), loading, "",
                    onBack = {}, onTitle = { _, _, _ -> }, onSave = null, showVisitorBack = true)
            }
        }
        compose.onNodeWithTag("visitor_loading").assertIsDisplayed()
        compose.onNodeWithTag("profile_header").assertDoesNotExist()
        compose.runOnIdle { loading = false }
        compose.onNodeWithTag("profile_header").assertIsDisplayed()
        compose.onNodeWithText("Amigo").assertIsDisplayed()
    }

    @Test
    fun visitorReopeningIsBoundedFreshAndAccountScoped() = runBlocking {
        val board = SocialBoardCache(this)
        val snapshot = OwnProfileSnapshot(remote, "Ana", "Bio", null)
        val clock = kotlin.time.TestTimeSource()
        val ana = board.visitor("ana")
        ana.save(snapshot, clock.markNow())
        ana.followStatus = SocialData.FollowStatus.Following
        assertEquals(snapshot, board.visitor("ANA").recent())
        assertEquals(SocialData.FollowStatus.Following, board.visitor("ana").followStatus)
        assertEquals(null, board.visitor("bia").recent())
        assertEquals(null, SocialBoardCache(this).visitor("ana").recent())
        clock += kotlin.time.Duration.parse("30s")
        assertEquals(null, board.visitor("ana").recent())
        assertEquals(null, board.visitor("ana").followStatus)
        board.visitor("ana").save(snapshot)
        board.forgetVisitor("ana")
        assertEquals(null, board.visitor("ana").recent())
        board.visitor("ana").save(snapshot)
        repeat(8) { board.visitor("friend$it").save(snapshot) }
        assertEquals(null, board.visitor("ana").recent())
    }

    @Test
    fun friendshipRankingShowsSelectedPairWithoutTrophyCount() {
        var opened = ""
        val entries = listOf(
            FriendshipRankEntry("Bia", SocialProfileAvatar(), FriendshipLevel(360_000_000, 20)),
            FriendshipRankEntry("Ana", SocialProfileAvatar(), FriendshipLevel(134_400_000, 7)),
            FriendshipRankEntry("Leo", SocialProfileAvatar(), FriendshipLevel(60_000, 0), slug = "leo"),
        )
        compose.setContent {
            ApexTheme {
                Box(Modifier.size(760.dp, 480.dp)) {
                    ProfileFriendshipRanking(entries, emptyList()) { opened = it }
                }
            }
        }
        compose.onNodeWithTag("profile_friendship").assertIsDisplayed()
        compose.onNodeWithText("1º LUGAR").assertDoesNotExist()
        compose.onNodeWithText("Nível 20").assertIsDisplayed()
        compose.onNodeWithText("Nível máximo").assertIsDisplayed()
        compose.onNodeWithText("21 troféus de amizade").assertDoesNotExist()
        compose.onNodeWithTag("friendship_rank_2").performMouseInput { moveTo(center) }
        compose.onNodeWithText("Nível 7").assertIsDisplayed()
        compose.onNodeWithText("37 h 20 min assistidos juntos").assertIsDisplayed()
        compose.onNodeWithText("2 h 40 min para o nível 8").assertIsDisplayed()
        compose.onNodeWithTag("profile_friendship").performMouseInput { moveTo(Offset(3f, 3f)) }
        compose.onNodeWithText("Nível 7").assertIsDisplayed()
        compose.onNodeWithTag("friendship_rank_3").performMouseInput { moveTo(center) }
        compose.onNodeWithTag("profile_friendship").performMouseInput { moveTo(Offset(3f, 3f)) }
        compose.onNodeWithText("Nível 0").assertIsDisplayed()
        assertEquals("", opened)
        compose.onNodeWithText("Nível 0").performClick()
        assertEquals("leo", opened)
        compose.onNodeWithTag("friendship_rank_1").performClick()
        compose.onNodeWithText("Nível 20").assertIsDisplayed()
    }

    @Test
    fun previewShowsThreeAndVisitorCanOpenTheRestInOrder() {
        compose.setContent {
            ApexTheme {
                SocialProfilePage(remote, "matheus", "Matheus", "", "", SocialProfileCounts(20, 30), false, "",
                    onBack = {}, onTitle = { _, _, _ -> }, onSave = null)
            }
        }

        titles.take(3).forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.onNodeWithText("Quatro").assertDoesNotExist()
        compose.onNodeWithText("Editar perfil").assertDoesNotExist()
        listOf("Atividade", "Privacidade", "Gerenciar perfis").forEach {
            compose.onNodeWithText(it).assertDoesNotExist()
        }
        compose.onNodeWithText("Ver mais").performClick()
        val displayed = titles.map { compose.onNodeWithText(it).fetchSemanticsNode().boundsInRoot }
        assertEquals(displayed.sortedWith(compareBy({ it.top }, { it.left })), displayed)
    }

    @Test
    fun visitorActionsSitAboveCardsAndComparisonOpensBelowTheControls() {
        var compare by mutableStateOf(false)
        compose.setContent {
            ApexTheme {
                Box(Modifier.size(960.dp, 540.dp)) {
                    SocialProfilePage(remote, "amigo", "Amigo", "", "", SocialProfileCounts(), false, "",
                        onBack = {}, onTitle = { _, _, _ -> }, onSave = null,
                        visitorActions = {
                            Row {
                                ProfileAction("profile_compare", "Comparar perfis",
                                    background = ProfileActionBackground.Subtle) { compare = !compare }
                                ProfileAction("profile_follow", "Seguir",
                                    background = ProfileActionBackground.Subtle) {}
                            }
                        },
                        comparison = if (compare) ({ androidx.compose.material3.Text("Resultado da comparação") }) else null)
                }
            }
        }

        val compareButton = compose.onNodeWithText("Comparar perfis")
        val followButton = compose.onNodeWithText("Seguir")
        val title = compose.onNodeWithText("Visão geral").fetchSemanticsNode().boundsInRoot
        val compareBounds = compareButton.fetchSemanticsNode().boundsInRoot
        val followBounds = followButton.fetchSemanticsNode().boundsInRoot
        val cards = compose.onNodeWithTag("profile_stats").fetchSemanticsNode().boundsInRoot
        assertTrue(compareBounds.left > title.right)
        assertEquals(compareBounds.top, followBounds.top)
        assertTrue(compareBounds.bottom <= cards.top)
        compareButton.performClick()
        compose.onNodeWithText("Resultado da comparação").assertIsDisplayed()
    }

    @Test
    fun profileSettingsOpensFromTheLeftOfEditProfile() {
        var opened = false
        compose.setContent {
            ApexTheme {
                SocialProfilePage(remote, "matheus", "Matheus", "", "", SocialProfileCounts(), false, "",
                    onBack = {}, onTitle = { _, _, _ -> }, onSave = { _, _ -> }, onSettings = { opened = true })
            }
        }
        val settings = compose.onNodeWithContentDescription(runBlocking { getString(Res.string.compose_nav_settings) })
        val edit = compose.onNodeWithText("Editar perfil")
        assertTrue(settings.fetchSemanticsNode().boundsInRoot.right <= edit.fetchSemanticsNode().boundsInRoot.left)
        settings.performClick()
        compose.runOnIdle { assertTrue(opened) }
    }

    @Test
    fun demoAwardAppearsInOverviewWithoutJoiningTheEarnedAchievements() {
        // Production builds omit the demo gallery. Supply the featured award directly.
        val preview = FranchiseProgress(
            id = 1241,
            name = "Harry Potter",
            watched = (1..8).map { CinemaFilm(it, "Harry Potter", null) },
            remaining = emptyList(),
            verifiedLevel = MedalRank.Imperial.ordinal + 1,
        )
        compose.setContent {
            ApexTheme {
                SocialProfilePage(remote, "matheus", "Matheus", "", "", SocialProfileCounts(), false, "",
                    onBack = {}, onTitle = { _, _, _ -> }, onSave = null, previewAward = preview)
            }
        }

        compose.onNodeWithText("Destaque").assertIsDisplayed()
        compose.onNodeWithText(preview.name).assertIsDisplayed()
        compose.onNodeWithText("Ver conquistas").performClick()
        compose.onNodeWithText(preview.name).assertDoesNotExist()
        compose.onNodeWithText("Nenhuma conquista compartilhada.").assertIsDisplayed()
    }

    @Test
    fun legacyFavoritesRoundTripAndReorderingCanPromoteAFourthTitle() {
        val original = ProfileDraft.read(remote.obj("prefs"))
        assertEquals(titles, original.favorites.map(ProfileFavorite::title))
        val selected = ProfileFavorite("Eco", 12, "tv", "/eco.jpg")
        val draft = original.copy(favorites = (original.favorites + selected).moveProfileFavorite(3, -1))
        val written = draft.update(remote.obj("prefs"), original)
        assertEquals("true", written.str("share"))
        assertEquals("Um · Dois · Quatro · Três · Cinco · Eco", written.str("favorites"))
        assertEquals(listOf("Um", "Dois", "Quatro", "Três", "Cinco", "Eco"),
            readProfileFavorites(written).map(ProfileFavorite::title))
        assertEquals(selected, readProfileFavorites(written).last())
        assertEquals("series", readProfileFavorites(written).last().appType)
    }

    @Test
    fun editsOnlyChangeTheChosenPreferences() {
        val original = ProfileDraft.read(remote.obj("prefs"))
        val newer = original.copy(avatar = "another-avatar", favorites = listOf(ProfileFavorite("Mais recente")))
        val merged = original.copy(bio = "Nova bio").update(newer.update(remote.obj("prefs")), original)
        assertEquals("Nova bio", merged.str("bio"))
        assertEquals("another-avatar", merged.str("avatar"))
        assertEquals(listOf("Mais recente"), readProfileFavorites(merged).map(ProfileFavorite::title))
    }

    @Test
    fun ownerEditsBioInPlaceAndSavesWithoutChangingFavoriteOrder() {
        val profile = mutableStateOf(remote)
        compose.setContent {
            ApexTheme {
                SocialProfilePage(profile.value, "matheus", "Matheus", "", "", SocialProfileCounts(), false, "",
                    onBack = {}, onTitle = { _, _, _ -> }, onSave = { draft, original ->
                        profile.value = kotlinx.serialization.json.JsonObject(
                            remote + ("prefs" to draft.update(remote.obj("prefs"), original)),
                        )
                    })
            }
        }
        listOf("Atividade", "Privacidade", "Gerenciar perfis").forEach {
            compose.onNodeWithText(it).assertDoesNotExist()
        }
        compose.onNodeWithText("Editar perfil").performClick()
        compose.onNodeWithTag("profile_bio").performTextReplacement("Minha nova bio")
        compose.onNodeWithText("Salvar").performClick()
        compose.onNodeWithText("Minha nova bio").assertIsDisplayed()
        compose.onNodeWithText("Editar perfil").assertIsDisplayed()
        compose.runOnIdle { assertEquals(titles, readProfileFavorites(profile.value.obj("prefs")).map(ProfileFavorite::title)) }
    }

    @Test
    fun ultrawideCentersTheProfileAndKeepsCardsAligned() {
        var drawerVisible = false
        compose.setContent {
            ApexTheme {
                Box(Modifier.size(960.dp, 420.dp)) {
                    SocialProfilePage(remote, "matheus", "Matheus", "", "", SocialProfileCounts(), false, "",
                        onBack = {}, onTitle = { _, _, _ -> }, onSave = { _, _ -> },
                        onDrawerVisibilityChanged = { drawerVisible = it })
                }
            }
        }
        fun bounds(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
        val page = bounds("social_profile_page")
        val content = bounds("profile_content")
        assertEquals(page.width, content.width)
        val header = bounds("profile_header")
        assertTrue(header.width < page.height * 16f / 9f)
        assertTrue(kotlin.math.abs(header.center.x - page.center.x) < 1f)
        assertEquals(bounds("profile_stats").height, bounds("profile_achievement").height)

        compose.onNodeWithText("Editar perfil").performClick()
        compose.onNodeWithText("Trocar capa").performClick()
        val drawer = bounds("profile_drawer")
        val margin = drawer.top - page.top
        assertTrue(drawer.right > header.right && drawer.right <= content.right)
        assertTrue(kotlin.math.abs(page.right - drawer.right - margin) <= 1f)
        assertTrue(kotlin.math.abs(page.bottom - drawer.bottom - margin) <= 1f)
        compose.runOnIdle { assertTrue(drawerVisible) }
        compose.onNodeWithText("Aplicar").performClick()
        compose.onNodeWithTag("profile_drawer").assertDoesNotExist()
        compose.runOnIdle { assertTrue(!drawerVisible) }
    }

    @Test
    fun favoriteWithoutLogoShowsTitleInsideTheCard() {
        val longTitle = "Uma história longa demais para caber inteira na linha do favorito"
        compose.setContent {
            ApexTheme {
                Row {
                    ProfileFavoriteCard(ProfileFavorite("Curto"), Modifier.width(126.dp).testTag("short"), { _, _ -> null }, null)
                    ProfileFavoriteCard(ProfileFavorite(longTitle), Modifier.width(126.dp).testTag("long"), { _, _ -> null }, null)
                }
            }
        }
        val short = compose.onNodeWithTag("short").fetchSemanticsNode().boundsInRoot
        val long = compose.onNodeWithTag("long").fetchSemanticsNode().boundsInRoot
        assertEquals(short.size, long.size)
        val shortLabel = compose.onNodeWithText("Curto").fetchSemanticsNode().boundsInRoot
        val longLabel = compose.onNodeWithText(longTitle).fetchSemanticsNode().boundsInRoot
        assertEquals(shortLabel.top, longLabel.top)
        assertTrue(shortLabel.bottom < short.bottom)
        assertTrue(longLabel.right < long.right)
    }

    @Test
    fun oneMouseClickAddsFavoriteAndOpensCoverFramingBeforeSaving() {
        var saved: ProfileDraft? = null
        val candidate = ProfileFavorite("Aurora", 92, "movie")
        compose.setContent {
            ApexTheme {
                SocialProfilePage(remote, "matheus", "Matheus", "", "", SocialProfileCounts(), false, "",
                    onBack = {}, onTitle = { _, _, _ -> }, onSave = { draft, _ -> saved = draft },
                    fetchTitles = { listOf(candidate) },
                    fetchCovers = { listOf("/aurora.jpg") })
            }
        }
        fun press(text: String) = compose.onNodeWithText(text).performMouseInput { click() }
        fun search() {
            compose.onNodeWithTag("profile_picker_search").performTextReplacement("Aurora")
            press("Buscar")
            compose.waitForIdle()
        }
        press("Editar perfil")
        press("Editar favoritos")
        search()
        compose.onNodeWithContentDescription("Adicionar Aurora").assertIsDisplayed()
        compose.onNodeWithContentDescription("Adicionar Aurora").performMouseInput { click() }
        compose.onNodeWithContentDescription("Adicionado: Aurora").assertIsDisplayed()
        press("Aplicar")
        press("Trocar capa")
        search()
        press("Ver imagens")
        compose.onNodeWithTag("profile_cover_choice_/aurora.jpg").performMouseInput { click() }
        compose.onNodeWithTag("profile_banner_preview").assertIsDisplayed()
        compose.onNodeWithTag("profile_banner_zoom").performSemanticsAction(SemanticsActions.SetProgress) { it(2f) }
        press("Aplicar")
        press("Salvar")
        compose.runOnIdle {
            assertEquals(candidate, saved?.favorites?.last())
            assertEquals("/aurora.jpg", saved?.banner)
            val framed = checkNotNull(saved)
            assertEquals(2f, framed.bannerFraming.zoom)
            assertEquals(framed.bannerFraming, ProfileDraft.read(framed.update(remote.obj("prefs"))).bannerFraming)
        }
    }

    @Test
    fun draggingZoomedCoverUpdatesBothAxesInsideTheScrollingEditor() {
        val pixels = BufferedImage(160, 90, BufferedImage.TYPE_INT_RGB)
        val graphics = pixels.createGraphics()
        graphics.color = java.awt.Color.RED
        graphics.fillRect(0, 0, pixels.width, pixels.height)
        graphics.dispose()
        val buffer = ByteArrayOutputStream()
        ImageIO.write(pixels, "png", buffer)
        val image = "data:image/png;base64," + Base64.getEncoder().encodeToString(buffer.toByteArray())
        var framing by mutableStateOf(ProfileBannerFraming(zoom = 2f))
        compose.setContent {
            ApexTheme {
                ApexScreen(showDesktopScrollbar = false) {
                    item {
                        ProfileBannerEditor(image, framing, 16f / 9f) { framing = it }
                    }
                }
            }
        }
        val preview = compose.onNodeWithTag("profile_banner_preview")
        compose.waitUntil(5_000) {
            val rendered = preview.captureToImage().toPixelMap()
            rendered[rendered.width / 2, rendered.height / 2].red > .9f
        }
        preview.performMouseInput {
            moveTo(center)
            press()
            moveTo(center + Offset(24f, 32f))
            release()
        }
        compose.runOnIdle {
            assertTrue(framing.x > 0f)
            assertTrue(framing.y > 0f)
        }
    }
}
