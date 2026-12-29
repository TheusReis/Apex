package com.nuvio.app.features.streams

import com.nuvio.app.features.addons.AddonManifest
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.single
import kotlin.test.Test
import kotlin.test.assertEquals

class StreamPrefetchTest {
    @Test fun sameEpisodeReusesLookup() = checkLookup(expected = 1)
    @Test fun differentEpisodeFetchesAgain() = checkLookup(episode = 2, expected = 2)
    @Test fun differentProfileFetchesAgain() = checkLookup(profile = 2, expected = 2)
    @Test fun refreshBypassesPrefetch() = checkLookup(refresh = true, expected = 2)
    @Test fun emptyPrefetchRetriesOnClick() = checkLookup(emptyFirst = true, expected = 2)

    private fun checkLookup(
        profile: Int = 1, episode: Int = 1, refresh: Boolean = false,
        emptyFirst: Boolean = false, expected: Int,
    ) = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val count = AtomicInteger()
        val started = CompletableDeferred<Unit>()
        server.createContext("/") { exchange ->
            val n = count.incrementAndGet()
            started.complete(Unit)
            val result = if (emptyFirst && n == 1) """{"streams":[]}"""
                else """{"streams":[{"url":"https://example.invalid/$n.mp4"}]}"""
            val bytes = result.toByteArray()
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            val manifest = AddonManifest("fake", "fake", "", "1", resources = emptyList(),
                types = listOf("series"), transportUrl = "http://127.0.0.1:${server.address.port}/manifest.json")
            val addons = listOf(InstalledStreamAddonTarget("fake", "fake", manifest))
            StreamSearchSessions.prefetch(1, "series", "tt1:1:1", 1, 1, addons)
            withTimeout(10000) { started.await() }
            val targets = StreamSearchTargets("series", "tt1:1:$episode", 1, episode,
                addons, emptyList(), emptyList(), debridConfiguration = "")
            val result = withTimeout(10000) { StreamSearchSessions.search(profile, targets, refresh).single() }
            assertEquals(1, (result as StreamLoadCompletion.Addon).group.streams.size)
            assertEquals(expected, count.get())
        } finally {
            StreamSearchSessions.clear()
            server.stop(0)
        }
    }
}
