package com.nuvio.app.features.party

import com.nuvio.app.features.streams.StreamItem
import com.nuvio.app.features.streams.StreamAutoPlayEvaluation

internal fun PartySource.matches(stream: StreamItem): Boolean {
    val hash = infoHash?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
    val streamHash = stream.p2pInfoHash?.lowercase()
    if (hash != null && streamHash != null) {
        val index = fileIdx
        val streamIndex = stream.p2pFileIdx
        return hash == streamHash && (index == null || streamIndex == null || index == streamIndex)
    }
    val file = filename?.trim()?.takeIf { it.isNotEmpty() }
    val streamFile = (stream.behaviorHints.filename ?: stream.clientResolve?.filename)?.trim()
    if (file != null && !streamFile.isNullOrEmpty()) return file.equals(streamFile, ignoreCase = true)
    val label = name?.trim()?.takeIf { it.isNotEmpty() } ?: return false
    return stream.addonId == addonId && stream.streamLabel.trim().equals(label, ignoreCase = true)
}

internal val PartySource.hasIdentity: Boolean
    get() = !infoHash.isNullOrBlank() || !filename.isNullOrBlank() ||
        (!addonId.isNullOrBlank() && !name.isNullOrBlank() && !name.equals("Stream", true))

// Only compare local, already filtered results. A guest never opens a peer URL automatically.
internal fun PartySource.matchesForAutoPlay(item: StreamItem): Boolean {
    if (!hasIdentity || !matches(item)) return false
    val size = item.behaviorHints.videoSize
    if (videoSize != null && size != null && videoSize != size) return false
    if (!infoHash.isNullOrBlank() && !item.p2pInfoHash.isNullOrBlank()) return true
    val file = item.behaviorHints.filename ?: item.clientResolve?.filename
    if (!filename.isNullOrBlank() && !file.isNullOrBlank()) return true
    return !addonId.isNullOrBlank() && !name.equals("Stream", true) &&
        (bingeGroup.isNullOrBlank() || item.behaviorHints.bingeGroup == bingeGroup)
}

internal fun StreamAutoPlayEvaluation.preferPartySource(source: PartySource?): StreamAutoPlayEvaluation {
    if (source == null) return this
    val match = readyStreams.firstOrNull(source::matchesForAutoPlay) ?: return this
    return copy(stream = match, readyStreams = listOf(match) + readyStreams.filterNot { it == match })
}
