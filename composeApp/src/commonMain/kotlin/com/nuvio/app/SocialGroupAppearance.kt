package com.nuvio.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.nuvio.app.controller.controllerFocusable
import com.nuvio.app.core.ui.NuvioAsyncImage
import com.nuvio.app.features.profiles.AvatarRepository
import com.nuvio.app.features.profiles.AvatarPicker
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.*

@Composable
internal fun BoxScope.GroupAppearance(rooms: SocialRooms, group: JsonObject, startWithPhoto: Boolean, close: () -> Unit) {
    var cover by remember { mutableStateOf(group.str("cover")) }
    var picture by remember { mutableStateOf(group.str("picture")) }
    var pendingPhoto by remember(group.str("id")) { mutableStateOf<ByteArray?>(null) }
    fun selectPhoto(ref: String) {
        picture = ref
        pendingPhoto = null
    }
    var editingPhoto by remember { mutableStateOf(startWithPhoto) }
    var query by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(emptyList<ProfileFavorite>()) }
    var hint by remember { mutableStateOf("") }
    val catalog by AvatarRepository.avatars.collectAsState()
    LaunchedEffect(search) {
        if (search.isBlank()) return@LaunchedEffect
        hint = "Buscando…"
        results = emptyList()
        try {
            results = rooms.groupArtwork(search).filter { it.image != null }
            hint = if (results.isEmpty()) "Nenhuma imagem encontrada." else ""
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { hint = "Não foi possível consultar o catálogo."; search = "" }
    }
    SocialEditDrawer({ if (!rooms.busy) close() }, 440.dp, "group_drawer") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RoomAction("Foto do grupo", primary = editingPhoto) { editingPhoto = true }
            RoomAction("Capa", primary = !editingPhoto) { editingPhoto = false }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.fillMaxWidth().height(134.dp).clip(ProfileCardShape).background(ProfileCardSurface),
                contentAlignment = Alignment.Center) {
                val art = catalogArt(cover) ?: titleArt(group.obj("progress"), "background")
                if (art != null) NuvioAsyncImage(art, "Prévia da capa", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                if (editingPhoto) {
                    Box(Modifier.matchParentSize().background(Color.Black.copy(.42f)))
                    GroupPicture(picture.ifBlank { cover }, 104.dp, pendingPhoto)
                }
            }
            val custom = if (editingPhoto) picture.isNotBlank() || pendingPhoto != null else cover.isNotBlank()
            if (custom) ProfileAction("group_restore", "Restaurar padrão", Modifier.align(Alignment.End)) {
                if (editingPhoto) selectPhoto("") else cover = ""
            }
            if (editingPhoto && isDesktop) {
                TraktPhotoTools(onPhoto = { bytes ->
                    picture = ""
                    pendingPhoto = bytes
                }, openTrakt = {})
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    ProfileTextField("group_art_query", "Buscar filmes e séries", query,
                        submit = { search = query.trim() }) { query = it.take(100) }
                }
                RoomAction("Buscar", enabled = query.isNotBlank()) { search = query.trim() }
            }
            if (hint.isNotEmpty()) RoomHint(hint)
            if (results.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(results) { title ->
                    GroupArtChoice(requireNotNull(title.image), title.title, editingPhoto, picture, cover) {
                        if (editingPhoto) selectPhoto(it) else cover = it
                    }
                }
            }
            if (editingPhoto) {
                val avatars = catalog.filter { !it.memberOnly && it.id.matches(Regex("[A-Za-z0-9_-]{1,100}")) }
                if (avatars.isNotEmpty()) {
                    RoomHeading("Avatares")
                    AvatarPicker(avatars, picture.removePrefix("avatar:"), { selectPhoto("avatar:" + it.id) })
                }
            }
        }
        if (rooms.problem.isNotBlank()) RoomHint(rooms.problem, color = Color(0xFFFFB6AD))
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
            ProfileAction("group_cancel_edit", "Cancelar", enabled = !rooms.busy, background = ProfileActionBackground.Subtle, action = close)
            ProfileAction("group_save", "Salvar", icon = Icons.Filled.Check, background = ProfileActionBackground.Primary,
                enabled = !rooms.busy) {
                val upload = pendingPhoto
                val resetting = picture.isEmpty() && group.str("picture").startsWith("r2:")
                if (upload != null || resetting) rooms.saveGroupPhoto(group.str("id"), cover, upload, close)
                else rooms.act("group_appearance", "group", group.str("id"), mapOf("cover" to cover, "picture" to picture), done = close)
            }
        }
    }
}

@Composable
private fun GroupArtChoice(ref: String, title: String, photo: Boolean, picture: String, cover: String, select: (String) -> Unit) {
    val shape = if (photo) CircleShape else ProfileCardShape
    val selected = ref == if (photo) picture else cover
    val action = { select(ref) }
    Box(Modifier.height(88.dp).width(if (photo) 88.dp else 160.dp)
        .controllerFocusable(shape = shape, selectLabel = title, onSelect = action)
        .clickable(onClick = action).clip(shape).background(ProfileCardSurface)
        .border(2.dp, if (selected) ProfileWhite else Color.Transparent, shape)) {
        if (photo) GroupPicture(ref, 88.dp)
        else NuvioAsyncImage(catalogArt(ref), title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (selected) Icon(Icons.Filled.Check, "Selecionado", Modifier.align(Alignment.Center)
            .background(Color.Black.copy(.7f), CircleShape).padding(4.dp), tint = ProfileWhite)
    }
}
