package com.nuvio.app.features.player

import com.nuvio.app.features.addons.AddonResource
import com.nuvio.app.features.addons.ManagedAddon
import com.nuvio.app.features.addons.enabledAddons

internal fun buildAddonSubtitleFetchKey(
    addons: List<ManagedAddon>,
    type: String?,
    videoId: String?,
): String? {
    val normalizedType = type?.takeIf { it.isNotBlank() } ?: return null
    val normalizedVideoId = videoId?.takeIf { it.isNotBlank() } ?: return null
    val compatibleSubtitleAddons = addons.enabledAddons().mapNotNull { addon ->
        val manifest = addon.manifest ?: return@mapNotNull null
        val supportsSubtitles = manifest.resources.any { resource ->
            resource.isCompatibleSubtitleResource(
                type = normalizedType,
                videoId = normalizedVideoId,
            )
        }
        if (!supportsSubtitles) return@mapNotNull null
        "${manifest.id}:${manifest.transportUrl}"
    }

    if (compatibleSubtitleAddons.isEmpty()) return null
    return buildString {
        append(normalizedType)
        append('|')
        append(normalizedVideoId)
        append('|')
        append(compatibleSubtitleAddons.sorted().joinToString("|"))
    }
}

internal fun AddonResource.isCompatibleSubtitleResource(type: String, videoId: String): Boolean {
    val isSubtitleResource = name.equals("subtitles", ignoreCase = true) ||
        name.equals("subtitle", ignoreCase = true)
    if (!isSubtitleResource) return false

    val requestType = if (type.equals("tv", ignoreCase = true)) "series" else type
    val typeMatches = types.isEmpty() || types.any { it.equals(requestType, ignoreCase = true) }
    if (!typeMatches) return false

    return idPrefixes.isEmpty() || idPrefixes.any { prefix -> videoId.startsWith(prefix) }
}

internal enum class SubtitleAutoSelectionMode {
    FORCED_ONLY,
    NORMAL_ONLY,
}

internal data class SubtitleAutoSelectionPlan(
    val targets: List<String>,
    val mode: SubtitleAutoSelectionMode,
)

internal fun resolveAudioTrackLanguageTarget(track: AudioTrack?): String? {
    if (track == null) return null

    val directLanguage = normalizeLanguageCode(track.language)
        ?.takeUnless { it == "und" || it == "unknown" }
    if (directLanguage != null) return directLanguage

    val selectableLanguages = AvailableLanguageOptions
        .mapNotNull { option -> normalizeLanguageCode(option.code) }
        .toSet()
    return listOf(track.label, track.id).firstNotNullOfOrNull { value ->
        normalizeLanguageCode(value)?.takeIf(selectableLanguages::contains)
    }
}

internal fun resolveSubtitleAutoSelectionPlan(
    selectedAudioTrack: AudioTrack?,
    preferredAudioTargets: List<String>,
    preferredSubtitleTargets: List<String>,
    useForcedSubtitles: Boolean,
): SubtitleAutoSelectionPlan? {
    if (useForcedSubtitles && selectedAudioTrack == null) return null

    val subtitleTargets = preferredSubtitleTargets
        .map { target ->
            val code = SubtitleLanguageMatching.normalizeLanguageCode(target)
            if (code in listOf("pt-br", "es-419") || code.startsWith("zh-")) code else code.substringBefore('-')
        }
        .filter { target ->
            target.isNotBlank() &&
                target != SubtitleLanguageOption.NONE &&
                target != SubtitleLanguageOption.FORCED &&
                target != AudioLanguageOption.DEFAULT
        }
        .distinct()
    val primarySubtitleTarget = subtitleTargets.firstOrNull()
    val forcedTarget = when {
        !useForcedSubtitles -> null
        primarySubtitleTarget != null &&
            selectedAudioTrack != null &&
            audioMatchesSubtitleTargetForForced(selectedAudioTrack, primarySubtitleTarget) ->
            primarySubtitleTarget
        primarySubtitleTarget == null &&
            selectedAudioTrack != null &&
            preferredAudioTargets.any { target ->
                audioTrackMatchesLanguage(selectedAudioTrack, target)
            } -> selectedAudioLanguageTarget(selectedAudioTrack)
        else -> null
    }

    return SubtitleAutoSelectionPlan(
        targets = forcedTarget?.let(::listOf) ?: subtitleTargets,
        mode = if (forcedTarget != null) {
            SubtitleAutoSelectionMode.FORCED_ONLY
        } else {
            SubtitleAutoSelectionMode.NORMAL_ONLY
        },
    )
}

internal fun audioMatchesSubtitleTargetForForced(
    audioTrack: AudioTrack,
    target: String,
): Boolean {
    if (normalizeLanguageCode(target) in listOf("pt", "pt-br")) {
        return audioTrack.languageRank(target) in 0..1
    }
    if (audioTrackMatchesLanguage(audioTrack, target)) return true

    val normalizedTarget = SubtitleLanguageMatching.normalizeLanguageCode(target)
    val baseTarget = normalizedTarget.substringBefore('-')
    if (baseTarget == normalizedTarget) return false

    val audioVariant = SubtitleLanguageMatching.detectTrackLanguageVariant(
        language = audioTrack.language,
        name = audioTrack.label,
        trackId = audioTrack.id,
    )
    return audioVariant == baseTarget || audioVariant == normalizedTarget
}

internal fun findPreferredSubtitleTrackIndex(
    tracks: List<SubtitleTrack>,
    targets: List<String>,
    mode: SubtitleAutoSelectionMode,
    selectedAudioTrack: AudioTrack? = null,
): Int = findBestInternalSubtitleTrackIndex(
    tracks = tracks,
    targets = targets,
    forcedOnly = mode == SubtitleAutoSelectionMode.FORCED_ONLY,
    normalOnly = mode == SubtitleAutoSelectionMode.NORMAL_ONLY,
    selectedAudioTrack = selectedAudioTrack,
)

internal fun findBestInternalSubtitleTrackIndex(
    tracks: List<SubtitleTrack>,
    targets: List<String>,
    forcedOnly: Boolean = false,
    normalOnly: Boolean = false,
    selectedAudioTrack: AudioTrack? = null,
): Int {
    for ((targetPosition, target) in targets.withIndex()) {
        val ptTarget = normalizeLanguageCode(target)
        if (ptTarget == "pt" || ptTarget == "pt-br") {
            if (forcedOnly && (selectedAudioTrack == null ||
                    !audioMatchesSubtitleTargetForForced(selectedAudioTrack, target))) return -1
            val match = tracks.indices.filter { i ->
                val track = tracks[i]
                (!forcedOnly || track.isForced) && (!normalOnly || !track.isForced) &&
                    portugueseRank(portugueseVariant(track.language, track.label, track.id), ptTarget) in 0..1
            }.minByOrNull { i ->
                val track = tracks[i]
                portugueseRank(portugueseVariant(track.language, track.label, track.id), ptTarget) +
                    if (!forcedOnly && track.isForced) 2 else 0
            }
            if (match != null) return match
            if (forcedOnly) return -1
            continue
        }
        if (forcedOnly) {
            val forcedIndex = findBestForcedSubtitleTrackIndex(
                tracks = tracks,
                target = target,
                selectedAudioTrack = selectedAudioTrack,
            )
            if (forcedIndex >= 0) return forcedIndex
            if (targetPosition == 0) return -1
            continue
        }

        val normalizedTarget = SubtitleLanguageMatching.normalizeLanguageCode(target)
        val candidateIndexes = tracks.indices.filter { index ->
            val track = tracks[index]
            (!normalOnly || !track.isForced) && subtitleTrackMatchesLanguage(track, target)
        }
        if (candidateIndexes.isEmpty()) {
            if (normalizedTarget == "es-419") {
                val latinoFromGenericEs = findLatinoSpanishInGenericEsTracks(tracks, normalOnly)
                if (latinoFromGenericEs >= 0) return latinoFromGenericEs
                if (targetPosition == 0) return -1
            }
            continue
        }

        val preferredCandidateIndexes = candidateIndexes.filter { index -> !tracks[index].isForced }
            .takeIf { it.isNotEmpty() }
            ?: if (normalOnly) {
                continue
            } else {
                candidateIndexes
            }

        if (preferredCandidateIndexes.size == 1) {
            if (normalizedTarget == "es") {
                val track = tracks[preferredCandidateIndexes.first()]
                val variant = SubtitleLanguageMatching.detectTrackLanguageVariant(
                    language = track.language,
                    name = track.label,
                    trackId = track.id,
                )
                if (variant != normalizedTarget && variant != track.language?.lowercase()) {
                    continue
                }
            }
            return preferredCandidateIndexes.first()
        }

        if (normalizedTarget == "es" || normalizedTarget == "es-419") {
            val tieBroken = breakSpanishSubtitleTie(tracks, preferredCandidateIndexes, normalizedTarget)
            if (tieBroken >= 0) return tieBroken
        }
        return preferredCandidateIndexes.first()
    }
    return -1
}

internal fun findBestForcedSubtitleTrackIndex(
    tracks: List<SubtitleTrack>,
    target: String,
    selectedAudioTrack: AudioTrack?,
): Int {
    val directMatch = tracks.indexOfFirst { track ->
        track.isForced &&
            subtitleTrackMatchesLanguage(track, target) &&
            selectedAudioTrack != null &&
            subtitleTrackMatchesSelectedAudioLanguage(track, selectedAudioTrack)
    }
    if (directMatch >= 0) return directMatch

    val normalizedTarget = SubtitleLanguageMatching.normalizeLanguageCode(target)
    if (normalizedTarget == "es-419") {
        return tracks.indexOfFirst { track ->
            track.isForced &&
                selectedAudioTrack != null &&
                subtitleTrackMatchesSelectedAudioLanguage(track, selectedAudioTrack) &&
                SubtitleLanguageMatching.detectTrackLanguageVariant(
                    language = track.language,
                    name = track.label,
                    trackId = track.id,
                ) == normalizedTarget
        }
    }
    return -1
}

internal fun subtitleTrackMatchesLanguage(track: SubtitleTrack, target: String): Boolean {
    return SubtitleLanguageMatching.trackMatchesLanguage(
        name = track.label,
        language = track.language,
        trackId = track.id,
        target = target,
    )
}

internal fun audioTrackMatchesLanguage(track: AudioTrack, target: String): Boolean {
    return SubtitleLanguageMatching.trackMatchesLanguage(
        name = track.label,
        language = track.language,
        trackId = track.id,
        target = target,
    )
}

internal fun selectedAudioLanguageTarget(track: AudioTrack): String? {
    track.language
        ?.takeIf { it.isNotBlank() && !it.equals("und", ignoreCase = true) }
        ?.let { return it }

    val haystack = listOf(track.label, track.id).joinToString(" ").lowercase()
    return AvailableLanguageOptions.firstOrNull { language ->
        val code = language.code.lowercase()
        val name = SubtitleLanguageMatching.languageCodeToName(language.code)
        SubtitleLanguageMatching.languageCodeAppearsInHaystack(haystack, code) ||
            (name.isNotBlank() && haystack.contains(name))
    }?.code
}

internal fun subtitleTrackMatchesSelectedAudioLanguage(
    track: SubtitleTrack,
    selectedAudioTrack: AudioTrack,
): Boolean {
    selectedAudioLanguageTarget(selectedAudioTrack)?.let { audioLanguage ->
        if (subtitleTrackMatchesLanguage(track, audioLanguage)) return true
    }

    val subtitleLanguageName = track.language
        ?.takeIf { it.isNotBlank() && !it.equals("und", ignoreCase = true) }
        ?.let { SubtitleLanguageMatching.languageCodeToName(it) }
    val audioHaystack = listOfNotNull(
        selectedAudioTrack.label,
        selectedAudioTrack.language,
        selectedAudioTrack.id,
    ).joinToString(" ").lowercase()
    return !subtitleLanguageName.isNullOrBlank() && audioHaystack.contains(subtitleLanguageName)
}

internal fun addonSubtitleIsForced(subtitle: AddonSubtitle): Boolean {
    return inferForcedSubtitleTrack(
        label = listOfNotNull(subtitle.label, subtitle.title, subtitle.display, subtitle.addonName,
            subtitle.url.substringBefore('?').substringAfterLast('/')).joinToString(" "),
        language = subtitle.language,
        trackId = subtitle.id,
    )
}

internal fun preferredAddonSubtitle(
    subtitles: List<AddonSubtitle>,
    target: String,
    forced: Boolean,
): AddonSubtitle? {
    val code = normalizeLanguageCode(target)
    if (code == "pt-br" || code == "pt") {
        var generic: AddonSubtitle? = null
        for (subtitle in subtitles) {
            if (addonSubtitleIsForced(subtitle) != forced) continue
            when (subtitle.portugueseRankFor(code)) {
                0 -> return subtitle
                1 -> if (generic == null) generic = subtitle
            }
        }
        return generic
    }
    return subtitles.firstOrNull {
        addonSubtitleIsForced(it) == forced && (SubtitleLanguageMatching.matchesLanguageCode(it.language, target) ||
            forced && addonSubtitleMatchesLanguage(it, target))
    }
}

internal fun addonSubtitleMatchesLanguage(subtitle: AddonSubtitle, target: String): Boolean {
    val code = normalizeLanguageCode(target)
    if (code == "pt-br" || code == "pt") return subtitle.portugueseRankFor(code) >= 0
    if (SubtitleLanguageMatching.matchesLanguageCode(subtitle.language, target)) return true
    val normalizedTarget = SubtitleLanguageMatching.normalizeLanguageCode(target)
    val targetName = SubtitleLanguageMatching.languageCodeToName(target)
    val haystack = listOfNotNull(subtitle.language, subtitle.id, subtitle.url, subtitle.addonName)
        .joinToString(" ")
        .lowercase()
    return SubtitleLanguageMatching.languageCodeAppearsInHaystack(haystack, normalizedTarget) ||
        (targetName.isNotBlank() && haystack.contains(targetName))
}

internal fun addonSubtitleMatchesSelectedAudioLanguage(
    subtitle: AddonSubtitle,
    selectedAudioTrack: AudioTrack,
): Boolean {
    selectedAudioLanguageTarget(selectedAudioTrack)?.let { audioLanguage ->
        if (addonSubtitleMatchesLanguage(subtitle, audioLanguage)) return true
    }

    val subtitleLanguageName = subtitle.language
        .takeIf { it.isNotBlank() && !it.equals("und", ignoreCase = true) }
        ?.let { SubtitleLanguageMatching.languageCodeToName(it) }
    val audioHaystack = listOfNotNull(
        selectedAudioTrack.label,
        selectedAudioTrack.language,
        selectedAudioTrack.id,
    ).joinToString(" ").lowercase()
    return !subtitleLanguageName.isNullOrBlank() && audioHaystack.contains(subtitleLanguageName)
}

internal fun findLatinoSpanishInGenericEsTracks(
    tracks: List<SubtitleTrack>,
    normalOnly: Boolean = false,
): Int {
    val genericEsIndexes = tracks.indices.filter { index ->
        if (normalOnly && tracks[index].isForced) return@filter false
        val trackLanguage = tracks[index].language ?: return@filter false
        SubtitleLanguageMatching.normalizeLanguageCode(trackLanguage) == "es"
    }
    if (genericEsIndexes.isEmpty()) return -1

    val latinoNonForced = genericEsIndexes.filter { index ->
        !tracks[index].isForced &&
            subtitleHasAnyTag(tracks[index], SubtitleLanguageMatching.LATINO_TAGS) &&
            !subtitleHasAnyTag(tracks[index], SubtitleLanguageMatching.CASTILIAN_TAGS)
    }
    if (latinoNonForced.isNotEmpty()) return latinoNonForced.first()

    return genericEsIndexes.firstOrNull { index ->
        subtitleHasAnyTag(tracks[index], SubtitleLanguageMatching.LATINO_TAGS) &&
            !subtitleHasAnyTag(tracks[index], SubtitleLanguageMatching.CASTILIAN_TAGS)
    } ?: genericEsIndexes.firstOrNull { index ->
        subtitleHasAnyTag(tracks[index], SubtitleLanguageMatching.LATINO_TAGS)
    } ?: -1
}

internal fun breakSpanishSubtitleTie(
    tracks: List<SubtitleTrack>,
    candidateIndexes: List<Int>,
    normalizedTarget: String,
): Int {
    fun hasLatinoTags(index: Int) =
        subtitleHasAnyTag(tracks[index], SubtitleLanguageMatching.LATINO_TAGS)

    fun hasCastilianTags(index: Int) =
        subtitleHasAnyTag(tracks[index], SubtitleLanguageMatching.CASTILIAN_TAGS)

    return if (normalizedTarget == "es-419") {
        candidateIndexes.firstOrNull { hasLatinoTags(it) && !hasCastilianTags(it) }
            ?: candidateIndexes.firstOrNull { hasLatinoTags(it) }
            ?: candidateIndexes.first()
    } else {
        candidateIndexes.firstOrNull { hasCastilianTags(it) && !hasLatinoTags(it) }
            ?: candidateIndexes.firstOrNull { hasCastilianTags(it) }
            ?: candidateIndexes.firstOrNull { !hasLatinoTags(it) }
            ?: candidateIndexes.first()
    }
}

private fun subtitleHasAnyTag(track: SubtitleTrack, tags: List<String>): Boolean {
    return SubtitleLanguageMatching.subtitleHasAnyTag(
        name = track.label,
        language = track.language,
        trackId = track.id,
        tags = tags,
    )
}

internal fun filterAddonSubtitlesForSettings(
    subtitles: List<AddonSubtitle>,
    settings: PlayerSettingsUiState,
): List<AddonSubtitle> {
    if (!settings.subtitleStyle.showOnlyPreferredLanguages) return subtitles

    val targets = preferredSubtitleTargetsForSettings(settings)
    if (targets.isEmpty()) return subtitles

    return subtitles.filter { subtitle ->
        subtitleLanguageKey(subtitle.language) == SubtitleUnknownLanguageKey ||
            targets.any { target ->
                addonSubtitleMatchesLanguage(subtitle, target)
            }
    }
}

internal fun preferredSubtitleTargetsForSettings(settings: PlayerSettingsUiState): List<String> =
    preferredSubtitleTargets(
        preferredSubtitleLanguage = settings.preferredSubtitleLanguage,
        secondaryPreferredSubtitleLanguage = settings.secondaryPreferredSubtitleLanguage,
    )

internal fun preferredSubtitleTargets(
    preferredSubtitleLanguage: String,
    secondaryPreferredSubtitleLanguage: String?,
): List<String> =
    resolvePreferredSubtitleLanguageTargets(
        preferredSubtitleLanguage = preferredSubtitleLanguage,
        secondaryPreferredSubtitleLanguage = secondaryPreferredSubtitleLanguage,
        deviceLanguages = DeviceLanguagePreferences.preferredLanguageCodes(),
    ).filterNot { it == SubtitleLanguageOption.FORCED }

internal fun hasPreferredSubtitleLanguage(
    preferredSubtitleLanguage: String,
    secondaryPreferredSubtitleLanguage: String?,
): Boolean = preferredSubtitleTargets(preferredSubtitleLanguage, secondaryPreferredSubtitleLanguage).isNotEmpty()

// Players report ISO 639-2 tags such as "cze" or "slo"; preferences are stored as ISO 639-1.
internal fun findPreferredAudioTrackIndex(
    tracks: List<AudioTrack>,
    languages: List<String>,
): Int {
    if (languages.isEmpty()) return -1
    val main = tracks.filter { audioRole(it.label) == AudioRole.MAIN }
    for (language in languages) {
        main.mapNotNull { track ->
            track.languageRank(language).takeIf { it >= 0 }?.let { it to track.index }
        }.minByOrNull { it.first }?.let { return it.second }
    }
    // Some files mark the commentary as default even when the requested language is absent.
    if (tracks.any { it.isSelected && audioRole(it.label) != AudioRole.MAIN }) {
        return main.firstOrNull()?.index ?: -1
    }
    return -1
}

internal fun findPersistedAudioTrackIndex(
    tracks: List<AudioTrack>,
    preference: PersistedPlayerTrackPreference,
): Int {
    val targetId = preference.audioTrackId?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
    val targetName = preference.audioName?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
    val savedVariant = portugueseVariant(preference.audioLanguage, targetName, targetId)
    val targetLanguage = savedVariant ?: normalizeLanguageCode(preference.audioLanguage)
        ?.takeUnless { it in listOf("und", "unknown", "unk") }
    // Track IDs are local to a file. Prefer the saved regional variant over a reused ID.
    val variant = SubtitleLanguageMatching.detectTrackLanguageVariant(
        preference.audioLanguage, preference.audioName, preference.audioTrackId,
    )
    val role = audioRole(targetName.orEmpty())
    val matching = tracks.filter {
        (targetLanguage == null || it.languageRank(targetLanguage) >= 0) &&
            (targetName == null && targetLanguage == null || audioRole(it.label) == role)
    }
    val strictCandidates = if (savedVariant != null) {
        matching.filter { portugueseVariant(it.language, it.label, it.id) == savedVariant }
            .ifEmpty { matching.filter { portugueseVariant(it.language, it.label, it.id) == "pt" } }
    } else matching.filter {
        SubtitleLanguageMatching.detectTrackLanguageVariant(it.language, it.label, it.id) == variant
    }.ifEmpty { matching.filter { targetLanguage == null || normalizeLanguageCode(it.language) == targetLanguage } }
    if (targetId != null) {
        strictCandidates.firstOrNull {
            it.id.trim().lowercase() == targetId &&
                (targetName == null || it.label.trim().lowercase().contains(targetName))
        }?.let { return it.index }
    }
    if (targetName != null) {
        strictCandidates.firstOrNull { it.label.trim().lowercase() == targetName }
            ?.let { return it.index }
        strictCandidates.firstOrNull { it.label.trim().lowercase().contains(targetName) }
            ?.let { return it.index }
    }
    if (targetLanguage == null) return -1
    return strictCandidates.firstOrNull()?.index ?: if (savedVariant == null) matching.firstOrNull()?.index ?: -1 else -1
}

internal fun findSeriesAddonSubtitle(
    subtitles: List<AddonSubtitle>,
    preference: PersistedPlayerTrackPreference,
): AddonSubtitle? {
    val language = preference.subtitleLanguage?.takeIf { it.isNotBlank() } ?: return null
    val variant = SubtitleLanguageMatching.detectTrackLanguageVariant(language, preference.subtitleName, null)
    val matching = subtitles.filter {
        // The same ID may be assigned to a different language in the next file.
        it.url != preference.addonSubtitleUrl && languageMatchesPreference(it.language, language) &&
            (preference.subtitleIsForced == null || addonSubtitleIsForced(it) == preference.subtitleIsForced)
    }
    val candidates = matching.filter {
        SubtitleLanguageMatching.detectTrackLanguageVariant(it.language, it.display, null) == variant
    }.ifEmpty { matching.filter { SubtitleLanguageMatching.matchesLanguageCode(it.language, language) } }
    return findPersistedAddonSubtitle(candidates, preference.copy(addonSubtitleUrl = null))
}

internal fun findPersistedAddonSubtitle(
    subtitles: List<AddonSubtitle>,
    preference: PersistedPlayerTrackPreference,
): AddonSubtitle? {
    preference.addonSubtitleUrl?.takeIf { it.isNotBlank() }?.let { url ->
        subtitles.firstOrNull { it.url == url }?.let { return it }
    }
    // URLs usually change between episodes, but an addon may keep its ids stable: when it
    // offers several subtitles in one language, the id tells the one the user picked.
    preference.addonSubtitleId?.takeIf { it.isNotBlank() }?.let { id ->
        subtitles.firstOrNull { subtitle ->
            subtitle.id == id && (
                preference.addonSubtitleAddonName.isNullOrBlank() ||
                    subtitle.addonName.equals(preference.addonSubtitleAddonName, ignoreCase = true)
                )
        }?.let { return it }
    }
    val language = preference.subtitleLanguage?.takeIf { it.isNotBlank() } ?: return null
    val candidates = subtitles.filter { addonSubtitleMatchesLanguage(it, language) }
    val providerCandidates = preference.addonSubtitleAddonName?.takeIf { it.isNotBlank() }?.let { name ->
        candidates.filter { it.addonName.equals(name, ignoreCase = true) }
    }.orEmpty()
    val preferredCandidates = providerCandidates.ifEmpty { candidates }
    return preferredCandidates.firstOrNull {
        it.display.equals(preference.subtitleName, ignoreCase = true)
    } ?: preferredCandidates.firstOrNull()
}

internal fun findPersistedSubtitleTrackIndex(
    tracks: List<SubtitleTrack>,
    preference: PersistedPlayerTrackPreference,
): Int {
    // Older desktop builds saved no forced flag; the name still says it (e.g. "English-FORCED-PGS").
    val wantsForced = preference.subtitleIsForced ?: inferForcedSubtitleTrack(
        label = preference.subtitleName,
        language = preference.subtitleLanguage,
        trackId = null,
    )
    // Track ids are positional (mpv "3"), so the same id can be another track in a later episode.
    val savedLanguage = preference.subtitleLanguage?.takeIf { it.isNotBlank() }
    val savedPt = portugueseVariant(savedLanguage, preference.subtitleName, preference.subtitleTrackId)
    val targetVariant = SubtitleLanguageMatching.detectTrackLanguageVariant(
        savedLanguage, preference.subtitleName, preference.subtitleTrackId,
    )
    fun compatible(track: SubtitleTrack) = when {
        wantsForced -> track.isForced
        preference.subtitleIsForced == false -> !track.isForced
        else -> true
    }
    if (savedPt != null) {
        val ptTarget = if (savedPt == "pt-br") "pt-br" else "pt"
        return tracks.filter(::compatible).mapNotNull { track ->
            val variant = portugueseVariant(track.language, track.label, track.id)
            val rank = if (variant == savedPt) 0 else portugueseRank(variant, ptTarget) + 1
            if (variant == null || rank > 2) null else (rank * 2 + if (track.id == preference.subtitleTrackId) 0 else 1) to track.index
        }.minByOrNull { it.first }?.second ?: -1
    }
    preference.subtitleTrackId?.takeIf { it.isNotBlank() }?.let { trackId ->
        tracks.firstOrNull { track ->
            track.id == trackId &&
                compatible(track) && (savedLanguage == null ||
                    SubtitleLanguageMatching.detectTrackLanguageVariant(track.language, track.label, track.id) == targetVariant)
        }?.let { return it.index }
    }

    val languageCandidates = preference.subtitleLanguage?.takeIf { it.isNotBlank() }?.let { language ->
        tracks.indices.filter { index ->
            SubtitleLanguageMatching.matchesLanguageCode(tracks[index].language, language) ||
                subtitleTrackMatchesLanguage(tracks[index], language)
        }
    }.orEmpty()
    val forcedFiltered = languageCandidates.filter { index -> compatible(tracks[index]) }
    if (forcedFiltered.size == 1) return tracks[forcedFiltered.first()].index
    if (forcedFiltered.size > 1) {
        val variantMatch = forcedFiltered.firstOrNull { index ->
            SubtitleLanguageMatching.detectTrackLanguageVariant(
                language = tracks[index].language,
                name = tracks[index].label,
                trackId = tracks[index].id,
            ) == targetVariant
        }
        return tracks[variantMatch ?: forcedFiltered.first()].index
    }

    preference.subtitleName?.takeIf { it.isNotBlank() }?.let { name ->
        tracks.firstOrNull {
            it.label.equals(name, ignoreCase = true) && compatible(it) &&
                (savedLanguage == null || it.language.isNullOrBlank() || languageMatchesPreference(it.language, savedLanguage))
        }?.let { return it.index }
    }
    return -1
}

internal fun persistedAddonSubtitleUrlForItem(
    preference: PersistedPlayerTrackPreference,
    itemId: String,
): String? {
    if (preference.subtitleType != PersistedSubtitleSelectionType.ADDON) return null
    val currentItemId = itemId.trim().takeIf { it.isNotBlank() } ?: return null
    val storedItemId = preference.addonSubtitleItemId?.trim()?.takeIf { it.isNotBlank() } ?: return null
    if (storedItemId != currentItemId) return null
    return preference.addonSubtitleUrl?.trim()?.takeIf { it.isNotBlank() }
}
