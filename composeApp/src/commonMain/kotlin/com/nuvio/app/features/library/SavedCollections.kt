package com.nuvio.app.features.library

import com.nuvio.app.core.storage.ProfileScopedKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

// References only. A missing title may reappear after the provider finishes synchronizing.
@Serializable
internal data class SavedCollection(val name: String = "", val keys: List<String> = emptyList()) {
    fun toggle(key: String) = copy(keys = if (key in keys) keys - key else keys + key)

    fun move(key: String, delta: Int): SavedCollection {
        val start = keys.indexOf(key)
        if (start < 0 || start + delta !in keys.indices) return this
        return copy(keys = keys.toMutableList().apply { add(start + delta, removeAt(start)) })
    }

    fun resolve(cards: Map<String, SavedCard>) = keys.mapNotNull(cards::get)
}

internal class SavedCollectionStore(
    private val read: (String) -> String?, private val write: (String, String) -> Unit,
) {
    private fun storageKey(profile: Int, source: LibrarySourceMode) =
        ProfileScopedKey.of("apex_lists_${source.name}", profile)

    fun load(profile: Int, source: LibrarySourceMode): List<SavedCollection> {
        val raw = read(storageKey(profile, source)) ?: return emptyList()
        return runCatching { Json.decodeFromString<List<SavedCollection>>(raw) }.getOrDefault(emptyList())
    }

    fun save(profile: Int, source: LibrarySourceMode, collections: List<SavedCollection>) {
        write(storageKey(profile, source), Json.encodeToString(collections))
    }
}

internal var savedCollectionStore = SavedCollectionStore({ null }, { _, _ -> })
