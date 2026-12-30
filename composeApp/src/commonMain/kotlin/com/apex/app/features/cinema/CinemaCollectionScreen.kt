package com.apex.app.features.cinema

import com.apex.app.gapsFor
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import com.apex.app.ProfileAction
import com.apex.app.ProfileActionBackground
import com.apex.app.htpcText
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.CancellationException
import com.apex.app.features.tmdb.TmdbDetailText
import com.apex.app.features.tmdb.TmdbMetadataService
import androidx.compose.ui.text.intl.Locale
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apex.app.controller.ControllerFocusEngine
import com.apex.app.controller.ProvideControllerRowLazyListState
import com.apex.app.controller.controllerFocusable
import com.apex.app.core.ui.ApexScreen
import com.apex.app.core.ui.apexDesktopDragScroll
import com.apex.app.core.ui.desktopPageHorizontalPaddingForWidth
import com.apex.app.core.ui.apex
import com.apex.app.features.profiles.ProfileRepository
import com.apex.app.features.details.components.SeasonTabs
import com.apex.app.features.tmdb.TmdbSettingsRepository
import com.apex.app.navigation.CinemaCollectionRoute
import apex.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
internal fun CinemaCollectionScreen(route: CinemaCollectionRoute, onBack: () -> Unit, onFilm: (CinemaFilm, CinemaSeries?) -> Unit) {
    val state = com.apex.app.cinemaAchievementState()
    val usable = com.apex.app.LocalDesktopTvMode.current?.enabled == true
    val profile by ProfileRepository.state.collectAsStateWithLifecycle()
    val settings by TmdbSettingsRepository.uiState.collectAsStateWithLifecycle()
    val active = profile.activeProfile?.profileIndex ?: ProfileRepository.activeProfileId
    val catalogEnabled = usable || settings.enabled && settings.useCollections
    val available = catalogEnabled && route.profileId == active
    val current = state.takeIf { available && it.profileId == active }
    val collection = current?.collections?.find { it.id == route.collectionId }
    if (collection != null) {
        val series = collection.series
        val portuguese = Locale.current.language == "pt"
        val seasons = remember(collection) {
            if (series == null) emptyList() else (collection.watched + collection.remaining + collection.alternateEpisodes)
                .map { episodeSeason(it.id) }.distinct()
        }
        var translation by remember(series, portuguese, settings.apiKey) { mutableStateOf<TmdbDetailText?>(null) }
        LaunchedEffect(series, portuguese, seasons, settings.apiKey) {
            if (series != null && portuguese) {
                translation = try {
                    withTimeoutOrNull(8_000) {
                        TmdbMetadataService.fetchPortugueseDetailText(series.id, "series",
                            series.id.takeIf { it.startsWith("tt") }, seasons)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
            }
        }
        val displayed = remember(collection, translation) { collection.withEpisodeTitles(translation) }
        val settingsState by remember {
            com.apex.app.features.player.PlayerSettingsRepository.ensureLoaded()
            com.apex.app.features.player.PlayerSettingsRepository.uiState
        }.collectAsStateWithLifecycle()
        val primary = collection.remaining.firstOrNull() ?: collection.watched.minByOrNull { it.releaseDate.orEmpty() }
        LaunchedEffect(active, series, primary, settingsState.streamAutoPlayMode) {
            if (primary == null || settingsState.streamAutoPlayMode != com.apex.app.features.streams.StreamAutoPlayMode.SMART_QUALITY) return@LaunchedEffect
            kotlinx.coroutines.delay(400)
            val request = resolveCollectionTarget(primary, series)
            com.apex.app.features.streams.StreamsRepository.prefetch(
                active, request.type, request.video, request.season, request.number,
            )
        }
        CinemaCollectionContent(displayed, onBack) { onFilm(it, series) }
    } else {
        val message = when {
            !catalogEnabled -> Res.string.cinema_disabled
            !available -> Res.string.cinema_missing
            current == null || current.discovering -> Res.string.cinema_sync
            current.pendingRetry -> Res.string.cinema_retry
            else -> Res.string.cinema_missing
        }
        ApexScreen {
            item { CinemaReturn(onBack, "collection_back") }
            item { Text(stringResource(message), color = MaterialTheme.apex.colors.textPrimary) }
        }
    }
}

internal val ice = Color(0xFFC6EAFF)

internal fun FranchiseProgress.withEpisodeTitles(text: TmdbDetailText?): FranchiseProgress {
    if (series == null) return this
    fun localize(film: CinemaFilm): CinemaFilm {
        val key = episodeSeason(film.id) to episodeNumber(film.id)
        val title = text?.episodes?.get(key)?.title?.takeIf { it.isNotBlank() }
            ?: film.title.removePrefix("T${key.first} · E${key.second}  ")
        return film.copy(title = title)
    }
    return copy(name = text?.title?.name ?: name, watched = watched.map(::localize),
        remaining = remaining.map(::localize), alternateEpisodes = alternateEpisodes.map(::localize))
}

@Composable
internal fun CinemaCollectionContent(item: FranchiseProgress, onBack: () -> Unit, onFilm: (CinemaFilm) -> Unit) {
    val counted = remember(item) { (item.watched + item.remaining).sortedBy { it.releaseDate } }
    val films = remember(item) { counted + item.alternateEpisodes }
    val seasons = remember(films, item.series) {
        if (item.series == null) emptyMap() else films.sortedByDescending { it.id }
            .groupBy { episodeSeason(it.id) }
    }
    val seasonNumbers = remember(seasons) { seasons.keys.sorted() }
    var selectedSeason by rememberSaveable(item.id) { mutableIntStateOf(1) }
    val activeSeason = selectedSeason.takeIf { it in seasons } ?: seasonNumbers.firstOrNull()
    val target = item.remaining.firstOrNull() ?: counted.first()
    var previewId by rememberSaveable(item.id) { mutableStateOf<Int?>(null) }
    val preview = films.find { it.id == previewId } ?: target
    val backdrop = preview.backdropPath ?: films.firstNotNullOfOrNull { it.backdropPath }
    val colors = MaterialTheme.apex.colors
    val platinum = item.hasPlatinum
    val status = when (item.shelf()) {
        CinemaShelf.Platinum -> stringResource(Res.string.cinema_earned)
        CinemaShelf.Near -> stringResource(if (item.series != null) Res.string.cinema_episode_last else Res.string.cinema_last)
        CinemaShelf.Ongoing -> stringResource(if (item.series != null) Res.string.cinema_episode_left else Res.string.cinema_left, item.remaining.size)
        CinemaShelf.Single -> stringResource(if (item.series != null) Res.string.cinema_episode_rule else Res.string.cinema_single_rule)
    }
    val action = stringResource(when {
        item.hasNewChapters -> Res.string.cinema_chapters
        item.remaining.isEmpty() -> Res.string.cinema_revisit
        item.series != null -> Res.string.cinema_episode
        else -> Res.string.cinema_next
    }) +
        "   •   " + target.title
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.background)) {
        val inset = desktopPageHorizontalPaddingForWidth(maxWidth.value)
        val compact = maxHeight < 650.dp || maxWidth < 820.dp
        val narrow = maxWidth < 560.dp
        val hero = (maxHeight * .49f).coerceIn(if (narrow) 320.dp else 262.dp, 470.dp)
        val posterWidth = if (item.series != null) {
            ((maxHeight - hero - 88.dp) * (16f / 9f)).coerceIn(196.dp, 292.dp).coerceAtMost(maxWidth * .85f)
        } else ((maxHeight - hero - 128.dp) / 1.5f).coerceIn(102.dp, 218.dp)
        val medalSize = if (narrow) 72.dp else (hero * .64f).coerceAtMost(maxWidth * .26f)
        Crossfade(backdrop, modifier = Modifier.fillMaxWidth().height(hero + 90.dp)) { path ->
            Box(Modifier.fillMaxSize()) {
                if (path != null) {
                    CinemaImage(path, "w1280", Modifier.align(Alignment.CenterEnd).fillMaxWidth(.8f).fillMaxHeight())
                } else {
                    preview.posterPath?.let {
                        CinemaImage(it, "w500", Modifier.align(Alignment.CenterEnd).fillMaxWidth(.5f).fillMaxHeight())
                    }
                }
                Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(
                    0f to colors.background, .24f to colors.background, .65f to colors.background.copy(alpha = .50f),
                    1f to Color.Transparent,
                )).background(Brush.verticalGradient(
                    0f to colors.background.copy(alpha = .52f), .33f to Color.Transparent, 1f to colors.background,
                )))
            }
        }
        ApexScreen(horizontalPadding = 0.dp, topPadding = 0.dp, bottomPadding = 16.dp,
            showDesktopScrollbar = false, transparentBackground = true) {
            item(key = "hero") {
                Box(Modifier.fillMaxWidth().heightIn(min = hero).padding(horizontal = inset, vertical = if (compact) 12.dp else 22.dp)) {
                    PlatinumEmblem(item, Modifier.align(if (narrow) Alignment.TopEnd else Alignment.CenterEnd)
                        .padding(end = if (narrow) 0.dp else inset).size(medalSize).drawBehind {
                            val radius = size.minDimension * .65f
                            val origin = center.copy(y = center.y + size.height * .036f)
                            drawCircle(Brush.radialGradient(
                                0f to Color.Black.copy(alpha = .82f),
                                .67f to Color.Black.copy(alpha = .66f),
                                1f to Color.Transparent, center = origin, radius = radius
                            ), radius, origin)
                        })
                    Column(Modifier.fillMaxWidth(if (narrow) 1f else .67f),
                        verticalArrangement = Arrangement.spacedBy(if (compact) 9.dp else 15.dp)) {
                        CinemaReturn(onBack, "collection_back")
                        Spacer(Modifier.height(if (narrow) 18.dp else if (compact) 2.dp else 10.dp))
                        Text(item.name, color = colors.textPrimary, fontWeight = FontWeight.Bold,
                            style = if (compact) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displayMedium,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (item.total >= 2) Icon(Icons.Filled.EmojiEvents, null, Modifier.size(22.dp),
                                tint = if (platinum) ice else colors.textMuted)
                            Text(status, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                                color = if (platinum) ice else colors.textPrimary)
                        }
                        item.medalRank?.let {
                            Text(item.medalCaption(), color = colors.textPrimary, style = MaterialTheme.typography.bodyMedium)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            val track = Modifier.weight(1f, fill = false).width(296.dp).height(6.dp)
                            val fill = if (platinum) ice else colors.accent
                            val muted = colors.textPrimary.copy(alpha = .22f)
                            if (counted.size <= 24) {
                                Row(track, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    counted.forEach { film ->
                                        Box(Modifier.weight(1f).fillMaxHeight().clip(CircleShape)
                                            .background(if (film in item.watched) fill else muted))
                                    }
                                }
                            } else {
                                Box(track.clip(CircleShape).background(muted)) {
                                    Box(Modifier.fillMaxWidth(item.fraction).fillMaxHeight().background(fill))
                                }
                            }
                            Text(stringResource(Res.string.cinema_progress, item.watched.size, item.total) +
                                "   •   " + (100 * item.fraction).roundToInt() + "%",
                                color = colors.textPrimary, style = MaterialTheme.typography.labelLarge)
                        }
                        val open = { onFilm(target) }
                        Row(Modifier.controllerFocusable(
                            id = "collection_next_${item.id}", shape = CircleShape, selectLabel = action,
                            isDefaultFocus = true, onFocused = { previewId = null }, onSelect = open,
                            onMoveDown = {
                                seasonNumbers.size > 1 && ControllerFocusEngine.requestFocus("collection_${item.id}_season_$activeSeason", triggerScroll = false)
                            },
                        ).clip(CircleShape).background(if (platinum) ice else colors.textPrimary)
                            .clickable(onClick = open).padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(action, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = colors.background)
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(18.dp), tint = colors.background)
                        }
                    }
                }
            }
            if (item.series == null) {
                item(key = "films") {
                    FilmRail(item, films, inset, posterWidth, { previewId = it.id }, onFilm)
                }
            } else if (activeSeason != null) {
                item(key = "episodes") {
                    FilmRail(item, seasons.getValue(activeSeason), inset, posterWidth, { previewId = it.id }, onFilm,
                        activeSeason, seasonNumbers) { season ->
                        selectedSeason = season
                        previewId = null
                    }
                }
            }
        }
    }
}

@Composable
internal fun CinemaReturn(onBack: () -> Unit, id: String = "cinema_back") {
    ProfileAction(id, stringResource(Res.string.action_back), icon = Icons.AutoMirrored.Filled.ArrowBack,
        iconOnly = true, background = ProfileActionBackground.Subtle, action = onBack)
}

@Composable
internal fun FilmRail(
    item: FranchiseProgress, films: List<CinemaFilm>, inset: Dp, width: Dp,
    onFocus: (CinemaFilm) -> Unit, onFilm: (CinemaFilm) -> Unit,
    season: Int? = null,
    seasonNumbers: List<Int> = emptyList(),
    onSeasonSelected: (Int) -> Unit = {},
) {
    val suffix = season?.let { "_season_$it" }.orEmpty()
    val state = key(item.id, season) { rememberLazyListState() }
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.apex.colors
    fun focusId(film: CinemaFilm) = "collection_${item.id}_film_${film.id}"
    val stepPx = with(LocalDensity.current) { (width + 16.dp).toPx() }
    fun seasonId(number: Int) = "collection_${item.id}_season_$number"
    val railGroup = "collection_films_${item.id}$suffix"
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = inset).heightIn(min = 36.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (season != null && seasonNumbers.size > 1) {
                Box(Modifier.weight(1f)) {
                    SeasonTabs(seasonNumbers, season, onSeasonSelected) { tabs, number, shape ->
                        fun moveTab(step: Int): Boolean {
                            val index = seasonNumbers.indexOf(number) + step
                            val next = seasonNumbers.getOrNull(index) ?: return true
                            return ControllerFocusEngine.navigateLazyRowIndex(
                                tabs, index, seasonNumbers.size, step > 0, scope, seasonId(next),
                            )
                        }
                        Modifier.controllerFocusable(
                            id = seasonId(number), groupKey = "collection_seasons_${item.id}", shape = shape,
                            onMoveLeft = { moveTab(-1) }, onMoveRight = { moveTab(1) },
                            onMoveUp = { ControllerFocusEngine.requestFocus("collection_next_${item.id}") },
                            onMoveDown = { ControllerFocusEngine.focusFirstInGroup(railGroup) },
                            onSelect = { onSeasonSelected(number) },
                        )
                    }
                }
            } else {
                Text(if (season == null) stringResource(Res.string.cinema_films)
                    else stringResource(Res.string.episodes_season, season),
                    Modifier.weight(1f), color = colors.textPrimary, style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold)
            }
        }
        ProvideControllerRowLazyListState(state) {
            LazyRow(modifier = Modifier.testTag("collection_rail$suffix").apexDesktopDragScroll(state).pointerInput(state, stepPx) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.type != PointerEventType.Scroll) continue
                        val change = event.changes.firstOrNull() ?: continue
                        val delta = change.scrollDelta
                        if (change.isConsumed || kotlin.math.abs(delta.y) <= kotlin.math.abs(delta.x)) continue
                        if (if (delta.y > 0) state.canScrollForward else state.canScrollBackward) {
                            change.consume()
                            scope.launch { state.animateScrollBy(delta.y.coerceIn(-3f, 3f) * stepPx) }
                        }
                    }
                }
            }, state = state, contentPadding = PaddingValues(horizontal = inset, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                itemsIndexed(films, key = { _, film -> film.id }) { index, film ->
                    val episode = item.series != null
                    val canonical = item.episodeAliases[film.id]
                    val playable = canonical?.let { id -> (item.watched + item.remaining).find { it.id == id } } ?: film
                    val seen = playable in item.watched
                    val open = { onFilm(playable) }
                    fun move(step: Int): Boolean {
                        val next = films.getOrNull(index + step) ?: return false
                        return ControllerFocusEngine.navigateLazyRowIndex(
                            state, index + step, films.size, step > 0, scope, focusId(next),
                        )
                    }
                    val shape = RoundedCornerShape(14.dp)
                    Column(Modifier.width(width), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.fillMaxWidth().aspectRatio(if (episode) 16f / 9f else 2f / 3f).controllerFocusable(
                            id = focusId(film), groupKey = railGroup, posterFocus = true,
                            onMoveUp = { season != null && seasonNumbers.size > 1 && ControllerFocusEngine.requestFocus(seasonId(season), triggerScroll = false) },
                            focusScale = 1.04f, selectLabel = film.title, shape = shape,
                            onMoveLeft = { move(-1) }, onMoveRight = { move(1) },
                            onFocused = { onFocus(film) }, onSelect = open,
                        ).clip(shape).background(colors.textPrimary.copy(alpha = .1f)).clickable(onClick = open)) {
                            Icon(Icons.Filled.Movie, null, Modifier.align(Alignment.Center).size(34.dp), tint = colors.textMuted)
                            if (episode) {
                                val art = film.backdropPath ?: item.artworkPath ?: film.posterPath
                                art?.let { CinemaImage(it, "w780", Modifier.fillMaxSize()) }
                                val background = MaterialTheme.colorScheme.background
                                Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                                    0f to Color.Transparent, .60f to background.copy(alpha = .70f),
                                    1f to background.copy(alpha = .95f),
                                )))
                                val reference = canonical ?: item.creditedBy[film.id]
                                val compactNotice = reference != null && width < 240.dp
                                Column(Modifier.align(Alignment.BottomStart).padding(if (compactNotice) 9.dp else 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    val season = episodeSeason(film.id)
                                    val number = episodeNumber(film.id)
                                    Text(htpcText("T$season · E$number", "S$season · E$number"),
                                        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = .82f))
                                    Text(film.title, maxLines = if (compactNotice) 1 else 2, overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onBackground)
                                    if (reference != null) {
                                        val s = episodeSeason(reference).toString().padStart(2, '0')
                                        val e = episodeNumber(reference).toString().padStart(2, '0')
                                        val via = seen && (canonical == null || playable.id !in item.creditedBy)
                                        Text(
                                            when {
                                                via && compactNotice -> htpcText("Conta via T${s}E$e", "Via S${s}E$e")
                                                via -> htpcText("Contabilizado via T${s}E$e", "Counted via S${s}E$e")
                                                compactNotice -> htpcText("Mesmo que T${s}E$e", "Same as S${s}E$e")
                                                else -> htpcText("Mesmo episódio que T${s}E$e", "Same episode as S${s}E$e")
                                            },
                                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = .84f),
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            } else film.posterPath?.let { CinemaImage(it, "w342", Modifier.fillMaxSize()) }
                            // VerifiedCinema partitions watched entries by server verification, even at level zero.
                            val gaps = if (seen || canonical != null) null else com.apex.app.verifiedCinemaForActiveProfile()?.let { state ->
                                val series = item.series
                                if (series == null) state.gapsFor(film.id.toString())
                                else state.gapsFor(series.id, null, episodeSeason(film.id), episodeNumber(film.id))
                            }
                            if (gaps != null) {
                                com.apex.app.GapBadge(gaps, Modifier.align(Alignment.TopEnd).padding(8.dp))
                            } else if (seen && canonical == null && film.id !in item.creditedBy && item.verifiedLevel != null) {
                                VerifiedWatchBadge(Modifier.align(Alignment.TopEnd).padding(8.dp))
                            } else if (seen) {
                                Icon(Icons.Filled.Check, stringResource(Res.string.cinema_watched),
                                    Modifier.align(Alignment.TopEnd).padding(8.dp).clip(CircleShape)
                                        .background(if (item.hasPlatinum) colors.accent else colors.textPrimary).padding(5.dp).size(16.dp),
                                    tint = if (item.hasPlatinum) colors.onAccent else colors.background)
                            }
                        }
                        if (!episode) {
                            Text(film.title, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                color = colors.textPrimary, style = MaterialTheme.typography.titleSmall)
                            film.releaseDate?.take(4)?.let { year ->
                                Text(year, color = colors.textMuted, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}
