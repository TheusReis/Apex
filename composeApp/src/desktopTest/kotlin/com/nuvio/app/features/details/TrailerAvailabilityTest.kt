package com.nuvio.app.features.details

import kotlinx.coroutines.runBlocking
import com.nuvio.app.features.details.components.trailerCategoryLabel
import kotlin.test.Test
import kotlin.test.assertEquals

class TrailerAvailabilityTest {
    @Test fun localizesCategoryNames() {
        assertEquals("Bastidores", trailerCategoryLabel("Behind the Scenes", true))
        assertEquals("Vídeos especiais", trailerCategoryLabel("Featurette", true))
        assertEquals("Prévias", trailerCategoryLabel("Teaser", true))
        assertEquals("Teaser", trailerCategoryLabel("Teaser", false))
    }

    private fun trailer(n: Int) = MetaTrailer("$n", n.toString().padStart(11, '0'), "Trailer $n", "YouTube")

    @Test fun hidesUnavailableAndKeepsOrderOnTransientErrors() = runBlocking {
        val input = listOf(404, 200, 401, 429, 410, 503, 0).map(::trailer)
        val result = availableTrailers(input) { key ->
            if (key.toInt() == 0) error("offline")
            key.toInt()
        }
        assertEquals(listOf(200, 429, 503, 0).map(::trailer), result)
    }

    @Test fun checksEachVideoOnce() = runBlocking {
        var calls = 0
        val input = listOf(trailer(1), trailer(1), trailer(2).copy(key = ""))
        assertEquals(emptyList(), availableTrailers(input) { calls++; 404 })
        assertEquals(1, calls)
    }
}
