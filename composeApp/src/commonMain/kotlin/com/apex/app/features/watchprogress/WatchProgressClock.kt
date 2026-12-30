package com.apex.app.features.watchprogress

internal expect object WatchProgressClock {
    fun nowEpochMs(): Long
}
