package com.apex.app

import com.apex.app.core.ui.tvFocusScroll

import apex.composeapp.generated.resources.Res
import apex.composeapp.generated.resources.party_title
import org.jetbrains.compose.resources.stringResource

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import com.apex.app.features.cinema.MedalRank
import com.apex.app.core.ui.listTopFade
import com.apex.app.features.cinema.PlatinumEmblem
import com.apex.app.features.cinema.seriesId
import com.apex.app.features.cinema.seriesKey
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.apex.app.controller.controllerFocusable
import androidx.compose.ui.draw.rotate
import com.apex.app.core.ui.ApexAsyncImage
import com.apex.app.core.ui.ApexDropdownChip
import com.apex.app.core.ui.ApexDropdownOption
import com.apex.app.core.ui.ApexScreen
import com.apex.app.features.tmdb.TmdbMetadataService
import com.apex.app.features.tmdb.TmdbSettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject

internal data class SocialPerson(val slug: String, val name: String, val photo: String) {
    val displayName get() = name.ifBlank { slug }
}

internal fun JsonObject.toSocialPerson(): SocialPerson? =
    obj("ids").str("slug").ifBlank { str("username") }.takeIf { it.isNotBlank() }?.let { slug ->
        SocialPerson(slug, str("name"), traktProfileAvatarUrl())
    }

@Composable
private fun SocialFrame(topChromePadding: Dp, content: @Composable ColumnScope.(Boolean) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(ProfileBackground).padding(top = topChromePadding),
        contentAlignment = Alignment.TopCenter) {
        val width = minOf(maxWidth, maxHeight * (16f / 9f))
        val inset = (width * .048f).coerceIn(16.dp, 88.dp)
        Column(
            Modifier.width(width).fillMaxHeight().testTag("social_content")
                .padding(start = inset, top = 12.dp, end = inset),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { content(width >= 740.dp) }
    }
}

@Composable
internal fun SocialStatusPage(topChromePadding: Dp = 0.dp, content: @Composable ColumnScope.() -> Unit) {
    SocialFrame(topChromePadding) {
        Column(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 680.dp).fillMaxWidth()
            .verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
internal fun SocialTabsFrame(
    topChromePadding: Dp,
    feedSelected: Boolean,
    onTab: (Boolean) -> Unit,
    partyContent: (@Composable (() -> Unit) -> Unit)?,
    groupContent: (@Composable (() -> Unit) -> Unit)? = null,
    content: @Composable ColumnScope.(Boolean) -> Unit,
) {
    var inParty by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var inGroups by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val rooms = LocalSocialRooms.current
    LaunchedEffect(rooms?.showOnNextVisit, partyContent != null) {
        if (rooms?.showOnNextVisit == true && partyContent != null) {
            inGroups = false
            inParty = true
            rooms.showOnNextVisit = false
        }
    }
    val groupsSelected = inGroups && groupContent != null
    val selected = inParty && partyContent != null
    LaunchedEffect(partyContent != null) { if (partyContent == null) inParty = false }
    SocialFrame(topChromePadding) { wide ->
        Text("Social", color = ProfileWhite, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth().tvFocusScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            SocialTab("Feed", !selected && !groupsSelected && feedSelected) { inGroups = false; inParty = false; onTab(true) }
            SocialTab("Amigos", !selected && !groupsSelected && !feedSelected) { inGroups = false; inParty = false; onTab(false) }
            if (groupContent != null) SocialTab("Grupos", groupsSelected) { inGroups = true; inParty = false }
            if (partyContent != null) SocialTab(when {
                groupContent == null -> stringResource(Res.string.party_title)
                rooms?.room?.isNotBlank() == true -> "Sessão atual"
                else -> "Sessão rápida"
            }, selected) { inGroups = false; inParty = true }
        }
        if (groupsSelected && groupContent != null) {
            groupContent { inGroups = false; inParty = true }
        } else if (selected && partyContent != null) {
            CompositionLocalProvider(com.apex.app.features.party.LocalSocialParty provides true) {
                partyContent { inParty = false }
            }
        } else content(wide)
    }
}

@Composable
internal fun SocialBoard(
    feedSelected: Boolean,
    group: String,
    query: String,
    searched: Boolean,
    people: List<SocialPerson>,
    events: List<SocialEvent>,
    watching: List<SocialEvent>,
    directory: Map<String, SocialPerson>,
    busy: Boolean,
    message: String,
    listState: LazyListState,
    onTab: (Boolean) -> Unit,
    onGroup: (String) -> Unit,
    onQuery: (String) -> Unit,
    onSearch: () -> Unit,
    onPrevious: (() -> Unit)?,
    onMore: (() -> Unit)?,
    onPerson: (String) -> Unit,
    onTitle: (String, String, String) -> Unit,
    topChromePadding: Dp = 0.dp,
    friendshipLevels: Map<String, FriendshipLevel> = emptyMap(),
    partyContent: (@Composable (() -> Unit) -> Unit)? = null,
    onPartyVisibilityChanged: (Boolean) -> Unit = {},
    apexWatching: Map<String, SocialPlayback> = emptyMap(),
) {
    val liveByPerson = linkedMapOf<String, LiveActivity>()
    watching.forEach { liveByPerson[it.person.lowercase()] = LiveActivity(it.person, it) }
    apexWatching.forEach { (slug, playback) ->
        val artwork = playback.media.takeIf { it.isNotBlank() }?.let {
            SocialEvent(slug, "", "Assistindo agora", playback.title, it, if (playback.series) "series" else "movie")
        }
        liveByPerson[slug.lowercase()] = LiveActivity(slug, artwork, playback)
    }
    val live = liveByPerson.values.toList()
    fun person(slug: String) = directory[slug] ?: SocialPerson(slug, "", "")
    val party: (@Composable (() -> Unit) -> Unit)? = partyContent?.let { panel ->
        { close ->
            DisposableEffect(Unit) {
                onPartyVisibilityChanged(true)
                onDispose { onPartyVisibilityChanged(false) }
            }
            panel(close)
        }
    }
    val rooms = LocalSocialRooms.current
    val groups: (@Composable (() -> Unit) -> Unit)? = if (rooms == null || party == null) null else {
        { openSession ->
            DisposableEffect(rooms) {
                onPartyVisibilityChanged(true)
                onDispose { onPartyVisibilityChanged(false) }
            }
            SocialGroupsPage(rooms, openSession, friendshipLevels)
        }
    }
    SocialTabsFrame(topChromePadding, feedSelected, onTab, party, groups) { wide ->
        if (!feedSelected) {
            val searching = group == "Buscar"
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ApexDropdownChip(
                    title = "Filtrar amigos",
                    label = if (searching) "Amigos mútuos" else group,
                    selectedKey = group,
                    options = listOf("Amigos mútuos", "Seguindo", "Seguidores").map { ApexDropdownOption(it, it) },
                    onSelected = { onGroup(it.key) },
                    profileStyle = true,
                )
                Spacer(Modifier.weight(1f))
                ProfileAction("social_people_search", if (searching) "Fechar busca" else "Buscar pessoas",
                    icon = if (searching) Icons.Outlined.Close else Icons.Outlined.Search,
                    iconOnly = true, background = ProfileActionBackground.Subtle) {
                    onGroup(if (searching) "Amigos mútuos" else "Buscar")
                }
            }
            if (searching) {
                Row(Modifier.widthIn(max = 440.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) {
                        ProfileTextField("social_people_query", "Buscar pelo @ do Trakt", query, submit = onSearch, change = onQuery)
                    }
                    ProfileAction("social_people_submit", "Buscar", enabled = query.isNotBlank(), action = onSearch)
                }
            }
        }
        if (message.isNotBlank()) Text(message, color = ProfileMuted, style = MaterialTheme.typography.bodySmall)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ApexScreen(Modifier.weight(1f).listTopFade(listState, ProfileBackground),
                    horizontalPadding = 0.dp, topPadding = 0.dp, bottomPadding = 0.dp,
                    listState = listState, transparentBackground = true, showDesktopScrollbar = false) {
                    if (feedSelected) {
                        if (!wide) item("live") { SocialWatching(live, ::person, onPerson) }
                        if (!busy && events.isEmpty()) item("empty_feed") {
                            SocialEmpty("Nenhuma atividade recente das contas que você segue.")
                        }
                        items(events.take(50), key = { it.feedKey() }) { event ->
                            Box(Modifier.animateItem(fadeInSpec = tween(160), placementSpec = tween(200))) {
                                SocialActivityCard(event, person(event.person), wide, onPerson, onTitle)
                            }
                        }
                    } else {
                        if (!busy && people.isEmpty()) item("empty_friends") {
                            SocialEmpty(when (group) {
                                "Buscar" -> if (searched) "Perfil não encontrado. Confira o @ do Trakt." else "Digite o @ de uma pessoa no Trakt."
                                "Seguindo" -> "Você ainda não segue ninguém."
                                "Seguidores" -> "Você ainda não tem seguidores."
                                else -> "Você ainda não tem amigos mútuos."
                            })
                        }
                        val columns = if (wide) 2 else 1
                        items(people.chunked(columns), key = { it.first().slug }) { row ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                row.forEach { person ->
                                    SocialFriendCard(
                                        person,
                                        liveByPerson[person.slug.lowercase()],
                                        friendshipLevels[person.slug],
                                        Modifier.weight(1f).height(98.dp),
                                    ) { onPerson(person.slug) }
                                }
                                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                    if (!busy && (onPrevious != null || onMore != null)) item("paging") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            onPrevious?.let { ProfileAction("social_previous", "Anterior", action = it) }
                            onMore?.let { ProfileAction("social_more", "Mais pessoas", trailingIcon = Icons.Outlined.ChevronRight, action = it) }
                        }
                    }
                }
                if (wide && feedSelected) {
                    Box(Modifier.weight(.57f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(bottom = 42.dp)) {
                        SocialWatching(live, ::person, onPerson)
                    }
                }
            }
            if (busy) LinearProgressIndicator(
                Modifier.fillMaxWidth().height(2.dp).testTag("social_loading"),
                color = ProfileMuted, trackColor = ProfileCardSurface,
            )
        }
    }
}

@Composable
private fun SocialTab(label: String, active: Boolean, action: () -> Unit) =
    ApexSectionTab("social_tab_$label", "social_tabs", label, active, action)

@Composable
internal fun ApexSectionTab(id: String, group: String, label: String, active: Boolean, action: () -> Unit) {
    Box(Modifier.heightIn(min = 34.dp).controllerFocusable(
        id = id, groupKey = group, isDefaultFocus = active,
        shape = ProfileActionShape, selectLabel = label, onSelect = action,
    ).clip(ProfileActionShape).clickable(role = Role.Tab, onClick = action).semantics { selected = active }
        .padding(horizontal = 7.dp), contentAlignment = Alignment.Center) {
        Text(label, Modifier.padding(bottom = 3.dp), color = if (active) ProfileWhite else ProfileMuted,
            style = MaterialTheme.typography.bodyMedium, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
        if (active) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp)
            .width(26.dp).height(2.dp).background(ProfileWhite, CircleShape))
    }
}

@Composable
private fun SocialEmpty(message: String) {
    Text(message, Modifier.fillMaxWidth().background(ProfilePanelBrush, ProfileCardShape)
        .padding(horizontal = 16.dp, vertical = 18.dp), color = ProfileMuted, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun SocialFriendCard(
    person: SocialPerson,
    watching: LiveActivity?,
    friendship: FriendshipLevel?,
    modifier: Modifier,
    open: () -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    Box(
        modifier
            .testTag("social_friend_${person.slug}")
            .controllerFocusable(id = "social_friend_${person.slug}", shape = ProfileCardShape,
                selectLabel = person.displayName, onSelect = open)
            .socialCard()
            .background(if (hovered) ProfileControlFill else Color.Transparent)
            .clickable(
                interactionSource = interactions,
                indication = null,
                onClickLabel = "Abrir perfil",
                role = Role.Button,
                onClick = open,
            )
            .padding(horizontal = 12.dp, vertical = 11.dp),
    ) {
        Row(
            Modifier.fillMaxSize().padding(end = 34.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (friendship == null) SocialAvatar(person, 42.dp)
            else FriendshipAvatar(person, friendship, 76.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(Modifier.fillMaxWidth().height(24.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f, fill = false)) { SocialTitle(person.displayName) }
                    if (friendship != null) {
                        val gold = Color(0xFFF1CD91)
                        Text("Nível ${friendship.level}",
                            Modifier.testTag("social_friendship_${person.slug}")
                                .background(gold.copy(alpha = .11f), CircleShape)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            color = gold, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
                SocialCaption("@${person.slug}")
                if (watching != null) SocialCaption(watching.playback?.localized()?.label ?: "Assistindo a ${watching.event?.displayTitle().orEmpty()}")
            }
        }
        Box(
            Modifier.align(Alignment.CenterEnd).size(26.dp).background(ProfileControlFill, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.ChevronRight, null, Modifier.size(16.dp), tint = ProfileWhite)
        }
    }
}

private data class LiveActivity(val slug: String, val event: SocialEvent?, val playback: SocialPlayback? = null)

@Composable
private fun SocialWatching(rows: List<LiveActivity>, person: (String) -> SocialPerson, onPerson: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().testTag("social_watching_card").socialCard().padding(horizontal = 13.dp, vertical = 12.dp)) {
        Text("Assistindo agora", color = ProfileWhite, style = MaterialTheme.typography.titleMedium)
        if (rows.isEmpty()) {
            Text("Ninguém assistindo agora.", Modifier.padding(top = 10.dp), color = ProfileMuted,
                style = MaterialTheme.typography.bodySmall)
        }
        rows.forEachIndexed { index, activity ->
            if (index > 0) HorizontalDivider(color = ProfileWhite.copy(alpha = .08f))
            key(activity.slug.lowercase()) {
                val author = person(activity.slug)
                val open = { onPerson(author.slug) }
                val interactions = remember { MutableInteractionSource() }
                val hovered by interactions.collectIsHoveredAsState()
                val highlight by animateFloatAsState(if (hovered) .065f else 0f, tween(130))
                Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(vertical = 6.dp)
                    .controllerFocusable(id = "social_live_${author.slug}",
                        shape = ProfileCardShape, selectLabel = author.displayName, onSelect = open)
                    .clip(ProfileCardShape).background(Color.White.copy(alpha = highlight))
                    .clickable(interactionSource = interactions, indication = null, onClick = open)
                    .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SocialAvatar(author, 32.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val current = activity.playback?.localized()
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(author.displayName, Modifier.weight(1f, fill = false), color = ProfileWhite,
                                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (current?.paused == true) SocialCaption("Pausado")
                        }
                        Text(current?.title ?: activity.event?.displayTitle().orEmpty(), color = ProfileMuted,
                            style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    activity.event?.let { SocialArtwork(it, 58.dp) }
                }
            }
        }
    }
}

@Composable
private fun SocialActivityCard(
    event: SocialEvent,
    person: SocialPerson,
    wide: Boolean,
    onPerson: (String) -> Unit,
    onTitle: (String, String, String) -> Unit,
) {
    val id = event.feedKey()
    var expanded by androidx.compose.runtime.saveable.rememberSaveable(id) { mutableStateOf(false) }
    val count = event.items.size
    val batch = count > 1
    val openPerson = { onPerson(person.slug) }
    fun openTitle(item: SocialEvent, title: String) {
        if (item.type == "medal") onPerson(item.person) else onTitle(item.type, item.id, title)
    }
    val heading = if (batch) when (event.kind) {
        "Lista" -> "${person.displayName} adicionou $count títulos à lista"
        "Conquista" -> "${person.displayName} ganhou $count conquistas"
        else -> "${person.displayName} · $count atividades"
    } else event.displayTitle()
    val action = when {
        !batch -> heading
        expanded -> "Recolher atividades"
        else -> "Expandir atividades"
    }
    val open: () -> Unit = { if (batch) expanded = !expanded else openTitle(event, heading) }
    val interactions = remember(id) { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    val highlight by animateFloatAsState(if (hovered) .065f else 0f, tween(130))
    Column(Modifier.fillMaxWidth().socialCard()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 84.dp)
            .background(Color.White.copy(alpha = highlight))
            .clickable(interactionSource = interactions, indication = null, onClickLabel = action, onClick = open)
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SocialAvatar(person, 46.dp, Modifier.controllerFocusable(id = "social_actor_$id", shape = CircleShape,
                selectLabel = person.displayName, onSelect = openPerson)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null,
                    onClickLabel = "Abrir perfil", onClick = openPerson))
            Row(Modifier.weight(1f).controllerFocusable(id = "social_event_$id", shape = ProfileCardShape,
                focusInside = true, selectLabel = action, onSelect = open)
                .padding(horizontal = 11.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (!batch) {
                        val activity = when (event.kind) {
                            "Conquista" -> "ganhou ${event.note}"
                            "Assistiu" -> "assistiu a"
                            "Nota" -> "avaliou"
                            "Lista" -> "adicionou à lista"
                            else -> event.kind
                        }
                        SocialCaption("${person.displayName} $activity")
                    }
                    SocialTitle(heading, maxLines = 2)
                    val details = listOfNotNull(socialDate(event.date),
                        event.note.takeIf { !batch && it.isNotBlank() && event.kind != "Conquista" })
                    if (details.isNotEmpty()) SocialCaption(details.joinToString(" · "))
                }
                when {
                    batch -> Icon(Icons.Outlined.ChevronRight,
                        null, Modifier.size(22.dp).rotate(if (expanded) -90f else 90f), tint = ProfileMuted)
                    event.type == "medal" -> FeedMedal(event, 64.dp)
                    wide -> SocialArtwork(event, 114.dp)
                }
            }
        }
        if (batch && expanded) {
            event.items.forEachIndexed { index, item ->
                val title = item.displayTitle()
                val detail = listOf(item.episode, item.note).filter { it.isNotBlank() }.distinct().joinToString(" · ")
                val select = { openTitle(item, title) }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = ProfileWhite.copy(alpha = .07f))
                Row(Modifier.fillMaxWidth().heightIn(min = 46.dp)
                    .controllerFocusable(id = "social_group_${id}_$index", shape = ProfileCardShape,
                        focusInside = true, selectLabel = title, onSelect = select)
                    .clickable(onClick = select).padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (item.type == "medal") FeedMedal(item, 36.dp)
                    else Text((index + 1).toString(), Modifier.width(24.dp), style = MaterialTheme.typography.labelMedium, color = ProfileMuted)
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.bodyMedium, color = ProfileWhite,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (detail.isNotBlank()) SocialCaption(detail)
                    }
                    Icon(Icons.Outlined.ChevronRight, null, Modifier.size(16.dp), tint = ProfileMuted)
                }
            }
        }
    }
}

@Composable
internal fun SocialAvatar(person: SocialPerson, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(CircleShape).background(ProfileDrawerSurface), contentAlignment = Alignment.Center) {
        LocalDemoPortraits.current[person.name]?.let { portrait ->
            androidx.compose.foundation.Image(portrait, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            return@Box
        }
        var loaded by remember(person.photo) { mutableStateOf(false) }
        if (!loaded) {
            val initials = person.displayName.split(" ").filter { it.isNotBlank() }.take(2)
                .joinToString("") { it.take(1).uppercase() }
            Text(initials, color = ProfileMuted, style = MaterialTheme.typography.labelMedium)
        }
        if (person.photo.isNotBlank()) {
            ApexAsyncImage(person.photo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, desktopAnimation = com.apex.app.core.ui.ApexDesktopAnimation.Always,
                onSuccess = { loaded = true }, onError = { loaded = false })
        }
    }
}

@Composable
private fun FeedMedal(event: SocialEvent, size: Dp) {
    val rank = event.medalLevel?.let { MedalRank.entries.getOrNull(it - 1) }
        ?: MedalRank.entries.firstOrNull { socialRank((it.ordinal + 1).toString()) == event.note }
        ?: return
    val collectionId = if (event.id.startsWith("series:")) {
        seriesKey("series", event.id.removePrefix("series:"))?.let(::seriesId)
    } else event.id.toIntOrNull()
    key(collectionId, rank) {
        PlatinumEmblem(true, 1f, Modifier.size(size), collectionId ?: 0, rank = rank)
    }
}

@Composable
private fun SocialArtwork(event: SocialEvent, width: Dp) = key(event.type, event.id, event.artwork) {
    // A new media item must start without the previous item's resolved backdrop.
    val artwork by produceState(event.artwork) {
        if (event.artwork == null) {
            try {
                val settings = TmdbSettingsRepository.snapshot()
                if (settings.enabled) value = TmdbMetadataService.fetchLocalizedBackdrop(event.id, event.type, settings.language)
            } catch (e: CancellationException) { throw e } catch (_: Exception) { /* Artwork is optional. */ }
        }
    }
    if (artwork != null) {
        Box(Modifier.width(width).aspectRatio(16f / 9f).clip(ProfileCardShape).background(ProfileDrawerSurface),
            contentAlignment = Alignment.Center) {
            val image = artwork
            if (image != null) ApexAsyncImage(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    } else Spacer(Modifier.width(width).aspectRatio(16f / 9f))
}

@Composable
private fun SocialTitle(text: String, maxLines: Int = 1) {
    Text(text, color = ProfileWhite, style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun SocialCaption(text: String) {
    Text(text, color = ProfileMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

internal fun Modifier.socialCard() = clip(ProfileCardShape).background(ProfilePanelBrush)
    .border(1.dp, Color.White.copy(alpha = .035f), ProfileCardShape)
