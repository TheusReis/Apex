package com.nuvio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ChevronLeft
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
import com.nuvio.app.controller.ProvideControllerRowLazyListState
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
        val panelWidth = minOf(440.dp, (maxWidth - margin * 2).coerceAtLeast(0.dp))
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
                            submit = search) { query = it.take(100) }
                    }
                    ProfileAction("profile_search_submit", "Buscar", enabled = !loading && query.isNotBlank(), action = search)
                }
            }
            Box(Modifier.weight(1f)) {
                NuvioScreen(modifier = Modifier.testTag("profile_picker_list"), horizontalPadding = 0.dp, topPadding = 12.dp, bottomPadding = 10.dp,
                    listState = if (adjustingCover) coverEditorList else pickerList,
                    transparentBackground = true, showDesktopScrollbar = false) {
                    if (picker == ProfilePicker.Favorites) item(key = "selected") {
                        SelectedFavorites(draft.favorites) { change(draft.copy(favorites = it)) }
                    }
                    if (title == null && (picker == ProfilePicker.Favorites || picker == ProfilePicker.Cover && !adjustingCover)) {
                        item(key = "result_heading") {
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
                                            change(draft.copy(favorites = draft.favorites + result))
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
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 5.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                if (loading) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                else ProfileAction("profile_picker_apply", "Aplicar", Modifier.fillMaxWidth(), background = ProfileActionBackground.Primary, action = apply)
            }
        }
    }
}

@Composable
private fun SelectedFavorites(favorites: List<ProfileFavorite>, change: (List<ProfileFavorite>) -> Unit) {
    val state = rememberLazyListState()
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text("Selecionados (${favorites.size})", color = ProfileWhite, style = MaterialTheme.typography.titleMedium)
        if (favorites.isEmpty()) Text("Busque um título para adicionar.", color = ProfileMuted)
        else {
            Text("Os três primeiros aparecem no perfil.", color = ProfileMuted, style = MaterialTheme.typography.bodySmall)
            BoxWithConstraints {
                val tileWidth = ((maxWidth - 16.dp) / 3).coerceAtLeast(82.dp)
                ProvideControllerRowLazyListState(state) {
                    LazyRow(state = state, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(favorites, key = { _, favorite -> favorite.key }) { index, favorite ->
                            Column(Modifier.width(tileWidth), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Box(Modifier.fillMaxWidth().aspectRatio(1.52f).clip(RoundedCornerShape(8.dp))
                                    .background(Color.White.copy(alpha = .06f)).semantics { contentDescription = favorite.title }) {
                                    val image = favorite.image
                                    if (image != null) CinemaImage(image, "w500", Modifier.fillMaxSize())
                                    else Text(favorite.title, Modifier.align(Alignment.Center).padding(6.dp), color = ProfileWhite, maxLines = 2)
                                    ProfileAction("favorite_remove_${favorite.key}", "Remover ${favorite.title}",
                                        Modifier.align(Alignment.TopEnd), icon = Icons.Filled.Close, iconOnly = true,
                                        background = ProfileActionBackground.Subtle) {
                                        change(favorites.filterNot { it.key == favorite.key })
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text((index + 1).toString(), Modifier.padding(start = 5.dp), color = ProfileMuted,
                                        style = MaterialTheme.typography.labelSmall)
                                    Row {
                                        ProfileAction("favorite_earlier_${favorite.key}", "Mover ${favorite.title} antes",
                                            icon = Icons.Outlined.ChevronLeft, iconOnly = true, enabled = index > 0) {
                                            change(favorites.moveProfileFavorite(index, -1))
                                        }
                                        ProfileAction("favorite_later_${favorite.key}", "Mover ${favorite.title} depois",
                                            icon = Icons.Outlined.ChevronRight, iconOnly = true, enabled = index < favorites.lastIndex) {
                                            change(favorites.moveProfileFavorite(index, 1))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
