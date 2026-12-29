package com.nuvio.app.features.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import com.nuvio.app.features.cinema.CinemaReturn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.nuvio.app.controller.ControllerFocusEngine
import com.nuvio.app.core.i18n.localizedSeasonEpisodeCode
import com.nuvio.app.core.ui.ScreenActivityEffect
import com.nuvio.app.features.collection.Collection
import com.nuvio.app.features.collection.CollectionFolder
import com.nuvio.app.features.details.AddonEpisodeAirDate
import com.nuvio.app.features.details.ImdbEpisodeRatingsRepository
import com.nuvio.app.features.details.MetaDetailsRepository
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.tmdb.TmdbPortugueseTitle
import com.nuvio.app.features.tmdb.TmdbHomeTranslation
import com.nuvio.app.features.tmdb.TmdbMetadataService
import com.nuvio.app.features.tmdb.TmdbService
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import com.nuvio.app.features.watchprogress.ContinueWatchingItem
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.collections_folder_empty_items

private val collectionLabelsPt = mapOf(
    "genres" to "Gêneros", "categories" to "Categorias", "collections" to "Coleções",
    "networks" to "Emissoras", "studios" to "Estúdios", "providers" to "Plataformas",
    "streaming services" to "Serviços de streaming", "platforms" to "Plataformas",
    "streaming platforms" to "Plataformas de streaming", "franchises" to "Franquias",
    "decades" to "Décadas", "countries" to "Países", "languages" to "Idiomas",
    "movies" to "Filmes", "tv shows" to "Séries", "shows" to "Séries", "series" to "Séries",
    "popular" to "Populares", "trending" to "Em alta", "top rated" to "Mais bem avaliados",
    "new releases" to "Lançamentos", "recently added" to "Adicionados recentemente",
    "action" to "Ação", "adventure" to "Aventura", "animation" to "Animação",
    "comedy" to "Comédia", "crime" to "Crime", "documentary" to "Documentário",
    "documentaries" to "Documentários", "family" to "Família", "fantasy" to "Fantasia",
    "history" to "História", "horror" to "Terror", "music" to "Música",
    "mystery" to "Mistério", "science fiction" to "Ficção científica", "sci-fi" to "Ficção científica",
    "thriller" to "Suspense", "war" to "Guerra", "western" to "Faroeste", "kids" to "Infantil",
    "cartoons" to "Desenhos", "tv movie" to "Filme para TV", "soap" to "Novela",
    "action & adventure" to "Ação e aventura", "sci-fi & fantasy" to "Ficção científica e fantasia",
    "war & politics" to "Guerra e política", "news" to "Notícias", "talk" to "Programa de entrevistas",
)

internal fun portugueseCollectionLabel(label: String): String {
    collectionLabelsPt[label.trim().lowercase()]?.let { return it }
    val separator = listOf(" - ", " · ", " • ", " | ").firstOrNull { it in label } ?: return label
    return label.split(separator).joinToString(separator) { collectionLabelsPt[it.lowercase()] ?: it }
}

internal fun Collection.portugueseHomeLabels() = copy(
    title = portugueseCollectionLabel(title),
    folders = folders.map { folder ->
        val translated = portugueseCollectionLabel(folder.title)
        folder.copy(
            title = translated,
            titleLogoUrl = folder.titleLogoUrl.takeIf { translated == folder.title },
            sources = folder.sources.map { source ->
                source.copy(title = source.title?.let(::portugueseCollectionLabel))
            },
        )
    },
)

internal fun CollectionFolder.tvCollectionHero(collection: Collection): MetaPreview {
    val titles = resolvedSources.mapNotNull { it.title?.trim()?.takeIf(String::isNotEmpty) }
        .distinct().filterNot { it.equals(title, ignoreCase = true) }.take(5)
    return MetaPreview(
        id = "folder_${collection.id}_$id",
        type = "collection",
        name = title,
        banner = listOf(heroBackdropUrl, coverImageUrl, collection.backdropImageUrl, focusGifUrl)
            .firstOrNull { !it.isNullOrBlank() },
        logo = titleLogoUrl?.takeIf { it.isNotBlank() },
        genres = listOf(collection.title, title).distinct(),
        description = titles.joinToString("  •  ").ifBlank { null },
    )
}

internal data class TvHeroInfo(
    val preview: MetaPreview,
    val cast: String? = preview.previewCast.mapNotNull { it.heroText() }.take(3).joinToString(", ").ifBlank { null },
    val awards: String? = preview.previewAwards.heroText(),
    val episodeLabel: String? = null,
    val episodeImdbRating: Double? = null,
    val episodeKey: String? = null,
    val foregroundReady: Boolean = true,
)

private fun String?.heroText() = this?.trim()?.takeUnless {
    it.isEmpty() || it.equals("N/A", true) || it.equals("null", true)
}

internal fun MetaPreview.withHeroDetails(meta: com.nuvio.app.features.details.MetaDetails): TvHeroInfo {
    if (type !in setOf("movie", "series")) return TvHeroInfo(this)
    val names = meta.cast.asSequence().mapNotNull { it.name.heroText() }
        .distinctBy { it.lowercase() }.take(3).joinToString(", ")
    return TvHeroInfo(
        preview = copy(
            banner = banner.heroText() ?: meta.background.heroText(),
            poster = poster.heroText() ?: meta.poster.heroText(),
            logo = logo.heroText() ?: meta.logo.heroText(),
            description = description.heroText() ?: meta.description.heroText(),
            genres = genres.ifEmpty { meta.genres },
            runtime = runtime.heroText() ?: meta.runtime.heroText(),
            releaseInfo = releaseInfo.heroText() ?: meta.releaseInfo.heroText(),
            imdbRating = imdbRating.heroText() ?: meta.imdbRating.heroText(),
            ageRating = ageRating.heroText() ?: meta.ageRating.heroText(),
        ),
        cast = names.ifBlank { TvHeroInfo(this).cast },
        awards = meta.awards.heroText() ?: previewAwards.heroText(),
    )
}

internal class TvHeroCache {
    private val entries = linkedMapOf<String, MetaDetails>()
    operator fun get(item: MetaPreview) = entries[item.stableKey()]
    fun put(item: MetaPreview, meta: MetaDetails) {
        entries.remove(item.stableKey())
        // Don't keep episode lists, trailers or stream URLs in the catalog cache.
        entries[item.stableKey()] = MetaDetails(item.id, item.type, item.name, poster = meta.poster,
            background = meta.background, logo = meta.logo, description = meta.description,
            runtime = meta.runtime, releaseInfo = meta.releaseInfo, imdbRating = meta.imdbRating,
            ageRating = meta.ageRating, genres = meta.genres, cast = meta.cast.take(6), awards = meta.awards)
        if (entries.size > 32) entries.remove(entries.keys.first())
    }
}

@Composable
internal fun PrefetchTvHomeHeroes(
    watching: List<ContinueWatchingItem>,
    catalog: List<MetaPreview>,
    profile: Int,
) {
    val context = LocalPlatformContext.current
    val settings by TmdbSettingsRepository.uiState.collectAsState()
    val portuguese = Locale.current.language == "pt"
    ScreenActivityEffect(watching, catalog, profile, settings.apiKey, portuguese, context) { active ->
        if (!active) return@ScreenActivityEffect
        delay(300)
        val loader = SingletonImageLoader.get(context)
        val targets = watching.take(4).map {
            MetaPreview(id = it.parentMetaId, type = it.parentMetaType, name = it.title,
                banner = it.background ?: it.rawBackgroundUrl, logo = it.logo, poster = it.poster) to it
        } + catalog.take(4).map { it to null }
        for (batch in targets.filter { it.first.type in setOf("movie", "series") }
            .distinctBy { (item, episode) -> item.stableKey() to episode?.videoId }.chunked(2)) {
            coroutineScope {
                for ((item, episode) in batch) launch {
                    withTimeoutOrNull(2_500) {
                        val imdbId = MetaDetailsRepository.peek(item.type, item.id)?.imdbId
                        val tmdbId = if (TmdbSettingsRepository.effectiveApiKey().isBlank()) null else TmdbService.ensureTmdbId(item.id, item.type, imdbId)?.let { "tmdb:$it" }
                        val season = episode?.seasonNumber
                        val number = episode?.episodeNumber
                        coroutineScope {
                            launch {
                                val title = tmdbId?.let { TmdbMetadataService.fetchPortugueseTitle(it, item.type, null) }
                                val logo = if (portuguese && title != null) title.localizedLogo(item.logo) else item.logo
                                if (logo != null) loader.execute(ImageRequest.Builder(context).data(logo).build())
                            }
                            if (tmdbId != null && portuguese) launch {
                                TmdbMetadataService.fetchPortugueseHomeTranslation(tmdbId, item.type, season, number)
                            }
                            if (tmdbId != null && season != null && number != null && (episode?.durationMs ?: 0L) <= 0L) launch {
                                TmdbMetadataService.fetchHomeEpisodeRuntime(tmdbId, null, season, number)
                            }
                            val ratingsId = imdbId ?: item.id.substringBefore(':').takeIf { it.startsWith("tt") }
                            if (ratingsId != null && season != null && number != null) launch {
                                ImdbEpisodeRatingsRepository.getEpisodeRatings(
                                    ratingsId, tmdbId = null,
                                    addonEpisodes = listOf(AddonEpisodeAirDate(season, number, episode?.released)),
                                )
                            }
                            (item.banner ?: item.landscapePoster ?: item.poster)?.let { backdrop ->
                                launch { loader.execute(ImageRequest.Builder(context).data(backdrop).size(1280).build()) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun rememberTvHero(
    item: MetaPreview,
    profile: Int,
    inCollection: Boolean,
    continuing: ContinueWatchingItem?,
    next: () -> MetaPreview?,
): TvHeroInfo {
    val cache = remember(profile) { TvHeroCache() }
    val isMedia = item.type in setOf("movie", "series")
    val neighbor by rememberUpdatedState(next)
    var info by remember(item, profile) {
        mutableStateOf(cache[item]?.let { item.withHeroDetails(it) } ?: TvHeroInfo(item))
    }
    var baseReady by remember(item, profile) { mutableStateOf(!isMedia || cache[item] != null) }
    LaunchedEffect(item, profile) {
        if (!baseReady) delay(400)
        baseReady = true
    }
    DisposableEffect(profile) { onDispose { MetaDetailsRepository.stopHeroPreload() } }
    ScreenActivityEffect(item, profile, inCollection) { active ->
        if (!active) MetaDetailsRepository.stopHeroPreload()
        if (!active || item.type !in setOf("movie", "series")) return@ScreenActivityEffect
        fun applyDetails(meta: MetaDetails) {
            cache.put(item, meta)
            info = item.withHeroDetails(meta)
            baseReady = true
        }
        val saved = MetaDetailsRepository.peek(item.type, item.id) ?: cache[item]
        if (saved != null) {
            applyDetails(saved)
            return@ScreenActivityEffect
        }
        delay(55)
        if (inCollection && (item.logo.isNullOrBlank() || item.banner.isNullOrBlank() || item.description.isNullOrBlank())) {
            MetaDetailsRepository.fetch(item.type, item.id)?.let(::applyDetails)
        } else {
            MetaDetailsRepository.warmDetails(item.type, item.id, ::applyDetails)
        }
    }
    ScreenActivityEffect(item, profile, inCollection) { active ->
        if (!active || item.type !in setOf("movie", "series")) return@ScreenActivityEffect
        delay(260)
        val candidate = neighbor() ?: return@ScreenActivityEffect
        if (cache[candidate] != null || candidate.stableKey() == item.stableKey()) return@ScreenActivityEffect
        val meta = MetaDetailsRepository.peek(candidate.type, candidate.id)
            ?: MetaDetailsRepository.preloadHero(candidate.type, candidate.id) ?: return@ScreenActivityEffect
        cache.put(candidate, meta)
    }
    val season = continuing?.seasonNumber
    val episode = continuing?.episodeNumber
    val episodeCode = localizedSeasonEpisodeCode(season, episode)
    val hasEpisodeTranslation = season != null && episode != null && item.type == "series"
    val portuguese = Locale.current.language == "pt" && isMedia
    val settings by TmdbSettingsRepository.uiState.collectAsState()
    val imdbId = MetaDetailsRepository.peek(item.type, item.id)?.imdbId
    var facts by remember(item.id, item.type, profile, settings.apiKey) { mutableStateOf<TmdbPortugueseTitle?>(null) }
    var titleLookupFinished by remember(item.id, item.type, profile, settings.apiKey) { mutableStateOf(false) }
    ScreenActivityEffect(item.id, item.type, profile, settings.apiKey, imdbId) { active ->
        if (!active || item.type !in setOf("movie", "series") || facts != null) return@ScreenActivityEffect
        facts = withTimeoutOrNull(1_500) { TmdbMetadataService.fetchPortugueseTitle(item.id, item.type, imdbId) }
        titleLookupFinished = true
    }
    val watchedMinutes = continuing?.durationMs?.div(60_000L)?.toInt()?.takeIf { it > 0 }
    var episodeMinutes by remember(item.id, profile, season, episode, settings.apiKey) { mutableStateOf<Int?>(null) }
    var episodeRuntimeReady by remember(item.id, profile, season, episode, settings.apiKey, imdbId) { mutableStateOf(false) }
    ScreenActivityEffect(item.id, profile, season, episode, watchedMinutes, settings.apiKey, imdbId) { active ->
        if (!active || item.type != "series" || season == null || episode == null || watchedMinutes != null) {
            return@ScreenActivityEffect
        }
        episodeMinutes = withTimeoutOrNull(1_500) {
            TmdbMetadataService.fetchHomeEpisodeRuntime(item.id, imdbId, season, episode)
        }
        episodeRuntimeReady = true
    }
    val ratingsId = imdbId ?: item.id.substringBefore(':').takeIf { it.startsWith("tt") }
    var episodeImdbRating by remember(ratingsId, profile, season, episode) { mutableStateOf<Double?>(null) }
    var episodeRatingReady by remember(ratingsId, profile, season, episode) { mutableStateOf(false) }
    ScreenActivityEffect(ratingsId, profile, season, episode, continuing?.released) { active ->
        if (!active || ratingsId == null || season == null || episode == null || episodeImdbRating != null) {
            return@ScreenActivityEffect
        }
        val addonEpisodes = MetaDetailsRepository.peek(item.type, item.id)?.videos.orEmpty()
            .map { AddonEpisodeAirDate(it.season, it.episode, it.released) }
            .ifEmpty { listOf(AddonEpisodeAirDate(season, episode, continuing?.released)) }
        episodeImdbRating = withTimeoutOrNull(950) {
            ImdbEpisodeRatingsRepository.getEpisodeRatings(ratingsId, tmdbId = null, addonEpisodes = addonEpisodes)[season to episode]
        }
        episodeRatingReady = true
    }
    var translation by remember(item.id, item.type, profile, season, episode, portuguese, settings.apiKey) {
        mutableStateOf<TmdbHomeTranslation?>(null)
    }
    var translationReady by remember(item.id, item.type, profile, season, episode, portuguese, settings.apiKey, imdbId) {
        mutableStateOf(false)
    }
    ScreenActivityEffect(item.id, item.type, profile, season, episode, portuguese, settings.apiKey, imdbId) { active ->
        if (!active || !portuguese || translation != null) return@ScreenActivityEffect
        translation = withTimeoutOrNull(1_500) {
            TmdbMetadataService.fetchPortugueseHomeTranslation(
                id = item.id,
                type = item.type,
                season = season,
                episode = episode,
                fallbackImdbId = imdbId,
            ) ?: if (!hasEpisodeTranslation && TmdbSettingsRepository.effectiveApiKey().isBlank()) {
                delay(200)
                com.nuvio.app.features.trakt.ApexTrakt.client.portuguese(item.type, item.id)
            } else null
        }
        translationReady = true
    }
    val localized = translation
    val portugueseTitle = facts.takeIf { portuguese }
    return info.copy(
        preview = info.preview.copy(
            name = portugueseTitle?.name ?: localized?.title?.takeUnless { hasEpisodeTranslation } ?: info.preview.name,
            logo = if (portugueseTitle != null) portugueseTitle.localizedLogo(info.preview.logo) else info.preview.logo,
            description = if (portuguese) localized?.overview ?: portugueseTitle?.overview?.takeUnless { hasEpisodeTranslation } ?: info.preview.description
                else info.preview.description,
            ageRating = facts?.certification ?: info.preview.ageRating,
            runtime = if (hasEpisodeTranslation) (watchedMinutes ?: episodeMinutes)?.toString()
                else (watchedMinutes ?: facts?.runtimeMinutes)?.toString() ?: info.preview.runtime,
            genres = if (portuguese) facts?.genres.orEmpty().ifEmpty { info.preview.genres.map { portugueseCollectionLabel(it.replace('-', ' ')) } } else info.preview.genres,
        ),
        episodeLabel = if (portuguese) {
            listOfNotNull(episodeCode, localized?.title?.takeIf { hasEpisodeTranslation })
                .joinToString(" · ").ifEmpty { null }
        } else continuing?.subtitle?.takeIf { episodeCode != null },
        episodeImdbRating = episodeImdbRating,
        episodeKey = continuing?.videoId,
        foregroundReady = baseReady && (!isMedia || titleLookupFinished) &&
            (!portuguese || translationReady || localized != null) &&
            (!hasEpisodeTranslation || watchedMinutes != null || episodeRuntimeReady || episodeMinutes != null) &&
            (ratingsId == null || !hasEpisodeTranslation || episodeRatingReady),
    )
}

@Composable
internal fun TvCollectionLabel(name: String, modifier: Modifier, onExit: () -> Unit) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CinemaReturn(onBack = onExit, id = "home_folder_back")
        Text(
            text = name,
            color = Color.White,
            style = MaterialTheme.typography.titleMedium.copy(
                shadow = androidx.compose.ui.graphics.Shadow(Color.Black, blurRadius = 5f),
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun CollectionRowStatus(loading: Boolean, inset: Dp) {
    Box(Modifier.fillMaxWidth().padding(horizontal = inset, vertical = 24.dp), contentAlignment = Alignment.Center) {
        if (loading) CircularProgressIndicator()
        else Text(stringResource(Res.string.collections_folder_empty_items))
    }
}

@Composable
internal fun Modifier.collectionMotion(folderId: String?): Modifier {
    val expansion = remember { Animatable(1f) }
    LaunchedEffect(folderId) {
        if (folderId != null) {
            expansion.snapTo(0f)
            expansion.animateTo(1f, tween(210))
        }
    }
    return graphicsLayer {
        alpha = expansion.value
        translationY = (1f - expansion.value) * 22.dp.toPx()
    }
}

internal suspend fun restoreCollectionFocus(id: String?) {
    // Wait for the lazy row to be laid out and its controller nodes to register.
    repeat(12) {
        withFrameNanos { }
        if (id != null && ControllerFocusEngine.requestFocus(id, triggerScroll = false)) return
        if (id == null && ControllerFocusEngine.ensureValidFocus()) return
    }
    ControllerFocusEngine.ensureValidFocus()
}
