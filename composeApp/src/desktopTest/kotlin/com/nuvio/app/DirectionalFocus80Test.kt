package com.nuvio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.nuvio.app.controller.*
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.core.ui.TvPad
import com.nuvio.app.core.ui.parallelFocusOutline
import com.nuvio.app.features.search.*
import com.nuvio.app.features.cinema.*
import com.nuvio.app.features.cinema.TrophyRoomContent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import com.nuvio.app.features.details.*
import com.nuvio.app.features.details.components.*
import com.nuvio.app.features.watchprogress.WatchProgressEntry
import java.io.File
import javax.imageio.ImageIO
import org.junit.After
import org.junit.Rule
import kotlin.test.*

class DirectionalFocus80Test {
    @get:Rule val ui = createComposeRule()

    @After fun reset() {
        ControllerManager.forceDeactivateController()
        ControllerFocusEngine.deferNavigationToCompose = false
        ControllerFocusEngine.onRouteOrTabChanged(null)
        ControllerFocusEngine.clearFocus()
        ControllerFocusEngine.setNavigationZoneExpanded(false)
    }

    private fun surface(reduce: Boolean = false, content: @Composable () -> Unit) {
        ControllerManager.notifyControllerInput()
        ui.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {},
                    LocalApexBrand provides true, LocalApexVisuals provides ApexVisuals(reduceMotion = reduce)) {
                    Box(Modifier.size(940.dp, 540.dp).testTag("screen").background(Color(0xff101114))) { content() }
                }
            }
        }
        ui.waitForIdle()
    }

    private fun capture(name: String) {
        ImageIO.write(ui.onNodeWithTag("screen").captureToImage().toAwtImage(), "png", File("build/focus-$name.png"))
    }

    @Test fun whitePlayButtonHasSeparateOuterRingAndKeepsProgress() = buttons(false)
    @Test fun reducedMotionPreservesContrast() = buttons(true)

    private fun buttons(reduce: Boolean) {
        lateinit var manager: FocusManager
        var selected = 0
        val series = MetaDetails("mock80", "series", "Entre estações", videos = (1..2).flatMap { s ->
            (1..22).map { e -> MetaVideo("mock80:$s:$e", "A viagem $e", season = s, episode = e) }
        })
        val progress = (1..9).associate { e ->
            val id = "mock80:1:$e"
            id to WatchProgressEntry(contentType = "series", parentMetaId = series.id, parentMetaType = series.type,
                videoId = id, title = series.name, seasonNumber = 1, episodeNumber = e,
                lastPositionMs = 2000000, durationMs = 2000000, lastUpdatedEpochMs = 1, isCompleted = true)
        }
        surface(reduce) {
            manager = LocalFocusManager.current
            Column(Modifier.fillMaxSize().padding(40.dp), verticalArrangement = Arrangement.spacedBy(30.dp)) {
                DetailActionButtons(playLabel = "Retomar T1 E10", focusPrimaryOnEntry = true, playProgress = .35f,
                    pinnedAction = DetailSecondaryAction("Salvar", Icons.Default.Add),
                    secondaryActions = listOf(DetailSecondaryAction("Extra", Icons.Default.Add)), actionsMenuLabel = "Mais")
                DetailSeriesContent(series, preferredSeasonNumber = 1, progressByVideoId = progress,
                    onEpisodeClick = {}, onSeasonLongPress = { selected = it })
            }
        }
        val play = ui.onNodeWithText("Retomar T1 E10").assertIsFocused()
        val bounds = play.fetchSemanticsNode().boundsInRoot
        val pixels = ui.onNodeWithTag("screen").captureToImage().toPixelMap()
        val x = bounds.center.x.toInt()
        val y = bounds.top.toInt()
        assertTrue((2..7).any { pixels[x, y - it].red > .8f }, "Outer focus missing")
        assertTrue((1..3).any { pixels[x, y - it].red < .2f }, "No gap around white button")
        capture(if (reduce) "reduced" else "resume")
        fun move(direction: FocusDirection) {
            ui.runOnIdle { assertTrue(manager.moveFocus(direction)) }
            ui.waitForIdle()
        }
        move(FocusDirection.Right)
        ui.onNodeWithContentDescription("Salvar").assertIsFocused()
        capture("save")
        move(FocusDirection.Right)
        ui.onNodeWithContentDescription("Mais").assertIsFocused()
        move(FocusDirection.Down)
        val menu = ui.onNode(hasContentDescription("Season 1", substring = true))
        menu.assertIsFocused()
        capture("season")
        ui.runOnIdle { assertTrue(TvPad.dispatch(manager, ControllerEvent.ButtonPressed(XboxButton.A))) }
        assertEquals(1, selected)
        move(FocusDirection.Down)
        ui.onNode(isFocused() and hasText("Season", substring = true)).assertIsDisplayed()
        move(FocusDirection.Up)
        menu.assertIsFocused()
    }

    private fun checkEdges(id: String, label: String) {
        ui.runOnIdle { assertTrue(ControllerFocusEngine.requestFocus(id), id) }
        ui.waitForIdle()
        capture(id)
        val box = ui.onNodeWithText(label).fetchSemanticsNode().boundsInRoot
        val image = ui.onNodeWithTag("screen").captureToImage().toPixelMap()
        val x = box.center.x.toInt()
        val y = box.center.y.toInt()
        fun bright(x: Int, y: Int) = image[x,y].red > .8f
        assertTrue((1..7).any { bright(box.left.toInt() - it, y) }, "left $id $box")
        assertTrue((0..7).any { bright(box.right.toInt() + it, y) }, "right $id $box")
        assertTrue((1..7).any { bright(x, box.top.toInt() - it) }, "top $id $box")
        assertTrue((0..7).any { bright(x, box.bottom.toInt() + it) }, "bottom $id $box")
    }

    @Test fun recentTermsAndRemovalHaveIndependentRingsDuringSourceRefresh() {
        val term = "Harry Potter e as Relíquias da Morte – Parte 2"
        val movie = com.nuvio.app.features.home.MetaPreview("1", "movie", "Duna")
        surface {
            TvSearchWorkspace("", rememberLazyListState(), SearchUiState(),
                DiscoverUiState(items = listOf(movie)), false, true,
                com.nuvio.app.core.network.NetworkCondition.Unknown, emptySet(), emptySet(),
                null, {}, {}, {}, null, recent = listOf(term, "Duna"))
        }
        checkEdges("search_hint_0", term)
        ui.onAllNodes(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.ProgressBarRangeInfo))
            .assertCountEquals(0)
    }

    @Test fun socialTabsAndGroupActionsKeepAllEdges() {
        val sample = Json.parseToJsonElement("""{"groups":[{"id":"1","accepted":true,"name":"Cinema de sexta",
            "progress":{"name":"Dark","media":"demo","kind":"series","season":2,"episode":5,"position":"1934000","duration":"3300000"}}]}""").jsonObject
        surface {
            val scope = rememberCoroutineScope()
            val rooms = remember { SocialRooms(-1, "demo", scope, sample).apply { selectedGroup = "1" } }
            CompositionLocalProvider(LocalSocialRooms provides rooms) {
                SocialTabsFrame(0.dp, true, {}, partyContent = { SocialRoomPage(it, {}, {}) },
                    groupContent = { SocialGroupsPage(rooms, it, emptyMap()) }) {}
            }
        }
        checkEdges("social_tab_Feed", "Feed")
        ui.onNodeWithText("Grupos").performClick()
        checkEdges("group_back", "Meus grupos")
        checkEdges("group_play", "Assistir juntos")
        checkEdges("group_resume", "Retomar")
    }

    @Test fun dockMicrophoneAndDiscoverPoster() {
        val movie = com.nuvio.app.features.home.MetaPreview("1", "movie", "Duna")
        surface {
            Column {
                Box(Modifier.padding(10.dp)) {
                    TvSearchInput(remember { DockSearchState(mutableStateOf("")) }, 250.dp, 1f,
                        Color.White, Color.Gray, Color.White, 0)
                }
                CompositionLocalProvider(com.nuvio.app.core.ui.LocalInlinePosterHighlight provides true) {
                    TvSearchWorkspace("", rememberLazyListState(), SearchUiState(),
                        DiscoverUiState(items = listOf(movie)), false, true,
                        com.nuvio.app.core.network.NetworkCondition.Unknown, emptySet(), emptySet(),
                        null, {}, {}, {}, null, recent = listOf("Duna"))
                }
            }
        }
        ui.runOnIdle { assertTrue(ControllerFocusEngine.requestFocus(DockSearchVoiceId)) }
        ui.waitForIdle()
        capture("voice")
        val voice = ui.onNodeWithTag("screen").captureToImage().toPixelMap()
        assertTrue((12..17).any { voice[243,it].red > .8f })
        assertTrue((253..257).any { voice[it,26].red > .8f })
        ui.runOnIdle { assertTrue(ControllerFocusEngine.requestFocus("search_card_movie:1")) }
        ui.waitForIdle()
        capture("discover")
        val grid = ui.onNodeWithTag("screen").captureToImage().toPixelMap()
        val firstEdge = (145..220).firstOrNull { grid[95,it].red > .8f }
        assertNotNull(firstEdge, "Missing top edge on the zoomed poster")
    }

    @Test fun detailSectionsHaveVisibleFocus() {
        surface {
            Column(Modifier.padding(24.dp)) {
                DetailCastSection(listOf(MetaPerson("Ana")), onCastClick = { _, _ -> })
                DetailCommentsSection(listOf(com.nuvio.app.features.trakt.TraktCommentReview(1L, "Bia", comment = "Excelente")),
                    false, false, false, null, {}, {}, {})
            }
        }
        for (name in listOf("Ana", "Bia")) {
            val target = ui.onNodeWithText(name)
            target.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.RequestFocus)
            ui.waitForIdle()
            target.assertIsFocused()
            capture(name)
            if (name == "Ana") {
                val photo = ui.onNodeWithTag("screen").captureToImage().toPixelMap()
                assertTrue((40..47).any { photo[it,110].red > .8f })
            } else {
                val box = target.fetchSemanticsNode().boundsInRoot
                val pixels = ui.onNodeWithTag("screen").captureToImage().toPixelMap()
                assertTrue((1..6).any { pixels[box.left.toInt()-it, box.center.y.toInt()].red > .8f })
            }
        }
    }

    @Test fun trailerFilterKeepsLeftEdge() {
        surface {
            Box(Modifier.padding(24.dp)) {
                DetailTrailersSection(listOf(MetaTrailer("1", "", "Intro", "YouTube"),
                    MetaTrailer("2", "", "Spoiler", "YouTube", type = "Teaser")), onTrailerClick = {})
            }
        }
        val tab = ui.onNode(hasText("Trailer (1)") and hasClickAction())
        tab.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.RequestFocus)
        ui.waitForIdle()
        capture("filter")
        tab.assertIsFocused()
        val box = tab.fetchSemanticsNode().boundsInRoot
        val pixels = ui.onNodeWithTag("screen").captureToImage().toPixelMap()
        assertTrue((1..6).any { pixels[box.left.toInt()-it, box.center.y.toInt()].red > .8f })
    }

    @Test fun bottomDetailPosterClearsHints() {
        surface {
            androidx.compose.foundation.lazy.LazyColumn {
                item { Spacer(Modifier.height(400.dp)) }
                item { DetailPosterRailSection("Similar", listOf(com.nuvio.app.features.home.MetaPreview("1", "movie", "Duna")),
                    emptySet(), horizontalScrollPadding = 24.dp, modifier = Modifier.padding(horizontal = 24.dp),
                    onPosterClick = {}) }
                item { Spacer(Modifier.height(56.dp)) }
            }
        }
        val poster = ui.onAllNodes(hasClickAction())[0]
        poster.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.RequestFocus)
        ui.waitForIdle()
        capture("bottom")
        poster.assertIsFocused()
        assertTrue(poster.fetchSemanticsNode().boundsInRoot.bottom <= 490f)
    }

    @Test fun focusedProfileKeepsBadgeAboveRing() {
        val profile = com.nuvio.app.features.profiles.NuvioProfile(name = "Ana", pinEnabled = true)
        var editing by mutableStateOf(false)
        ControllerFocusEngine.deferNavigationToCompose = true
        surface {
            com.nuvio.app.features.profiles.TvProfilePicker(listOf(profile), editing, true, false,
                onProfileClick = {}, onAdd = {}, onManage = {}, onBack = null)
        }
        for (edit in listOf(false, true)) {
            ui.runOnIdle { editing = edit }
            ui.waitForIdle()
            ui.onNodeWithTag("tv_picker_profile_1").assertIsFocused()
            val icon = ui.onNodeWithContentDescription(if (edit) "Edit" else "PIN required", useUnmergedTree = true)
            icon.assertIsDisplayed()
            capture(if (edit) "edit-avatar" else "pin")
        }
    }

    @Test fun seriesFocusStopsAtSeasonsBeforeEpisodes() {
        fun episode(s: Int, e: Int) = CinemaFilm(episodeCode(s, e)!!, "Show $s-$e", "2001-01-01")
        val show = FranchiseProgress(10, "Example", emptyList(),
            (1..2).flatMap { s -> (1..8).map { episode(s, it) } }, series = CinemaSeries("series", "tt123", "Show"))
        surface { CinemaCollectionContent(show, {}, {}) }
        ui.mainClock.autoAdvance = false
        val engine = ControllerFocusEngine
        fun send(event: ControllerEvent, id: String) {
            ui.runOnIdle { assertTrue(engine.handleEvent(event)) }
            ui.mainClock.advanceTimeBy(500)
            ui.waitForIdle()
            assertEquals(id, engine.focusedNodeId.value)
        }
        ui.runOnIdle { assertTrue(engine.requestFocus("collection_next_10")) }
        send(ControllerEvent.Navigate(ControllerDirection.Down), "collection_10_season_1")
        send(ControllerEvent.Navigate(ControllerDirection.Right), "collection_10_season_2")
        send(ControllerEvent.ButtonPressed(XboxButton.A), "collection_10_season_2")
        ui.onNodeWithTag("collection_rail_season_2").assertExists()
        capture("collection-season")
        send(ControllerEvent.Navigate(ControllerDirection.Down), "collection_10_film_${episodeCode(2,1)}")
        send(ControllerEvent.Navigate(ControllerDirection.Up), "collection_10_season_2")
    }

    @Test fun trophyFiltersHaveTopAndLeftClearance() {
        surface { TrophyRoomContent(CinemaState(), {}, {}, {}, showBack = false) }
        val label = ui.onNode(hasText("Movies  0") and hasClickAction())
            .fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].first().text
        checkEdges("trophy_filter_Films", label)
    }

    @Test fun cursorRemainsHiddenAcrossFocusAndRouteChangesUntilMotion() {
        ControllerManager.notifyControllerInput()
        try {
            assertTrue(ControllerManager.cursorHidden.value)
            ControllerFocusEngine.onRouteOrTabChanged(null)
            ControllerManager.forceDeactivateController()
            assertTrue(ControllerManager.cursorHidden.value)
            ControllerManager.notifyControllerInput()
            ControllerManager.notifyPointerMoved()
            assertFalse(ControllerManager.cursorHidden.value)
            assertFalse(ControllerManager.isNavigationActive.value)
        } finally {
            ControllerManager.notifyPointerMoved()
        }
    }

    @Test fun outlineKeepsCornerCentersAtEveryOffset() {
        val rect = androidx.compose.ui.geometry.RoundRect(0f, 0f, 130f, 32f,
            androidx.compose.ui.geometry.CornerRadius(16f))
        val base = androidx.compose.ui.graphics.Outline.Rounded(rect)
        for (offset in listOf(3f, -3f, 6.75f)) {
            val result = (base.parallelFocusOutline(offset) as androidx.compose.ui.graphics.Outline.Rounded).roundRect
            assertEquals(16f, result.left + result.topLeftCornerRadius.x)
            assertEquals(114f, result.right - result.bottomRightCornerRadius.x)
            assertEquals(16f, result.bottom - result.bottomRightCornerRadius.y)
        }
    }

    @Test fun lastLibraryRowScrollsClearOfHints() {
        val previous = ControllerManager.screenContext.value
        try {
            ControllerManager.updateScreenContext(ControllerScreenContext(screenType = ControllerScreenType.Library,
                backLabel = "Voltar"))
            surface {
                Box(Modifier.fillMaxSize()) {
                    androidx.compose.foundation.lazy.LazyColumn(
                        Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = TvFullHintInset),
                    ) {
                        items(5) { index ->
                            Box(Modifier.fillMaxWidth().height(106.dp).padding(horizontal = 20.dp, vertical = 6.dp)
                                .testTag("library$index").controllerFocusable(id = "library$index", onSelect = {})
                                .background(Color.DarkGray, androidx.compose.foundation.shape.RoundedCornerShape(12.dp)))
                        }
                    }
                    ControllerHintBar(listOf(ControllerHintItem(XboxGlyph.A, "Selecionar"),
                        ControllerHintItem(XboxGlyph.B, "Voltar")), Modifier.align(androidx.compose.ui.Alignment.BottomEnd)
                        .padding(end = 20.dp, bottom = 12.dp).testTag("toolbar"))
                }
            }
            ui.runOnIdle { assertTrue(ControllerFocusEngine.requestFocus("library4")) }
            ui.waitForIdle()
            val last = ui.onNodeWithTag("library4").fetchSemanticsNode().boundsInRoot
            val hints = ui.onNodeWithTag("toolbar").fetchSemanticsNode().boundsInRoot
            assertTrue(last.bottom + 5 <= hints.top, "Last row $last overlaps hints $hints")
        } finally {
            ControllerManager.updateScreenContext(previous)
        }
    }

    @Test fun hintsFollowTheDockAndKeepTheirLabelsReadable() {
        val previous = ControllerManager.isDualSenseActive.value
        val style = mutableStateOf(TvDockStyle.Glass)
        try {
            ControllerManager.updateControllerGlyphs(true)
            surface {
                CompositionLocalProvider(LocalTvDockConfiguration provides TvDockConfiguration(TvDockPreferences(style = style.value))) {
                    Column(Modifier.fillMaxSize(), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(28.dp, androidx.compose.ui.Alignment.CenterVertically)) {
                        TvModernSidebar(HtpcTab.Library, {}, preview = true)
                        ControllerHintBar(listOf(ControllerHintItem(XboxGlyph.A, "Selecionar"),
                            ControllerHintItem(XboxGlyph.B, "Voltar")), Modifier.testTag("hints"))
                    }
                }
            }
            for (theme in TvDockStyle.entries) {
                ui.runOnIdle { style.value = theme }
                ui.waitForIdle()
                val image = ui.onNodeWithTag("hints").captureToImage().toPixelMap()
                val label = ui.onNodeWithText("Selecionar").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
                val bar = ui.onNodeWithTag("hints").fetchSemanticsNode().boundsInRoot
                val x = (label.left - bar.left).toInt()
                val samples = (x until x + label.width.toInt()).flatMap { col ->
                    (0 until image.height).map { row -> image[col, row].red }
                }
                if (theme == TvDockStyle.Frosted) assertTrue(samples.min() < .3f && image[9, image.height / 2].red > .6f)
                else assertTrue(samples.max() > .7f && image[9, image.height / 2].red < .4f)
                capture("hints-$theme")
            }
        } finally {
            ControllerManager.updateControllerGlyphs(previous)
        }
    }

    @Test fun feedGroupOpensAndAllEightRowsCanBeVisited() {
        val friend = SocialPerson("bia", "Bia", "")
        val movies = (1..8).map {
            SocialEvent("bia", "2026-12-29", "Lista", "Uma aventura em família · Parte $it", "local$it", "movie")
        }
        val group = groupedFeed(movies).single()
        var opened = ""
        surface {
            SocialBoard(true, "", "", false, listOf(friend), listOf(group), emptyList(),
                mapOf("bia" to friend), false, "", rememberLazyListState(),
                {}, {}, {}, {}, null, null, {}, { _, id, _ -> opened = id })
        }
        val engine = ControllerFocusEngine
        val id = group.feedKey()
        fun send(event: ControllerEvent) {
            ui.runOnIdle { assertTrue(engine.handleEvent(event)) }
            ui.waitForIdle()
        }
        val select = ControllerEvent.ButtonPressed(XboxButton.A)
        ui.runOnIdle { assertTrue(engine.requestFocus("social_event_$id")) }
        capture("feed")
        send(select)
        repeat(8) { index ->
            send(ControllerEvent.Navigate(ControllerDirection.Down))
            assertEquals("social_group_${id}_$index", engine.focusedNodeId.value)
            ui.onNodeWithText(movies[index].name).assertIsDisplayed()
            if (index == 1) capture("expanded")
        }
        send(select)
        assertEquals("local8", opened)
        repeat(8) { send(ControllerEvent.Navigate(ControllerDirection.Up)) }
        assertEquals("social_event_$id", engine.focusedNodeId.value)
        send(select)
        ui.onNodeWithText(movies.first().name).assertDoesNotExist()
    }
}
