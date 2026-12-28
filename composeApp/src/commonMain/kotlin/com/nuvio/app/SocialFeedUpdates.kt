package com.nuvio.app

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.json.*
import kotlin.time.TimeMark
import kotlin.time.TimeSource

// Per page, account and local profile. Only server-issued versions are echoed to presence.
internal class SocialFeedUpdates {
    private val revisions = mutableMapOf<String, String>()
    private val timestamps = mutableMapOf<String, TimeMark>()
    private var generation = 0

    fun reset() {
        generation++
        revisions.clear()
        timestamps.clear()
    }

    fun hints() = buildJsonObject { revisions.forEach { (slug, revision) -> put(slug, revision) } }

    fun changed(sent: JsonObject, response: JsonObject): List<String> =
        (response["feedChanged"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            .distinct().filter { it in revisions && sent.str(it) == revisions[it] }

    suspend fun refresh(
        slugs: List<String>, number: Int, profile: Int, user: String,
        fetch: suspend (JsonObject) -> JsonObject = { payload ->
            SocialSync.call("feed_events", profile, user) { payload.forEach { (k, v) -> put(k, v) } }
        },
        publish: (String, String, List<SocialEvent>) -> Unit,
    ): Boolean {
        if (slugs.isEmpty()) return true
        val started = generation
        val known = buildJsonObject {
            for (slug in slugs) {
                // Recompute periodically even without activity (catalog changes, 30-day cutoff).
                if ((timestamps[slug]?.elapsedNow()?.inWholeMinutes ?: 15) < 15) {
                    revisions[slug]?.let { put(slug, it) }
                }
            }
        }
        val results = try {
            fetch(buildJsonObject {
                put("slugs", buildJsonArray { slugs.forEach { add(it) } })
                put("page", number)
                put("revisions", known)
            }).obj("results")
        } catch (e: CancellationException) { throw e }
        catch (_: SocialAccessDenied) {
            if (started == generation) {
                reset()
                slugs.forEach { publish(it, "medals", emptyList()) }
            }
            return false
        } catch (_: Exception) { return false }
        currentCoroutineContext().ensureActive()
        if (started != generation) return false
        var complete = true
        for (slug in slugs) {
            val row = results.obj(slug)
            val version = row.str("revision")
            if (row.str("same") == "true" && version.isNotEmpty() && version == known.str(slug)) continue
            if (row["events"] !is JsonArray) {
                complete = false
                continue
            }
            val events = row.roomRows("events").map {
                SocialEvent(slug, it.str("happened"), "Conquista", it.str("name"), it.str("collection"),
                    "medal", socialRank(it.str("rank")), medalLevel = it.str("rank").toIntOrNull())
            }
            publish(slug, "medals", events)
            if (version.isBlank()) revisions.remove(slug) else revisions[slug] = version
            timestamps[slug] = TimeSource.Monotonic.markNow()
        }
        return complete
    }
}
