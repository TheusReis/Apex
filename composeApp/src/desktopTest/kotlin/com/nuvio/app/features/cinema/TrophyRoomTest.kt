package com.nuvio.app.features.cinema

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.nuvio.app.AppScreenTab
import com.nuvio.app.DesktopTvMode
import com.nuvio.app.LocalDesktopTvMode
import com.nuvio.app.controller.*
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.core.ui.NuvioScreen
import com.nuvio.app.navigation.TrophyRoomRoute
import nuvio.composeapp.generated.resources.inspect_platinum
import org.junit.After
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TrophyRoomTest {
    @get:Rule val compose = createComposeRule()
    private val films = listOf(CinemaFilm(1,"One","2020-01-01"), CinemaFilm(2,"Two","2021-01-01"))
    private val award = Platinum("2026-05-08", setOf(1, 2))
    private val first = FranchiseProgress(264, "De Volta para o Futuro", films, emptyList(), award)
    private val second = first.copy(id = 2344, name = "Matrix", platinum = award.copy(date = "2024-01-01"))
    private val third = first.copy(id = 404609, name = "John Wick", remaining = listOf(CinemaFilm(3,"Three","2026-06-01")),
        platinum = award.copy(date = "2025-11-12"))
    private val state = CinemaState(1, listOf(second, third, first))

    @After
    fun clearFocus() {
        ControllerManager.updateControllerGlyphs(false)
        ControllerManager.forceDeactivateController()
        ControllerFocusEngine.deferNavigationToCompose = false
        ControllerFocusEngine.onRouteOrTabChanged(null)
        ControllerFocusEngine.clearFocus()
        ControllerFocusEngine.setNavigationZoneExpanded(false)
    }

    @Test
    fun libraryCinemaShowsProgressAndOpensTheCollection() {
        var opened: Pair<Int, Int>? = null
        compose.setContent {
            NuvioTheme {
                Box(Modifier.size(800.dp, 420.dp)) {
                    NuvioScreen(topPadding = 0.dp) {
                        libraryCinemaItems(LibraryCinema(state, true, emptyList()), 800.dp,
                            onCollection = { profile, id -> opened = profile to id },
                            onSuggestion = null)
                    }
                }
            }
        }
        compose.onNodeWithTag("library_trophies").assertDoesNotExist()
        compose.onNodeWithText(first.name).assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1 to first.id, opened) }
    }

    @Test
    fun sampleAwardsOpenInspectionWithoutTouchingAccountActions() {
        val samples = trophyRoomPreview(portuguese = false)
        var seriesLabel = ""
        var filmsLabel = ""
        assertEquals(5, samples.count { it.category() == TrophyCategory.Films })
        assertEquals(3, samples.count { it.category() == TrophyCategory.Cartoons })
        assertEquals(3, samples.count { it.category() == TrophyCategory.Series })
        assertEquals(3, samples.count { it.category() == TrophyCategory.Anime })
        assertTrue(samples.all { it.medalRank != null && (it.id in classicPrints || it.id in worldArt) })
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    Box(Modifier.size(850.dp, 520.dp)) {
                        seriesLabel = org.jetbrains.compose.resources.stringResource(TrophyCategory.Series.label)
                        filmsLabel = org.jetbrains.compose.resources.stringResource(TrophyCategory.Films.label)
                        TrophyRoomContent(CinemaState(), {}, { error("Sample cannot be replayed") },
                            { error("Sample cannot open account collections") }, previewTrophies = samples)
                    }
                }
            }
        }
        compose.waitForIdle()
        val series = samples.first { it.category() == TrophyCategory.Series }
        val film = compose.onNodeWithTag("trophy_${samples.first().id}")
        film.assertIsDisplayed()
        compose.onNodeWithTag("trophy_${series.id}").assertDoesNotExist()
        compose.onNodeWithText("$seriesLabel  3").performClick()
        film.assertDoesNotExist()
        compose.onNodeWithTag("trophy_${series.id}").assertIsDisplayed()
        compose.onNodeWithText("$filmsLabel  5").performClick()
        film.assertIsDisplayed().performClick()
        compose.onNodeWithTag("inspector").assertIsDisplayed()
    }

    @Test
    fun inspectionCoversTopChromeAndUsesPlainBackInMouseMode() {
        var inspectionVisible = false
        var openedCollection: Int? = null
        ControllerManager.forceDeactivateController()
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    Box(Modifier.size(850.dp, 520.dp).testTag("room_viewport")) {
                        TrophyRoomContent(state, {}, {}, { openedCollection = it }, topChromePadding = 62.dp,
                            onInspectionVisibilityChanged = { inspectionVisible = it })
                    }
                }
            }
        }
        val inspectLabel = kotlinx.coroutines.runBlocking {
            org.jetbrains.compose.resources.getString(nuvio.composeapp.generated.resources.Res.string.inspect_platinum)
        }
        compose.onNode(hasText(inspectLabel) or hasContentDescription(inspectLabel)).assertDoesNotExist()
        compose.onNodeWithTag("trophy_${first.id}").performClick()
        val overlay = compose.onNodeWithTag("inspector")
        assertEquals(compose.onNodeWithTag("room_viewport").fetchSemanticsNode().boundsInRoot,
            overlay.fetchSemanticsNode().boundsInRoot)
        val glyphs = compose.onAllNodesWithTag("trophy_action_glyph", useUnmergedTree = true)
        glyphs.assertCountEquals(0)
        val viewContent = compose.onNode(hasText("Ver conteúdo") or hasText("View content")).assertIsDisplayed()
        compose.runOnIdle {
            assertTrue(inspectionVisible)
            ControllerManager.notifyControllerInput()
        }
        glyphs.assertCountEquals(2)
        compose.runOnIdle { ControllerManager.forceDeactivateController() }
        viewContent.performMouseInput { click() }
        compose.runOnIdle { assertEquals(first.id, openedCollection) }
    }

    @Test
    fun tvEmptyTrophyRoomKeepsCategoriesInACenteredFrame() {
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    Box(Modifier.size(960.dp, 420.dp).testTag("empty_room")) {
                        TrophyRoomContent(CinemaState(), {}, {}, {}, showBack = false)
                    }
                }
            }
        }
        val outer = compose.onNodeWithTag("empty_room").fetchSemanticsNode().boundsInRoot
        val content = compose.onNodeWithTag("trophy_room_content").fetchSemanticsNode().boundsInRoot
        assertTrue(kotlin.math.abs(content.width / content.height - 16f / 9f) < .01f)
        assertEquals(outer.center.x, content.center.x, 1f)
        assertEquals(4, compose.onAllNodesWithText("  0", substring = true).fetchSemanticsNodes().size)
    }

    @Test
    fun newestFirstIncludingExpandedCollections() {
        assertEquals(listOf(first, third, second), state.trophies())
        val partial = first.copy(platinum = null, remaining = third.remaining)
        assertEquals(listOf(partial), CinemaState(1, listOf(partial)).trophies())
        assertTrue(CinemaState(1, listOf(partial.copy(watched = films.take(1)))).trophies().isEmpty())
    }

    @Test
    fun categoriesSeparateAnimeAndCartoonsEvenWhenListedAsSeries() {
        fun show(id: String) = first.copy(id = seriesId("series|$id"), name = id,
            series = CinemaSeries("series", id, id))
        val episodes = (1..4).map { CinemaFilm(-100000 - it, "E$it", "2013-07-24") }
        val anime = show("tt3127798").copy(name = "Corpse Party: Tortured Souls", watched = episodes,
            platinum = award.copy(filmIds = episodes.map { it.id }.toSet()))
        val cartoon = show("tmdb:456")
        val series = show("tt0903747")
        assertEquals(TrophyCategory.Anime, anime.category())
        assertEquals(TrophyCategory.Cartoons, cartoon.category())
        assertEquals(TrophyCategory.Series, series.category())
        assertEquals(TrophyCategory.Films, first.category())
        var opened: Int? = null
        compose.setContent {
            NuvioTheme {
                Box(Modifier.size(980.dp, 650.dp).testTag("categories")) {
                    TrophyRoomContent(CinemaState(1, listOf(first, anime, cartoon, series)), {}, {}, { opened = it })
                }
            }
        }
        compose.runOnIdle {
            assertTrue(ControllerFocusEngine.requestFocus("trophy_264"))
            ControllerFocusEngine.handleEvent(ControllerEvent.Navigate(ControllerDirection.Down))
        }
        compose.waitUntil(3000) { ControllerFocusEngine.focusedNodeId.value == "trophy_${series.id}" }
        compose.runOnIdle { ControllerFocusEngine.handleEvent(ControllerEvent.Navigate(ControllerDirection.Down)) }
        compose.waitUntil(3000) { ControllerFocusEngine.focusedNodeId.value == "trophy_${anime.id}" }
        compose.onNodeWithText(anime.name).assertExists()
        compose.runOnIdle {
            ControllerFocusEngine.handleEvent(ControllerEvent.ButtonPressed(XboxButton.A))
        }
        compose.waitUntil(3000) { ControllerFocusEngine.focusedNodeId.value == "platinum_viewer" }
        compose.runOnIdle {
            ControllerFocusEngine.handleEvent(ControllerEvent.ButtonPressed(XboxButton.Y))
            assertEquals(anime.id, opened)
        }
        if (System.getenv("NUVIO_CINEMA_PREVIEW") == "1") {
            javax.imageio.ImageIO.write(compose.onNodeWithTag("categories").captureToImage().toAwtImage(),
                "png", java.io.File("build/cinema-categories.png"))
        }
    }

    @Test
    fun opensFromCinema() {
        var entered = false
        compose.setContent { NuvioTheme { CinemaContent(state, true, {}, {}, { entered = true }, {}) } }
        compose.runOnIdle {
            assertTrue(ControllerFocusEngine.requestFocus("cinema_trophies"))
            ControllerFocusEngine.handleEvent(ControllerEvent.ButtonPressed(XboxButton.A))
            assertTrue(entered)
        }
    }

    @Test
    fun completionSealShowsOnlyKnownDates() {
        val seal = mutableStateOf(FilmSeal("2025-05-10"))
        compose.setContent {
            NuvioTheme { FilmBadge(seal.value) }
        }
        compose.onNodeWithText("2025", substring = true).assertIsDisplayed()
        compose.runOnIdle { seal.value = FilmSeal(null) }
        compose.onNodeWithText("2025", substring = true).assertDoesNotExist()
    }

    @Test
    fun levelCountsRemainingFilmsAndStopsAtMaximum() {
        val count = mutableStateOf(0)
        compose.setContent {
            NuvioTheme {
                val films = FilmCompletions((1..count.value).associate { it.toString() to null })
                FilmMilestones(films, 0.dp)
            }
        }
        compose.onNodeWithText("5 ", substring = true).assertExists()
        compose.runOnIdle { count.value = 24 }
        compose.onNodeWithText("1 ", substring = true).assertExists()
        compose.runOnIdle { count.value = 25 }
        compose.onNodeWithText("25 ", substring = true).assertExists()
        compose.runOnIdle { count.value = 1001 }
        compose.onNodeWithText("1001", substring = true).assertExists()
        compose.onNodeWithText("25 ", substring = true).assertDoesNotExist()
    }

    @Test
    fun navigationReturnsFromFilmFilterToSelectedMedal() {
        val ledger = FilmCompletions((1..18).associate { it.toString() to "2023-06-24" })
        ControllerManager.notifyControllerInput()
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    ControllerNavigationHost(TrophyRoomRoute, AppScreenTab.Home, { true })
                    Box(Modifier.size(950.dp, 560.dp).testTag("milestones")) {
                        TrophyRoomContent(state.copy(films = ledger), {}, {}, {})
                    }
                }
            }
        }
        // Other tests may have left a different trophy in route focus history.
        compose.onNodeWithTag("trophy_264").assertIsDisplayed()
        compose.runOnIdle { assertTrue(ControllerFocusEngine.requestFocus("trophy_264")) }
        compose.waitForIdle()
        compose.runOnIdle { ControllerFocusEngine.handleEvent(ControllerEvent.Navigate(ControllerDirection.Up)) }
        compose.waitUntil(3000) { ControllerFocusEngine.focusedNodeId.value == "trophy_filter_Films" }
        compose.runOnIdle { ControllerFocusEngine.handleEvent(ControllerEvent.Navigate(ControllerDirection.Down)) }
        compose.waitUntil(3000) { ControllerFocusEngine.focusedNodeId.value == "trophy_264" }
    }

    @Test
    fun everyPrintHasAnInspectionEffect() {
        val prints = classicPrints.keys + worldArt.keys + trophyCatalog.keys
        assertTrue(prints.isNotEmpty())
        prints.forEach { id ->
            val effect = inspectionArt(id)
            assertTrue(effect.x in 0..100 && effect.y in 0..100, "Invalid effect position for $id")
            assertTrue(effect.color.alpha > 0f, "Invisible effect for $id")
        }
        assertEquals(Motion.Code, inspectionArt(2344).motion)
        assertEquals(Motion.Sparks, inspectionArt(9818).motion)
        assertEquals(Motion.Flash, inspectionArt(seriesId("anime|tt3127798")).motion)
    }

    @Test
    fun supernaturalUsesSeriesArtAndHeadlights() {
        val id = seriesId("series|tt0460681")
        val art = worldArt.getValue(id)
        assertEquals(TrophyCategory.Series, art.category)
        assertEquals(art, worldArt[seriesId("series|tmdb:1622")])
        assertEquals(Motion.Headlights, inspectionArt(id).motion)
        compose.setContent {
            NuvioTheme {
                Box(Modifier.size(400.dp).testTag("impala")) {
                    PlatinumEmblem(true, 1f, Modifier.size(400.dp), id)
                }
            }
        }
        if (System.getenv("NUVIO_CINEMA_PREVIEW") == "1") {
            javax.imageio.ImageIO.write(compose.onNodeWithTag("impala").captureToImage().toAwtImage(),
                "png", java.io.File("build/cinema-supernatural.png"))
        }
    }

    @Test
    fun hoverAndDirectionalFocusHighlightTheSameCardAndClearWhenTheMouseLeaves() {
        val testArtwork = "data:image/gif;base64,R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7"
        val withBackdrops = state.copy(collections = state.collections.map { it.copy(artworkPath = testArtwork) })
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    Box(Modifier.size(950.dp, 560.dp).testTag("room")) {
                        TrophyRoomContent(withBackdrops, {}, {}, {})
                    }
                }
            }
        }
        val room = compose.onNodeWithTag("room")
        val card = compose.onNodeWithTag("trophy_${first.id}")
        val medal = compose.onNodeWithTag("trophy_medal_${first.id}", useUnmergedTree = true)
        val next = compose.onNodeWithTag("trophy_${third.id}")
        fun topEdgeBrightness(item: SemanticsNodeInteraction): Float {
            val pixels = item.captureToImage().toPixelMap()
            return pixels[pixels.width / 2, 0].red
        }

        val resting = topEdgeBrightness(card)
        compose.onNodeWithTag("trophy_banner").assertDoesNotExist()
        val restingMedalCenter = medal.fetchSemanticsNode().boundsInRoot.center.y
        card.performMouseInput { moveTo(center) }
        val hovered = topEdgeBrightness(card)
        val liftedMedalCenter = medal.fetchSemanticsNode().boundsInRoot.center.y
        assertTrue(hovered > resting + .2f)
        assertTrue(liftedMedalCenter < restingMedalCenter)
        next.performMouseInput { moveTo(center) }
        assertEquals(resting, topEdgeBrightness(card), .02f)
        assertEquals(hovered, topEdgeBrightness(next), .02f)
        room.performMouseInput { moveTo(Offset(4f, 4f)) }
        assertEquals(resting, topEdgeBrightness(next), .02f)

        compose.runOnIdle {
            ControllerManager.notifyControllerInput()
            assertTrue(ControllerFocusEngine.requestFocus("trophy_${first.id}", triggerScroll = false))
        }
        // The controller uses a brighter inset outline, while the mouse keeps a thin edge.
        val focused = card.captureToImage().toPixelMap()
        assertTrue((1..5).maxOf { focused[focused.width / 2, it].red } > hovered + .25f)
        assertEquals(resting, topEdgeBrightness(next), .02f)
        assertEquals(liftedMedalCenter, medal.fetchSemanticsNode().boundsInRoot.center.y, 1f)
        compose.runOnIdle { ControllerManager.forceDeactivateController() }
        assertEquals(resting, topEdgeBrightness(card), .02f)
    }

    @Test
    fun inspectionOwnsControllerAndRestoresFocus() {
        ControllerManager.updateControllerGlyphs(true)
        ControllerManager.notifyControllerInput()
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    ControllerNavigationHost(TrophyRoomRoute, AppScreenTab.Home, { true })
                    Box(Modifier.size(950.dp, 560.dp)) {
                        TrophyRoomContent(state, { error("Unexpected exit") }, { error("Unexpected replay") }, { error("Unexpected open") })
                    }
                }
            }
        }
        fun send(event: ControllerEvent) = compose.runOnIdle { ControllerFocusEngine.handleEvent(event) }
        compose.waitUntil(3000) { ControllerFocusEngine.focusedNodeId.value == "trophy_264" }
        compose.onNodeWithTag("inspector").assertDoesNotExist()
        send(ControllerEvent.ButtonPressed(XboxButton.A))
        compose.waitUntil(3000) { ControllerFocusEngine.focusedNodeId.value == "platinum_viewer" }
        compose.onNodeWithTag("inspector").assertIsDisplayed()
        send(ControllerEvent.Navigate(ControllerDirection.Left))
        compose.onNodeWithText("3   /   3").assertExists()
        assertTrue(send(ControllerEvent.AnalogScroll(.5f, -.4f)))
        send(ControllerEvent.AnalogScroll(0f, 0f))
        if (System.getenv("NUVIO_CINEMA_PREVIEW") == "1") {
            javax.imageio.ImageIO.write(compose.onNodeWithTag("inspector").captureToImage().toAwtImage(),
                "png", java.io.File("build/cinema-inspect.png"))
        }
        send(ControllerEvent.Navigate(ControllerDirection.Right))
        compose.onNodeWithText("1   /   3").assertExists()
        send(ControllerEvent.ButtonPressed(XboxButton.B))
        compose.waitUntil(3000) { ControllerFocusEngine.focusedNodeId.value == "trophy_264" }
        compose.onNodeWithTag("inspector").assertDoesNotExist()
    }

    @Test
    fun replayAndOpenUseFocusedTrophy() {
        ControllerManager.notifyControllerInput()
        var replay = 0
        var opened = 0
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    ControllerNavigationHost(TrophyRoomRoute, AppScreenTab.Home, { true })
                    Box(Modifier.size(950.dp, 560.dp).testTag("room")) {
                        TrophyRoomContent(state, {}, { replay = it }, { opened = it })
                    }
                }
            }
        }
        compose.runOnIdle {
            assertTrue(ControllerFocusEngine.requestFocus("trophy_264"))
            ControllerFocusEngine.handleEvent(ControllerEvent.Navigate(ControllerDirection.Right))
        }
        compose.waitUntil(3000) { ControllerFocusEngine.focusedNodeId.value == "trophy_404609" }
        if (System.getenv("NUVIO_CINEMA_PREVIEW") == "1") {
            javax.imageio.ImageIO.write(compose.onNodeWithTag("room").captureToImage().toAwtImage(),
                "png", java.io.File("build/trophy-room.png"))
        }
        compose.runOnIdle {
            ControllerFocusEngine.handleEvent(ControllerEvent.ButtonPressed(XboxButton.X))
            assertEquals(404609, replay)
            assertTrue(ControllerFocusEngine.requestFocus("trophy_replay"))
            ControllerFocusEngine.handleEvent(ControllerEvent.ButtonPressed(XboxButton.A))
            assertEquals(404609, replay)
            assertTrue(ControllerFocusEngine.requestFocus("trophy_404609"))
            ControllerFocusEngine.handleEvent(ControllerEvent.ButtonPressed(XboxButton.A))
        }
        compose.waitUntil(3000) { ControllerFocusEngine.focusedNodeId.value == "platinum_viewer" }
        compose.runOnIdle {
            ControllerFocusEngine.handleEvent(ControllerEvent.Navigate(ControllerDirection.Down))
            assertEquals("platinum_collection", ControllerFocusEngine.focusedNodeId.value)
            ControllerFocusEngine.handleEvent(ControllerEvent.ButtonPressed(XboxButton.A))
            assertEquals(404609, opened)
        }
    }

    @Test
    fun shelfKeepsTheMedalSummaryInsideInspection() {
        ControllerManager.updateControllerGlyphs(true)
        ControllerManager.notifyControllerInput()
        var opened: Int? = null
        val movies = listOf(264 to "De Volta para o Futuro", 328 to "Jurassic Park", 1241 to "Harry Potter",
            645 to "James Bond", 931431 to "Mortal Kombat").mapIndexed { i, (id, name) ->
            first.copy(id = id, name = name, platinum = award.copy(date = "2026-05-0${8-i}"),
                watched = films.map { it.copy(title = "$name ${it.id}") })
        }
        val selectedMedal = movies.first { it.id == 328 }
        var medalCaption = ""
        compose.setContent {
            NuvioTheme {
                val localizedCaption = selectedMedal.medalCaption()
                androidx.compose.runtime.SideEffect { medalCaption = localizedCaption }
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {},
                    androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(.72f)) {
                    ControllerNavigationHost(TrophyRoomRoute, AppScreenTab.Home, { true })
                    Box(Modifier.size(1376.dp, 576.dp).testTag("shelf")) {
                        TrophyRoomContent(CinemaState(1, movies, films = FilmCompletions((1..18).associate {
                            it.toString() to "2026-05-08"
                        })), {}, {}, { opened = it })
                    }
                }
            }
        }
        fun move(direction: ControllerDirection, expected: String) {
            compose.runOnIdle { ControllerFocusEngine.handleEvent(ControllerEvent.Navigate(direction)) }
            compose.waitUntil(3000) { ControllerFocusEngine.focusedNodeId.value == expected }
            compose.waitForIdle()
        }
        compose.onNodeWithTag("trophy_264").assertIsDisplayed()
        compose.runOnIdle { assertTrue(ControllerFocusEngine.requestFocus("trophy_264")) }
        compose.waitForIdle()
        move(ControllerDirection.Right, "trophy_328")
        compose.onNodeWithText(selectedMedal.name + "   ·   " + medalCaption).assertDoesNotExist()
        if (System.getenv("NUVIO_CINEMA_PREVIEW") == "1") {
            javax.imageio.ImageIO.write(compose.onNodeWithTag("shelf").captureToImage().toAwtImage(),
                "png", java.io.File("build/cinema-shelf.png"))
        }
        compose.onNodeWithText("Jurassic Park 1").assertDoesNotExist()
        compose.runOnIdle {
            ControllerFocusEngine.handleEvent(ControllerEvent.ButtonPressed(XboxButton.A))
        }
        compose.waitUntil(3000) { ControllerFocusEngine.focusedNodeId.value == "platinum_viewer" }
        compose.onNodeWithText(medalCaption).assertIsDisplayed()
        compose.runOnIdle { ControllerFocusEngine.handleEvent(ControllerEvent.ButtonPressed(XboxButton.B)) }
        compose.waitUntil(3000) { ControllerFocusEngine.focusedNodeId.value == "trophy_328" }
        move(ControllerDirection.Up, "trophy_filter_Films")
        move(ControllerDirection.Right, "trophy_filter_Series")
        move(ControllerDirection.Right, "trophy_filter_Anime")
        move(ControllerDirection.Right, "trophy_filter_Cartoons")
        move(ControllerDirection.Left, "trophy_filter_Anime")
        move(ControllerDirection.Left, "trophy_filter_Series")
        move(ControllerDirection.Left, "trophy_filter_Films")
        move(ControllerDirection.Down, "trophy_328")
        compose.runOnIdle { assertEquals(null, opened) }
    }

    @Test
    fun animationAppearsAndDismissesAutomatically() {
        val showing = mutableStateOf(true)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            NuvioTheme {
                if (showing.value) PlatinumAnimation(first.name, Modifier.testTag("notice"), first.id) { showing.value = false }
            }
        }
        compose.mainClock.advanceTimeBy(1500)
        compose.onNodeWithText(first.name).assertIsDisplayed()
        if (System.getenv("NUVIO_CINEMA_PREVIEW") == "1") {
            javax.imageio.ImageIO.write(compose.onNodeWithTag("notice").captureToImage().toAwtImage(),
                "png", java.io.File("build/trophy-notice.png"))
        }
        compose.mainClock.advanceTimeBy(4500)
        compose.onNodeWithText(first.name).assertDoesNotExist()
    }
}
