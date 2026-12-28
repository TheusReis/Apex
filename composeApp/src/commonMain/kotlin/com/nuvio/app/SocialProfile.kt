package com.nuvio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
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
    var share by remember { mutableStateOf(prefs.str("share") == "true") }
    var feed by remember { mutableStateOf(prefs.str("feed") == "true") }
    var progress by remember { mutableStateOf(prefs.str("progress") == "true") }
    var error by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Text(if (initial) "Boas-vindas ao Social, @$username" else "Privacidade",
        style = MaterialTheme.typography.headlineMedium, color = Color.White)
    if (initial) Text("Ao ativar, o servidor social recebe a identidade do Trakt e o progresso necessário para validar medalhas.", color = Color.LightGray)
    SocialButton("Compartilhar conquistas · " + if (share) "Sim" else "Não", share) { share = !share }
    if (share) {
        SocialButton("Mostrar progresso · " + if (progress) "Sim" else "Não", progress) { progress = !progress }
        SocialButton("Publicar no feed · " + if (feed) "Sim" else "Não", feed) { feed = !feed }
    }
    if (error.isNotBlank()) Text(error, color = Color.White)
    if (saving) LinearProgressIndicator() else {
        SocialButton(if (initial) "Ativar Social" else "Salvar alterações", true) {
            if (!saving) {
                saving = true
                scope.launch {
                    try {
                        val latest = if (initial) prefs else SocialSync.call("read", profile, username).obj("prefs")
                        val result = SocialSync.call(if (initial) "activate" else "save", profile, username) {
                            put("prefs", buildJsonObject {
                                latest.forEach { (key, value) -> if (key != "syncLocal") put(key, value) }
                                put("share", share)
                                put("progress", share && progress)
                                put("feed", share && feed)
                            })
                        }
                        check(result.str("saved") == "true")
                        saved()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        error = "Falha ao salvar. Tente novamente."
                    } finally {
                        saving = false
                    }
                }
            }
        }
        SocialButton(if (initial) "Agora não" else "Cancelar", action = cancel)
    }
}
