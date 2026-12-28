package com.nuvio.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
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
        val saved = cache?.snapshot
        var page by rememberSaveable { mutableIntStateOf(1) }
        var retry by remember { mutableIntStateOf(0) }
        var people by remember { mutableStateOf(emptyList<SocialPerson>()) }
        val directory = remember { mutableStateMapOf<String, SocialPerson>() }
        val rooms = LocalSocialRooms.current
        val catalog by com.nuvio.app.features.profiles.AvatarRepository.avatars.collectAsState()
        val boardActive = screenActive && connected && !inProfile
        DisposableEffect(rooms, boardActive) {
            if (boardActive) rooms?.board(true)
            onDispose { if (boardActive) rooms?.board(false) }
        }
        val statuses = rooms?.snapshot?.obj("friends")
        val portraits = remember(directory.toMap(), statuses, catalog) {
            directory.mapValues { (slug, person) ->
                val info = statuses?.obj(slug.lowercase())
                val photo = SocialProfileAvatar(info?.str("avatar").orEmpty(),
                    info?.str("photo")?.let { it.toTraktImageUrl() }.orEmpty().ifBlank { person.photo })
                person.copy(photo = photo.photo(catalog) ?: person.photo)
            }
        }
        var activatedAt by remember { mutableStateOf<kotlin.time.TimeMark?>(null) }
        val pages = remember { mutableMapOf<List<Any>, SocialPage>() }
        val pageKey = if (tab == "Feed") listOf(tab, page) else listOf(tab, group, submittedQuery, page)
        val cachedPage = pages[pageKey]
        var events by remember(tab, person) { mutableStateOf(emptyList<SocialEvent>()) }
        var watching by remember { mutableStateOf(emptyList<SocialEvent>()) }
        var remote by remember(tab, person) { mutableStateOf<JsonObject?>(saved?.data) }
        var editing by remember(tab, person) { mutableStateOf(false) }
        var followStatus by remember(visited) { mutableStateOf<SocialData.FollowStatus?>(null) }
        var followLoading by remember(visited) { mutableStateOf(true) }
        var followMessage by remember(visited) { mutableStateOf("") }
        val cachedAvatar = if (own && SocialSync.configured) SocialProfileAvatars.cachedForProfile(profile) else null
        val latestAvatar by rememberUpdatedState(cachedAvatar)
        var avatar by remember(person) { mutableStateOf(saved?.avatar) }
        var compare by remember(person) { mutableStateOf(false) }
        var message by remember { mutableStateOf("") }
        var about by remember(person) { mutableStateOf(saved?.about.orEmpty()) }
        var displayName by remember(person) { mutableStateOf(saved?.name.orEmpty()) }
        var busy by remember { mutableStateOf(false) }
        val favoriteLogos = cache?.logos ?: remember { mutableMapOf<Pair<String, String>, String?>() }
        val scope=rememberCoroutineScope()
        val listState = rememberLazyListState()
        val friendshipSlugs = if (!inProfile && tab == "Amigos" && group == "Amigos mútuos") {
            people.map { it.slug }
        } else emptyList()
        var friendshipLevels by remember(friendshipSlugs, page, retry, screenActive) {
            mutableStateOf(emptyMap<String, FriendshipLevel>())
        }
        LaunchedEffect(friendshipSlugs, page, retry, screenActive) {
            if (!screenActive || !connected || !SocialSync.configured || friendshipSlugs.isEmpty()) return@LaunchedEffect
            try {
                friendshipLevels = fetchFriendshipLevels(profile, username, friendshipSlugs)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // A level is only shown after the server confirms it.
            }
        }
        var genreTimes by remember(person, own) { mutableStateOf(cache?.genres.orEmpty()) }
        LaunchedEffect(inProfile, person, own, retry, screenActive) {
            if (!inProfile || !screenActive || !connected) return@LaunchedEffect
            try {
                val history = SocialData.rows(SocialData.user(if (own) "me" else person) + "/history?limit=100&extended=full")
                genreTimes = watchedGenreTimes(history)
                cache?.genres = genreTimes
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { /* History may be private. */ }
        }
        var friendshipRanking by remember(person, own, retry, screenActive) {
            mutableStateOf<List<FriendshipRankEntry>?>(cache?.ranking)
        }
        LaunchedEffect(inProfile, person, own, retry, screenActive) {
            if (!inProfile || !screenActive || !connected || !SocialSync.configured) return@LaunchedEffect
            try {
                friendshipRanking = fetchFriendshipRanking(profile, username, if (own) "me" else person)
                cache?.ranking = friendshipRanking
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // The rest of the profile can load independently of the ranking.
            }
        }
        LaunchedEffect(visited, retry) {
            if (visited.isBlank() || visited.equals(username, ignoreCase = true)) return@LaunchedEffect
            followStatus = null
            followLoading = true
            followMessage = ""
            try {
                followStatus = SocialData.followStatus(visited)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                followMessage = "Vínculo no Trakt indisponível."
            } finally {
                if (isActive) followLoading = false
            }
        }
        LaunchedEffect(tab,group,visited,page,retry,boardActive,submittedQuery) {
            if(!connected || !inProfile && !boardActive) return@LaunchedEffect
            if (saved != null && retry == 0) {
                busy = false
                message = ""
                return@LaunchedEffect
            }
            busy=true
            remote=null
            editing=false
            compare=false
            avatar=null
            message=""
            people = cachedPage?.people.orEmpty()
            events = cachedPage?.events.orEmpty()
            watching = cachedPage?.watching.orEmpty()
            about=""
            displayName = ""
            try {
                if(SocialSync.configured) {
                    if (activatedAt?.elapsedNow()?.inWholeSeconds?.let { it < 180 } != true) {
                        val status = SocialSync.call("read", profile, username) { put("statusOnly", true) }
                        if (status.str("active") != "true") {
                            remote = status
                            editing = true
                            return@LaunchedEffect
                        }
                        activatedAt = kotlin.time.TimeSource.Monotonic.markNow()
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
                    remote?.let { cache?.snapshot = OwnProfileSnapshot(it, displayName, about, avatar) }
                } else {
                    val path=when {
                        tab=="Feed" -> "users/me/following"
                        group=="Seguidores" -> "users/me/followers"
                        group=="Seguindo" -> "users/me/following"
                        else -> "users/me/friends"
                    }
                    if(group=="Buscar" && tab=="Amigos" && submittedQuery.isBlank()) return@LaunchedEffect
                    val rows = if (tab == "Amigos" && group == "Buscar") {
                        SocialData.findUser(submittedQuery)
                    } else {
                        SocialData.rows("$path?page=$page&limit=10&extended=full")
                    }
                    people = rows.mapNotNull { ((it["user"] as? JsonObject) ?: it).toSocialPerson() }.distinctBy { it.slug }
                    people.forEach { person ->
                        val cached = directory[person.slug]
                        directory[person.slug] = person.copy(
                            name = person.name.ifBlank { cached?.name.orEmpty() },
                            photo = person.photo.ifBlank { cached?.photo.orEmpty() },
                        )
                    }
                    val users = people
                    watching = watching.filter { event -> users.any { it.slug == event.person } }
                    val feed = tab == "Feed"
                    events = events.filter { event -> users.any { it.slug == event.person } }
                    val cacheKey = pageKey
                    var refreshed = cachedPage?.feedTime
                    fun savePage() {
                        if (pages.size >= 8 && cacheKey !in pages) pages.remove(pages.keys.first())
                        pages[cacheKey] = SocialPage(users, events, watching, refreshed)
                    }
                    savePage()
                    coroutineScope {
                        launch {
                            while (isActive && users.isNotEmpty()) {
                                refreshWatching(users) { slug, event ->
                                    watching = watching.filterNot { it.person == slug } + listOfNotNull(event)
                                    savePage()
                                }
                                delay(30_000)
                            }
                        }
                        if (feed && users.isNotEmpty()) {
                            if (cachedPage?.people?.map { it.slug } == users.map { it.slug } && retry == 0) {
                                val remaining = 60_000L - (refreshed?.elapsedNow()?.inWholeMilliseconds ?: 60_000L)
                                if (remaining > 0L) {
                                    busy = false
                                    delay(remaining)
                                }
                            }
                            while (isActive) {
                                val entries = mutableMapOf<String, List<SocialEvent>>()
                                loadFeed(users, profile, username, { message = "Algumas atividades não estão disponíveis." }) { slug, rows ->
                                    entries[slug] = rows
                                    val pending = events.filter { it.person !in entries && users.any { u -> u.slug == it.person } }
                                    events = (groupedFeed(entries.values.flatten()) + pending).sortedByDescending { it.date }
                                    savePage()
                                }
                                refreshed = kotlin.time.TimeSource.Monotonic.markNow()
                                savePage()
                                busy = false
                                delay(300_000)
                            }
                        } else busy = false
                    }
                }
            } catch(e:CancellationException){throw e}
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
                                scope.launch { listState.scrollToItem(0) }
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
            fun goToPage(value: Int) {
                page = value
                scope.launch { listState.scrollToItem(0) }
            }
            SocialBoard(
                partyContent = availableParty,
                feedSelected = tab != "Amigos",
                group = group,
                query = query,
                searched = submittedQuery.isNotEmpty(),
                people = people.map { portraits[it.slug] ?: it },
                friendshipLevels = friendshipLevels.takeIf { group == "Amigos mútuos" }.orEmpty(),
                events = events,
                watching = watching,
                directory = portraits,
                busy = busy,
                message = message.ifBlank {
                    if (SocialSync.configured) "" else "Sincronização do Nuvio Social indisponível."
                },
                listState = listState,
                onTab = { feed ->
                    val destination = if (feed) "Feed" else "Amigos"
                    if (destination != tab) {
                        tab = destination
                        goToPage(1)
                    }
                },
                onGroup = {
                    if (group != it || tab != "Amigos") {
                        tab = "Amigos"
                        group = it
                        goToPage(1)
                    }
                },
                onQuery = { query = it },
                onSearch = {
                    submittedQuery = query.trim()
                    goToPage(1)
                    retry++
                },
                onPrevious = if (page > 1) ({ goToPage(page - 1) }) else null,
                onMore = if (people.size == 10 && (tab != "Amigos" || group != "Buscar")) ({ goToPage(page + 1) }) else null,
                onPerson = { visited = it },
                onTitle = onTitle,
                topChromePadding = topChromePadding,
            )
        }
    }
}
