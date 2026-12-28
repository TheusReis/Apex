package com.nuvio.app

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import kotlin.test.*

class SocialFeedUpdatesTest {
    private val people = listOf(SocialPerson("bia", "Bia", ""), SocialPerson("ana", "Ana", ""))
    private val slugs = people.map { it.slug }
    private val results = Json.parseToJsonElement("""
        {"results":{
            "bia":{"revision":"one","events":[{"name":"Saga","collection":"7","rank":1,"happened":"2026-12-28"}]},
            "ana":{"revision":"-","events":[]}
        }}
    """).jsonObject

    @Test fun pageUsesOneBatchAndKeepsUnchangedEvents() = runTest {
        val page = SocialPage(2)
        page.updatePeople(people)
        var calls = 0
        assertTrue(page.awards.refresh(slugs, 2, 1, "me", fetch = { request ->
            calls++
            assertEquals("2", request.str("page"))
            assertEquals(2, request["slugs"]!!.jsonArray.size)
            results
        }, publish = page::replace))
        assertEquals(1, calls)
        val before = page.events
        assertEquals("Saga", before.single().name)
        assertTrue(page.awards.refresh(slugs, 2, 1, "me", fetch = { request ->
            assertEquals("one", request.obj("revisions").str("bia"))
            Json.parseToJsonElement("""{"results":{"bia":{"same":true,"revision":"one"},"ana":{"revision":"-","events":[]}}}""").jsonObject
        }, publish = page::replace))
        assertSame(before, page.events)
        assertFalse(page.awards.refresh(slugs, 2, 1, "me", fetch = { error("offline") }, publish = page::replace))
        assertSame(before, page.events)
    }

    @Test fun repeatedOrStaleSignalsCannotTriggerAnotherRefresh() = runTest {
        val board = SocialBoardCache(this)
        val page = board.page(SocialPageKey("following", 1))
        board.trackFeed(page)
        assertNull(board.hints())
        page.updatePeople(people)
        page.awards.refresh(slugs, 1, 1, "me", { results }, page::replace)
        val sent = assertNotNull(board.hints())
        assertNull(board.hints())
        val changes = Json.parseToJsonElement("""{"feedChanged":["bia","bia","stranger"]}""").jsonObject
        assertEquals(listOf("bia"), page.awards.changed(sent, changes))
        page.awards.refresh(listOf("bia"), 1, 1, "me", {
            Json.parseToJsonElement("""{"results":{"bia":{"revision":"two","events":[]}}}""").jsonObject
        }, page::replace)
        assertTrue(page.awards.changed(sent, changes).isEmpty())
        assertTrue(page.events.isEmpty())
        page.updatePeople(emptyList())
        assertTrue(page.awards.hints().isEmpty())
    }
}
