package com.nuvio.app.features.player

data class PlayerMediaInfo(
    val videoCodec: String? = null,
    val videoWidth: Int? = null,
    val videoHeight: Int? = null,
    val videoFrameRate: Float? = null,
    val videoBitrate: Int? = null,
    val audioCodec: String? = null,
    val audioChannels: Int? = null,
    val audioSampleRate: Int? = null,
    val audioProfiles: List<String> = emptyList(),
    val hdr: List<String> = emptyList(),
    val bitDepth: Int? = null,
    val sourceFormat: String? = null,
    val decoder: String? = null,
    val videoFilters: String? = null,
)

internal fun mpvMediaInfo(property: (String) -> String?): PlayerMediaInfo {
    val gamma = property("video-params/gamma")?.trim()?.lowercase()
    val profile = property("current-tracks/video/dolby-vision-profile")?.trim()?.toIntOrNull()?.takeIf { it > 0 }
    val dv = profile != null || property("video-params/colormatrix") == "dolbyvision"
    val range = when {
        dv -> "Dolby Vision" + (profile?.let { " P$it" } ?: "")
        gamma == "pq" -> "HDR · PQ"
        gamma == "hlg" -> "HDR · HLG"
        gamma in listOf("bt.1886", "bt.709", "srgb", "gamma2.2", "gamma2.4") -> "SDR"
        else -> null
    }
    val depth = property("video-params/hw-pixelformat")?.let(::mpvBitDepth)
        ?: property("video-params/pixelformat")?.let(::mpvBitDepth)
    val filters = property("vf").orEmpty()
    return PlayerMediaInfo(
        videoCodec = property("current-tracks/video/codec")?.let(::mpvCodecLabel),
        videoWidth = property("video-params/w")?.toIntOrNull()?.takeIf { it > 0 },
        videoHeight = property("video-params/h")?.toIntOrNull()?.takeIf { it > 0 },
        videoFrameRate = property("container-fps")?.toFloatOrNull()?.takeIf { it > 0f },
        videoBitrate = property("video-bitrate")?.toDoubleOrNull()?.toInt()?.takeIf { it > 0 },
        audioCodec = property("current-tracks/audio/codec")?.let(::mpvCodecLabel),
        audioChannels = property("audio-params/channel-count")?.toIntOrNull()?.takeIf { it > 0 },
        audioSampleRate = property("audio-params/samplerate")?.toIntOrNull()?.takeIf { it > 0 },
        audioProfiles = listOfNotNull(property("current-tracks/audio/codec-profile")),
        hdr = when {
            dv -> listOf("DV")
            gamma == "pq" -> listOf("HDR10")
            gamma == "hlg" -> listOf("HLG")
            else -> emptyList()
        },
        bitDepth = depth,
        sourceFormat = listOfNotNull(range, depth?.let { "$it bit" }).joinToString(" · ").ifBlank { null },
        decoder = when (val decoder = property("hwdec-current")?.trim()?.lowercase()) {
            null, "", "auto", "unknown" -> null
            "no" -> "CPU"
            else -> decoder.uppercase()
        },
        videoFilters = buildList {
            if ("scaling-mode=nvidia" in filters) add("RTX VSR")
            if ("nvidia-true-hdr" in filters) add("RTX HDR")
        }.joinToString(" + ").ifBlank { null },
    )
}

private val planarDepth = Regex("""(?:yuva?\d{3}p|gbra?p|gray|yuvj\d{3}p)(10|12|16)(?:le|be)?""")

private fun mpvBitDepth(pixelFormat: String): Int? = when (val format = pixelFormat.lowercase()) {
    "nv12", "nv21", "yuv420p", "yuv422p", "yuv444p", "yuvj420p", "rgb24", "bgra", "rgba", "gbrp" -> 8
    "p010", "p010le", "p010be", "x2bgr10", "x2rgb10", "x2bgr10le", "x2rgb10le" -> 10
    "p012", "p012le", "p012be" -> 12
    else -> planarDepth.matchEntire(format)?.groupValues?.get(1)?.toIntOrNull()
}

private fun mpvCodecLabel(codec: String): String? =
    when (val c = codec.trim().lowercase()) {
        "" -> null
        "h264" -> "AVC"
        "ac3" -> "AC-3"
        "eac3" -> "E-AC-3"
        "truehd" -> "TrueHD"
        "opus" -> "Opus"
        "vorbis" -> "Vorbis"
        "dts" -> "DTS"
        else -> when {
            c.startsWith("pcm") -> "PCM"
            else -> codec.trim().uppercase()
        }
    }
