package com.nuvio.app.features.settings

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performClick
import com.nuvio.app.features.player.seekStepMs
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.nuvio.app.DesktopTvMode
import com.nuvio.app.LocalDesktopTvMode
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.features.player.PlayerSettingsUiState
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.settings_playback_auto_play_next_episode
import nuvio.composeapp.generated.resources.player_still_watching_title
import nuvio.composeapp.generated.resources.apex_smart_resume
import nuvio.composeapp.generated.resources.settings_playback_preload_next_episode
import nuvio.composeapp.generated.resources.settings_playback_reuse_last_link
import org.jetbrains.compose.resources.stringResource
import com.nuvio.app.features.player.apexPlayback
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ApexSettingsTest {
    @Test fun playerKeepsCustomSeekAndHoldChoices() {
        for (seconds in listOf(5, 10, 15, 30)) {
            val prefs = PlayerSettingsUiState(seekStepSeconds = seconds, holdToSpeedValue = 1.5f,
                holdToSpeedEnabled = false).apexPlayback()
            assertEquals(seconds * 1000L, prefs.seekStepMs)
            assertEquals(1.5f, prefs.holdToSpeedValue)
            assertFalse(prefs.holdToSpeedEnabled)
        }
        assertEquals(10_000L, PlayerSettingsUiState(seekStepSeconds = -1).apexPlayback().seekStepMs)
        assertEquals(2f, PlayerSettingsUiState(holdToSpeedValue = Float.NaN).apexPlayback().holdToSpeedValue)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test fun seekChoicesAreReachableFromVideoSettings() = runDesktopComposeUiTest(width = 1280, height = 960) {
        if (!com.nuvio.app.isWindows) return@runDesktopComposeUiTest
        setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    PlaybackVideoSettings(true, PlayerSettingsUiState().apexPlayback())
                }
            }
        }
        onNodeWithText("10 s").performClick()
        onNodeWithText("5 s").assertIsDisplayed()
        onNodeWithText("15 s").assertIsDisplayed()
        onNodeWithText("30 s").assertIsDisplayed()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test fun smartPlaybackOptionsAreVisibleOnDesktop() = runDesktopComposeUiTest(width = 1280, height = 720) {
        var resume = ""
        var preload = ""
        var autoplay = ""
        var prompt = ""
        var oldLink = ""
        setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    resume = stringResource(Res.string.apex_smart_resume)
                    prompt = stringResource(Res.string.player_still_watching_title)
                    autoplay = stringResource(Res.string.settings_playback_auto_play_next_episode)
                    preload = stringResource(Res.string.settings_playback_preload_next_episode)
                    oldLink = stringResource(Res.string.settings_playback_reuse_last_link)
                    PlaybackStreamSettings(true, PlayerSettingsUiState().apexPlayback())
                }
            }
        }
        waitForIdle()
        onNodeWithText(resume).assertIsDisplayed()
        onNodeWithText(preload).assertIsDisplayed()
        onNodeWithText(autoplay).assertIsDisplayed()
        onNodeWithText(prompt).assertIsDisplayed()
        onNodeWithText(oldLink).assertDoesNotExist()
    }

    @Test fun seriesAutoplayPreservesGlobalDefaultsAndOtherShows() {
        val profile = com.nuvio.app.features.shuffle.EpisodeShuffleProfile()
        val updated = profile.withAutoplay("first", true, false)
        assertEquals(true, updated.autoplayOverrides["first"])
        assertTrue("second" !in updated.autoplayOverrides)
        assertEquals(profile, updated.withAutoplay("first", false, false))
        assertEquals(false, profile.withAutoplay("third", false, true).autoplayOverrides["third"])
        assertTrue(PlayerSettingsUiState(stillWatchingEnabled = true).apexPlayback().stillWatchingEnabled)
    }

    @Test fun desktopNavigationOnlyOffersSupportedPlaybackPages() {
        val pages = listOf(SettingsPage.PlaybackStreamSelection, SettingsPage.PlaybackSkipSegments, SettingsPage.PlaybackAudio,
            SettingsPage.PlaybackSubtitles, SettingsPage.PlaybackVideo, SettingsPage.PlaybackP2p)
        assertEquals(pages, apexPlaybackSections.map { it.page })
        assertEquals(pages.toSet(), SettingsPage.entries.filter {
            it.parentPage == SettingsPage.Playback && !it.isFixedApexLayout()
        }.toSet())
        assertFalse(SettingsPage.Homescreen.isFixedApexLayout())
        assertTrue(SettingsPage.entries.filter { it.category == SettingsCategory.Look && it != SettingsPage.Root && it != SettingsPage.Homescreen }
            .all { it.isFixedApexLayout() })
        assertFalse(TvSettingsCategory.entries.any { it.name == "Controller" })
    }

    @Test fun desktopRespectsOptOutOfPreloadAndSmartResume() {
        val defaults = PlayerSettingsUiState().apexPlayback()
        assertTrue(defaults.preloadNextEpisodeSources)
        assertTrue(defaults.smartResume)
        assertFalse(defaults.streamAutoPlayNextEpisodeEnabled)
        val disabled = defaults.copy(preloadNextEpisodeSources = false, smartResume = false).apexPlayback()
        assertFalse(disabled.preloadNextEpisodeSources)
        assertFalse(disabled.smartResume)
    }

    @Test fun syncedPreferencesKeepAudioSubtitlesVideoAndSkipChoices() {
        val saved = PlayerSettingsUiState(externalPlayerEnabled = true, streamAutoPlayNextEpisodeEnabled = true,
            nextEpisodeThresholdPercent = 70f, skipIntroEnabled = false, preferredAudioLanguage = "pt",
            preferredSubtitleLanguage = "es", nvidiaRtxHdrEnabled = true)
        val effective = saved.apexPlayback()
        assertEquals(saved.copy(externalPlayerEnabled = false,
            nextEpisodeThresholdPercent = 99f, streamAutoPlayReuseBingeGroup = true), effective)
        assertEquals(effective, effective.apexPlayback())
    }
}
