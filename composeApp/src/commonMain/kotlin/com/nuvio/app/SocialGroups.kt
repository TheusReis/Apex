package com.nuvio.app

import androidx.compose.foundation.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.nuvio.app.core.ui.Menu
import com.nuvio.app.core.ui.MenuItem
import com.nuvio.app.features.profiles.AvatarRepository
import com.nuvio.app.features.trakt.toTraktImageUrl
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.PlatformBackHandler
import com.nuvio.app.features.party.PartyMedia
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonPrimitive

@Composable
internal fun SocialGroupsPage(rooms: SocialRooms, onTitle: (String,String,String) -> Unit, openSession: () -> Unit,
    levels: Map<String, FriendshipLevel> = emptyMap()) {
    val id = rooms.selectedGroup
    val group = rooms.groups.firstOrNull { it.str("id") == id && it.yes("accepted") }
    var mode by remember(rooms, id) { mutableStateOf("") }
    var removing by remember(rooms, id) { mutableStateOf("") }
    var name by remember(rooms) { mutableStateOf("") }
    val catalog by AvatarRepository.avatars.collectAsState()
    val memberSlugs = group?.roomRows("members").orEmpty().filter { it.yes("accepted") && !it.yes("self") }
        .map { it.groupAliases().firstOrNull() ?: it.str("name").lowercase() }
    if (mode == "people" && group != null) DisposableEffect(rooms, id) {
        rooms.directory(true)
        onDispose { rooms.directory(false) }
    }
    val memberLevels by produceState(levels, id, memberSlugs, mode == "people") {
        value = levels
        if (mode == "people") try {
            value = levels + rooms.groupLevels(memberSlugs.filterNot { it in levels })
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { /* Keep the profile photos when levels are unavailable. */ }
    }
    val state by rooms.services.state.collectAsState()
    val idle = !rooms.busy && !state.busy
    fun back() {
        rooms.problem = ""
        if (removing.isNotEmpty()) {
            removing = ""
            return
        }
        if (mode.isNotEmpty()) mode = "" else rooms.selectedGroup = ""
    }
    PlatformBackHandler(mode.isNotEmpty() || id.isNotEmpty(), ::back)
    LaunchedEffect(rooms, id) {
        while (true) {
            rooms.refreshGroups()
            delay(10_000)
        }
    }
    fun create() {
        if (name.isNotBlank() && idle) rooms.act("group_create", "name", name.trim()) { name = "" }
    }
    val scroll = key(id, mode) { rememberLazyListState() }
    LazyColumn(Modifier.fillMaxSize(), state = scroll, contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (rooms.offline || rooms.problem.isNotBlank()) item {
            RoomHint(if (rooms.offline) "Grupos indisponíveis. Tentando reconectar…" else rooms.problem, color = Color(0xFFFFB6AD))
        }
        if (group == null) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.weight(1f)) { RoomHeading("Meus grupos") }
                    if (mode != "create") ProfileAction("group_new", "Criar grupo", icon = Icons.Filled.Add,
                        background = ProfileActionBackground.Primary) { mode = "create" }
                }
            }
            if (mode == "create") item {
                Row(Modifier.fillMaxWidth().roomPanel(), horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { RoomInput(name, "Nome do grupo", { name = it.take(48) }, ::create) }
                    RoomAction("Cancelar", run = ::back)
                    RoomAction("Criar", true, idle && name.isNotBlank(), run = ::create)
                }
            }
            if (rooms.groups.isEmpty() && !rooms.offline) item {
                RoomHint(if (rooms.groupsLoaded) "Crie um grupo para reunir amigos, escolher títulos e retomar sessões juntos."
                    else "Carregando grupos…")
            }
            items(rooms.groups, key = { it.str("id") }) { entry ->
                val target = entry.str("id")
                if (entry.yes("accepted")) {
                    GroupHeader(rooms, entry, open = { rooms.problem = ""; rooms.selectedGroup = target })
                } else {
                    GroupHeader(rooms, entry) {
                        RoomAction("Recusar", enabled = idle) { rooms.act("group_leave", "group", target) }
                        RoomAction("Aceitar", true, idle) { rooms.act("group_accept", "group", target) }
                    }
                }
            }
        } else {
            val owner = group.yes("owner")
            val live = group.str("room")
            val free = rooms.room.isEmpty() && state.party == null
            val here = live.isNotEmpty() && live == rooms.room
            val members = group.roomRows("members")
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ProfileAction("group_back", if (mode.isEmpty()) "Meus grupos" else "Voltar",
                        icon = Icons.AutoMirrored.Filled.ArrowBack, action = ::back)
                    Spacer(Modifier.weight(1f))
                    if (mode.isEmpty() && owner) ProfileAction("group_edit", "Personalizar", icon = Icons.Outlined.Edit) { mode = "edit" }
                }
            }
            if (mode.isEmpty()) item {
                GroupHeader(rooms, group, hero = true) {
                    ProfileAction("group_play", when {
                        here -> "Abrir sessão"
                        live.isNotBlank() -> "Entrar na sessão"
                        else -> "Assistir juntos"
                    }, icon = Icons.Filled.PlayArrow, background = ProfileActionBackground.Primary,
                        enabled = idle && (free || here)) {
                        if (here) openSession()
                        else rooms.act(if (live.isBlank()) "group_start" else "group_join", "group", id, done = openSession)
                    }
                    ProfileAction("group_people", "Integrantes e convites", icon = Icons.Filled.People,
                        background = ProfileActionBackground.Subtle) { mode = "people" }
                }
            }
            if (mode == "edit" && owner) {
                item { GroupAppearance(rooms, group, ::back) }
                return@LazyColumn
            }
            if (!free && !here) item { RoomHint("Saia da sessão atual para participar com este grupo.") }
            if (mode == "people") {
                item { RoomHeading(group.str("name") + "  ·  Integrantes e convites") }
                itemsIndexed(members) { index, member ->
                    val person = groupPerson(member, rooms)
                    val level = memberLevels[person.slug.lowercase()] ?: member.groupAliases().firstNotNullOfOrNull { memberLevels[it] }
                    val memberId = member.str("memberId")
                    val canRemove = owner && memberId.isNotBlank() && member.yes("accepted") &&
                        !member.yes("owner") && !member.yes("self")
                    if (canRemove && removing == memberId) {
                        Column(Modifier.fillMaxWidth().roomPanel(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            RoomHeading("Remover ${member.str("name")} do grupo?")
                            RoomHint("A pessoa também sai da sessão do grupo. Só você poderá convidá-la de volta. Os títulos e o progresso ficam salvos.")
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                RoomAction("Cancelar", enabled = idle, run = ::back)
                                RoomAction("Confirmar remoção", enabled = idle) {
                                    rooms.act("group_remove_member", "group", id, mapOf("memberId" to memberId)) {
                                        removing = ""
                                    }
                                }
                            }
                        }
                    } else Row(Modifier.fillMaxWidth().roomPanel(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(70.dp), contentAlignment = Alignment.Center) {
                            if (level != null && level.watchedMs > 0) FriendshipAvatar(person, level, 70.dp)
                            else SocialAvatar(person, 44.dp)
                        }
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.weight(1f, fill = false)) { RoomHeading(person.displayName) }
                                if (member.yes("owner")) RoomHint("Criador", Modifier.background(ProfileControlFill,
                                    ProfileActionShape).padding(horizontal = 9.dp, vertical = 3.dp))
                            }
                            RoomHint("@" + person.slug)
                        }
                        if (owner && !member.yes("accepted")) RoomAction("Cancelar convite", enabled = idle) {
                            rooms.act("group_cancel", "group", id, mapOf("slug" to member.str("name")))
                        } else RoomHint(when {
                            !member.yes("accepted") -> "Convite pendente"
                            member.yes("online") -> "●  Online"
                            else -> "Offline"
                        }, color = if (member.yes("online")) Color(0xFF8EDCB9) else ProfileMuted)
                        if (canRemove) Box {
                            var options by remember(memberId) { mutableStateOf(false) }
                            ProfileAction("group_member_$index", "Opções de " + person.displayName,
                                icon = Icons.Filled.MoreHoriz, iconOnly = true, enabled = idle) { options = true }
                            Menu(options, { options = false }) {
                                MenuItem("Remover do grupo", {
                                    options = false
                                    rooms.problem = ""
                                    removing = memberId
                                })
                            }
                        } else if (owner && member.yes("owner")) Spacer(Modifier.width(31.dp))
                    }
                }
                if (removing.isEmpty()) {
                    item { InviteDirectoryHeading(rooms, "Convidar amigos mútuos", "refresh_group") }
                    val invited = members.flatMap { member ->
                        (member["aliases"] as? JsonArray).orEmpty().map { it.jsonPrimitive.content } +
                            member.str("name").lowercase()
                    }.toSet()
                    val candidates = rooms.friends.filterNot { it.slug.lowercase() in invited }
                    val removed = (group["removedFriends"] as? JsonArray).orEmpty()
                        .map { it.jsonPrimitive.content }.toSet()
                    if (candidates.isEmpty() && !rooms.refreshingFriends && !rooms.offline) item { RoomHint("Nenhum outro amigo mútuo disponível no Trakt.") }
                    items(candidates) { friend ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val info = rooms.directorySnapshot.obj(friend.slug.lowercase())
                            val photo = SocialProfileAvatar(info.str("avatar"), info.str("photo").toTraktImageUrl()).photo(catalog)
                            SocialAvatar(friend.copy(photo = photo.orEmpty()), 38.dp)
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                RoomHeading(friend.displayName)
                                RoomHint("@" + friend.slug)
                            }
                            val returning = friend.slug.lowercase() in removed
                            if (returning && !owner) RoomHint("Só o criador pode convidar de volta")
                            else RoomAction(if (returning) "Convidar de volta" else "Convidar", enabled = idle) {
                                rooms.act("group_invite", "group", id, mapOf("slug" to friend.slug))
                            }
                        }
                    }
                }
                if (removing.isEmpty()) item { RoomAction(if (owner) "Excluir grupo" else "Sair do grupo") { mode = "leave" } }
            } else if (mode == "leave") {
                item {
                    Column(Modifier.fillMaxWidth().roomPanel(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        RoomHeading(if (owner) "Excluir o grupo, a lista e o progresso para todos?" else "Sair deste grupo?")
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            RoomAction("Cancelar", run = ::back)
                            RoomAction(if (owner) "Excluir" else "Sair", enabled = idle) { rooms.act("group_leave", "group", id) }
                        }
                    }
                }
            } else {
                val progress = group.obj("progress")
                val position = progress.str("position").toLongOrNull() ?: 0L
                if (position > 0 && live.isBlank() && mode.isEmpty()) item {
                    val episode = progress.str("episode").toIntOrNull()
                    val season = progress.str("season").toIntOrNull()
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        RoomHeading("Continuar juntos")
                        GroupResume(progress, idle && free) {
                            rooms.act("group_start", "group", id) {
                                rooms.chooseFor = rooms.room
                                val kind = progress.str("kind")
                                rooms.resumeGroup?.invoke(PartyMedia(kind, progress.str("media"), kind,
                                    progress.str("video"), season, episode, progress.str("name")), position)
                            }
                        }
                    }
                }
                val titles = group.roomRows("titles")
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { RoomHeading("Lista do grupo") }
                        ProfileAction("group_add", if (mode == "search") "Fechar busca" else "Adicionar título",
                            icon = if (mode == "search") Icons.Filled.Close else Icons.Filled.Add,
                            background = ProfileActionBackground.Subtle) {
                            mode = if (mode == "search") "" else "search"
                        }
                    }
                }
                if (mode == "search") item { GroupSearch(rooms, id, titles) }
                if (titles.isEmpty()) item { RoomHint("Adicione filmes e séries para assistir com o grupo.") }
                if (titles.isNotEmpty()) item {
                    GroupShelf(titles, idle && ((free && live.isEmpty()) || (here && rooms.host && rooms.waiting)), idle,
                        onPlay = { title ->
                            val choose = {
                                rooms.chooseFor = rooms.room
                                onTitle(title.str("kind"), title.str("media"), title.str("name"))
                            }
                            if (here) choose() else rooms.act("group_start", "group", id, done = choose)
                        }, onTitle = onTitle, remove = { title ->
                            rooms.act("group_remove", "group", id, mapOf("kind" to title.str("kind"), "media" to title.str("media")))
                        })
                }
            }
        }
    }
}

@Composable
private fun GroupSearch(rooms: SocialRooms, id: String, titles: List<JsonObject>) {
    var query by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(emptyList<SocialEvent>()) }
    var hint by remember { mutableStateOf("") }
    LaunchedEffect(search) {
        if (search.isBlank()) return@LaunchedEffect
        results = emptyList()
        hint = "Buscando…"
        try {
            results = SocialData.rows("search/movie,show?query=" + search.encodeURLParameter() + "&limit=10")
                .mapNotNull { SocialData.media(it, "me", "Lista") }
            hint = if (results.isEmpty()) "Nenhum título encontrado." else ""
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { hint = "Busca indisponível. Tente novamente."; search = "" }
    }
    Column(Modifier.fillMaxWidth().roomPanel(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) { RoomInput(query, "Buscar filme ou série", { query = it.take(100) }) { search = query.trim() } }
            RoomAction("Buscar", true, query.isNotBlank()) { search = query.trim() }
        }
        if (hint.isNotBlank()) RoomHint(hint)
        results.forEach { result ->
            val added = titles.any { it.str("media") == result.id && it.str("kind") == result.type }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { RoomHint(result.name + if (result.type == "movie") "  ·  Filme" else "  ·  Série", color = ProfileWhite) }
                RoomAction(if (added) "Na lista" else "Adicionar", enabled = !added && !rooms.busy) {
                    rooms.act("group_add", "group", id, mapOf("kind" to result.type, "media" to result.id, "name" to result.name))
                }
            }
        }
    }
}
