package com.nuvio.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import com.nuvio.app.controller.controllerFocusable
import com.nuvio.app.core.ui.LocalScreenActive
import com.nuvio.app.features.cinema.*
import com.nuvio.app.features.trakt.TraktAuthRepository
import com.nuvio.app.features.trakt.toTraktImageUrl
import com.nuvio.app.features.profiles.ProfileRepository
import kotlinx.coroutines.*
import kotlinx.serialization.json.*

@Composable
internal fun SocialButton(label:String,selected:Boolean=false,action:()->Unit) {
    val shape=RoundedCornerShape(14.dp)
    val focusKey=rememberSaveable { kotlin.random.Random.nextLong().toString() }
    Text(label,modifier=Modifier.controllerFocusable(id="social_"+focusKey,shape=shape,selectLabel=label,onSelect=action)
        .background(if(selected) Color.White else Color.White.copy(alpha=.08f),shape)
        .clickable(onClick=action).padding(horizontal=18.dp,vertical=12.dp),
        color=if(selected) Color(0xFF101112) else Color.White,maxLines=1)
}

internal fun SocialPerson.socialPortrait(info: JsonObject?, searchAvatar: Pair<String, String>?): SocialProfileAvatar {
    val ref = searchAvatar?.takeIf { it.first == slug }?.second ?: info?.str("avatar").orEmpty()
    return SocialProfileAvatar(ref, info?.str("photo")?.toTraktImageUrl().orEmpty().ifBlank { photo })
}

private class InactiveSocialProfile(val status: JsonObject) : Exception()

internal data class PreviewBoardRequest(
    val padding: Dp, val openTitle: (String, String, String) -> Unit, val partyContent: (@Composable (() -> Unit) -> Unit)?,
)
internal val LocalPreviewBoard = staticCompositionLocalOf<PreviewBoardRequest?> { null }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SocialScreen(
    onBack: () -> Unit,
    onTitle: (String, String, String) -> Unit,
    session: OwnProfileSession? = null,
    initialTab: String = "Feed",
    partyContent: (@Composable (() -> Unit) -> Unit)? = null,
    onDrawerVisibilityChanged: ((Boolean) -> Unit)? = null,
    onSettings: (() -> Unit)? = null,
    topChromePadding: Dp = 0.dp,
) {
    val partyAvailable by com.nuvio.app.features.party.PartyRepository.available.collectAsState()
    val availableParty = partyContent.takeIf { partyAvailable }
    val demo = LocalFriendshipDemo.current
    if (demo != null && initialTab == "Feed") {
        CompositionLocalProvider(LocalPreviewBoard provides PreviewBoardRequest(topChromePadding, onTitle, availableParty)) { demo() }
        return
    }
    val account by TraktAuthRepository.uiState.collectAsState()
    val connected=account.mode==com.nuvio.app.features.trakt.TraktConnectionMode.CONNECTED
    val profile=ProfileRepository.activeProfileId
    val screenActive = LocalScreenActive.current
    val username=account.username.orEmpty()
    val focused = androidx.compose.ui.platform.LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(profile, connected, screenActive, initialTab, focused) {
        if (connected && screenActive && focused) {
            try { TraktAuthRepository.refreshUserSettings(profile) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { /* Keep the signed-in identity while offline. */ }
        }
    }
    val verified = verifiedCinemaForActiveProfile()
    val cinema = verified?.cinema
    key(profile,username,connected) {
        var tab by rememberSaveable { mutableStateOf("Feed") }
        var group by rememberSaveable { mutableStateOf("Amigos mútuos") }
        var query by rememberSaveable { mutableStateOf("") }
        var submittedQuery by rememberSaveable { mutableStateOf("") }
        var visited by rememberSaveable { mutableStateOf("") }
        var history by rememberSaveable { mutableStateOf(emptyList<String>()) }
        val person = visited.ifBlank { "me" }
        val own = visited.isEmpty() || visited.equals(username, ignoreCase = true)
        val inProfile = visited.isNotEmpty() || initialTab == "Meu perfil"
        val cache = session?.forOwner(profile, username, own && inProfile && connected)

        var page by rememberSaveable { mutableIntStateOf(1) }
        var retry by remember { mutableIntStateOf(0) }
        val scope = rememberCoroutineScope()
        val board = session?.forOwner(profile, username, connected)?.board ?: remember { SocialBoardCache(scope) }
        val visitor = remember(board, person, own, connected, screenActive, retry) {
            if (connected && screenActive && !own) board.visitor(person) else null
        }
        val saved = cache?.snapshot ?: visitor?.recent()
        val feed = tab == "Feed"
        val search = !feed && group == "Buscar"
        val path = when {
            feed || group == "Seguindo" -> "users/me/following"
            group == "Seguidores" -> "users/me/followers"
            search -> "search"
            else -> "users/me/friends"
        }
        val pageKey = SocialPageKey(path, page, if (search) submittedQuery else "")
        val content = remember(board, pageKey) { board.page(pageKey) }
        val people = content.people
        val rooms = LocalSocialRooms.current
        val catalog by com.nuvio.app.features.profiles.AvatarRepository.avatars.collectAsState()
        var partyVisible by remember { mutableStateOf(false) }
        val boardActive = screenActive && connected && !inProfile && !partyVisible
        DisposableEffect(rooms, boardActive) {
            if (boardActive) rooms?.board(true)
            onDispose { if (boardActive) rooms?.board(false) }
        }
        val statuses = rooms?.directorySnapshot
        val mutual = rooms?.friends.orEmpty()
        val apexWatching = remember(mutual, statuses, rooms?.offline) {
            if (rooms?.offline == true) emptyList()
            else mutual.filter { statuses?.obj(it.slug.lowercase())?.socialPlayback() != null }
        }
        // The activity feed is paged. Live Apex presence covers all mutual friends.
        val directory = remember(people, feed, apexWatching) {
            (if (feed) people + apexWatching else people).distinctBy { it.slug.lowercase() }.associateBy { it.slug }
        }
        val liveUsers = directory.values.toList()
        val activePlayback = remember(liveUsers, statuses, rooms?.offline) {
            if (rooms?.offline == true) emptyMap() else liveUsers.mapNotNull { person ->
                statuses?.obj(person.slug.lowercase())?.socialPlayback()?.let { person.slug to it }
            }.toMap()
        }
        LaunchedEffect(board, boardActive, liveUsers) {
            if (boardActive) liveUsers.forEach { user -> launch { board.monitor(user) } }
        }
        var searchAvatar by remember(content) { mutableStateOf<Pair<String, String>?>(null) }
        val portraits = remember(directory, statuses, catalog, searchAvatar) {
            directory.mapValues { (slug, person) ->
                val info = statuses?.obj(slug.lowercase())
                val photo = person.socialPortrait(info, searchAvatar)
                person.copy(photo = photo.photo(catalog) ?: person.photo)
            }
        }
        var remote by remember(tab, person, visitor) { mutableStateOf<JsonObject?>(saved?.data) }
        var editing by remember(tab, person, visitor) { mutableStateOf(false) }
        var followStatus by remember(visited, visitor) { mutableStateOf(visitor?.followStatus) }
        var followLoading by remember(visited, visitor) { mutableStateOf(visitor?.followStatus == null) }
        var followMessage by remember(visited) { mutableStateOf("") }
        val cachedAvatar = if (own && SocialSync.configured) SocialProfileAvatars.cachedForProfile(profile) else null
        val latestAvatar by rememberUpdatedState(cachedAvatar)
        var avatar by remember(person, visitor) { mutableStateOf(saved?.avatar) }
        var compare by remember(person) { mutableStateOf(false) }
        var message by remember { mutableStateOf("") }
        var about by remember(person, visitor) { mutableStateOf(saved?.about.orEmpty()) }
        var displayName by remember(person, visitor) { mutableStateOf(saved?.name.orEmpty()) }
        val needsInitialLoad = if (inProfile) saved == null else !content.loaded ||
            (feed && people.isNotEmpty() && content.events.isEmpty() && content.feed.remaining == 0L)
        var busy by remember(content, person, feed, visitor) { mutableStateOf(needsInitialLoad) }
        val favoriteLogos = cache?.logos ?: remember { mutableMapOf<Pair<String, String>, String?>() }
        val listState = if (feed) content.scroll else content.peopleScroll
        var genreTimes by remember(person, own, visitor) { mutableStateOf((cache?.genres ?: visitor?.genres).orEmpty()) }
        LaunchedEffect(inProfile, person, own, retry, screenActive) {
            if (!inProfile || !screenActive || !connected) return@LaunchedEffect
            try {
                if (visitor?.genres != null || cache?.genresTime?.elapsedNow()?.inWholeSeconds?.let { it < 60 } == true) return@LaunchedEffect
                val history = SocialData.rows(SocialData.user(if (own) "me" else person) + "/history?limit=100&extended=full")
                genreTimes = watchedGenreTimes(history)
                visitor?.genres = genreTimes
                cache?.genres = genreTimes
                cache?.genresTime = kotlin.time.TimeSource.Monotonic.markNow()
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { /* History may be private. */ }
        }
        var friendshipRanking by remember(person, own, visitor) {
            mutableStateOf(cache?.ranking ?: visitor?.ranking)
        }
        LaunchedEffect(inProfile, person, own, retry, screenActive) {
            if (!inProfile || !screenActive || !connected || !SocialSync.configured) return@LaunchedEffect
            try {
                if (visitor?.ranking != null || cache?.rankingTime?.elapsedNow()?.inWholeSeconds?.let { it < 60 } == true) return@LaunchedEffect
                friendshipRanking = fetchFriendshipRanking(profile, username, if (own) "me" else person)
                visitor?.ranking = friendshipRanking
                cache?.ranking = friendshipRanking
                cache?.rankingTime = kotlin.time.TimeSource.Monotonic.markNow()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // The rest of the profile can load independently of the ranking.
            }
        }
        LaunchedEffect(visited, retry, visitor) {
            if (!screenActive || visitor?.followStatus != null) return@LaunchedEffect
            if (visited.isBlank() || visited.equals(username, ignoreCase = true)) return@LaunchedEffect
            followStatus = null
            followLoading = true
            followMessage = ""
            try {
                followStatus = SocialData.followStatus(visited)
                visitor?.followStatus = followStatus
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                followMessage = "Vínculo no Trakt indisponível."
            } finally {
                if (isActive) followLoading = false
            }
        }
        LaunchedEffect(content, feed, visited, retry, screenActive, partyVisible) {
            if (!connected || !screenActive || (!inProfile && partyVisible)) return@LaunchedEffect
            if (saved != null && (!own || retry == 0)) {
                busy = false
                message = ""
                return@LaunchedEffect
            }
            busy = needsInitialLoad
            editing = false
            compare = false
            message = ""
            try {
                if (SocialSync.configured) {
                    try {
                        board.activation.run(board.scope) {
                            val status = SocialSync.call("read", profile, username) { put("statusOnly", true) }
                            if (status.str("active") != "true") throw InactiveSocialProfile(status)
                        }
                    } catch (inactive: InactiveSocialProfile) {
                        remote = inactive.status
                        editing = true
                        return@LaunchedEffect
                    }
                    if(inProfile) {
                        remote = SocialSync.call("read", profile, username) {
                            put("slug", person)
                            if (own) put("includeCollectionItems", true)
                        }
                    }
                }
                if(inProfile) {
                    val data=SocialData.request(SocialData.user(person)+"?extended=full").jsonObject
                    val photo = data.traktProfileAvatarUrl()
                    avatar = photo
                    if (visited.isBlank() && username.isNotBlank() && SocialSync.configured) {
                        SocialProfileAvatars.rememberPhoto(profile, username,
                            (latestAvatar ?: SocialProfileAvatar()).withPreferences(remote?.obj("prefs")).copy(traktUrl = photo))
                    }
                    displayName = data.str("name")
                    about=data.str("about")
                    ensureActive()
                    remote?.let {
                        val snapshot = OwnProfileSnapshot(it, displayName, about, avatar)
                        cache?.snapshot = snapshot
                        visitor?.save(snapshot)
                    }
                } else {
                    if (search && pageKey.query.isBlank()) return@LaunchedEffect
                    content.directory.run(board.scope) {
                        val rows = if (search) SocialData.findUser(pageKey.query)
                            else SocialData.rows("$path?page=${pageKey.number}&limit=10&extended=full")
                        content.updatePeople(rows.mapNotNull { ((it["user"] as? JsonObject) ?: it).toSocialPerson() }
                            .distinctBy { it.slug })
                    }
                    val users = content.people
                    if (users.isEmpty()) return@LaunchedEffect
                    if (!feed) busy = false
                    coroutineScope {
                        // Trakt search returns one exact profile, including non-mutual users.
                        if (search && SocialSync.configured) launch {
                            val slug = users.single().slug
                            try {
                                val result = SocialSync.call("read", profile, username) { put("slug", slug) }
                                ensureActive()
                                searchAvatar = slug to result.obj("prefs").str("avatar")
                            } catch (e: CancellationException) { throw e }
                            catch (_: Exception) { /* Keep the Trakt search result available. */ }
                        }
                        if (path == "users/me/friends" && SocialSync.configured) launch {
                            try {
                                content.friendships.run(board.scope) {
                                    content.levels = fetchFriendshipLevels(profile, username, users.map { it.slug })
                                }
                            } catch (e: CancellationException) { throw e }
                            catch (_: Exception) { /* Keep the last confirmed levels. */ }
                        }
                        if (feed) {
                            board.trackFeed(content)
                            delay(content.feed.remaining)
                            while (isActive) {
                                content.feed.run(board.scope) {
                                    board.trackFeed(content)
                                    content.partial = !loadFeed(users, board, awards = if (!SocialSync.configured) null else {
                                        { content.awards.refresh(users.map { it.slug }, pageKey.number, profile, username,
                                            publish = content::replace) }
                                    }, publish = content::replace)
                                }
                                busy = false
                                delay(300_000)
                            }
                        }
                    }
                }
            } catch(e:CancellationException){throw e}
            catch (_: SocialAccessDenied) {
                if (!own) board.forgetVisitor(person)
                content.updatePeople(emptyList())
                content.directory.invalidate()
                message = "Confira as permissões do Trakt para acessar estes dados."
            }
            catch(_:Exception){message="Dados indisponíveis. Confira sua conexão e as permissões do Trakt."}
            finally { if(isActive) busy=false }
        }
        val showProfile = connected && inProfile && !editing
        if (showProfile) {
            key(person) {
                val canEdit = own && remote?.str("active") == "true"
                val profilePhoto = avatar ?: cachedAvatar?.traktUrl.orEmpty()
                SocialProfilePage(
                    data = if (own && verified != null) remote?.let {
                        JsonObject(it + ("medals" to verified.medals))
                    } else remote,
                    username = visited.ifBlank { username },
                    name = displayName,
                    traktAvatar = profilePhoto,
                    cachedPhoto = cachedAvatar,
                    about = about,
                    counts = if (own && verified != null) verified.watchCounts else remote.socialVerifiedCounts(),
                    genreTimes = genreTimes,
                    friendshipRanking = friendshipRanking,
                    onRankProfile = { slug ->
                        if (!slug.equals(person, true)) {
                            history = history + visited
                            visited = slug
                        }
                    },
                    loading = busy,
                    message = message.ifBlank { followMessage },
                    onBack = {
                        if (history.isNotEmpty()) {
                            visited = history.last()
                            history = history.dropLast(1)
                        } else if (visited.isNotEmpty()) {
                            visited = ""
                            if (tab != "Amigos") {
                                tab = "Amigos"
                                page = 1
                                            }
                        } else onBack()
                    },
                    onTitle = onTitle,
                    onSave = if (canEdit) { pending, original ->
                        val latest = SocialSync.call("read", profile, username) { put("includeCollectionItems", true) }
                        check(latest.str("active") == "true")
                        val prefs = pending.update(latest.obj("prefs"), original)
                        if (prefs.toString().length > PROFILE_PREFERENCES_LIMIT) {
                            throw ProfileSaveException("A lista de favoritos ocupa o espaço disponível. Remova um título e tente novamente.")
                        }
                        val result = if (pending.pendingPhoto != null) {
                            if (latest.str("avatarOrigin").isBlank()) throw ProfileSaveException("O armazenamento de fotos do Apex ainda não está configurado.")
                            SocialSync.call("save_avatar", profile, username) {
                                put("prefs", prefs)
                                put("photoWebp", kotlin.io.encoding.Base64.encode(pending.pendingPhoto))
                            }
                        } else SocialSync.call("save", profile, username) { put("prefs", prefs) }
                        check(result.str("saved") == "true")
                        val savedPrefs = if (pending.pendingPhoto == null) prefs else {
                            val ref = result.str("avatar")
                            check(SocialSync.photoUrl(ref) != null)
                            JsonObject(prefs + ("avatar" to JsonPrimitive(ref)))
                        }
                        remote = JsonObject(latest + ("prefs" to savedPrefs))
                        cache?.snapshot = OwnProfileSnapshot(requireNotNull(remote), displayName, about, avatar)
                        cache?.logos?.keys?.removeAll { key -> pending.favorites.none { it.key == key.first } }
                        SocialProfileAvatars.rememberPhoto(profile, username, SocialProfileAvatar(savedPrefs.str("avatar"), profilePhoto))
                    } else null,
                    fetchTitles = { fetchProfileCatalog(profile, username, it) },
                    fetchCovers = { fetchProfileCovers(profile, username, it) },
                    fetchFavoriteLogo = { item, language ->
                        val logoKey = item.key to language
                        if (favoriteLogos.containsKey(logoKey)) favoriteLogos[logoKey]
                        else fetchProfileFavoriteLogo(profile, username, item, language).also { favoriteLogos[logoKey] = it }
                    },
                    localAwards = cinema?.takeIf { own && it.profileId == profile }?.trophies().orEmpty(),
                    previewAward = if (own) com.nuvio.app.features.cinema.featuredTrophyPreview() else null,
                    onDrawerVisibilityChanged = onDrawerVisibilityChanged,
                    topChromePadding = topChromePadding,
                    showVisitorBack = !own,
                    onSettings = onSettings.takeIf { own },
                    visitorActions = if (own) null else {
                        {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                itemVerticalAlignment = Alignment.CenterVertically,
                            ) {
                                ProfileAction(
                                    "profile_compare", if (compare) "Fechar comparação" else "Comparar perfis",
                                    icon = Icons.Outlined.CompareArrows, background = ProfileActionBackground.Subtle,
                                ) { compare = !compare }
                                val status = followStatus
                                when {
                                    followLoading -> Text("Consultando vínculo…", color = ProfileMuted,
                                        style = MaterialTheme.typography.bodySmall)
                                    status == SocialData.FollowStatus.Pending ->
                                        Text("Solicitação pendente", color = ProfileMuted,
                                            style = MaterialTheme.typography.bodySmall)
                                    status != null -> {
                                        val follow = status == SocialData.FollowStatus.None
                                        ProfileAction(
                                            "profile_follow", if (follow) "Seguir" else "Deixar de seguir",
                                            icon = if (follow) Icons.Outlined.PersonAdd else Icons.Outlined.PersonRemove,
                                            background = ProfileActionBackground.Subtle,
                                        ) {
                                            val target = person
                                            followLoading = true
                                            followMessage = ""
                                            scope.launch {
                                                try {
                                                    SocialData.changeFollow(target, follow)
                                                    board.forgetVisitor(target)
                                                    board.invalidatePeople()
                                                    if (visited == target) retry++
                                                } catch (e: CancellationException) {
                                                    throw e
                                                } catch (_: Exception) {
                                                    if (visited == target) {
                                                        followMessage = "Não foi possível atualizar o vínculo no Trakt."
                                                        followLoading = false
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    },
                    comparison = if (!own && compare) {
                        { SocialComparison(visited, remote, profile, username, onTitle) }
                    } else null,
                )
            }
        } else if (editing && remote != null) {
            SocialStatusPage(topChromePadding) {
                SocialEditor(requireNotNull(remote), profile, username, cancel = onBack, saved = { editing = false; retry++ })
            }
        } else if (!connected) {
            SocialTabsFrame(topChromePadding, tab != "Amigos", { tab = if (it) "Feed" else "Amigos" }, availableParty) {
                Text(
                    if (account.credentialsConfigured) "Conecte o Trakt nas configurações para acessar o Social."
                    else "O Trakt ainda não foi configurado nesta versão do Nuvio.",
                    color = ProfileMuted,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else {
            SocialBoard(
                partyContent = availableParty,
                feedSelected = tab != "Amigos",
                group = group,
                query = query,
                searched = submittedQuery.isNotEmpty(),
                people = people.map { portraits[it.slug] ?: it },
                friendshipLevels = content.levels,
                events = content.events,
                watching = board.liveEvents(liveUsers).filterNot {
                    statuses?.obj(it.person.lowercase())?.yes("activityHidden") == true
                },
                apexWatching = activePlayback,
                onPartyVisibilityChanged = { partyVisible = it },
                directory = portraits,
                busy = busy && content.events.isEmpty(),
                message = message.ifBlank {
                    when {
                        feed && content.partial && content.events.isEmpty() -> "Algumas atividades não estão disponíveis."
                        !SocialSync.configured -> "Sincronização do Apex Social indisponível."
                        else -> ""
                    }
                },
                listState = listState,
                onTab = { feed ->
                    val destination = if (feed) "Feed" else "Amigos"
                    if (destination != tab) {
                        tab = destination
                        page = 1
                    }
                },
                onGroup = {
                    if (group != it || tab != "Amigos") {
                        tab = "Amigos"
                        group = it
                        page = 1
                    }
                },
                onQuery = { query = it },
                onSearch = {
                    if (submittedQuery == query.trim()) content.directory.invalidate()
                    submittedQuery = query.trim()
                    page = 1
                    retry++
                },
                onPrevious = if (page > 1) ({ page-- }) else null,
                onMore = if (people.size == 10 && (tab != "Amigos" || group != "Buscar")) ({ page++ }) else null,
                onPerson = { visited = it },
                onTitle = onTitle,
                topChromePadding = topChromePadding,
            )
        }
    }
}
