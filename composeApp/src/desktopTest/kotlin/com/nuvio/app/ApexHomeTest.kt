package com.nuvio.app

import com.nuvio.app.features.addons.RawHttpResponse
import com.nuvio.app.features.catalog.CatalogPage
import com.nuvio.app.features.collection.catalogRouteKey
import com.nuvio.app.features.home.*
import com.nuvio.app.features.trakt.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class ApexHomeTest {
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

    @Test fun oneUnavailableFeedDoesNotBlockOtherRows() = runTest {
        var state = HomeUiState()
        ApexHome.load({
            if (it.series) error("offline")
            CatalogPage(listOf(MetaPreview("tt1","movie","A")),1,null)
        }) { state = it }
        assertEquals(3, state.sections.size)
    }
}
