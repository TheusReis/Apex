package com.nuvio.app.features.streams

import com.nuvio.app.features.party.PartySource
import com.nuvio.app.features.party.preferPartySource
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class QualityRaceTest {
    private fun link(title: String) = StreamItem(title = title, addonName = "Test", addonId = title)
    private val hdr = link("2160p HDR")
    private val second = link("4K HDR")
    private val full = link("1080p")

    @Test fun partyMatchInSecondRowRespectsResolutionAndRecoversFromHttpFailure() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            if (exchange.requestURI.path == "/failed") {
                exchange.sendResponseHeaders(403, -1)
            } else {
                val bytes = ByteArray(16384)
                exchange.sendResponseHeaders(206, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }
            exchange.close()
        }
        server.start()
        try {
            val base = "http://127.0.0.1:" + server.address.port
            val top = hdr.copy(url = "$base/top")
            val match = full.copy(addonId = top.addonId, name = "Dub", url = "$base/match")
            val source = PartySource(addonId = top.addonId, name = "Dub")
            fun select(item: StreamItem, cap: Int = 2160) = StreamAutoPlaySelector.evaluateAutoPlayStream(
                listOf(top, item), StreamAutoPlayMode.SMART_QUALITY, "", StreamAutoPlaySource.ALL_SOURCES,
                setOf("Test"), emptySet(), emptySet(), debridEnabled = false, maxAutoResolution = cap,
            ).preferPartySource(source)
            assertEquals(match, select(match).raceQuality(2, 3, partySource = source).stream)
            assertEquals(top, select(match.copy(url = "$base/failed")).raceQuality(2, 3, partySource = source).stream)
            assertTrue(select(match, 720).readyStreams.isEmpty())
            assertEquals(listOf(match), select(match, 1080).readyStreams)
        } finally {
            server.stop(0)
        }
    }

    @Test fun sameFileFromAnotherAddonWinsEvenWhenHdrIsFaster() = runTest {
        val source = PartySource(addonId = "host", filename = "S02E03.mkv")
        val local = full.copy(behaviorHints = StreamBehaviorHints(filename = "s02e03.mkv"))
        val candidates = StreamAutoPlayEvaluation(hdr, listOf(hdr, local)).preferPartySource(source)
        assertEquals(local, candidates.stream)
        val winner = raceRankedLinks(candidates.readyStreams, partySource = source) {
            delay(if (it == local) 500 else 10)
            it
        }
        assertEquals(local, winner?.first)
        assertEquals(500L, currentTime)
    }

    @Test fun failedOrSlowPartyMatchUsesReadyLocalAlternative() = runTest {
        val source = PartySource(addonId = full.addonId, name = "Full HD")
        val local = full.copy(name = source.name)
        val links = listOf(local, hdr)
        assertEquals(hdr, raceRankedLinks(links, partySource = source) {
            if (it == local) null else it
        }?.first)
        assertEquals(hdr, raceRankedLinks(links, partySource = source) {
            if (it == local) delay(9_000)
            it
        }?.first)
        assertEquals(7_000L, currentTime)
    }

    @Test fun partyPreferenceCannotRestoreFilteredOrUnrelatedLinks() {
        val source = PartySource(addonId = "host", name = "Full HD", filename = "S02E03.mkv")
        val unrelated = full.copy(addonId = "host", name = source.name,
            behaviorHints = StreamBehaviorHints(filename = "S02E04.mkv"))
        val candidates = StreamAutoPlayEvaluation(hdr, listOf(hdr, unrelated))
        assertSame(candidates, candidates.preferPartySource(source))
        assertSame(candidates, candidates.preferPartySource(PartySource(addonId = full.addonId)))
        assertSame(candidates, candidates.preferPartySource(null))
        assertNull(StreamAutoPlayEvaluation().preferPartySource(source).stream)
    }

    @Test fun lateHdrCanWinWithoutRestartingTheFirstProbe() = runTest {
        val updates = Channel<List<StreamItem>>(Channel.CONFLATED)
        val calls = mutableListOf<StreamItem>()
        launch {
            delay(200)
            updates.send(listOf(hdr, full))
        }
        val winner = raceRankedLinks(listOf(full), updates = updates) {
            calls += it
            delay(if (it == hdr) 150 else 260)
            it
        }
        assertEquals(hdr, winner?.second)
        assertEquals(listOf(full, hdr), calls)
        assertEquals(350L, currentTime)
    }

    @Test fun lateProviderSharesTheOriginalDeadline() = runTest {
        val updates = Channel<List<StreamItem>>(Channel.CONFLATED)
        launch {
            delay(6500)
            updates.send(listOf(second, hdr, full))
        }
        val winner = raceRankedLinks(listOf(hdr, full), updates = updates) {
            if (it == full) it else { delay(8000); it }
        }
        assertEquals(full, winner?.second)
        assertEquals(7000L, currentTime)
    }

    @Test fun lateProviderTakesASlotButNeverOpensFourOrTwoFromOneAddon() = runTest {
        val updates = Channel<List<StreamItem>>(Channel.CONFLATED)
        val first = listOf(full, link("720p"), link("480p"))
        val running = mutableSetOf<String>()
        val calls = mutableListOf<StreamItem>()
        launch {
            delay(100)
            updates.send(first + hdr + hdr.copy(url = "another"))
        }
        val winner = raceRankedLinks(first, updates = updates) {
            calls += it
            check(running.add(it.addonId))
            try {
                assertTrue(running.size <= 3)
                if (it == hdr) it else awaitCancellation()
            } finally { running.remove(it.addonId) }
        }
        assertEquals(hdr, winner?.second)
        assertEquals(first + hdr, calls)
        assertTrue(running.isEmpty())
        assertEquals(100L, currentTime)
    }

    @Test fun slowHdrBeatsInstantFullHdAndCancelsOthers() = runTest {
        var active = 0
        var peak = 0
        val result = raceRankedLinks(listOf(hdr, second, link("4K HDR extra"), full)) {
            peak = maxOf(peak, ++active)
            try {
                when (it) {
                    hdr -> awaitCancellation()
                    second -> delay(5000)
                    full -> Unit
                    else -> awaitCancellation()
                }
                it
            } finally { active-- }
        }
        assertEquals(second, result?.second)
        assertEquals(5000L, currentTime)
        assertEquals(3, peak)
        assertEquals(0, active)
    }

    @Test fun deadlineKeepsBestReadyReserve() = runTest {
        val uhd = link("4K")
        val events = mutableListOf<String>()
        val result = raceRankedLinks(listOf(hdr, uhd, full), trace = { events += it }) {
            delay(when (it) { hdr -> 8000L; uhd -> 3000L; else -> 1L })
            it
        }
        assertEquals(uhd, result?.second)
        assertEquals(7000L, currentTime)
        assertTrue(events.any { it.startsWith("wait=higher_quality") && "4K/HDR" in it })
        assertTrue(events.last().startsWith("finish=deadline winner=Test declared=4K/unknown"))
    }

    @Test fun probeLabelsReportMetadataWithoutLinkOrTitle() {
        val stream = link("Private title 2160p Dolby Vision").copy(
            addonName = "Example Flix", url = "https://example.invalid/secret", addonId = "secret",
        )
        assertEquals("Example_Flix declared=4K/DV tier=11", stream.probeLabel())
        assertEquals("1440p/HDR10+", SmartStreamRanking.declaredQuality(link("1440p HDR10+")))
        assertEquals("8K/unknown", SmartStreamRanking.declaredQuality(link("8K")))
        assertFalse("secret" in stream.copy(addonName = "https://example.invalid/secret").probeLabel())
    }

    @Test fun ranksDimensionsAndUsesPlayerMeasurementForTheExactLinkOnly() {
        val formats = listOf("7680×3208", "5184x2160", "3840 x 1600", "2560x1440", "1920x1080")
        assertEquals(listOf("8K", "4K", "4K", "1440p", "1080p"), formats.map {
            SmartStreamRanking.declaredQuality(link(it)).substringBefore('/')
        })
        val parsed = StreamParser.parse(
            """{"streams":[{"name":"HD","resolution":"1440p","url":"https://example.test/movie"}]}""",
            "Example", "example",
        ).single()
        assertTrue(SmartStreamRanking.tier(parsed) > SmartStreamRanking.tier(link("1080p HDR10+")))
        assertTrue(SmartStreamRanking.tier(link("8K")) > SmartStreamRanking.tier(hdr))
        val low = full.copy(url = "https://example.test/play?id=1")
        SmartStreamRanking.recordSize(low.url!!, 7680, 4320)
        assertTrue(SmartStreamRanking.tier(low) > SmartStreamRanking.tier(hdr))
        assertTrue("measured=8K" in low.probeLabel())
        assertEquals(3, SmartStreamRanking.tier(low.copy(url = "https://example.test/play?id=2")))
    }

    @Test fun redirectsResolveRelativePathsAndReplaceSignedQueries() {
        val base = io.ktor.http.Url("https://example.test/sub/start?old=secret")
        assertEquals("https://example.test/video?sig=A%2FB", resolveProbeRedirect(base, "../video?sig=A%2FB")?.toString())
        assertEquals("https://example.test/sub/start?token=new", resolveProbeRedirect(base, "?token=new")?.toString())
        assertEquals("https://cdn.test/media", resolveProbeRedirect(base, "//cdn.test/media")?.toString())
        assertNull(resolveProbeRedirect(base, "file:///test"))
        assertNull(resolveProbeRedirect(base, "https://user:pass@example.test/secret"))
    }

    @Test fun longRedirectChainIsPlayableAndLoopDoesNotWin() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            val path = exchange.requestURI.path
            if (path == "/7") {
                val bytes = ByteArray(16384)
                exchange.sendResponseHeaders(206, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            } else {
                val target = if (path == "/loop") "loop" else (path.drop(1).toInt() + 1).toString()
                exchange.responseHeaders.add("Location", target)
                exchange.sendResponseHeaders(307, -1)
            }
            exchange.close()
        }
        server.start()
        try {
            val base = "http://127.0.0.1:" + server.address.port
            val bad = hdr.copy(url = base + "/loop")
            val good = full.copy(url = base + "/0")
            assertEquals(good, StreamAutoPlayEvaluation(bad, listOf(bad, good)).raceQuality(null, null).stream)
        } finally {
            server.stop(0)
        }
    }

    @Test fun failuresFreeSlotsAndReleaseReserveEarly() = runTest {
        val third = link("2160p HDR10")
        val result = raceRankedLinks(listOf(hdr, second, third, full)) {
            if (it == full) { delay(50); it } else { delay(100); null }
        }
        assertEquals(full, result?.second)
        // The reserve frees its slot at 50 ms. The last HDR probe fails 100 ms later.
        assertEquals(150L, currentTime)
    }

    @Test fun oneProbePerAddonEvenWhenMultipleLinksFail() = runTest {
        val copies = (1..12).map { hdr.copy(url = "https://example.test/$it") }
        val probed = mutableListOf<StreamItem>()
        val winner = raceRankedLinks(copies + second + full) {
            probed += it
            if (it == full) it else null
        }
        assertEquals(full, winner?.second)
        assertEquals(listOf(copies.first(), second, full), probed)
        val nextHdr = hdr.copy(url = "second")
        val nextFull = full.copy(url = "second")
        probed.clear()
        val next = raceRankedLinks(listOf(hdr, nextHdr, full, nextFull)) {
            probed += it
            when (it) {
                hdr -> { delay(1200); null }
                full -> null
                nextFull -> it
                else -> { delay(5000); it }
            }
        }
        assertEquals(listOf(hdr, full, nextHdr, nextFull), probed)
        assertEquals(nextHdr, next?.second)
        assertEquals(6200L, currentTime)
    }

    @Test fun rowsShareOneDeadlineAndKeepTheReadyReserve() = runTest {
        val nextHdr = hdr.copy(url = "second")
        val nextFull = full.copy(url = "second")
        val winner = raceRankedLinks(listOf(hdr, full, nextHdr, nextFull)) {
            when (it) {
                nextFull -> it
                nextHdr -> awaitCancellation()
                else -> { delay(4100); null }
            }
        }
        assertEquals(nextFull, winner?.second)
        assertEquals(7000L, currentTime)
    }

    @Test fun readyUhdDoesNotWaitForAnEqualOrLowerTier() = runTest {
        val result = raceRankedLinks(listOf(hdr, second, full)) {
            if (it == hdr) { delay(90); it } else awaitCancellation()
        }
        assertEquals(hdr, result?.second)
        assertEquals(90L, currentTime)
    }

    @Test fun noResponseStopsAtSevenSeconds() = runTest {
        assertNull(raceRankedLinks(listOf(hdr, full)) { awaitCancellation() })
        assertEquals(7000L, currentTime)
    }

    @Test fun shortWarningDetectedInMp4AndCompletePlaylist() {
        val mp4 = ByteArray(60)
        "ftyp".encodeToByteArray().copyInto(mp4, 4)
        "mvhd".encodeToByteArray().copyInto(mp4, 20)
        mp4[39] = 10 // 10 time units per second
        mp4[43] = 100 // 10 seconds
        assertTrue(isWarningClip(mp4, mp4.size))
        mp4[42] = 50
        assertFalse(isWarningClip(mp4, mp4.size))
        val vod = "#EXTM3U\n#EXTINF:10.0,\nwarning.ts\n#EXT-X-ENDLIST".encodeToByteArray()
        assertTrue(isWarningClip(vod, vod.size))
        assertFalse(isWarningClip(vod, vod.size - 10))
    }

    @Test fun httpProbeSkipsHtmlAndFollowsMediaRedirect() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/error") { exchange ->
            exchange.responseHeaders.add("Content-Type", "text/html")
            exchange.sendResponseHeaders(200, -1)
            exchange.close()
        }
        server.createContext("/redirect") { exchange ->
            exchange.responseHeaders.add("Location", "/video")
            exchange.sendResponseHeaders(302, -1)
            exchange.close()
        }
        server.createContext("/video") { exchange ->
            val body = ByteArray(32768)
            exchange.sendResponseHeaders(if (exchange.requestHeaders.getFirst("Range") == "bytes=0-16383") 206 else 400, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        try {
            val base = "http://127.0.0.1:" + server.address.port
            val bad = hdr.copy(url = base + "/error")
            val good = full.copy(url = base + "/redirect")
            val result = StreamAutoPlayEvaluation(bad, listOf(bad, good)).raceQuality(null, null)
            assertEquals(good, result.stream)
            assertEquals(good, result.readyStreams.first())
        } finally {
            server.stop(0)
        }
    }

    @Test fun hdrTakesPriorityOverSdrRemux() {
        val dolby = link("4K Dolby Vision")
        val remux = link("4K REMUX")
        assertEquals(listOf(dolby, hdr, remux, full), SmartStreamRanking.order(
            listOf(full, remux, hdr, dolby), StreamAutoPlayMode.SMART_QUALITY))
    }
}
