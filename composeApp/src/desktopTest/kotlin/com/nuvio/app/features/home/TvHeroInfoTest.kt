package com.nuvio.app.features.home

import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.MetaPerson
import kotlin.test.*

class TvHeroInfoTest {
    private val item = MetaPreview("tt123", "series", "Title")
    private val details = MetaDetails("tt123", "series", "Title",
        cast = listOf(" Ana ", "ana", "N/A", "Ben", "Chris", "Dan").map { MetaPerson(it) },
        description = "Series", releaseInfo = "2024", background = "banner", logo = "logo",
        awards = " 2 wins ", ageRating = "14", runtime = "42 min", imdbRating = "8.1")

    @Test fun catalogCreditsAreAvailableBeforeDetailLookup() {
        val poster = HomeCatalogParser.parseCatalog("""{"metas":[{"id":"tt1","type":"movie","name":"Test",
            "cast":["Ana",{"name":"Ben"}],"app_extras":{"cast":[{"name":"Chris"}]},"awards":"2 wins"}]}""").single()
        assertEquals("Ana, Ben, Chris", TvHeroInfo(poster).cast)
        assertEquals("2 wins", TvHeroInfo(poster).awards)
        assertEquals("2 wins", poster.withHeroDetails(details.copy(awards = null)).awards)
    }

    @Test fun previewCacheIsBoundedAndScopedToContentType() {
        val cache = TvHeroCache()
        cache.put(item, details)
        assertEquals("2 wins", item.withHeroDetails(checkNotNull(cache[item])).awards)
        assertNull(cache[item.copy(type = "movie")])
        repeat(32) { cache.put(item.copy(id = "other-$it"), details) }
        assertNull(cache[item])
    }

    @Test fun cleansCreditsAndFillsMissingData() {
        val info = item.copy(banner = " ", logo = "N/A").withHeroDetails(details)
        assertEquals("Ana, Ben, Chris", info.cast)
        assertEquals("2 wins", info.awards)
        assertEquals("banner", info.preview.banner)
        assertEquals("logo", info.preview.logo)
        assertEquals("Series", info.preview.description)
        assertEquals("14", info.preview.ageRating)
        assertEquals("8.1", info.preview.imdbRating)
    }

    @Test fun keepsEpisodeAndExistingArt() {
        val episode = item.copy(description = "Episode", releaseInfo = "S1 E2", banner = "still")
        val hero = episode.withHeroDetails(details).preview
        assertEquals(episode.releaseInfo, hero.releaseInfo)
        assertEquals(episode.description, hero.description)
        assertEquals(episode.banner, hero.banner)
    }

    @Test fun missingCreditsAndFoldersDontShowMovieInfo() {
        val missing = item.withHeroDetails(details.copy(awards = "N/A", cast = emptyList()))
        assertNull(missing.awards)
        assertNull(missing.cast)
        val folder = item.copy(type = "collection")
        assertEquals(TvHeroInfo(folder), folder.withHeroDetails(details))
    }
}
