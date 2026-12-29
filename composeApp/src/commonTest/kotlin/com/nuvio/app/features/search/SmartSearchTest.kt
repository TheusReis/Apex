package com.nuvio.app.features.search

import com.nuvio.app.features.home.HomeCatalogParser
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.watched.watchedItemKey
import kotlin.test.*

class SmartSearchTest {
    private val movie = MetaPreview("1", "movie", "Coração de Fogo", originalTitle = "Fireheart",
        releaseInfo = "2022", imdbRating = "7,5", popularity = 80.0)
    private val show = MetaPreview("1", "series", "Corações", releaseInfo = "2021–2024",
        imdbRating = "8.4", popularity = 40.0)
    private val other = MetaPreview("2", "movie", "Outro")

    @Test fun searchKeepsWordBoundariesAndStableTies() {
        val middle = movie.copy(name = "Uma viagem inesquecível", originalTitle = null)
        val last = middle.copy(id = "2", name = "Outra viagem")
        val index = TitleIndex(listOf(middle, last))
        assertEquals(listOf(middle, last), index.matches("viajem").map { it.first })
        assertEquals(listOf(middle.name, last.name), index.alternatives("viag"))
        assertTrue(index.alternatives("iagem").isEmpty())
        val items = listOf(other, last, middle)
        assertEquals(listOf(last, middle, other), DiscoveryFilters(order = DiscoveryOrder.Rating).applyTo(items))
        val dated = middle.copy(rawReleaseDate = "2022-04-01")
        assertEquals(listOf(dated, last, other),
            DiscoveryFilters(order = DiscoveryOrder.Recent).applyTo(listOf(other, last, dated)))
    }

    @Test fun matchesAliasesAndCachedTranslations() {
        val index = TitleIndex(listOf(movie, show))
        for (q in listOf("coracao-de FOGO", "CORAÇÃO DE FOGO", "Fireheart")) {
            assertEquals(movie, tvResults(emptyList(), q, index).first())
        }
        val english = TitleIndex(listOf(other)) { "O último trem" }
        assertEquals("O último trem", tvResults(emptyList(), "ultimo", english).single().name)
    }

    @Test fun allowsOneTypoWithoutGuessingShortQueries() {
        val index = TitleIndex(listOf(movie))
        for (q in listOf("fireheatr", "firehart", "fireheaart", "fireheert", "coracao de fgoo")) {
            assertEquals(movie, tvResults(emptyList(), q, index).single(), q)
        }
        for (q in listOf("foo", "firXXeheert", "a", "...")) assertTrue(tvResults(emptyList(), q, index).isEmpty())
    }

    @Test fun preservesProviderAliasesAndDifferentTypes() {
        val hits = tvResults(listOf(other, movie, show, movie), "corações", TitleIndex(listOf(show)))
        assertEquals(listOf(show, other, movie), hits)
        assertEquals(listOf(movie, other), tvResults(listOf(other, movie), "Fireheart"))
    }

    @Test fun offersRelatedTermsWithoutPretendingTheyAreHits() {
        val index = TitleIndex(listOf(movie, show, movie))
        assertTrue(tvResults(emptyList(), "Coração de Fogo 2", index).isEmpty())
        assertEquals(listOf("Coração de Fogo"), index.alternatives("Coração de Fogo 2"))
        assertTrue(index.alternatives("xx").isEmpty())
    }

    @Test fun recentTermsAndHintsAreDistinct() {
        assertEquals(listOf("Duna", "Duna 2"), applySearchHistoryEntry(listOf("duna", "Duna 2"), "Duna", 10))
        assertEquals(listOf("Coração de Fogo"), suggestions("cora", listOf(movie.name), listOf(movie)))
        assertTrue(suggestions("coracao de fogo", emptyList(), listOf(movie)).isEmpty())
    }

    @Test fun combinesFiltersWithoutDroppingUnknownsByDefault() {
        val cards = listOf(other, movie, show)
        assertEquals(cards, DiscoveryFilters().applyTo(cards))
        assertEquals(listOf(show), DiscoveryFilters("2021", 8).applyTo(cards))
        assertTrue(DiscoveryFilters("2022", 8).applyTo(cards).isEmpty())
        assertEquals(listOf(movie, show, other), DiscoveryFilters(order = DiscoveryOrder.Recent).applyTo(cards))
        assertEquals(listOf(show, movie, other), DiscoveryFilters(order = DiscoveryOrder.Rating).applyTo(cards))
        assertEquals(listOf(movie, show, other), DiscoveryFilters(order = DiscoveryOrder.Popularity).applyTo(cards))
    }

    @Test fun localGenresAndCatalogScoresWorkTogether() {
        val card = other.copy(genres = listOf("Drama"), catalogRating = 8.3)
        val filters = DiscoveryFilters(genre = "drama", minimum = 8)
        assertEquals(listOf(card), filters.applyTo(listOf(show, card, movie)))
        assertTrue(filters.applyTo(listOf(card.copy(catalogRating = 99.0))).isEmpty())
        val byVotes = DiscoveryFilters(order = DiscoveryOrder.Popularity)
            .applyTo(listOf(show.copy(popularity = null, voteCount = 90), movie.copy(popularity = null, voteCount = 100)))
        assertEquals(listOf(100, 90), byVotes.map { it.voteCount })
    }

    @Test fun surprisePrefersUnseenCardsWithinSelection() {
        val watched = setOf(watchedItemKey("film", "1"))
        val complete = setOf(watchedItemKey("series", "1"))
        assertEquals(listOf(other), surprisePool(listOf(movie, show, other), watched, complete))
        assertEquals(listOf(movie), surprisePool(listOf(movie), watched, complete))
    }

    @Test fun readsAlternateProviderFields() {
        val item = HomeCatalogParser.parseCatalog("""{"metas":[{"name":"Filme","id":"a","type":"movie",
            "original_title":"Film","year":2023,"popularity":78.2,"vote_count":500}]}""").single()
        assertEquals("Film", item.originalTitle)
        assertEquals("2023", item.firstYear())
        assertEquals(78.2, item.popularity)
        assertEquals(500, item.voteCount)
    }
}
