package com.nuvio.app.features.details

import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import kotlinx.serialization.Serializable

// Display data only. Playback and episode lists always come from live metadata.
@Serializable
internal data class DetailPreview(
    val title: String, val art: String?, val description: String?,
    val year: String?, val runtime: String?, val rating: String?,
)

internal interface PreviewStore {
    fun write(key: String, preview: DetailPreview)
    suspend fun read(key: String): DetailPreview?
}

internal object DetailPreviews {
    var store: PreviewStore? = null
    var selected: Pair<String, MetaPreview>? = null

    fun key(request: String) =
        listOf(ProfileRepository.activeProfileId, TmdbSettingsRepository.snapshot().language, request).joinToString(":")

    fun select(item: MetaPreview) {
        selected = key(item.type + ":" + item.id) to item
    }

    fun save(request: String, meta: MetaDetails) {
        val target = store ?: return
        val art = (meta.background ?: meta.poster)?.takeIf {
            it.startsWith("https://") && '?' !in it && '@' !in it && '#' !in it
        }
        target.write(key(request), DetailPreview(
            meta.name, art, meta.description?.take(1200), meta.releaseInfo, meta.runtime, meta.imdbRating,
        ))
    }
}
