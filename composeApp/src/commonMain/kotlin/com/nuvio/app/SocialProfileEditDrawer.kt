package com.nuvio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import kotlin.math.roundToInt
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.nuvio.app.controller.ControllerFocusEngine
import com.nuvio.app.controller.controllerFocusable
import com.nuvio.app.core.ui.NuvioScreen
import com.nuvio.app.features.cinema.CinemaImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

internal enum class ProfilePicker(val title: String) {
    Favorites("Editar favoritos"), Cover("Trocar capa"), Avatar("Trocar foto"), Achievement("Trocar destaque"),
}

@Composable
internal fun BoxScope.ProfileEditDrawer(
    picker: ProfilePicker,
    draft: ProfileDraft,
    medals: List<JsonObject>,
    fetchTitles: suspend (String) -> List<ProfileFavorite>,
    fetchCovers: suspend (ProfileFavorite) -> List<String>,
    coverAspectRatio: Float,
    close: () -> Unit,
    change: (ProfileDraft) -> Unit,
    apply: () -> Unit,
) {

    var added by remember(picker) { mutableStateOf<ProfileFavorite?>(null) }
    var query by remember(picker) { mutableStateOf("") }
    var results by remember(picker) { mutableStateOf(emptyList<ProfileFavorite>()) }
    var title by remember(picker) { mutableStateOf<ProfileFavorite?>(null) }
    var covers by remember(picker) { mutableStateOf(emptyList<String>()) }
    var loading by remember(picker) { mutableStateOf(false) }
    var searched by remember(picker) { mutableStateOf(false) }
    var error by remember(picker) { mutableStateOf("") }
    var adjustingCover by remember(picker) { mutableStateOf(false) }
    val pickerList = rememberLazyListState()
    val coverEditorList = rememberLazyListState()
    val uri = LocalUriHandler.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(picker) {
        withFrameNanos { }
        ControllerFocusEngine.requestFocus(
            if (picker == ProfilePicker.Favorites || picker == ProfilePicker.Cover) "profile_picker_search" else "profile_picker_close",
            triggerScroll = false,
        )
    }

    val search = {
        val term = query.trim()
        if (term.isNotEmpty() && !loading) {
            loading = true
            error = ""
            scope.launch {
                try {
                    results = fetchTitles(term)
                    searched = true
                    if (picker == ProfilePicker.Favorites && results.isNotEmpty()) pickerList.requestScrollToItem(1)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    error = "Não foi possível buscar no TMDB."
                } finally {
                    loading = false
                }
            }
        }
        Unit
    }
    Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = .48f)).clickable(onClick = close))
    BoxWithConstraints(Modifier.matchParentSize()) {
        val margin = (maxHeight * .04f).coerceIn(10.dp, 30.dp)
        val panelWidth = minOf(if (picker == ProfilePicker.Favorites) 520.dp else 440.dp, (maxWidth - margin * 2).coerceAtLeast(0.dp))
        val shape = ProfileDrawerShape
        Column(
            Modifier.align(Alignment.CenterEnd).padding(end = margin, top = margin, bottom = margin)
                .width(panelWidth).fillMaxHeight().clip(shape)
                .background(Brush.verticalGradient(listOf(ProfileDrawerSurface, Color(0xFF18181B))))
                .border(1.dp, Color.White.copy(alpha = .11f), shape)
                .testTag("profile_drawer")
                .pointerInput(Unit) {
                    // Keep hits on empty panel space off the dismiss scrim without consuming child clicks.
                    awaitPointerEventScope { while (true) awaitPointerEvent() }
                }
                .padding(horizontal = 17.dp, vertical = 14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(picker.title, Modifier.weight(1f), color = ProfileWhite, style = MaterialTheme.typography.headlineSmall)
                ProfileAction("profile_picker_close", "Fechar", icon = Icons.Filled.Close, iconOnly = true, action = close)
            }
            if (picker == ProfilePicker.Favorites || picker == ProfilePicker.Cover && title == null && !adjustingCover) {
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        ProfileTextField("profile_picker_search", "Buscar filme ou série", query, enabled = !loading,
                            submit = search) { query = it.take(100); searched = false; results = emptyList() }
                    }
                    ProfileAction("profile_search_submit", "Buscar", enabled = !loading && query.isNotBlank(), action = search)
                }
            }
            Box(Modifier.weight(1f)) {
                NuvioScreen(modifier = Modifier.testTag("profile_picker_list"), horizontalPadding = 0.dp, topPadding = 12.dp, bottomPadding = 10.dp,
                    listState = if (adjustingCover) coverEditorList else pickerList,
                    transparentBackground = true, showDesktopScrollbar = false) {
                    if (picker == ProfilePicker.Favorites) item(key = "selected") {
                        SelectedFavorites(draft.favorites, added?.key) { change(draft.copy(favorites = it)) }
                    }
                    if (title == null && (picker == ProfilePicker.Favorites || picker == ProfilePicker.Cover && !adjustingCover)) {
                        if (searched || loading) item(key = "result_heading") {
                            Text(if (picker == ProfilePicker.Favorites) "Adicionar" else "Resultados",
                                color = ProfileWhite, style = MaterialTheme.typography.titleMedium)
                        }
                        if (searched && results.isEmpty() && !loading) item {
                            Text("Nenhum título encontrado.", color = ProfileMuted)
                        }
                        results.forEach { result ->
                            item(key = "result_${result.key}") {
                                val selected = draft.favorites.any { it.key == result.key }
                                Row(Modifier.fillMaxWidth().background(Color.White.copy(alpha = .045f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 9.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    result.image?.let { CinemaImage(it, "w300", Modifier.size(62.dp, 39.dp).clip(RoundedCornerShape(6.dp))) }
                                    Text(result.title, Modifier.weight(1f), color = ProfileWhite, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    if (picker == ProfilePicker.Favorites) {
                                        ProfileAction("favorite_add_${result.key}", if (selected) "Adicionado: ${result.title}" else "Adicionar ${result.title}",
                                            icon = if (selected) Icons.Filled.Check else Icons.Filled.Add, iconOnly = true,
                                            enabled = !selected, background = ProfileActionBackground.Subtle) {
                                            added = result
                                            change(draft.copy(favorites = draft.favorites + result))
                                            pickerList.requestScrollToItem(0)
                                        }
                                    } else ProfileAction("profile_images_${result.key}", "Ver imagens", enabled = !loading,
                                        trailingIcon = Icons.Outlined.ChevronRight) {
                                        if (!loading) {
                                            loading = true
                                            error = ""
                                            scope.launch {
                                                try {
                                                    covers = fetchCovers(result)
                                                    title = result
                                                } catch (cancelled: CancellationException) {
                                                    throw cancelled
                                                } catch (_: Exception) {
                                                    error = "Não foi possível carregar as capas."
                                                } finally {
                                                    loading = false
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    when (picker) {
                        ProfilePicker.Cover -> {
                            if (adjustingCover) {
                                item(key = "cover_adjustment") {
                                    ProfileBannerEditor(draft.banner, draft.bannerFraming, coverAspectRatio) {
                                        change(draft.copy(bannerFraming = it))
                                    }
                                }
                                item {
                                    SocialButton(if (title != null) "Voltar às imagens" else "Escolher outra capa") {
                                        adjustingCover = false
                                    }
                                }
                            } else if (title != null) {
                                item {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SocialButton("Resultados") { title = null; covers = emptyList() }
                                        Text(title?.title.orEmpty(), color = Color.White)
                                    }
                                }
                                if (covers.isEmpty()) item { Text("Este título não tem capas disponíveis.", color = Color.LightGray) }
                                covers.chunked(2).forEach { row ->
                                    item {
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            row.forEach { path ->
                                                val selected = draft.banner == path
                                                val label = if (selected) "Capa selecionada" else "Usar capa"
                                                val choose = {
                                                    if (!selected) change(draft.copy(banner = path, bannerFraming = ProfileBannerFraming()))
                                                    adjustingCover = true
                                                }
                                                val frameShape = RoundedCornerShape(8.dp)
                                                Box(Modifier.weight(1f).aspectRatio(16f / 9f)
                                                    .testTag("profile_cover_choice_$path")
                                                    .controllerFocusable(id = "profile_cover_$path", shape = frameShape, selectLabel = label, onSelect = choose)
                                                    .clickable(onClick = choose).clip(frameShape)
                                                    .background(Color.White.copy(alpha = .06f))
                                                    .border(if (selected) 2.dp else 0.dp, if (selected) ProfileWhite else Color.Transparent, frameShape)) {
                                                    CinemaImage(path, "w500", Modifier.fillMaxSize())
                                                    if (selected) Icon(Icons.Filled.Check, label, Modifier.align(Alignment.TopEnd)
                                                        .padding(6.dp).size(25.dp).background(Color.Black.copy(alpha = .75f), CircleShape)
                                                        .padding(4.dp), tint = ProfileWhite)
                                                }
                                            }
                                            if (row.size == 1) Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                            if (!adjustingCover && profileImagePath(draft.banner) != null) item {
                                SocialButton("Ajustar enquadramento") { adjustingCover = true }
                            }
                            if (!adjustingCover && draft.banner.isNotBlank()) item {
                                SocialButton("Remover capa") {
                                    change(draft.copy(banner = "", bannerFraming = ProfileBannerFraming()))
                                }
                            }
                        }
                        ProfilePicker.Avatar -> {
                            item {
                                fun openTrakt() {
                                        try {
                                            uri.openUri("https://app.trakt.tv/settings")
                                        } catch (_: Exception) {
                                            error = "Não foi possível abrir o Trakt."
                                        }
                                }
                                TraktPhotoTools(onPhoto = { bytes ->
                                    change(draft.copy(avatar = "", pendingPhoto = bytes))
                                    apply()
                                }) { openTrakt() }
                            }
                        }
                        ProfilePicker.Achievement -> {
                            item {
                                SocialButton("Sem destaque", draft.pinned.isBlank()) { change(draft.copy(pinned = "")) }
                            }
                            if (medals.isEmpty()) item { Text("Nenhuma conquista sincronizada.", color = Color.LightGray) }
                            medals.distinctBy { it.str("name") }.forEach { medal ->
                                item {
                                    val name = medal.str("name")
                                    SocialButton(name, name == draft.pinned) { change(draft.copy(pinned = name)) }
                                }
                            }
                        }
                        ProfilePicker.Favorites -> Unit
                    }
                }
            }
            added?.takeIf { it in draft.favorites }?.let { item ->
                Text("Adicionado · ${item.title}", Modifier.padding(bottom = 6.dp), maxLines = 1,
                    overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = Color(0xFFFF914F))
            }
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 5.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                if (loading) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                else ProfileAction("profile_picker_apply", "Aplicar", Modifier.fillMaxWidth(), background = ProfileActionBackground.Primary, action = apply)
            }
        }
    }
}

@Composable
internal fun SelectedFavorites(favorites: List<ProfileFavorite>, added: String? = null, change: (List<ProfileFavorite>) -> Unit) {
    val accent = Color(0xFFFF914F)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Selecionados (${favorites.size})", color = ProfileWhite, style = MaterialTheme.typography.titleMedium)
        if (favorites.isEmpty()) {
            Text("Busque um filme ou uma série para começar.", color = ProfileMuted)
            return@Column
        }
        Text("Arraste para reordenar. Os três primeiros aparecem no perfil.",
            color = ProfileMuted, style = MaterialTheme.typography.bodySmall)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = if (maxWidth < 320.dp) 2 else 3
            val gap = 9.dp
            val width = (maxWidth - gap * (columns - 1)) / columns
            val height = width / 1.56f
            val rows = (favorites.size + columns - 1) / columns
            val density = LocalDensity.current
            val dx = with(density) { (width + gap).toPx() }
            val dy = with(density) { (height + gap).toPx() }
            var dragging by remember(favorites) { mutableIntStateOf(-1) }
            var delta by remember(favorites) { mutableStateOf(Offset.Zero) }
            val latestChange by rememberUpdatedState(change)
            fun target(index: Int): Int {
                val x = (index % columns + (delta.x / dx).roundToInt()).coerceIn(0, columns - 1)
                val y = (index / columns + (delta.y / dy).roundToInt()).coerceIn(0, rows - 1)
                return minOf(favorites.lastIndex, y * columns + x)
            }
            Box(Modifier.fillMaxWidth().height((height + gap) * rows - gap)) {
                favorites.forEachIndexed { index, item ->
                    key(item.key) {
                        val active = dragging == index
                        val destination = if (dragging >= 0) target(dragging) == index else added == item.key
                        val shape = RoundedCornerShape(11.dp)
                        fun move(to: Int) {
                            if (to in favorites.indices && index != to) latestChange(favorites.moveProfileFavorite(index, to - index))
                        }
                        Box(Modifier.offset((width + gap) * (index % columns), (height + gap) * (index / columns))
                            .zIndex(if (active) 1f else 0f)
                            .offset { if (active) IntOffset(delta.x.roundToInt(), delta.y.roundToInt()) else IntOffset.Zero }
                            .size(width, height).testTag("favorite_tile_${item.key}")
                            .clip(shape).background(ProfileDrawerSurface)
                            .border(if (active || destination) 2.dp else 1.dp,
                                if (active || destination) accent else ProfileControlFill, shape)
                            .semantics {
                                contentDescription = item.title
                                customActions = buildList {
                                    if (index > 0) add(CustomAccessibilityAction("Mover antes") { move(index - 1); true })
                                    if (index < favorites.lastIndex) add(CustomAccessibilityAction("Mover depois") { move(index + 1); true })
                                }
                            }
                            .pointerInput(favorites, index, dx, dy) {
                                detectDragGestures(
                                    onDragStart = { dragging = index; delta = Offset.Zero },
                                    onDragCancel = { dragging = -1; delta = Offset.Zero },
                                    onDragEnd = {
                                        val to = target(index)
                                        dragging = -1
                                        delta = Offset.Zero
                                        move(to)
                                    },
                                ) { pointer, amount -> pointer.consume(); delta += amount }
                            }) {
                            item.image?.let { CinemaImage(it, "w500", Modifier.fillMaxSize()) }
                            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(.87f)))))
                            Text((index + 1).toString(), Modifier.padding(6.dp).background(
                                if (index < 3) accent else Color(0xCC242429), CircleShape).padding(horizontal = 7.dp, vertical = 2.dp),
                                color = if (index < 3) ProfileBackground else ProfileWhite, style = MaterialTheme.typography.labelSmall)
                            Text(item.title, Modifier.align(Alignment.BottomStart).padding(7.dp),
                                color = ProfileWhite, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                            ProfileAction("favorite_remove_${item.key}", "Remover ${item.title}",
                                Modifier.align(Alignment.TopEnd).padding(3.dp).background(Color.Black.copy(.55f), CircleShape),
                                icon = Icons.Filled.Close, iconOnly = true) {
                                latestChange(favorites.filterNot { it.key == item.key })
                            }
                        }
                    }
                }
            }
        }
    }
}
