package com.nuvio.app.features.streams

import com.nuvio.app.core.network.createApiHttpClient
import com.nuvio.app.features.party.PartySource
import com.nuvio.app.features.party.matchesForAutoPlay
import com.nuvio.app.features.debrid.DirectDebridPlayableResult
import com.nuvio.app.features.debrid.DirectDebridPlaybackResolver
import com.nuvio.app.features.player.sanitizePlaybackHeaders
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.*
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlin.time.TimeSource

private const val QUALITY_WAIT_MS = 7_000L
private const val MAX_PROBES = 3
private val probeClient by lazy { createApiHttpClient() }
private val raceLog = co.touchlab.kermit.Logger.withTag("QualityRace")
private val raceIds = MutableStateFlow(0L)

// Never log URLs, filenames, request headers, addon IDs or exception messages.
internal fun StreamItem.probeLabel(): String {
    val provider = addonName.take(60).takeIf { name ->
        name.all { it.isLetterOrDigit() || it in " ._-+" }
    }?.replace(' ', '_')?.ifBlank { null } ?: "other"
    val measured = playableDirectUrl?.let(SmartStreamRanking::measuredSize)
    val actual = measured?.let { " measured=$it" }.orEmpty()
    return "$provider declared=${SmartStreamRanking.declaredQuality(this)}$actual tier=${SmartStreamRanking.tier(this)}"
}

private fun String.isWebLink() = startsWith("https://", true) || startsWith("http://", true)

// Inspect only the bytes already downloaded. A live playlist or a missing
// movie header says nothing about the duration, so leave it to the player.
internal fun isWarningClip(bytes: ByteArray, count: Int): Boolean {
    if (count < 12) return false
    if (bytes.decodeToString(0, 7) == "#EXTM3U") {
        val playlist = bytes.decodeToString(0, count)
        if ("#EXT-X-ENDLIST" !in playlist) return false
        val seconds = playlist.lineSequence().filter { it.startsWith("#EXTINF:") }
            .sumOf { it.substringAfter(':').substringBefore(',').toDoubleOrNull() ?: 0.0 }
        return seconds > 0 && seconds <= 30
    }
    if (bytes.decodeToString(4, 8) != "ftyp") return false
    fun uint(offset: Int): Long {
        var value = 0L
        for (i in offset until offset + 4) value = value * 256 + (bytes[i].toInt() and 255)
        return value
    }
    for (i in 8..count - 24) {
        if (bytes[i] != 'm'.code.toByte() || uint(i) != 0x6D766864L) continue // mvhd
        if (bytes[i + 4].toInt() != 0) return false
        val scale = uint(i + 16)
        return scale > 0 && uint(i + 20) in 1L..(30L * scale)
    }
    return false
}

internal fun resolveProbeRedirect(base: Url, location: String): Url? {
    val target = location.trim().substringBefore('#')
    if (target.isBlank()) return null
    return runCatching {
        when {
            target.startsWith("//") -> Url(base.protocol.name + ":" + target)
            target.startsWith("?") -> Url(base.toString().substringBefore('?').substringBefore('#') + target)
            target.isWebLink() -> Url(target)
            ':' in target.substringBefore('/').substringBefore('?') -> null
            else -> {
                val origin = base.protocolWithAuthority
                val path = target.substringBefore('?')
                val absolute = if (path.startsWith('/')) path else base.encodedPath.substringBeforeLast('/') + "/" + path
                val segments = mutableListOf<String>()
                for (segment in absolute.removePrefix("/").split('/')) {
                    when (segment) {
                        "." -> Unit
                        ".." -> segments.removeLastOrNull()
                        else -> segments.add(segment)
                    }
                }
                Url(origin + "/" + segments.joinToString("/") + target.removePrefix(path))
            }
        }
    }.getOrNull()?.takeIf {
        it.protocol in listOf(URLProtocol.HTTP, URLProtocol.HTTPS) && it.host.isNotBlank() &&
            it.user == null && it.password == null
    }
}

private suspend fun probeMedia(stream: StreamItem, status: (String) -> Unit): Boolean {
    var url = Url(stream.playableDirectUrl ?: return false)
    var requestHeaders = sanitizePlaybackHeaders(stream.behaviorHints.proxyHeaders?.request)
    val visited = mutableSetOf<Url>()
    repeat(11) { hop ->
        if (!visited.add(url)) {
            status("redirect_loop")
            return false
        }
        status(if (hop == 0) "request" else "redirect_request_$hop")
        var redirect: Url? = null
        val ready = probeClient.prepareGet(url.toString()) {
            requestHeaders.forEach { (name, value) ->
                if (!HttpHeaders.isUnsafe(name) && !name.equals("Host", true)) header(name, value)
            }
            header(HttpHeaders.Range, "bytes=0-16383")
        }.execute { response ->
            status("http_${response.status.value}")
            if (response.status.value in listOf(301, 302, 303, 307, 308)) {
                redirect = response.headers[HttpHeaders.Location]?.let { resolveProbeRedirect(url, it) }
                if (redirect == null) status("invalid_redirect")
                return@execute false
            }
            if (!response.status.isSuccess()) return@execute false
            val type = response.headers[HttpHeaders.ContentType].orEmpty().lowercase()
            if ("html" in type || "json" in type) {
                status("non_media_${response.status.value}")
                return@execute false
            }
            status("reading_body")
            val channel = response.bodyAsChannel()
            val bytes = ByteArray(16_384)
            var count = 0
            while (count < bytes.size) {
                val n = channel.readAvailable(bytes, count, bytes.size - count)
                if (n < 0) break
                count += n
            }
            if (isWarningClip(bytes, count)) {
                status("warning_clip")
                return@execute false
            }
            status("invalid_media")
            val prefix = bytes.decodeToString(0, minOf(count, 256)).trimStart()
            prefix.startsWith("#EXTM3U") || prefix.contains("<MPD") ||
                (count == bytes.size && !prefix.startsWith("<") && !prefix.startsWith("{"))
        }
        val next = redirect ?: return ready
        if (url.protocol == URLProtocol.HTTPS && next.protocol == URLProtocol.HTTP) {
            // Leave transport policy to the native player. Never send probe headers over a downgrade.
            status("native_redirect")
            return false
        }
        if (next.host != url.host || next.port != url.port || next.protocol != url.protocol) {
            requestHeaders = requestHeaders.filterKeys { it.lowercase() in setOf("user-agent", "accept") }
        }
        url = next
    }
    status("redirect_limit")
    return false
}

private suspend fun checkLink(
    item: StreamItem, season: Int?, episode: Int?, trace: (String) -> Unit,
): StreamItem? {
    val label = item.probeLabel()
    val started = TimeSource.Monotonic.markNow()
    var stage = "resolve"
    var result = "cancelled"
    trace("probe=start provider=$label")
    try {
        val playable = if (item.playableDirectUrl != null) item else {
            (DirectDebridPlaybackResolver.resolveToPlayableStream(item, season, episode)
                as? DirectDebridPlayableResult.Success)?.stream
        }
        if (playable == null || playable.playableDirectUrl?.isWebLink() != true) {
            result = "unresolved"
            return null
        }
        stage = "request"
        val ready = probeMedia(playable) { stage = it }
        result = if (ready) "ready" else stage
        // Keep the original URL for native-only redirects. A loop, a failed HTTP
        // response or a warning clip never qualifies as a native-only redirect.
        return playable.takeIf { ready || stage == "native_redirect" }
    } catch (error: Exception) {
        currentCoroutineContext().ensureActive()
        result = "error_${error::class.simpleName}"
        return null
    } finally {
        val elapsed = started.elapsedNow().inWholeMilliseconds
        val detail = if (result == "cancelled" || result.startsWith("error_")) " stage=$stage" else ""
        trace("probe=end provider=$label elapsedMs=$elapsed result=$result$detail")
    }
}

internal suspend fun StreamAutoPlayEvaluation.raceQuality(
    season: Int?,
    episode: Int?,
    discover: (suspend () -> StreamAutoPlayEvaluation)? = null,
    updates: Flow<StreamAutoPlayEvaluation>? = null,
    partySource: PartySource? = null,
): StreamAutoPlayEvaluation = coroutineScope {
    val start = kotlin.time.TimeSource.Monotonic.markNow()
    val id = raceIds.updateAndGet { it + 1 }
    val trace: (String) -> Unit = { message ->
        raceLog.i { "race=$id atMs=${start.elapsedNow().inWholeMilliseconds} $message" }
    }
    trace("begin budgetMs=$QUALITY_WAIT_MS season=$season episode=$episode")
    // Start reading the first direct link while other providers are still searching.
    val first = stream?.takeIf { partySource == null && discover != null && it.playableDirectUrl?.isWebLink() == true }
    val early = first?.let { async { checkLink(it, season, episode, trace) } }
    try {
        var evaluation = discover?.invoke()?.takeIf { it.stream != null } ?: this@raceQuality
        fun StreamAutoPlayEvaluation.ranked() = readyStreams.distinctBy<StreamItem, Any> { it.playableDirectUrl ?: it }
        fun List<StreamItem>.probeable() = filter {
            it.playableDirectUrl?.isWebLink() == true || DirectDebridPlaybackResolver.shouldResolveToPlayableStream(it)
        }
        val eligible = evaluation.ranked().probeable()
        if (eligible.isEmpty() || (eligible.size == 1 && updates == null) || eligible.first() != evaluation.stream) {
            trace("decision=direct eligible=${eligible.size} provider=${evaluation.stream?.probeLabel()}")
            return@coroutineScope evaluation
        }
        // If the early link moved out of the first batch, free its slot before starting any more.
        val firstRow = qualityRounds(eligible, evaluation.preferences).first()
        val reuse = early != null && first != null &&
            firstRow.indexOf(first) in probeOrder(firstRow.map { SmartStreamRanking.tier(it) }).take(MAX_PROBES)
        if (!reuse) early?.cancelAndJoin()
        val incoming = Channel<List<StreamItem>>(Channel.CONFLATED)
        val observer = updates?.let { flow ->
            launch(start = CoroutineStart.UNDISPATCHED) {
                flow.collect { latest ->
                    if (latest.stream != null && latest.readyStreams != evaluation.readyStreams) {
                        evaluation = latest
                        incoming.trySend(latest.ranked().probeable())
                    }
                }
            }
        }
        val remainingMs = (QUALITY_WAIT_MS - start.elapsedNow().inWholeMilliseconds).coerceAtLeast(1)
        trace("eligible=" + eligible.size + " remainingMs=$remainingMs reuseEarly=$reuse")
        val winner = try {
            raceRankedLinks(eligible, remainingMs, trace, incoming, partySource, evaluation.preferences) { item ->
                if (reuse && item == first && early != null && !early.isCancelled) {
                    try { early.await() } finally { early.cancel() }
                } else checkLink(item, season, episode, trace)
            }
        } finally {
            observer?.cancelAndJoin()
        }
        if (winner == null) {
            trace("decision=native_fallback provider=" + evaluation.stream?.probeLabel())
            return@coroutineScope evaluation
        }
        val rest = evaluation.ranked().filterNot { it == winner.first || it.playableDirectUrl != null &&
            it.playableDirectUrl == winner.second.playableDirectUrl }
        evaluation.copy(stream = winner.second, readyStreams = listOf(winner.second) + rest)
    } finally {
        early?.cancel()
    }
}

// Preserve each provider's order, then rank only peers in the same row.
private fun StreamItem.providerKey() = addonId.ifBlank { addonName }.trim().lowercase()

internal fun qualityRounds(candidates: List<StreamItem>, preferences: StreamPreferences? = null): List<List<StreamItem>> {
    val columns = candidates.groupBy { it.providerKey() }.values
    return List(columns.maxOfOrNull { it.size } ?: 0) { row ->
        SmartStreamRanking.order(columns.mapNotNull { it.getOrNull(row) }, StreamAutoPlayMode.SMART_QUALITY, preferences)
    }
}

internal suspend fun raceRankedLinks(
    candidates: List<StreamItem>,
    budgetMs: Long = QUALITY_WAIT_MS,
    trace: (String) -> Unit = {},
    updates: ReceiveChannel<List<StreamItem>>? = null,
    partySource: PartySource? = null,
    preferences: StreamPreferences? = null,
    probe: suspend (StreamItem) -> StreamItem?,
): Pair<StreamItem, StreamItem>? {
    var best: Pair<StreamItem, StreamItem>? = null
    val completed = withTimeoutOrNull(budgetMs) {
        fun priority(item: StreamItem) = if (partySource?.matchesForAutoPlay(item) == true) Int.MAX_VALUE
            else SmartStreamRanking.tier(item)
        val pending = candidates.toMutableList()
        val seen = candidates.mapTo(mutableSetOf<Any>()) { it.playableDirectUrl ?: it }
        var rowNumber = 0
        while (pending.isNotEmpty()) {
            val row = qualityRounds(pending, preferences).first()
            pending.removeAll(row.toSet())
            trace("row=" + (++rowNumber) + " candidates=" + row.size)
            raceRow(row, probe, trace, updates, seen, pending, ::priority,
                preferences.takeIf { partySource == null }) { best = it }
            if (best != null) break
        }
        true
    }
    val reason = when {
        completed == null -> "deadline"
        best == null -> "all_failed"
        else -> "no_higher_pending"
    }
    trace("finish=$reason winner=${best?.first?.probeLabel() ?: "none"}")
    return best
}

private fun probeOrder(tiers: List<Int>): MutableList<Int> {
    val queue = tiers.indices.toMutableList()
    val reserve = tiers.indexOfFirst { it < tiers.first() }
    if (reserve >= MAX_PROBES) queue.add(MAX_PROBES - 1, queue.removeAt(reserve))
    return queue
}

// One owner mutates the queue. New providers can enter the current row, while
// additional links from a provider already tried here stay in the next rows.
private suspend fun raceRow(
    ranked: List<StreamItem>,
    probe: suspend (StreamItem) -> StreamItem?,
    trace: (String) -> Unit,
    updates: ReceiveChannel<List<StreamItem>>?,
    seen: MutableSet<Any>,
    pending: MutableList<StreamItem>,
    priority: (StreamItem) -> Int,
    preferences: StreamPreferences?,
    onReady: (Pair<StreamItem, StreamItem>) -> Unit,
) = coroutineScope {
    val providers = ranked.mapTo(mutableSetOf()) { it.providerKey() }
    val ordered = ranked.sortedByDescending(priority)
    val queue = probeOrder(ordered.map(priority)).mapTo(mutableListOf()) { ordered[it] }
    val active = linkedMapOf<StreamItem, Deferred<StreamItem?>>()
    var bestTier = Int.MIN_VALUE
    var bestAudio = 0
    var arrivals = updates

    suspend fun accept(snapshot: List<StreamItem>) {
        for (item in snapshot) {
            if (!seen.add(item.playableDirectUrl ?: item)) continue
            if (!providers.add(item.providerKey())) {
                pending.add(item)
                continue
            }
            val tier = priority(item)
            trace("late_candidate=" + item.probeLabel())
            if (tier <= bestTier) continue
            val position = queue.indexOfFirst { priority(it) < tier }
            queue.add(if (position < 0) queue.size else position, item)
            if (active.size < MAX_PROBES) continue
            val lowest = active.keys.minBy { priority(it) }
            val job = active.getValue(lowest)
            if (!job.isCompleted && tier > priority(lowest)) {
                trace("yield_slot=" + lowest.probeLabel())
                active.remove(lowest)
                job.cancelAndJoin()
                queue.add(lowest)
            }
        }
    }

    try {
        while (true) {
            arrivals?.tryReceive()?.getOrNull()?.let { accept(it) }
            while (active.size < MAX_PROBES && queue.isNotEmpty()) {
                val item = queue.removeAt(0)
                if (priority(item) <= bestTier) continue
                active[item] = async {
                    try {
                        probe(item)
                    } catch (_: Exception) {
                        currentCoroutineContext().ensureActive()
                        null
                    }
                }
            }
            val better = active.keys.filter { priority(it) > bestTier }
            if (better.isEmpty()) break
            val reason = if (bestTier == Int.MIN_VALUE) "first_ready" else "higher_quality"
            trace("wait=$reason pending=" + better.joinToString(" | ") { it.probeLabel() })
            select<Unit> {
                arrivals?.let { channel -> channel.onReceiveCatching { update ->
                    val snapshot = update.getOrNull()
                    if (snapshot == null) arrivals = null else accept(snapshot)
                } }
                for ((item, job) in active) {
                    job.onAwait { result ->
                        active.remove(item)
                        val tier = priority(item)
                        if (result != null && tier > bestTier) {
                            bestTier = tier
                            bestAudio = preferences?.let { SmartStreamRanking.audioPriority(item, it) } ?: 0
                            trace("best_candidate=" + item.probeLabel())
                            onReady(item to result)
                        }
                    }
                }
            }
        }
        // A nearly simultaneous response in the preferred language can win a tie.
        // Keep the already playable link if the other server is slow or fails.
        if (preferences != null && bestTier >= 0 && bestAudio < 4) {
            val peers = active.keys.filter { priority(it) == bestTier }
                .associateWith { SmartStreamRanking.audioPriority(it, preferences) }.toMutableMap()
            withTimeoutOrNull(350L) {
                while (peers.values.any { it > bestAudio }) {
                    select<Unit> {
                        for ((item, audio) in peers) {
                            if (audio <= bestAudio) continue
                            active.getValue(item).onAwait { result ->
                                peers.remove(item)
                                if (result != null) {
                                    bestAudio = audio
                                    onReady(item to result)
                                }
                            }
                        }
                    }
                }
            }
        }
    } finally {
        active.values.forEach { it.cancel() }
    }
}
