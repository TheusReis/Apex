package com.nuvio.app

import androidx.compose.foundation.background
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
internal fun InboxButton(unread: Boolean, open: Boolean, toggle: () -> Unit) {
    Box {
        ProfileAction("social_inbox", if (open) "Fechar caixa de entrada" else "Caixa de entrada",
            icon = if (open) Icons.Outlined.Close else Icons.Outlined.Notifications,
            iconOnly = true, background = ProfileActionBackground.Subtle, action = toggle)
        if (unread && !open) SocialUnreadDot(Modifier.align(Alignment.TopEnd))
    }
}

@Composable
internal fun SocialInbox(rooms: SocialRooms, close: () -> Unit) {
    PlatformBackHandler(true, close)
    DisposableEffect(rooms) {
        rooms.inboxVisible = true
        onDispose { rooms.inboxVisible = false }
    }
    LaunchedEffect(rooms) { rooms.refreshInbox() }
    val unread = rooms.inbox.filterNot { it.str("read").toBoolean() }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 28.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    RoomHeading("Caixa de entrada")
                    RoomHint(when (unread.size) {
                        0 -> "Convites de grupos e sessões"
                        1 -> "1 notificação não lida"
                        else -> "${unread.size} notificações não lidas"
                    })
                }
                if (unread.isNotEmpty()) RoomAction("Marcar todas como lidas", enabled = !rooms.busy) {
                    rooms.act("inbox_read", "ids", unread.joinToString(",") { it.str("id") })
                }
            }
        }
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
            Icon(if (group) Icons.Outlined.Group else Icons.Outlined.PlayCircleOutline, null, tint = ProfileWhite)
            if (unread) SocialUnreadDot(Modifier.align(Alignment.TopEnd))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
