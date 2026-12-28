package com.nuvio.app

import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class VerifiedPlaybackTest {
    @Test fun exitResumeAndPausePreservePlayedSeconds() = runTest {
        var position = 0L
        var playing = true
        val seconds = mutableSetOf<Int>()
        var awards = 0
        var calls = 0
        fun start() = launch {
            trackVerifiedSegments(1380, { Triple(position, 1296504L, playing) }, { true },
                { _, batch ->
                    calls++
                    delay(1400)
                    batch.forEach { seconds.addAll(it.first until it.last) }
                    if (seconds.size >= 1242) "verified" else "ok"
                }, { awards++ }, testScheduler.timeSource)
        }
        fun play(n: Int) {
            repeat(n) { position += 1000; advanceTimeBy(1000); runCurrent() }
        }
        val first = start()
        runCurrent()
        play(495)
        first.cancelAndJoin()
        assertEquals(495, seconds.size)
        val second = start()
        runCurrent()
        play(100)
        playing = false
        advanceTimeBy(90000)
        assertEquals(595, seconds.size)
        val pausedCalls = calls
        advanceTimeBy(90000)
        assertEquals(pausedCalls, calls)
        playing = true
        advanceTimeBy(1000)
        runCurrent()
        play(701)
        second.cancelAndJoin()
        assertTrue(seconds.size >= 1242)
        assertEquals(1, awards)
    }

    @Test fun skippingNeverFillsTheGapAndExitDoesNotDuplicateInFlight() = runTest {
        var position = 0L
        var playing = true
        val received = mutableListOf<IntRange>()
        val job = launch {
            trackVerifiedSegments(1380, { Triple(position, 1296504L, playing) }, { true },
                { _, batch -> delay(1800); received.addAll(batch); "ok" }, {}, testScheduler.timeSource)
        }
        runCurrent()
        position = 1000
        advanceTimeBy(1001)
        position = 495000
        advanceTimeBy(1000)
        position = 496000
        playing = false
        advanceTimeBy(1000)
        job.cancelAndJoin()
        assertEquals(listOf(0..1,495..496),received)
    }
}
