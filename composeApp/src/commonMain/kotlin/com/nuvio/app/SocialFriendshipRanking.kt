package com.nuvio.app

import androidx.compose.foundation.background

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role


import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nuvio.app.controller.controllerFocusable
import com.nuvio.app.features.profiles.AvatarCatalogItem

private val podiumColors = listOf(Color(0xFFF3CA83), Color(0xFFC2CEDB), Color(0xFFDCA182))

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun ProfileFriendshipRanking(entries: List<FriendshipRankEntry>, avatars: List<AvatarCatalogItem>, openProfile: ((String) -> Unit)? = null) {
    val top = entries.take(3)
    var current by remember(top.map { it.slug.ifBlank { it.username.ifBlank { it.name } } }) {
        mutableIntStateOf(0)
    }
    val entry = top.getOrNull(current)
    val color = podiumColors[current]
    Column(
        Modifier.fillMaxWidth().testTag("profile_friendship").clip(ProfileCardShape)
            .background(ProfilePanelBrush)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Parceiros de sessão", color = ProfileWhite, style = MaterialTheme.typography.titleMedium)
        if (entry == null) {
            Text("O ranking começa com o primeiro tempo assistido em grupo.", color = ProfileMuted,
                style = MaterialTheme.typography.bodyMedium)
            return@Column
        }
        val target = entry.slug
        val heroModifier = if (openProfile != null && target.isNotBlank()) {
            val label = "Abrir perfil de ${entry.name}"
            val visit = { openProfile(target) }
            Modifier.controllerFocusable(id = "ranking_profile", shape = ProfileCardShape,
                selectLabel = label, onSelect = visit)
                .clickable(role = Role.Button, onClickLabel = label, onClick = visit)
        } else Modifier
        BoxWithConstraints(Modifier.fillMaxWidth().then(heroModifier)) {
            val compact = maxWidth < 440.dp
            val portrait = if (compact) 162.dp else (maxWidth * .31f).coerceIn(150.dp, 218.dp)
            val hero: @Composable () -> Unit = {
                FriendshipAvatar(SocialPerson("", entry.name, entry.avatar.photo(avatars).orEmpty()),
                    entry.friendship, portrait, Modifier.background(Brush.radialGradient(
                        listOf(color.copy(alpha = .17f), Color.Transparent))))
            }
            if (compact) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    hero()
                    FriendshipRankingDetails(entry, current, Modifier.fillMaxWidth())
                }
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    hero()
                    FriendshipRankingDetails(entry, current, Modifier.weight(1f).padding(end = 10.dp))
                }
            }
        }
        if (top.size > 1) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val stacked = maxWidth < 615.dp
                val item: @Composable (Int, Modifier) -> Unit = { rank, slot ->
                    val pair = top[rank]
                    val tint = podiumColors[rank]
                    val active = rank == current
                    val shape = RoundedCornerShape(12.dp)
                    val label = "${rank + 1}º lugar, ${pair.name}"
                    Row(slot.testTag("friendship_rank_${rank + 1}")
                        .controllerFocusable(id = "friendship_rank_${rank + 1}", shape = shape,
                            selectLabel = label, onFocused = { current = rank }, onSelect = { current = rank })
                        .clip(shape).background(if (active) tint.copy(alpha = .15f) else Color.White.copy(alpha = .035f))
                        .onPointerEvent(PointerEventType.Enter) { current = rank }
                        .clickable(role = Role.Button, onClickLabel = label) { current = rank }
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${rank + 1}º", color = tint, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        FriendshipAvatar(
                            SocialPerson("", pair.name, pair.avatar.photo(avatars).orEmpty()),
                            pair.friendship, 76.dp,
                        )
                        Column(Modifier.weight(1f)) {
                            Text(pair.name, color = ProfileWhite, style = MaterialTheme.typography.labelLarge,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(pair.friendship.watchedText, color = ProfileMuted, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (stacked) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    top.indices.forEach { item(it, Modifier.fillMaxWidth()) }
                } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    top.indices.forEach { item(it, Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun FriendshipRankingDetails(entry: FriendshipRankEntry, rank: Int, modifier: Modifier) {
    val f = entry.friendship
    val accent = podiumColors[rank]
    Column(modifier, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Column(Modifier.padding(bottom = 9.dp)) {
            Text(entry.name, color = ProfileWhite, style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (entry.username.isNotBlank()) Text("@${entry.username}", color = ProfileMuted,
                style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text("${f.watchedText} assistidos juntos", color = ProfileMuted, style = MaterialTheme.typography.bodyMedium)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Nível ${f.level}", Modifier.weight(1f), color = ProfileWhite, style = MaterialTheme.typography.titleSmall)
            if (LocalFriendshipDemo.current != null) {
                FriendshipBadges(demoFriendshipBadges(rank), entry.name)
            }
        }
        Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = .10f))) {
            Box(Modifier.fillMaxWidth(f.progress).fillMaxHeight().clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(accent.copy(alpha = .7f), accent))))
        }
        Text(if (f.isMax) "Nível máximo" else "${f.remainingText} para o nível ${f.level + 1}",
            color = ProfileMuted, style = MaterialTheme.typography.bodySmall)
    }
}
internal fun demoFriendshipBadges(rank: Int) = when (rank) {
    0 -> listOf(0, 2, 13, 5, 7, 4, 6, 14, 1, 16)
    1 -> listOf(6, 4, 14)
    else -> listOf(7, 1)
}

internal val LocalFriendshipDemo = staticCompositionLocalOf<(@Composable () -> Unit)?> { null }
