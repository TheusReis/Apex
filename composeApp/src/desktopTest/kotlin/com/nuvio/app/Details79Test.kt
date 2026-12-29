package com.nuvio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.features.details.*
import com.nuvio.app.features.details.components.*
import com.nuvio.app.features.tmdb.*
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.*

@OptIn(ExperimentalTestApi::class)
class Details79Test {
    private val series = MetaDetails("mock79", "series", "A Última Estação",
        releaseInfo = "2024", imdbRating = "8.3", ageRating = "12", runtime = "42 min",
        genres = listOf("Drama", "Mistério"),
        description = "Quando o trem desaparece, duas irmãs voltam à cidade onde cresceram para investigar.",
        videos = (1..4).flatMap { season ->
            (1..season).map { episode -> MetaVideo("mock79:$season:$episode", "Destino $episode",
                season = season, episode = episode, runtime = 42) }
        })

    @Test fun localizedArtworkAndPartialTranslation() {
        val title = TmdbPortugueseTitle("Estação", null, "english", " ", "14", 50, emptyList(), "pt-poster")
        val episode = TmdbEpisodeEnrichment("Partida", null, "still", "season", null, 44)
        val result = TmdbDetailText(title, mapOf((1 to 1) to episode)).applyTo(series.copy(logo = "english"))
        assertEquals("Estação", result.name)
        assertEquals("pt-poster", result.poster)
        assertNull(result.logo)
        assertEquals("14", result.ageRating)
        assertEquals(series.description, result.description)
        assertEquals("Partida", result.videos.first().title)
        assertEquals(42, result.videos.first().runtime)
        assertEquals("still", result.videos.first().thumbnail)
        assertEquals(series.videos.last(), result.videos.last())
    }

    @Test fun seasonSummaryIgnoresUnavailableFutureAndDuplicateEpisodes() {
        val now = 1_735_689_600_000L
        val pilot = series.videos.first().copy(released = "2024-12-31T00:00:00Z")
        val second = pilot.copy(id = "two", episode = 2, released = null)
        val future = pilot.copy(id = "three", episode = 3, released = "2025-01-03")
        val unavailable = pilot.copy(id = "four", episode = 4, available = false)
        val episodes = listOf(pilot, pilot.copy(id = "duplicate"), second, future, unavailable)
        assertEquals(SeasonProgress(4, 2, 1), seasonProgress(episodes, now) { it.episode == 1 })
        assertEquals(second, series.copy(videos = episodes).nextReleasedEpisodeAfter(1, 1, "2025-01-01"))
        assertTrue(pilot.isRecentRelease(now, false))
        assertFalse(pilot.isRecentRelease(now, true))
        assertFalse(pilot.isRecentRelease(now + 6 * 86_400_000L, false))
        assertFalse(future.isRecentRelease(now, false))
        assertFalse(unavailable.isRecentRelease(now, false))
        assertFalse(second.isRecentRelease(now, false))
    }

    @Test fun singleSeasonMenuAndSpoilers() = runDesktopComposeUiTest(width = 800, height = 480) {
        var hide by mutableStateOf(true)
        var season = 0
        val completed = com.nuvio.app.features.watchprogress.WatchProgressEntry(
            contentType = "series", parentMetaId = series.id, parentMetaType = series.type,
            videoId = "mock79:2:2", title = series.name, seasonNumber = 2, episodeNumber = 2,
            lastPositionMs = 1200000L, durationMs = 1200000L, lastUpdatedEpochMs = 1L, isCompleted = true,
        )
        val meta = series.copy(videos = series.videos.filter { it.season == 2 }
            .map { it.copy(overview = "Secret ${it.episode}") })
        setContent {
            NuvioTheme {
                CompositionLocalProvider(
                    LocalDesktopTvMode provides DesktopTvMode(true) {},
                    LocalApexBrand provides true,
                    LocalApexVisuals provides ApexVisuals(reduceMotion = true),
                ) {
                    DetailSeriesContent(meta, blurUnwatchedEpisodes = hide,
                        progressByVideoId = mapOf(completed.videoId to completed),
                        onEpisodeClick = {}, onSeasonLongPress = { season = it })
                }
            }
        }
        onNodeWithText("1 of 2 watched").assertIsDisplayed()
        onNodeWithText("Destino 2").assertExists()
        onNodeWithText("Episode 1").assertIsDisplayed()
        onNodeWithText("Destino 1").assertDoesNotExist()
        onNodeWithText("Secret 1").assertDoesNotExist()
        onNode(hasContentDescription("Season 2", substring = true)).performClick()
        runOnIdle {
            assertEquals(2, season)
            hide = false
        }
        onNodeWithText("Destino 1").assertIsDisplayed()
        onNodeWithText("Secret 1").assertIsDisplayed()
    }

    @Test fun compactMovie() = preview(640, 360, false)
    @Test fun episodeSelection() = preview(1200, 720, true)

    private fun preview(width: Int, height: Int, episodic: Boolean) =
        runDesktopComposeUiTest(width = width, height = height) {
            var saved by mutableStateOf(false)
            var played = 0
            val label = if (episodic) "Retomar T2 E2" else "Assistir novamente"
            setContent {
                NuvioTheme {
                    CompositionLocalProvider(
                        LocalDesktopTvMode provides DesktopTvMode(true) {},
                        LocalApexBrand provides true,
                        LocalApexVisuals provides ApexVisuals(reduceMotion = !episodic),
                    ) {
                        Column(Modifier.fillMaxSize().background(Color(0xff121419)).detailsContentReveal(false)) {
                            DesktopDetailHero(
                                meta = if (episodic) series else series.copy(type = "movie", videos = emptyList()),
                                viewportHeight = height.dp, focusPrimaryOnEntry = false, onActionFocused = {},
                                showOverallRatings = true, isMdbListActive = false, playButtonLabel = label,
                                isPrimaryPlayEnabled = true, isSaved = saved, isWatched = !episodic,
                                onHeightChanged = {}, heroTrailerSourceUrl = null, heroTrailerReady = false,
                                heroTrailerMuted = true, onHeroTrailerMuteToggle = {}, onPlayClick = { played++ },
                                onPlayLongClick = null, onShuffleClick = null, shuffleEnabled = false,
                                onWatchedClick = {}, onSaveClick = { saved = !saved }, onSaveLongClick = {},
                                playProgress = if (episodic) .4f else null,
                            )
                            if (episodic) DetailSeriesContent(series, Modifier.padding(horizontal = 40.dp),
                                preferredSeasonNumber = 2, preferredEpisodeNumber = 2, onEpisodeClick = {})
                        }
                    }
                }
            }
            waitForIdle()
            onNodeWithText(label).assertIsDisplayed().performClick()
            assertEquals(1, played)
            ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File("build/details79-$width.png"))
            onNode(hasContentDescription("library", substring = true, ignoreCase = true)).performClick()
            waitForIdle()
            assertTrue(saved)
            if (episodic) {
                onNodeWithText("2 episodes").assertIsDisplayed()
                onNodeWithText("Season 3").performClick()
                waitForIdle()
                onNodeWithText("3 episodes").assertIsDisplayed()
                onNodeWithText("Season 3").assertIsSelected()
            }
        }
}
