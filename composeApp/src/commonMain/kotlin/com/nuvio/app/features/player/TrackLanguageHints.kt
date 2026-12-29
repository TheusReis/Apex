package com.nuvio.app.features.player

private val brazil = Regex("""\b(?:pt[ ._-]?br|por[ ._-]?br|pob|brazil(?:ian)?|brasil(?:eir[oa])?)\b""")
private val portugal = Regex("""\b(?:pt[ ._-]?pt|por[ ._-]?pt|portugal|europe[ua]|european|iberian)\b""")
private val portuguese = Regex("""\b(?:pt|por|portugu[eê]s(?:e)?)\b""")
private val brMarker = Regex("""\bbr\b""")

// "por" alone does not identify the dubbing region. A regional container tag takes priority.
internal fun portugueseVariant(language: String?, label: String?, id: String?): String? {
    val raw = language.orEmpty().trim().lowercase()
    when (raw.replace('_', '-')) {
        "pt-br", "ptbr", "pob", "br", "por-br" -> return "pt-br"
        "pt-pt", "ptpt", "por-pt" -> return "pt-pt"
    }
    val text = listOfNotNull(label, id, raw).joinToString("|").lowercase().replace('_', ' ')
    val tagged = raw.isNotEmpty() && raw !in listOf("und", "unknown", "unk")
    if (tagged && !portuguese.containsMatchIn(raw) && !brazil.containsMatchIn(raw)) return null
    val generic = portuguese.containsMatchIn(text) || "ptpt" in text
    return when {
        brazil.containsMatchIn(text) || generic && brMarker.containsMatchIn(text) -> "pt-br"
        generic && portugal.containsMatchIn(text) -> "pt-pt"
        generic -> "pt"
        else -> null
    }
}

private val commentary = Regex("""\b(?:commentar(?:y|ies)|coment[áa]rios?|comentad[oa]|commentaires?)\b""")
private val description = Regex("""\b(?:audio[ ._-]?description|[áa]udio[ ._-]?descri[çc][ãa]o|descriptive audio|audio described|visually impaired|deficientes visuais)\b|\bad\b""")

internal enum class AudioRole { MAIN, DESCRIPTION, COMMENTARY }

internal fun audioRole(label: String): AudioRole = when {
    commentary.containsMatchIn(label.lowercase()) -> AudioRole.COMMENTARY
    description.containsMatchIn(label.lowercase()) -> AudioRole.DESCRIPTION
    else -> AudioRole.MAIN
}

internal fun portugueseRank(variant: String?, normalized: String): Int = when (variant) {
    null -> -1
    if (normalized == "pt") "pt-pt" else "pt-br" -> 0
    "pt" -> 1
    else -> 2
}

internal fun AddonSubtitle.portugueseRankFor(target: String): Int =
    portugueseRank(portugueseVariant(language, listOfNotNull(label, title, display).joinToString("|"), id), target)
        .takeIf { it in 0..1 } ?: -1

internal fun AudioTrack.languageRank(target: String): Int {
    val normalized = normalizeLanguageCode(target) ?: return -1
    if (normalized == "pt" || normalized == "pt-br") {
        return portugueseRank(portugueseVariant(language, label, id), normalized)
    }
    val code = normalizeLanguageCode(language)
    return when {
        code == normalized -> 0
        languageMatchesPreference(code, normalized) -> 1
        (code == null || code in listOf("und", "unknown", "unk")) && audioTrackMatchesLanguage(this, target) -> 2
        else -> -1
    }
}
