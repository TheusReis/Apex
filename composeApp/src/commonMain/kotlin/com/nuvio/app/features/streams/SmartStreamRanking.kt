package com.nuvio.app.features.streams

import com.nuvio.app.features.streams.StreamAutoPlayMode.*
import com.nuvio.app.features.player.languageMatchesPreference
import com.nuvio.app.features.player.portugueseVariant
import io.ktor.http.decodeURLPart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Rank only candidates already admitted by the source, plugin and availability filters. */
internal object SmartStreamRanking {
    private val brazil = Regex("""\b(?:dublad[oa]|pt[ .-]?br|pob)\b|🇧🇷""")
    private val english = Regex("""\b(?:eng|english|ingl[eê]s)\b|🇬🇧|🇺🇸""")
    private val spanish = Regex("""\b(?:spa|spanish|espa[nñ]ol|espanhol)\b|🇪🇸""")
    private val codec = Regex("""\b(?:x26[45]|h[ .-]?26[45]|hevc|avc|av1|vp9)\b""")
    private val atmosPattern = Regex("""\batmos\b""")
    private val surround = Regex("""\b(?:atmos|truehd|dts[ .-]?hd|dts|e[ .-]?ac[ .-]?3|ddp|ac[ .-]?3|aac)\b""")
    private val subtitles = Regex("""\b(?:legendas?|legendad[oa]|sub(?:titles?)?|subs)\s*[:. -]*[^\n|]*""")
    private val lowQuality = Regex("""\b(?:hdcam|camrip|cam|hdts|telesync|telecine|sample|trailer)\b""")
    private val ultra = Regex("""\b(?:2160p?|4[ .-]?k|uhd|ultra[ .-]?hd)\b""")
    private val full = Regex("""\b(?:1080[pi]?|fhd)\b""")
    private val hd = Regex("""\b720p?\b""")
    private val sd = Regex("""\b(?:360p?|480p?|576p?|sd)\b""")
    private val hdr = Regex("""\b(?:hdr10|hdr|dolby[ .-]?vision|dovi|dv)\b""")
    private val premiumHdr = Regex("""\b(?:hdr10\+|hdr10plus\b|dolby[ .-]?vision\b|dovi\b|dv\b)""")
    private val sizeLabel = Regex("""\b(\d{1,4}(?:[.,]\d{1,3})?)\s*(gib|gb|mib|mb)\b""")

    private val dimensions = Regex("""\b(\d{3,5})\s*[x×]\s*(\d{3,5})\b""")
    private val measured = MutableStateFlow<Map<String, String>>(emptyMap())
    fun measuredSize(url: String): String? = measured.value[url]

    // Only reuse the player's measurement for this exact media URL, in memory.
    fun recordSize(url: String, width: Int, height: Int) {
        if (url.isBlank() || width <= 0 || height <= 0) return
        val format = sizeLabelFor(width, height)
        measured.update { old ->
            if (old[url] == format) old else (old + (url to format)).let { updated ->
                if (updated.size <= 32) updated else updated - updated.keys.first()
            }
        }
    }

    private fun sizeLabelFor(width: Int, height: Int) = when {
        width >= 7200 || height >= 4320 -> "8K"
        width >= 3600 || height >= 2160 -> "4K"
        width >= 2400 || height >= 1440 -> "1440p"
        width >= 1800 || height >= 1080 -> "1080p"
        width >= 1200 || height >= 720 -> "720p"
        else -> "SD"
    }

    private fun metadata(item: StreamItem): String {
        val raw = item.clientResolve?.stream?.raw
        val parsed = raw?.parsed
        val filename = item.playableDirectUrl?.substringBefore('?')?.substringBefore('#')
            ?.substringAfterLast('/')?.takeIf { '.' in it }?.let { runCatching { it.decodeURLPart() }.getOrNull() }
        return listOfNotNull(
            item.name, item.title, item.description, item.behaviorHints.filename, item.clientResolve?.filename,
            filename, item.clientResolve?.torrentName, parsed?.rawTitle, item.qualityHints,
            raw?.filename, raw?.torrentName, parsed?.resolution, parsed?.quality, parsed?.hdr?.joinToString(" "), parsed?.codec, parsed?.audio?.joinToString(" "),
        ).joinToString("\n").lowercase().replace('_', ' ')
    }

    fun tier(item: StreamItem): Int = tier(item, metadata(item))

    // Keep the declared format separate from the actual ranking and decoded video size.
    private val eightK = Regex("""\b(4320p?|8[ .-]?k)\b""")
    private val qhd = Regex("""\b(1440p?|qhd)\b""")
    private val vision = Regex("""\b(dolby[ .-]?vision|dovi|dv)\b""")
    private fun resolution(text: String): String {
        dimensions.findAll(text).map { it.groupValues[1].toInt() to it.groupValues[2].toInt() }
            .filter { (w, h) -> w >= 640 && h >= 300 }
            .maxByOrNull { it.first }?.let { return sizeLabelFor(it.first, it.second) }
        return when {
            eightK.containsMatchIn(text) -> "8K"
            ultra.containsMatchIn(text) -> "4K"
            qhd.containsMatchIn(text) -> "1440p"
            full.containsMatchIn(text) -> "1080p"
            hd.containsMatchIn(text) -> "720p"
            sd.containsMatchIn(text) -> "SD"
            else -> "unknown"
        }
    }

    private fun labelHeight(label: String): Int = when (label) {
        "8K" -> 4320
        "4K" -> 2160
        "1440p" -> 1440
        "1080p" -> 1080
        "720p" -> 720
        else -> 0
    }

    fun withinLimit(item: StreamItem, maxHeight: Int): Boolean {
        if (maxHeight == 0) return true
        val label = item.playableDirectUrl?.let(::measuredSize) ?: resolution(metadata(item))
        return labelHeight(label) <= maxHeight
    }

    fun exceedsLimit(width: Int, height: Int, maxHeight: Int): Boolean =
        maxHeight > 0 && (height > maxHeight || labelHeight(sizeLabelFor(width, height)) > maxHeight)

    fun declaredQuality(item: StreamItem): String = declaredQuality(metadata(item))

    private fun declaredQuality(text: String): String {
        val resolution = resolution(text)
        val range = when {
            vision.containsMatchIn(text) -> "DV"
            premiumHdr.containsMatchIn(text) -> "HDR10+"
            hdr.containsMatchIn(text) -> "HDR"
            "sdr" in text -> "SDR"
            else -> "unknown"
        }
        return "$resolution/$range"
    }

    private fun tier(item: StreamItem, text: String): Int {
        if (lowQuality.containsMatchIn(text)) return -1
        val dynamicRange = when {
            premiumHdr.containsMatchIn(text) -> 2
            hdr.containsMatchIn(text) -> 1
            else -> 0
        }
        return when (item.playableDirectUrl?.let(::measuredSize) ?: resolution(text)) {
            "8K" -> 12 + dynamicRange
            "4K" -> 9 + dynamicRange
            "1440p" -> 6 + dynamicRange
            "1080p" -> 3 + dynamicRange
            "720p" -> 2
            "SD" -> 0
            else -> 1
        }
    }

    private fun languageScore(item: StreamItem, text: String, mode: StreamAutoPlayMode, preferences: StreamPreferences?): Int {
        val targets = if (mode == SMART_PT_BR || preferences == null) listOf("pt-br") else preferences.languages
        if (targets.isEmpty()) return 0
        val tags = item.clientResolve?.stream?.raw?.parsed?.languages.orEmpty().filter { it.isNotBlank() }
        val audio = if (tags.isEmpty()) subtitles.replace(text, "") else tags.joinToString("|").lowercase()
        val variant = portugueseVariant(null, audio, null) ?: if (brazil.containsMatchIn(audio)) "pt-br" else null
        for ((index, target) in targets.take(2).withIndex()) {
            val match = when (target.substringBefore('-').lowercase()) {
                "pt" -> when (variant) {
                    "pt-br" -> if (target.equals("pt-br", true)) 4 else 0
                    "pt-pt" -> if (target.equals("pt-br", true)) 0 else 4
                    "pt" -> 3
                    else -> 0
                }
                else -> when {
                    tags.any { languageMatchesPreference(it, target) } -> 4
                    target.startsWith("en") && english.containsMatchIn(audio) -> 4
                    target.startsWith("es") && spanish.containsMatchIn(audio) -> 4
                    else -> 0
                }
            }
            if (match > 0) return match - index * 2
        }
        return 0
    }

    fun audioPriority(item: StreamItem, preferences: StreamPreferences): Int =
        languageScore(item, metadata(item), SMART_QUALITY, preferences)

    internal fun formatSummary(item: StreamItem): String {
        val text = metadata(item)
        val format = declaredQuality(text).split('/').filterNot { it == "unknown" }
        val video = when (codec.find(text)?.value?.filter(Char::isLetterOrDigit)) {
            "hevc", "x265", "h265" -> "HEVC"
            "avc", "x264", "h264" -> "H.264"
            "av1" -> "AV1"
            "vp9" -> "VP9"
            else -> null
        }
        val audio = if (atmosPattern.containsMatchIn(text)) "Atmos" else surround.find(text)?.value?.uppercase()
        return (format + listOfNotNull(video, audio)).joinToString(" · ")
    }

    // Only reorder releases of the same provider and tier. Preserve the add-on's quality order.
    fun rankPeers(input: List<StreamItem>, preferences: StreamPreferences?): List<StreamItem> {
        if (preferences == null || input.size < 2) return input
        val result = input.toMutableList()
        input.indices.groupBy { index ->
            val item = input[index]
            item.addonId.ifBlank { item.addonName } to tier(item)
        }.values.forEach { slots ->
            if (slots.size > 1) {
                val peers = order(slots.map(input::get), SMART_QUALITY, preferences)
                slots.forEachIndexed { i, slot -> result[slot] = peers[i] }
            }
        }
        return result
    }

    private fun score(item: StreamItem, mode: StreamAutoPlayMode, preferences: StreamPreferences?): Int {
        val raw = item.clientResolve?.stream?.raw
        val text = metadata(item)
        val language = languageScore(item, text, mode, preferences)
        val bytes = item.behaviorHints.videoSize ?: raw?.size ?: item.debridCacheStatus?.cachedSize
        val gb = bytes?.takeIf { it > 0 }?.div(1_073_741_824.0) ?: sizeLabel.find(text)?.let {
            val number = it.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return@let null
            if (it.groupValues[2].startsWith("m")) number / 1024 else number
        }
        val resolution = when (item.playableDirectUrl?.let(::measuredSize) ?: resolution(text)) {
            "8K", "4K" -> 4
            "1440p", "1080p" -> 3
            "720p" -> 2
            "SD" -> 0
            else -> 1
        }
        val quality = when {
            "remux" in text -> 16
            "bluray" in text || "blu-ray" in text -> 10
            "web-dl" in text || "web.dl" in text -> 7
            else -> 0
        } + if (hdr.containsMatchIn(text)) 5 else 0
        val reliability = preferences?.scores?.get(item.addonId) ?: 0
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
            SMART_QUALITY -> tier(item, text) * 60 + quality + language * 6
            SMART_FAST -> minOf(3, resolution) * 12 + language * 3 - weight * 2 - if (resolution == 4) 12 else 0
            SMART_PT_BR -> language * 60 + resolution * 18 + quality / 2 - weight
            else -> resolution * 18 + language * 7 + quality / 2 - weight
        }
        val availability = if (ready) 0 else if (mode == SMART_FAST) 100 else 30
        val suspect = lowQuality.containsMatchIn(text) || (resolution >= 3 && gb != null && gb < 0.04)
        return base + reliability - availability - if (suspect) 600 else 0
    }

    fun order(streams: List<StreamItem>, mode: StreamAutoPlayMode, preferences: StreamPreferences? = null): List<StreamItem> {
        if (!mode.smart || streams.size < 2) return streams
        // Compute metadata once per candidate and preserve provider order for ties.
        return streams.map { it to score(it, mode, preferences) }.sortedByDescending { it.second }.map { it.first }
    }
}
