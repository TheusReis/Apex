package com.nuvio.app.features.cinema

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.controller.ControllerFocusEngine
import com.nuvio.app.controller.ProvideControllerRowLazyListState
import com.nuvio.app.controller.controllerFocusable
import com.nuvio.app.core.ui.*
import com.nuvio.app.core.format.formatCompactReleaseDate
import com.nuvio.app.features.home.HomeRepository
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.watched.WatchedRepository
import com.nuvio.app.features.watchprogress.CurrentDateProvider
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import com.nuvio.app.ProfileCardShape
import com.nuvio.app.ProfilePanelBrush
import com.nuvio.app.ProfileWhite
import com.nuvio.app.ProfileMuted
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

internal enum class CinemaShelf { Near, Ongoing, Platinum, Single }

internal fun FranchiseProgress.shelf() = when {
    hasPlatinum -> CinemaShelf.Platinum
    total < 2 -> CinemaShelf.Single
    remaining.size == 1 -> CinemaShelf.Near
    else -> CinemaShelf.Ongoing
}

@Composable
internal fun CinemaScreen(onSuggestion: (MetaPreview) -> Unit, onBack: () -> Unit, onSettings: () -> Unit, onTrophies: () -> Unit, onCollection: (Int, Int) -> Unit) {
    val state = com.nuvio.app.cinemaAchievementState()
    val profile by ProfileRepository.state.collectAsStateWithLifecycle()
    val settings by TmdbSettingsRepository.uiState.collectAsStateWithLifecycle()
    val enabled = settings.enabled && settings.useCollections
    val profileId = profile.activeProfile?.profileIndex ?: ProfileRepository.activeProfileId
    val home by HomeRepository.uiState.collectAsStateWithLifecycle()
    val watched by WatchedRepository.uiState.collectAsStateWithLifecycle()
    val picks = remember(home, watched, state.collections, profileId, enabled) {
        if (enabled && watched.isLoaded && watched.profileId == profileId && state.profileId == profileId)
            suggestions(home.heroItems + home.sections.flatMap { it.items }, watched.items, state.collections, CurrentDateProvider.todayIsoDate())
        else emptyList()
    }
    key(profileId) {
        CinemaContent(
            state.takeIf { enabled && it.profileId == profileId }
                ?: CinemaState(discovering = enabled),
            enabled, onBack, onSettings, onTrophies, { onCollection(profileId, it) }, picks, onSuggestion,
        )
    }
}

@Composable
internal fun CinemaContent(
    state: CinemaState,
    enabled: Boolean,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    onTrophies: () -> Unit,
    onCollection: (Int) -> Unit,
    picks: List<MetaPreview> = emptyList(),
    onSuggestion: (MetaPreview) -> Unit = {},
) {
    val collections = state.collections
    val shelves = remember(collections) {
        val groups = collections.groupBy { it.shelf() }
        CinemaShelf.entries.mapNotNull { shelf -> groups[shelf]?.let { shelf to it } }
    }
    var focusId by rememberSaveable { mutableStateOf<Int?>(null) }
    val first = shelves.firstOrNull()?.second?.firstOrNull()
    val focus = collections.find { it.id == focusId } ?: first
    var selected by remember { mutableStateOf<MetaPreview?>(null) }
    val pick = selected?.takeIf { it in picks } ?: if (focus == null) picks.firstOrNull() else null
    val platinumCount = collections.count { it.hasPlatinum }
    val colors = MaterialTheme.nuvio.colors
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.background)) {
        val inset = desktopPageHorizontalPaddingForWidth(maxWidth.value)
        val compact = maxHeight < 600.dp || maxWidth < 760.dp
        val cardWidth = minOf(maxWidth * .215f, maxHeight * .43f).coerceIn(162.dp, 298.dp)
        val heroHeight = (maxHeight * .39f).coerceIn(174.dp, 380.dp)
        val featured = focus?.let { it.remaining.firstOrNull() ?: it.watched.lastOrNull() }
        val art = if (pick != null) pick.banner ?: pick.landscapePoster ?: pick.poster
            else featured?.backdropPath ?: focus?.watched?.firstNotNullOfOrNull { it.backdropPath }
        if (focus != null || pick != null) {
            Crossfade(art, modifier = Modifier.fillMaxWidth().height(heroHeight + 48.dp)) { path ->
                Box(Modifier.fillMaxSize()) {
                    if (path != null) CinemaImage(path, "w1280", Modifier.align(Alignment.CenterEnd).fillMaxWidth(.76f).fillMaxHeight())
                    else if (pick == null) featured?.posterPath?.let {
                        CinemaImage(it, "w500", Modifier.align(Alignment.CenterEnd).fillMaxWidth(.4f).fillMaxHeight())
                    }
                    Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(
                        0f to colors.background, .28f to colors.background, .8f to Color.Transparent,
                    )).background(Brush.verticalGradient(
                        0f to colors.background.copy(alpha = .64f), .36f to Color.Transparent, 1f to colors.background,
                    )))
                }
            }
        }
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxWidth().height(if (focus == null && pick == null) 84.dp else heroHeight)
                .padding(horizontal = inset, vertical = if (compact) 10.dp else 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CinemaReturn(onBack)
                    Text(stringResource(Res.string.cinema_title), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (focus != null && !compact) {
                        Text(stringResource(Res.string.cinema_summary, collections.size, platinumCount),
                            Modifier.clip(CircleShape).background(colors.background.copy(alpha = .74f))
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                            style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                    }
                    val room = stringResource(Res.string.cinema_room)
                    Row(Modifier.controllerFocusable(id = "cinema_trophies", shape = CircleShape,
                        selectLabel = room, onSelect = onTrophies)
                        .clip(CircleShape).background(Color(0xFF242628)).clickable(onClick = onTrophies)
                        .padding(horizontal = 15.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.EmojiEvents, null, Modifier.size(20.dp), tint = Color.White)
                        Text(room, style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }
                if (pick != null) {
                    Spacer(Modifier.weight(1f))
                    Text(pick.name, Modifier.fillMaxWidth(.7f), color = colors.textPrimary,
                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    CinemaHint(pick)
                    Text(pick.description ?: pick.genres.joinToString(" • "), Modifier.fillMaxWidth(.6f),
                        color = colors.textPrimary, style = MaterialTheme.typography.bodyMedium,
                        maxLines = if (compact) 1 else 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.weight(.45f))
                } else if (focus != null) {
                    Spacer(Modifier.weight(1f))
                    Column(Modifier.fillMaxWidth(if (compact) .85f else .64f),
                        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 9.dp)) {
                        Text(focus.name, style = if (compact) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (focus.medalRank != null) PlatinumEmblem(focus, Modifier.size(30.dp))
                            Text(stringResource(Res.string.cinema_progress, focus.watched.size, focus.total) +
                                "   •   " + (focus.fraction * 100).roundToInt() + "%",
                                style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        }
                        CinemaMeter(focus, Modifier.width(300.dp))
                        if (!focus.hasPlatinum && focus.total >= 2) {
                            Text(com.nuvio.app.htpcText("Platina bloqueada", "Platinum locked"),
                                color = colors.textMuted, style = MaterialTheme.typography.labelMedium)
                        }
                        val subtitle = when {
                            focus.hasNewChapters -> stringResource(Res.string.cinema_chapters) + "   •   " + focus.remaining.first().title
                            focus.platinum != null -> focus.platinum.caption()
                            focus.qualifiesForPlatinum -> stringResource(Res.string.cinema_complete)
                            focus.remaining.isEmpty() -> stringResource(Res.string.cinema_single)
                            else -> stringResource(if (focus.series != null) Res.string.cinema_episode else Res.string.cinema_next) + "   •   " + focus.remaining.first().title
                        }
                        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.weight(.45f))
                }
            }
            val status = when {
                !enabled -> Res.string.cinema_disabled
                state.pendingRetry -> Res.string.cinema_retry
                state.discovering -> Res.string.cinema_sync
                focus == null && pick == null -> Res.string.cinema_empty
                else -> null
            }
            if (focus == null && pick == null) {
                Column(Modifier.fillMaxSize().padding(horizontal = inset),
                    verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    if (state.discovering) CircularProgressIndicator(color = colors.accent)
                    else Icon(Icons.Filled.Movie, null, Modifier.size(48.dp), tint = colors.textMuted)
                    Text(stringResource(requireNotNull(status)), color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                    if (!enabled) {
                        val label = stringResource(Res.string.cinema_settings)
                        Button(onClick = onSettings, modifier = Modifier.controllerFocusable(
                            id = "cinema_settings", isDefaultFocus = true, shape = CircleShape, selectLabel = label, onSelect = onSettings,
                        )) { Text(label) }
                    }
                }
            } else {
                if (status != null) Text(stringResource(status), Modifier.padding(horizontal = inset),
                    style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                NuvioScreen(horizontalPadding = 0.dp, topPadding = 0.dp, bottomPadding = 32.dp,
                    alignFocusedItemToStart = true, showDesktopScrollbar = false, transparentBackground = true) {
                    items(shelves, key = { it.first.name }) { (shelf, group) ->
                        CinemaRow(shelf, group, inset, cardWidth, first?.id,
                            onFocus = { selected = null; focusId = it }, onOpen = { selected = null; focusId = it; onCollection(it) })
                    }
                    if (picks.isNotEmpty()) item(key = "suggestions") {
                        // The controller aligns each shelf to the top before handing it focus.
                        // Leave enough scroll range even when the last row is shorter than the viewport.
                        Box {
                            Spacer(Modifier.fillParentMaxHeight())
                            SuggestionsRow(picks, inset, cardWidth, first == null, { selected = it }, onSuggestion)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CinemaRow(
    shelf: CinemaShelf, group: List<FranchiseProgress>, inset: Dp, width: Dp, firstId: Int?,
    onFocus: (Int) -> Unit, onOpen: (Int) -> Unit,
    libraryStyle: Boolean = false,
) {
    val title = when (shelf) {
        CinemaShelf.Near -> Res.string.cinema_near
        CinemaShelf.Ongoing -> Res.string.cinema_ongoing
        CinemaShelf.Platinum -> Res.string.cinema_platinum
        CinemaShelf.Single -> Res.string.cinema_single
    }
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.nuvio.colors
    Column(Modifier.padding(top = 4.dp)) {
        Row(Modifier.padding(start = inset), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(title), style = if (libraryStyle) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                color = if (libraryStyle) ProfileWhite else colors.textPrimary, fontWeight = FontWeight.SemiBold)
            Text("   ${group.size}", style = MaterialTheme.typography.bodySmall,
                color = if (libraryStyle) ProfileMuted else colors.textMuted)
        }
        ProvideControllerRowLazyListState(state) {
            LazyRow(state = state, contentPadding = PaddingValues(horizontal = inset, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                itemsIndexed(group, key = { _, item -> item.id }) { index, item ->
                    fun move(delta: Int): Boolean {
                        val target = group.getOrNull(index + delta) ?: return false
                        return ControllerFocusEngine.navigateLazyRowIndex(
                            state, index + delta, group.size, delta > 0, scope, "cinema_${target.id}",
                        )
                    }
                    val shape = if (libraryStyle) ProfileCardShape else RoundedCornerShape(16.dp)
                    val open = { onOpen(item.id) }
                    Column(Modifier.width(width).controllerFocusable(
                        id = "cinema_${item.id}", groupKey = "cinema_${shelf.name}", shape = shape,
                        isDefaultFocus = item.id == firstId, posterFocus = true, focusScale = 1.03f, selectLabel = item.name,
                        onFocused = { onFocus(item.id) }, onMoveLeft = { move(-1) }, onMoveRight = { move(1) },
                        onSelect = open,
                    ).clip(shape).then(if (libraryStyle) Modifier.background(ProfilePanelBrush)
                        else Modifier.background(colors.textPrimary.copy(alpha = .08f))).clickable(onClick = open)) {
                        Box(Modifier.fillMaxWidth().aspectRatio(1.94f), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Movie, null, tint = colors.textMuted, modifier = Modifier.size(32.dp))
                            val films = (item.watched + item.remaining).sortedBy { it.releaseDate }
                            val posters = films.mapNotNull { it.posterPath }.distinct().take(3)
                            if (posters.size >= 2) {
                                if (posters.size == 2) {
                                    item.artworkPath?.let { CinemaImage(it, "w500", Modifier.fillMaxSize()) }
                                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .72f)))
                                }
                                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center) {
                                    posters.forEach { CinemaImage(it, "w342", Modifier.fillMaxHeight().aspectRatio(.646f), ContentScale.Fit) }
                                }
                            } else {
                                (films.firstNotNullOfOrNull { it.backdropPath } ?: posters.firstOrNull())?.let {
                                    CinemaImage(it, "w500", Modifier.fillMaxSize())
                                }
                            }
                        }
                        Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(item.name, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                color = if (libraryStyle) ProfileWhite else colors.textPrimary,
                                style = if (libraryStyle) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (item.hasPlatinum) Icon(Icons.Filled.EmojiEvents, stringResource(Res.string.cinema_platinum),
                                    Modifier.size(16.dp), tint = colors.accent)
                                Text(if (item.hasNewChapters) stringResource(Res.string.cinema_chapters) + "   •   ${item.watched.size}/${item.total}"
                                    else stringResource(Res.string.cinema_progress, item.watched.size, item.total),
                                    color = if (libraryStyle) ProfileMuted else colors.textMuted, style = MaterialTheme.typography.labelMedium)
                            }
                            CinemaMeter(item, Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Platinum.caption(): String = stringResource(
    when {
        filmIds.firstOrNull()?.let { it < 0 } == true ->
            if (registrationDateOnly) Res.string.cinema_episode_recorded else Res.string.cinema_episode_earned
        registrationDateOnly -> Res.string.cinema_registered
        else -> Res.string.cinema_earned_on
    },
    formatCompactReleaseDate(date), filmIds.size,
)

@Composable
private fun CinemaMeter(item: FranchiseProgress, modifier: Modifier) {
    val colors = MaterialTheme.nuvio.colors
    Box(modifier.height(5.dp).clip(CircleShape).background(colors.textPrimary.copy(alpha = .18f))) {
        Box(Modifier.fillMaxWidth(item.fraction).fillMaxHeight().background(colors.accent))
    }
}

@Composable
internal fun CinemaImage(path: String, size: String, modifier: Modifier, scale: ContentScale = ContentScale.Crop) {
    NuvioAsyncImage(model = cinemaImageUrl(path, size), contentDescription = null,
        modifier = modifier, contentScale = scale)
}
