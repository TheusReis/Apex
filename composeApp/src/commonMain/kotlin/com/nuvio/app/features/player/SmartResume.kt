package com.nuvio.app.features.player

import com.nuvio.app.features.watchprogress.WatchProgressClock
import com.nuvio.app.features.watchprogress.WatchProgressEntry

// Adjust only an actual resume. Never edit saved progress or a requested scene.
internal fun WatchProgressEntry?.resumeWithContext(
    requestedMs: Long,
    nowMs: Long = WatchProgressClock.nowEpochMs(),
): Long {
    if (this == null || !isResumable || requestedMs != lastPositionMs ||
        requestedMs < 30_000L || lastUpdatedEpochMs <= 0L
    ) return requestedMs
    val elapsed = nowMs - lastUpdatedEpochMs
    return when {
        elapsed >= 24 * 60 * 60_000L -> requestedMs - 10_000L
        elapsed >= 30 * 60_000L -> requestedMs - 5_000L
        else -> requestedMs
    }
}
