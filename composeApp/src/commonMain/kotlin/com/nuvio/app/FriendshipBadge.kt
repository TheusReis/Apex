package com.nuvio.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.imageResource

private val patches = listOf(
    "Luzes Apagadas" to "terror", "Riso Solto" to "comédia", "Além da Órbita" to "ficção científica",
    "Portal Encantado" to "fantasia", "Pavio Curto" to "ação", "Sintonia" to "romance",
    "Fora do Mapa" to "aventura", "Quadro a Quadro" to "animação", "Em Flagrante" to "crime",
    "Lente Aberta" to "documentário", "Lenços à Mão" to "drama", "Sofá Cheio" to "família",
    "Túnel do Tempo" to "história", "No Mesmo Ritmo" to "música", "Pista Oculta" to "mistério",
    "Tela Pequena" to "filme para TV", "Olhos Abertos" to "suspense", "Linha de Frente" to "guerra",
    "Velho Oeste" to "faroeste", "Clube do Ursinho" to "infantil", "Em Pauta" to "notícias",
    "Câmera Ligada" to "reality", "Último Capítulo" to "novela", "Papo de Sofá" to "talk show",
)

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun FriendshipBadges(badges: List<Int>, friend: String) {
    var gallery by remember(friend, badges) { mutableStateOf(false) }
    var selected by remember(friend, badges) { mutableStateOf<Int?>(null) }
    val visible = 5
    badges.take(visible).forEach { id ->
        key(id) {
            var hover by remember { mutableStateOf(false) }
            Box(Modifier.size(32.dp)
                .onPointerEvent(PointerEventType.Enter) { hover = true }
                .onPointerEvent(PointerEventType.Exit) { hover = false }) {
                FriendshipBadge(id, Modifier.fillMaxSize().clip(CircleShape)
                    .clickable(onClickLabel = "Ver insígnia ${patches[id].first}") {
                        hover = false
                        selected = id
                    })
                if (hover && selected == null && !gallery) {
                    val offset = with(LocalDensity.current) { 40.dp.roundToPx() }
                    val shape = RoundedCornerShape(8.dp)
                    Popup(alignment = Alignment.BottomCenter, offset = IntOffset(0, -offset)) {
                        Text(
                            text = patches[id].first,
                            modifier = Modifier.background(ProfilePanelBrush, shape)
                                .border(1.dp, ProfileWhite.copy(alpha = .10f), shape)
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                            color = ProfileWhite,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium,
                            ),
                        )
                    }
                }
            }
        }
    }
    if (badges.size > visible) {
        Box(Modifier.size(32.dp).clip(CircleShape).background(Color.White.copy(alpha = .09f))
            .clickable(onClickLabel = "Ver todas as insígnias de $friend") { gallery = true },
            contentAlignment = Alignment.Center) {
            Text("+${badges.size - visible}", color = ProfileWhite, style = MaterialTheme.typography.labelMedium)
        }
    }
    val index = selected
    if (!gallery && index == null) return
    val close = { selected = null; gallery = false }
    val back = { if (gallery && index != null) selected = null else close() }
    val scroll = rememberScrollState()
    Dialog(onDismissRequest = back, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.padding(20.dp).widthIn(max = if (index == null) 600.dp else 400.dp)
            .fillMaxWidth().clip(ProfileCardShape).background(ProfilePanelBrush).padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (gallery && index != null) ProfileAction("badge_back", "Voltar às insígnias",
                    icon = Icons.Filled.ArrowBack, iconOnly = true, action = back)
                Column(Modifier.weight(1f)) {
                    Text(if (index == null) "Insígnias de $friend" else "Insígnia de amizade",
                        style = MaterialTheme.typography.titleLarge, color = ProfileWhite,
                        fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (index == null) "${badges.size} conquistas em dupla" else "Com $friend",
                        style = MaterialTheme.typography.bodyMedium, color = ProfileMuted,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                ProfileAction("badge_close", "Fechar", icon = Icons.Filled.Close, iconOnly = true,
                    background = ProfileActionBackground.Subtle, action = close)
            }
            Spacer(Modifier.height(18.dp))
            if (index == null) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val columns = when {
                        maxWidth >= 500.dp -> 5
                        maxWidth >= 330.dp -> 3
                        else -> 2
                    }
                    Column(Modifier.verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        badges.chunked(columns).forEach { group ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                group.forEach { id ->
                                    Column(Modifier.weight(1f).clip(ProfileCardShape)
                                        .background(Color.White.copy(alpha = .045f))
                                        .clickable(onClickLabel = "Ver insígnia") { selected = id }
                                        .padding(horizontal = 4.dp, vertical = 12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally) {
                                        FriendshipBadge(id, Modifier.size(64.dp))
                                        Spacer(Modifier.height(8.dp))
                                        Text(patches[id].first, color = ProfileWhite, textAlign = TextAlign.Center,
                                            style = MaterialTheme.typography.labelMedium, minLines = 2,
                                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            } else {
                val (name, genre) = patches[index]
                val target = if (index < 19) "filmes" else "episódios"
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    val gold = Color(0xFFF4CB84)
                    Box(Modifier.size(164.dp).background(Brush.radialGradient(listOf(
                        gold.copy(alpha = .19f), Color.Transparent))), contentAlignment = Alignment.Center) {
                        FriendshipBadge(index, Modifier.size(132.dp))
                    }
                    Text(genre.uppercase(), color = gold, style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(5.dp))
                    Text(name, color = ProfileWhite, style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    Text("Vocês assistiram juntos a cinco $target diferentes dessa categoria.",
                        Modifier.widthIn(max = 296.dp), color = ProfileMuted,
                        style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun FriendshipBadge(index: Int, modifier: Modifier) {
    val sheet = imageResource(when (index / 6) {
        0 -> Res.drawable.friendship_patches
        1 -> Res.drawable.friendship_patches_1
        2 -> Res.drawable.friendship_patches_2
        else -> Res.drawable.friendship_patches_3
    })
    PatchImage(sheet, index, modifier)
}

@Composable
private fun PatchImage(sheet: ImageBitmap, index: Int, modifier: Modifier) {
    Canvas(modifier.clip(CircleShape)) {
        val x = listOf(255, 766, 1279)[index % 3]
        val y = if (index % 6 < 3) 253 else 765
        drawImage(sheet, srcOffset = IntOffset(x - 239, y - 243), srcSize = IntSize(478, 486),
            dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.High)
    }
}
