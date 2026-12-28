package com.nuvio.app.features.cinema

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.nuvio.app.DesktopTvMode
import com.nuvio.app.LocalDesktopTvMode
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.components.DesktopDetailHero
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.watching.application.WatchingState
import kotlinx.coroutines.runBlocking
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.getString
import org.junit.Rule
import kotlin.test.*

class CinemaDetailLinkTest {
    @get:Rule val compose = createComposeRule()
    private val one = CinemaFilm(1, "First", "2010-01-01")
    private val two = CinemaFilm(2, "Second", "2011-01-01")
    private val third = CinemaFilm(3, "Third", "2026-01-01")
    private val series = FranchiseProgress(42, "De Volta para o Futuro", listOf(one, two), listOf(third))
    private val meta = MetaDetails("tt123", "movie", "De Volta para o Futuro III", tmdbCollectionId = 42)
    private val state = CinemaState(1, listOf(series))

    @Test
    fun matchesByCollectionOrMovieIdWithinActiveProfileOnly() {
        assertEquals(series, state.collectionFor(meta, 1))
        assertNull(state.collectionFor(meta, 2))
        assertNull(state.collectionFor(meta.copy(type = "series"), 1))
        assertNull(state.collectionFor(meta.copy(tmdbCollectionId = 99, collectionName = series.name), 1))
        val legacy = meta.copy(tmdbCollectionId = null)
        assertNull(state.collectionFor(legacy.copy(collectionName = series.name), 1))
        assertEquals(series, state.collectionFor(legacy.copy(id = "tmdb:3"), 1))
        assertEquals(series, state.collectionFor(legacy.copy(collectionItems = listOf(MetaPreview("tmdb:1", "movie", "First"))), 1))
    }

    @Test
    fun posterKeysCoverOnlySeenMovies() {
        val link = CinemaDetail(series) {}
        assertTrue(WatchingState.isPosterWatched(link.watchedKeys, MetaPreview("tmdb:1", "movie", "First")))
        assertFalse(WatchingState.isPosterWatched(link.watchedKeys, MetaPreview("tmdb:3", "movie", "Third")))
    }

    @Test
    fun heroSupportsDirectionalFocusAndCollectionNavigation() {
        var opened = false
        lateinit var focus: FocusManager
        val detail = CinemaDetail(series) { opened = true }
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}, LocalCinemaDetail provides detail) {
                    focus = LocalFocusManager.current
                    Box(Modifier.size(1000.dp, 500.dp).testTag("hero")) {
                        DesktopDetailHero(
                            meta = meta, viewportHeight = 500.dp, focusPrimaryOnEntry = true,
                            onActionFocused = {}, showOverallRatings = false, isMdbListActive = false,
                            playButtonLabel = "Assistir", isPrimaryPlayEnabled = true, isSaved = false,
                            isWatched = false, onHeightChanged = {}, heroTrailerSourceUrl = null,
                            heroTrailerReady = false, heroTrailerMuted = true, onHeroTrailerMuteToggle = {},
                            onPlayClick = {}, onPlayLongClick = null, onShuffleClick = null, shuffleEnabled = false,
                            onWatchedClick = {}, onSaveClick = {}, onSaveLongClick = null,
                        )
                    }
                }
            }
        }
        compose.onNodeWithText("2/3", substring = true).assertIsDisplayed()
        compose.runOnIdle { assertTrue(focus.moveFocus(FocusDirection.Down)) }
        compose.onNodeWithText(series.name).assertIsFocused().performClick()
        compose.runOnIdle { assertTrue(opened) }
        capture("hero")
    }

    @Test
    fun historicalPlatinumAndCurrentProgressAreIndependent() {
        val progress = mutableStateOf(series)
        val last = runBlocking { getString(Res.string.cinema_last) }
        val chapters = runBlocking { getString(Res.string.cinema_chapters) }
        compose.setContent {
            NuvioTheme {
                Box(Modifier.width(840.dp).testTag("rail")) {
                    CinemaDetailLink(CinemaDetail(progress.value) {}, compact = false)
                }
            }
        }
        compose.onNodeWithText(last).assertIsDisplayed()
        compose.runOnIdle { progress.value = series.copy(platinum = Platinum("2025-03-18", setOf(1, 2))) }
        compose.onNodeWithText("67%").assertIsDisplayed()
        compose.onNodeWithText("2025", substring = true).assertIsDisplayed()
        compose.onNodeWithText(chapters, substring = true).assertIsDisplayed()
        capture("rail")
        compose.runOnIdle { progress.value = progress.value.copy(watched = listOf(one, two, third), remaining = emptyList()) }
        compose.onNodeWithText("100%").assertIsDisplayed()
        compose.onNodeWithText(chapters, substring = true).assertDoesNotExist()
        compose.onNodeWithText("2025", substring = true).assertIsDisplayed()
    }

    private fun capture(tag: String) {
        if (System.getenv("NUVIO_CINEMA_PREVIEW") == "1") {
            javax.imageio.ImageIO.write(compose.onNodeWithTag(tag).captureToImage().toAwtImage(),
                "png", java.io.File("build/cinema-detail-$tag.png"))
        }
    }
}
