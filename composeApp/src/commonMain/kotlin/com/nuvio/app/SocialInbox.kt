package com.nuvio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.PlatformBackHandler
import kotlinx.serialization.json.JsonObject

@Composable
internal fun SocialUnreadDot(modifier: Modifier = Modifier) {
    Box(modifier.size(9.dp).background(Color(0xFFFF494F), CircleShape)
        .semantics { contentDescription = "Não lida" })
}

@Composable
internal fun InboxOverlay(rooms: SocialRooms) {
    DisposableEffect(rooms) { onDispose { rooms.inboxVisible = false } }
    if (!rooms.inboxVisible) return
    val close = { rooms.inboxVisible = false }
    PlatformBackHandler(true, close)
    Box(Modifier.fillMaxSize().zIndex(22f).background(Color.Black.copy(alpha = .42f))
        .clickable(interactionSource = null, indication = null, onClick = close)) {
        Column(Modifier.align(Alignment.TopEnd).padding(top = HtpcChromeHeight, end = 16.dp, start = 16.dp, bottom = 16.dp)
            .widthIn(max = 440.dp).clip(ProfileDrawerShape).background(ProfileDrawerSurface)
            .clickable(interactionSource = null, indication = null) {}.padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { RoomHeading("Caixa de entrada") }
                ProfileAction("close_inbox", "Fechar caixa de entrada", icon = Icons.Outlined.Close,
                    iconOnly = true, background = ProfileActionBackground.Subtle, action = close)
            }
            SocialInbox(rooms, close)
        }
    }
}

@Composable
private fun SocialInbox(rooms: SocialRooms, close: () -> Unit) {
    LaunchedEffect(rooms) { rooms.refreshInbox() }
    val followers = rooms.inbox.filter { it.str("kind") == "follow" }
        .map { it.str("slug").lowercase() }.filter { it.isNotEmpty() }.toSet()
    LaunchedEffect(rooms, followers) { rooms.loadFollowStates(followers) }
    val unread = rooms.inbox.filterNot { it.str("read").toBoolean() }
    LazyColumn(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 28.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    RoomHint(when (unread.size) {
                        0 -> "Convites e seguidores"
                        1 -> "1 notificação não lida"
                        else -> "${unread.size} notificações não lidas"
                    })
                }
                if (unread.isNotEmpty()) RoomAction("Marcar todas como lidas", enabled = !rooms.busy) {
                    rooms.act("inbox_read", "ids", unread.joinToString(",") { it.str("id") })
                }
            }
        }
        if (rooms.followerProblem.isNotBlank()) item { RoomHint(rooms.followerProblem) }
        if (rooms.offline) item { RoomHint("Sem conexão. Tentando atualizar…") }
        if (rooms.problem.isNotEmpty()) item { RoomHint(rooms.problem) }
        if (rooms.inbox.isEmpty() && !rooms.offline) item {
            Box(Modifier.fillMaxWidth().roomPanel().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                RoomHint(if (rooms.inboxLoaded) "Nenhuma notificação por enquanto." else "Carregando…")
            }
        }
        items(rooms.inbox, key = { it.str("id") }) { notice -> InboxNotice(rooms, notice, close) }
    }
}

@Composable
private fun InboxNotice(rooms: SocialRooms, notice: JsonObject, close: () -> Unit) {
    val id = notice.str("id")
    val follower = notice.str("kind") == "follow"
    val group = notice.str("kind") == "group"
    val active = notice.str("active").toBoolean()
    val unread = !notice.str("read").toBoolean()
    val actor = notice.str("actor")
    val title = notice.str("title")
    val minutes = notice.str("minutes").toLongOrNull() ?: 0
    val age = when {
        minutes < 1 -> "Agora"
        minutes < 60 -> "Há $minutes min"
        minutes < 1440 -> "Há ${minutes / 60} h"
        minutes < 2880 -> "Ontem"
        else -> "Há ${minutes / 1440} dias"
    }
    fun respond(accept: Boolean) {
        if (group) rooms.act(if (accept) "group_accept" else "group_leave", "group", notice.str("group"), mapOf("invite" to id))
        else rooms.act(if (accept) "accept" else "decline", "id", id) { if (accept) close() }
    }
    Row(Modifier.fillMaxWidth().roomPanel(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(40.dp).background(ProfileControlFill, CircleShape), contentAlignment = Alignment.Center) {
            Icon(if (follower) Icons.Outlined.Person else if (group) Icons.Outlined.Group else Icons.Outlined.PlayCircleOutline, null, tint = ProfileWhite)
            if (unread) SocialUnreadDot(Modifier.align(Alignment.TopEnd))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (follower) {
                RoomHint("Novo seguidor  ·  " + age)
                RoomHeading("@$actor começou a seguir você")
                val slug = notice.str("slug").lowercase()
                if (slug.isBlank()) RoomHint("Não segue mais você")
                else when (rooms.followStates[slug]) {
                    SocialData.FollowStatus.Following -> RoomHint("Você já segue essa pessoa")
                    SocialData.FollowStatus.Pending -> RoomHint("Solicitação pendente")
                    else -> RoomAction("Seguir de volta", true, !rooms.busy && !rooms.followBusy) {
                        rooms.followBack(notice)
                    }
                }
                return@Column
            }
            RoomHint((if (group) "Grupo" else "Sessão") + "  ·  " + age)
            RoomHeading(title.ifBlank { "Sessão rápida" })
            RoomHint(when {
                !active -> "Convite de $actor · Encerrado"
                group -> "$actor convidou você para o grupo."
                else -> "$actor convidou você para assistir junto."
            })
            if (active) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RoomAction("Aceitar", true, !rooms.busy) { respond(true) }
                RoomAction("Recusar", enabled = !rooms.busy) { respond(false) }
            }
        }
        if (unread) ProfileAction("read_$id", "Marcar como lida", icon = Icons.Outlined.Done,
            iconOnly = true, enabled = !rooms.busy, background = ProfileActionBackground.Subtle) {
            rooms.act("inbox_read", "ids", id)
        }
    }
}
