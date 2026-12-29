package com.nuvio.app.features.library

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nuvio.app.ProfileBackground
import com.nuvio.app.features.home.PersonalHome
import com.nuvio.app.features.home.eligibleRecommendation
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.graphics.toAwtImage
import com.nuvio.app.DesktopTvMode
import com.nuvio.app.LocalDesktopTvMode
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.features.watched.*
import com.nuvio.app.features.watchprogress.*
import javax.imageio.ImageIO
import java.io.File
import kotlin.test.*

@OptIn(ExperimentalTestApi::class)
class SmartLibraryTest {
    private val movie = LibraryItem("tt1", "movie", "Horizonte", releaseInfo = "2022", imdbRating = "7,6",
        genres = listOf("Drama"), savedAtEpochMs = 10)
    private val show = LibraryItem("tt1", "series", "Caminhos", releaseInfo = "2024–", imdbRating = "8.4",
        genres = listOf("Drama"), savedAtEpochMs = 5)
    private val planned = LibraryItem("tt2", "movie", "Estação Norte", savedAtEpochMs = 12)
    private val entry = WatchProgressEntry("movie", movie.id, "movie", movie.id, movie.name,
        lastPositionMs = 120000, durationMs = 360000, lastUpdatedEpochMs = 80)
    private val episode = entry.copy(parentMetaType = "show", videoId = "tt1:1:2", seasonNumber = 1, episodeNumber = 2,
        contentType = "series", isCompleted = true)
    private val next = episode.toContinueWatchingItem().copy(isNextUp = true, isReleaseAlert = true,
        episodeNumber = 3, progressFraction = 0f, resumePositionMs = 0, videoId = "tt1:1:3")
    private val sections = listOf(LibrarySection("a", "A", listOf(movie, show)), LibrarySection("b", "B", listOf(movie, planned)))
    private fun history(vararg progress: WatchProgressEntry, nextUp: List<ContinueWatchingItem> = emptyList(),
        marked: WatchedUiState = WatchedUiState(), complete: Set<String> = emptySet(), hidden: Set<String> = emptySet()) =
        LibraryHistory(WatchProgressUiState(entries = progress.toList(), hiddenContentIds = hidden), marked, complete, nextUp)

    @Test fun expensiveSortKeysPreserveTiesAndMissingValues() {
        val items = listOf(planned, movie, movie.copy(id = "copy"), show)
        val cards = items.map { SavedCard(it, SavedStatus.Planned, 0L, null, false) }
        for (order in listOf(SavedOrder.Released, SavedOrder.Rating)) {
            assertEquals(listOf(show, movie, items[2], planned), SavedFilters(order = order).apply(cards).map { it.item })
        }
        assertEquals(items.sortedBy { it.name.lowercase() }, SavedFilters(order = SavedOrder.Title).apply(cards).map { it.item })
    }

    @Test fun separatesMovieAndShowAndAggregatesLists() {
        val cards = history(entry, episode).cards(sections)
        assertEquals(3, cards.size)
        assertEquals(4L, cards.first().minutesLeft)
        assertEquals(SavedStatus.InProgress, cards[1].status)
        assertNull(cards[1].resume)
        assertEquals(SavedStatus.Planned, cards.last().status)
        assertEquals(SavedStatus.Finished, history(entry.copy(progressPercent = 90f)).card(movie).status)
    }

    @Test fun respectsEpisodeMarksFullCompletionAndReleaseAlerts() {
        val partial = WatchedUiState(items = listOf(WatchedItem("tt1", "series", "Caminhos",
            season = 1, episode = 1, markedAtEpochMs = 100)))
        assertEquals(SavedStatus.InProgress, history(marked = partial).card(show).status)
        val completed = setOf(watchedItemKey("tv", "tt1"))
        assertEquals(SavedStatus.Finished, history(episode, complete = completed).card(show).status)
        val alert = history(episode, complete = completed, nextUp = listOf(next)).card(show)
        assertTrue(alert.newEpisode)
        assertEquals(SavedStatus.InProgress, alert.status)
        assertEquals(listOf(alert), SavedFilters(status = SavedStatus.NewEpisodes).apply(listOf(alert)))
        val future = history(nextUp = listOf(next.copy(released = "2099-01-01"))).card(show)
        assertTrue(future.upcoming)
        assertFalse(future.newEpisode)
        assertNull(future.resume)
        assertNull(history(entry, hidden = setOf("tt1")).card(movie).resume)
    }

    @Test fun latestPlaybackWinsAndAliasesAreMatched() {
        val latest = entry.copy(lastUpdatedEpochMs = 300, lastPositionMs = 240001)
        val card = history(latest, entry).card(movie.copy(id = "tmdb:42", imdbId = "tt1"))
        assertEquals(2L, card.minutesLeft)
        assertEquals(latest.videoId, card.resume?.videoId)
        assertNull(history(entry.copy(lastPositionMs = 0L)).card(movie).resume)
    }

    @Test fun combinedFiltersAndMissingRatings() {
        val cards = history(entry).cards(sections)
        assertEquals(listOf(movie), SavedFilters(SavedStatus.InProgress, "movie", "drama", 2022).apply(cards).map { it.item })
        assertEquals(listOf(show, movie, planned), SavedFilters(order = SavedOrder.Rating).apply(cards).map { it.item })
        assertEquals(listOf(show, movie, planned), SavedFilters(order = SavedOrder.Released).apply(cards).map { it.item })
        assertEquals(movie, SavedFilters(order = SavedOrder.Activity).apply(cards).first().item)
    }

    @Test fun reversibleHidingIsIndependentOfWatchState() {
        val initial = PersonalHome(hideWatched = false)
        val hidden = initial.toggleTitle("movie:tt1", false).toggleTitle("series:tt1", true)
        assertFalse(hidden.eligibleRecommendation(movie.toMetaPreview(), emptySet(), emptySet(), emptySet()))
        assertTrue(hidden.eligibleRecommendation(show.toMetaPreview(), emptySet(), emptySet(), emptySet()))
        assertEquals(setOf("series:tt1"), hidden.hiddenProgress)
        assertEquals(initial, hidden.toggleTitle("movie:tt1", false).toggleTitle("series:tt1", true))
    }

    @Test fun localListsAreScopedAndKeepOrderDuringPartialSync() {
        val disk = mutableMapOf<String, String>()
        fun store() = SavedCollectionStore(disk::get) { key, value -> disk[key] = value }
        val first = SavedCollection("Casa").toggle("movie:tt1").toggle("series:tt1").move("series:tt1", -1)
        val second = SavedCollection("Viagem").toggle("movie:tt1")
        val saved = listOf(first, second)
        store().save(1, LibrarySourceMode.TRAKT, saved)
        assertTrue(store().load(2, LibrarySourceMode.TRAKT).isEmpty())
        assertTrue(store().load(1, LibrarySourceMode.LOCAL).isEmpty())
        val loaded = store().load(1, LibrarySourceMode.TRAKT)
        assertEquals(saved, loaded)
        val index = history().cards(sections).associateBy { it.key }
        assertEquals(movie, first.resolve(index - "series:tt1").single().item)
        assertEquals(show, loaded.first().resolve(index).first().item)
        assertEquals(listOf("series:tt1"), first.toggle("movie:tt1").keys)
        assertEquals(listOf("movie:tt1"), second.keys)
    }

    @Test fun opensSmartTabAndReturnsToSaved() = runDesktopComposeUiTest(width = 900, height = 550) {
        setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {},
                    com.nuvio.app.LocalApexBrand provides true) {
                    LibraryScreen(topChromePadding = 12.dp, onCinemaCollection = { _, _ -> })
                }
            }
        }
        fun button(pt: String, en: String) = onNode(hasText(pt) or hasText(en))
        button("Platinas", "Platinum progress").assertIsDisplayed()
        button("Minha lista", "My list").performClick()
        button("Nova lista local", "New local list").assertIsDisplayed()
        button("Salvos", "Saved").performClick()
        button("Nova lista local", "New local list").assertDoesNotExist()
    }

    @Test fun filterAndEditCollection() = runDesktopComposeUiTest(width = 960, height = 640) {
        val cards = history(entry, episode, nextUp = listOf(next)).cards(sections)
        var lists by mutableStateOf(listOf(SavedCollection("Família", listOf("movie:tt1"))))
        setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    LazyColumn(Modifier.fillMaxSize().background(ProfileBackground).padding(vertical = 16.dp), content = SmartLibraryRows(cards, lists, false, false, 5, "", emptySet(), emptySet(),
                        {}, {}, {}) { lists = it })
                }
            }
        }
        fun button(pt: String, en: String) = onNode(hasText(pt) or hasText(en))
        button("Faltam 4 min", "4 min left").assertIsDisplayed()
        button("Filtros", "Filters").performClick()
        waitForIdle()
        ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File("build/smart-library75.png"))
        button("Novos episódios · 1", "New episodes · 1").performClick()
        button("Faltam 4 min", "4 min left").assertDoesNotExist()
        button("Limpar", "Reset").performClick()
        button("Todos os salvos", "All saved").performClick()
        onNodeWithText("Família").performClick()
        button("Editar lista", "Edit list").performClick()
        onNodeWithText("Estação Norte").performClick()
        button("Salvar", "Save").performClick()
        waitForIdle()
        assertEquals(listOf("movie:tt1", "movie:tt2"), lists.single().keys)
    }
}
