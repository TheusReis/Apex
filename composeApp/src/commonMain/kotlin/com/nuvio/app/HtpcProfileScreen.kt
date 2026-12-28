package com.nuvio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.controller.controllerFocusable
import com.nuvio.app.controller.ProvideControllerRowLazyListState
import com.nuvio.app.core.ui.NuvioAsyncImage
import com.nuvio.app.core.ui.NuvioScreen
import com.nuvio.app.core.ui.desktopPageHorizontalPaddingForWidth
import com.nuvio.app.features.cinema.*
import com.nuvio.app.features.library.LibraryRepository
import com.nuvio.app.features.profiles.ProfileBackgroundBackdrop
import com.nuvio.app.features.profiles.ProfileRepository
import org.jetbrains.compose.resources.stringResource
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.cinema_room

/** The local profile is always available, even if a tracking account is not connected. */
@Composable
internal fun HtpcProfileScreen(
    onEdit: () -> Unit,
    onSocial: () -> Unit,
    onTrophies: () -> Unit,
    onCollection: (Int, Int) -> Unit,
    onTitle: (String, String, String) -> Unit,
    onSettings: (() -> Unit)? = null,
) {
    val profiles by ProfileRepository.state.collectAsStateWithLifecycle()
    val profile = profiles.activeProfile
    val verified = verifiedCinemaForActiveProfile()
    val cinemaState = verified?.cinema ?: CinemaState()
    val library by LibraryRepository.uiState.collectAsStateWithLifecycle()
    val trophies = cinemaState.trophies()
    val previewAward = featuredTrophyPreview()
    val backdrop = MaterialTheme.colorScheme.background
    val heading = htpcText("Meu perfil", "My profile")
    val saved = htpcText("Minha lista", "My list")
    val awards = stringResource(Res.string.cinema_room)
    BoxWithConstraints(Modifier.fillMaxSize().background(backdrop)) {
        val inset = desktopPageHorizontalPaddingForWidth(maxWidth.value)
        val showStats = maxWidth >= 720.dp
        NuvioScreen(horizontalPadding = 0.dp, topPadding = 0.dp, bottomPadding = 58.dp, showDesktopScrollbar = false, transparentBackground = true) {
            item(key = "profile_hero") {
                Box(Modifier.fillMaxWidth().height(220.dp)) {
                    ProfileBackgroundBackdrop(profile, colorOverride = Color(0xFF202224), modifier = Modifier.align(Alignment.CenterEnd).fillMaxWidth(.73f).fillMaxHeight())
                    Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to backdrop, .38f to backdrop, 1f to Color.Transparent)))
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(.45f to Color.Transparent, 1f to backdrop)))
                    Column(Modifier.fillMaxSize().padding(horizontal = inset, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(heading, color = Color.White, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                            HtpcAvatar(profile, 96.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(profile?.name.orEmpty(), color = Color.White, style = MaterialTheme.typography.headlineLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    if (onSettings != null) ProfileSettingsAction(onSettings)
                                    HtpcProfileAction("htpc_profile_manage", htpcText("Gerenciar perfis", "Manage profiles"), onEdit, primary = true)
                                    HtpcProfileAction("htpc_profile_social", htpcText("Perfil social", "Social profile"), onSocial)
                                }
                            }
                            if (showStats) Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                                HtpcProfileStat(verified?.watchCounts?.films, htpcText("Filmes", "Films"))
                                HtpcProfileStat(verified?.watchCounts?.episodes, htpcText("Episódios", "Episodes"))
                                HtpcProfileStat(verified?.cinema?.collections?.count { it.hasPlatinum }, "Platinas")
                            }
                        }
                    }
                }
            }
            item(key = "profile_trophies") {
                Column(Modifier.fillMaxWidth().padding(horizontal = inset, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(htpcText("Conquista em destaque", "Featured achievement"), style = MaterialTheme.typography.titleLarge, color = Color.White, modifier = Modifier.weight(1f))
                        HtpcProfileAction("htpc_profile_trophy_room", awards, onTrophies)
                    }
                    val award = previewAward ?: trophies.firstOrNull()
                    if (award != null && (previewAward != null || profile != null)) {
                        val open: () -> Unit = {
                            if (previewAward != null) onTrophies() else profile?.let { onCollection(it.profileIndex, award.id) }
                        }
                        Row(Modifier.fillMaxWidth().controllerFocusable(id = "htpc_profile_featured", shape = RoundedCornerShape(9.dp), selectLabel = award.name, onSelect = open).clickable(onClick = open).padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                            PlatinumEmblem(award, Modifier.size(115.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text(award.name, style = MaterialTheme.typography.headlineLarge, color = Color.White)
                                Text(award.medalCaption(), color = Color.White.copy(alpha = .78f), style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    } else if (cinemaState.discovering) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            Text(htpcText("Sincronizando conquistas…", "Syncing achievements…"), color = Color.White.copy(alpha = .78f))
                        }
                    } else if (cinemaState.pendingRetry) {
                        Text(htpcText("Não foi possível atualizar as conquistas. Tente novamente no Meu Cinema.", "Could not sync achievements. Try again in My Cinema."), color = Color.White.copy(alpha = .78f))
                    } else {
                        Text(htpcText("Suas conquistas aparecerão aqui quando você avançar no Meu Cinema.", "Your achievements will appear here as you progress in My Cinema."), color = Color.White.copy(alpha = .70f))
                    }
                }
            }
            item(key = "profile_saved") {
                Column(Modifier.fillMaxWidth().padding(horizontal = inset, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(saved, color = Color.White, style = MaterialTheme.typography.titleLarge)
                    if (library.items.isEmpty() && library.isLoading) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            Text(htpcText("Carregando sua lista…", "Loading your list…"), color = Color.White.copy(alpha = .78f))
                        }
                    } else if (library.items.isEmpty() && library.errorMessage != null) {
                        Text(htpcText("Não foi possível carregar sua lista.", "Could not load your list."), color = Color.White.copy(alpha = .78f))
                    } else if (library.items.isEmpty()) Text(htpcText("Adicione títulos à sua lista para encontrá-los aqui.", "Add titles to your list to find them here."), color = Color.White.copy(alpha = .7f))
                    else {
                        val savedRowState = rememberLazyListState()
                        ProvideControllerRowLazyListState(savedRowState) {
                            LazyRow(state = savedRowState, horizontalArrangement = Arrangement.spacedBy(16.dp), contentPadding = PaddingValues(3.dp)) {
                                items(library.items.distinctBy { it.type to it.id }, key = { "${it.type}:${it.id}" }) { item ->
                                    val open = { onTitle(item.type, item.id, item.name) }
                                    Column(Modifier.width(130.dp).controllerFocusable(id = "htpc_saved_${item.type}_${item.id}", shape = RoundedCornerShape(8.dp), selectLabel = item.name, onSelect = open).clickable(onClick = open), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        NuvioAsyncImage(model = item.poster ?: item.banner, contentDescription = item.name,
                                            modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(8.dp)).background(Color(0xFF222426)), contentScale = ContentScale.Crop)
                                        Text(item.name, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

@Composable
private fun HtpcProfileStat(value: Int?, label: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(value?.toString() ?: "—", style = MaterialTheme.typography.headlineLarge, color = Color.White, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = .78f))
    }
}

@Composable
internal fun HtpcProfileAction(id: String, label: String, onClick: () -> Unit, primary: Boolean = false, groupKey: String? = null) {
    val shape = RoundedCornerShape(7.dp)
    Text(label, style = MaterialTheme.typography.titleMedium, color = if (primary) Color(0xFF101112) else Color.White,
        modifier = Modifier.controllerFocusable(id = id, groupKey = groupKey, shape = shape, selectLabel = label, onSelect = onClick)
            .padding(3.dp).clip(shape).background(if (primary) Color.White else Color.Transparent).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp))
}
