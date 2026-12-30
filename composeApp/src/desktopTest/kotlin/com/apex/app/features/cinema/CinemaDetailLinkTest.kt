package com.apex.app.features.cinema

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
import com.apex.app.DesktopTvMode
import com.apex.app.LocalDesktopTvMode
import com.apex.app.core.ui.ApexTheme
import com.apex.app.features.details.MetaDetails
import com.apex.app.features.details.components.DesktopDetailHero
import com.apex.app.features.home.MetaPreview
import com.apex.app.features.watching.application.WatchingState
import kotlinx.coroutines.runBlocking
import apex.composeapp.generated.resources.*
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
            ApexTheme {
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
        val medal = compose.onNodeWithContentDescription("2/3", substring = true)
        medal.assertIsDisplayed().assertWidthIsEqualTo(40.dp).assertHeightIsEqualTo(40.dp)
        repeat(3) { compose.runOnIdle { assertTrue(focus.moveFocus(FocusDirection.Right)) } }
        medal.assertIsFocused().performClick()
        compose.runOnIdle { assertTrue(opened) }
        capture("hero")
    }

    @Test
    fun historicalPlatinumAndCurrentProgressAreIndependent() {
        val progress = mutableStateOf(series)
        val last = runBlocking { getString(Res.string.cinema_last) }
        val chapters = runBlocking { getString(Res.string.cinema_chapters) }
        compose.setContent {
            ApexTheme {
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

    @Test
    fun medalMatchesBeforeHistoryAndAcrossTrackers() {
        val show = MetaDetails("tmdb:tv:19885", "series", "Sherlock")
        val id = seriesId("series|tt1475582")
        val known = series.copy(id = id, series = CinemaSeries("series", "tt1475582", "Sherlock"))
        assertEquals(worldArt[id], worldArt[show.registeredMedal()])
        assertEquals(known, CinemaState(1, listOf(known)).collectionFor(show, 1))
        assertNull(CinemaState(1, listOf(known)).collectionFor(show, 2))
        assertNull(CinemaState(1, listOf(known)).collectionFor(meta.copy(id = "tmdb:1", tmdbCollectionId = null), 1))
        assertNull(show.copy(id = "unknown").registeredMedal())
        assertEquals(264, meta.copy(tmdbCollectionId = 264).registeredMedal())
    }

    @Test
    fun detailPreview() {
        val title = MetaDetails("tt0460681", "series", "Supernatural", releaseInfo = "2005–2020",
            runtime = "42 min", description = "Os irmãos Dean e Sam vasculham o país em busca de atividades paranormais, brigando com demônios, fantasmas e monstros no caminho.")
        val id = seriesId("series|tt0460681")
        val seasons = (1..15).map { CinemaFilm(it * 100000 + 1, "Episode", null) }
        val level = mutableStateOf(-1)
        val locked = runBlocking { getString(Res.string.detail_medal_locked) }
        compose.setContent {
            ApexTheme {
                val n = if (level.value > 0) 5 else 1
                val item = FranchiseProgress(id, title.name, seasons.take(n), seasons.drop(n),
                    series = CinemaSeries(title.type, title.id, title.name), verifiedLevel = level.value)
                val detail = if (level.value < 0) null else CinemaDetail(item) {}
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}, LocalCinemaDetail provides detail) {
                    androidx.compose.material3.Surface(Modifier.size(960.dp, 350.dp).testTag("preview"),
                        color = androidx.compose.ui.graphics.Color(0xff101218)) {
                        DesktopDetailHero(
                            meta = title, viewportHeight = 660.dp, focusPrimaryOnEntry = false,
                            onActionFocused = {}, showOverallRatings = false, isMdbListActive = false,
                            playButtonLabel = "A seguir · T1 E11", isPrimaryPlayEnabled = true, isSaved = false,
                            isWatched = false, onHeightChanged = {}, heroTrailerSourceUrl = null,
                            heroTrailerReady = false, heroTrailerMuted = true, onHeroTrailerMuteToggle = {},
                            onPlayClick = {}, onPlayLongClick = null, onShuffleClick = null, shuffleEnabled = false,
                            onWatchedClick = {}, onSaveClick = {}, onSaveLongClick = null,
                        )
                    }
                }
            }
        }
        compose.onNodeWithContentDescription(locked, substring = true).assertIsDisplayed().assertHasNoClickAction()
        for (rank in listOf(0, 2)) {
            compose.runOnIdle { level.value = rank }
            compose.onNodeWithContentDescription(if (rank == 0) "1/15" else "5/15", substring = true).assertIsDisplayed().assertHasClickAction()
            if (rank == 0) compose.onNodeWithContentDescription(locked, substring = true).assertIsDisplayed()
            else compose.onNodeWithContentDescription(locked, substring = true).assertDoesNotExist()
            if (System.getenv("NUVIO_CINEMA_PREVIEW") == "1") {
                val image = compose.onNodeWithTag("preview").captureToImage().toAwtImage()
                javax.imageio.ImageIO.write(image, "png", java.io.File("build/detail-circle-$rank.png"))
            }
        }
    }

    private fun capture(tag: String) {
        if (System.getenv("NUVIO_CINEMA_PREVIEW") == "1") {
            javax.imageio.ImageIO.write(compose.onNodeWithTag(tag).captureToImage().toAwtImage(),
                "png", java.io.File("build/cinema-detail-$tag.png"))
        }
    }
}
