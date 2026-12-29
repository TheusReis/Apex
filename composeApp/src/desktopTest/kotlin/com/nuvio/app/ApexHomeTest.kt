package com.nuvio.app

import com.nuvio.app.features.addons.RawHttpResponse
import com.nuvio.app.features.catalog.CatalogPage
import com.nuvio.app.features.collection.catalogRouteKey
import com.nuvio.app.features.home.*
import com.nuvio.app.features.trakt.*
import com.nuvio.app.features.watched.*
import com.nuvio.app.features.watchprogress.*
import com.nuvio.app.features.catalog.CatalogTarget
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class ApexHomeTest {
    private fun progress(id: String, done: Boolean) = WatchProgressEntry("movie", id, "movie", id,
        "Filme", lastPositionMs = 5000, durationMs = 100000, lastUpdatedEpochMs = 100, isCompleted = done)

    @Test fun historySkipsHiddenDroppedUnfinishedAndInvalidTitles() {
        val watched = WatchedUiState(items = listOf(
            WatchedItem("tt9", "series", "Abandonada", markedAtEpochMs = 120),
            WatchedItem("tt8", "movie", "Oculto", markedAtEpochMs = 130),
            WatchedItem("tt1/path", "movie", "Inválido", markedAtEpochMs = 140),
            WatchedItem("tt3", "show", "Série", markedAtEpochMs = 90),
        ))
        fun seed(done: Boolean) = recentHistory(watched, listOf(progress("tt2", done)), setOf("tt8")) { it == "tt9" }
        assertEquals("shows/tt3/related", seed(false)?.feed()?.path)
        assertEquals("movies/tt2/related", seed(true)?.feed()?.path)
        assertNull(recentHistory(WatchedUiState(), emptyList(), emptySet()) { false })
    }

    @Test fun onlyRecommendationsHideCompletedTitlesAndPrioritizeRelatedGenres() {
        fun movie(id: String, genre: String) = MetaPreview(id, "movie", id, genres = listOf(genre))
        val cards = listOf(movie("tt1", "drama"), movie("tt2", "drama"), movie("tt3", "comedy"),
            movie("tt4", "action"), movie("tt5", "action"))
        fun row(key: String) = HomeCatalogSection(key, key, "", "Trakt",
            CatalogTarget.CollectionSource(ApexHome.id, key, key, "movie"), cards)
        val original = listOf(row("apex-for-you-movies"), row("apex-movies"))
        val seed = HistoryTitle("movie", "tt1", "Origem", 100)
        val related = listOf(cards[0], cards[4], cards[4], movie("tt6", "action"))
        fun render(prefs: PersonalHome) = prefs.recommend(original, seed, related,
            setOf(watchedItemKey("film", "tt1")), emptySet(), completedMovieKeys(listOf(progress("tt2", true))))
        val rows = render(PersonalHome())
        assertEquals(listOf("tt4", "tt3"), rows.first().items.map { it.id })
        assertEquals(cards, rows.single { it.key == "apex-movies" }.items)
        assertEquals(listOf("tt5", "tt6"), rows.single { it.key == BECAUSE_ROW }.items.map { it.id })
        assertEquals(original, render(PersonalHome(useHistory = false, hideWatched = false)))
        assertTrue(render(PersonalHome(hidden = setOf(BECAUSE_ROW))).none { it.key == BECAUSE_ROW })
    }

    @Test fun partiallyWatchedShowsStayEligible() {
        val target = CatalogTarget.CollectionSource("a", "b", "c", "series")
        val row = HomeCatalogSection("apex-for-you-shows", "", "", "", target,
            listOf(MetaPreview("tt1","series","A"), MetaPreview("tt2","series","B")))
        val filtered = PersonalHome().recommend(listOf(row), null, emptyList(),
            setOf(watchedItemKey("series", "tt1", 1, 1)), setOf(watchedItemKey("show","tt2")), emptySet())
        assertEquals("tt1", filtered.single().items.single().id)
    }

    @Test fun releaseAlertsCountEachSeriesOnceAndIgnoreShuffleAndWatched() {
        val ep = ContinueWatchingItem("tt1", "series", "v", "A", "", null, isNextUp = true,
            resumePositionMs = 0, durationMs = 0, progressFraction = 0f, isReleaseAlert = true)
        assertEquals(listOf(1, 5), newEpisodeIndices(listOf(ep.copy(isReleaseAlert = false), ep, ep,
            ep.copy(parentMetaId = "tt3", isWatched = true), ep.copy(parentMetaId = "tt4", shufflePlayback = true),
            ep.copy(parentMetaId = "tt2", isNewSeasonRelease = true))))
    }

    private val movie = """{"title":"A","ids":{"imdb":"tt1234"},"images":{"poster":["media.trakt.tv/p.webp"],"logo":["media.trakt.tv/l.webp"],"fanart":["media.trakt.tv/f.webp"]}}"""
    private fun response(body: String) = RawHttpResponse(200, "OK", "", body, mapOf("X-Pagination-Page-Count" to "3"))

    @Test fun emptyProfileGetsAllShelvesInOrderEvenWhenResponsesAreReversed() = runTest {
        val calls = mutableListOf<String>()
        val client = ApexTraktClient({ path, headers ->
            assertFalse("Authorization" in headers)
            calls.add(path)
            if (path.startsWith("movies/trending")) delay(500)
            response(if ("boxoffice" in path) """[{"movie":$movie}]""" else if ("shows/" in path) """[{"show":$movie}]""" else "[$movie]")
        }, { 0 })
        var state = HomeUiState()
        repeat(2) {
            ApexHome.load({ client.page(it, 1, null, null) }) { state = it }
        }
        assertEquals(5, calls.size)
        assertTrue(calls.none { it.contains("recommendations") })
        assertEquals(listOf("Filmes recomendados","Séries recomendadas","Filmes populares","Séries populares","No cinema"), state.sections.map { it.title })
        assertEquals(listOf(false,false,true,true,false), state.sections.map { it.hasMore })
        assertEquals("https://media.trakt.tv/f.webp", state.heroItems.single().banner)
        assertEquals("https://media.trakt.tv/l.webp", state.heroItems.single().logo)
        assertEquals("A", client.details("movie","tt1234")?.name)
        val settings = ApexHome.settings(state.sections, ApexCollections.rows, emptyList())
        assertEquals(9, settings.size)
        assertEquals(listOf("Streaming","Gêneros","Estúdios","Anime"), settings.drop(5).map { it.displayTitle })
    }

    @Test fun focusedTitlePrefersBrazilianTranslationAndUsesCache() = runTest {
        val calls = mutableListOf<String>()
        val client = ApexTraktClient({ path, headers ->
            assertFalse("Authorization" in headers)
            calls.add(path)
            if ("translations" in path) {
                response("""[{"country":"pt","title":"Ecrã"},{"country":"br","title":"Tela"}]""")
            } else response("[$movie]")
        }, { 0 })
        assertNull(client.portuguese("movie", "tt1234"))
        client.page(ApexHome.feeds.values.first(), 1, null, null)
        repeat(2) { assertEquals("Tela", client.portuguese("movie", "tt1234")?.title) }
        assertEquals(2, calls.size)
        assertEquals("movies/tt1234/translations/pt", calls.last())
    }

    @Test fun personalizedResponsesAreIsolatedAndOnlyRecommendationsReceiveAuth() = runTest {
        val client = ApexTraktClient({ path, headers ->
            if (path.startsWith("recommendations/")) {
                when(headers["Authorization"]) {
                    "a" -> response("[$movie]")
                    "b" -> response("[]")
                    else -> error("offline")
                }
            } else {
                assertFalse("Authorization" in headers)
                response("""[{"movie":${movie.replace("tt1234","tt4567")}}]""")
            }
        }, { 0 })
        val feed = ApexHome.feeds.values.first()
        suspend fun rec(user: String) = client.page(feed, 1, user, mapOf("Authorization" to user)).items.single().id
        assertEquals("tt1234",rec("a"))
        assertEquals("tt4567",rec("b"))
        assertEquals("tt4567",rec("c"))
        assertEquals("tt1234",rec("a"))
    }

    @Test fun everyBuiltInFolderRoutesToARegisteredFeedWithoutAddonOrPrivateUrl() {
        val folders = ApexCollections.rows.flatMap { it.folders }
        assertEquals(56, folders.map { it.id }.distinct().size)
        for (folder in folders) {
            assertTrue(folder.coverImageUrl.orEmpty().startsWith("https://media.trakt.tv/"))
            assertTrue(folder.sources.isNotEmpty())
            for (source in folder.sources) {
                assertNull(source.addonCatalogSource())
                val feed = assertNotNull(ApexCollections.feed(source.catalogRouteKey()))
                assertFalse(feed.personal)
                assertEquals(source.type, feed.type)
            }
        }
    }

    @Test fun xperienceKeepsItsOwnCatalogsAlongsideHistory() {
        val saved = listOf("Filmes recomendados", "Séries recomendadas", "Popular - Filmes").mapIndexed { i, title ->
            HomeCatalogSettingsItem("addon-$i", title, "Xperience")
        }
        val defaults = useApexRows(saved)
        assertFalse(defaults)
        val keys = homeLayoutRows(saved, ApexCollections.rows, defaults, true).map { it.key }
        assertEquals(listOf("addon-0", "addon-1", BECAUSE_ROW, "addon-2"), keys)
        assertEquals(saved, homeLayoutRows(saved, ApexCollections.rows, defaults, false))
        val target = CatalogTarget.Addon("test", "movie", "movies", supportsPagination = true)
        val content = listOf(MetaPreview("tt3", "movie", "Concluído"), MetaPreview("tt4", "movie", "Novo"))
        val source = listOf(saved[0], saved[2]).map {
            HomeCatalogSection(it.key, it.displayTitle, "", it.addonName, target, content, hasMore = true)
        }
        val result = PersonalHome().recommend(source, HistoryTitle("movie","tt3","Concluído",10),
            listOf(MetaPreview("tt5","movie","Outro")), setOf(watchedItemKey("movie","tt3")), emptySet(), emptySet())
        assertEquals("tt4", result.first().items.single().id)
        assertTrue(result.first().hasMore)
        assertEquals(content, result.last().items)
        assertEquals(1, result.count { it.key == BECAUSE_ROW })
    }

    @Test fun hiddenFeedsAreNotRequested() = runTest {
        val called = mutableListOf<String>()
        var state = HomeUiState()
        ApexHome.load({
            called += it.path
            CatalogPage(listOf(MetaPreview("tt1","movie","A")), 1, null)
        }, setOf("apex-movies", "apex-for-you-shows")) { state = it }
        assertEquals(3, called.size)
        assertTrue("movies/popular" !in called && "recommendations/shows" !in called)
        assertEquals(listOf("apex-for-you-movies","apex-shows","apex-boxoffice"), state.sections.map { it.key })
    }

    @Test fun oneUnavailableFeedDoesNotBlockOtherRows() = runTest {
        var state = HomeUiState()
        ApexHome.load({
            if (it.series) error("offline")
            CatalogPage(listOf(MetaPreview("tt1","movie","A")),1,null)
        }) { state = it }
        assertEquals(3, state.sections.size)
    }
}
