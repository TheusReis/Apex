package com.nuvio.app

import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.nuvio.app.features.party.*
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.trakt.TraktAuthRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.*
import kotlin.time.TimeSource

internal val LocalSocialRooms = staticCompositionLocalOf<SocialRooms?> { null }

internal data class PresencePrivacy(val online: Boolean, val playback: Boolean, val pause: Boolean) {
    companion object {
        fun read(prefs: JsonObject, legacy: Boolean?) = PresencePrivacy(
            prefs.str("showOnline") != "false",
            prefs.str("showPlayback").toBooleanStrictOrNull() ?: legacy ?: true,
            prefs.str("showPause") != "false"
        )
    }
}

internal data class SocialPlayback(val title: String, val paused: Boolean?, val media: String, val series: Boolean) {
    val label get() = when (paused) {
        true -> "Pausado · $title"
        false -> "Assistindo · $title"
        null -> title
    }

    fun payload() = buildJsonObject {
        put("title", title)
        put("state", if (paused == true) "paused" else "playing")
        put("media", media)
        put("series", series)
    }
}

internal fun PartyMedia.socialPlayback(paused: Boolean): SocialPlayback? {
    if (title.isBlank() || "://" in title || title.any { it.isISOControl() }) return null
    val suffix = if (season != null && episode != null) " · T$season E$episode" else ""
    val id = metaId.takeIf { it.matches(Regex("tt[0-9]{1,12}|tmdb:[0-9]{1,10}")) }.orEmpty()
    return SocialPlayback(title.trim().take(180 - suffix.length) + suffix, paused, id, metaType == "series")
}

internal fun JsonObject.socialPlayback(): SocialPlayback? {
    if (str("status") !in listOf("watching", "here", "room")) return null
    val activity = obj("activity")
    val state = activity.str("state")
    if (state !in listOf("playing", "paused", "active") || activity.str("title").isBlank()) return null
    return SocialPlayback(activity.str("title"), (state == "paused").takeUnless { state == "active" },
        activity.str("media"), activity.yes("series"))
}

internal fun JsonObject.roomRows(key: String) =
    (get(key) as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()

internal fun roomFailure(code: String) = when (code) {
    "suggestion" -> "Digite um título de até 80 caracteres."
    "duplicate" -> "Esse título já está na votação."
    "stale" -> "A opção ou o participante saiu da sala."
    "membership" -> "Você não faz mais parte deste grupo."
    "member" -> "Essa pessoa já está no grupo ou recebeu um convite."
    "owner" -> "Só o criador pode remover integrantes ou cancelar convites."
    "reinvite_owner" -> "Só o criador pode convidar essa pessoa de volta."
    "appearance" -> "Escolha uma imagem do catálogo para o grupo."
    "missing_member" -> "Esse integrante não está mais no grupo."
    "removed" -> "Você foi removido desta sessão."
    "active" -> "Já existe uma sessão ativa. Encerre ou saia da sala primeiro."
    "limit" -> "Limite de grupos ou títulos atingido."
    "title" -> "Este título não é compatível com a lista do grupo."
    "expired" -> "A sala ou o convite expirou."
    "busy" -> "Você já está em uma sala."
    "slow" -> "Aguarde um pouco antes de tentar novamente."
    "full" -> "A sala está cheia."
    "friend" -> "Só é possível convidar amigos mútuos."
    "host" -> "Só o anfitrião pode fazer isso."
    else -> "Não foi possível atualizar a sala. Tente novamente."
}

internal interface RoomServices {
    val state: kotlinx.coroutines.flow.StateFlow<PartyUiState>
    val canUse: Boolean
    fun current(profile: Int, user: String): Boolean
    suspend fun session(profile: Int, user: String): JsonObject
    suspend fun request(ticket: String, action: String, data: JsonObject): JsonObject
    suspend fun join(code: String): PartyError?
    suspend fun disconnect(id: String) {}
    fun removedFromParty(partyId: String)
}

private object AppRoomServices : RoomServices {
    override val state get() = PartyRepository.state
    override val canUse get() = PartyRepository.canUse
    override fun current(profile: Int, user: String) = profile == ProfileRepository.activeProfileId &&
        TraktAuthRepository.snapshot(profile).username == user
    override suspend fun session(profile: Int, user: String) = try {
        SocialSync.call("room_session", profile, user)
    } catch (denied: SocialAccessDenied) {
        // The Social service rejects the previous username after a Trakt rename.
        if (current(profile, user)) TraktAuthRepository.refreshUserSettings(profile)
        throw denied
    }
    override suspend fun request(ticket: String, action: String, data: JsonObject) = SocialSync.room(ticket, action, data)
    override suspend fun join(code: String) = PartyRepository.join(code)
    override suspend fun disconnect(id: String) { PartyRepository.disconnectStream(id) }
    override fun removedFromParty(partyId: String) = PartyRepository.leaveRemovedParty(partyId)
}

@Stable
internal class SocialRooms(
    private val profile: Int, private val user: String, private val scope: CoroutineScope,
    initial: JsonObject = JsonObject(emptyMap()),
    internal val services: RoomServices = AppRoomServices,
    private val boardCache: SocialBoardCache? = null,
) {
    private val mutex = Mutex()
    private var ticket = ""
    private var issued = TimeSource.Monotonic.markNow()
    private var linked = ""
    private var publishedKey = ""
    private var directoryUsers = 0
    private var boardVisible = false
    var foreground = true
    var directorySnapshot by mutableStateOf(initial.obj("friends"))
        private set
    private var directoryAt: kotlin.time.TimeMark? = null
    fun board(open: Boolean) {
        boardVisible = open
        if (open && directoryUsers == 0) scope.launch {
            guarded {
                if (boardVisible && (directoryAt?.elapsedNow()?.inWholeSeconds ?: 3) >= 3) request("poll")
            }
        }
    }
    var snapshot by mutableStateOf(initial)
        private set
    var friends by mutableStateOf(emptyList<SocialPerson>())
        private set
    var watching = false
    private var privacy by mutableStateOf<PresencePrivacy?>(null)
    val sharesPlayback get() = privacy?.let { it.online && it.playback } == true
    private var checkedNotice = false
    private val legacy = SocialSync.legacyPlayback(profile, user)
    fun usePrivacy(prefs: JsonObject?) {
        privacy = prefs?.let { PresencePrivacy.read(it, legacy) }
        if (!sharesPlayback) updatePlayback(null)
        if (!checkedNotice && prefs != null && services === AppRoomServices) {
            checkedNotice = true
            if (SocialSync.firstPrivacyNotice(profile, user) && "showPlayback" !in prefs) {
                com.nuvio.app.core.ui.NuvioToastController.show(
                    if (sharesPlayback) "Amigos mútuos podem ver sua atividade. Ajuste em Social → Privacidade."
                    else "Sua escolha de ocultar o título foi mantida. Ajuste em Social → Privacidade."
                )
            }
        }
    }
    private var playback: SocialPlayback? = null
    private var presenceJob: Job? = null

    fun updatePlayback(next: SocialPlayback?) {
        if (next == playback || (next != null && !sharesPlayback)) return
        playback = next
        presenceJob?.cancel()
        presenceJob = scope.launch {
            delay(350)
            guarded { request("poll") }
        }
    }
    var busy by mutableStateOf(false)
        private set
    var problem by mutableStateOf("")
    var offline by mutableStateOf(false)
        private set
    var inboxBounds by mutableStateOf<androidx.compose.ui.geometry.Rect?>(null)
    var capsuleBounds by mutableStateOf<androidx.compose.ui.geometry.Rect?>(null)
    var expanded by mutableStateOf(false)
    var showOnNextVisit by mutableStateOf(false)
    var inviteCode by mutableStateOf("")
    var inboxVisible by mutableStateOf(false)
    var unread by mutableStateOf(initial.str("unread").toBoolean())
        private set
    var inbox by mutableStateOf(initial.roomRows("inbox"))
        private set
    var inboxLoaded by mutableStateOf("inbox" in initial)
        private set

    suspend fun refreshInbox() = guarded { request("poll") }

    var followerProblem by mutableStateOf("")
        private set
    var followBusy by mutableStateOf(false)
        private set
    private var lastFollowers: kotlin.time.TimeMark? = null
    private val followerMutex = Mutex()
    var followStates by mutableStateOf(emptyMap<String, SocialData.FollowStatus>())
        private set

    suspend fun syncFollowers() {
        if (services !== AppRoomServices || !current || !followerMutex.tryLock()) return
        try {
            if ((lastFollowers?.elapsedNow()?.inWholeSeconds ?: 15) < 15) return
            val result = SocialSync.call("sync_followers", profile, user)
            if (!current) return
            lastFollowers = TimeSource.Monotonic.markNow()
            followerProblem = ""
            if (result.str("changed").toBoolean() || inboxVisible) refreshInbox()
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { followerProblem = "Não foi possível atualizar os seguidores." }
        finally { followerMutex.unlock() }
    }

    suspend fun loadFollowStates(slugs: Set<String>) {
        if (!current || services !== AppRoomServices || slugs.isEmpty()) return
        try {
            val states = SocialData.followStatuses(slugs)
            if (current && !followBusy) followStates = states
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { followerProblem = "Não foi possível consultar os vínculos do Trakt." }
    }

    fun followBack(notice: JsonObject) {
        if (followBusy || busy || !current || services !== AppRoomServices) return
        val slug = notice.str("slug").lowercase()
        if (slug.isBlank()) return
        followBusy = true
        scope.launch {
            try {
                followerProblem = ""
                val status = SocialData.followStatus(slug)
                if (!current) return@launch
                if (status == SocialData.FollowStatus.None) {
                    val target = SocialData.findUser(slug).single().obj("ids")
                    check(target.str("trakt").ifBlank { target.str("uuid") } == notice.str("follower"))
                    if (!current) return@launch
                    SocialData.changeFollow(slug, true) { current }
                    boardCache?.forgetVisitor(slug)
                    boardCache?.invalidatePeople()
                    refreshFriends()
                }
                if (!current) return@launch
                followStates = followStates + (slug to if (status == SocialData.FollowStatus.None)
                    SocialData.followStatus(slug) else status)
                if (followStates[slug] == SocialData.FollowStatus.None) {
                    followerProblem = "O Trakt ainda não confirmou o vínculo. Atualize a caixa de entrada."
                } else guarded { request("inbox_read", mapOf("ids" to notice.str("id"))) }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { followerProblem = "Não foi possível confirmar o vínculo. Tente novamente." }
            finally { followBusy = false }
        }
    }

    var dismissed by mutableStateOf(setOf<String>())
    var groups by mutableStateOf(initial.roomRows("groups"))
        private set
    var groupsLoaded by mutableStateOf("groups" in initial)
        private set
    var selectedGroup by mutableStateOf("")
    var activeGroup by mutableStateOf(initial.str("groupId"))
        private set
    var resumeGroup: ((PartyMedia, Long) -> Unit)? = null

    suspend fun refreshGroups() = guarded {
        request("group_list", mapOf("group" to selectedGroup).filterValues { it.isNotBlank() })
    }

    private var publishing = false
    val ownStream get() = snapshot.roomRows("members").firstOrNull { it.yes("self") }?.obj("stream")?.str("playback").orEmpty()

    fun startPlayerGroup(id: String, start: () -> Boolean) {
        val group = groups.find { it.str("id") == id && it.yes("accepted") }
        if (busy || services.state.value.busy || services.state.value.party != null ||
            (room.isNotBlank() && activeGroup != id) || group == null) {
            problem = "Grupo indisponível. Atualize as sessões e tente novamente."
            return
        }
        val action = when {
            activeGroup == id -> "poll"
            group.str("room").isBlank() -> "group_start"
            else -> "group_join"
        }
        act(action, "group", id) {
            if (activeGroup == id) publishing = start()
        }
    }

    fun cancelBroadcastStart() { publishing = false }

    fun selectStream(code: String, watch: (PartyMedia) -> Unit) {
        if (busy || activeGroup.isBlank() || services.state.value.busy) return
        val expected = room
        busy = true
        scope.launch {
            try {
                guarded {
                    problem = ""
                    if (room != expected || !request("poll") || room != expected) return@guarded
                    val old = services.state.value.party
                    if (code.isNotEmpty() && (!isValidPartyCode(code) ||
                        snapshot.roomRows("members").none { it.obj("stream").str("playback") == code })) {
                        problem = "Essa transmissão já terminou."
                        return@guarded
                    }
                    chooseFor = ""
                    if (old?.code != code) {
                        if (ownStream.isNotEmpty() && !request("unbroadcast")) return@guarded
                        publishing = false
                        linked = ""
                        publishedKey = ""
                        if (old != null) services.disconnect(old.id)
                        if (code.isEmpty() || !current) return@guarded
                        if (services.join(code) != null) {
                            problem = "Não foi possível entrar nessa transmissão."
                            return@guarded
                        }
                    }
                    val joined = services.state.value.party ?: return@guarded
                    if (current && joined.code == code) {
                        linked = joined.id
                        expanded = false
                        watch(joined.media)
                    }
                }
            } finally { busy = false }
        }
    }

    suspend fun groupLevels(slugs: List<String>): Map<String, FriendshipLevel> {
        if (!current || services !== AppRoomServices) return emptyMap()
        return slugs.distinct().chunked(10).fold(emptyMap<String, FriendshipLevel>()) { levels, batch ->
            levels + fetchFriendshipLevels(profile, user, batch)
        }
    }

    fun saveGroupPhoto(id: String, cover: String, bytes: ByteArray?, close: () -> Unit) {
        if (!current || busy || id != selectedGroup) return
        busy = true
        problem = ""
        scope.launch {
            try {
                // Keep polling the room while the image is transferred.
                var activeTicket = ""
                guarded { if (request("poll")) activeTicket = ticket }
                if (activeTicket.isBlank() || !current || id != selectedGroup) return@launch
                check(SocialSync.saveGroupPhoto(activeTicket, id, cover, bytes))
                if (!current) return@launch
                refreshGroups()
                if (id == selectedGroup) close()
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { problem = "Não foi possível salvar a foto do grupo. Tente novamente." }
            finally { busy = false }
        }
    }

    suspend fun groupArtwork(query: String) = fetchProfileCatalog(profile, user, query)

    fun checkpoint(media: PartyMedia, position: Long, duration: Long = 0) {
        val id = activeGroup
        val expected = room
        if (id.isEmpty() || position <= 0) return
        scope.launch {
            guarded {
                val party = services.state.value.party ?: return@guarded
                if (expected != room || !party.isHost || party.media.key != media.key ||
                    ownStream != party.code) return@guarded
                request("group_progress", mapOf("group" to id, "playback" to party.code,
                    "kind" to media.metaType, "media" to media.metaId, "name" to media.title.take(180),
                    "video" to (media.videoId ?: media.metaId), "position" to position.toString(),
                    "duration" to duration.toString(),
                    "season" to media.season?.toString().orEmpty(), "episode" to media.episode?.toString().orEmpty()))
            }
        }
    }

    var chooseFor by mutableStateOf("")
    var readyMedia by mutableStateOf<PartyMedia?>(null)
    val room get() = snapshot.str("room")
    val host get() = snapshot.str("host") == "true"
    val waiting get() = room.isNotEmpty() && snapshot.str("playback").isEmpty()
    val incoming get() = snapshot.roomRows("incoming")
    private val current get() = scope.isActive && services.current(profile, user)

    var refreshingFriends by mutableStateOf(false)
        private set

    fun refreshFriends() {
        if (refreshingFriends || !current) return
        refreshingFriends = true
        scope.launch {
            try {
                guarded {
                    // Invitations are authorized by the friend list stored on the ticket.
                    // Renew both together, retaining the old ticket if Trakt is unavailable.
                    if (request("poll", renewFriends = true) && selectedGroup.isNotBlank()) {
                        request("group_list", mapOf("group" to selectedGroup))
                    }
                }
            } finally { refreshingFriends = false }
        }
    }

    fun directory(open: Boolean) {
        directoryUsers += if (open) 1 else -1
        if (open && directoryUsers == 1) refreshFriends()
    }

    private suspend fun request(
        action: String, fields: Map<String, String> = emptyMap(), renewFriends: Boolean = false,
    ): Boolean {
        if (!current) return false
        if (renewFriends || ticket.isEmpty() || issued.elapsedNow().inWholeSeconds >= 480) {
            val session = services.session(profile, user)
            if (!current) return false
            ticket = session.str("ticket").also { check(it.isNotBlank()) }
            issued = TimeSource.Monotonic.markNow()
            val names = session.obj("directory")
            friends = names.keys.map { SocialPerson(it, names.str(it), "") }.sortedBy { it.displayName.lowercase() }
        }
        if (!current) return false
        val includeDirectory = directoryUsers > 0 || boardVisible
        val feed = if (action == "poll" && foreground && !watching && room.isBlank()) boardCache?.hints() else null
        val result = services.request(ticket, action, buildJsonObject {
            put("followers", true)
            if (inboxVisible) put("inbox", true)
            put("watching", playback != null && sharesPlayback)
            if (sharesPlayback) playback?.let {
                put("activity", (if (privacy?.pause == true) it else it.copy(paused = null)).payload())
            }
            put("party", services.state.value.party != null)
            put("directory", includeDirectory)
            if (feed != null) put("feed", feed)
            put("room", room)
            fields.forEach { (key, value) -> put(key, value) }
        })
        if (!current) return false
        offline = false
        val error = result.str("error")
        if (error.isNotEmpty()) {
            if (error == "session") ticket = ""
            problem = roomFailure(error)
            return false
        }
        if ("presencePrefs" in result) usePrivacy(result["presencePrefs"] as? JsonObject)
        if ("unread" in result) unread = result.str("unread").toBoolean()
        if ("inbox" in result) {
            inbox = result.roomRows("inbox")
            inboxLoaded = true
        }
        if ("groups" in result) {
            groups = result.roomRows("groups")
            groupsLoaded = true
            if (action == "group_create") selectedGroup = result.str("selected")
            if (groups.none { it.str("id") == selectedGroup }) selectedGroup = ""
        }
        if (action.startsWith("group_") && "room" !in result) return true
        if (room.isNotBlank() && result.str("removedRoom") == room && result.str("room") != room) {
            val party = services.state.value.party
            if (party != null && (party.id == linked || party.code == snapshot.str("playback"))) {
                services.removedFromParty(party.id)
            }
            groups = groups.filterNot { it.str("room") == room || it.str("id") == activeGroup }
            if (selectedGroup == activeGroup) selectedGroup = ""
        }
        if (result.str("room") != room) {
            activeGroup = if (action == "group_start" || action == "group_join") result.str("selected") else ""
            if (room.isNotBlank()) {
                expanded = false
                showOnNextVisit = false
            }
            publishing = false
            linked = ""
            publishedKey = ""
            chooseFor = ""
            readyMedia = null
        }
        if (result.str("groupId").isNotBlank()) activeGroup = result.str("groupId")
        if (includeDirectory) {
            directorySnapshot = result.obj("friends")
            directoryAt = TimeSource.Monotonic.markNow()
        }
        if (feed != null) boardCache?.receive(feed, result, profile, user)
        snapshot = result
        if (room.isNotBlank()) inviteCode = ""
        dismissed = dismissed.intersect(incoming.map { it.str("id") }.toSet())
        return true
    }

    private suspend fun guarded(block: suspend () -> Unit) {
        mutex.withLock {
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { offline = true }
        }
    }

    fun startSelectedTitle(loaded: Boolean, state: PartyUiState, waitingRoom: String?, start: () -> Unit) {
        val selected = if (activeGroup.isEmpty()) waiting && host && waitingRoom == room else chooseFor == room
        if (loaded && room.isNotEmpty() && selected && state.party == null && !state.busy) {
            chooseFor = ""
            publishing = activeGroup.isNotEmpty()
            start()
        }
    }

    suspend fun monitor() {
        var retry = 2_000L
        while (currentCoroutineContext().isActive) {
            guarded { request("poll") }
            if (!offline) retry = 2_000L
            delay(when {
                offline && room.isNotEmpty() -> retry.also { retry = (retry * 2).coerceAtMost(20_000L) }
                offline -> 20_000L
                room.isNotBlank() -> 3_000L
                directoryUsers > 0 -> 6_000L
                !foreground && !watching -> 25_000L
                else -> 15_000L
            })
        }
    }

    private fun publishFields(party: ActiveParty) = mapOf(
        "playback" to party.code, "title" to party.media.title, "poster" to party.media.poster.orEmpty()
    )

    // A lobby never replaces an existing player session. Only bridge the accepted room once.
    suspend fun reconcile(onWatch: (PartyMedia) -> Unit) = guarded {
        if (!current || room.isEmpty()) return@guarded
        val state = services.state.value
        if (state.busy) return@guarded
        val party = state.party
        if (activeGroup.isNotBlank()) {
            if (publishing && party?.isHost == true && (linked.isEmpty() || linked == party.id)) {
                linked = party.id
                if (ownStream != party.code || publishedKey != party.media.key) {
                    val art = party.media.background?.substringAfterLast('/')?.let { "/$it" }
                        ?.takeIf { profileImagePath(it) != null } ?: party.media.metaId
                    if (request("broadcast", mapOf("playback" to party.code, "art" to art,
                        "title" to (party.media.socialPlayback(false)?.title ?: party.media.title.take(180))))) publishedKey = party.media.key
                }
            } else if (linked.isNotEmpty() && (linked != party?.id || publishing)) {
                if (ownStream.isNotEmpty() && !request("unbroadcast")) return@guarded
                linked = ""
                publishedKey = ""
                publishing = false
            } else if (party == null && ownStream.isNotEmpty() && !publishing) request("unbroadcast")
            else if (!publishing && party != null && linked == party.id &&
                snapshot.roomRows("members").none { it.obj("stream").str("playback") == party.code }) {
                linked = ""
                services.disconnect(party.id)
            }
            return@guarded
        }
        val code = snapshot.str("playback")
        when {
            linked.isNotEmpty() && linked != party?.id -> request("leave")
            party != null && party.isHost && host && (code != party.code || publishedKey != party.media.key) -> {
                linked = party.id
                if (request("publish", publishFields(party))) publishedKey = party.media.key
            }
            party != null && code == party.code -> linked = party.id
            party != null -> request("leave")
            code.isNotEmpty() && host && !snapshot.str("transferred").toBoolean() -> request("leave")
            code.isNotEmpty() -> {
                if (!services.canUse || !isValidPartyCode(code)) return@guarded
                val failure = services.join(code)
                val joined = services.state.value.party
                if (!current) return@guarded
                if (failure == null && joined?.code == code) {
                    linked = joined.id
                    expanded = false
                    if (watching) readyMedia = joined.media
                    else if (!com.nuvio.app.isDesktop) onWatch(joined.media)
                } else {
                    if (com.nuvio.app.features.party.shouldRetryPartyJoin(failure)) {
                        offline = true
                        return@guarded
                    }
                    problem = "Não foi possível entrar na reprodução. Peça outro convite."
                    expanded = true
                    request("leave")
                }
            }
        }
    }

    fun act(action: String, key: String = "", value: String = "", extra: Map<String, String> = emptyMap(), done: () -> Unit = {}) {
        if (busy) return
        busy = true
        val expected = room
        scope.launch {
            try {
                guarded {
                    problem = ""
                    if (expected != room || !current) return@guarded
                    val party = services.state.value.party
                    if (action in listOf("accept", "join", "create", "group_start", "group_join") && (party != null || !services.canUse)) {
                        problem = if (party != null) roomFailure("busy") else "Entre na sua conta do Nuvio para participar."
                        return@guarded
                    }
                    if (action == "invite" && room.isEmpty()) {
                        if (party?.isHost != true || !request("create")) return@guarded
                        linked = party.id
                        if (!request("publish", publishFields(party))) return@guarded
                        publishedKey = party.media.key
                    }
                    val leavingGroup = action == "leave" && activeGroup.isNotEmpty()
                    if (request(action, if (key.isEmpty()) extra else extra + (key to value))) {
                        if (leavingGroup && party != null) services.disconnect(party.id)
                        if (action == "create" && directoryUsers > 0) refreshFriends()
                        if (action == "accept") {
                            expanded = true
                            showOnNextVisit = true
                        }
                        done()
                    }
                }
            } finally { busy = false }
        }
    }
}

@Composable
internal fun rememberRooms(
    enabled: Boolean, profile: Int?, user: String?, watching: Boolean, onWatch: (PartyMedia) -> Unit,
    services: RoomServices = AppRoomServices,
    boardCache: SocialBoardCache? = null,
): SocialRooms? {
    if (!enabled || profile == null || user.isNullOrBlank()) return null
    return key(profile, user, services) {
        val scope = rememberCoroutineScope()
        val rooms = remember(boardCache) { SocialRooms(profile, user, scope, services = services, boardCache = boardCache) }
        val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
        SideEffect { rooms.foreground = lifecycle.isAtLeast(Lifecycle.State.STARTED) }
        val state by services.state.collectAsState()
        if (services === AppRoomServices) {
            val ref = SocialProfileAvatars.cachedForProfile(profile)?.catalogId
            LaunchedEffect(state.party?.id, ref) {
                state.party?.let { PartyRepository.shareAvatar(it.id, ref) }
            }
        }
        val open by rememberUpdatedState(onWatch)
        var previousPlayer by remember { mutableStateOf(watching) }
        LaunchedEffect(watching) {
            if (previousPlayer && !watching && rooms.room.isNotBlank() && state.party != null) {
                rooms.expanded = true
            }
            previousPlayer = watching
        }
        SideEffect { rooms.watching = watching }
        LaunchedEffect(rooms) { rooms.monitor() }
        LaunchedEffect(rooms, rooms.inboxVisible, lifecycle) {
            if (services === AppRoomServices && lifecycle.isAtLeast(Lifecycle.State.STARTED)) {
                while (isActive) {
                    rooms.syncFollowers()
                    delay(if (rooms.inboxVisible) 60_000L else 180_000L)
                }
            }
        }
        LaunchedEffect(rooms.room, rooms.host, rooms.snapshot["members"], rooms.snapshot.str("playback"), state.party?.id, state.party?.isHost, state.party?.media?.key,
            state.busy, rooms.offline) {
            if (rooms.room.isNotEmpty() && !rooms.offline) scope.launch { rooms.reconcile(open) }
        }
        rooms
    }
}
