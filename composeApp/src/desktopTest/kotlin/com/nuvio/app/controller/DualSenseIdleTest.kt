package com.nuvio.app.controller

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DualSenseIdleTest {
    @Test
    fun idleRequestsOneDisconnectUntilActivityResumes() {
        val timer = DualSenseIdle()
        assertFalse(timer.update(10, foreground = true, active = false))
        assertFalse(timer.update(300_009, foreground = true, active = false))
        assertTrue(timer.update(300_010, foreground = true, active = false))
        assertFalse(timer.update(600_010, foreground = true, active = false))
        assertFalse(timer.update(600_020, foreground = true, active = true))
        assertTrue(timer.update(900_020, foreground = true, active = false))
    }

    @Test
    fun goingToTheBackgroundRestartsTheClock() {
        val timer = DualSenseIdle()
        timer.update(0, foreground = true, active = false)
        assertFalse(timer.update(299_999, foreground = false, active = false))
        assertFalse(timer.update(700_000, foreground = true, active = false))
        assertTrue(timer.update(1_000_000, foreground = true, active = false))
    }

    @Test
    fun onlyAnActualBluetoothAddressCanBeSubmitted() {
        assertEquals(0x1AB203456789L, dualSenseBluetoothAddress("1a-b2-03-45-67-89"))
        assertNull(dualSenseBluetoothAddress("virtual-1234"))
        assertNull(dualSenseBluetoothAddress("00:00:00:00:00:00"))
    }
}
