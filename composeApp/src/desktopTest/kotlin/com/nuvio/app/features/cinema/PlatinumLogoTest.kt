package com.nuvio.app.features.cinema

import com.nuvio.app.features.tmdb.TmdbImage
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.*

class PlatinumLogoTest {
    private val first = CinemaFilm(11, "Nebulosa", "2001-04-01", "/poster.jpg")
    private val second = CinemaFilm(12, "Nebulosa 2", "2002-04-01")
    private val item = FranchiseProgress(999999, "Nebulosa - Coleção", listOf(second), listOf(first))

    @Test
    fun usesBrandOrEarliestFilmAndLocalizedTransparentFormat() {
        assertEquals(first, item.brandFilm())
        assertEquals(first, item.copy(name = "Nebula Collection").brandFilm())
        assertEquals(second, item.copy(name = "Nebulosa 2 Collection").brandFilm())
        val logos = listOf(TmdbImage("/english.png", "en"), TmdbImage("/opaque.jpg", "pt", "BR"),
            TmdbImage("/portugal.png", "pt", "PT"), TmdbImage("/brasil.png", "pt", "BR"))
        assertEquals("/brasil.png", logos.trophyPath("pt-BR"))
        assertEquals("/english.png", logos.trophyPath("fr-FR"))
        assertNull(listOf(TmdbImage("/opaque.jpg")).trophyPath("pt-BR"))
    }

    @Test
    fun migratesCacheAndRetainsProgressDuringOutage() = runBlocking {
        val cache = Json.decodeFromString<CinemaCache>("""{"movies":{},"franchises":{}}""")
        cache.movies["12"] = Membership(12, item.id, 1)
        cache.franchises[item.id] = Franchise(item.name, listOf(second, first), "pt-BR", 1)
        val items = listOf(item, item.copy(id = 1241))
        var requests = 0
        var saves = 0
        cache.refreshLogos(items, "pt-BR", 10, { id, _ ->
            requests++
            assertEquals(11, id)
            "/logo.png"
        }) { saves++ }
        assertEquals(1, requests)
        assertEquals(1, saves)
        val restored = Json.decodeFromString<CinemaCache>(Json.encodeToString(cache))
        restored.refreshLogos(items, "pt-BR", 11, { _, _ -> fail("cache miss") }) { fail() }
        restored.refreshLogos(items, "en", 12, { _, _ -> error("offline") }) { fail() }
        val result = restored.progress(setOf("12"), "2025-01-01").single()
        assertEquals(item.copy(logoPath = "/logo.png", artworkPath = "/poster.jpg"), result)
        restored.franchises[item.id] = cache.franchises.getValue(item.id).copy(artworkPath = "/collection.jpg")
        restored.refreshLogos(items, "en", 13, { _, _ -> null }) {}
        restored.refreshLogos(items, "en", 14, { _, _ -> fail("negative cache miss") }) { fail() }
        assertEquals(item.copy(artworkPath = "/collection.jpg"), restored.progress(setOf("12"), "2025-01-01").single())
    }
}
