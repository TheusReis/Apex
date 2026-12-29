package com.nuvio.app.features.streams

import com.nuvio.app.features.player.DeviceLanguagePreferences
import com.nuvio.app.features.player.PlayerSettingsUiState
import com.nuvio.app.features.player.resolvePreferredAudioLanguageTargets
import com.nuvio.app.features.profiles.ProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.TimeSource

// Session-only. Nothing is written to the profile, analytics, or logs.
internal class SourceHistory(private val clock: TimeSource = TimeSource.Monotonic) {
    private data class Result(val profile: Int, val provider: String?, val url: String?,
        val points: Int, val at: kotlin.time.TimeMark)
    private val results = MutableStateFlow<List<Result>>(emptyList())

    fun clear() { results.value = emptyList() }

    fun record(profile: Int, provider: String?, url: String, failed: Boolean, startupMs: Long = 0) {
        if (url.isBlank()) return
        val points = when {
            failed -> -4
            startupMs > 6000 -> 1
            else -> 3
        }
        val result = Result(profile, provider?.takeIf { it.isNotBlank() }, url.takeIf { failed }, points, clock.markNow())
        results.update { previous ->
            previous.filterNot { it.at.elapsedNow().inWholeMinutes >= 30 ||
                it.profile == profile && it.url == url }.takeLast(63) + result
        }
    }

    fun snapshot(profile: Int, languages: List<String>): StreamPreferences {
        val failed = mutableSetOf<String>()
        val scores = mutableMapOf<String, Int>()
        for (result in results.value) {
            if (result.profile != profile) continue
            val age = result.at.elapsedNow().inWholeMinutes
            if (age >= 30) continue
            if (age < 5 && result.url != null) failed.add(result.url)
            val provider = result.provider ?: continue
            scores[provider] = ((scores[provider] ?: 0) + result.points).coerceIn(-8, 6)
        }
        return StreamPreferences(languages, failed, scores)
    }
}

internal val recentSources = SourceHistory()

class StreamPreferences internal constructor(
    internal val languages: List<String>,
    internal val failed: Set<String> = emptySet(),
    internal val scores: Map<String, Int> = emptyMap(),
)

internal fun PlayerSettingsUiState.streamPreferences(
    profile: Int = ProfileRepository.activeProfileId,
    originalLanguage: String? = null,
): StreamPreferences = recentSources.snapshot(profile, resolvePreferredAudioLanguageTargets(
    preferredAudioLanguage, secondaryPreferredAudioLanguage, DeviceLanguagePreferences.preferredLanguageCodes(), originalLanguage,
))

// Sample actual movement of the playback clock, not the seek position or the number of callbacks.
internal class SourceStartSample {
    private var previous: Long? = null
    private var ticks = 0
    private var firstFrame: Long? = null
    private var reported = false

    fun observe(position: Long?, elapsedMs: Long): Long? {
        if (reported) return null
        val last = previous
        previous = position
        if (position == null) {
            ticks = 0
            return null
        }
        if (firstFrame == null) firstFrame = elapsedMs
        ticks = if (last != null && position - last in 1L..5000L) ticks + 1 else 0
        if (ticks < 20) return null
        reported = true
        return firstFrame
    }
}
