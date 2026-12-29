package com.nuvio.app.features.streams

import com.nuvio.app.features.streams.StreamAutoPlayMode.*
import kotlin.test.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.currentTime
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TestTimeSource

class SourceSelection79Test {
    private fun link(id: String, title: String, provider: String = id) = StreamItem(
        url = "https://example.test/$id", addonId = provider, addonName = provider, title = title,
    )
    private val br = link("brazil", "1080p PT-BR")
    private val pt = link("europe", "1080p PT-PT")
    private val en = link("original", "1080p English | Legendas: PT-BR")
    private fun pick(items: List<StreamItem>, prefs: StreamPreferences, mode: StreamAutoPlayMode = SMART_QUALITY) =
        StreamAutoPlaySelector.evaluateAutoPlayStream(items, mode, "", StreamAutoPlaySource.ALL_SOURCES,
            emptySet(), emptySet(), emptySet(), preferences = prefs, debridEnabled = false)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test fun languageTieHasABoundedWait() = runTest {
        val prefs = StreamPreferences(listOf("pt-br"))
        suspend fun winner(wait: Long) = raceRankedLinks(listOf(en, br), preferences = prefs) {
            if (it == br) delay(wait)
            it
        }?.first
        assertEquals(br, winner(150))
        assertEquals(150L, currentTime)
        assertEquals(en, winner(2000))
        assertEquals(500L, currentTime)
    }

    @Test fun regionalAudioAndSubtitles() {
        val items = listOf(en, pt, br)
        assertEquals(br, pick(items, StreamPreferences(listOf("pt-br"))).stream)
        assertEquals(pt, pick(items, StreamPreferences(listOf("pt"))).stream)
        assertEquals(en, pick(items.reversed(), StreamPreferences(listOf("en"))).stream)
        assertEquals(br, pick(items, StreamPreferences(listOf("en")), SMART_PT_BR).stream)
        assertEquals(en, pick(listOf(pt, en), StreamPreferences(listOf("pt-br", "en"))).stream)
        assertEquals(br, pick(listOf(en.copy(addonId = br.addonId), br), StreamPreferences(listOf("pt-br"))).stream)
    }

    @Test fun recentFailuresStayLocalAndExpire() {
        val time = TestTimeSource()
        val memory = SourceHistory(time)
        val items = listOf(br, en)
        fun prefs(profile: Int) = memory.snapshot(profile, listOf("pt-br"))
        memory.record(1, br.addonId, br.url!!, failed = true)
        assertEquals(en, pick(items, prefs(1)).stream)
        assertNull(pick(listOf(br), prefs(1)).stream)
        assertEquals(br, pick(items, prefs(2)).stream)
        assertEquals(br, pick(items, prefs(1), FIRST_STREAM).stream)
        assertNull(pick(items, prefs(1), MANUAL).stream)
        time += 5.minutes
        assertEquals(br, pick(items, prefs(1)).stream)
        time += 25.minutes
        assertTrue(prefs(1).scores.isEmpty())
    }

    @Test fun historyBreaksTiesButDoesNotBeatQualityOrBypassLimits() {
        val memory = SourceHistory()
        fun choose(vararg sources: StreamItem) = pick(sources.toList(), memory.snapshot(3, emptyList())).stream
        memory.record(3, br.addonId, br.url!!, false, 7500)
        memory.record(3, en.addonId, en.url!!, false, 1000)
        assertEquals(en, choose(br, en))
        val uhd = link("uhd", "4K")
        assertEquals(uhd, choose(en, uhd, link("eight", "8K")))
        memory.record(3, en.addonId, "https://example.test/other", true)
        assertEquals(br, choose(en, br))
    }

    @Test fun sampleRequiresContinuousPlaybackAndOnlyReportsOnce() {
        val sample = SourceStartSample()
        for (i in 1L..10L) assertNull(sample.observe(i * 1000, i * 1000))
        assertNull(sample.observe(null, 11000))
        assertNull(sample.observe(95000, 12000))
        for (i in 1L..19L) assertNull(sample.observe(95000 + i * 1000, 12000 + i * 1000))
        assertEquals(1000L, sample.observe(115000, 32000))
        assertNull(sample.observe(116000, 33000))
    }

    @Test fun sourceListAvoidsRepeatedLinesAndKeepsOriginalMetadata() {
        val raw = "Title\nTitle\nprovider\nDual audio\nDual audio"
        val item = link("provider", "4K Dolby Vision HEVC Atmos").copy(name = "Title", description = raw)
        assertEquals("Dual audio", item.sourceListDescription)
        assertEquals(raw, item.streamSubtitle)
        assertEquals("4K · DV · HEVC · Atmos", item.copy(description = null).sourceListDescription)
    }
}
