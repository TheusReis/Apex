package com.nuvio.app

import com.nuvio.app.controller.ControllerDirection
import com.nuvio.app.controller.ControllerEvent
import com.nuvio.app.controller.XboxButton
import com.nuvio.app.features.player.TvPlaybackInput
import com.nuvio.app.features.player.TvPlayerRightStickShortcut
import com.nuvio.app.features.player.toTvPlaybackInput
import com.nuvio.app.features.player.skip.PlayerNextEpisodeRules
import com.nuvio.app.features.player.skip.SkipInterval
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TvPlaybackAndCalendarTest {
    @Test
    fun creditPreviewWaitsForFinalCreditsAfterAKnownScene() {
        val earlyCredits = SkipInterval(1050.0, 1100.0, "outro", "test")
        val scene = SkipInterval(1100.0, 1140.0, "post-credits", "test")
        val finalCredits = SkipInterval(1140.0, 1200.0, "credits", "test")
        val duration = 1_200_000L
        assertNull(PlayerNextEpisodeRules.tvFinalCreditsStartMs(listOf(earlyCredits, scene), duration))
        assertEquals(1_140_000L, PlayerNextEpisodeRules.tvFinalCreditsStartMs(listOf(earlyCredits, scene, finalCredits), duration))
        assertNull(PlayerNextEpisodeRules.tvFinalCreditsStartMs(emptyList(), duration))
        assertNull(PlayerNextEpisodeRules.tvFinalCreditsStartMs(listOf(finalCredits.copy(endTime = Double.POSITIVE_INFINITY)), duration))
        assertNull(PlayerNextEpisodeRules.tvFinalCreditsStartMs(listOf(finalCredits.copy(endTime = 1400.0)), duration))
    }

    @Test
    fun controllerActionsKeepSeparateTimelineAndOverlayCommands() {
        assertEquals(TvPlaybackInput.Left, ControllerEvent.Navigate(ControllerDirection.Left).toTvPlaybackInput())
        assertEquals(TvPlaybackInput.Select, ControllerEvent.ButtonPressed(XboxButton.A).toTvPlaybackInput())
        assertEquals(TvPlaybackInput.Back, ControllerEvent.ButtonPressed(XboxButton.B).toTvPlaybackInput())
        listOf(XboxButton.X, XboxButton.Y, XboxButton.Menu, XboxButton.View).forEach {
            assertNull(ControllerEvent.ButtonPressed(it).toTvPlaybackInput())
        }
        assertEquals(TvPlaybackInput.SeekForward, ControllerEvent.ButtonPressed(XboxButton.RB).toTvPlaybackInput())
        assertNull(ControllerEvent.ButtonReleased(XboxButton.A).toTvPlaybackInput())
        assertEquals(TvPlaybackInput.HoldLeft, ControllerEvent.Navigate(ControllerDirection.Left, isRepeat = true).toTvPlaybackInput())
        assertEquals(TvPlaybackInput.HoldRight, ControllerEvent.Navigate(ControllerDirection.Right, isRepeat = true).toTvPlaybackInput())
        assertEquals(TvPlaybackInput.Right, ControllerEvent.Navigate(ControllerDirection.Right).toTvPlaybackInput())
        assertEquals(TvPlaybackInput.PreviewBack, ControllerEvent.ButtonPressed(XboxButton.LT).toTvPlaybackInput())
        assertEquals(TvPlaybackInput.PreviewForward, ControllerEvent.ButtonPressed(XboxButton.RT).toTvPlaybackInput())
        assertEquals(TvPlaybackInput.ReleasePreviewBack, ControllerEvent.ButtonReleased(XboxButton.LT).toTvPlaybackInput())
        assertEquals(TvPlaybackInput.ReleasePreviewForward, ControllerEvent.ButtonReleased(XboxButton.RT).toTvPlaybackInput())
        assertEquals(22, TvPlaybackInput.Escape.code)
        assertEquals((0..22).toList(), TvPlaybackInput.entries.map { it.code })
    }

    @Test
    fun rightStickAdjustsBrightnessHorizontallyAndVolumeVertically() {
        val stick = TvPlayerRightStickShortcut()
        val up = ControllerEvent.AnalogScroll(0f, -0.8f)
        val down = ControllerEvent.AnalogScroll(0f, 0.8f)
        val right = ControllerEvent.AnalogScroll(0.9f, -0.6f)
        assertEquals(TvPlaybackInput.BrightnessUp, stick.update(right, nowMs = 0))
        assertNull(stick.update(right, nowMs = 5))
        assertEquals(TvPlaybackInput.BrightnessDown, stick.update(ControllerEvent.AnalogScroll(-0.9f, 0f), nowMs = 8))
        assertNull(stick.update(ControllerEvent.AnalogScroll(0f, -0.35f), nowMs = 9))
        assertEquals(TvPlaybackInput.VolumeUp, stick.update(up, nowMs = 10))
        assertNull(stick.update(up, nowMs = 20))
        assertEquals(TvPlaybackInput.VolumeUp, stick.update(up, nowMs = 300))
        assertEquals(TvPlaybackInput.VolumeDown, stick.update(down, nowMs = 320))
        assertNull(stick.update(ControllerEvent.AnalogScroll(0f, 0f), nowMs = 330))
        assertEquals(TvPlaybackInput.VolumeDown, stick.update(down, nowMs = 340))
    }

    @Test
    fun calendarAlignsWeekToMondayAndPreservesLeapDay() {
        val days = tvCalendarMonthCells(LocalDate(2024, 2, 1), 29)
        assertEquals(listOf(null, null, null, 1, 2, 3, 4), days.take(7))
        assertEquals(29, days.last())
    }
}
