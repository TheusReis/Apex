package com.nuvio.app

import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import com.nuvio.app.core.ui.nuvioTrackFocusPresence
import com.nuvio.app.core.ui.ComposePopupFocus
import com.nuvio.app.features.settings.AppIconPicker
import com.nuvio.app.features.settings.AppIconSettingsState
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.nuvio.app.controller.ControllerFocusEngine
import com.nuvio.app.controller.ControllerGlobalHandlers
import com.nuvio.app.controller.ControllerDirection
import com.nuvio.app.controller.ControllerEvent
import com.nuvio.app.controller.ControllerManager
import com.nuvio.app.controller.XboxButton
import com.nuvio.app.controller.XboxButtonGlyphBadge
import com.nuvio.app.controller.XboxGlyph
import com.nuvio.app.controller.controllerFocusable
import com.nuvio.app.core.ui.NuvioPosterCard
import com.nuvio.app.core.ui.NuvioBackButton
import com.nuvio.app.core.ui.LocalScreenActive
import com.nuvio.app.core.ui.NuvioScreen
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.features.collection.CollectionFolder
import com.nuvio.app.features.collection.CollectionSource
import com.nuvio.app.features.home.components.HomeCollectionRowSection
import com.nuvio.app.features.home.components.HomeContinueWatchingFocusGroup
import com.nuvio.app.features.home.focusInitialWatchingShelf
import com.nuvio.app.features.home.HOME_CONTINUE_WATCHING_SECTION_KEY
import com.nuvio.app.core.ui.NuvioShelfSection
import com.nuvio.app.features.home.restoreCollectionFocus
import com.nuvio.app.features.home.tvCollectionHero
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.home.TvHeroInfo
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.MetaTrailer
import com.nuvio.app.features.details.components.DesktopDetailHero
import com.nuvio.app.features.details.components.DetailAdditionalInfoSection
import com.nuvio.app.features.details.components.DetailTrailersSection
import com.nuvio.app.features.home.components.TvModernHomeHero
import com.nuvio.app.features.home.components.tvModernRowsHeight
import com.nuvio.app.features.settings.SettingsCategory
import androidx.compose.ui.semantics.getOrNull
import com.nuvio.app.features.settings.isEnabledByPolicy
import com.nuvio.app.features.settings.SettingsPage
import com.nuvio.app.features.settings.isFixedApexLayout
import com.nuvio.app.features.settings.SettingsScreen
import nuvio.composeapp.generated.resources.compose_about_made_with
import com.nuvio.app.features.search.*
import com.nuvio.app.features.streams.AddonStreamGroup
import com.nuvio.app.features.streams.StreamItem
import com.nuvio.app.features.streams.StreamList
import com.nuvio.app.features.streams.StreamsUiState
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.settings_appearance_app_language
import nuvio.composeapp.generated.resources.action_ok
import nuvio.composeapp.generated.resources.action_back
import nuvio.composeapp.generated.resources.compose_nav_home
import nuvio.composeapp.generated.resources.compose_nav_search
import nuvio.composeapp.generated.resources.compose_search_discover_title
import nuvio.composeapp.generated.resources.compose_search_recent_searches
import nuvio.composeapp.generated.resources.details_actions_menu_label
import nuvio.composeapp.generated.resources.details_show_details
import nuvio.composeapp.generated.resources.discover_all_genres
import nuvio.composeapp.generated.resources.hero_add_to_library
import nuvio.composeapp.generated.resources.hero_mark_watched
import org.jetbrains.compose.resources.getString
import org.junit.After
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFalse

class TvInterfacePortTest {
    @get:Rule
    val compose = createComposeRule()

    @After
    fun clearNavigation() {
        ControllerManager.forceDeactivateController()
        ControllerFocusEngine.deferNavigationToCompose = false
        ControllerFocusEngine.isHomeTabActive = false
        ControllerFocusEngine.onRouteOrTabChanged(null)
        ControllerFocusEngine.clearFocus()
        ControllerFocusEngine.setNavigationZoneExpanded(false)
    }

    @Test
    fun recyclingFocusedShelfPreservesPartialMouseScroll() {
        lateinit var list: LazyListState
        val firstPresent = mutableStateOf(true)
        ControllerFocusEngine.isHomeTabActive = true
        ControllerManager.notifyControllerInput()
        compose.setContent {
            NuvioTheme {
                Box(Modifier.size(720.dp, 300.dp)) {
                    list = rememberLazyListState()
                    NuvioScreen(listState = list, topPadding = 0.dp, alignFocusedItemToStart = true) {
                        item("first") {
                            Box(Modifier.size(200.dp, 200.dp)) {
                                if (firstPresent.value) Box(Modifier.size(120.dp).controllerFocusable("old_card", onSelect = {}))
                                Box(Modifier.size(120.dp).controllerFocusable("other_card", onSelect = {}))
                            }
                        }
                        item("more") { Spacer(Modifier.height(500.dp)) }
                    }
                }
            }
        }
        compose.runOnIdle {
            assertTrue(ControllerFocusEngine.requestFocus("old_card", triggerScroll = false))
            ControllerManager.forceDeactivateController()
            list.dispatchRawDelta(64f)
        }
        compose.runOnIdle {
            assertEquals(64, list.firstVisibleItemScrollOffset)
            firstPresent.value = false
        }
        compose.runOnIdle { assertEquals(64, list.firstVisibleItemScrollOffset) }
    }

    @Test
    fun homeStartsOnTheFirstWatchingCardEvenWhenCollectionsLoadFirst() {
        val watchingReady = mutableStateOf(false)
        lateinit var homeList: LazyListState
        ControllerFocusEngine.onRouteOrTabChanged("startup-previous")
        ControllerFocusEngine.onRouteOrTabChanged("startup-home")
        ControllerManager.notifyControllerInput()
        compose.setContent {
            NuvioTheme {
                Box(Modifier.size(720.dp, 300.dp)) {
                    homeList = rememberLazyListState()
                    val watchingList = rememberLazyListState()
                    LaunchedEffect(watchingReady.value) {
                        if (watchingReady.value) focusInitialWatchingShelf(homeList, watchingList)
                    }
                    NuvioScreen(listState = homeList, topPadding = 0.dp, alignFocusedItemToStart = true) {
                        if (watchingReady.value) item(HOME_CONTINUE_WATCHING_SECTION_KEY) {
                            NuvioShelfSection("Watching", listOf("first", "second"),
                                key = { it }, state = watchingList, focusGroup = HomeContinueWatchingFocusGroup) { id ->
                                Box(Modifier.size(120.dp, 100.dp).controllerFocusable("watching_$id", onSelect = {}))
                            }
                        }
                        item("collections") {
                            Box(Modifier.size(120.dp, 110.dp).controllerFocusable("collection_first", onSelect = {}))
                        }
                        item("catalog") { Spacer(Modifier.height(320.dp)) }
                    }
                }
            }
        }
        compose.waitUntil(3000) { ControllerFocusEngine.focusedNodeId.value == "collection_first" }
        compose.runOnIdle { watchingReady.value = true }
        compose.waitUntil(3000) { ControllerFocusEngine.focusedNodeId.value == "watching_first" }
        compose.runOnIdle { assertEquals(0, homeList.firstVisibleItemIndex) }
    }

    @Test
    fun socialProfileOverviewShowsOnlyTheChosenSharedMedal() {
        val profile = Json.parseToJsonElement(
            """{"active":true,"prefs":{"pinned":"Chosen collection","favorites":"First title · Second title"},
                "medals":[{"name":"Other collection","level":2,"seal":true},{"name":"Chosen collection","level":6,"seal":true}]}"""
        ).jsonObject
        compose.setContent {
            NuvioTheme {
                SocialProfilePage(
                    profile, "tester", "", "", "", SocialProfileCounts(), false, "",
                    onBack = {}, onTitle = { _, _, _ -> }, onSave = null,
                )
            }
        }

        compose.onNodeWithText("Chosen collection").assertIsDisplayed()
        compose.onNodeWithText("Other collection").assertDoesNotExist()
        compose.onNodeWithText("First title").assertIsDisplayed()
        compose.onNodeWithText("Ver conquistas").performClick()
        compose.onNodeWithText("Other collection").assertIsDisplayed()
    }

    @Test
    fun tvUsesDualSenseGlyphsBeforeTheControllerIsDetected() {
        ControllerManager.updateControllerGlyphs(false)
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    Row {
                        listOf(XboxGlyph.A, XboxGlyph.B, XboxGlyph.X, XboxGlyph.Y, XboxGlyph.LB_RB).forEach {
                            XboxButtonGlyphBadge(it)
                        }
                    }
                }
            }
        }

        listOf("✕", "○", "□", "△").forEach { symbol ->
            compose.onNodeWithContentDescription(symbol).assertIsDisplayed()
        }
        listOf("L1", "R1").forEach { symbol ->
            compose.onNodeWithText(symbol).assertIsDisplayed()
        }
    }

    @Test
    fun tvSearchCanRecoverFromEmptyResultsWithALocalTitle() {
        var chosen = ""
        val card = MetaPreview("42", "movie", "Coração de Fogo")
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    TvSearchWorkspace("coracao de fogo 2", rememberLazyListState(),
                        SearchUiState(emptyStateReason = SearchEmptyStateReason.NoResults), DiscoverUiState(),
                        false, false, com.nuvio.app.core.network.NetworkCondition.Unknown, emptySet(), emptySet(),
                        null, {}, {}, {}, null, home = listOf(card), onQuery = { chosen = it })
                }
            }
        }
        compose.onNodeWithText(card.name).assertIsDisplayed().performClick()
        assertEquals(card.name, chosen)
    }

    @Test
    fun tvSearchRecentTermsAndSurpriseRespectSelection() {
        val movie = MetaPreview("1", "movie", "Duna", releaseInfo = "2021", imdbRating = "8.0")
        val show = MetaPreview("2", "series", "Duna", releaseInfo = "2024", imdbRating = "7.0")
        var selected: MetaPreview? = null
        var removed = ""
        var query = ""
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    Box(Modifier.size(950.dp, 450.dp).testTag("search74")) {
                        TvSearchWorkspace("", rememberLazyListState(), SearchUiState(),
                            DiscoverUiState(items = listOf(movie, show)), false, false,
                            com.nuvio.app.core.network.NetworkCondition.Unknown, emptySet(), emptySet(),
                            null, {}, {}, { selected = it }, null, recent = listOf("Duna"),
                            onQuery = { query = it }, onRemove = { removed = it }, refine = DiscoveryFilters(minimum = 8))
                    }
                }
            }
        }
        fun activate(id: String) {
            compose.runOnIdle {
                assertTrue(ControllerFocusEngine.requestFocus(id))
                ControllerFocusEngine.handleEvent(ControllerEvent.ButtonPressed(XboxButton.A))
            }
        }
        activate("search_hint_0")
        assertEquals("Duna", query)
        activate("search_remove_0")
        assertEquals("Duna", removed)
        activate("discover_pick")
        assertEquals(movie, selected)
        activate("discover_expand")
        javax.imageio.ImageIO.write(compose.onNodeWithTag("search74").captureToImage().toAwtImage(), "png",
            java.io.File("build/search74.png"))
    }

    @Test
    fun tvSearchDeduplicatesAndOrdersExactHits() {
        val hit = MetaPreview("1", "movie", "Alien")
        val sequel = hit.copy(id = "2", name = "Alien 2")
        val show = hit.copy(type = "series")
        assertEquals(listOf(hit, show, sequel), tvResults(listOf(sequel, hit, show, hit), "alien"))
    }

    @Test
    fun tvSearchLeavesSpaceForTheDockAndHasNoBackButton() {
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    TvSearchWorkspace("", rememberLazyListState(),
                        SearchUiState(), DiscoverUiState(), false, false, com.nuvio.app.core.network.NetworkCondition.Unknown,
                        emptySet(), emptySet(), null, {}, {}, null, null, topChromePadding = HtpcChromeHeight)
                }
            }
        }
        val label = runBlocking { getString(Res.string.action_back) }
        compose.onNodeWithContentDescription(label).assertDoesNotExist()
        val search = runBlocking { getString(Res.string.compose_search_discover_title) }
        assertTrue(compose.onNodeWithText(search).fetchSemanticsNode().boundsInRoot.top >= HtpcChromeHeight.value)
    }

    @Test
    fun tvSearchFocusesFirstResultAndFilters() {
        val movie = MetaPreview("1", "movie", "Alien")
        val show = MetaPreview("2", "series", "Alien Earth")
        val section = com.nuvio.app.features.home.HomeCatalogSection("test","Movies","","Test",
            com.nuvio.app.features.catalog.CatalogTarget.Addon("", "movie", "test"), listOf(show,movie,movie))
        val submit = mutableStateOf<String?>("Alien")
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    Box(Modifier.size(950.dp, 450.dp).testTag("searchDemo")) {
                        TvSearchWorkspace("Alien", rememberLazyListState(), SearchUiState(sections = listOf(section)), DiscoverUiState(),
                            false, false, com.nuvio.app.core.network.NetworkCondition.Unknown, emptySet(), emptySet(),
                            submit.value, { submit.value = null }, {}, {}, null)
                    }
                }
            }
        }
        compose.waitForIdle()
        javax.imageio.ImageIO.write(compose.onNodeWithTag("searchDemo").captureToImage().toAwtImage(), "png", java.io.File("build/tv85.png"))
        compose.runOnIdle {
            assertEquals("search_card_movie:1", ControllerFocusEngine.focusedNodeId.value)
            assertTrue(ControllerFocusEngine.requestFocus("search_filter_series"))
            ControllerFocusEngine.handleEvent(ControllerEvent.ButtonPressed(XboxButton.A))
        }
        compose.waitForIdle()
        compose.runOnIdle {
            assertTrue(ControllerFocusEngine.requestFocus("search_card_series:2"))
            assertFalse(ControllerFocusEngine.requestFocus("search_card_movie:1"))
        }
    }

    @Test
    fun tvSearchDownAndUpMoveOnePosterRowAtATime() {
        val results = (0..19).map { MetaPreview(it.toString(), "movie", "Filme $it") }
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    Box(Modifier.size(950.dp, 450.dp)) {
                        TvSearchWorkspace("", rememberLazyListState(),
                            SearchUiState(), DiscoverUiState(items = results),
                            false, false, com.nuvio.app.core.network.NetworkCondition.Unknown, emptySet(), emptySet(),
                            null, {}, {}, {}, null)
                    }
                }
            }
        }
        compose.runOnIdle { assertTrue(ControllerFocusEngine.requestFocus("search_card_movie:1")) }
        fun move(direction: ControllerDirection, poster: Int) {
            compose.runOnIdle { ControllerFocusEngine.handleEvent(ControllerEvent.Navigate(direction)) }
            compose.waitUntil(3000) { ControllerFocusEngine.focusedNodeId.value == "search_card_movie:$poster" }
        }
        move(ControllerDirection.Down, 6)
        move(ControllerDirection.Down, 11)
        move(ControllerDirection.Down, 16)
        move(ControllerDirection.Down, 16)
        move(ControllerDirection.Up, 11)
        move(ControllerDirection.Up, 6)
        move(ControllerDirection.Up, 1)
    }

    @Test
    fun tvDiscoverFiltersLocalizeTheDefaultAndKeepTheCatalogValue() {
        val catalog = DiscoverCatalogOption("test", "Test", "", "movie", "movies", "Catálogo de teste",
            genreOptions = listOf("None", "Drama"), genreRequired = true)
        val allGenres = runBlocking { getString(Res.string.discover_all_genres) }
        var selected: String? = "None"
        compose.setContent {
            NuvioTheme {
                DiscoverFilterRow(
                    DiscoverUiState(typeOptions = listOf("movie"), selectedType = "movie",
                        catalogOptions = listOf(catalog), selectedCatalogKey = catalog.key, selectedGenre = "None"),
                    onTypeSelected = {}, onCatalogSelected = {}, onGenreSelected = { selected = it },
                    profileStyle = true,
                )
            }
        }
        if (allGenres != "None") compose.onNodeWithText("None").assertDoesNotExist()
        compose.onNodeWithText(allGenres).performClick()
        compose.onNodeWithText("Drama").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals("Drama", selected) }
    }

    @Test
    fun searchExpandsInsideTheDockAndMovesDownIntoTheGrid() {
        val tab = mutableStateOf(HtpcTab.Home)
        val search = DockSearchState(mutableStateOf(""))
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    Box(Modifier.size(700.dp, 420.dp)) {
                        if (tab.value == HtpcTab.Search) {
                            TvSearchWorkspace("", rememberLazyListState(),
                                SearchUiState(), DiscoverUiState(items = listOf(MetaPreview("42", "movie", "Title"))),
                                false, false, com.nuvio.app.core.network.NetworkCondition.Unknown, emptySet(), emptySet(),
                                null, {}, {}, {}, null, topChromePadding = HtpcChromeHeight)
                        }
                        TvModernSidebar(tab.value, { tab.value = it }, dockSearch = search, collapseAfterMillis = 60_000)
                    }
                }
            }
        }
        val dock = compose.onNodeWithTag("htpc_search_surface", useUnmergedTree = true)
        val home = compose.onNodeWithTag("tv_sidebar_home", useUnmergedTree = true)
        val collapsedWidth = dock.fetchSemanticsNode().boundsInRoot.width
        compose.onNodeWithTag("tv_sidebar_search").performClick()
        val field = compose.onNodeWithTag(DockSearchInputId, useUnmergedTree = true)
        val fieldBounds = field.fetchSemanticsNode().boundsInRoot
        val homeBounds = home.fetchSemanticsNode().boundsInRoot
        assertTrue(dock.fetchSemanticsNode().boundsInRoot.width > collapsedWidth)
        assertTrue(fieldBounds.right < homeBounds.left)
        assertTrue(kotlin.math.abs(fieldBounds.center.y - homeBounds.center.y) <= 1f)
        val history = runBlocking { getString(Res.string.compose_search_recent_searches) }
        compose.onNodeWithText(history).assertDoesNotExist()

        field.performClick()
        field.performTextInput("Alien")
        compose.runOnIdle { assertEquals("Alien", search.query) }
        compose.runOnIdle {
            assertTrue(ControllerFocusEngine.requestFocus(DockSearchInputId))
            ControllerFocusEngine.handleEvent(ControllerEvent.Navigate(ControllerDirection.Down))
            assertEquals("search_card_movie:42", ControllerFocusEngine.focusedNodeId.value)
            ControllerFocusEngine.handleEvent(ControllerEvent.Navigate(ControllerDirection.Up))
            assertEquals("discover_expand", ControllerFocusEngine.focusedNodeId.value)
        }
    }

    @Test
    fun returningFromPlaybackImmediatelyHandsConfirmBackToTheSourcePicker() {
        var playerOnScreen = true
        var playbackPresses = 0
        var sourceSelections = 0
        val unregisterPlayer = ControllerFocusEngine.registerPlayerEventHandler({ playerOnScreen }) {
            playbackPresses++
            true
        }
        val sourceKey = "test_source_picker"
        ControllerFocusEngine.registerGlobalHandlers(sourceKey, ControllerGlobalHandlers(onSelect = {
            sourceSelections++
            true
        }))
        ControllerFocusEngine.deferNavigationToCompose = true
        try {
            val confirm = ControllerEvent.ButtonPressed(XboxButton.A)
            assertTrue(ControllerFocusEngine.handleEvent(confirm))
            playerOnScreen = false
            // Navigation already changed, while Compose still retains the old player.
            assertTrue(ControllerFocusEngine.handleEvent(confirm))
            assertEquals(1, playbackPresses)
            assertEquals(1, sourceSelections)

            var nextPlayerPresses = 0
            val unregisterNext = ControllerFocusEngine.registerPlayerEventHandler({ true }) {
                nextPlayerPresses++
                true
            }
            try {
                unregisterPlayer()
                assertTrue(ControllerFocusEngine.handleEvent(confirm))
                assertEquals(1, nextPlayerPresses)
            } finally {
                unregisterNext()
            }
        } finally {
            unregisterPlayer()
            ControllerFocusEngine.unregisterGlobalHandlers(sourceKey)
        }
    }

    @Test
    fun persistentNavigationSelectsLibrary() {
        var selected = HtpcTab.Home
        val home = runBlocking { getString(Res.string.compose_nav_home) }
        val library = if (androidx.compose.ui.text.intl.Locale.current.language == "pt") "Biblioteca" else "Library"
        compose.setContent {
            NuvioTheme {
                Box(Modifier.size(720.dp, 480.dp)) {
                    TvModernSidebar(HtpcTab.Home, { selected = it })
                }
            }
        }
        compose.onNodeWithContentDescription(home).performClick()
        compose.onNodeWithContentDescription(library).performClick()
        assertEquals(HtpcTab.Library, selected)
    }

    @Test
    fun heroOnlyRevealsEpisodeMetadataWhenReady() {
        val item = MetaPreview("1", "series", "Series title", description = "Episode synopsis")
        val frame = mutableStateOf(TvHeroInfo(item.copy(runtime = "45 min"), foregroundReady = false))
        compose.setContent {
            NuvioTheme {
                Box(Modifier.size(740.dp, 390.dp)) {
                    TvModernHomeHero(frame.value, 24.dp, 310.dp)
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("45 min").assertDoesNotExist()
        compose.onNodeWithText("Episode synopsis").assertDoesNotExist()
        compose.runOnIdle { frame.value = TvHeroInfo(item.copy(runtime = "42 min"), episodeLabel = "Episode title") }
        compose.onNodeWithText("Episode title").assertIsDisplayed()
        compose.onNodeWithText("Episode synopsis").assertIsDisplayed()
        compose.onNodeWithText("42 min").assertIsDisplayed()
        compose.onNodeWithText("45 min").assertDoesNotExist()
        compose.runOnIdle {
            frame.value = frame.value.copy(
                preview = frame.value.preview.copy(description = "Sinopse traduzida"),
                episodeLabel = "Título do episódio",
            )
        }
        compose.onNodeWithText("Título do episódio").assertIsDisplayed()
        compose.onNodeWithText("Sinopse traduzida").assertIsDisplayed()
        compose.onNodeWithText("Episode synopsis").assertDoesNotExist()
    }

    @Test
    fun homeFocusReturnsOnLayoutEvenWithRecreatedPosterNodes() {
        ControllerManager.notifyControllerInput()
        ControllerFocusEngine.isHomeTabActive = true
        var active by mutableStateOf(true)
        lateinit var scope: CoroutineScope
        compose.setContent {
            scope = rememberCoroutineScope()
            NuvioTheme {
                if (active) {
                    com.nuvio.app.core.ui.NuvioShelfSection(
                        title = "Favorites", entries = listOf("one","two","three"),
                        key = { it }, focusGroup = "home_favorites"
                    ) { title -> NuvioPosterCard(title = title, imageUrl = null, onClick = {}) }
                }
            }
        }
        val second = "poster_two@home_favorites"
        compose.runOnIdle {
            ControllerFocusEngine.onRouteOrTabChanged("return-test-home", scope)
            assertTrue(ControllerFocusEngine.requestFocus(second))
            active = false
        }
        compose.runOnIdle {
            ControllerFocusEngine.onRouteOrTabChanged("return-test-details", scope)
            ControllerFocusEngine.clearFocus()
        }
        compose.mainClock.autoAdvance = false
        try {
            compose.runOnIdle {
                ControllerFocusEngine.onRouteOrTabChanged("return-test-home", scope)
                active = true
            }
            compose.mainClock.advanceTimeBy(48)
            compose.runOnIdle { assertEquals(second, ControllerFocusEngine.focusedNodeId.value) }
        } finally { compose.mainClock.autoAdvance = true }
    }

    @Test
    fun heroKeepsTheSynopsisAndOmitsCreditsFromTheHomeScreen() {
        val hero = mutableStateOf(TvHeroInfo(MetaPreview("first", "movie", "Film", description = "Synopsis"), "Ana, Ben", "2 wins"))
        compose.setContent {
            NuvioTheme {
                Box(Modifier.size(740.dp, 390.dp)) {
                    TvModernHomeHero(hero.value, horizontalInset = 24.dp, contentHeight = 310.dp)
                }
            }
        }
        compose.onNodeWithText("Synopsis").assertIsDisplayed()
        compose.onNodeWithText("Continue watching").assertDoesNotExist()
        compose.onNodeWithText("View details").assertDoesNotExist()
        compose.onNodeWithText("Ana, Ben", substring = true).assertDoesNotExist()
        compose.onNodeWithText("2 wins", substring = true).assertDoesNotExist()
        compose.mainClock.autoAdvance = false
        try {
            compose.runOnIdle { hero.value = TvHeroInfo(MetaPreview("folder", "collection", "Studio")) }
            compose.mainClock.advanceTimeBy(240)
            compose.onNodeWithText("Studio").assertIsDisplayed()
            compose.onNodeWithText("Film").assertDoesNotExist()
        } finally { compose.mainClock.autoAdvance = true }
        compose.onNodeWithText("Ana, Ben", substring = true).assertDoesNotExist()
        compose.onNodeWithText("2 wins", substring = true).assertDoesNotExist()
    }

    @Test
    fun htpcShouldersVisitEveryMainSectionInBothDirections() {
        val sections = HtpcTab.entries
        assertEquals(listOf(HtpcTab.Home, HtpcTab.Library, HtpcTab.Achievements, HtpcTab.Social, HtpcTab.Profile, HtpcTab.Search), sections.map { it.move(1) })
        assertEquals(listOf(HtpcTab.Profile, HtpcTab.Search, HtpcTab.Home, HtpcTab.Library, HtpcTab.Achievements, HtpcTab.Social), sections.map { it.move(-1) })
    }

    @Test
    fun aFocusedPosterUpdatesTheModernHero() {
        val first = MetaPreview("first", "movie", "Initial artwork")
        val next = MetaPreview("next", "movie", "Focused artwork")
        compose.setContent {
            NuvioTheme {
                var hero by remember { mutableStateOf(first) }
                Column {
                    Box(Modifier.size(740.dp, 390.dp)) {
                        TvModernHomeHero(TvHeroInfo(hero), horizontalInset = 24.dp, contentHeight = 180.dp)
                    }
                    NuvioPosterCard(
                        title = "Target card",
                        imageUrl = null,
                        onClick = {},
                        onFocused = { hero = next },
                    )
                }
            }
        }
        compose.onNodeWithText(first.name).assertExists()
        compose.runOnIdle {
            assertTrue(ControllerFocusEngine.ensureValidFocus())
            val focused = requireNotNull(ControllerFocusEngine.focusedNodeId.value)
            assertTrue(ControllerFocusEngine.requestFocus(focused, triggerScroll = true))
        }
        // The hero waits 85 ms for D-pad repeats to settle, then crossfades for 155 ms.
        compose.mainClock.advanceTimeBy(300L)
        compose.onNodeWithText(next.name).assertExists()
        compose.onNodeWithText(first.name).assertDoesNotExist()
    }

    @Test
    fun nextUpCarriesTheChosenEpisodeButOrdinaryResumeDoesNot() {
        val card = com.nuvio.app.features.watchprogress.ContinueWatchingItem(
            parentMetaId = "show", parentMetaType = "series", videoId = "show:2:3",
            seasonNumber = 2, episodeNumber = 3, title = "Show", subtitle = "Chapter",
            imageUrl = null, resumePositionMs = 0L, durationMs = 0L, progressFraction = 0f,
        )
        assertEquals(null, card.toContinueWatchingDetailRoute().episodeFocus)
        assertEquals(
            com.nuvio.app.navigation.DetailEpisodeFocus("show:2:3", 2, 3),
            card.copy(isNextUp = true).toContinueWatchingDetailRoute().episodeFocus,
        )
    }

    @Test
    fun posterStrokeIsContinuousWhileSiblingDimmingFades() {
        ControllerManager.notifyControllerInput()
        compose.setContent {
            NuvioTheme {
                Row(Modifier.background(Color.Black).padding(16.dp)) {
                    listOf("before", "after").forEach { id ->
                        Box(
                            Modifier.padding(8.dp).size(112.dp, 160.dp).testTag(id)
                                .controllerFocusable(id = id, groupKey = "movies", posterFocus = true,
                                    focusScale = 1.022f, onSelect = {})
                                .background(Color.Black),
                        )
                    }
                }
            }
        }
        compose.runOnIdle { assertTrue(ControllerFocusEngine.requestFocus("before")) }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        try {
            compose.runOnIdle { assertTrue(ControllerFocusEngine.requestFocus("after")) }
            repeat(4) {
                compose.mainClock.advanceTimeByFrame()
                val pixels = compose.onNodeWithTag("after").captureToImage().toPixelMap()
                val x = pixels.width / 2
                val y = pixels.height / 2
                fun bright(x: Int, y: Int) = pixels[x, y].red > 0.22f
                assertTrue((0..5).any { bright(x, it) }, "Top edge frame $it")
                assertTrue((0..5).any { bright(x, pixels.height - 1 - it) }, "Bottom edge frame $it")
                assertTrue((0..5).any { bright(it, y) }, "Left edge frame $it")
                assertTrue((0..5).any { bright(pixels.width - 1 - it, y) }, "Right edge frame $it")
            }
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test
    fun collectionHeroUsesItsOwnArtworkAndSources() {
        val folder = CollectionFolder(
            id = "test", title = "Studio", coverImageUrl = "cover",
            heroBackdropUrl = "art", titleLogoUrl = "logo",
            sources = listOf(CollectionSource(title = "Action"), CollectionSource(title = "Drama")),
        )
        val row = com.nuvio.app.features.collection.Collection("studios", "Studios")
        val hero = folder.tvCollectionHero(row)
        assertEquals("art", hero.banner)
        assertEquals("logo", hero.logo)
        assertEquals("Studio", hero.name)
        assertEquals("Action  •  Drama", hero.description)
        assertEquals("cover", folder.copy(heroBackdropUrl = null).tvCollectionHero(row).banner)
    }

    @Test
    fun controllerReturnsToTheSameStudioAfterExploringACollection() {
        val row = com.nuvio.app.features.collection.Collection("studios", "Studios",
            folders = List(9) { CollectionFolder("$it", "Studio $it", coverEmoji = "S", tileShape = "landscape") })
        ControllerManager.notifyControllerInput()
        ControllerFocusEngine.isHomeTabActive = true
        var selected by mutableStateOf("Previous movie")
        var open by mutableStateOf(false)
        var origin: String? = null
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    val holder = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
                    if (open) com.nuvio.app.controller.RegisterControllerHandler(onBack = {
                        open = false
                        true
                    })
                    androidx.compose.runtime.LaunchedEffect(open) {
                        restoreCollectionFocus(if (open) null else origin)
                    }
                    holder.SaveableStateProvider(if (open) "inside" else "home") {
                        Box(Modifier.size(760.dp, 400.dp)) {
                            if (open) {
                                Box(Modifier.size(180.dp, 100.dp).controllerFocusable(
                                    id = "movie", posterFocus = true, onFocused = { selected = "Movie" }, onSelect = {},
                                ))
                            } else {
                                HomeCollectionRowSection(row, sectionPadding = 16.dp,
                                    onFolderFocused = { selected = it.tvCollectionHero(row).name },
                                    onFolderClick = { _, _ ->
                                        origin = ControllerFocusEngine.focusedNodeId.value
                                        open = true
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
        compose.runOnIdle { assertEquals("Studio 0", selected) }
        repeat(4) { index ->
            compose.runOnIdle { ControllerFocusEngine.handleEvent(ControllerEvent.Navigate(ControllerDirection.Right)) }
            compose.waitUntil(2500) { selected == "Studio ${index + 1}" }
        }
        compose.runOnIdle {
            assertEquals("Studio 4", selected)
            ControllerFocusEngine.handleEvent(ControllerEvent.ButtonPressed(XboxButton.A))
        }
        compose.runOnIdle {
            assertEquals("Movie", selected)
            ControllerFocusEngine.handleEvent(ControllerEvent.ButtonPressed(XboxButton.B))
        }
        compose.runOnIdle {
            assertEquals("Studio 4", selected)
            assertEquals(origin, ControllerFocusEngine.focusedNodeId.value)
        }
    }

    @Test
    fun posterFocusChangesHeroEvenWhenTheRowIsAlreadyPositioned() {
        ControllerManager.notifyControllerInput()
        var selected by mutableStateOf("Continue watching")
        compose.setContent {
            NuvioTheme {
                Column {
                    Text(selected)
                    listOf("resume", "first", "second").forEach { id ->
                        Box(Modifier.size(100.dp, 60.dp).controllerFocusable(
                            id = id, posterFocus = true, onFocused = { selected = id }, onSelect = {},
                        ))
                    }
                }
            }
        }
        compose.runOnIdle { assertTrue(ControllerFocusEngine.requestFocus("resume")) }
        compose.onNodeWithText("resume").assertExists()
        compose.runOnIdle {
            assertTrue(ControllerFocusEngine.handleEvent(ControllerEvent.Navigate(ControllerDirection.Down)))
        }
        compose.onNodeWithText("first").assertExists()
        compose.runOnIdle { assertTrue(ControllerFocusEngine.requestFocus("resume", triggerScroll = false)) }
        compose.onNodeWithText("resume").assertExists()
        compose.runOnIdle { assertTrue(ControllerFocusEngine.requestFocus("first", triggerScroll = false)) }
        compose.onNodeWithText("first").assertExists()
    }

    @Test
    fun castCanBeBrowsedAcrossTheViewportEvenWithoutPersonLinks() {
        lateinit var manager: FocusManager
        ControllerManager.notifyControllerInput()
        val people = List(12) { index ->
            com.nuvio.app.features.details.MetaPerson("Actor $index", tmdbId = if (index == 1) 42 else null)
        }
        var opened = ""
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    manager = LocalFocusManager.current
                    Column(Modifier.size(520.dp, 420.dp)) {
                        Text("Play", Modifier.size(240.dp, 52.dp).clickable {})
                        com.nuvio.app.features.details.components.DetailCastSection(
                            cast = people, onCastClick = { actor, _ -> opened = actor.name },
                        )
                        Text("Next", Modifier.clickable {})
                    }
                }
            }
        }
        fun move(direction: FocusDirection) {
            compose.runOnIdle { assertTrue(manager.moveFocus(direction)) }
            compose.waitForIdle()
        }
        compose.onNodeWithText("Play").performSemanticsAction(SemanticsActions.RequestFocus)
        move(FocusDirection.Down)
        compose.onNodeWithText("Actor 0").assertIsFocused()
        for (index in 1..9) {
            move(FocusDirection.Right)
            compose.onNodeWithText("Actor $index").assertIsFocused().assertIsDisplayed()
            if (index == 1) compose.onNodeWithText("Actor 1").performClick()
        }
        assertEquals("Actor 1", opened)
        move(FocusDirection.Left)
        compose.onNodeWithText("Actor 8").assertIsFocused()
        move(FocusDirection.Down)
        compose.onNodeWithText("Next").assertIsFocused()
    }

    @Test
    fun changingShelvesKeepsTheHeadingAndPosterTogether() {
        lateinit var state: LazyListState
        lateinit var routeScope: CoroutineScope
        val shelfVisits = mutableStateListOf<Int>()
        compose.setContent {
            NuvioTheme {
                state = rememberLazyListState()
                routeScope = rememberCoroutineScope()
                NuvioScreen(
                    modifier = Modifier.size(700.dp, 280.dp).clipToBounds(),
                    horizontalPadding = 0.dp,
                    topPadding = 0.dp,
                    bottomPadding = 280.dp,
                    listState = state,
                    showDesktopScrollbar = false,
                    alignFocusedItemToStart = true,
                ) {
                    items(3) { shelf ->
                        Column(Modifier.fillMaxWidth()) {
                            Text("Shelf $shelf", Modifier.height(48.dp))
                            Text(
                                "Poster $shelf",
                                Modifier
                                    .height(if (shelf == 0) 140.dp else 220.dp)
                                    .controllerFocusable(
                                        id = "shelf_poster_$shelf",
                                        onSelect = {},
                                        onFocused = { shelfVisits.add(shelf) },
                                    ),
                            )
                        }
                    }
                }
            }
        }

        fun move(direction: ControllerDirection, target: Int) {
            compose.runOnIdle {
                assertTrue(ControllerFocusEngine.handleEvent(ControllerEvent.Navigate(direction)))
            }
            compose.waitUntil(conditionDescription = "move $direction to shelf $target", timeoutMillis = 5_000) {
                ControllerFocusEngine.focusedNodeId.value == "shelf_poster_$target"
            }
            compose.runOnIdle {
                assertEquals(target, state.firstVisibleItemIndex)
                assertEquals(0, state.firstVisibleItemScrollOffset)
            }
            compose.onNodeWithText("Shelf $target").assertIsDisplayed()
            val poster = compose.onNodeWithText("Poster $target").fetchSemanticsNode().boundsInRoot
            val heading = compose.onNodeWithText("Shelf $target").fetchSemanticsNode().boundsInRoot
            assertEquals(heading.bottom, poster.top, 1f)
            assertEquals(heading.height * (if (target == 0) 140f else 220f) / 48f, poster.height, 3f)
        }

        compose.runOnIdle { assertTrue(ControllerFocusEngine.requestFocus("shelf_poster_0")) }
        move(ControllerDirection.Down, 1)
        move(ControllerDirection.Down, 2)
        move(ControllerDirection.Down, 2)
        move(ControllerDirection.Up, 1)

        compose.runOnIdle {
            shelfVisits.clear()
            repeat(2) { assertTrue(ControllerFocusEngine.handleEvent(ControllerEvent.Navigate(ControllerDirection.Down))) }
            assertTrue(ControllerFocusEngine.handleEvent(ControllerEvent.Navigate(ControllerDirection.Up)))
        }
        compose.waitUntil(conditionDescription = "rapid Down then Up returns to shelf 1", timeoutMillis = 5_000) {
            2 in shelfVisits && ControllerFocusEngine.focusedNodeId.value == "shelf_poster_1" &&
                state.firstVisibleItemIndex == 1 && state.firstVisibleItemScrollOffset == 0
        }
        compose.runOnIdle {
            assertEquals("shelf_poster_1", ControllerFocusEngine.focusedNodeId.value)
            assertEquals(1, state.firstVisibleItemIndex)
        }

        move(ControllerDirection.Up, 0)
        compose.runOnIdle {
            repeat(2) { assertTrue(ControllerFocusEngine.handleEvent(ControllerEvent.Navigate(ControllerDirection.Down))) }
        }
        compose.waitUntil(5_000) { ControllerFocusEngine.focusedNodeId.value == "shelf_poster_2" }
        compose.runOnIdle { assertEquals(2, state.firstVisibleItemIndex) }

        compose.runOnIdle {
            ControllerFocusEngine.isHomeTabActive = true
            ControllerFocusEngine.onRouteOrTabChanged("tv-focus-test-home", routeScope)
            assertTrue(ControllerFocusEngine.requestFocus("shelf_poster_2"))
            ControllerFocusEngine.deferNavigationToCompose = true
            ControllerFocusEngine.isHomeTabActive = false
            ControllerFocusEngine.onRouteOrTabChanged("tv-focus-test-player", routeScope)
            ControllerFocusEngine.clearFocus()
            state.requestScrollToItem(0, 80)
        }
        compose.waitUntil(5_000) { state.firstVisibleItemIndex == 0 }
        compose.runOnIdle {
            ControllerFocusEngine.deferNavigationToCompose = false
            ControllerFocusEngine.isHomeTabActive = true
            ControllerFocusEngine.onRouteOrTabChanged("tv-focus-test-home", routeScope)
        }
        compose.waitUntil(conditionDescription = "return to the original shelf", timeoutMillis = 5_000) {
            ControllerFocusEngine.focusedNodeId.value == "shelf_poster_2" &&
                state.firstVisibleItemIndex == 2 && state.firstVisibleItemScrollOffset == 0
        }
        compose.onNodeWithText("Shelf 2").assertIsDisplayed()
    }

    private fun pad(direction: ControllerDirection) = compose.runOnIdle {
        ControllerManager.dispatchEvent(ControllerEvent.Navigate(direction))
    }

    private fun press(button: XboxButton) = compose.runOnIdle {
        ControllerManager.dispatchEvent(ControllerEvent.ButtonPressed(button))
        ControllerManager.dispatchEvent(ControllerEvent.ButtonReleased(button))
    }

    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    @Test
    fun settingsSheetUsesItsOwnFocusAndBack() {
        ControllerManager.notifyControllerInput()
        var open by mutableStateOf(false)
        ControllerFocusEngine.tvSettingsActive = true
        try {
            compose.setContent {
                NuvioTheme {
                    CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                        if (open) com.nuvio.app.core.ui.NuvioModalBottomSheet(
                            onDismissRequest = { open = false },
                            sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
                        ) {
                            androidx.compose.material3.Button(onClick = {}) { androidx.compose.material3.Text("One") }
                            androidx.compose.material3.Button(onClick = {}) { androidx.compose.material3.Text("Two") }
                        }
                    }
                }
            }
            compose.runOnIdle { open = true }
            compose.onNodeWithText("One").assertIsFocused()
            pad(ControllerDirection.Down)
            compose.onNodeWithText("Two").assertIsFocused()
            compose.runOnIdle { ControllerManager.dispatchEvent(ControllerEvent.ButtonPressed(XboxButton.B)) }
            compose.runOnIdle { assertTrue(!open && ComposePopupFocus.active == null) }
        } finally {
            ControllerFocusEngine.tvSettingsActive = false
        }
    }

    @Test
    fun iconPickerMovesConfirmsAndClosesOneDialogAtATime() {
        ControllerManager.notifyControllerInput()
        var visible by mutableStateOf(false)
        var selected = false
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    if (visible) AppIconPicker(true, AppIconSettingsState(), { selected = true }, { visible = false })
                }
            }
        }
        compose.runOnIdle { visible = true }
        val picker = compose.runOnIdle { checkNotNull(ComposePopupFocus.active) }
        fun focused() = compose.onNode(androidx.compose.ui.test.isFocused())
        fun back() = compose.runOnIdle {
            ControllerManager.dispatchEvent(ControllerEvent.ButtonPressed(XboxButton.B))
        }
        compose.runOnIdle { assertTrue(ControllerManager.isNavigationActive.value) }
        val first = focused().fetchSemanticsNode().id
        val visited = mutableSetOf(first)
        for (direction in listOf(ControllerDirection.Right, ControllerDirection.Right,
            ControllerDirection.Down, ControllerDirection.Left, ControllerDirection.Left)) {
            pad(direction)
            visited.add(focused().fetchSemanticsNode().id)
        }
        assertEquals(6, visited.size)
        pad(ControllerDirection.Right)
        press(XboxButton.A)
        compose.runOnIdle { assertTrue(ComposePopupFocus.active != null && ComposePopupFocus.active !== picker) }
        back()
        compose.runOnIdle { assertTrue(ComposePopupFocus.active === picker && !selected) }
        press(XboxButton.A)
        pad(ControllerDirection.Right)
        compose.onNodeWithText(runBlocking { getString(Res.string.action_ok) }).assertIsFocused()
        press(XboxButton.A)
        compose.runOnIdle { assertTrue(selected) }
        back()
        compose.runOnIdle { assertTrue(!visible && ComposePopupFocus.active == null) }
    }

    @Test
    fun padTogglesAndAdjustsInsideSettingsDialog() {
        ControllerManager.notifyControllerInput()
        var open by mutableStateOf(false)
        var value by mutableStateOf(0.5f)
        var checked by mutableStateOf(false)
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    if (open) com.nuvio.app.core.ui.DialogSurface(onDismissRequest = { open = false }) {
                        com.nuvio.app.features.settings.SettingsSwitchRow(
                            title = "Toggle", checked = checked, isTablet = true, onCheckedChange = { checked = it },
                        )
                        com.nuvio.app.core.ui.Slider(value, { value = it }, steps = 3)
                    }
                }
            }
        }
        compose.runOnIdle { open = true }
        press(XboxButton.A)
        compose.runOnIdle { assertTrue(checked) }
        pad(ControllerDirection.Down)
        pad(ControllerDirection.Right)
        compose.runOnIdle { assertEquals(.75f, value) }
        pad(ControllerDirection.Left)
        compose.runOnIdle { assertEquals(.5f, value) }
        pad(ControllerDirection.Up)
        press(XboxButton.A)
        compose.runOnIdle { assertTrue(!checked) }
        press(XboxButton.B)
        compose.runOnIdle { assertTrue(!open) }
    }

    @Test
    fun padSelectsMultipleProvidersAcrossScrollableDialog() {
        ControllerManager.notifyControllerInput()
        var open by mutableStateOf(false)
        var saved = emptySet<String>()
        val sources = List(24) { "Source $it" }
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    if (open) com.nuvio.app.features.settings.StreamAutoPlayProviderSelectionDialog(
                        "Sources", "All", sources, emptySet(), { saved = it }, { open = false },
                    )
                }
            }
        }
        compose.runOnIdle { open = true }
        compose.onNodeWithText("All").assertIsFocused()
        sources.forEachIndexed { index, label ->
            pad(ControllerDirection.Down)
            compose.onNodeWithText(label).assertIsFocused().assertIsDisplayed()
            if (index == 0 || index == sources.lastIndex) press(XboxButton.A)
        }
        press(XboxButton.B)
        compose.runOnIdle { assertEquals(setOf(sources.first(), sources.last()), saved) }
    }

    @Test
    fun settingsAttributionSeparatesApexFromNuvio() {
        val original = runBlocking { getString(Res.string.compose_about_made_with) }
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalApexBrand provides true) {
                    com.nuvio.app.features.settings.SettingsAttribution(isTablet = true)
                }
            }
        }
        val creator = compose.onNodeWithText("TheusReis", substring = true).assertIsDisplayed()
        val base = compose.onNodeWithText("Nuvio", substring = true).assertIsDisplayed()
        val contributors = compose.onNodeWithText(original).assertIsDisplayed()
        assertTrue(creator.fetchSemanticsNode().boundsInRoot.bottom <= base.fetchSemanticsNode().boundsInRoot.top)
        assertTrue(base.fetchSemanticsNode().boundsInRoot.bottom <= contributors.fetchSemanticsNode().boundsInRoot.top)
    }

    @Test
    fun settingsCategoryShowsRingOnlyForDirectionalNavigation() {
        val navigating = mutableStateOf(false)
        lateinit var manager: FocusManager
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {},
                    com.nuvio.app.controller.LocalIsControllerNavigationActive provides navigating.value) {
                    manager = LocalFocusManager.current
                    Box(Modifier.size(850.dp, 480.dp)) {
                        SettingsScreen(topChromePadding = 0.dp)
                    }
                }
            }
        }
        val category = compose.onNode(hasText("Interface") and hasClickAction())
        category.performMouseInput { click() }
        // Keep the category focused, just as it can be during a desktop mouse press.
        compose.runOnIdle {
            manager.clearFocus(force = true)
            manager.moveFocus(FocusDirection.Next)
        }
        category.assertIsFocused()
        fun brightEdge(): Boolean {
            val pixels = category.captureToImage().toPixelMap()
            return (0..3).any { x -> pixels[x, pixels.height / 2].red > .7f }
        }
        assertFalse(brightEdge())
        compose.runOnIdle { navigating.value = true }
        assertTrue(brightEdge())
    }

    @Test
    fun settingsCompactInterfaceShowsBothRowsAndKeepsBackPosition() {
        ControllerManager.forceDeactivateController()
        val back = runBlocking { getString(Res.string.action_back) }
        val language = runBlocking { getString(Res.string.settings_appearance_app_language) }
        val audio = runBlocking { getString(SettingsPage.PlaybackAudio.titleRes) }
        val playback = if (androidx.compose.ui.text.intl.Locale.current.language == "pt") "Reprodução" else "Playback"
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {},
                    LocalTvInterfaceScale provides TvInterfaceScale(92)) {
                    Box(Modifier.size(850.dp, 480.dp).testTag("settings-layout")) {
                        SettingsScreen(topChromePadding = 0.dp, onBackFromRoot = {})
                    }
                }
            }
        }
        compose.onNodeWithText(language).assertIsDisplayed()
        compose.onNodeWithText("92%").assertIsDisplayed()
        val position = compose.onNodeWithContentDescription(back).fetchSemanticsNode().boundsInRoot
        compose.onNodeWithText(playback).performClick()
        compose.onNodeWithText(audio).performClick()
        assertEquals(position, compose.onNodeWithContentDescription(back).fetchSemanticsNode().boundsInRoot)
    }

    @Test
    fun settingsPadOpensLanguagePickerAndBack() {
        ControllerManager.notifyControllerInput()
        val appearance = runBlocking { getString(Res.string.settings_appearance_app_language) }
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    SettingsScreen(Modifier.size(1200.dp, 576.dp), topChromePadding = 72.dp)
                }
            }
        }
        pad(ControllerDirection.Right)
        compose.onNodeWithText(appearance).assertIsFocused()
        press(XboxButton.A)
        compose.runOnIdle { assertTrue(ComposePopupFocus.active != null) }
        press(XboxButton.B)
        compose.runOnIdle { assertTrue(ComposePopupFocus.active == null) }
        compose.onNodeWithText(appearance).assertIsFocused().assertIsDisplayed()
    }

    @Test
    fun settingsPagePadAudit() {
        ControllerManager.notifyControllerInput()
        var active by mutableStateOf<SettingsPage?>(null)
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    active?.let { page ->
                        androidx.compose.runtime.key(page) {
                            Box(Modifier.size(1200.dp, 576.dp).nuvioTrackFocusPresence()) {
                                SettingsScreen(topChromePadding = 72.dp, initialPageName = page.name)
                            }
                        }
                    }
                }
            }
        }
        fun selected() = compose.onAllNodes(androidx.compose.ui.test.isFocused()).fetchSemanticsNodes().lastOrNull()
        for (page in SettingsPage.entries) {
            if (page.isFixedApexLayout()) continue
            if (!page.isEnabledByPolicy()) {
                println("PAD $page disabled")
                continue
            }
            compose.runOnIdle { active = page }
            compose.waitForIdle()
            if (page == SettingsPage.Root) pad(ControllerDirection.Up)
            compose.waitForIdle()
            val ids = mutableSetOf<Int>()
            fun record(): Int? {
                val node = selected() ?: return null
                ids.add(node.id)
                return node.id
            }
            var last = record()
            assertTrue(last != null, "No initial focus on $page")
            for (i in 0..64) {
                val label = selected()?.config?.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.firstOrNull()?.text
                if (System.getProperty("user.home").endsWith("pad-profile") &&
                    (label != "Player" || page == SettingsPage.PlaybackPlayer) &&
                    label in setOf("Custom", "App Icon", "App Language", "Player", "Desktop Navigation", "Sidebar Style",
                        "Auto-play Source Scope", "Allowed Addons", "Allowed Plugins", "Next Episode Threshold Mode",
                        "Hold Speed", "Preferred Audio Language", "Secondary Audio Language", "Preferred Language",
                        "Secondary Preferred Language", "Auto Sync Search: Thorough", "Auto Sync Tolerance: 300 ms",
                        "Font", "Text Color", "Background Color", "Outline Color", "Decoder Priority", "Torrent profile",
                        "Torrent cache size", "Badge position", "Fusion badge URLs", "Library Source", "Watch Progress")) {
                    press(XboxButton.A)
                    compose.waitForIdle()
                    val popup = ComposePopupFocus.active
                    if (popup != null) {
                        val start = selected()?.id
                        pad(ControllerDirection.Down)
                        val moved = selected()?.id != start
                        press(XboxButton.B)
                        compose.waitForIdle()
                        assertTrue(moved || label == "Allowed Addons" || label == "Allowed Plugins", "No movement: $label")
                        assertTrue(ComposePopupFocus.active == null, "Open after back: $label")
                        assertEquals(last, selected()?.id, "Focus lost: $label")
                        println("PAD modal $label move=$moved closed=${ComposePopupFocus.active == null} restored=${selected()?.id == last}")
                    } else assertTrue(label?.startsWith("Auto Sync") == true, "No modal for $label")
                }
                if (page != SettingsPage.Root && com.nuvio.app.core.ui.TvPad.sliderOwner == null &&
                    selected()?.config?.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.EditableText) == null) {
                    var cursor = last
                    var steps = 0
                    while (steps < 16) {
                        pad(ControllerDirection.Right)
                        val right = record()
                        if (right == cursor) break
                        steps++
                        cursor = right
                        if (com.nuvio.app.core.ui.TvPad.sliderOwner != null) break
                    }
                    repeat(steps) { pad(ControllerDirection.Left) }
                    assertEquals(last, selected()?.id, "Horizontal return on $page")
                }
                pad(ControllerDirection.Down)
                val next = record()
                if (next == last) break
                last = next
            }
            pad(ControllerDirection.Up)
            val returned = record()
            assertTrue(returned != null, "Lost focus on $page")
            println("PAD $page ${ids.size} up=${last != returned}")
            compose.runOnIdle { active = null }
            compose.waitForIdle()
        }
    }

    @Test
    fun leftEdgeStaysInContentAndUpReachesTheTopNavigation() {
        ControllerManager.notifyControllerInput()
        compose.setContent {
            NuvioTheme {
                Box(Modifier.size(720.dp, 480.dp)) {
                    Box(Modifier.padding(90.dp).size(120.dp).controllerFocusable(
                        id = "first", groupKey = "movies", posterFocus = true, onSelect = {},
                    ))
                    TvModernSidebar(HtpcTab.Home, {})
                }
            }
        }
        compose.runOnIdle { assertTrue(ControllerFocusEngine.requestFocus("first")) }
        compose.runOnIdle { ControllerFocusEngine.handleEvent(ControllerEvent.Navigate(ControllerDirection.Left)) }
        compose.runOnIdle { assertEquals("first", ControllerFocusEngine.focusedNodeId.value) }
        compose.runOnIdle { ControllerFocusEngine.handleEvent(ControllerEvent.Navigate(ControllerDirection.Up)) }
        compose.runOnIdle { assertEquals("tv_sidebar_home", ControllerFocusEngine.focusedNodeId.value) }
    }

    @Test
    fun settingsRetainVisibleFocusAfterRepeatedDown() {
        val appearance = runBlocking { getString(Res.string.settings_appearance_app_language) }
        lateinit var focus: FocusManager
        ControllerManager.notifyControllerInput()
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    focus = LocalFocusManager.current
                    Box(Modifier.size(850.dp, 520.dp).testTag("tv-settings")) {
                        SettingsScreen(topChromePadding = 0.dp)
                    }
                }
            }
        }
        fun ringTop(): Int {
            val pixels = compose.onNodeWithTag("tv-settings").captureToImage().toPixelMap()
            return (0 until pixels.height).first { y ->
                (pixels.width * 4 / 10 until pixels.width * 9 / 10).all { x -> pixels[x, y].red > 0.7f }
            }
        }
        compose.runOnIdle { focus.moveFocus(FocusDirection.Right) }
        compose.onNodeWithText(appearance).assertIsFocused()
        ringTop()
        compose.runOnIdle { focus.moveFocus(FocusDirection.Down) }
        val decrease = if (androidx.compose.ui.text.intl.Locale.current.language == "pt") "Diminuir escala" else "Decrease scale"
        compose.onNodeWithContentDescription(decrease).assertIsFocused().assertIsDisplayed()
        repeat(30) { compose.runOnIdle { focus.moveFocus(FocusDirection.Down) } }
        val selected = compose.onNode(androidx.compose.ui.test.isFocused())
        selected.assertIsDisplayed()
        val last = selected.fetchSemanticsNode().id
        compose.runOnIdle { assertTrue(focus.moveFocus(FocusDirection.Up)) }
        selected.assertIsDisplayed()
        assertTrue(last != selected.fetchSemanticsNode().id)
    }

    @Test
    fun settingsDirectionsSwitchCategoriesAndReturnFromOptions() {
        val portuguese = androidx.compose.ui.text.intl.Locale.current.language == "pt"
        val appearance = "Interface"
        val theme = runBlocking { getString(Res.string.settings_appearance_app_language) }
        val decrease = if (portuguese) "Diminuir escala" else "Decrease scale"
        val playback = runBlocking { getString(SettingsPage.PlaybackStreamSelection.titleRes) }
        val skip = runBlocking { getString(SettingsPage.PlaybackSkipSegments.titleRes) }
        lateinit var focus: FocusManager
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    focus = LocalFocusManager.current
                    SettingsScreen(modifier = Modifier.size(850.dp, 550.dp), topChromePadding = 0.dp)
                }
            }
        }
        fun move(direction: FocusDirection) = compose.runOnIdle {
            assertTrue(focus.moveFocus(direction), "Could not move $direction")
        }
        move(FocusDirection.Next)
        compose.onNode(hasText(appearance) and hasClickAction()).assertIsFocused()
        move(FocusDirection.Right)
        compose.onNodeWithText(theme).assertIsFocused()
        move(FocusDirection.Down)
        compose.onNodeWithContentDescription(decrease).assertIsFocused()
        move(FocusDirection.Left)
        move(FocusDirection.Down)
        move(FocusDirection.Right)
        compose.onNode(hasText(playback) and androidx.compose.ui.test.isFocused()).assertIsDisplayed()
        move(FocusDirection.Down)
        compose.onNode(hasText(skip) and androidx.compose.ui.test.isFocused()).assertIsDisplayed()
    }

    @Test
    fun settingsBackReturnsToTheRootBeforeLeavingTheTab() {
        var backs = 0
        val portuguese = androidx.compose.ui.text.intl.Locale.current.language == "pt"
        val category = if (portuguese) "Reprodução" else "Playback"
        val theme = runBlocking { getString(SettingsPage.PlaybackAudio.titleRes) }
        val label = runBlocking { getString(Res.string.action_back) }
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    SettingsScreen(Modifier.size(850.dp, 550.dp), topChromePadding = 0.dp, onBackFromRoot = { backs++ })
                }
            }
        }
        val back = compose.onNodeWithContentDescription(label)
        back.assertIsDisplayed()
        compose.onNodeWithText(category).performClick()
        compose.onNodeWithText(theme).performClick()
        back.performClick()
        compose.onNodeWithText(theme).assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, backs) }
        back.performClick()
        compose.runOnIdle { assertEquals(1, backs) }
    }

    @Test
    fun controllerBindingsKeepFocusAndSelectionInSyncAfterClick() {
        val portuguese = androidx.compose.ui.text.intl.Locale.current.language == "pt"
        val title = if (portuguese) "Personalizar controle" else "Controller bindings"
        val browsing = if (portuguese) "Navegação" else "Browsing"
        val confirm = if (portuguese) "Confirmar" else "Select"
        val close = if (portuguese) "Fechar" else "Close"
        val bindings = com.nuvio.app.controller.PadBindings
        val wasAvailable = bindings.available
        try {
            bindings.available = true
            ControllerManager.forceDeactivateController()
            compose.setContent {
                NuvioTheme {
                    CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                        com.nuvio.app.features.settings.PadSettingsRow(isTablet = false)
                    }
                }
            }
            compose.onNodeWithText(title).performClick()
            compose.onNodeWithText(confirm).assertDoesNotExist()
            compose.onNodeWithText("Player").performClick().assertIsSelected().assertIsFocused()
            pad(ControllerDirection.Left)
            compose.onNodeWithText(browsing).assertIsFocused()
            compose.onNodeWithText("Player").assertIsSelected()
            press(XboxButton.A)
            compose.onNodeWithText(browsing).assertIsSelected()
            compose.onNodeWithText(confirm).assertIsDisplayed()
            press(XboxButton.B)
            compose.onNodeWithText(close).assertDoesNotExist()
        } finally {
            compose.runOnIdle { bindings.available = wasAvailable }
        }
    }

    @Test
    fun settingsControllerAdjustsInterfaceScaleInSinglePercentageSteps() {
        var scale by mutableStateOf(100)
        ControllerManager.notifyControllerInput()
        compose.setContent {
            CompositionLocalProvider(
                LocalDesktopTvMode provides DesktopTvMode(true) {},
                LocalTvInterfaceScale provides TvInterfaceScale(scale) { scale = it },
            ) {
                NuvioTheme { SettingsScreen(Modifier.size(850.dp, 550.dp), topChromePadding = 0.dp) }
            }
        }
        pad(ControllerDirection.Right)
        pad(ControllerDirection.Down)
        press(XboxButton.A)
        compose.onNodeWithText("99%").assertIsDisplayed()
        pad(ControllerDirection.Right)
        press(XboxButton.A)
        compose.onNodeWithText("100%").assertIsDisplayed()
    }

    @Test
    fun ultrawideLayoutHasRoomForItsShelfAndHero() {
        val height = 576.dp
        val shelf = tvModernRowsHeight(height, posterWidthDp = 104, showLabels = false)
        val cardHeight = com.nuvio.app.features.home.components.continueWatchingLandscapeCardHeight(146)
        assertTrue(shelf >= cardHeight + 68.dp)
        assertTrue(height - shelf >= 224.dp)
    }

    @Test
    fun tvDetailsShowsTheTitleAndSeedsPlayWithoutAVisibleBackControl() {
        val moreActions = runBlocking { getString(Res.string.details_actions_menu_label) }
        val addToLibrary = runBlocking { getString(Res.string.hero_add_to_library) }
        val markWatched = runBlocking { getString(Res.string.hero_mark_watched) }
        val showDetails = runBlocking { getString(Res.string.details_show_details) }
        var width by mutableStateOf(760.dp)
        lateinit var detailScroll: LazyListState
        lateinit var focusManager: FocusManager
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    detailScroll = rememberLazyListState()
                    focusManager = LocalFocusManager.current
                    LazyColumn(
                        state = detailScroll,
                        modifier = Modifier.size(width, 460.dp).testTag("details-viewport"),
                    ) {
                        item {
                            NuvioBackButton(onClick = {}, contentDescription = "Navigation back")
                            DesktopDetailHero(
                                meta = MetaDetails(
                                    id = "test-series",
                                    type = "series",
                                    name = "A series with a long title and no artwork",
                                    description = "A long overview should leave the next row visible. ".repeat(10),
                                ),
                                viewportHeight = 460.dp,
                                focusPrimaryOnEntry = true,
                                onActionFocused = {},
                                showOverallRatings = false,
                                isMdbListActive = false,
                                playButtonLabel = "Watch T1 E1",
                                isPrimaryPlayEnabled = true,
                                isSaved = false,
                                isWatched = false,
                                onHeightChanged = {},
                                heroTrailerSourceUrl = null,
                                heroTrailerReady = false,
                                heroTrailerMuted = true,
                                onHeroTrailerMuteToggle = {},
                                onPlayClick = {},
                                onPlayLongClick = null,
                                onShuffleClick = null,
                                shuffleEnabled = false,
                                onWatchedClick = {},
                                onSaveClick = {},
                                onSaveLongClick = null,
                                tvListState = detailScroll,
                            )
                        }
                        item {
                            Text("Episodes", Modifier.fillMaxWidth().height(280.dp).clickable {})
                        }
                        item {
                            DetailTrailersSection(
                                trailers = listOf(
                                    MetaTrailer("fixture", "", "Sample trailer", "YouTube", publishedAt = "2012"),
                                    MetaTrailer("fixture-2", "", "Second trailer", "YouTube"),
                                ),
                                onTrailerClick = {},
                                showHeader = false,
                            )
                        }
                        item {
                            DetailAdditionalInfoSection(
                                meta = MetaDetails("test-series", "series", "Fixtures", ageRating = "PG-13"),
                                modifier = Modifier.padding(horizontal = 24.dp),
                            )
                        }
                        item { Spacer(Modifier.height(60.dp)) }
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("Navigation back").assertDoesNotExist()
        compose.onNodeWithText("Watch T1 E1").assertIsFocused()
        compose.onNodeWithText("Episodes").assertIsDisplayed()
        compose.runOnIdle { width = 940.dp }
        compose.onNodeWithText("A series with a long title and no artwork").assertIsDisplayed()
        compose.onNodeWithText("Episodes").assertIsDisplayed()
        val moreButton = compose.onNodeWithContentDescription(moreActions)
        val playButton = compose.onNodeWithText("Watch T1 E1")
        assertTrue(moreButton.fetchSemanticsNode().boundsInRoot.left - playButton.fetchSemanticsNode().boundsInRoot.right >= 12f)
        val saveButton = compose.onNodeWithContentDescription(addToLibrary)
        saveButton.assertIsDisplayed()
        moreButton.performClick()
        compose.onNodeWithText(markWatched).assertIsDisplayed()
        compose.onNodeWithText(addToLibrary).assertDoesNotExist()
        compose.runOnIdle { ControllerManager.dispatchEvent(ControllerEvent.ButtonPressed(XboxButton.B)) }
        compose.onNodeWithText(markWatched).assertDoesNotExist()
        moreButton.assertIsFocused()

        fun move(direction: FocusDirection) = compose.runOnIdle {
            assertTrue(focusManager.moveFocus(direction))
        }

        move(FocusDirection.Left)
        saveButton.assertIsFocused()
        move(FocusDirection.Left)
        playButton.assertIsFocused()
        move(FocusDirection.Down)
        compose.onNodeWithText("Episodes").assertIsFocused()
        compose.runOnIdle { assertTrue(detailScroll.canScrollBackward) }
        move(FocusDirection.Up)
        compose.runOnIdle {
            assertEquals(0, detailScroll.firstVisibleItemIndex)
            assertEquals(0, detailScroll.firstVisibleItemScrollOffset)
        }
        compose.onNodeWithText("A series with a long title and no artwork").assertIsDisplayed()

        move(FocusDirection.Down)
        move(FocusDirection.Down)
        val sampleTrailer = compose.onNodeWithContentDescription("Sample trailer")
        sampleTrailer.performSemanticsAction(SemanticsActions.RequestFocus)
        sampleTrailer.assertIsFocused()
        val bottom = compose.onNodeWithTag("details-viewport").fetchSemanticsNode().boundsInRoot.bottom
        val yearBottom = compose.onNodeWithText("2012").fetchSemanticsNode().boundsInRoot.bottom
        // Keep a small focus inset without reserving a full controller toolbar.
        val yearInset = bottom - yearBottom
        assertTrue(yearInset in 10f..40f, "Unexpected trailer inset: $yearInset")

        move(FocusDirection.Right)
        compose.onNodeWithContentDescription("Second trailer").assertIsFocused()
        move(FocusDirection.Down)
        val details = compose.onNode(hasText(showDetails) and hasClickAction())
        details.assertIsFocused()
        val detailsBounds = details.fetchSemanticsNode().boundsInRoot
        assertTrue(detailsBounds.height >= 42f)
        val detailsInset = bottom - detailsBounds.bottom
        assertTrue(detailsInset >= 10f, "Clipped details action: $detailsInset")
        details.performClick()
        compose.onNodeWithText("PG-13").assertIsDisplayed()
        compose.runOnIdle { ControllerManager.dispatchEvent(ControllerEvent.ButtonPressed(XboxButton.B)) }
        compose.onNodeWithText("PG-13").assertDoesNotExist()
        details.assertIsFocused()
        move(FocusDirection.Up)
        compose.onNodeWithContentDescription("Second trailer").assertIsFocused()
    }

    @Test
    fun tvAdditionalInfoWithoutTrailersIsReachableOnlyWhenItHasData() {
        val title = runBlocking { getString(Res.string.details_show_details) }
        val empty = MetaDetails("test-series", "series", "Fixtures")
        var meta by mutableStateOf(empty)
        lateinit var focusManager: FocusManager
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    focusManager = LocalFocusManager.current
                    Column {
                        Text("Cast", Modifier.fillMaxWidth().clickable {})
                        DetailAdditionalInfoSection(meta)
                    }
                }
            }
        }
        compose.onNodeWithText(title).assertDoesNotExist()
        compose.runOnIdle { meta = empty.copy(language = "pt") }
        compose.runOnIdle {
            assertTrue(focusManager.moveFocus(FocusDirection.Next))
            assertTrue(focusManager.moveFocus(FocusDirection.Down))
        }
        compose.onNodeWithText(title).assertIsFocused()
    }

    @Test
    fun focusedTvStreamOpensDirectlyFromTheGamepadAndStillAcceptsMouseClicks() {
        val first = StreamItem(name = "First source", addonName = "Test addon", addonId = "test", url = "https://example.test/first")
        val second = first.copy(name = "Second source", url = "https://example.test/second")
        val selections = mutableListOf<Pair<StreamItem, Long?>>()
        var routeActive by mutableStateOf(true)
        lateinit var focusManager: FocusManager
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(
                    LocalDesktopTvMode provides DesktopTvMode(true) {},
                    LocalScreenActive provides routeActive,
                ) {
                    focusManager = LocalFocusManager.current
                    StreamList(
                        uiState = StreamsUiState(
                            groups = listOf(AddonStreamGroup("Test addon", "test", listOf(first, second))),
                            selectedFilter = "test",
                        ),
                        debridEnabled = false,
                        appendInstantServiceToDefaultName = false,
                        onStreamSelected = { stream, position, _ -> selections += stream to position },
                        onStreamLongPress = {},
                        onStreamSecondaryClick = { _, _ -> },
                        resumePositionMs = 166_000L,
                        resumeProgressFraction = null,
                        modifier = Modifier.size(600.dp, 400.dp),
                    )
                }
            }
        }

        compose.runOnIdle {
            ControllerFocusEngine.deferNavigationToCompose = true
            assertTrue(focusManager.moveFocus(FocusDirection.Next))
            assertTrue(focusManager.moveFocus(FocusDirection.Down))
        }
        compose.runOnIdle { ControllerManager.dispatchEvent(ControllerEvent.ButtonPressed(XboxButton.A)) }
        compose.runOnIdle {
            routeActive = false
            focusManager.clearFocus(force = true)
        }
        compose.runOnIdle { routeActive = true }
        compose.onNodeWithText("Second source").assertIsFocused()
        compose.onNodeWithText("First source").performMouseInput { click() }
        compose.runOnIdle {
            assertEquals(listOf(second, first), selections.map { it.first })
            assertEquals(listOf<Long?>(166_000L, 166_000L), selections.map { it.second })
        }
    }
}
