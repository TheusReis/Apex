package com.nuvio.app.features.home

import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.features.catalog.CatalogPage
import com.nuvio.app.features.catalog.CatalogTarget
import com.nuvio.app.features.collection.Collection
import com.nuvio.app.features.trakt.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal object ApexHome {
    const val id = "apex-home"
    val feeds = linkedMapOf(
        "apex-for-you-movies" to ApexFeed("recommendations/movies", false, true),
        "apex-for-you-shows" to ApexFeed("recommendations/shows", true, true),
        "apex-movies" to ApexFeed("movies/popular", false),
        "apex-shows" to ApexFeed("shows/popular", true),
        "apex-boxoffice" to ApexFeed("movies/boxoffice", false),
    )
    private val titles = listOf("Filmes recomendados", "Séries recomendadas", "Filmes populares", "Séries populares", "No cinema")

    suspend fun load(fetch: suspend (ApexFeed) -> CatalogPage, publish: (HomeUiState) -> Unit) = coroutineScope {
        val lock = Mutex()
        val sections = mutableMapOf<String, HomeCatalogSection>()
        feeds.entries.forEachIndexed { index, (key, feed) ->
            launch {
                val page = try { fetch(feed) } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
                if (page != null && page.items.isNotEmpty()) lock.withLock {
                    val target = CatalogTarget.CollectionSource(id, key, key, feed.type, feed.paged)
                    sections[key] = HomeCatalogSection(key, titles[index], "Trakt", "Trakt", target,
                        page.items, hasMore = page.nextSkip != null)
                    val rows = feeds.keys.mapNotNull(sections::get)
                    publish(HomeUiState(true, heroItems = rows.first().items.take(6), sections = rows))
                }
            }
        }
    }

    fun settings(rows: List<HomeCatalogSection>, folders: List<Collection>, saved: List<HomeCatalogSettingsItem>): List<HomeCatalogSettingsItem> {
        val catalogs = rows.map { HomeCatalogSettingsItem(it.key, it.title, "Trakt", canReorder = false) }
        val collections = folders.map {
            HomeCatalogSettingsItem("collection_${it.id}", it.title, "Apex", isCollection = true,
                collectionId = it.id, canReorder = false)
        }
        return catalogs + collections + saved
    }
}

@Composable
internal fun rememberApexHome(profile: Int, enabled: Boolean, online: Boolean): HomeUiState {
    if (!enabled) return HomeUiState()
    val auth by TraktAuthRepository.uiState.collectAsStateWithLifecycle()
    var state by remember(profile, auth.username, auth.mode) { mutableStateOf(HomeUiState(isLoading = true)) }
    LaunchedEffect(profile, auth.username, auth.mode, online) {
        if (!online) {
            state = state.copy(isLoading = false)
            return@LaunchedEffect
        }
        while (isActive) {
            ApexHome.load({ ApexTrakt.page(it, 1) }) { state = it }
            state = state.copy(isLoading = false)
            if (state.sections.isNotEmpty()) break
            delay(60_000)
        }
    }
    return state
}
