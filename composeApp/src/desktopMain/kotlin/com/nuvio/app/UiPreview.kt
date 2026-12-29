package com.nuvio.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.nuvio.app.core.network.NetworkCondition
import com.nuvio.app.core.ui.Chip
import com.nuvio.app.core.ui.DialogButton
import com.nuvio.app.core.ui.DialogButtonStyle
import com.nuvio.app.core.ui.DialogButtons
import com.nuvio.app.core.ui.DialogSurface
import com.nuvio.app.core.ui.NuvioDropdownChip
import com.nuvio.app.core.ui.NuvioDropdownOption
import com.nuvio.app.core.ui.NuvioIconActionButton
import com.nuvio.app.core.ui.NuvioInfoBadge
import com.nuvio.app.core.ui.NuvioInputField
import com.nuvio.app.core.ui.NuvioPrimaryButton
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.core.ui.NuvioToastController
import com.nuvio.app.core.ui.NuvioToastHost
import com.nuvio.app.core.ui.Slider
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.catalog.CatalogTarget
import com.nuvio.app.features.details.components.DetailActions
import com.nuvio.app.features.home.HomeCatalogSection
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.search.DiscoverUiState
import com.nuvio.app.features.search.DockSearchState
import com.nuvio.app.features.search.SearchEmptyStateReason
import com.nuvio.app.features.search.SearchUiState
import com.nuvio.app.features.search.TvSearchWorkspace
import com.nuvio.app.features.search.rememberDockSearchState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.tv_profile_horizon
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.decodeToImageBitmap
import java.util.Base64
import kotlin.math.roundToInt

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Nuvio · Prévia de interface",
        state = rememberWindowState(width = 920.dp, height = 760.dp),
    ) {
        CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(enabled = true, setEnabled = {})) {
            NuvioTheme(darkTheme = true) {
                val colors = MaterialTheme.nuvio.colors
                Surface(Modifier.fillMaxSize(), color = colors.background, contentColor = colors.textPrimary) {
                    val state = remember { UiPreviewState() }
                    val search = rememberDockSearchState(profileId = null)
                    Box {
                        UiPreview(state, search)
                        NuvioToastHost()
                    }
                }
            }
        }
    }
}

@Stable
private class UiPreviewState {
    var notifications by mutableStateOf(System.getenv("NUVIO_INBOX_PREVIEW") == "1")
    var friendship by mutableStateOf(true)
    var showComponents by mutableStateOf(false)
    var dock by mutableStateOf(TvDockPreferences(idleBehavior = TvDockIdleBehavior.AlwaysVisible))
    var tab by mutableStateOf(HtpcTab.Home)
    var focusRequests by mutableIntStateOf(0)
    var photoOnly by mutableStateOf(false)
    var buttonEnabled by mutableStateOf(true)
}

@Composable
private fun UiPreview(state: UiPreviewState, search: DockSearchState) {
    val scrollState = rememberScrollState()
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Notificações", state.notifications, { state.notifications = true })
            Chip("Amizades", !state.notifications && state.friendship, { state.notifications = false; state.friendship = true })
            Chip("Menu e busca", !state.notifications && !state.friendship && !state.showComponents, { state.notifications = false; state.friendship = false; state.showComponents = false })
            Chip("Componentes", !state.notifications && !state.friendship && state.showComponents, { state.notifications = false; state.friendship = false; state.showComponents = true })
        }
        if (state.notifications) PreviewNotifications(search)
        else if (state.friendship) FriendshipDemo() else if (state.showComponents) {
            PreviewComponents(state)
        } else {
            Column(
                Modifier.verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PreviewDock(state, search)
            }
        }
    }
}

@Composable
private fun PreviewNotifications(search: DockSearchState) {
    val scope = rememberCoroutineScope()
    val rooms = remember {
        val sample = Json.parseToJsonElement("""{
            "room":"demo","host":true,"code":"0123456789",
            "members":[{"name":"Ana","host":true},{"name":"Bia"}],
            "messages":[{"name":"Bia","body":"Vamos assistir?"}],
            "unread":true,"inbox":[
                {"id":"1","kind":"follow","actor":"Marina","slug":"marina","minutes":1},
                {"id":"2","kind":"session","title":"Cinema de sexta","actor":"Bia","minutes":2,"active":true},
                {"id":"3","kind":"group","title":"Clube do terror","actor":"João","minutes":48,"active":true}
            ]}""").jsonObject
        SocialRooms(-1, "demo", scope, sample).apply { inboxVisible = true }
    }
    CompositionLocalProvider(LocalSocialRooms provides rooms) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().padding(top = HtpcChromeHeight)) { SocialRoomPage({}, {}, {}) }
            TvModernSidebar(HtpcTab.Social, {}, collapseAfterMillis = 120_000, dockSearch = search)
            RoomOverlay {}
            InboxOverlay(rooms)
        }
    }
}

@Composable
private fun PreviewDock(state: UiPreviewState, search: DockSearchState) {
    val haze = rememberHazeState()
    val tokens = MaterialTheme.nuvio
    val dock = state.dock
    val searching = state.tab == HtpcTab.Search && !state.photoOnly

    Box(Modifier.fillMaxWidth().height(if (searching) 390.dp else 248.dp).clip(tokens.shapes.button)) {
        Box(Modifier.matchParentSize().hazeSource(haze)) {
            if (searching) {
                PreviewSearchResults(search)
            } else {
                Image(
                    painter = painterResource(Res.drawable.tv_profile_horizon),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    alignment = BiasAlignment(0f, .8f),
                    contentScale = ContentScale.Crop,
                )
            }
        }
        if (!state.photoOnly) {
            CompositionLocalProvider(LocalTvDockConfiguration provides TvDockConfiguration(dock)) {
                TvModernSidebar(
                    selectedTab = state.tab,
                    onSelectTab = { tab ->
                        if (tab == HtpcTab.Search && state.tab != tab) state.focusRequests++
                        state.tab = tab
                    },
                    hazeState = haze,
                    dockSearch = search,
                    searchFocusRequestCount = state.focusRequests,
                )
            }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip("Com menu", !state.photoOnly, { state.photoOnly = false })
        Chip("Só imagem", state.photoOnly, { state.photoOnly = true })
    }
    PreviewChoices("Estilo", dock.style, listOf(
        TvDockStyle.Glass to "Vidro discreto", TvDockStyle.DarkAcrylic to "Acrílico escuro",
        TvDockStyle.Graphite to "Grafite", TvDockStyle.Frosted to "Vidro claro",
    )) { state.dock = dock.copy(style = it) }
    PreviewChoices("Tamanho", dock.size, listOf(
        TvDockSize.Small to "Pequeno", TvDockSize.Medium to "Médio", TvDockSize.Large to "Grande",
    )) { state.dock = dock.copy(size = it) }
    PreviewChoices("Posição", dock.position, listOf(
        TvDockPosition.Left to "Esquerda", TvDockPosition.Center to "Centro", TvDockPosition.Right to "Direita",
    )) { state.dock = dock.copy(position = it) }
    PreviewChoices("Após inatividade", dock.idleBehavior, listOf(
        TvDockIdleBehavior.Adaptive to "Por dispositivo", TvDockIdleBehavior.AlwaysVisible to "Manter aberto",
        TvDockIdleBehavior.Minimize to "Reduzir", TvDockIdleBehavior.Hide to "Ocultar",
    )) { state.dock = dock.copy(idleBehavior = it) }
}

@Composable
private fun PreviewSearchResults(search: DockSearchState) {
    val query = search.query.trim()
    val items by produceState(emptyList<MetaPreview>()) {
        val artwork = Res.readBytes("drawable/tv_profile_horizon.jpg")
        val poster = "data:image/jpeg;base64,${Base64.getEncoder().encodeToString(artwork)}"
        value = listOf(
            MetaPreview("horizon", "movie", "Além do Horizonte", poster = poster),
            MetaPreview("desert", "series", "Horizontes do Deserto", poster = poster),
            MetaPreview("sunset", "movie", "O Último Pôr do Sol", poster = poster),
        )
    }
    val matches = remember(items, query) { items.filter { it.name.contains(query, ignoreCase = true) } }
    TvSearchWorkspace(
        query = query,
        list = rememberLazyListState(),
        results = SearchUiState(
            sections = listOf(HomeCatalogSection(
                key = "preview", title = "Catálogo de exemplo", subtitle = "", addonName = "",
                target = CatalogTarget.Library(contentType = "movie", sectionType = "preview"), items = matches,
            )),
            emptyStateReason = SearchEmptyStateReason.NoResults.takeIf { matches.isEmpty() },
        ),
        discover = DiscoverUiState(items = items),
        waiting = false,
        loadingSources = false,
        network = NetworkCondition.Online,
        watched = emptySet(),
        completed = emptySet(),
        submitted = search.submission,
        onHandled = search::consumeSubmission,
        onRetry = {},
        onPosterClick = { NuvioToastController.show(it.name) },
        onPosterLongClick = null,
        topChromePadding = HtpcChromeHeight,
    )
}

@Composable
private fun PreviewComponents(state: UiPreviewState) {
    var buttonClicks by remember { mutableIntStateOf(0) }
    var saved by remember { mutableStateOf(false) }
    var watched by remember { mutableStateOf(false) }
    var shuffle by remember { mutableStateOf(false) }
    var dialogOpen by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var volume by remember { mutableStateOf(.65f) }
    val options = remember { listOf(NuvioDropdownOption("all", "Todos"), NuvioDropdownOption("films", "Filmes"),
        NuvioDropdownOption("series", "Séries")) }
    var filter by remember { mutableStateOf(options.first()) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Botões", style = MaterialTheme.typography.titleLarge)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Ativar botão principal")
            Switch(checked = state.buttonEnabled, onCheckedChange = { state.buttonEnabled = it })
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NuvioPrimaryButton(
                text = if (buttonClicks == 0) "Continuar" else "Cliques: $buttonClicks",
                modifier = Modifier.widthIn(max = 320.dp),
                enabled = state.buttonEnabled,
                onClick = { buttonClicks++ },
            )
            NuvioIconActionButton(Icons.Outlined.Refresh, "Zerar cliques", onClick = { buttonClicks = 0 })
        }
        Text("Ações de filmes e séries", style = MaterialTheme.typography.titleMedium)
        DetailActions(
            playLabel = "Assistir", playEnabled = state.buttonEnabled, isSaved = saved,
            isWatched = watched, isTablet = false, shuffleEnabled = shuffle,
            onPlayClick = { NuvioToastController.show("Reprodução selecionada") }, onPlayLongClick = null,
            onShuffleClick = { shuffle = !shuffle }, onWatchedClick = { watched = !watched },
            onSaveClick = { saved = !saved }, onSaveLongClick = null,
        )

        Text("Campos e seleção", style = MaterialTheme.typography.titleLarge)
        NuvioInputField(name, { name = it }, "Nome do perfil", Modifier.widthIn(max = 420.dp))
        NuvioDropdownChip("Tipo de conteúdo", filter.label, filter.key, options, onSelected = { filter = it })
        Text("Volume ${(volume * 100).roundToInt()}%")
        Slider(volume, { volume = it }, Modifier.widthIn(max = 360.dp).fillMaxWidth())

        Text("Diálogo e aviso", style = MaterialTheme.typography.titleLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DialogButton("Abrir diálogo", onClick = { dialogOpen = true })
            DialogButton("Mostrar aviso", onClick = { NuvioToastController.show("Alterações salvas") })
        }
        NuvioInfoBadge("HD")
    }
    if (dialogOpen) {
        DialogSurface(onDismissRequest = { dialogOpen = false }, title = "Salvar alterações?") {
            DialogButtons {
                DialogButton("Cancelar", onClick = { dialogOpen = false })
                DialogButton("Salvar", style = DialogButtonStyle.Primary, onClick = {
                    dialogOpen = false
                    NuvioToastController.show("Alterações salvas")
                })
            }
        }
    }
}

@Composable
private fun <T> PreviewChoices(title: String, selected: T, choices: List<Pair<T, String>>, onSelect: (T) -> Unit) {
    Text(title, style = MaterialTheme.typography.titleSmall)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        choices.forEach { (value, label) -> Chip(label, value == selected, { onSelect(value) }) }
    }
}

@Composable
private fun FriendshipDemo(directory: String? = null) {
    val demo = remember {
        listOf("Luna Costa" to 6110L, "Rafael Lima" to 5270L, "Bia Alves" to 3800L).map { (name, minutes) ->
            val handle = name.lowercase().replace(" ", "_")
            FriendshipRankEntry(name, SocialProfileAvatar(catalogId = name),
                FriendshipLevel(minutes * 60000L, (minutes / 300).toInt().coerceAtMost(20)), handle, handle)
        }
    }
    val portraits by produceState(emptyMap<String, androidx.compose.ui.graphics.ImageBitmap>(), directory) {
        if (directory != null) value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            demo.mapIndexedNotNull { i, person ->
                val photo = java.io.File(directory, "avatar-$i.png")
                if (!photo.isFile) null else person.name to photo.readBytes().decodeToImageBitmap()
            }.toMap()
        }
    }
    CompositionLocalProvider(LocalDemoPortraits provides portraits) {
        var opened by remember { mutableStateOf<String?>(null) }
        val board = LocalPreviewBoard.current
        if (board == null) ProfileFriendshipRanking(demo, emptyList()) { opened = it }
        else PreviewSocialBoard(demo, board) { opened = it }
        demo.firstOrNull { it.slug == opened }?.let { entry ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { opened = null },
                text = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FriendshipAvatar(SocialPerson(entry.slug, entry.name, ""), entry.friendship, 180.dp, Modifier)
                        Text(entry.name, style = MaterialTheme.typography.headlineSmall)
                        Text("@${entry.username}")
                        Text("Nível ${entry.friendship.level} • ${entry.friendship.watchedText} juntos")
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            FriendshipBadges(demoFriendshipBadges(demo.indexOf(entry)), entry.name)
                        }
                    }
                },
                confirmButton = { androidx.compose.material3.TextButton(onClick = { opened = null }) { Text("Voltar") } }
            )
        }
    }
}

internal fun friendshipDemoContent(): (@Composable () -> Unit)? {
    val directory = System.getenv("APEX_FRIENDSHIP_DEMO") ?: return null
    return { FriendshipDemo(directory) }
}

@Composable
private fun PreviewSocialBoard(
    entries: List<FriendshipRankEntry>, request: PreviewBoardRequest, open: (String) -> Unit,
) {
    val people = remember(entries) { entries.map { SocialPerson(it.slug, it.name, "") } }
    var feed by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(true) }
    var group by remember { mutableStateOf("Amigos mútuos") }
    var query by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    androidx.compose.runtime.LaunchedEffect(feed, group, search) { list.scrollToItem(0) }
    val activity = remember(people) {
        val now = java.time.Instant.now()
        fun event(who: Int, minutes: Long, kind: String, title: String, id: String,
                  type: String = "movie", note: String = "") =
            SocialEvent(people[who].slug, now.minusSeconds(minutes * 60).toString(), kind, title, id, type, note)
        listOf(
            event(0, 0, "Assistindo agora", "Arcane", "tt11126994", "series", "T2 E3"),
            event(1, 0, "Assistindo agora", "Interestelar", "tt0816692"),
            event(2, 18, "Nota", "A Viagem de Chihiro", "tt0245429", note = "10/10"),
            event(0, 63, "Assistiu", "Sobrenatural", "tt0460681", "series", "T5 E22"),
            event(1, 105, "Lista", "Duna: Parte Dois", "tt15239678"),
            event(0, 210, "Conquista", "Harry Potter", "1241", "medal", "a insígnia Imperial")
                .copy(medalLevel = com.nuvio.app.features.cinema.MedalRank.Imperial.ordinal + 1),
            event(2, 360, "Assistiu", "Hora de Aventura", "tt1305826", "series", "T3 E10"),
            event(1, 650, "Nota", "Breaking Bad", "tt0903747", "series", "9/10"),
            event(0, 1480, "Lista", "Coraline e o Mundo Secreto", "tt0327597"),
            event(2, 1710, "Assistiu", "Death Note", "tt0877057", "series", "T1 E8"),
            event(1, 2220, "Assistiu", "John Wick", "tt2911666"),
        )
    }
    val friends = if (group != "Buscar") people else people.filter {
        search.isNotBlank() && (it.slug.contains(search, true) || it.name.contains(search, true))
    }
    SocialBoard(partyContent = request.partyContent, feedSelected = feed, group = group, query = query, searched = search.isNotBlank(),
        people = friends, events = activity.drop(2), watching = activity.take(2),
        directory = people.associateBy { it.slug }, busy = false, message = "", listState = list,
        onTab = { feed = it }, onGroup = { group = it; search = ""; query = "" },
        onQuery = { query = it }, onSearch = { search = query.trim().removePrefix("@") },
        onPrevious = null, onMore = null, onPerson = open, onTitle = request.openTitle,
        topChromePadding = request.padding, friendshipLevels = entries.associate { it.slug to it.friendship })
}
