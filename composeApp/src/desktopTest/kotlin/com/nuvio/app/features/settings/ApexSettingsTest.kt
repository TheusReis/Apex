package com.nuvio.app.features.settings

import com.nuvio.app.features.player.PlayerSettingsUiState
import com.nuvio.app.features.player.apexPlayback
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ApexSettingsTest {
    @Test fun desktopNavigationOnlyOffersSupportedPlaybackPages() {
        val pages = listOf(SettingsPage.PlaybackStreamSelection, SettingsPage.PlaybackSkipSegments, SettingsPage.PlaybackAudio,
            SettingsPage.PlaybackSubtitles, SettingsPage.PlaybackVideo, SettingsPage.PlaybackP2p)
        assertEquals(pages, apexPlaybackSections.map { it.page })
        assertEquals(pages.toSet(), SettingsPage.entries.filter {
            it.parentPage == SettingsPage.Playback && !it.isFixedApexLayout()
        }.toSet())
        assertTrue(SettingsPage.entries.filter { it.category == SettingsCategory.Look && it != SettingsPage.Root }
            .all { it.isFixedApexLayout() })
        assertFalse(TvSettingsCategory.entries.any { it.name == "Controller" })
    }

    @Test fun syncedPreferencesKeepAudioSubtitlesVideoAndSkipChoices() {
        val saved = PlayerSettingsUiState(externalPlayerEnabled = true, streamAutoPlayNextEpisodeEnabled = true,
            nextEpisodeThresholdPercent = 70f, skipIntroEnabled = false, preferredAudioLanguage = "pt",
            preferredSubtitleLanguage = "es", nvidiaRtxHdrEnabled = true)
        val effective = saved.apexPlayback()
        assertEquals(saved.copy(externalPlayerEnabled = false, streamAutoPlayNextEpisodeEnabled = false,
            nextEpisodeThresholdPercent = 99f, streamAutoPlayReuseBingeGroup = true), effective)
        assertEquals(effective, effective.apexPlayback())
    }
}
