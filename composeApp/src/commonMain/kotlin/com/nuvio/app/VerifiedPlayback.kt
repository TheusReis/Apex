package com.nuvio.app

import kotlinx.coroutines.*
import kotlin.math.abs
import kotlin.time.TimeSource

// Ranges carry the server's exclusive end second. Never bridge a seek or a pause.
internal suspend fun trackVerifiedSegments(
    duration: Int,
    sample: () -> Triple<Long, Long, Boolean>,
    current: () -> Boolean,
    submit: suspend (Int, List<IntRange>) -> String,
    onVerified: suspend () -> Unit,
    clock: TimeSource = TimeSource.Monotonic,
): Boolean = coroutineScope {
    var previous = sample()
    var sent = clock.markNow()
    var retryAt: kotlin.time.TimeMark? = null
    var seq = 1
    val pending = mutableListOf<IntRange>()
    var inFlight: CompletableDeferred<String?>? = null
    var batch = emptyList<IntRange>()
    var verified = false
    var closed = false
    var flush = false

    suspend fun send(): String? = try {
        withTimeoutOrNull(4000) { submit(seq, batch) }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    fun acknowledge(answer: String?) {
        when (answer) {
            "verified" -> verified = true
            "ok" -> {
                batch = emptyList()
                seq++
                sent = clock.markNow()
                retryAt = null
            }
            null -> retryAt = clock.markNow()
            else -> closed = true
        }
    }

    try {
        while (isActive && current()) {
            delay(1000)
            if (!current()) break
            val now = sample()
            val delta = now.first - previous.first
            if (previous.third && delta in 1..2200 && now.second > 0 &&
                abs(now.second - duration * 1000L) < 120000) {
                val start = (previous.first / 1000).toInt().coerceIn(0, duration)
                val end = (now.first / 1000).toInt().coerceIn(0, duration)
                if (end > start) {
                    val tail = pending.lastOrNull()
                    if (tail != null && tail.last == start) pending[pending.lastIndex] = tail.first..end
                    else pending.add(start..end)
                }
            }
            flush = flush || (previous.third && !now.third) || pending.size >= 100 ||
                (now.first * 10 >= now.second * 9 && previous.first * 10 < previous.second * 9)
            previous = now

            val job = inFlight
            if (job != null) {
                if (!job.isCompleted) continue
                acknowledge(job.await())
                inFlight = null
                if (closed || verified) break
            }
            if (sent.elapsedNow().inWholeSeconds >= 890) {
                closed = true
                break
            }
            if (batch.isEmpty()) {
                if (pending.isEmpty() || (!flush && sent.elapsedNow().inWholeSeconds < 300)) continue
                batch = pending.toList()
                pending.clear()
                flush = false
            } else if ((retryAt?.elapsedNow()?.inWholeSeconds ?: 0) < 5) continue
            // Keep sampling while the request is in flight, even on a slow connection.
            val response = CompletableDeferred<String?>()
            inFlight = response
            launch(start = CoroutineStart.UNDISPATCHED) {
                withContext(NonCancellable) {
                    try {
                        response.complete(send())
                    } finally {
                        response.complete(null)
                    }
                }
            }
        }
    } finally {
        // The player composition is cancelled on Back. Finish the current upload and
        // send only intervals observed before disposal, before another ticket replaces it.
        withContext(NonCancellable) {
            withTimeoutOrNull(6500) {
                if (!current() || closed) return@withTimeoutOrNull
                val job = inFlight
                if (job != null) acknowledge(job.await())
                if (!verified && !closed && batch.isNotEmpty()) acknowledge(send())
                if (!verified && !closed && batch.isEmpty() && pending.isNotEmpty()) {
                    batch = pending.toList()
                    acknowledge(send())
                }
                if (verified && current()) onVerified()
            }
        }
    }
    verified
}
