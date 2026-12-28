package com.nuvio.app

import androidx.compose.foundation.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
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
import com.nuvio.app.core.ui.NuvioAsyncImage
import com.nuvio.app.core.ui.PlatformBackHandler
import com.nuvio.app.features.party.*
import com.nuvio.app.features.profiles.AvatarRepository
import com.nuvio.app.features.trakt.toTraktImageUrl
import kotlinx.serialization.json.*

private fun Modifier.roomPanel() = clip(ProfileCardShape).background(ProfilePanelBrush).padding(16.dp)

@Composable
private fun Heading(text: String) {
    Text(text, color = ProfileWhite, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun Hint(text: String, modifier: Modifier = Modifier, color: Color = ProfileMuted) {
    Text(text, modifier, color = color, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun Action(label: String, primary: Boolean = false, enabled: Boolean = true, modifier: Modifier = Modifier, run: () -> Unit) {
    Box(modifier.controllerFocusable(enabled = enabled, shape = CircleShape, actionLabel = label, onSelect = run)
        .clip(CircleShape).background(if (primary && enabled) ProfileWhite else ProfileControlFill)
        .clickable(enabled = enabled, role = Role.Button, onClick = run).padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center) {
        Text(label, color = if (!enabled) ProfileMuted else if (primary) ProfileBackground else ProfileWhite,
            style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Input(value: String, hint: String, change: (String) -> Unit, submit: () -> Unit) {
    BasicTextField(value, change, Modifier.fillMaxWidth().clip(ProfileFieldShape).background(ProfileControlFill)
        .padding(horizontal = 15.dp, vertical = 12.dp), singleLine = true,
        cursorBrush = SolidColor(ProfileWhite), textStyle = MaterialTheme.typography.bodyMedium.copy(color = ProfileWhite),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send), keyboardActions = KeyboardActions(onSend = { submit() }),
        decorationBox = { field -> Box { if (value.isEmpty()) Hint(hint); field() } })
}

private data class Seat(val person: SocialPerson, val host: Boolean)

@Composable
private fun seats(rooms: SocialRooms?, party: ActiveParty?): List<Seat> {
    val avatars by AvatarRepository.avatars.collectAsState()
    if (party != null) return party.members.map {
        Seat(SocialPerson(it.id, it.displayName, partyPhoto(it, party).orEmpty()), it.id == party.hostMemberId)
    }.sortedByDescending { it.host }
    return rooms?.snapshot?.roomRows("members").orEmpty().map {
        val photo = SocialProfileAvatar(it.str("avatar"), it.str("photo").toTraktImageUrl()).photo(avatars)
        Seat(SocialPerson(it.str("name"), it.str("name"), photo.orEmpty()), it.str("host") == "true")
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
    Row(Modifier.testTag("room_capsule").padding(start = 9.dp).controllerFocusable(id = "tv_sidebar_room",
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
        if (people.size > limit) Hint("+${people.size - limit}", Modifier.padding(horizontal = 6.dp))
    }
}

@Composable
private fun People(rooms: SocialRooms?, party: ActiveParty?) {
    val people = seats(rooms, party)
    if (people.isEmpty()) return
    Heading("Participantes · ${people.size}")
    people.forEach { seat ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SocialAvatar(seat.person, 33.dp)
            Text(seat.person.displayName, Modifier.weight(1f), color = ProfileWhite, maxLines = 1,
                overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
            if (seat.host) Hint("Anfitrião")
        }
    }
}

@Composable
private fun Friends(rooms: SocialRooms, party: ActiveParty?, modifier: Modifier, showPeople: Boolean) {
    DisposableEffect(rooms) {
        rooms.directory(true)
        onDispose { rooms.directory(false) }
    }
    val avatars by AvatarRepository.avatars.collectAsState()
    val statuses = rooms.snapshot.obj("friends")
    val sent = (rooms.snapshot["sent"] as? JsonArray)?.map { it.jsonPrimitive.content }.orEmpty()
    val canInvite = party?.isHost ?: rooms.host
    LazyColumn(modifier.roomPanel(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (showPeople) item { People(rooms, party) }
        item { Heading(if (canInvite) "Convidar amigos" else "Amigos mútuos") }
        if (rooms.offline) item { Hint("Social indisponível. Tentando reconectar…") }
        if (rooms.problem.isNotBlank()) item { Hint(rooms.problem, color = Color(0xFFFFB6AD)) }
        if (rooms.friends.isEmpty() && !rooms.offline) item {
            Hint(if (rooms.snapshot.isEmpty()) "Carregando amigos…" else "Nenhum amigo mútuo no Trakt.")
        }
        items(rooms.friends, key = { it.slug }) { friend ->
            val slug = friend.slug.lowercase()
            val info = statuses.obj(slug)
            val status = info.str("status")
            val photo = SocialProfileAvatar(info.str("avatar"), info.str("photo").toTraktImageUrl()).photo(avatars)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SocialAvatar(friend.copy(photo = photo.orEmpty()), 36.dp)
                Column(Modifier.weight(1f)) {
                    Text(friend.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium, color = ProfileWhite)
                    Hint(when (status) {
                        "here" -> "Nesta sala"
                        "room" -> "Em outra sala"
                        "watching" -> "Assistindo"
                        "online" -> "Online"
                        "offline" -> "Offline"
                        else -> "…"
                    }, color = if (status == "online") Color(0xFF8EDCB9) else ProfileMuted)
                }
                if (canInvite && status != "here") {
                    val pending = slug in sent
                    Action(if (pending) "Cancelar" else "Convidar", enabled = !rooms.busy) {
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
                Heading(invite.str("name") + " convidou você")
                Hint(invite.str("title").ifBlank { "Sessão em grupo" })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Action("Aceitar", true, !rooms.busy) { rooms.act("accept", "id", id) }
            Action("Recusar", enabled = !rooms.busy) { rooms.act("decline", "id", id) }
            if (dismiss) Action("Depois") { rooms.dismissed += id }
        }
        if (dismiss && rooms.problem.isNotEmpty()) Hint(rooms.problem)
        if (dismiss && rooms.offline) Hint("Não foi possível atualizar o convite. Tente novamente.")
    }
}

@Composable
private fun Waiting(rooms: SocialRooms, choose: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    var body by remember(rooms.room) { mutableStateOf("") }
    var copied by remember(rooms.room) { mutableStateOf(false) }
    val messages = rooms.snapshot.roomRows("messages")
    val scroll = rememberLazyListState()
    LaunchedEffect(messages) { if (messages.isNotEmpty()) scroll.scrollToItem(messages.lastIndex) }
    fun send() {
        val original = body
        if (original.isNotBlank()) rooms.act("chat", "body", original) { if (body == original) body = "" }
    }
    Column(Modifier.fillMaxSize().roomPanel(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Heading("Sala de espera")
            Action(if (rooms.host) "Encerrar" else "Sair", enabled = !rooms.busy) { rooms.act("leave") }
        }
        val code = rooms.snapshot.str("code")
        Action(if (copied) "Copiado · $code" else "Copiar código · $code") {
            clipboard.setText(AnnotatedString(code)); copied = true
        }
        if (rooms.host) {
            Hint("Escolha um título para iniciar a reprodução em grupo.")
            if (rooms.chooseFor == rooms.room) Action("Cancelar início automático") { rooms.chooseFor = "" }
            else Action("Escolher título", true) { rooms.chooseFor = rooms.room; choose() }
        } else Hint("Aguardando o anfitrião escolher um título…")
        Heading("Chat da sala")
        LazyColumn(Modifier.weight(1f), state = scroll, verticalArrangement = Arrangement.spacedBy(7.dp)) {
            if (messages.isEmpty()) item { Hint("Conversem aqui enquanto escolhem o que assistir.") }
            items(messages) { Hint(it.str("name") + "   " + it.str("body"), color = ProfileWhite) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { Input(body, "Escreva uma mensagem", { body = it.take(300) }, ::send) }
            Action("Enviar", enabled = body.isNotBlank() && !rooms.busy, run = ::send)
        }
    }
}

internal fun roomCodeType(code: String): Int? = when {
    code.length == PARTY_CODE_LENGTH && isValidPartyCode(code) -> PARTY_CODE_LENGTH
    code.length == 10 && code.all { it in "0123456789ABCDEF" } -> 10
    else -> null
}

@Composable
private fun RoomEntry(rooms: SocialRooms?, state: PartyUiState, joinPlayback: (String) -> Unit) {
    var code by remember { mutableStateOf("") }
    var entering by remember { mutableStateOf(false) }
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
                    Heading(if (entering) "Entrar na sala" else "Assistir juntos")
                    Hint(when {
                        rooms == null -> "Conecte o Trakt para criar uma sala e convidar amigos."
                        entering -> "Cole ou digite o código que você recebeu."
                        else -> "Reúna seus amigos e escolham o que assistir."
                    })
                }
            }
            if (entering) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) {
                        Input(code, "Código da sala", {
                            code = it.uppercase().filterNot { c -> c.isWhitespace() || c == '-' }.take(11)
                            rooms?.problem = ""
                        }, ::submit)
                    }
                    Action("Entrar", true, idle && type != null && (rooms != null || type == PARTY_CODE_LENGTH),
                        Modifier.height(44.dp), ::submit)
                }
                if (code.isNotEmpty() && type == null) Hint("Use um código de 6 ou 10 caracteres.")
                if (type == 10 && rooms == null) Hint("Conecte o Trakt para entrar na sala de espera.")
                Row(Modifier.controllerFocusable(shape = CircleShape) { entering = false }
                    .clip(CircleShape).clickable { entering = false; rooms?.problem = "" }.padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.ArrowBack, null, Modifier.size(16.dp), tint = ProfileMuted)
                    Hint("Voltar")
                }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (rooms != null) Action("Criar sala", true, idle, Modifier.weight(1f).height(44.dp)) {
                        rooms.act("create")
                    }
                    Action("Entrar na sala", rooms == null, idle, Modifier.weight(1f).height(44.dp)) {
                        entering = true
                        rooms?.problem = ""
                    }
                }
            }
            if (rooms?.problem?.isNotEmpty() == true) Hint(rooms.problem, color = Color(0xFFFFB6AD))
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
    if (rooms == null) {
        PartyScreen("", back, watch, entry)
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize().padding(bottom = 12.dp)) {
        val narrow = maxWidth < 680.dp
        var directory by remember { mutableStateOf(false) }
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (narrow) Action(if (directory) "Voltar à sala" else "Amigos e participantes") { directory = !directory }
                when {
                    narrow && directory -> Friends(rooms, state.party, Modifier.fillMaxSize(), true)
                    rooms.room.isNotEmpty() && state.party == null -> Waiting(rooms, choose)
                    else -> PartyScreen("", back, watch, entry)
                }
            }
            if (!narrow) Friends(rooms, state.party, Modifier.fillMaxHeight().width((this@BoxWithConstraints.maxWidth * .38f).coerceIn(270.dp, 410.dp)), state.party == null)
        }
    }
}

@Composable
internal fun BoxScope.RoomOverlay(watch: (PartyMedia) -> Unit) {
    val rooms = LocalSocialRooms.current ?: return
    val state by rooms.services.state.collectAsState()
    val invite = rooms.incoming.firstOrNull { it.str("id") !in rooms.dismissed }
    val ready = rooms.readyMedia?.let { state.party?.media }
    val playback by PartyRepository.playback.collectAsState()
    if (rooms.expanded) {
        PlatformBackHandler(true) { rooms.expanded = false }
        Box(Modifier.fillMaxSize().zIndex(20f).background(Color.Black.copy(alpha = .42f))
            .clickable(interactionSource = null, indication = null) { rooms.expanded = false }) {
            Column(Modifier.align(Alignment.TopEnd).padding(top = 62.dp, end = 24.dp, bottom = 24.dp)
                .widthIn(max = 380.dp).clip(ProfileDrawerShape).background(ProfileDrawerSurface)
                .clickable(interactionSource = null, indication = null) {}.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Heading("Sessão em grupo")
                    Action("Fechar") { rooms.expanded = false }
                }
                state.party?.let { party ->
                    val live = PartySync.playingElsewhere(party, playback)
                    Column(Modifier.fillMaxWidth().roomPanel(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Hint(if (live) "Assistindo agora" else "Título da sessão", color = Color(0xFFFF914F))
                        Heading(party.media.displayTitle())
                        Action(if (live) "Entrar na reprodução" else "Assistir com a sessão",
                            primary = true, modifier = Modifier.fillMaxWidth()) {
                            rooms.expanded = false
                            rooms.readyMedia = null
                            watch(party.media)
                        }
                    }
                }
                if (rooms.waiting) {
                    Hint("Sala de espera · " + rooms.snapshot.str("code"))
                    if (rooms.chooseFor.isNotBlank()) Action("Cancelar início automático") { rooms.chooseFor = "" }
                    Action(if (rooms.host) "Encerrar sala" else "Sair da sala") {
                        rooms.act("leave") { rooms.expanded = false }
                    }
                }
                Friends(rooms, state.party, Modifier.fillMaxWidth().weight(1f, fill = false), true)
            }
        }
    } else if (ready != null || (invite != null && rooms.room.isBlank() && state.party == null)) {
        Box(Modifier.align(Alignment.TopEnd).zIndex(19f).padding(top = 66.dp, end = 20.dp).widthIn(max = 365.dp)) {
            if (ready != null) Column(Modifier.roomPanel()) {
                Heading(ready.title)
                Action("Assistir com o grupo") { rooms.readyMedia = null; watch(ready) }
                Action("Depois") { rooms.readyMedia = null }
            } else if (invite != null) Invite(rooms, invite, true)
        }
    }
}
