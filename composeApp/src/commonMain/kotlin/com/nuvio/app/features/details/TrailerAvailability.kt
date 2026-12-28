package com.nuvio.app.features.details

import com.nuvio.app.features.addons.httpRequestRaw
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull

private val youtubeKey = Regex("[A-Za-z0-9_-]{11}")

internal suspend fun availableTrailers(
    trailers: List<MetaTrailer>,
    status: suspend (String) -> Int = { key ->
        httpRequestRaw(
            method = "GET",
            url = "https://www.youtube.com/oembed?url=https%3A%2F%2Fwww.youtube.com%2Fwatch%3Fv%3D$key&format=json",
            headers = emptyMap(),
            body = "",
        ).status
    },
): List<MetaTrailer> = coroutineScope {
    val permits = Semaphore(3)
    val unavailable = trailers.filter { it.site.equals("YouTube", ignoreCase = true) }
        .map { it.key }.distinct().map { key ->
            async {
                if (!youtubeKey.matches(key)) return@async key
                permits.withPermit {
                    try {
                        when (withTimeoutOrNull(4000) { status(key) }) {
                            401, 404, 410 -> key
                            else -> null
                        }
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (_: Exception) {
                        null // A connection error tells us nothing about the video.
                    }
                }
            }
        }.awaitAll().filterNotNull().toSet()
    trailers.filterNot { it.site.equals("YouTube", ignoreCase = true) && it.key in unavailable }
}
