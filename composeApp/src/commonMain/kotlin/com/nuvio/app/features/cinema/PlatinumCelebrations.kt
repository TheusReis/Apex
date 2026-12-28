package com.nuvio.app.features.cinema

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class PlatinumNotice(val profile: Int, val collection: Int, val name: String)

// Owned by CinemaRepository under its account lock. Only a local action can start a celebration.
internal class PlatinumCelebrations {
    private val marks = linkedMapOf<String, Long>()
    private var profile: Int? = null
    private val queue = MutableStateFlow<List<PlatinumNotice>>(emptyList())
    val notices = queue.asStateFlow()

    fun reset() {
        profile = null
        marks.clear()
        queue.value = emptyList()
    }

    fun record(profileId: Int, changes: Map<String, Long>) {
        if (profile != profileId) reset()
        profile = profileId
        marks.putAll(changes)
        while (marks.size > 128) marks.remove(marks.keys.first())
    }

    fun update(
        profileId: Int, history: Map<String, Long>, cache: CinemaCache,
        collections: List<FranchiseProgress>, newIds: Set<Int>,
    ) {
        if (profile != profileId) {
            reset()
            return
        }
        if (queue.value.isNotEmpty()) {
            val active = collections.filter { it.medalRank != null }.mapTo(mutableSetOf()) { it.id }
            queue.value = queue.value.filter { it.collection in active }
        }
        if (marks.isEmpty()) return
        val local = marks.mapNotNull { (id, time) ->
            if (history[id] != time) return@mapNotNull null
            val membership = cache.member(id)
            val movie = membership?.movieId ?: id.toIntOrNull() ?: return@mapNotNull null
            id to (membership?.franchiseId?.takeIf { it < 0 } to movie)
        }.toMap()
        val markedIds = local.values.toSet()
        // Only celebrate a threshold crossed by a local mark. A cache refresh
        // or a history import must not replay the same milestone.
        val consumed = mutableSetOf<Pair<Int?, Int>>()
        val unlocked = collections.filter { item ->
            val show = item.id.takeIf { it < 0 }
            val completion = item.id in newIds && item.platinum?.filmIds?.any { (show to it) in markedIds } == true
            val marked = item.watched.filter { (show to it.id) in markedIds }
            if (marked.isEmpty()) return@filter completion
            marked.forEach { consumed += show to it.id }
            if (completion) return@filter true
            val before = item.copy(watched = item.watched - marked.toSet(), remaining = item.remaining + marked)
            item.medalRank != null && before.medalRank != item.medalRank
        }.map { PlatinumNotice(profileId, it.id, it.name) }
        for ((key, id) in local) if (id in consumed) marks.remove(key)
        queue.value = (queue.value + unlocked).distinctBy { it.collection }
    }

    fun dismiss(notice: PlatinumNotice) {
        queue.value = queue.value - notice
    }

    fun replay(notice: PlatinumNotice) {
        if (profile != notice.profile) reset()
        profile = notice.profile
        if (notice !in queue.value) queue.value = queue.value + notice
    }
}
