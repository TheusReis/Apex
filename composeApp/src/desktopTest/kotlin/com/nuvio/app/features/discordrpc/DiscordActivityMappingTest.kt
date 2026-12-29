package com.nuvio.app.features.discordrpc

import com.nuvio.app.core.ui.PresenceSnapshot
import com.nuvio.app.AppScreenTab
import com.nuvio.app.features.settings.AppLanguage
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DiscordActivityMappingTest {
    @Test fun portugueseMediaUsesTranslatedDetailsSeriesAndEpisode() = runBlocking {
        val language = kotlinx.coroutines.flow.flowOf(AppLanguage.PORTUGUESE_BRAZIL)
        val film = PresenceSnapshot.Details("The Movie", com.nuvio.app.core.ui.PresenceMedia("tt1", "movie"))
        val episode = PresenceSnapshot.Player("Family", "S1E2 - The Trip", null, false, 0L, 0L,
            com.nuvio.app.core.ui.PresenceMedia("tt2", "series", 1, 2))
        suspend fun activity(snapshot: PresenceSnapshot) =
            localizedActivities(kotlinx.coroutines.flow.flowOf(snapshot), language) {
                if (it.type == "movie") PresenceTranslation("O Filme") else PresenceTranslation("Família", "A viagem")
            }.toList().single()
        assertEquals("Visualizando O Filme", activity(film).details)
        assertEquals("Família", activity(episode).details)
        assertEquals("T1 • E2: A viagem • Pausado", activity(episode).state)
        val offline = localizedActivities(kotlinx.coroutines.flow.flowOf(episode), language) {
            error("offline")
        }.toList().single()
        assertEquals("Family", offline.details)
        assertEquals("T1 • E2: The Trip • Pausado", offline.state)
    }

    @Test
    fun changesLanguageWithoutNavigating() = runBlocking {
        val language = MutableStateFlow(AppLanguage.PORTUGUESE_BRAZIL)
        val screen = MutableStateFlow(PresenceSnapshot.Tab(AppScreenTab.Settings))
        val activities = withTimeout(3000) {
            localizedActivities(screen, language).onEach { language.value = AppLanguage.ENGLISH }.take(2).toList()
        }
        assertEquals(listOf("Nas configurações", "Browsing Settings"), activities.map { it.details })
    }

    @Test
    fun allLanguagesSupportMenusDetailsAndPausedEpisodes() {
        val player = PresenceSnapshot.Player("Black Mirror", "S3E1 - Queda Livre", null, false, 0, 0)
        for (language in AppLanguage.entries) {
            val strings = presenceStrings(language)
            for (tab in AppScreenTab.entries) assertTrue(strings.tab(tab).isNotBlank())
            val long = player.copy(episodeLabel = "S3E1 - " + "x".repeat(200)).toDiscordActivity(strings)
            assertTrue(long.state!!.length <= 128 && long.state!!.endsWith(strings.paused))
        }
        val br = presenceStrings(AppLanguage.PORTUGUESE_BRAZIL)
        assertEquals("T3 • E1: Queda Livre • Pausado", player.toDiscordActivity(br).state)
        assertEquals("Pausado", player.copy(episodeLabel = null).toDiscordActivity(br).state)
        assertEquals("Visualizando Black Mirror", PresenceSnapshot.Details(player.title).toDiscordActivity(br).details)
        assertEquals(br, presenceStrings(AppLanguage.DEVICE, Locale.forLanguageTag("pt-BR")))
        assertEquals("A pesquisar", presenceStrings(AppLanguage.DEVICE, Locale.forLanguageTag("pt-PT")).search)
        assertEquals("Pesquisando", br.search)
    }

    @Test
    fun apexUsesItsOwnRegisteredDiscordApplication() {
        assertEquals("1586848629610774623", discordApplicationId(true))
        assertEquals(DiscordConfig.CLIENT_ID, discordApplicationId(false))
    }

    @Test
    fun textFieldsStayWithinDiscordLimits() {
        assertEquals(128, "x".repeat(300).toDiscordActivityText()?.length)
        assertEquals(2, "x".toDiscordActivityText()?.length)
        assertNull("   ".toDiscordActivityText())
        assertEquals("Dune", " Dune ".toDiscordActivityText())
    }

    @Test
    fun truncationNeverSplitsASurrogatePair() {
        val split = ("x".repeat(126) + "\uD83D\uDE00B").toDiscordActivityText()
        assertEquals("x".repeat(126) + "…", split)
        val kept = ("x".repeat(125) + "\uD83D\uDE00" + "y".repeat(10)).toDiscordActivityText()
        assertEquals("x".repeat(125) + "\uD83D\uDE00…", kept)
        assertEquals(128, kept?.length)
    }

    @Test
    fun onlyShortHttpImagesAreSent() {
        assertEquals("https://img.example/p.jpg", "https://img.example/p.jpg".toDiscordActivityImage())
        val longestAccepted = "https://img.example/" + "a".repeat(300 - "https://img.example/".length)
        assertEquals(longestAccepted, longestAccepted.toDiscordActivityImage())
        assertNull((longestAccepted + "a").toDiscordActivityImage())
        assertNull("data:image/png;base64,AAAA".toDiscordActivityImage())
        assertNull(null.toDiscordActivityImage())
    }

    @Test
    fun playerActivityWithLongMetadataIsClamped() {
        val activity = PresenceSnapshot.Player(
            title = "T".repeat(200),
            episodeLabel = "S1E2 - " + "E".repeat(200),
            posterUrl = "https://img.example/" + "a".repeat(300),
            isPlaying = true,
            positionMs = 10_000L,
            durationMs = 60_000L,
        ).toDiscordActivity()
        assertEquals(128, activity.details?.length)
        assertTrue((activity.state?.length ?: 0) <= 128)
        assertNull(activity.assets)
        assertNotNull(activity.timestamps)
    }

    @Test
    fun pausedSuffixSurvivesALongEpisodeLabel() {
        val playing = PresenceSnapshot.Player(
            title = "Dune",
            episodeLabel = "S1E2 - " + "E".repeat(200),
            posterUrl = null,
            isPlaying = true,
            positionMs = 0L,
            durationMs = 60_000L,
        )
        val playingState = playing.toDiscordActivity().state
        val pausedState = playing.copy(isPlaying = false).toDiscordActivity().state
        assertNotNull(pausedState)
        assertTrue(pausedState.endsWith("… • Paused"))
        assertTrue(pausedState.length <= 128)
        assertFalse(playingState.orEmpty().endsWith("Paused"))
        assertEquals("S1, E2 • Paused", playing.copy(episodeLabel = "S1E2", isPlaying = false).toDiscordActivity().state)
        assertEquals("Paused", playing.copy(episodeLabel = null, isPlaying = false).toDiscordActivity().state)
    }
}
