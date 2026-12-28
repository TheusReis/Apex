package com.nuvio.app
import kotlin.test.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import com.nuvio.app.features.cinema.medalRank
import com.nuvio.app.features.cinema.MedalRank
import com.nuvio.app.features.profiles.AvatarCatalogItem

import com.nuvio.app.features.trakt.TraktAuthState
import com.nuvio.app.features.trakt.withTraktIdentity

class SocialTest {
    @Test fun usernameChangeKeepsLoginAndIgnoresStaleResponses() {
        val account = TraktAuthState(accessToken = "current", refreshToken = "refresh", username = "old")
        val updated = account.withTraktIdentity("Bearer current", "New", "new")
        assertEquals(account.copy(username = "New", userSlug = "new"), updated)
        assertNull(account.withTraktIdentity("Bearer previous", "Other", "other"))
        assertNull(account.withTraktIdentity("Bearer current", "", null))
    }

    @Test fun searchUsesApexPortraitWithoutFriendshipAndFallsBackToTrakt() {
        val user = SocialPerson("ana", "Ana", "https://trakt.tv/ana.jpg")
        val catalog = listOf(AvatarCatalogItem("custom", storagePath = "https://example.org/custom.png"))
        assertEquals("https://example.org/custom.png", user.socialPortrait(null, "ana" to "custom").photo(catalog))
        assertEquals(user.photo, user.socialPortrait(null, "bia" to "custom").photo(catalog))
        assertEquals(user.photo, user.socialPortrait(null, "ana" to "").photo(catalog))
    }

    @Test fun groupedEpisodesKeepTheirOwnRatingsAndNewestActivityFirst() {
        val a = SocialEvent("ana","2026-10-10T10:00","Assistiu","The Simpsons","tt1","series","T2 E21",episode="T2 E21")
        val b = a.copy(date="2026-10-10T11:00",note="T2 E22",episode="T2 E22")
        val rating = a.copy(date="2026-10-10T12:00",kind="Nota",note="9/10")
        val group = groupedFeed(listOf(b, rating, a)).single()
        assertEquals(rating.date, group.date)
        assertEquals(listOf("T2 E21 · 9/10", "T2 E22"), group.items.map { it.note })
    }

    @Test fun dailyBatchesKeepEveryTitleAndSeparatePeopleAndKinds() {
        val a = SocialEvent("ana","2026-10-10T10:00","Lista","A","tt1","movie")
        val b = a.copy(id="tt2",name="B",date="2026-10-10T11:00")
        val groups = groupedFeed(listOf(a,b,a.copy(person="bia"),a.copy(kind="Conquista"),b.copy(kind="Conquista")))
        assertEquals(3, groups.size)
        assertEquals(listOf("B","A"), groups.single { it.kind=="Conquista" }.items.map { it.name })
        assertEquals(2, groups.single { it.person=="ana" && it.kind=="Lista" }.items.size)
    }
    @Test fun groupedByPersonTitleAndDate(){
        val e=SocialEvent("ana","2026-10-10T10:00","Assistiu","Filme","tt1","movie")
        val r=groupedFeed(listOf(e,e.copy(person="bia"),e.copy(kind="Nota",date="2026-10-10T11:00",note="8/10"),e.copy(date="2026-10-09")))
        assertEquals(3,r.size)
        assertEquals("8/10",r.first().note)
        assertEquals("ana",r.first().person)
    }
    @Test fun onlyServerEvidenceSuppliesSealsAndMedals() {
        val server = Json.parseToJsonElement(
            """{"verified":["movie:12","movie:13","tv:14:1:1"],"aliases":{"tt77":"tv:14"},
                "collections":[{"id":"8","name":"Saga","level":1,"parts":[
                    {"key":"movie:12","id":12,"title":"Primeiro","date":"2025-01-01"},
                    {"key":"movie:13","id":13,"title":"Segundo","date":"2025-02-02"}]}],
                "medals":[{"name":"Antiga","level":1,"legacy":true},{"name":"Saga","level":1,"seal":true}]}""",
        ).jsonObject
        val snapshot = verifiedCinema(server, 1, "ana")
        assertEquals(2, snapshot.cinema.films.count)
        assertEquals(MedalRank.Silver, snapshot.cinema.collections.single().medalRank)
        assertFalse(snapshot.cinema.collections.single().hasPlatinum)
        assertTrue(snapshot.hasSeal("tt77", null, true, 1, 1))
        assertFalse(snapshot.hasSeal("tt77", null, true, 1, 2))
        assertEquals("Saga", server.socialProfileMedals().single().str("name"))
    }

    @Test fun socialAvatarUsesCatalogOverrideOrTheStoredTraktPhoto() {
        val user = Json.parseToJsonElement("""{"images":{"avatar":["//trakt.tv/a.png"]}}""").jsonObject
        val selection = SocialProfileAvatar("a", user.traktProfileAvatarUrl())
        assertEquals("https://trakt.tv/a.png", selection.photo(emptyList()))
        assertEquals("https://example.org/avatar.png",
            selection.photo(listOf(AvatarCatalogItem("a", storagePath = "https://example.org/avatar.png"))))
        assertEquals("https://trakt.tv/a.png", selection.copy(catalogId = "").photo(emptyList()))
    }
    @Test fun missingSignalsDontCountAsZero(){
        val a=SocialTaste(emptySet(),emptyMap(),setOf("Drama"),emptySet(),emptySet())
        assertEquals(100,compatibility(a,a))
        assertNull(compatibility(a,a.copy(genres=emptySet())))
        assertEquals(0,compatibility(a,a.copy(genres=setOf("Ação"))))
    }

    @Test fun largerRatingSamplesHaveMoreWeight() {
        val genres = setOf("Drama", "Comédia", "Ação", "Suspense")
        val high = (1..10).associate { "movie:$it" to 10 }
        val low = high.mapValues { 1 }
        val a = SocialTaste(emptySet(), high, genres, emptySet(), emptySet())
        assertEquals(88, compatibility(a, a.copy(ratings = low.filterKeys { it == "movie:1" })))
        assertEquals(42, compatibility(a, a.copy(ratings = low)))
    }
}
