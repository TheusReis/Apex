package com.apex.app.features.downloads

internal expect object DownloadsClock {
    fun nowEpochMs(): Long
}
