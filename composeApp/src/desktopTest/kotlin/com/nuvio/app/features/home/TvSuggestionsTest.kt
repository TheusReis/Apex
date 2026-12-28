package com.nuvio.app.features.home

import com.nuvio.app.features.watched.watchedItemKey
import kotlin.test.*

class TvSuggestionsTest {
    private val a = MetaPreview("1", "movie", "Alpha", genres = listOf("Drama"))
    private val b = MetaPreview("2", "movie", "Bravo", genres = listOf("drama"))
    private val c = MetaPreview("3", "series", "Charlie")
    @Test fun filtersDuplicatesGenresAndActiveTitle() {
        val suggestions = suggestionDeck(listOf(a, b, b, c, a.copy(type="collection")), a, emptySet(), emptySet())
        assertEquals(setOf(b,c), suggestions[SuggestionFilter.All]?.toSet())
        assertEquals(listOf(b), suggestions[SuggestionFilter.Similar])
        assertEquals(listOf(b), suggestions[SuggestionFilter.Movies])
        assertEquals(listOf(c), suggestions[SuggestionFilter.Series])
    }
    @Test fun putsFinishedTitlesLast() {
        val deck = suggestionDeck(listOf(a,b,c), null, setOf(watchedItemKey(a.type,a.id)), setOf(watchedItemKey(c.type,c.id)))
        assertEquals(b, deck.getValue(SuggestionFilter.All).first())
    }
    @Test fun handlesEmptyAndSingleTitle() {
        assertTrue(suggestionDeck(emptyList(), null, emptySet(), emptySet()).isEmpty())
        val deck = suggestionDeck(listOf(a), a, emptySet(), emptySet())
        assertEquals(listOf(a), deck[SuggestionFilter.All])
        assertFalse(SuggestionFilter.Similar in deck)
    }
}
