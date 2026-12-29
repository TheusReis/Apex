package com.nuvio.app.features.discordrpc

import com.nuvio.app.ApexName
import com.nuvio.app.isWindows

import co.touchlab.kermit.Logger
import com.nuvio.app.core.ui.AppPresenceState
import com.nuvio.app.core.ui.PresenceMedia
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.ensureActive
import com.nuvio.app.core.ui.PresenceSnapshot
import com.nuvio.app.features.settings.DiscordRichPresenceRepository
import com.nuvio.app.features.settings.AppLanguage
import com.nuvio.app.features.settings.ThemeSettingsRepository
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

internal class DiscordDisconnected : Exception()

// Publishes each distinct presence update. Throws DiscordDisconnected when the connection drops.
internal data class PresenceTranslation(val title: String?, val episode: String? = null)

private suspend fun translatePresence(media: PresenceMedia): PresenceTranslation {
    val imdb = com.nuvio.app.features.details.MetaDetailsRepository.peek(media.type, media.id)?.imdbId
    val service = com.nuvio.app.features.tmdb.TmdbMetadataService
    val title = kotlinx.coroutines.withTimeoutOrNull(3000L) {
        service.fetchPortugueseTitle(media.id, media.type, imdb)?.name
    }
    val episode = if (media.season == null || media.episode == null) null else
        kotlinx.coroutines.withTimeoutOrNull(2000L) {
            service.fetchPortugueseHomeTranslation(media.id, media.type, media.season, media.episode, imdb)?.title
        }
    return PresenceTranslation(title, episode)
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
internal fun localizedActivities(
    snapshots: Flow<PresenceSnapshot?>,
    languages: Flow<AppLanguage>,
    translate: suspend (PresenceMedia) -> PresenceTranslation = ::translatePresence,
) = combine(snapshots, languages) { snapshot, language -> snapshot to presenceStrings(language) }
    .mapLatest { (snapshot, strings) ->
        val media = when (snapshot) {
            is PresenceSnapshot.Details -> snapshot.media
            is PresenceSnapshot.Player -> snapshot.media
            else -> null
        }
        val portuguese = strings == presenceStrings(AppLanguage.PORTUGUESE_BRAZIL) ||
            strings == presenceStrings(AppLanguage.PORTUGUESE)
        val localized = if (portuguese && media != null && media.id.isNotBlank() &&
            media.type in setOf("movie", "series", "tv")) {
            try {
                translate(media)
            } catch (e: Exception) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                null
            }
        } else null
        val name = localized?.title?.takeIf { it.isNotBlank() }
        val episode = localized?.episode?.takeIf { it.isNotBlank() }
        val display = when (snapshot) {
            is PresenceSnapshot.Details -> snapshot.copy(title = name ?: snapshot.title)
            is PresenceSnapshot.Player -> snapshot.copy(
                title = name ?: snapshot.title,
                episodeLabel = if (episode != null && media?.season != null && media.episode != null)
                    "S${media.season}E${media.episode} - $episode" else snapshot.episodeLabel,
            )
            else -> snapshot
        }
        display?.toDiscordActivity(strings) ?: idleActivity(strings)
    }

internal suspend fun DiscordIpcClient.publishPresence(
    activities: Flow<DiscordActivity>,
    onPublished: (DiscordActivity) -> Unit,
) {
    var last: DiscordActivity? = null
    activities.collect { activity ->
        if (activity == last) return@collect
        val result = publishActivity(activity)
        if (result == SetActivityResult.Disconnected) throw DiscordDisconnected()
        // Remember it even when refused, so the same payload is not re-sent on every update.
        last = activity
        onPublished(activity)
    }
}

private const val ReconnectDelayMs = 15_000L

// Discord activity type: 0 = Playing, 2 = Listening, 3 = Watching, 5 = Competing.
private const val WatchingActivityType = 3
private val presenceBrand = if (isWindows) ApexName else null
private const val ApexApplicationId = "1586848629610774623"

internal fun discordApplicationId(apex: Boolean): String =
    if (apex) ApexApplicationId else DiscordConfig.CLIENT_ID

internal object DiscordPresenceManager {
    private val log = Logger.withTag("DiscordPresenceManager")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val clientId = discordApplicationId(isWindows)
    private val client = DiscordIpcClient(clientId)
    private var syncJob: Job? = null
    private var lastActivity: DiscordActivity? = null

    fun start() {
        if (clientId.isBlank()) return
        DiscordRichPresenceRepository.ensureLoaded()
        scope.launch {
            DiscordRichPresenceRepository.enabled.collectLatest { enabled ->
                if (enabled) startSync() else stopSync()
            }
        }
    }

    fun shutdown() {
        runBlocking { stopSync() }
    }

    private suspend fun startSync() {
        syncJob?.cancel()
        syncJob = scope.launch {
            while (isActive) {
                val connected = client.connect()
                if (connected) {
                    lastActivity = null
                    try {
                        val activities = localizedActivities(AppPresenceState.current, ThemeSettingsRepository.selectedAppLanguage)
                        client.publishPresence(activities) { lastActivity = it }
                    } catch (e: DiscordDisconnected) {
                        log.d { "Discord IPC disconnected, retrying" }
                    }
                }
                delay(ReconnectDelayMs)
            }
        }
    }

    private suspend fun stopSync() {
        syncJob?.cancel()
        syncJob = null
        if (lastActivity != null) client.setActivity(null)
        delay(300L)
        lastActivity = null
        client.disconnect()
    }
}

private fun idleActivity(strings: PresenceStrings) = DiscordActivity(
    type = WatchingActivityType,
    name = presenceBrand,
    details = "${strings.browsing} ${presenceBrand ?: "Nuvio"}",
)

private fun String.toDiscordEpisodeLabel(strings: PresenceStrings): String {
    val match = Regex("""S(\d+)E(\d+)(?:\s*-\s*(.*))?""").matchEntire(trim())
        ?: return this
    val season = match.groupValues[1]
    val episode = match.groupValues[2]
    val title = match.groupValues.getOrNull(3).orEmpty().trim()
    val label = strings.episodeLabel(season, episode)
    return if (title.isBlank()) label else "$label: $title"
}


// Discord refuses the whole activity (evt=ERROR) when a text field is outside 2..128 characters
// or an image key/URL is longer than 300 characters (SET_ACTIVITY schema of discord/embedded-app-sdk).
private const val MaxActivityTextLength = 128
private const val MaxActivityImageLength = 300

internal fun String?.toDiscordActivityText(maxLength: Int = MaxActivityTextLength): String? {
    val text = this?.trim().orEmpty()
    if (text.isEmpty()) return null
    val clamped = if (text.length > maxLength) {
        // Cut on a code point boundary: a split surrogate pair would be sent as "?".
        val cut = text.take(maxLength - 1).let { if (it.last().isHighSurrogate()) it.dropLast(1) else it }
        cut.trimEnd() + "…"
    } else {
        text
    }
    return clamped.padEnd(2)
}

internal fun String?.toDiscordActivityImage(): String? =
    this?.trim()?.takeIf { url ->
        url.length <= MaxActivityImageLength &&
            (url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true))
    }

// Fallback for an activity Discord refused: drops the fields clients disagree on (custom name, artwork).
private fun DiscordActivity.withoutOptionalFields(): DiscordActivity = copy(name = null, assets = null)

// Keeps the presence in step with the app: when Discord refuses the activity, retry once with only the plain text fields.
internal suspend fun DiscordIpcClient.publishActivity(activity: DiscordActivity): SetActivityResult {
    val result = setActivity(activity)
    if (result != SetActivityResult.Rejected) return result
    return setActivity(activity.withoutOptionalFields())
}

internal fun PresenceSnapshot.toDiscordActivity(strings: PresenceStrings = presenceStrings(AppLanguage.ENGLISH)): DiscordActivity = when (this) {
    is PresenceSnapshot.Tab -> DiscordActivity(type = WatchingActivityType, name = presenceBrand, details = strings.tab(tab))
    is PresenceSnapshot.Details -> DiscordActivity(type = WatchingActivityType, name = presenceBrand, details = "${strings.viewing} $title".toDiscordActivityText())
    is PresenceSnapshot.Player -> {
        val episode = episodeLabel?.toDiscordEpisodeLabel(strings)
        val displayTitle = title.toDiscordActivityText()
        // Discord expects Unix timestamps in seconds, not milliseconds.
        val startSecs = (System.currentTimeMillis() - positionMs) / 1_000L
        DiscordActivity(
            type = WatchingActivityType,
            name = presenceBrand ?: displayTitle,
            details = displayTitle, // Always keep the title here as a fallback for clients that ignore `name`.
            state = if (isPlaying) {
                episode.toDiscordActivityText()
            } else {
                // Shorten the episode first so a long label cannot cut the suffix and look like playback.
                val suffix = " • ${strings.paused}"
                episode.toDiscordActivityText(MaxActivityTextLength - suffix.length)
                    ?.let { "${it.trimEnd()}$suffix" } ?: strings.paused
            },
            timestamps = if (isPlaying) {
                // start + end -> Discord renders a live progress bar with time remaining.
                DiscordActivityTimestamps(
                    start = startSecs,
                    end = if (durationMs > 0L) startSecs + durationMs / 1_000L else null,
                )
            } else {
                null
            },
            assets = posterUrl.toDiscordActivityImage()?.let { DiscordActivityAssets(largeImage = it, largeText = displayTitle) },
        )
    }
}
