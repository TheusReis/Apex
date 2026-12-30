package com.apex.app.features.cinema

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.apex.app.AppScreenTab
import com.apex.app.DesktopTvMode
import com.apex.app.LocalDesktopTvMode
import com.apex.app.controller.*
import com.apex.app.core.ui.ApexTheme
import com.apex.app.features.tmdb.TmdbDetailText
import com.apex.app.features.tmdb.TmdbEpisodeEnrichment
import com.apex.app.navigation.CinemaRoute
import com.apex.app.navigation.CinemaCollectionRoute
import com.apex.app.navigation.TabsRoute
import kotlinx.coroutines.runBlocking
import apex.composeapp.generated.resources.Res
import apex.composeapp.generated.resources.cinema_earned
import apex.composeapp.generated.resources.episodes_season
import apex.composeapp.generated.resources.cinema_verified
import apex.composeapp.generated.resources.cinema_watched
import apex.composeapp.generated.resources.cinema_chapters
import apex.composeapp.generated.resources.medal_films
import apex.composeapp.generated.resources.cinema_locked
import apex.composeapp.generated.resources.cinema_last
import apex.composeapp.generated.resources.cinema_near
import apex.composeapp.generated.resources.cinema_single_rule
import org.jetbrains.compose.resources.getString
import org.junit.After
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CinemaScreenTest {
    @get:Rule val compose = createComposeRule()
    private val first = CinemaFilm(1, "First", "2001-01-01")
    private val next = CinemaFilm(2, "Second", "2002-01-01")
    private val near = FranchiseProgress(10, "Example", listOf(first), listOf(next))

    @After
    fun clearFocus() {
        ControllerManager.forceDeactivateController()
        ControllerFocusEngine.deferNavigationToCompose = false
        ControllerFocusEngine.isHomeTabActive = false
        ControllerFocusEngine.onRouteOrTabChanged(null)
        ControllerFocusEngine.clearFocus()
        ControllerFocusEngine.setNavigationZoneExpanded(false)
    }

    @Test
    fun episodeNamesUseSeasonAndEpisodeWithoutEmbeddingNumbers() {
        val film = first.copy(id = episodeCode(2, 4)!!, title = "T2 · E4  First")
        val series = near.copy(series = CinemaSeries("series", "tt123", "Example"), watched = listOf(film),
            remaining = emptyList())
        assertEquals("First", series.withEpisodeTitles(null).watched.single().title)
        val text = TmdbDetailText(null, mapOf((2 to 4) to TmdbEpisodeEnrichment(
            title = "Primeiro", overview = null, thumbnail = null, airDate = null, runtimeMinutes = null)))
        assertEquals(film.copy(title = "Primeiro"), series.withEpisodeTitles(text).watched.single())
        assertEquals(near, near.withEpisodeTitles(text))
    }

    @Test
    fun verifiedViewingReplacesOrdinaryCheckEvenBeforeFirstMedal() {
        val collection = mutableStateOf(near)
        val verified = runBlocking { getString(Res.string.cinema_verified) }
        val watched = runBlocking { getString(Res.string.cinema_watched) }
        compose.setContent {
            ApexTheme {
                FilmRail(collection.value, listOf(first, next), 12.dp, 130.dp, {}, {})
            }
        }
        compose.onNodeWithContentDescription(watched).assertIsDisplayed()
        compose.onNodeWithContentDescription(verified).assertDoesNotExist()
        compose.runOnIdle { collection.value = near.copy(verifiedLevel = 0) }
        compose.onNodeWithContentDescription(verified).assertIsDisplayed()
        compose.onNodeWithContentDescription(watched).assertDoesNotExist()
    }

    @Test
    fun collectionShowsOnlySelectedSeasonInEpisodeOrder() {
        fun episode(s: Int, e: Int) = first.copy(id = episodeCode(s, e)!!, title = "Show $s-$e")
        val show = near.copy(series = CinemaSeries("series", "tt123", "Show"),
            watched = listOf(episode(2, 1), episode(1, 2)), remaining = listOf(episode(1, 1), episode(2, 2)))
        compose.setContent {
            ApexTheme {
                Box(Modifier.size(800.dp, 540.dp)) {
                    CinemaCollectionContent(show, {}, {})
                }
            }
        }
        compose.onNodeWithTag("collection_rail_season_1").assertExists()
        compose.onNodeWithTag("collection_rail_season_2").assertDoesNotExist()
        for (season in listOf(2, 1)) {
            val heading = runBlocking { getString(Res.string.episodes_season, season) }
            compose.onNodeWithText(heading).assertIsDisplayed().performClick()
            compose.onNodeWithTag("collection_rail_season_${3 - season}").assertDoesNotExist()
            val rail = hasAnyAncestor(hasTestTag("collection_rail_season_$season"))
            compose.onNodeWithTag("collection_rail_season_$season").performScrollTo().assertIsDisplayed()
            val firstCard = compose.onNode(rail and hasText("Show $season-1"))
            val secondCard = compose.onNode(rail and hasText("Show $season-2"))
            assertTrue(firstCard.getUnclippedBoundsInRoot().left < secondCard.getUnclippedBoundsInRoot().left)
        }
    }

    @Test
    fun episodeNoticeStaysInsideTheCardAndUsesTheCountedEpisode() {
        val original = first.copy(id = episodeCode(1, 12)!!, title = "Falha na Comunicação", posterPath = null, backdropPath = null)
        val alternate = original.copy(id = episodeCode(2, 19)!!)
        val neighbor = original.copy(id = episodeCode(2, 20)!!, title = "Outro episódio")
        val seen = mutableStateOf(false)
        val cardWidth = mutableStateOf(196.dp)
        var selected: CinemaFilm? = null
        compose.setContent {
            ApexTheme {
                val show = near.copy(series = CinemaSeries("series", "tt0273855", "Eu, a Patroa e as Crianças"),
                    watched = if (seen.value) listOf(original) else emptyList(),
                    remaining = if (seen.value) listOf(neighbor) else listOf(original, neighbor),
                    episodeAliases = mapOf(alternate.id to original.id), artworkPath = null)
                androidx.compose.material3.Surface(Modifier.size(620.dp, 238.dp).testTag("episode-preview")) {
                    FilmRail(show, listOf(alternate, neighbor), 12.dp, cardWidth.value,
                        {}, { selected = it }, season = 2)
                }
            }
        }
        for (width in listOf(196.dp, 286.dp)) for (watched in listOf(false, true)) {
            compose.runOnIdle { seen.value = watched; cardWidth.value = width; selected = null }
            val card = compose.onNodeWithText(alternate.title).assertIsDisplayed()
            card.assert(hasText("01E12", substring = true))
            val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            compose.onNodeWithText("01E12", substring = true, useUnmergedTree = true)
                .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertTrue(layouts.isNotEmpty() && layouts.none { it.isLineEllipsized(0) })
            assertEquals(card.getUnclippedBoundsInRoot().bottom,
                compose.onNodeWithText(neighbor.title).getUnclippedBoundsInRoot().bottom)
            if (System.getenv("NUVIO_CINEMA_PREVIEW") == "1") {
                val image = compose.onNodeWithTag("episode-preview").captureToImage().toAwtImage()
                javax.imageio.ImageIO.write(image, "png", java.io.File("build/episode-notice-${width.value.toInt()}-$watched.png"))
            }
            card.performClick()
            compose.runOnIdle { assertEquals(original, selected) }
        }
    }

    @Test
    fun draggingEpisodeCardsScrollsWithoutOpeningAnEpisode() {
        val episodes = (1..10).map { first.copy(id = episodeCode(1, it)!!, title = "Episode $it") }
        val show = near.copy(series = CinemaSeries("series", "tt123", "Show"), remaining = episodes,
            watched = emptyList())
        var opened = false
        compose.setContent {
            ApexTheme {
                Box(Modifier.size(480.dp, 300.dp)) {
                    FilmRail(show, episodes, 12.dp, 210.dp, {}, { opened = true }, season = 1)
                }
            }
        }
        val rail = compose.onNodeWithTag("collection_rail_season_1")
        val firstTitle = compose.onNodeWithText("Episode 1")
        firstTitle.assertIsDisplayed()
        val card = firstTitle.fetchSemanticsNode().boundsInRoot
        assertTrue(card.bottom <= rail.fetchSemanticsNode().boundsInRoot.bottom)
        rail.performMouseInput {
            moveTo(center.copy(x = width * .85f))
            press()
            repeat(8) { moveTo(center.copy(x = width * (.77f - it * .09f)), delayMillis = 40L) }
            release()
        }
        compose.waitForIdle()
        compose.onNodeWithText("Episode 1").assertDoesNotExist()
        compose.onNodeWithTag("rail_previous_season_1").assertDoesNotExist()
        compose.runOnIdle { assertTrue(!opened) }
    }

    @Test
    fun collectionScrollReachesLaterFilmsAndReturnsWithoutArrows() {
        val films = (1..10).map { first.copy(id = it, title = "Film $it") }
        compose.setContent {
            ApexTheme {
                Box(Modifier.size(420.dp, 360.dp)) {
                    FilmRail(near, films, 12.dp, 120.dp, {}, {})
                }
            }
        }
        compose.onNodeWithText("Film 1").assertIsDisplayed()
        compose.onNodeWithTag("rail_next").assertDoesNotExist()
        compose.onNodeWithTag("rail_previous").assertDoesNotExist()
        compose.onNodeWithTag("collection_rail").performScrollToIndex(4)
        compose.waitForIdle()
        compose.onNodeWithText("Film 5").assertIsDisplayed()
        compose.onNodeWithTag("collection_rail").performScrollToIndex(0)
        compose.waitForIdle()
        compose.onNodeWithText("Film 1").assertIsDisplayed()
    }

    @Test
    fun shelvesAreExclusive() {
        assertEquals(CinemaShelf.Near, near.shelf())
        assertEquals(CinemaShelf.Ongoing, near.copy(remaining = listOf(next, next.copy(id = 3))).shelf())
        assertEquals(CinemaShelf.Single, near.copy(remaining = emptyList()).shelf())
        assertEquals(CinemaShelf.Platinum, near.copy(watched = listOf(first, next), remaining = emptyList()).shelf())
    }

    @Test
    fun viewAndMenuAreIndependentActions() {
        var cinema = 0
        var menu = 0
        compose.setContent {
            ControllerNavigationHost(TabsRoute, AppScreenTab.Home, { true },
                onOpenSettings = { cinema++; true }, onOpenNavigation = { menu++; true })
        }
        compose.runOnIdle {
            ControllerFocusEngine.handleEvent(ControllerEvent.ButtonPressed(XboxButton.View))
            ControllerFocusEngine.handleEvent(ControllerEvent.ButtonPressed(XboxButton.Menu))
            assertEquals(1, cinema)
            assertEquals(1, menu)
        }
    }

    @Test
    fun opensSelectedFranchiseThenFilm() {
        ControllerManager.notifyControllerInput()
        var opened: CinemaFilm? = null
        val selected = mutableStateOf<Int?>(null)
        val second = near.copy(id = 11, name = "Another collection", remaining = listOf(next.copy(title = "Finale")))
        val complete = near.copy(id = 12, name = "Completed", watched = listOf(first, next), remaining = emptyList())
        compose.setContent {
            ApexTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    val route = selected.value?.let { CinemaCollectionRoute(1, it) }
                    ControllerNavigationHost(route ?: CinemaRoute, AppScreenTab.Home, { selected.value = null; true })
                    Box(Modifier.size(950.dp, 560.dp).testTag("cinema")) {
                        val collections = listOf(near, second, complete)
                        if (route == null) {
                            CinemaContent(CinemaState(1, collections), true, {}, {}, {}, { selected.value = it })
                        } else {
                            CinemaCollectionContent(collections.single { it.id == route.collectionId },
                                { selected.value = null }) { opened = it }
                        }
                    }
                }
            }
        }
        compose.onNodeWithText("50%", substring = true).assertIsDisplayed()
        if (System.getenv("NUVIO_CINEMA_PREVIEW") == "1") {
            javax.imageio.ImageIO.write(compose.onNodeWithTag("cinema").captureToImage().toAwtImage(),
                "png", java.io.File("build/cinema-preview.png"))
        }
        compose.runOnIdle {
            assertTrue(ControllerFocusEngine.requestFocus("cinema_10"))
            ControllerFocusEngine.handleEvent(ControllerEvent.Navigate(ControllerDirection.Right))
        }
        compose.waitUntil(3000) {
            compose.onAllNodesWithText("Finale", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Finale", substring = true).assertIsDisplayed()
        compose.runOnIdle {
            assertEquals("cinema_11", ControllerFocusEngine.focusedNodeId.value)
            ControllerFocusEngine.handleEvent(ControllerEvent.ButtonPressed(XboxButton.A))
        }
        compose.onNodeWithText("Finale").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(11, selected.value)
            assertTrue(ControllerFocusEngine.requestFocus("collection_next_11"))
            ControllerFocusEngine.handleEvent(ControllerEvent.ButtonPressed(XboxButton.A))
            assertEquals(2, opened?.id)
            ControllerFocusEngine.handleEvent(ControllerEvent.ButtonPressed(XboxButton.B))
            assertEquals(null, selected.value)
        }
    }

    @Test
    fun collectionUpdatesPlatinumAndOpensFilmsInReleaseOrder() {
        val earned = runBlocking { getString(Res.string.cinema_earned) }
        val almost = runBlocking { getString(Res.string.cinema_last) }
        ControllerManager.notifyControllerInput()
        val third = CinemaFilm(3, "Third", "2003-01-01")
        val collection = mutableStateOf(near.copy(watched = listOf(first, third)))
        var opened: Int? = null
        compose.setContent {
            ApexTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    ControllerNavigationHost(CinemaCollectionRoute(1, 10), AppScreenTab.Home, { true })
                    Box(Modifier.size(950.dp, 560.dp).testTag("collection")) {
                        CinemaCollectionContent(collection.value, {}) { opened = it.id }
                    }
                }
            }
        }
        compose.onNodeWithText("67%", substring = true).assertIsDisplayed()
        compose.onNodeWithText(almost).assertIsDisplayed()
        compose.onNodeWithText(earned).assertDoesNotExist()
        compose.runOnIdle {
            assertTrue(ControllerFocusEngine.requestFocus("collection_next_10"))
            ControllerFocusEngine.handleEvent(ControllerEvent.Navigate(ControllerDirection.Down))
        }
        compose.waitUntil(3000) { ControllerFocusEngine.focusedNodeId.value?.startsWith("collection_10_film_") == true }
        compose.runOnIdle {
            assertTrue(ControllerFocusEngine.requestFocus("collection_10_film_1"))
            ControllerFocusEngine.handleEvent(ControllerEvent.Navigate(ControllerDirection.Right))
        }
        compose.waitUntil(3000) { ControllerFocusEngine.focusedNodeId.value == "collection_10_film_2" }
        compose.runOnIdle {
            ControllerFocusEngine.handleEvent(ControllerEvent.ButtonPressed(XboxButton.A))
            assertEquals(2, opened)
            collection.value = near.copy(watched = listOf(first, next, third), remaining = emptyList())
        }
        compose.onNodeWithText("100%", substring = true).assertIsDisplayed()
        compose.onNodeWithText(earned).assertIsDisplayed()
        if (System.getenv("NUVIO_CINEMA_PREVIEW") == "1") {
            javax.imageio.ImageIO.write(compose.onNodeWithTag("collection").captureToImage().toAwtImage(),
                "png", java.io.File("build/cinema-collection.png"))
        }
        compose.runOnIdle {
            assertTrue(ControllerFocusEngine.requestFocus("collection_next_10"))
            ControllerFocusEngine.handleEvent(ControllerEvent.ButtonPressed(XboxButton.A))
            assertEquals(1, opened)
            collection.value = near
        }
        compose.onNodeWithText("50%", substring = true).assertIsDisplayed()
        compose.onNodeWithText(earned).assertDoesNotExist()
        compose.onNodeWithText(almost).assertIsDisplayed()
    }

    @Test
    fun newReleaseKeepsTheDatedMedalAndOpensTheSequel() {
        val sequel = CinemaFilm(3, "Third", "2026-01-01")
        val award = Platinum("2024-08-05", setOf(1, 2))
        val expanded = near.copy(watched = listOf(first, next), remaining = listOf(sequel), platinum = award)
        var opened: Int? = null
        compose.setContent {
            ApexTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    ControllerNavigationHost(CinemaCollectionRoute(1, 10), AppScreenTab.Home, { true })
                    Box(Modifier.size(950.dp, 560.dp).testTag("expanded")) {
                        CinemaCollectionContent(expanded, {}) { opened = it.id }
                    }
                }
            }
        }
        val caption = runBlocking {
            getString(MedalRank.Silver.label) + "  ·  " + getString(Res.string.medal_films, 2, 3)
        }
        assertEquals("2024-08-05", expanded.platinum?.date)
        compose.onNodeWithText(caption).assertIsDisplayed()
        compose.onNodeWithText(runBlocking { getString(Res.string.cinema_earned) }).assertIsDisplayed()
        compose.onNodeWithText("67%", substring = true).assertIsDisplayed()
        compose.onNodeWithText(runBlocking { getString(Res.string.cinema_chapters) }, substring = true).assertIsDisplayed()
        if (System.getenv("NUVIO_CINEMA_PREVIEW") == "1") {
            javax.imageio.ImageIO.write(compose.onNodeWithTag("expanded").captureToImage().toAwtImage(),
                "png", java.io.File("build/cinema-platinum.png"))
        }
        compose.runOnIdle {
            assertTrue(ControllerFocusEngine.requestFocus("collection_next_10"))
            ControllerFocusEngine.handleEvent(ControllerEvent.ButtonPressed(XboxButton.A))
            assertEquals(3, opened)
        }
    }

    @Test
    fun singleReleaseExplainsWhyThereIsNoPlatinum() {
        compose.setContent {
            ApexTheme {
                Box(Modifier.size(720.dp, 480.dp)) {
                    CinemaCollectionContent(near.copy(remaining = emptyList()), {}, {})
                }
            }
        }
        compose.onNodeWithText(runBlocking { getString(Res.string.cinema_single_rule) }).assertIsDisplayed()
        compose.onNodeWithText(runBlocking { getString(Res.string.cinema_earned) }).assertDoesNotExist()
    }

    @Test
    fun reachesPlatinumShelfWithDirectionalInput() {
        val complete = near.copy(id = 12, name = "Completed", watched = listOf(first, next), remaining = emptyList())
        compose.setContent {
            ApexTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    ControllerNavigationHost(CinemaRoute, AppScreenTab.Home, { true })
                    Box(Modifier.size(950.dp, 560.dp)) {
                        CinemaContent(CinemaState(1, listOf(near, complete)), true, {}, {}, {}, {})
                    }
                }
            }
        }
        compose.runOnIdle {
            assertTrue(ControllerFocusEngine.requestFocus("cinema_10"))
            ControllerFocusEngine.handleEvent(ControllerEvent.Navigate(ControllerDirection.Down))
        }
        compose.waitUntil(3000) {
            ControllerFocusEngine.focusedNodeId.value == "cinema_12" &&
                compose.onAllNodesWithText("100%", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("100%", substring = true).assertIsDisplayed()
    }

    @Test
    fun ultrawideKeepsSectionTitleAndFullFocusFrame() {
        val complete = near.copy(id = 12, name = "Completed", watched = listOf(first, next), remaining = emptyList())
        ControllerManager.notifyControllerInput()
        val label = runBlocking { getString(Res.string.cinema_near) }
        compose.setContent {
            ApexTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {},
                    androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(.72f)) {
                    ControllerNavigationHost(CinemaRoute, AppScreenTab.Home, { true })
                    Box(Modifier.size(1376.dp, 576.dp).testTag("ultra")) {
                        CinemaContent(CinemaState(1, listOf(near.copy(name = "Mortal Kombat (Reboot) Collection"), complete)), true, {}, {}, {}, {})
                    }
                }
            }
        }
        compose.runOnIdle { assertTrue(ControllerFocusEngine.requestFocus("cinema_10")) }
        compose.waitForIdle()
        compose.onNodeWithText(label).assertIsDisplayed()
        if (System.getenv("NUVIO_CINEMA_PREVIEW") == "1") {
            javax.imageio.ImageIO.write(compose.onNodeWithTag("ultra").captureToImage().toAwtImage(),
                "png", java.io.File("build/cinema-ultra.png"))
        }
    }

    @Test
    fun suggestionsOpenDetailsWithControllerWithoutCreatingProgress() {
        val pick = com.apex.app.features.home.MetaPreview("local", "movie", "Suggestion")
        var opened: String? = null
        ControllerManager.notifyControllerInput()
        compose.setContent {
            ApexTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    ControllerNavigationHost(CinemaRoute, AppScreenTab.Home, { true })
                    Box(Modifier.size(950.dp, 560.dp)) {
                        CinemaContent(CinemaState(1), true, {}, {}, {}, { error("not an award") }, listOf(pick)) {
                            opened = it.id
                        }
                    }
                }
            }
        }
        compose.runOnIdle {
            assertTrue(ControllerFocusEngine.requestFocus("cinema_suggest_movie:local"))
            ControllerFocusEngine.handleEvent(ControllerEvent.ButtonPressed(XboxButton.A))
            assertEquals("local", opened)
        }
    }

    @Test
    fun lastCollectionReachesSuggestionsAndReturnsOnUltrawide() {
        val single = near.copy(remaining = emptyList(), name = "Housemaid")
        val picks = (1..8).map { com.apex.app.features.home.MetaPreview("local$it", "movie", "Suggestion $it") }
        var opened: String? = null
        ControllerManager.notifyControllerInput()
        compose.setContent {
            ApexTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {},
                    androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(.72f)) {
                    ControllerNavigationHost(CinemaRoute, AppScreenTab.Home, { true })
                    Box(Modifier.size(1376.dp, 576.dp).testTag("lastShelf")) {
                        CinemaContent(CinemaState(1, listOf(near.copy(id = 8), single, single.copy(id = 11, name = "Michael"))),
                            true, {}, {}, {}, {}, picks) { opened = it.id }
                    }
                }
            }
        }
        fun move(direction: ControllerDirection, expected: String) {
            compose.runOnIdle { ControllerFocusEngine.handleEvent(ControllerEvent.Navigate(direction)) }
            compose.waitUntil(2500) { ControllerFocusEngine.focusedNodeId.value == expected }
            compose.waitForIdle()
            assertEquals(expected, ControllerFocusEngine.focusedNodeId.value)
        }
        compose.runOnIdle { assertTrue(ControllerFocusEngine.requestFocus("cinema_8")) }
        move(ControllerDirection.Down, "cinema_10")
        val previousTop = compose.onAllNodesWithText("Housemaid").fetchSemanticsNodes().maxOf { it.boundsInRoot.top }
        move(ControllerDirection.Down, "cinema_suggest_movie:local1")
        val suggestionTop = compose.onAllNodesWithText("Suggestion 1").fetchSemanticsNodes().maxOf { it.boundsInRoot.top }
        assertTrue(suggestionTop <= previousTop + 2, "Suggestion was left below the previous shelf: $suggestionTop vs $previousTop")
        if (System.getenv("NUVIO_CINEMA_PREVIEW") == "1") {
            javax.imageio.ImageIO.write(compose.onNodeWithTag("lastShelf").captureToImage().toAwtImage(),
                "png", java.io.File("build/cinema-suggestions.png"))
        }
        move(ControllerDirection.Right, "cinema_suggest_movie:local2")
        move(ControllerDirection.Down, "cinema_suggest_movie:local2")
        compose.runOnIdle {
            ControllerFocusEngine.handleEvent(ControllerEvent.ButtonPressed(XboxButton.A))
            assertEquals("local2", opened)
        }
        move(ControllerDirection.Up, "cinema_10")
        move(ControllerDirection.Down, "cinema_suggest_movie:local2")
    }

    @Test
    fun bannerOnlyShowsEarnedLabelAfterCompletion() {
        val current = mutableStateOf<FranchiseProgress?>(null)
        val locked = runBlocking { getString(Res.string.cinema_locked) }
        val earned = runBlocking { getString(Res.string.cinema_earned) }
        compose.setContent { ApexTheme { PlatinumHint(current.value) } }
        compose.onNodeWithText(locked).assertIsDisplayed()
        compose.onNodeWithText(earned).assertDoesNotExist()
        compose.runOnIdle { current.value = near }
        compose.onNodeWithText("$locked · 1/2").assertIsDisplayed()
        compose.runOnIdle { current.value = near.copy(watched = listOf(first, next), remaining = emptyList()) }
        compose.onNodeWithText(earned).assertIsDisplayed()
        compose.onNodeWithText(locked, substring = true).assertDoesNotExist()
    }

    @Test
    fun disabledIntegrationOffersSettings() {
        var configured = false
        compose.setContent {
            ApexTheme {
                CinemaContent(CinemaState(), false, {}, { configured = true }, {}, {})
            }
        }
        compose.runOnIdle {
            assertTrue(ControllerFocusEngine.requestFocus("cinema_settings"))
            ControllerFocusEngine.handleEvent(ControllerEvent.ButtonPressed(XboxButton.A))
            assertTrue(configured)
        }
    }
}
