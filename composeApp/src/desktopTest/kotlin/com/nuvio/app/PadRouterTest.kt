package com.nuvio.app

import com.nuvio.app.controller.*
import java.awt.EventQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.*

class PadRouterTest {
    private var persisted: String? = null
    private var player = false
    private val events = mutableListOf<ControllerEvent>()
    private val held = CountDownLatch(1)
    private val router = PadRouter(
        send = {
            events += it
            if (it == ControllerEvent.ButtonPressed(XboxButton.RB)) held.countDown()
        },
        player = { player },
        foreground = { true },
    )

    @BeforeTest
    fun load() = PadBindings.install(persisted) { persisted = it }

    @AfterTest
    fun clear() {
        EventQueue.invokeAndWait { router.cancel() }
        PadBindings.install(null) {}
        PadBindings.available = false
    }

    private fun start(button: XboxButton) = router.dispatch(ControllerEvent.ButtonPressed(button))
    private fun stop(button: XboxButton) = router.dispatch(ControllerEvent.ButtonReleased(button))
    private fun pair(button: XboxButton) = listOf<ControllerEvent>(
        ControllerEvent.ButtonPressed(button), ControllerEvent.ButtonReleased(button),
    )

    @Test
    fun allPhysicalButtonsKeepTheirDefaultInBothContexts() {
        for (context in listOf(false, true)) {
            player = context
            for (button in PadBindings.buttons + listOf(XboxButton.A, XboxButton.B)) {
                events.clear()
                EventQueue.invokeAndWait { start(button); stop(button) }
                assertEquals(pair(button), events, "player=$context $button")
            }
        }
    }

    @Test
    fun bindingSurvivesReloadAndSwitchingPageWhilePressed() {
        PadBindings.bind(false, XboxButton.Y, false, XboxButton.Menu)
        PadBindings.bind(true, XboxButton.Y, false, XboxButton.RT)
        PadBindings.enableCursor(false)
        load()
        assertFalse(PadBindings.cursorEnabled)
        start(XboxButton.Y)
        player = true
        stop(XboxButton.Y)
        start(XboxButton.Y)
        player = false
        stop(XboxButton.Y)
        assertEquals(pair(XboxButton.Menu) + pair(XboxButton.RT), events)
        PadBindings.reset()
        load()
        assertTrue(PadBindings.cursorEnabled)
        assertEquals(XboxButton.Y, PadBindings.target(true, XboxButton.Y))
    }

    @Test
    fun longPressFiresOnlyOnceAndDisconnectNeverTriggersATap() {
        PadBindings.bind(false, XboxButton.X, true, XboxButton.RB)
        EventQueue.invokeAndWait {
            start(XboxButton.X)
            stop(XboxButton.X)
            start(XboxButton.X)
            router.cancel()
            start(XboxButton.X)
        }
        assertTrue(held.await(2, TimeUnit.SECONDS))
        EventQueue.invokeAndWait { stop(XboxButton.X) }
        assertEquals(pair(XboxButton.X) + pair(XboxButton.RB), events)
    }

    @Test
    fun invalidMappingsAndEditorCannotLockTheUserOut() {
        PadBindings.install("app.X.tap=bad;app.B.tap=off;player.A.tap=off") {}
        assertEquals(XboxButton.X, PadBindings.target(false, XboxButton.X))
        assertEquals(XboxButton.A, PadBindings.target(true, XboxButton.A))
        assertEquals(XboxButton.B, PadBindings.target(false, XboxButton.B))
        PadBindings.bind(false, XboxButton.X, false, null)
        start(XboxButton.X)
        stop(XboxButton.X)
        assertTrue(events.isEmpty())
        PadBindings.editing = true
        try {
            start(XboxButton.X)
            stop(XboxButton.X)
            assertEquals(pair(XboxButton.X), events)
        } finally {
            PadBindings.editing = false
        }
    }
}
