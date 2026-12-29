package com.nuvio.app.features.player

import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.Composition
import androidx.compose.runtime.Recomposer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DesktopPlaybackSnapshotsTest {
    @Test fun replacementReceivesProgressPastStartupDeadlineAndCancelsOldRead() = verifyReplacement("working")

    @Test fun reconnectCancelsOldReadEvenWhenUrlIsUnchanged() = verifyReplacement("broken", "retry")

    private fun verifyReplacement(nextUrl: String, key: String? = null) = runTest {
        val recomposer = Recomposer(coroutineContext)
        val composition = Composition(object : AbstractApplier<Unit>(Unit) {
            override fun insertBottomUp(index: Int, instance: Unit) {}
            override fun insertTopDown(index: Int, instance: Unit) {}
            override fun remove(index: Int, count: Int) {}
            override fun move(from: Int, to: Int, count: Int) {}
            override fun onClear() {}
        }, recomposer)
        val oldRead = CompletableDeferred<Unit>()
        var cancelled = false
        val received = mutableListOf<String>()
        fun attach(url: String, attachment: String? = null) {
            composition.setContent {
                DesktopPlaybackSnapshots(
                    url, emptyMap(), null, attachmentKey = attachment,
                    read = {
                        if (url == "broken" && attachment == null) {
                            try { oldRead.await() } finally { cancelled = true }
                        }
                        PlayerPlaybackSnapshot(isLoading = false, isPlaying = true) to false
                    },
                    onSnapshot = { received += url },
                    onPaused = {},
                )
            }
        }
        try {
            attach("broken")
            runCurrent()
            attach(nextUrl, key)
            runCurrent()
            assertTrue(cancelled)
            oldRead.complete(Unit)
            advanceTimeBy(16_000)
            assertEquals(List(64) { nextUrl }, received)
        } finally {
            composition.dispose()
            recomposer.cancel()
        }
    }
}
