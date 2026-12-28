package com.nuvio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import com.nuvio.app.features.settings.SettingsSwitchRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Lock
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.json.*

internal enum class SocialProfileSection(val label: String) {
    Overview("Visão geral"), Achievements("Conquistas"), Favorites("Favoritos"),
}

internal fun socialRank(n:String)=listOf("","Prata","Ouro","Safira","Diamante","Mestre","Imperial").getOrNull(n.toIntOrNull() ?: 0).orEmpty()

internal fun JsonObject?.socialProfileMedals(): List<JsonObject> =
    (this?.get("medals") as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
        .filter { it.str("seal") == "true" && it.str("legacy") != "true" && socialRank(it.str("level")).isNotBlank() }

@Composable
internal fun SocialProfileAchievements(data: JsonObject?) {
    val pinned = data?.obj("prefs")?.str("pinned")
    val medals = data.socialProfileMedals().sortedByDescending { it.str("name") == pinned }
    if (medals.isEmpty()) Text("Nenhuma conquista compartilhada.", color = Color.LightGray)
    medals.forEach { medal ->
        val episodes = medal.str("episodeTotal").toIntOrNull()
        val verified = medal.str("episodeVerified").toIntOrNull()
        val count = when {
            medal.str("total").isBlank() -> ""
            episodes != null && episodes > 0 && verified != null && verified in 0..episodes -> {
                val label = if (episodes == 1) "episódio verificado" else "episódios verificados"
                " · $verified/$episodes $label"
            }
            else -> " · ${medal.str("count")}/${medal.str("total")} verificados"
        }
        Column(
            Modifier.fillMaxWidth().background(Color(0xFF242628), RoundedCornerShape(9.dp)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(medal.str("name"), color = Color.White, style = MaterialTheme.typography.titleMedium)
            Text(socialRank(medal.str("level")) + " · Verificada" + count, color = Color.LightGray, style = MaterialTheme.typography.bodyMedium)
        }
    }
    (data?.get("progress") as? JsonArray).orEmpty().filterIsInstance<JsonObject>().forEach { item ->
        val total = item.str("episodeTotal").toIntOrNull() ?: return@forEach
        val verified = item.str("episodeVerified").toIntOrNull() ?: return@forEach
        if (total > 0 && verified in 1..total) {
            Text("${item.str("name")} · $verified/$total episódios verificados", color = Color.LightGray)
        }
    }
}

@Composable
internal fun SocialEditor(
    data: JsonObject,
    profile: Int,
    username: String,
    cancel: () -> Unit,
    saved: () -> Unit,
) {
    val initial = data.str("active") != "true"
    val prefs = data.obj("prefs")
    val rooms = LocalSocialRooms.current
    var privacy by remember(profile, username, prefs) {
        mutableStateOf(PresencePrivacy.read(prefs, SocialSync.legacyPlayback(profile, username)))
    }
    var share by remember(prefs) { mutableStateOf(prefs.yes("share")) }
    var feed by remember(prefs) { mutableStateOf(prefs.yes("feed")) }
    var progress by remember(prefs) { mutableStateOf(prefs.yes("progress")) }
    var error by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun save() {
        if (saving) return
        saving = true
        error = ""
        scope.launch {
            try {
                val latest = if (initial) prefs else SocialSync.call("read", profile, username) {
                    put("prefsOnly", true)
                }.obj("prefs")
                val updated = buildJsonObject {
                    latest.forEach { (key, value) -> if (key != "syncLocal") put(key, value) }
                    put("share", share)
                    put("progress", share && progress)
                    put("feed", share && feed)
                    put("showOnline", privacy.online)
                    put("showPlayback", privacy.playback)
                    put("showPause", privacy.pause)
                }
                val result = SocialSync.call(if (initial) "activate" else "save", profile, username) {
                    put("prefs", updated)
                }
                check(result.yes("saved"))
                rooms?.usePrivacy(updated)
                saved()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = "Não foi possível salvar. Tente novamente."
            } finally {
                saving = false
            }
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(if (initial) Icons.Filled.People else Icons.Filled.Lock, null,
                Modifier.size(46.dp).background(ProfileControlFill, CircleShape).padding(11.dp), tint = ProfileWhite)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(if (initial) "Boas-vindas ao Social" else "Privacidade do Social",
                    color = ProfileWhite, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text("Trakt  ·  @$username", color = ProfileMuted, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (initial) Text("Assista com amigos, crie grupos e acompanhe suas conquistas. Escolha o que compartilhar.",
            color = ProfileWhite, style = MaterialTheme.typography.bodyMedium)
        PrivacySection("Atividade", "Somente amigos mútuos podem ver sua atividade no Apex.") {
            SettingsSwitchRow("Mostrar quando estou online", checked = privacy.online, enabled = !saving,
                isTablet = false) { privacy = privacy.copy(online = it) }
            SettingsSwitchRow("Mostrar o que estou assistindo", checked = privacy.online && privacy.playback,
                enabled = !saving && privacy.online, isTablet = false) { privacy = privacy.copy(playback = it) }
            SettingsSwitchRow("Mostrar quando pauso o vídeo", checked = privacy.online && privacy.playback && privacy.pause,
                enabled = !saving && privacy.online && privacy.playback, isTablet = false) { privacy = privacy.copy(pause = it) }
        }
        PrivacySection("Conquistas", "Escolha o que aparece no seu perfil e no Feed.") {
            SettingsSwitchRow("Compartilhar conquistas", checked = share, enabled = !saving, isTablet = false) { share = it }
            if (share) {
                SettingsSwitchRow("Mostrar progresso", checked = progress, enabled = !saving, isTablet = false) { progress = it }
                SettingsSwitchRow("Publicar conquistas no Feed", checked = feed, enabled = !saving, isTablet = false) { feed = it }
            }
        }
        if (initial) Text("Ao ativar, o Apex usa sua identidade do Trakt e seu progresso para validar conquistas. Você pode mudar estas escolhas em Privacidade.",
            style = MaterialTheme.typography.bodySmall, color = ProfileMuted)
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically) {
            if (saving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            ProfileAction("social_privacy_cancel", if (initial) "Agora não" else "Cancelar",
                enabled = !saving, background = ProfileActionBackground.Subtle, action = cancel)
            ProfileAction("social_privacy_save", if (initial) "Ativar Social" else "Salvar alterações",
                enabled = !saving, background = ProfileActionBackground.Primary, action = ::save)
        }
    }
}

@Composable
private fun PrivacySection(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().socialCard().padding(horizontal = 8.dp, vertical = 8.dp)) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            RoomHeading(title)
            RoomHint(subtitle)
        }
        content()
    }
}
