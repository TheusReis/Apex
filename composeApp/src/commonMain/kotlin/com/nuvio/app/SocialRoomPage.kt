package com.nuvio.app

import com.nuvio.app.core.ui.tvFocusScroll

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.nuvio.app.controller.controllerFocusable
import com.nuvio.app.core.ui.nuvioFocusBorder
import com.nuvio.app.core.ui.NuvioAsyncImage
import com.nuvio.app.core.ui.PlatformBackHandler
import com.nuvio.app.features.party.*
import com.nuvio.app.features.profiles.AvatarRepository
import com.nuvio.app.features.trakt.toTraktImageUrl
import kotlinx.serialization.json.*

internal fun Modifier.roomPanel() = clip(ProfileCardShape).background(ProfilePanelBrush).padding(16.dp)

@Composable
internal fun RoomHeading(text: String) {
    Text(text, color = ProfileWhite, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
}

@Composable
internal fun RoomHint(text: String, modifier: Modifier = Modifier, color: Color = ProfileMuted) {
    Text(text, modifier, color = color, style = MaterialTheme.typography.bodySmall)
}

@Composable
internal fun RoomAction(label: String, primary: Boolean = false, enabled: Boolean = true, modifier: Modifier = Modifier, run: () -> Unit) {
    Box(modifier.controllerFocusable(enabled = enabled, shape = CircleShape, actionLabel = label, onSelect = run)
        .clip(CircleShape).background(if (primary && enabled) ProfileWhite else ProfileControlFill)
        .clickable(enabled = enabled, role = Role.Button, onClick = run).padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center) {
        Text(label, color = if (!enabled) ProfileMuted else if (primary) ProfileBackground else ProfileWhite,
            style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun RoomInput(value: String, hint: String, change: (String) -> Unit, submit: () -> Unit) {
    BasicTextField(value, change, Modifier.fillMaxWidth().nuvioFocusBorder(ProfileFieldShape).clip(ProfileFieldShape).background(ProfileControlFill)
        .padding(horizontal = 15.dp, vertical = 12.dp), singleLine = true,
        cursorBrush = SolidColor(ProfileWhite), textStyle = MaterialTheme.typography.bodyMedium.copy(color = ProfileWhite),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send), keyboardActions = KeyboardActions(onSend = { submit() }),
        decorationBox = { field -> Box { if (value.isEmpty()) RoomHint(hint); field() } })
}

private data class Seat(val person: SocialPerson, val host: Boolean, val seatId: String = "")

@Composable
private fun seats(rooms: SocialRooms?, party: ActiveParty?): List<Seat> {
    val avatars by AvatarRepository.avatars.collectAsState()
    if (party != null && rooms?.activeGroup.isNullOrEmpty()) return party.members.map {
        Seat(SocialPerson(it.id, it.displayName, partyPhoto(it, party).orEmpty()), it.id == party.hostMemberId)
    }.sortedByDescending { it.host }
    return rooms?.snapshot?.roomRows("members").orEmpty().map {
        val photo = SocialProfileAvatar(it.str("avatar"), it.str("photo").toTraktImageUrl()).photo(avatars)
        Seat(SocialPerson(it.str("name"), it.str("name"), photo.orEmpty()), it.str("host") == "true", it.str("seat"))
    }
}

@Composable
internal fun RoomCapsule(scale: Float, compact: Boolean, onOpen: () -> Unit) {
    val rooms = LocalSocialRooms.current
    val state by (rooms?.services?.state ?: PartyRepository.state).collectAsState()
    val people = seats(rooms, state.party)
    if (people.isEmpty()) return
    val playback by PartyRepository.playback.collectAsState()
    val live = state.party?.let { PartySync.playingElsewhere(it, playback) } == true
    val limit = if (compact) 1 else 2
    val unit = scale.coerceIn(.85f, 1.12f)
    val label = "Sessão em grupo · " + people.joinToString { it.person.displayName }
    DisposableEffect(rooms) {
        onDispose { rooms?.capsuleBounds = null }
    }
    Row(Modifier.padding(start = 9.dp).testTag("room_capsule")
        .onGloballyPositioned { rooms?.capsuleBounds = it.boundsInRoot() }
        .controllerFocusable(id = "tv_sidebar_room",
            zone = com.nuvio.app.controller.ControllerFocusZone.Navigation, groupKey = "top_nav",
            shape = CircleShape, actionLabel = label, onSelect = onOpen)
        .clip(CircleShape).background(ProfilePanelBrush).border(1.dp, ProfileControlFill, CircleShape)
        .clickable(role = Role.Button, onClickLabel = label, onClick = onOpen).padding(horizontal = 4.dp * unit, vertical = 3.dp * unit),
        verticalAlignment = Alignment.CenterVertically) {
        Row(horizontalArrangement = Arrangement.spacedBy((-5).dp * unit)) {
            people.take(limit).forEach {
                SocialAvatar(it.person, 22.dp * unit, Modifier.border(1.5.dp, ProfileDrawerSurface, CircleShape))
            }
        }
        if (live) Icon(Icons.Filled.PlayArrow, "Em reprodução", Modifier.size(18.dp * unit), tint = Color(0xFFFF843D))
        if (people.size > limit) RoomHint("+${people.size - limit}", Modifier.padding(horizontal = 6.dp))
    }
}

@Composable
private fun People(rooms: SocialRooms?, party: ActiveParty?) {
    val people = seats(rooms, party)
    if (people.isEmpty()) return
    RoomHeading("Participantes · ${people.size}")
    val playback by PartyRepository.playback.collectAsState()
    var confirm by remember(rooms?.room, rooms?.host) { mutableStateOf("") }
    people.forEach { seat ->
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SocialAvatar(seat.person, 33.dp)
            Column(Modifier.weight(1f)) {
                Text(seat.person.displayName, color = ProfileWhite, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                if (party != null && rooms?.activeGroup.isNullOrEmpty()) {
                    RoomHint(party.viewerLabel(seat.person.slug, playback))
                }
            }
            if (seat.host) RoomHint("Anfitrião")
            else if (rooms != null && rooms.host && rooms.waiting && party == null && seat.seatId.isNotEmpty()) {
                RoomAction("Transferir", enabled = !rooms.busy) { confirm = seat.seatId }
            }
        }
        if (rooms != null && rooms.waiting && rooms.host && confirm.isNotEmpty() && confirm == seat.seatId) {
            RoomHint("Passar o controle da sala para ${seat.person.displayName}?")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RoomAction("Cancelar") { confirm = "" }
                RoomAction("Confirmar", true, !rooms.busy) { rooms.act("handoff", "seat", seat.seatId) }
            }
        }
    }
}

@Composable
internal fun InviteDirectoryHeading(rooms: SocialRooms, label: String, id: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { RoomHeading(label) }
        ProfileAction(id, "Atualizar amigos", icon = Icons.Filled.Refresh, iconOnly = true,
            enabled = !rooms.refreshingFriends, action = rooms::refreshFriends)
    }
    if (rooms.refreshingFriends) RoomHint("Atualizando amigos…")
}

@Composable
private fun Friends(rooms: SocialRooms, party: ActiveParty?, modifier: Modifier, showPeople: Boolean, drawer: Boolean = false, showCode: Boolean = false) {
    DisposableEffect(rooms) {
        rooms.directory(true)
        onDispose { rooms.directory(false) }
    }
    val avatars by AvatarRepository.avatars.collectAsState()
    val statuses = rooms.directorySnapshot
    val sent = (rooms.snapshot["sent"] as? JsonArray)?.map { it.jsonPrimitive.content }.orEmpty()
    val canInvite = party?.isHost ?: rooms.host
    val available = rooms.friends.filterNot { showPeople && statuses.obj(it.slug.lowercase()).str("status") == "here" }
    LazyColumn(modifier.roomPanel(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (showPeople) item {
            People(rooms, party)
            HorizontalDivider(Modifier.padding(top = 16.dp), color = ProfileControlFill)
        }
        if (showCode) item {
            RoomCode(rooms.snapshot.str("code"))
        }
        if (available.isEmpty() && rooms.friends.isNotEmpty() && !rooms.offline && rooms.problem.isBlank()) {
            item { InviteDirectoryHeading(rooms, "Todos já estão na sala", if (drawer) "refresh_drawer" else "refresh_session") }
            return@LazyColumn
        }
        item { InviteDirectoryHeading(rooms, if (canInvite) "Convidar amigos" else "Amigos mútuos",
            if (drawer) "refresh_drawer" else "refresh_session") }
        if (rooms.offline) item { RoomHint("Social indisponível. Tentando reconectar…") }
        if (rooms.problem.isNotBlank()) item { RoomHint(rooms.problem, color = Color(0xFFFFB6AD)) }
        if (rooms.friends.isEmpty() && !rooms.offline && !rooms.refreshingFriends) item {
            RoomHint(if (rooms.snapshot.isEmpty()) "Carregando amigos…" else "Nenhum amigo mútuo no Trakt.")
        }
        items(available, key = { it.slug }) { friend ->
            val slug = friend.slug.lowercase()
            val info = statuses.obj(slug)
            val status = info.str("status")
            val photo = SocialProfileAvatar(info.str("avatar"), info.str("photo").toTraktImageUrl()).photo(avatars)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SocialAvatar(friend.copy(photo = photo.orEmpty()), 36.dp)
                Column(Modifier.weight(1f)) {
                    Text(friend.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium, color = ProfileWhite)
                    RoomHint(if (rooms.offline) "Indisponível" else info.socialPlayback()?.localized()?.label ?: when (status) {
                        "here" -> "Nesta sala"
                        "room" -> "Em outra sala"
                        "watching", "online" -> "Online"
                        "offline" -> "Offline"
                        else -> "…"
                    }, color = if (status == "online") Color(0xFF8EDCB9) else ProfileMuted)
                }
                if (canInvite && status != "here") {
                    val pending = slug in sent
                    RoomAction(if (pending) "Cancelar" else "Convidar", enabled = !rooms.busy) {
                        rooms.act(if (pending) "cancel" else "invite", "slug", slug)
                    }
                }
            }
        }
    }
}

@Composable
private fun Invite(rooms: SocialRooms, invite: JsonObject, dismiss: Boolean) {
    val id = invite.str("id")
    Column(Modifier.fillMaxWidth().roomPanel(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            invite.str("poster").takeIf { it.startsWith("https://image.tmdb.org/") }?.let {
                NuvioAsyncImage(it, null, Modifier.size(44.dp, 64.dp).clip(ProfileCardShape), contentScale = ContentScale.Crop)
            }
            Column {
                RoomHeading(invite.str("name") + " convidou você")
                RoomHint(invite.str("title").ifBlank { "Sessão em grupo" })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RoomAction("Aceitar", true, !rooms.busy) { rooms.act("accept", "id", id) }
            RoomAction("Recusar", enabled = !rooms.busy) { rooms.act("decline", "id", id) }
            if (dismiss) RoomAction("Depois") { rooms.dismissed += id }
        }
        if (dismiss && rooms.problem.isNotEmpty()) RoomHint(rooms.problem)
        if (dismiss && rooms.offline) RoomHint("Não foi possível atualizar o convite. Tente novamente.")
    }
}

@Composable
private fun RoomCode(code: String) {
    if (code.isBlank()) return
    val clipboard = LocalClipboardManager.current
    var linkCopied by remember(code) { mutableStateOf(false) }
    LaunchedEffect(linkCopied) { if (linkCopied) { kotlinx.coroutines.delay(2000); linkCopied = false } }
    val copyLink = {
        clipboard.setText(AnnotatedString("apex-watch://room/$code"))
        linkCopied = true
    }
    var copied by remember(code) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            kotlinx.coroutines.delay(2000)
            copied = false
        }
    }
    val label = if (copied) "Código copiado" else "Copiar código"
    val copy = {
        clipboard.setText(AnnotatedString(code))
        copied = true
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CodeButton(code, copied, label) { linkCopied = false; copy() }
        val action = { copied = false; copyLink() }
        Icon(if (linkCopied) Icons.Rounded.Check else Icons.Rounded.Link,
            if (linkCopied) "Link copiado" else "Copiar link da sala",
            Modifier.controllerFocusable(shape = CircleShape, actionLabel = "Copiar link", onSelect = action)
                .clip(CircleShape).clickable(role = Role.Button, onClick = action).size(36.dp).padding(7.dp),
            tint = if (linkCopied) Color(0xFF8EDCB9) else ProfileMuted)
    }
}

@Composable
private fun CodeButton(code: String, copied: Boolean, label: String, copy: () -> Unit) {
    Row(Modifier.controllerFocusable(shape = CircleShape, actionLabel = label, onSelect = copy)
        .clip(CircleShape).clickable(role = Role.Button, onClick = copy).heightIn(min = 36.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        RoomHint(if (copied) "Copiado" else "Código")
        Text(code, color = ProfileWhite, style = MaterialTheme.typography.labelMedium)
        Icon(if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy, label, Modifier.size(18.dp), tint = ProfileWhite)
    }
}

@Composable
private fun LeaveRoomAction(rooms: SocialRooms, inPopover: Boolean = false) {
    val label = when {
        rooms.host -> "Encerrar sala"
        inPopover -> "Sair da sala"
        else -> "Sair"
    }
    val danger = rooms.host && !rooms.busy
    val leave = { rooms.act("leave") { if (inPopover) rooms.expanded = false } }
    Text(label, Modifier.controllerFocusable(enabled = !rooms.busy, shape = CircleShape, actionLabel = label,
        onSelect = leave).clip(CircleShape)
        .background(if (danger) Color(0x1AFF6969) else Color.Transparent)
        .clickable(enabled = !rooms.busy, role = Role.Button, onClick = leave)
        .padding(horizontal = 14.dp, vertical = 10.dp),
        color = if (danger) Color(0xFFFF9999) else ProfileMuted,
        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun Waiting(rooms: SocialRooms, narrow: Boolean) {
    var body by remember(rooms.room) { mutableStateOf("") }
    val messages = rooms.snapshot.roomRows("messages")
    val scroll = rememberLazyListState()
    LaunchedEffect(messages) { if (messages.isNotEmpty()) scroll.scrollToItem(messages.lastIndex) }
    fun send() {
        val original = body
        if (original.isNotBlank()) rooms.act("chat", "body", original) { if (body == original) body = "" }
    }
    Column(Modifier.fillMaxSize().roomPanel(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { RoomHeading("Sala de espera") }
            LeaveRoomAction(rooms)
        }
        if (narrow) RoomCode(rooms.snapshot.str("code"))
        RoomHint(if (rooms.host) "O próximo filme ou episódio que você abrir será compartilhado com a sala."
            else "Aguardando o anfitrião iniciar a reprodução…")
        HorizontalDivider(Modifier.padding(vertical = 5.dp), color = ProfileControlFill)
        var voting by remember(rooms.room) { mutableStateOf(false) }
        val options = rooms.snapshot.roomRows("members").filter { it.str("option").isNotEmpty() }
            .sortedByDescending { it.str("votes").toIntOrNull() ?: 0 }
        val enabled = rooms.snapshot.roomRows("members").any { it.str("seat").isNotEmpty() }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { RoomHeading(if (voting && enabled) "Votação" else "Chat da sala") }
            if (enabled) RoomAction(if (voting) "Chat da sala" else "Votação · ${options.size}") { voting = !voting }
        }
        if (voting && enabled) {
            var title by remember(rooms.room) { mutableStateOf("") }
            fun suggest() {
                val original = title
                if (original.isNotBlank()) rooms.act("suggest", "title", original.trim()) { if (title == original) title = "" }
            }
            RoomHint("Uma sugestão e um voto por pessoa. O anfitrião abre o título no catálogo.")
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (options.isEmpty()) item { RoomHint("Sugira um filme ou uma série para começar.") }
                items(options, key = { it.str("option") }) { item ->
                    val selected = item.str("selected") == "true"
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(item.str("suggestion"), color = ProfileWhite, style = MaterialTheme.typography.bodyMedium)
                            RoomHint(item.str("name") + " · " + item.str("votes") + if (item.str("votes") == "1") " voto" else " votos")
                        }
                        RoomAction(if (selected) "Retirar voto" else "Votar", selected, !rooms.busy) {
                            rooms.act("vote", "option", if (selected) "" else item.str("option"))
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { RoomInput(title, "Nome do título", { title = it.take(80) }, ::suggest) }
                RoomAction(if (options.any { it.str("self") == "true" }) "Substituir" else "Sugerir",
                    enabled = title.isNotBlank() && !rooms.busy, run = ::suggest)
            }
            return@Column
        }
        LazyColumn(Modifier.weight(1f), state = scroll, verticalArrangement = Arrangement.spacedBy(7.dp)) {
            if (messages.isEmpty()) item { RoomHint("Conversem aqui enquanto escolhem o que assistir.") }
            items(messages) { RoomHint(it.str("name") + "   " + it.str("body"), color = ProfileWhite) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { RoomInput(body, "Escreva uma mensagem", { body = it.take(300) }, ::send) }
            RoomAction("Enviar", enabled = body.isNotBlank() && !rooms.busy, modifier = Modifier.heightIn(min = 42.dp), run = ::send)
        }
    }
}

internal fun roomInputCode(raw: String): String {
    val text = raw.trim()
    if ("://" in text) {
        val link = com.nuvio.app.core.deeplink.parseAppDeepLink(text)
        return when (link) {
            is com.nuvio.app.core.deeplink.AppDeepLink.Room -> link.code
            is com.nuvio.app.core.deeplink.AppDeepLink.Party -> link.code
            else -> text.take(64)
        }
    }
    return text.uppercase().filterNot { it.isWhitespace() || it == '-' }.take(11)
}

internal fun roomCodeType(code: String): Int? = when {
    code.length == PARTY_CODE_LENGTH && isValidPartyCode(code) -> PARTY_CODE_LENGTH
    code.length == 10 && code.all { it in "0123456789ABCDEF" } -> 10
    else -> null
}

@Composable
private fun RoomEntry(rooms: SocialRooms?, state: PartyUiState, joinPlayback: (String) -> Unit) {
    var code by remember(rooms?.inviteCode) { mutableStateOf(rooms?.inviteCode.orEmpty()) }
    var entering by remember(rooms?.inviteCode) { mutableStateOf(code.isNotEmpty()) }
    val idle = rooms?.busy != true && !state.busy
    val type = roomCodeType(code)
    fun submit() {
        if (!idle) return
        when (type) {
            PARTY_CODE_LENGTH -> joinPlayback(code)
            10 -> rooms?.act("join", "code", code)
        }
    }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.fillMaxWidth().clip(ProfileCardShape).background(ProfilePanelBrush).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(44.dp).background(ProfileControlFill, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.People, null, tint = ProfileWhite, modifier = Modifier.size(23.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    RoomHeading(if (entering) "Entrar na sala" else "Assistir juntos")
                    RoomHint(when {
                        rooms == null -> "Conecte o Trakt para criar uma sala e convidar amigos."
                        entering -> "Cole o link do convite ou digite o código."
                        else -> "Reúna seus amigos e escolham o que assistir."
                    })
                }
            }
            if (entering) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) {
                        RoomInput(code, "Código da sala", {
                            code = roomInputCode(it)
                            rooms?.problem = ""
                        }, ::submit)
                    }
                    RoomAction("Entrar", true, idle && type != null && (rooms != null || type == PARTY_CODE_LENGTH),
                        Modifier.height(44.dp), ::submit)
                }
                if (code.isNotEmpty() && type == null) RoomHint("Use um código de 6 ou 10 caracteres.")
                if (type == 10 && rooms == null) RoomHint("Conecte o Trakt para entrar na sala de espera.")
                val cancel = { entering = false; rooms?.inviteCode = ""; rooms?.problem = ""; Unit }
                Row(Modifier.controllerFocusable(shape = CircleShape, onSelect = cancel)
                    .clip(CircleShape).clickable(onClick = cancel).padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.ArrowBack, null, Modifier.size(16.dp), tint = ProfileMuted)
                    RoomHint("Voltar")
                }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (rooms != null) RoomAction("Criar sala", true, idle, Modifier.weight(1f).height(44.dp)) {
                        rooms.act("create")
                    }
                    RoomAction("Entrar na sala", rooms == null, idle, Modifier.weight(1f).height(44.dp)) {
                        entering = true
                        rooms?.problem = ""
                    }
                }
            }
            if (rooms?.problem?.isNotEmpty() == true) RoomHint(rooms.problem, color = Color(0xFFFFB6AD))
        }
        rooms?.incoming?.forEach { Invite(rooms, it, false) }
    }
}

@Composable
internal fun SocialRoomPage(back: () -> Unit, watch: (PartyMedia) -> Unit, choose: () -> Unit) {
    val rooms = LocalSocialRooms.current
    val state by (rooms?.services?.state ?: PartyRepository.state).collectAsState()
    val scope = rememberCoroutineScope()
    val open by rememberUpdatedState(watch)
    val entry: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize().testTag("quick_session_area"), contentAlignment = Alignment.Center) {
            Box(Modifier.widthIn(max = 560.dp).testTag("quick_session_card")) {
                RoomEntry(rooms, state) { code ->
                    scope.launch {
                        val services = rooms?.services
                        val failure = if (services != null) services.join(code) else PartyRepository.join(code)
                        val joined = (services?.state ?: PartyRepository.state).value.party
                        if (failure == null && joined?.code == code) open(joined.media)
                        else {
                            val message = getString((failure ?: PartyError.Network).messageRes)
                            if (rooms != null) rooms.problem = message
                            else com.nuvio.app.core.ui.NuvioToastController.show(message)
                        }
                    }
                }
            }
        }
    }
    if (rooms == null) {
        PartyScreen("", back, watch, entry)
        return
    }
    if (rooms.activeGroup.isNotBlank()) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            GroupStreams(rooms, state, watch, choose)
        }
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize().padding(bottom = 12.dp)) {
        if (rooms.room.isEmpty() && state.party == null) {
            PartyScreen("", back, watch, entry)
            return@BoxWithConstraints
        }
        val narrow = maxWidth < 680.dp
        var directory by remember(rooms.room, narrow) { mutableStateOf(false) }
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (narrow) RoomAction(if (directory) "Voltar à sala" else "Amigos e participantes") { directory = !directory }
                when {
                    narrow && directory -> Friends(rooms, state.party, Modifier.fillMaxSize(), true)
                    rooms.room.isNotEmpty() && state.party == null -> Waiting(rooms, narrow)
                    else -> PartyScreen("", back, watch, entry)
                }
            }
            if (!narrow) Friends(rooms, state.party, Modifier.fillMaxHeight().width((this@BoxWithConstraints.maxWidth * .38f).coerceIn(270.dp, 410.dp)), state.party == null, showCode = state.party == null)
        }
    }
}

@Composable
internal fun SocialPopover(
    visible: Boolean,
    anchor: androidx.compose.ui.geometry.Rect?,
    panelWidth: androidx.compose.ui.unit.Dp,
    tag: String,
    layer: Float,
    close: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val reduced = LocalApexVisuals.current.reduceMotion
    val progress by animateFloatAsState(
        if (visible) 1f else 0f, tween(if (reduced) 75 else if (visible) 200 else 135), label = tag
    )
    if (visible || progress > 0f) {
        PlatformBackHandler(visible) { close() }
        var origin by remember { mutableStateOf(Offset.Zero) }
        BoxWithConstraints(Modifier.fillMaxSize().zIndex(layer)
            .onGloballyPositioned { origin = it.positionInRoot() }
            .graphicsLayer { alpha = progress }
            .background(Color.Black.copy(alpha = .28f))
            .clickable(interactionSource = null, indication = null) { close() }) {
            val density = LocalDensity.current
            val width = minOf(panelWidth, (maxWidth - 24.dp).coerceAtLeast(0.dp))
            val top = with(density) {
                val below = anchor?.let { (it.bottom - origin.y).toDp() + 10.dp } ?: 62.dp
                below.coerceIn(12.dp, (maxHeight - 260.dp).coerceAtLeast(12.dp))
            }
            val buttonCenter = with(density) { anchor?.let { (it.center.x - origin.x).toDp() } ?: maxWidth / 2 }
            val left = (buttonCenter - width / 2).coerceIn(12.dp, (maxWidth - width - 12.dp).coerceAtLeast(12.dp))
            val pivot = if (width > 0.dp) ((buttonCenter - left) / width).coerceIn(0f, 1f) else .5f
            Column(Modifier.absolutePadding(left = left, top = top, bottom = 12.dp)
                .width(width).testTag(tag)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(pivot, 0f)
                    scaleX = if (reduced) 1f else .96f + .04f * progress
                    scaleY = scaleX
                    translationY = if (reduced) 0f else -6.dp.toPx() * (1f - progress)
                }
                .clip(ProfileDrawerShape).background(ProfileDrawerSurface)
                .clickable(interactionSource = null, indication = null) {}.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                content()
            }
        }
    }
}

@Composable
internal fun BoxScope.RoomOverlay(watch: (PartyMedia) -> Unit) {
    val rooms = LocalSocialRooms.current ?: return
    val state by rooms.services.state.collectAsState()
    val invite = rooms.incoming.firstOrNull { !rooms.inboxVisible && !it.str("read").toBoolean() && it.str("id") !in rooms.dismissed }
    val ready = rooms.readyMedia?.let { state.party?.media }
    val playback by PartyRepository.playback.collectAsState()
    SocialPopover(rooms.expanded, rooms.capsuleBounds, 380.dp, "room_popover", 20f, { rooms.expanded = false }) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            RoomHeading("Sessão em grupo")
            RoomAction("Fechar") { rooms.expanded = false }
        }
        if (rooms.activeGroup.isNotBlank()) {
            GroupStreams(rooms, state, watch)
            return@SocialPopover
        }
        state.party?.let { party ->
            val live = PartySync.playingElsewhere(party, playback)
            Column(Modifier.fillMaxWidth().roomPanel(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RoomHint(if (live) "Assistindo agora" else "Título da sessão", color = Color(0xFFFF914F))
                RoomHeading(party.media.displayTitle())
                RoomAction(if (live) "Entrar na reprodução" else "Assistir com a sessão",
                    primary = true, modifier = Modifier.fillMaxWidth()) {
                    rooms.expanded = false
                    rooms.readyMedia = null
                    watch(party.media)
                }
            }
        }
        if (rooms.waiting) RoomCode(rooms.snapshot.str("code"))
        Friends(rooms, state.party, Modifier.fillMaxWidth().weight(1f, fill = false), true, drawer = true)
        if (rooms.waiting) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                LeaveRoomAction(rooms, inPopover = true)
            }
        }
    }
    if (!rooms.expanded && (ready != null || (invite != null && rooms.room.isBlank() && state.party == null))) {
        Box(Modifier.align(Alignment.TopEnd).zIndex(19f).padding(top = 66.dp, end = 20.dp).widthIn(max = 365.dp)) {
            if (ready != null) Column(Modifier.roomPanel()) {
                RoomHeading(ready.title)
                RoomAction("Assistir com o grupo") { rooms.readyMedia = null; watch(ready) }
                RoomAction("Depois") { rooms.readyMedia = null }
            } else if (invite != null) Invite(rooms, invite, true)
        }
    }
}

@Composable
private fun ColumnScope.GroupStreams(
    rooms: SocialRooms, state: PartyUiState, watch: (PartyMedia) -> Unit, choose: (() -> Unit)? = null
) {
    val people = seats(rooms, null)
    val members = rooms.snapshot.roomRows("members")
    val count = members.count { it.obj("stream").str("playback").isNotEmpty() }
    val enabled = !rooms.busy && !state.busy
    val group = rooms.groups.find { it.str("id") == rooms.activeGroup }
    var switching by remember(rooms.room) { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().weight(1f, fill = false).roomPanel().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        RoomHint(listOfNotNull(group?.str("name"), when (count) {
            0 -> "Sessão aberta"
            1 -> "1 transmissão"
            else -> "$count transmissões"
        }).joinToString("  ·  "), color = Color(0xFFFF914F))
        RoomHeading("Participantes · ${people.size}")
        members.forEachIndexed { i, member ->
            val stream = member.obj("stream")
            val code = stream.str("playback")
            val self = member.yes("self")
            if (i > 0) Spacer(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(.08f)))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SocialAvatar(people[i].person, 38.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(member.str("name") + if (self) " · Você" else "", color = ProfileWhite, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                    Text(stream.str("title").ifBlank { "Na sessão" }, color = ProfileMuted, maxLines = 2,
                        overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                }
                if (code.isNotEmpty()) RoomAction("Assistir", primary = !self, enabled = enabled) {
                    if (!self && rooms.ownStream.isNotEmpty()) switching = code
                    else rooms.selectStream(code, watch)
                }
            }
        }
        if (count == 0) RoomHint("Abra um título no player e escolha este grupo para transmitir.")
    }
    if (rooms.offline) RoomHint("Tentando reconectar…")
    else if (rooms.problem.isNotBlank()) RoomHint(rooms.problem, color = Color(0xFFFFB6AD))
    if (switching.isNotEmpty()) {
        RoomHint("Sua transmissão vai terminar ao assistir com outra pessoa.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RoomAction("Cancelar") { switching = "" }
            RoomAction("Trocar", true, enabled) { rooms.selectStream(switching, watch); switching = "" }
        }
    } else Row(Modifier.fillMaxWidth().tvFocusScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RoomAction("Sair da sessão", enabled = enabled) { rooms.act("leave") }
        if (state.party != null) RoomAction(if (rooms.ownStream.isEmpty()) "Parar de assistir" else "Parar transmissão",
            enabled = enabled) { rooms.selectStream("", watch) }
        else if (rooms.chooseFor.isNotEmpty()) RoomAction("Cancelar transmissão") { rooms.chooseFor = "" }
        else if (choose != null) RoomAction("Transmitir", true, enabled) { rooms.chooseFor = rooms.room; choose() }
    }
}
