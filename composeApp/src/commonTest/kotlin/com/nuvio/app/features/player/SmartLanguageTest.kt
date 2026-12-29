package com.nuvio.app.features.player

import kotlin.test.*

class SmartLanguageTest {
    private val br = AudioTrack(19, "7", "Português Brasil 5.1", "por")
    private val pt = AudioTrack(5, "8", "Português Portugal", "por")
    private val generic = AudioTrack(6, "9", "Português", "por")
    private val english = AudioTrack(12, "2", "English", "eng")
    private val description = AudioTrack(13, "4", "Português (Audiodescrição)", "pt-BR")
    private val commentary = AudioTrack(17, "5", "Comentários do diretor", "pt-BR")
    private val tracks = listOf(description, commentary, generic, pt, br, english)
    private val targets = listOf("pt-BR", "en")

    @Test fun ranksVariantsAndUsesActualTrackIndex() {
        for (order in listOf(tracks, tracks.reversed())) {
            assertEquals(19, findPreferredAudioTrackIndex(order, targets))
            assertEquals(5, findPreferredAudioTrackIndex(order, listOf("pt-PT")))
            assertEquals(19, preferredServerAudioIndex(order, null, targets))
        }
        assertEquals(6, findPreferredAudioTrackIndex(tracks - br, targets))
    }

    @Test fun untaggedTracksCanDescribeTheirOwnRegion() {
        for (label in listOf("PT-BR", "Português (Brasil)", "Dublado PT_BR 5.1", "POB", "PTBR")) {
            assertEquals(19, findPreferredAudioTrackIndex(listOf(pt, br.copy(label = label, language = "und")), targets))
        }
        assertEquals(-1, findPreferredAudioTrackIndex(listOf(br.copy(language = "eng")), listOf("pt-br")))
    }

    @Test fun mainTrackWinsOverSpecialRoles() {
        assertEquals(12, findPreferredAudioTrackIndex(listOf(description, commentary, english), targets))
        assertEquals(12, findPreferredAudioTrackIndex(listOf(description.copy(isSelected = true), english), listOf("pt")))
        assertEquals(-1, findPreferredAudioTrackIndex(tracks, emptyList()))
        assertEquals(AudioRole.DESCRIPTION, audioRole("English [AD]"))
        assertEquals(AudioRole.DESCRIPTION, audioRole("English Audio Description"))
        assertEquals(AudioRole.MAIN, audioRole("Dolby Atmos"))
        assertEquals(AudioRole.COMMENTARY, audioRole("Director's Commentary"))
    }

    @Test fun savedAccessibilityChoiceSurvivesReordering() {
        val saved = PersistedPlayerTrackPreference(audioLanguage = "pt-BR", audioName = "Audio Description", audioTrackId = "7")
        assertEquals(13, findPersistedAudioTrackIndex(tracks, saved))
        assertEquals(13, preferredServerAudioIndex(tracks, saved, targets))
        assertEquals(-1, findPersistedAudioTrackIndex(tracks - description, saved))
        assertEquals(19, findPersistedAudioTrackIndex(tracks, saved.copy(audioName = "Dublagem")))
    }

    @Test fun explicitRegionControlsFullVersusForcedSubtitles() {
        fun plan(audio: AudioTrack) = resolveSubtitleAutoSelectionPlan(audio, targets, listOf("pt-BR"), true)?.mode
        assertEquals(SubtitleAutoSelectionMode.NORMAL_ONLY, plan(pt))
        assertEquals(SubtitleAutoSelectionMode.NORMAL_ONLY, plan(english))
        assertEquals(SubtitleAutoSelectionMode.FORCED_ONLY, plan(br))
        assertEquals(SubtitleAutoSelectionMode.FORCED_ONLY, plan(generic))
    }

    @Test fun forcedMarkersAreLocalized() {
        for (label in listOf("PT_BR_FORCED", "Português (Forçada)", "Legendas forcadas", "Placas", "Letreiros", "Signs & Songs")) {
            assertTrue(inferForcedSubtitleTrack(label, "por", null), label)
        }
        for (label in listOf("Não forçada", "Unforced", "Non-Forced", "Português completo")) {
            assertFalse(inferForcedSubtitleTrack(label, "por", null), label)
        }
        assertTrue(inferForcedSubtitleTrack(null, null, null, hasForcedSelectionFlag = true))
    }

    @Test fun genericAndExplicitTracksRespectLanguageAndRole() {
        val subs = listOf(
            SubtitleTrack(6, "1", "Portugal", "por"),
            SubtitleTrack(9, "2", "Português", "por"),
            SubtitleTrack(10, "3", "Brasil", "por", isForced = true),
            SubtitleTrack(11, "4", "Brasil", "por"),
        )
        assertEquals(3, findPreferredSubtitleTrackIndex(subs, targets, SubtitleAutoSelectionMode.NORMAL_ONLY))
        assertEquals(2, findPreferredSubtitleTrackIndex(subs, targets, SubtitleAutoSelectionMode.FORCED_ONLY, br))
        val saved = PersistedPlayerTrackPreference(subtitleLanguage = "por", subtitleName = "Português Brasil",
            subtitleTrackId = "1", subtitleIsForced = false)
        assertEquals(11, findPersistedSubtitleTrackIndex(subs, saved))
        assertEquals(-1, findPersistedSubtitleTrackIndex(subs.take(1), saved))
        assertEquals(9, findPersistedSubtitleTrackIndex(subs.take(2), saved))
    }

    @Test fun fallbackLanguageOnlyWhenPrimaryMissing() {
        val subs = listOf(SubtitleTrack(0, "1", "Portugal", "pt-PT"), SubtitleTrack(1, "2", "English", "en"))
        assertEquals(1, findPreferredSubtitleTrackIndex(subs, targets, SubtitleAutoSelectionMode.NORMAL_ONLY))
        assertEquals(-1, findPreferredSubtitleTrackIndex(subs, listOf("pt-br"), SubtitleAutoSelectionMode.NORMAL_ONLY))
    }

    @Test fun addonFullAndForcedDoNotGetMixed() {
        val base = AddonSubtitle("1", "https://example.invalid/a.srt?forced=false", "por", "Português")
        val full = base.copy(id = "2", title = "Brasil")
        val forced = full.copy(id = "3", label = "Forçadas")
        val choices = listOf(base, forced, full)
        assertEquals(full, preferredAddonSubtitle(choices, "pt-br", false))
        assertEquals(forced, preferredAddonSubtitle(choices, "pt-br", true))
        assertNull(preferredAddonSubtitle(listOf(forced), "pt-br", false))
    }
}
