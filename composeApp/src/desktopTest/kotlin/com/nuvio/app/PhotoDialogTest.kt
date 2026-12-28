package com.nuvio.app

import java.awt.EventQueue
import kotlinx.coroutines.*
import kotlin.test.*

class PhotoDialogTest {
    @Test
    fun dialogRunsAfterClickAndCanBeCancelled() = runBlocking {
        val result = CompletableDeferred<Boolean>()
        EventQueue.invokeLater {
            var handlingClick = true
            launch(start = CoroutineStart.UNDISPATCHED) {
                result.complete(deferredPhotoDialog { EventQueue.isDispatchThread() && !handlingClick })
            }
            launch(start = CoroutineStart.UNDISPATCHED) {
                deferredPhotoDialog { fail("Cancelled picker opened") }
            }.cancel()
            handlingClick = false
        }
        assertTrue(withTimeout(5000) { result.await() })
        assertNull(deferredPhotoDialog<String?> { null })
    }
}
