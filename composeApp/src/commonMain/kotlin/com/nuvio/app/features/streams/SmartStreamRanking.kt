package com.nuvio.app.features.streams

import com.nuvio.app.features.streams.StreamAutoPlayMode.*

/** Rank only candidates already admitted by the source, plugin and availability filters. */
internal object SmartStreamRanking {
    private val portuguese = Regex("""\b(pt[ ._-]?br|pt|por|pob|portugu[eê]s|portuguese|brazilian|dublad[oa])\b|🇧🇷""")
    private val subtitles = Regex("""\b(?:legendas?|sub(?:titles?)?|subs)\s*[:. -]*[^\n|]*""")
    private val lowQuality = Regex("""\b(?:hdcam|camrip|cam|hdts|telesync|telecine|sample|trailer)\b""")
    private val ultra = Regex("""\b(?:2160p?|4k|uhd)\b""")
    private val full = Regex("""\b(?:1080[pi]?|fhd)\b""")
    private val hd = Regex("""\b720p?\b""")
    private val sd = Regex("""\b(?:360p?|480p?|576p?|sd)\b""")
    private val hdr = Regex("""\b(?:hdr10|hdr|dolby[ .-]?vision|dovi|dv)\b""")
    private val sizeLabel = Regex("""\b(\d{1,4}(?:[.,]\d{1,3})?)\s*(gib|gb|mib|mb)\b""")

    private fun score(item: StreamItem, mode: StreamAutoPlayMode): Int {
        val raw = item.clientResolve?.stream?.raw
        val parsed = raw?.parsed
        val text = listOfNotNull(
            item.name, item.title, item.description, item.behaviorHints.filename, item.clientResolve?.filename,
            raw?.filename, raw?.torrentName, parsed?.resolution, parsed?.quality, parsed?.hdr?.joinToString(" "),
        ).joinToString("\n").lowercase().replace('_', ' ')
        val audio = parsed?.languages.orEmpty()
        val pt = if (audio.isNotEmpty()) audio.any { portuguese.containsMatchIn(it.lowercase()) }
            else portuguese.containsMatchIn(subtitles.replace(text, ""))
        val bytes = item.behaviorHints.videoSize ?: raw?.size ?: item.debridCacheStatus?.cachedSize
        val gb = bytes?.takeIf { it > 0 }?.div(1_073_741_824.0) ?: sizeLabel.find(text)?.let {
            val number = it.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return@let null
            if (it.groupValues[2].startsWith("m")) number / 1024 else number
        }
        val resolution = when {
            ultra.containsMatchIn(text) -> 4
            full.containsMatchIn(text) -> 3
            hd.containsMatchIn(text) -> 2
            sd.containsMatchIn(text) -> 0
            else -> 1
        }
        val quality = when {
            "remux" in text -> 16
            "bluray" in text || "blu-ray" in text -> 10
            "web-dl" in text || "web.dl" in text -> 7
            else -> 0
        } + if (hdr.containsMatchIn(text)) 5 else 0
        val language = if (pt) 1 else 0
        val ready = item.playableDirectUrl != null || item.isCachedDebridTorrentStream ||
            item.clientResolve?.isCached == true || item.serverTarget != null
        val weight = when {
            gb == null -> 10
            gb <= 2 -> 0
            gb <= 6 -> 5
            gb <= 12 -> 12
            gb <= 25 -> 25
            else -> 45
        }
        val base = when (mode) {
            SMART_QUALITY -> resolution * 36 + quality + language * 6
            SMART_FAST -> minOf(3, resolution) * 12 + language * 10 - weight * 2 - if (resolution == 4) 12 else 0
            SMART_PT_BR -> language * 200 + resolution * 18 + quality / 2 - weight
            else -> resolution * 18 + language * 25 + quality / 2 - weight
        }
        val availability = if (ready) 0 else if (mode == SMART_FAST) 100 else 30
        val suspect = lowQuality.containsMatchIn(text) || (resolution >= 3 && gb != null && gb < 0.04)
        return base - availability - if (suspect) 500 else 0
    }

    fun order(streams: List<StreamItem>, mode: StreamAutoPlayMode): List<StreamItem> {
        if (!mode.smart || streams.size < 2) return streams
        // Compute metadata once per candidate and preserve provider order for ties.
        return streams.map { it to score(it, mode) }.sortedByDescending { it.second }.map { it.first }
    }
}
