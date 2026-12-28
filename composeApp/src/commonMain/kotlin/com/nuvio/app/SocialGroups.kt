package com.nuvio.app

import androidx.compose.foundation.*
import androidx.compose.material.icons.filled.*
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonPrimitive

@Composable
internal fun SocialGroupsPage(rooms: SocialRooms, openSession: () -> Unit,
    levels: Map<String, FriendshipLevel> = emptyMap()) {
    val id = rooms.selectedGroup
    val group = rooms.groups.firstOrNull { it.str("id") == id && it.yes("accepted") }
    var mode by remember(rooms, id) { mutableStateOf("") }
    var editing by remember(rooms, id) { mutableStateOf<String?>(null) }
    var removing by remember(rooms, id) { mutableStateOf("") }
    var name by remember(rooms) { mutableStateOf("") }
    val catalog by AvatarRepository.avatars.collectAsState()
    val memberSlugs = group?.roomRows("members").orEmpty().filter { it.yes("accepted") && !it.yes("self") }
        .map { it.groupAliases().firstOrNull() ?: it.str("name").lowercase() }
    if ((mode == "people" || mode == "invite") && group != null) DisposableEffect(rooms, id) {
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
        if (editing != null) {
            editing = null
            return
        }
        if (mode == "invite") {
            mode = "people"
            return
        }
        if (removing.isNotEmpty()) {
            removing = ""
            return
        }
        if (mode.isNotEmpty()) mode = "" else rooms.selectedGroup = ""
    }
    PlatformBackHandler(mode.isNotEmpty() || id.isNotEmpty()) { if (editing == null || !rooms.busy) back() }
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
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), state = scroll, contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (rooms.offline || (editing == null && rooms.problem.isNotBlank())) item {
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
                        if (mode == "people") {
                            Spacer(Modifier.weight(1f))
                            ProfileAction("group_invite", "Convidar amigos", icon = Icons.Filled.PersonAdd,
                                background = ProfileActionBackground.Primary) { mode = "invite" }
                        }
                    }
                }
                if (mode.isEmpty()) item {
                    val editPhoto: (() -> Unit)? = if (owner) ({ editing = "photo" }) else null
                    GroupHeader(rooms, group, hero = true, editPhoto = editPhoto, controls = {
                        if (owner) ProfileAction("group_cover", "Alterar capa", icon = Icons.Filled.PhotoCamera,
                            iconOnly = true, background = ProfileActionBackground.Subtle) { editing = "cover" }
                        Box {
                            var expanded by remember { mutableStateOf(false) }
                            ProfileAction("group_options", "Opções do grupo", icon = Icons.Filled.MoreHoriz,
                                iconOnly = true, background = ProfileActionBackground.Subtle) { expanded = true }
                            Menu(expanded, { expanded = false }) {
                                if (owner) MenuItem("Personalizar", { expanded = false; editing = "cover" })
                                MenuItem(if (owner) "Excluir grupo" else "Sair do grupo", {
                                    expanded = false
                                    mode = "leave"
                                })
                            }
                        }
                    }) {
                        ProfileAction("group_play", when {
                            here -> "Abrir sessão"
                            live.isNotBlank() -> "Entrar na sessão"
                            else -> "Assistir juntos"
                        }, icon = Icons.Filled.PlayArrow, background = ProfileActionBackground.Primary,
                            enabled = idle && (free || here)) {
                            if (here) openSession()
                            else rooms.act(if (live.isBlank()) "group_start" else "group_join", "group", id, done = openSession)
                        }
                        ProfileAction("group_people", "Integrantes", icon = Icons.Filled.People,
                            background = ProfileActionBackground.Subtle) { mode = "people" }
                    }
                }
                if (mode.isEmpty() && !free && !here) item { RoomHint("Saia da sessão atual para participar com este grupo.") }
                if (mode == "people") {
                    val (confirmed, pending) = members.partition { it.yes("accepted") }
                    item { RoomHeading("Integrantes · ${confirmed.size}") }
                    itemsIndexed(confirmed + pending) { index, member ->
                        if (index == confirmed.size) Box(Modifier.padding(bottom = 10.dp)) {
                            RoomHeading("Convites pendentes · ${pending.size}")
                        }
                        val person = groupPerson(member, rooms)
                        val level = memberLevels[person.slug.lowercase()] ?: member.groupAliases().firstNotNullOfOrNull { memberLevels[it] }
                        val memberId = member.str("memberId")
                        val canRemove = owner && memberId.isNotBlank() && member.yes("accepted") &&
                            !member.yes("owner") && !member.yes("self")
                        if (canRemove && removing == memberId) {
                            Column(Modifier.fillMaxWidth().roomPanel(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                RoomHeading("Remover ${member.str("name")} do grupo?")
                                RoomHint("A pessoa também sai da sessão do grupo. Só você poderá convidá-la de volta. O progresso fica salvo.")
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
                            if (member.yes("accepted")) RoomHint(if (member.yes("online")) "●  Online" else "Offline",
                                color = if (member.yes("online")) Color(0xFF8EDCB9) else ProfileMuted)
                            if (canRemove || (owner && !member.yes("accepted"))) Box {
                                var options by remember(member) { mutableStateOf(false) }
                                ProfileAction("group_member_$index", "Opções de " + person.displayName,
                                    icon = Icons.Filled.MoreHoriz, iconOnly = true, enabled = idle) { options = true }
                                Menu(options, { options = false }) {
                                    if (canRemove) MenuItem("Remover do grupo", {
                                        options = false
                                        rooms.problem = ""
                                        removing = memberId
                                    }) else MenuItem("Cancelar convite", {
                                        options = false
                                        rooms.act("group_cancel", "group", id, mapOf("slug" to member.str("name")))
                                    })
                                }
                            } else if (owner && member.yes("owner")) Spacer(Modifier.width(31.dp))
                        }
                    }
                } else if (mode == "invite") {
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
                } else if (mode == "leave") {
                    item {
                        Column(Modifier.fillMaxWidth().roomPanel(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            RoomHeading(if (owner) "Excluir o grupo “${group.str("name")}” e o progresso de todos?" else "Sair deste grupo?")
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
                }
            }
        }
        if (editing != null && group != null && group.yes("owner")) {
            GroupAppearance(rooms, group, editing == "photo", ::back)
        }
    }
}
