package com.nuvio.app.features.cinema

import com.nuvio.app.core.ui.tvFocusScroll

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import com.nuvio.app.ProfileActionShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.nuvio.app.core.ui.nuvioDesktopDragScroll
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.LazyRow
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.style.TextAlign
import com.nuvio.app.controller.ControllerFocusEngine
import com.nuvio.app.controller.ControllerManager
import com.nuvio.app.controller.ProvideControllerRowLazyListState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import kotlin.math.roundToInt
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Icon
import com.nuvio.app.controller.XboxButtonGlyphBadge
import com.nuvio.app.controller.XboxGlyph
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.Image
import coil3.compose.rememberAsyncImagePainter
import com.nuvio.app.core.format.formatCompactReleaseDate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.controller.controllerFocusable
import com.nuvio.app.controller.rememberIsControllerNavigationActive

import com.nuvio.app.core.ui.NuvioScreen
import com.nuvio.app.core.ui.LocalNuvioThemeTokens
import com.nuvio.app.core.ui.ThemeColors
import com.nuvio.app.core.ui.desktopPageHorizontalPaddingForWidth
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.core.ui.transparentListTopFade
import kotlinx.coroutines.Job
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.LocalDesktopTvMode
import com.nuvio.app.ProfileAction
import com.nuvio.app.ProfileActionBackground
import com.nuvio.app.ProfileBackground
import com.nuvio.app.ProfileCardShape
import com.nuvio.app.ProfileControlFill
import com.nuvio.app.ProfileMuted
import com.nuvio.app.ProfilePanelBrush
import com.nuvio.app.ProfileWhite
import com.nuvio.app.VerifiedCinemaRepository
import com.nuvio.app.cinemaAchievementState
import com.nuvio.app.core.build.AppVersionConfig
import com.nuvio.app.htpcText
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

internal enum class TrophyCategory(val label: org.jetbrains.compose.resources.StringResource) {
    Films(Res.string.trophy_films), Series(Res.string.trophy_series),
    Anime(Res.string.trophy_anime), Cartoons(Res.string.trophy_cartoons)
}

internal fun FranchiseProgress.category(): TrophyCategory {
    if (series == null) return TrophyCategory.Films
    return worldArt[id]?.category ?: when (series.type.lowercase()) {
        "anime" -> TrophyCategory.Anime
        "cartoon" -> TrophyCategory.Cartoons
        else -> TrophyCategory.Series
    }
}

internal fun CinemaState.trophies() = collections.filter { it.medalRank != null }
    .sortedWith(compareByDescending<FranchiseProgress> { it.platinum?.date }.thenBy { it.name })

@Composable
internal fun TrophyRoomScreen(
    onBack: () -> Unit,
    onCollection: (Int, Int) -> Unit,
    showBack: Boolean = true,
    topChromePadding: Dp = 0.dp,
    onInspectionVisibilityChanged: (Boolean) -> Unit = {},
) {
    val state = cinemaAchievementState()
    val verifiedOnly = LocalDesktopTvMode.current?.enabled == true
    val profile by ProfileRepository.state.collectAsStateWithLifecycle()
    val id = profile.activeProfile?.profileIndex ?: ProfileRepository.activeProfileId
    val preview = if (com.nuvio.app.LocalFriendshipDemo.current != null ||
        (verifiedOnly && AppVersionConfig.TROPHY_ROOM_PREVIEW)) {
        val portuguese = htpcText("pt", "en") == "pt"
        remember(portuguese) { trophyRoomPreview(portuguese) }
    } else emptyList()
    key(id) {
        TrophyRoomContent(state.takeIf { it.profileId == id } ?: CinemaState(), onBack,
            onReplay = { if (verifiedOnly) VerifiedCinemaRepository.replay(id, it) else CinemaRepository.replay(it) },
            onCollection = { onCollection(id, it) }, showBack = showBack, previewTrophies = preview,
            topChromePadding = topChromePadding, onInspectionVisibilityChanged = onInspectionVisibilityChanged)
    }
}

@Composable
internal fun TrophyRoomContent(
    state: CinemaState, onBack: () -> Unit, onReplay: (Int) -> Unit, onCollection: (Int) -> Unit,
    showBack: Boolean = true,
    previewTrophies: List<FranchiseProgress> = emptyList(),
    topChromePadding: Dp = 0.dp,
    onInspectionVisibilityChanged: (Boolean) -> Unit = {},
) {
    val theme = MaterialTheme.nuvio
    val tv = LocalDesktopTvMode.current?.enabled == true
    val roomTheme = when {
        tv -> theme.copy(colors = theme.colors.copy(background = ProfileBackground, textPrimary = ProfileWhite,
            textSecondary = ProfileMuted, textMuted = ProfileMuted, accent = ProfileWhite, onAccent = ProfileBackground))
        theme.colors.accent == ThemeColors.White.secondary ->
            theme.copy(colors = theme.colors.copy(accent = Color(0xFFFFD88A), onAccent = Color(0xFF241B0A)))
        else -> theme
    }
    CompositionLocalProvider(LocalNuvioThemeTokens provides roomTheme) {
        TrophyRoomBody(state, onBack, onReplay, onCollection, tv, showBack, previewTrophies, topChromePadding,
            onInspectionVisibilityChanged)
    }
}

@Composable
private fun TrophyRoomBody(
    state: CinemaState, onBack: () -> Unit, onReplay: (Int) -> Unit, onCollection: (Int) -> Unit,
    tv: Boolean, showBack: Boolean, previewTrophies: List<FranchiseProgress>,
    topChromePadding: Dp, onInspectionVisibilityChanged: (Boolean) -> Unit,
) {
    val earned = remember(state.collections) { state.trophies() }
    val samples = remember(earned, previewTrophies) {
        val earnedIds = earned.mapTo(mutableSetOf()) { it.id }
        previewTrophies.filterNot { it.id in earnedIds }
    }
    val sampleIds = remember(samples) { samples.mapTo(mutableSetOf()) { it.id } }
    val awards = remember(earned, samples) { earned + samples }
    var selectedId by rememberSaveable { mutableStateOf<Int?>(null) }
    val groups = remember(awards) { awards.groupBy { it.category() } }
    var filterName by rememberSaveable { mutableStateOf<String?>(null) }
    val filter = TrophyCategory.entries.firstOrNull { it.name == filterName }
        ?: TrophyCategory.entries.firstOrNull { !groups[it].isNullOrEmpty() } ?: TrophyCategory.Films
    var inspection by remember { mutableStateOf<Int?>(null) }
    val focusId by ControllerFocusEngine.focusedNodeId.collectAsState()
    val navigating = rememberIsControllerNavigationActive()
    val selected = if (tv) groups[filter]?.let { items ->
        items.firstOrNull { it.id == selectedId } ?: items.firstOrNull()
    } else if (navigating && focusId?.startsWith("empty_") == true) null else
        awards.firstOrNull { it.id == selectedId } ?: groups[TrophyCategory.Films]?.firstOrNull() ?: awards.firstOrNull()
    val colors = MaterialTheme.nuvio.colors
    val replay = stringResource(Res.string.cinema_replay)
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.background), contentAlignment = Alignment.TopCenter) {
        val contentWidth = if (tv) minOf(maxWidth, maxHeight * (16f / 9f)) else maxWidth
        val inset = if (tv) (contentWidth * .048f).coerceIn(16.dp, 88.dp) else desktopPageHorizontalPaddingForWidth(contentWidth.value)
        val compact = contentWidth < 780.dp
        val preferredWidth = ((contentWidth - inset * 2 - 48.dp) / 4).coerceIn(152.dp, 208.dp)
        val roomTitle = stringResource(Res.string.cinema_room)
        val bannerHeight = ((maxHeight - topChromePadding) * .37f).coerceIn(146.dp, 248.dp)
        val banner = if (tv) selected else selected ?: awards.firstOrNull()
        Column(Modifier.width(contentWidth).fillMaxHeight().padding(top = topChromePadding).testTag("trophy_room_content")) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = inset, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showBack) {
                    CinemaReturn(onBack)
                }
                Column(Modifier.weight(1f)) {
                    Text(roomTitle, color = colors.textPrimary,
                        style = if (tv) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                        fontWeight = if (tv) FontWeight.SemiBold else FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (samples.isNotEmpty()) Text(htpcText("Inclui troféus de demonstração", "Includes demo trophies"),
                        style = MaterialTheme.typography.bodySmall, color = ProfileMuted)
                }
                if (awards.isNotEmpty()) {
                    Icon(Icons.Outlined.EmojiEvents, null, Modifier.size(18.dp), tint = Color(0xFFFFD48C))
                    Text(awards.size.toString(), color = ProfileWhite, style = MaterialTheme.typography.titleMedium)
                    if (!compact) Text(if (awards.size == 1) htpcText("troféu", "trophy") else htpcText("troféus", "trophies"),
                        color = ProfileMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
            val vertical = rememberLazyListState()
            val scope = rememberCoroutineScope()
            val revealInset = with(LocalDensity.current) { 20.dp.roundToPx() }
            var moving by remember { mutableStateOf<Job?>(null) }
            val lastFocus = remember(groups) { mutableMapOf<TrophyCategory, Int>() }
            fun move(kind: TrophyCategory, delta: Int): Boolean {
                val target = TrophyCategory.entries.getOrNull(kind.ordinal + delta) ?: return false
                val id = lastFocus[target] ?: groups[target]?.firstOrNull()?.id
                val targetFocus = id?.let { "trophy_$it" } ?: "empty_$target"
                if (moving?.isActive == true) return true
                if (tv) {
                    val layout = vertical.layoutInfo
                    val next = layout.visibleItemsInfo.firstOrNull { it.index == target.ordinal }
                    val safeTop = layout.viewportStartOffset + if (vertical.canScrollBackward) revealInset else 0
                    if (next != null && next.offset >= safeTop && next.offset + next.size <= layout.viewportEndOffset &&
                        ControllerFocusEngine.requestFocus(targetFocus, triggerScroll = false)
                    ) return true
                }
                moving = scope.launch {
                    if (tv) vertical.scrollToItem(target.ordinal, if (target.ordinal == 0) 0 else -revealInset)
                    else vertical.requestScrollToItem(target.ordinal)
                    repeat(8) {
                        withFrameNanos { }
                        if (ControllerFocusEngine.requestFocus(targetFocus, triggerScroll = false)) return@launch
                    }
                }
                return true
            }
            if (banner != null) TrophyHeader(banner, Modifier.fillMaxWidth()
                .padding(horizontal = inset).padding(bottom = 14.dp).height(bannerHeight), compact) {
                if (selected != null && selected.id !in sampleIds) {
                    val play = { onReplay(selected.id) }
                    if (tv) {
                        ProfileAction("trophy_replay", replay,
                            icon = Icons.Outlined.PlayArrow, iconOnly = compact,
                            background = ProfileActionBackground.Subtle, action = play)
                    } else {
                        TrophyAction(XboxGlyph.X, replay, Modifier.controllerFocusable(
                            id = "trophy_replay", shape = CircleShape, selectLabel = replay, onSelect = play,
                            onSecondaryAction = play), compact, play)
                    }
                }
            }
            if (tv) {
                val entries = groups[filter].orEmpty()
                Column(Modifier.fillMaxWidth().weight(1f).padding(horizontal = inset)
                    .verticalScroll(rememberScrollState()).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val title = htpcText("Minha coleção", "My collection")
                    if (compact) Text(title, color = ProfileWhite, style = MaterialTheme.typography.titleLarge)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        if (!compact) Text(title, Modifier.weight(1f), color = ProfileWhite,
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Row(Modifier.tvFocusScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TrophyCategory.entries.forEach { category ->
                                val count = groups[category].orEmpty().size
                                val label = stringResource(category.label) + "  " + count
                                val id = "trophy_filter_$category"
                                val choose = {
                                    filterName = category.name
                                    selectedId = lastFocus[category] ?: groups[category]?.firstOrNull()?.id
                                }
                                val active = filter == category
                                Box(Modifier.heightIn(min = 34.dp).controllerFocusable(
                                    id = id, shape = ProfileActionShape, groupKey = "trophy_filters",
                                    isDefaultFocus = entries.isEmpty() && active, selectLabel = label, onSelect = choose,
                                    onMoveDown = { (entries.firstOrNull { it.id == lastFocus[filter] } ?: entries.firstOrNull())?.let {
                                        ControllerFocusEngine.requestFocus("trophy_${it.id}")
                                    } ?: false }
                                ).clip(ProfileActionShape).clickable(role = Role.Tab, onClick = choose)
                                    .semantics { this.selected = active }.padding(horizontal = 7.dp),
                                    contentAlignment = Alignment.Center) {
                                    Text(label, Modifier.padding(bottom = 3.dp), maxLines = 1,
                                        color = if (active) ProfileWhite else ProfileMuted,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                                    if (active) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp)
                                        .width(26.dp).height(2.dp).background(ProfileWhite, CircleShape))
                                }
                            }
                        }
                    }
                    if (entries.isEmpty()) {
                        Text(stringResource(when {
                            state.discovering -> Res.string.cinema_sync
                            state.pendingRetry -> Res.string.cinema_retry
                            else -> Res.string.cinema_no_medals
                        }), color = ProfileMuted, modifier = Modifier.padding(vertical = 20.dp))
                    } else key(filter) {
                        val cardWidth = ((contentWidth - inset * 2 - 64.dp) / 5).coerceIn(132.dp, 208.dp)
                        MedalShelf(entries, 0.dp, cardWidth, focusId, navigating, inspection == null,
                            filter, { lastFocus[filter] = it; selectedId = it }, onReplay, { inspection = it },
                            sampleIds, individual = true) { delta ->
                            delta < 0 && ControllerFocusEngine.requestFocus("trophy_filter_$filter")
                        }
                    }
                }
            } else BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val gap = MaterialTheme.nuvio.spacing.listGap
                val rows = if (maxHeight >= 540.dp) 2 else 1
                val rowHeight = (maxHeight - gap * (rows - 1)) / rows
                val width = minOf(preferredWidth, (rowHeight - 110.dp).coerceAtLeast(80.dp))
                val labels = TrophyCategory.entries.map { stringResource(it.label) }
                val message = stringResource(when {
                    state.discovering -> Res.string.cinema_sync
                    state.pendingRetry -> Res.string.cinema_retry
                    else -> Res.string.cinema_no_medals
                })
                val fade = if (tv) Modifier.transparentListTopFade(vertical) else Modifier
                NuvioScreen(modifier = fade, listState = vertical, horizontalPadding = 0.dp,
                    topPadding = if (tv) 5.dp else 0.dp, bottomPadding = if (tv) 18.dp else 0.dp,
                    alignFocusedItemToStart = !tv, transparentBackground = true, showDesktopScrollbar = false) {
                itemsIndexed(TrophyCategory.entries, key = { _, kind -> kind.name }) { index, kind ->
                    val entries = groups[kind].orEmpty()
                    val horizontalInset = if (tv) 14.dp else inset
                    val section = if (tv) Modifier.padding(horizontal = inset)
                        .background(ProfilePanelBrush, ProfileCardShape).padding(vertical = 6.dp)
                    else Modifier.height(rowHeight)
                    Column(Modifier.fillMaxWidth().then(section)) {
                        if (tv) {
                            Row(Modifier.padding(horizontal = horizontalInset), horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Text(labels[index], color = ProfileWhite, style = MaterialTheme.typography.titleMedium)
                                Text(entries.size.toString(), color = ProfileMuted, style = MaterialTheme.typography.bodySmall)
                            }
                        } else Text(labels[index] + "   " + entries.size, Modifier.padding(horizontal = horizontalInset),
                            color = colors.textPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        if (entries.isEmpty()) {
                            val active = navigating && focusId == "empty_$kind" && inspection == null
                            Row(Modifier.padding(horizontal = horizontalInset, vertical = if (tv) 8.dp else 14.dp).controllerFocusable(
                                id = "empty_$kind", isDefaultFocus = index == 0, hideFocusRing = true,
                                shape = if (tv) ProfileCardShape else CircleShape,
                                onMoveUp = { move(kind, -1) }, onMoveDown = { move(kind, 1) },
                                selectLabel = message, onSelect = {}).then(if (tv) Modifier
                                    .background(if (active) ProfileControlFill else Color.Transparent, ProfileCardShape)
                                    .padding(horizontal = 8.dp, vertical = 5.dp) else Modifier),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                val ink = if (active) colors.accent else colors.textMuted
                                if (tv) Icon(Icons.Outlined.EmojiEvents, null, Modifier.size(23.dp), tint = ink)
                                else Box(Modifier.size(68.dp).background(ink.copy(alpha = .045f), CircleShape)
                                    .border(2.dp, ink.copy(alpha = .55f), CircleShape).padding(6.dp)
                                    .border(1.dp, ink.copy(alpha = .25f), CircleShape))
                                Text(message, color = ink, style = MaterialTheme.typography.bodyMedium)
                            }
                        } else {
                            MedalShelf(entries, horizontalInset, if (tv) preferredWidth.coerceAtMost(140.dp) else width,
                                focusId, navigating, inspection == null, kind, { lastFocus[kind] = it; selectedId = it },
                                onReplay, { inspection = it }, sampleIds
                            ) { move(kind, it) }
                        }
                    }
                }
                }
            }
        }
        val start = inspection
        if (start != null) {
            val reportVisibility by rememberUpdatedState(onInspectionVisibilityChanged)
            DisposableEffect(Unit) {
                reportVisibility(true)
                onDispose { reportVisibility(false) }
            }
            val ordered = remember(groups) { TrophyCategory.entries.flatMap { groups[it].orEmpty() } }
            val scope = rememberCoroutineScope()
            PlatinumInspector(ordered, start, sampleIds, onOpenCollection = { id ->
                inspection = null
                onCollection(id)
            }) {
                inspection = null
                scope.launch {
                    withFrameNanos { }
                    ControllerFocusEngine.requestFocus("trophy_$start")
                }
            }
        }
    }
}

@Composable
private fun TrophyBackdrop(path: String, modifier: Modifier) {
    val painter = rememberAsyncImagePainter(cinemaImageUrl(path, "w1280"))
    BoxWithConstraints(modifier) {
        // Fade within the fitted pixels, not the surrounding layout or letterbox.
        Image(painter, null, Modifier.align(Alignment.TopEnd)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .fillMaxSize()
            .drawWithCache {
                val source = painter.intrinsicSize
                val scale = if (source.isSpecified && source.width > 0f && source.height > 0f)
                    minOf(size.width / source.width, size.height / source.height) else 0f
                val width = if (scale > 0f) source.width * scale else size.width
                val height = if (scale > 0f) source.height * scale else size.height
                val horizontal = Brush.horizontalGradient(
                    0f to Color.Transparent, .08f to Color.Black.copy(alpha = .10f),
                    .34f to Color.Black.copy(alpha = .90f), .60f to Color.Black, 1f to Color.Black.copy(alpha = .88f),
                    startX = size.width - width, endX = size.width)
                val vertical = Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = .84f), .30f to Color.Black,
                    .8f to Color.Black.copy(alpha = .9f),
                    1f to Color.Black.copy(alpha = if (height < size.height - 1f) 0f else .63f), endY = height)
                onDrawWithContent {
                    drawContent()
                    drawRect(horizontal, blendMode = BlendMode.DstIn)
                    drawRect(vertical, blendMode = BlendMode.DstIn)
                }
            }, alignment = Alignment.TopEnd, contentScale = ContentScale.Fit)
    }
}

@Composable
private fun TrophyHeader(
    item: FranchiseProgress, modifier: Modifier, compact: Boolean, actions: @Composable () -> Unit,
) {
    val rank = item.medalRank ?: return
    val accent = rank.tint()
    val art = item.artworkPath ?: item.watched.lastOrNull { it.backdropPath != null }?.backdropPath
    BoxWithConstraints(modifier.clip(ProfileCardShape).background(ProfilePanelBrush)) {
        if (art != null) TrophyBackdrop(art, Modifier.matchParentSize())
        val small = maxHeight < 175.dp
        val inset = if (small || compact) 12.dp else 22.dp
        Column(Modifier.fillMaxWidth(if (compact) .64f else .5f).fillMaxHeight().padding(inset)) {
            Text(stringResource(rank.label), color = accent, style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(if (small) 3.dp else 8.dp))
            Text(item.name, color = ProfileWhite, fontWeight = FontWeight.Bold,
                style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            item.earnedOn?.let {
                Text(htpcText("Conquistada em ", "Earned on ") + formatCompactReleaseDate(it),
                    color = ProfileMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
            Spacer(Modifier.weight(1f))
            TrophyProgress(item)
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(inset)) { actions() }
    }
}

private fun MedalRank.tint() = when (this) {
    MedalRank.Silver -> Color(0xFFCCD3DD)
    MedalRank.Gold -> Color(0xFFFFD48C)
    MedalRank.Sapphire -> Color(0xFFA9D3FF)
    MedalRank.Diamond -> Color(0xFF99E9ED)
    MedalRank.Master -> Color(0xFFD6ADFF)
    MedalRank.Imperial -> Color(0xFFFFAA93)
}

@Composable
private fun TrophyProgress(item: FranchiseProgress) {
    val progress = remember(item) { item.medalProgress() }
    val total = progress.available.coerceAtLeast(1)
    val done = progress.completed
    val milestones = MedalRank.entries.associateBy {
        if (item.series != null && total == 1 && it == MedalRank.Silver) 1 else progress.threshold(it)
    }.filterKeys { it <= total }
    val next = milestones.keys.filter { it > done }.minOrNull()
    val fraction = (done.toFloat() / total).coerceIn(0f, 1f)
    val seasons = item.series != null
    val message = if (next != null) {
        val name = stringResource(milestones.getValue(next).label)
        val left = next - done
        val unit = if (seasons) htpcText("temporada", "season") else htpcText("filme", "film")
        if (left == 1) htpcText("Falta 1 $unit para $name", "1 more $unit for $name")
        else htpcText("Faltam $left ${unit}s para $name", "$left more ${unit}s for $name")
    } else htpcText("Nível máximo alcançado", "Highest level reached")
    val count = if (seasons) htpcText("$done de $total vistas", "$done of $total watched")
        else htpcText("$done de $total vistos", "$done of $total watched")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.EmojiEvents, null, Modifier.size(18.dp), tint = ProfileMuted)
            Text(message, color = ProfileWhite, style = MaterialTheme.typography.titleSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val track = Modifier.weight(1f).height(6.dp)
            val muted = ProfileWhite.copy(alpha = .22f)
            if (total <= 24) {
                Row(track, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(total) { index ->
                        Box(Modifier.weight(1f).fillMaxHeight()
                            .background(if (index < done) ProfileWhite else muted, CircleShape))
                    }
                }
            } else {
                Box(track.clip(CircleShape).background(muted)) {
                    Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(ProfileWhite))
                }
            }
            Text("$count   •   ${(100 * fraction).roundToInt()}%", color = ProfileWhite,
                style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

@Composable
internal fun TrophyAction(
    glyph: XboxGlyph, label: String, modifier: Modifier = Modifier,
    compact: Boolean = false, onClick: () -> Unit,
) {
    val usingController by ControllerManager.isControllerActive.collectAsStateWithLifecycle()
    Row(modifier.clip(CircleShape).background(Color.Black.copy(alpha = .58f))
        .border(1.dp, Color.White.copy(alpha = .16f), CircleShape)
        .clickable(onClickLabel = label, onClick = onClick).padding(horizontal = 13.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (usingController) XboxButtonGlyphBadge(glyph, Modifier.size(22.dp).testTag("trophy_action_glyph"),
            followController = true)
        if (!compact || !usingController) Text(label, style = MaterialTheme.typography.labelLarge,
            color = Color.White, maxLines = 1)
    }
}

@Composable
private fun MedalShelf(
    awards: List<FranchiseProgress>, inset: Dp, width: Dp, focusedNode: String?, navigating: Boolean,
    shelfActive: Boolean, kind: TrophyCategory,
    focus: (Int) -> Unit, replay: (Int) -> Unit, inspect: (Int) -> Unit,
    sampleIds: Set<Int>, individual: Boolean = false, verticalMove: (Int) -> Boolean,
) {
    val colors = MaterialTheme.nuvio.colors
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    ProvideControllerRowLazyListState(state) {
        LazyRow(modifier = Modifier.fillMaxWidth().then(if (individual) Modifier.nuvioDesktopDragScroll(state) else Modifier), state = state, contentPadding = PaddingValues(horizontal = inset, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            itemsIndexed(awards, key = { _, item -> item.id }) { index, item ->
                fun move(delta: Int): Boolean {
                    val target = awards.getOrNull(index + delta) ?: return false
                    return ControllerFocusEngine.navigateLazyRowIndex(state, index + delta, awards.size,
                        delta > 0, scope, "trophy_${target.id}")
                }
                val sample = item.id in sampleIds
                val choose = { focus(item.id); inspect(item.id) }
                val interactions = remember { MutableInteractionSource() }
                val hovered by interactions.collectIsHoveredAsState()
                val focusKey = "trophy_${item.id}"
                val active = shelfActive && if (navigating) focusedNode == focusKey else hovered
                LaunchedEffect(active, item.id, navigating) {
                    if (active && !navigating) {
                        kotlinx.coroutines.delay(85)
                        focus(item.id)
                    }
                }
                Column(Modifier.width(width).testTag(focusKey).controllerFocusable(
                    id = focusKey, groupKey = "trophy_shelf_$kind", isDefaultFocus = (individual || kind == TrophyCategory.Films) && index == 0,
                    posterFocus = true, hideFocusRing = !individual, focusInside = true, focusScale = 1f,
                    shape = ProfileCardShape,
                    selectLabel = item.name, onFocused = { focus(item.id) }, onSelect = choose,
                    onMoveUp = { verticalMove(-1) }, onMoveDown = { verticalMove(1) }, onMoveLeft = { move(-1) }, onMoveRight = { move(1) },
                    secondaryActionLabel = if (sample) null else stringResource(Res.string.cinema_replay),
                    onSecondaryAction = if (sample) null else { { replay(item.id) } },
                ).clip(ProfileCardShape)
                    .then(if (individual) Modifier.background(ProfilePanelBrush) else Modifier)
                    .background(if (active) ProfileControlFill else Color.Transparent)
                    .then(if (active && (!individual || !navigating)) Modifier.border(1.dp, colors.textPrimary.copy(alpha = .42f), ProfileCardShape) else Modifier)
                    .clickable(
                        interactionSource = interactions,
                        indication = LocalIndication.current,
                        onClick = choose,
                    )
                    .padding(horizontal = 5.dp, vertical = if (individual) 12.dp else 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    val depth by animateFloatAsState(if (active) 1f else 0f, tween(210), label = "medalDepth")
                    PlatinumEmblem(item, Modifier.size(if (individual) (width * .78f).coerceAtMost(132.dp) else width * .92f)
                        .graphicsLayer {
                            scaleX = .91f + depth * .09f
                            scaleY = scaleX
                            translationY = -size.height * .026f * depth
                            alpha = .78f + .22f * depth
                        }
                        .testTag("trophy_medal_${item.id}"))
                    Spacer(Modifier.height(2.dp))
                    Text(item.name, color = if (active) colors.accent else colors.textSecondary,
                        style = if (individual) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
