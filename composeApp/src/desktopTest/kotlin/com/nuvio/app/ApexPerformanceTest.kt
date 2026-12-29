package com.nuvio.app

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.nuvio.app.features.details.RecentMetadata
import com.nuvio.app.features.home.components.rememberRequestedBackdrop
import com.nuvio.app.features.player.desktop.PlayerPreloader
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.*

@OptIn(ExperimentalTestApi::class)
class ApexPerformanceTest {
    @Test fun preloadNeverWaitsForNativeInitializationOrStartsTwice() {
        val caller = Thread.currentThread()
        val worker = AtomicReference<Thread>()
        val calls = AtomicInteger()
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val finished = CountDownLatch(1)
        val loader = PlayerPreloader {
            worker.set(Thread.currentThread())
            calls.incrementAndGet()
            started.countDown()
            release.await(5, TimeUnit.SECONDS)
            finished.countDown()
        }
        try {
            loader.start()
            assertTrue(started.await(3, TimeUnit.SECONDS))
            repeat(20) { loader.start() }
            assertNotSame(caller, worker.get())
            assertTrue(worker.get().isDaemon)
            assertEquals(1L, finished.count)
        } finally {
            release.countDown()
        }
        assertTrue(finished.await(3, TimeUnit.SECONDS))
        assertEquals(1, calls.get())
    }

    @Test fun recentTitlesStayBoundedDuringLongSessions() {
        val cache = RecentMetadata<String>(48)
        cache["favorite"] = "first"
        repeat(1000) {
            cache["movie:$it"] = it.toString()
            assertEquals("first", cache["favorite"])
        }
        assertEquals(47, (0..999).count { "movie:$it" in cache })
        assertNull(cache["movie:952"])
        assertEquals("953", cache["movie:953"])
        cache["favorite"] = "second"
        assertEquals("second", cache["favorite"])
        cache.clear()
        assertFalse("favorite" in cache)
    }

    @Test fun fastNavigationRequestsOnlyTheLastBackdrop() = runDesktopComposeUiTest(width = 300, height = 200) {
        var target by mutableStateOf<String?>("first")
        val requests = linkedSetOf<String?>()
        setContent {
            val source = rememberRequestedBackdrop(target, hasArtwork = true)
            SideEffect { requests.add(source) }
        }
        waitForIdle()
        mainClock.autoAdvance = false
        repeat(12) {
            target = "item-$it"
            mainClock.advanceTimeBy(32)
        }
        mainClock.advanceTimeBy(128)
        runOnIdle { assertEquals(listOf("first", "item-11"), requests.toList()) }
        target = null
        mainClock.advanceTimeBy(48)
        mainClock.autoAdvance = true
        runOnIdle { assertTrue(null in requests) }
    }
}
