package com.nuvio.app

import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.app.controller.controllerFocusable
import com.nuvio.app.core.ui.*
import com.nuvio.app.features.cinema.cinemaImageUrl
import com.nuvio.app.features.details.MetaDetailsRepository
import com.nuvio.app.features.player.formatPlaybackTime
import com.nuvio.app.features.profiles.*
import com.nuvio.app.features.trakt.toTraktImageUrl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.*

private val groupGreen = Color(0xFF8EDCB9)
private val groupImdb = Regex("tt[0-9]{1,12}")
private val groupTmdb = Regex("tmdb:[0-9]{1,10}")
private val groupArtworkRequests = Semaphore(3)

internal fun JsonObject.yes(key: String) = str(key) == "true"
internal fun JsonObject.groupAliases() = (this["aliases"] as? JsonArray).orEmpty().map { it.jsonPrimitive.content }

internal fun catalogArt(ref: String, type: String = "background"): String? = when {
    groupImdb.matches(ref) -> "https://images.metahub.space/$type/medium/$ref/img"
    else -> profileImagePath(ref)?.let { cinemaImageUrl(it, if (type == "poster") "w500" else "w1280") }
}

@Composable
private fun titleArt(item: JsonObject, type: String): String? {
    val media = item.str("media")
    catalogArt(media, type)?.let { return it }
    val kind = item.str("kind")
    if (!groupTmdb.matches(media) || kind !in listOf("series","movie")) return null
    return key(media, kind, type) {
        produceState<String?>(null) {
            try {
                val details = groupArtworkRequests.withPermit { MetaDetailsRepository.fetch(kind, media) }
                value = when (type) {
                    "poster" -> details?.poster
                    "logo" -> details?.logo
                    else -> details?.background
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { /* Keep the title visible when the catalog is offline. */ }
        }.value
    }
}

@Composable
internal fun groupPerson(member: JsonObject, rooms: SocialRooms): SocialPerson {
    val avatars by AvatarRepository.avatars.collectAsState()
    val aliases = member.groupAliases()
    val friend = rooms.friends.firstOrNull { it.slug.lowercase() in aliases }
    val slug = friend?.slug ?: member.str("name")
    val info = rooms.directorySnapshot.obj(slug.lowercase())
    val photo = SocialProfileAvatar(member.str("avatar").ifBlank { info.str("avatar") },
        member.str("photo").ifBlank { info.str("photo") }.toTraktImageUrl()).photo(avatars)
    return SocialPerson(slug, friend?.displayName ?: member.str("name"), photo.orEmpty())
}

@Composable
private fun GroupFaces(rooms: SocialRooms, members: List<JsonObject>) {
    Row(horizontalArrangement = Arrangement.spacedBy((-7).dp), verticalAlignment = Alignment.CenterVertically) {
        members.take(4).forEach {
            SocialAvatar(groupPerson(it, rooms), 30.dp, Modifier.border(2.dp, ProfileCardSurface, CircleShape))
        }
        if (members.size > 4) Box(Modifier.size(30.dp).background(ProfileDrawerSurface, CircleShape)
            .border(2.dp, ProfileCardSurface, CircleShape), contentAlignment = Alignment.Center) {
            Text("+${members.size-4}", color = ProfileWhite, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
internal fun GroupPicture(ref: String, size: Dp) {
    val avatars by AvatarRepository.avatars.collectAsState()
    val url = if (ref.startsWith("avatar:")) avatars.firstOrNull { it.id == ref.removePrefix("avatar:") }
        ?.let(::avatarImageUrl) else catalogArt(ref)
    Box(Modifier.size(size).clip(CircleShape).background(ProfileDrawerSurface)
        .border(1.dp, Color.White.copy(.25f), CircleShape), contentAlignment = Alignment.Center) {
        Icon(Icons.Filled.People, null, Modifier.size(size * .5f), tint = ProfileWhite)
        if (url != null) NuvioAsyncImage(url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
private fun Modifier.groupClickable(id: String, label: String, open: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    return testTag(id).controllerFocusable(id = id, shape = ProfileCardShape, selectLabel = label, onSelect = open)
        .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClickLabel = label, onClick = open)
        .border(1.dp, if (hovered) ProfileWhite.copy(.7f) else Color.Transparent, ProfileCardShape)
}

@Composable
internal fun GroupHeader(rooms: SocialRooms, group: JsonObject, open: (() -> Unit)? = null,
    hero: Boolean = false, actions: @Composable RowScope.() -> Unit = {}) {
    val members = group.roomRows("members").filter { it.yes("accepted") }
    val live = group.str("room").isNotBlank()
    val title = group.str("name")
    val background = catalogArt(group.str("cover")) ?: titleArt(group.obj("progress"), "background")
    val picture = group.str("picture").ifBlank { group.str("cover") }
    val click = if (open != null) Modifier.groupClickable("social_group_card_" + group.str("id"), "Abrir $title", open) else Modifier
    BoxWithConstraints(Modifier.fillMaxWidth().then(click).socialCard()) {
        val narrow = maxWidth < 560.dp
        if (background != null) {
            NuvioAsyncImage(background, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop, alignment = Alignment.Center)
            Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
                0f to ProfileCardSurface, .34f to ProfileCardSurface.copy(.92f),
                .73f to ProfileCardSurface.copy(.24f), 1f to ProfileCardSurface.copy(.36f)
            )).background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(.42f)))))
        }
        Column(Modifier.fillMaxWidth().padding(if (hero) 22.dp else 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(15.dp)) {
                GroupPicture(picture, if (hero) 68.dp else 54.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(title, color = ProfileWhite, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        style = if (hero) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge)
                    if (!group.yes("accepted")) RoomHint("Convite de " + group.str("creator"))
                    else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        if (!narrow) GroupFaces(rooms, members)
                        RoomHint(if (members.size == 1) "1 integrante" else "${members.size} integrantes")
                        val online = members.count { it.yes("online") }
                        if (online > 0) RoomHint("●  $online online", color = groupGreen)
                    }
                    if (live) RoomHint(group.str("title").let { if (it.isBlank()) "Sala de espera aberta" else "Assistindo agora  ·  $it" },
                        color = ProfileWhite)
                }
                if (open != null) Box(Modifier.size(32.dp).background(Color.Black.copy(.55f), CircleShape),
                    contentAlignment = Alignment.Center) {
                    Icon(if (live) Icons.Filled.PlayArrow else Icons.Outlined.ChevronRight, null, tint = ProfileWhite)
                }
            }
            if (open == null) Row(Modifier.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
        }
    }
}

@Composable
internal fun GroupResume(progress: JsonObject, enabled: Boolean, resume: () -> Unit) {
    val position = progress.str("position").toLongOrNull() ?: return
    val duration = progress.str("duration").toLongOrNull() ?: 0L
    val art = titleArt(progress, "background")
    val logo = titleArt(progress, "logo")
    val episode = progress.str("episode").takeIf { it.isNotBlank() }?.let { "T${progress.str("season")} E$it  ·  " }.orEmpty()
    Row(Modifier.fillMaxWidth().socialCard(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.fillMaxWidth(.29f).height(112.dp).background(ProfileDrawerSurface), contentAlignment = Alignment.Center) {
            if (art != null) NuvioAsyncImage(art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            if (logo != null) {
                Box(Modifier.matchParentSize().background(Color.Black.copy(.34f)))
                NuvioAsyncImage(logo, null, Modifier.fillMaxWidth(.69f).heightIn(max = 64.dp), contentScale = ContentScale.Fit)
            }
        }
        Column(Modifier.weight(1f).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            RoomHeading(progress.str("name"))
            RoomHint(episode + formatPlaybackTime(position) + if (duration > 0) " / " + formatPlaybackTime(duration) else "")
            if (duration > 0) NuvioProgressBar(position.toFloat() / duration, Modifier.padding(top = 4.dp),
                trackColor = Color.White.copy(.16f), fillColor = ProfileWhite)
        }
        ProfileAction("group_resume", "Retomar", Modifier.padding(end = 14.dp), icon = Icons.Filled.PlayArrow,
            enabled = enabled, background = ProfileActionBackground.Subtle, action = resume)
    }
}

@Composable
internal fun GroupShelf(titles: List<JsonObject>, canPlay: Boolean, idle: Boolean,
    onPlay: (JsonObject) -> Unit, onTitle: (String,String,String) -> Unit, remove: (JsonObject) -> Unit) {
    var menu by remember { mutableStateOf<JsonObject?>(null) }
    var confirm by remember { mutableStateOf(false) }
    val style = rememberPosterCardStyleUiState()
    val width = style.widthDp.coerceIn(116, 160)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(13.dp), contentPadding = PaddingValues(4.dp)) {
        items(titles, key = { it.str("kind") + ":" + it.str("media") }) { item ->
            val title = item.str("name")
            val poster = titleArt(item, "poster")
            val openOptions = { menu = item; confirm = false }
            Column(Modifier.width(width.dp)) {
                NuvioPosterCard(title, poster, modifier = Modifier.testTag("group_poster_" + item.str("media")),
                    basePosterWidthDp = width, showTitleBelow = false, onClick = openOptions, onLongClick = openOptions)
                Row(verticalAlignment = Alignment.Top) {
                    Text(title, Modifier.weight(1f).padding(top = 6.dp), color = ProfileWhite,
                        style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    ProfileAction("group_options_${item.str("kind")}_${item.str("media")}", "Opções de $title",
                        icon = Icons.Filled.MoreHoriz, iconOnly = true, action = openOptions)
                }
            }
        }
    }
    menu?.takeIf { it in titles }?.let { item ->
        fun close() { menu = null; confirm = false }
        DialogSurface(::close, title = item.str("name")) {
            if (confirm) {
                RoomHint("Remover este título da lista de todos os integrantes?")
                DialogButtons {
                    DialogButton("Cancelar", ::close)
                    DialogButton("Remover", { close(); remove(item) }, enabled = idle, style = DialogButtonStyle.Destructive)
                }
            } else {
                DialogButton("Assistir juntos", { close(); onPlay(item) }, Modifier.fillMaxWidth(), enabled = canPlay,
                    style = DialogButtonStyle.Primary)
                DialogButton("Ver detalhes", { close(); onTitle(item.str("kind"), item.str("media"), item.str("name")) },
                    Modifier.fillMaxWidth())
                DialogButton("Remover da lista", { confirm = true }, Modifier.fillMaxWidth(), enabled = idle)
            }
        }
    }
}
