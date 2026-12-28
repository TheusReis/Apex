package com.nuvio.app.features.cinema

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlatinumCelebrationsTest {
    private val queue = PlatinumCelebrations()
    private val history = mapOf("tt01" to 900L, "2" to 800L)
    private val cache = CinemaCache(mutableMapOf("tt01" to Membership(1, 10, 9)))
    private val award = Platinum("2026-01-01", setOf(1, 2))
    private val item = FranchiseProgress(10, "Trilogy", emptyList(), emptyList(), award)
    private val notice = PlatinumNotice(1, 10, item.name)

    @Test
    fun importsAndPreviouslySavedAwardsStaySilent() {
        queue.update(1, history, cache, listOf(item), setOf(10))
        assertTrue(queue.notices.value.isEmpty())
        queue.record(1, history)
        queue.update(1, history, cache, listOf(item), emptySet())
        assertTrue(queue.notices.value.isEmpty())
        queue.update(1, history, cache, listOf(item), setOf(10))
        assertEquals(listOf(notice), queue.notices.value)
        queue.dismiss(notice)
        queue.update(1, history, cache, listOf(item), emptySet())
        assertTrue(queue.notices.value.isEmpty())
    }

    @Test
    fun requiresMatchingLocalMovieAndTimestampAndClearsOnProfileSwitch() {
        queue.record(1, mapOf("tt01" to 500L, "3" to 400L))
        queue.update(1, history, cache, listOf(item), setOf(10))
        assertTrue(queue.notices.value.isEmpty())
        queue.record(1, mapOf("tt01" to 900L))
        queue.update(1, history, cache, listOf(item), setOf(10))
        assertEquals(listOf(notice), queue.notices.value)
        queue.update(2, history, cache, listOf(item), setOf(10))
        assertTrue(queue.notices.value.isEmpty())
    }

    @Test
    fun replayDoesNotDuplicateAnActiveNoticeAndUnmarkCancelsIt() {
        queue.replay(notice)
        queue.replay(notice)
        assertEquals(listOf(notice), queue.notices.value)
        queue.update(1, history, cache, emptyList(), emptySet())
        assertTrue(queue.notices.value.isEmpty())
    }
}
