package com.nuvio.app

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.serialization.json.*

internal data class GenreTime(val genre: String, val minutes: Long)
private const val VISIBLE_GENRES = 4

internal fun watchedGenreTimes(rows: List<JsonObject>): List<GenreTime> {
    val totals = mutableMapOf<String, Long>()
    for (row in rows) {
        val film = row.obj("movie")
        val title = if (film.isEmpty()) row.obj("show") else film
        val runtime = row.obj("episode").str("runtime").toIntOrNull()?.takeIf { it > 0 }
            ?: title.str("runtime").toIntOrNull()?.takeIf { it > 0 } ?: continue
        val genres = (title["genres"] as? JsonArray).orEmpty().mapNotNull {
            (it as? JsonPrimitive)?.contentOrNull?.lowercase()?.takeIf(String::isNotBlank)
        }.map {
            when (it) {
                "sci-fi", "sci-fi-fantasy" -> "science-fiction"
                "sports" -> "sport"
                "kids" -> "children"
                "talk" -> "talk-show"
                else -> it
            }
        }.distinct()
        for (genre in genres) totals[genre] = (totals[genre] ?: 0L) + runtime
    }
    return totals.entries.sortedByDescending { it.value }.take(VISIBLE_GENRES).map { GenreTime(it.key, it.value) }
}

private fun motif(key: String, path: String) =
    ImageVector.Builder(key, 24.dp, 24.dp, 24f, 24f).apply {
        addPath(addPathNodes(path), pathFillType = PathFillType.EvenOdd, fill = SolidColor(Color.Black))
    }.build()

internal fun genreLabel(key: String): Pair<String, ImageVector> = when (key) {
    "action" -> "Ação" to motif(key, "M11 2H21L14 10H20L5 23L10 14H4Z")
    "adventure" -> "Aventura" to motif(key, "M12 0L14 9L23 12L14 14L12 24L10 15L1 12L10 10ZM12 11A1 1 0 1 0 12 13A1 1 0 1 0 12 11Z M14 8L21 3L16 9ZM9 16L3 21L8 14Z")
    "animation" -> "Animação" to motif(key, "M3 16L14 3L21 8L10 20L2 22ZM5 16L4 20L8 19ZM6 15L15 5L16 6L7 16ZM15 2Q18 -1 23 5L22 7ZM11 21Q21 20 19 18Q18 17 14 18Q24 13 22 20Q20 23 11 22Z")
    "anime" -> "Anime" to Icons.Filled.AutoAwesome
    "biography" -> "Biografia" to Icons.Filled.Portrait
    "children" -> "Infantil" to motif(key, "M3 9C-3 3 6 -2 9 4Q12 3 15 4C18 -2 27 3 21 9C29 27 -5 27 3 9ZM7 9H10V12H7ZM14 9H17V12H14ZM7 17Q12 9 17 17Q12 24 7 17ZM10 16H14L12 18Z")
    "comedy" -> "Comédia" to motif(key, "M3 4Q7 1 12 5Q17 1 21 4C23 16 16 22 12 22S1 16 3 4ZM5 10Q8 4 11 10Q8 8 5 10ZM13 10Q16 4 19 10Q16 8 13 10ZM6 12Q12 16 18 12Q12 24 6 12Z")
    "crime" -> "Crime" to motif(key, "M1 14L4 7L12 10L11 16A5 5 0 1 1 1 14ZM6 13A3 3 0 1 0 6 19A3 3 0 1 0 6 13ZM13 10L20 7L23 14A5 5 0 1 1 13 16ZM18 13A3 3 0 1 0 18 19A3 3 0 1 0 18 13ZM6 6Q12 -3 18 6L16 7Q12 1 8 7Z")
    "documentary" -> "Documentário" to motif(key, "M1 10H16V18H1ZM17 12L23 9V19L17 16ZM5 1A4 4 0 1 0 5 9A4 4 0 1 0 5 1ZM5 3A2 2 0 1 0 5 7A2 2 0 1 0 5 3ZM14 1A4 4 0 1 0 14 9A4 4 0 1 0 14 1ZM14 3A2 2 0 1 0 14 7A2 2 0 1 0 14 3ZM7 19H11L15 23H12L9 20L6 23H3Z")
    "drama" -> "Drama" to motif(key, "M3 3Q12 8 21 3Q23 18 12 23Q1 18 3 3ZM5 9L11 7Q9 13 5 9ZM13 7L19 9Q15 13 13 7ZM6 18Q12 7 18 18Q12 14 6 18ZM16 13Q18 9 19 13Q18 16 16 13Z")
    "family" -> "Família" to Icons.Filled.FamilyRestroom
    "fantasy" -> "Fantasia" to motif(key, "M2 22V11Q2 6 12 1Q22 6 22 11V22H19V11Q19 7 12 4Q5 7 5 11V22ZM12 6Q13 13 18 13Q13 14 12 21Q11 14 6 13Q11 13 12 6Z")
    "game-show" -> "Competição" to Icons.Filled.EmojiEvents
    "history" -> "História" to Icons.Filled.AccountBalance
    "holiday" -> "Festas" to Icons.Filled.Celebration
    "home-and-garden" -> "Casa e jardim" to Icons.Filled.Yard
    "horror" -> "Terror" to motif(key, "M2 14Q1 9 7 9C8 0 20 0 20 9Q20 12 23 15Q19 13 18 17T12 21Q12 17 7 21Q8 15 2 17ZM11 6Q9 6 10 10Q12 12 12 8Q12 6 11 6ZM16 6Q14 6 15 10Q17 12 17 8Q17 6 16 6Z")
    "musical" -> "Musical" to Icons.Filled.Piano
    "music" -> "Música" to Icons.Filled.MusicNote
    "mystery" -> "Mistério" to motif(key, "M16 14L23 21L21 23L14 16A9 9 0 1 1 16 14ZM9 2A7 7 0 1 0 9 16A7 7 0 1 0 9 2ZM5 8C5 2 15 3 12 9L10 11H8Q8 10 10 8Q11 5 8 6L7 8ZM8 12H10V14H8Z")
    "news" -> "Notícias" to Icons.Filled.Newspaper
    "reality" -> "Reality" to motif(key, "M2 9H17V21H2ZM18 12L23 9V21L18 18ZM3 15Q10 7 16 15Q10 23 3 15ZM8 15A2 2 0 1 0 12 15A2 2 0 1 0 8 15ZM6 1A3.5 3.5 0 1 0 6 8A3.5 3.5 0 1 0 6 1ZM14 1A3.5 3.5 0 1 0 14 8A3.5 3.5 0 1 0 14 1Z")
    "romance" -> "Romance" to motif(key, "M12 22L3 13C-4 4 7 -1 12 6C17 -1 28 4 21 13ZM4 10Q4 5 9 5L9 7Q6 7 6 10Z")
    "science-fiction" -> "Ficção científica" to motif(key, "M4 14A8 8 0 0 1 19 8Q11 13 4 14ZM5 17Q15 14 20 10A8 8 0 0 1 5 17Z M3 10Q-3 16 3 16Q16 14 23 8Q26 4 19 5L20 6Q25 6 17 10Q1 18 2 13Z")
    "short" -> "Curta" to Icons.Filled.Timer
    "soap" -> "Novela" to motif(key, "M12 15Q2 12 4 5Q5 0 12 2Q20 0 21 7Q20 13 12 15ZM7 6Q11 1 17 6Q16 11 11 10Q18 6 12 5Q8 5 11 9ZM11 15H13V19Q15 15 22 15Q21 21 13 21V24H11V21Q4 21 2 15Q9 15 11 19Z")
    "special-interest" -> "Interesses especiais" to Icons.Filled.Interests
    "sport" -> "Esporte" to Icons.Filled.SportsSoccer
    "superhero" -> "Super-herói" to Icons.Filled.Shield
    "suspense" -> "Suspense" to motif(key, "M0 12Q12 -5 24 12Q12 29 0 12ZM6 12A6 6 0 1 0 18 12A6 6 0 1 0 6 12ZM9 10A1.5 1.5 0 1 0 12 10A1.5 1.5 0 1 0 9 10Z")
    "talk-show" -> "Entrevistas" to Icons.Filled.Mic
    "thriller" -> "Thriller" to Icons.Filled.MonitorHeart
    "tv-movie" -> "Filme para TV" to motif(key, "M2 6H22V21H2ZM4 8V19H16V8ZM18 9H20V11H18ZM18 14H20V16H18ZM10 6L5 1H8L12 5L16 1H19L14 6Z")
    "war" -> "Guerra" to motif(key, "M2 14Q3 2 12 2Q21 2 22 14ZM1 15H23V17H1ZM5 18H8Q12 24 16 18H19Q12 28 5 18Z")
    "western" -> "Faroeste" to motif(key, "M5 13L7 4Q8 1 12 5Q16 1 17 4L19 13Q12 16 5 13ZM1 12Q12 20 23 12Q23 17 18 19Q12 24 6 19Q1 17 1 12Z")
    "disaster" -> "Desastre" to Icons.Filled.Tsunami
    "eastern" -> "Oriental" to Icons.Filled.TempleBuddhist
    "fan-film" -> "Filme de fã" to Icons.Filled.StarOutline
    "film-noir" -> "Noir" to Icons.Filled.Contrast
    "indie" -> "Independente" to Icons.Filled.LocalMovies
    "mini-series" -> "Minissérie" to Icons.Filled.VideoLibrary
    "road" -> "Estrada" to Icons.Filled.AddRoad
    "sporting-event" -> "Evento esportivo" to Icons.Filled.Stadium
    "stand-up-comedy" -> "Stand-up" to Icons.Filled.RecordVoiceOver
    "travel" -> "Viagem" to Icons.Filled.Flight
    "food" -> "Culinária" to Icons.Filled.Restaurant
    "science" -> "Ciência" to Icons.Filled.Science
    "nature" -> "Natureza" to Icons.Filled.Forest
    "sci-fi-and-fantasy" -> "Ficção e fantasia" to Icons.Filled.Public
    "action-and-adventure" -> "Ação e aventura" to Icons.Filled.Hiking
    "war-and-politics" -> "Guerra e política" to Icons.Filled.Flag
    else -> key.replace('-', ' ').replaceFirstChar { it.uppercase() } to Icons.Filled.Movie
}

@Composable
internal fun ProfileGenres(times: List<GenreTime>) {
    if (times.isEmpty()) return
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        Row(Modifier.horizontalScroll(rememberScrollState()).widthIn(min = maxWidth),
            horizontalArrangement = if (times.size >= VISIBLE_GENRES) Arrangement.SpaceBetween else Arrangement.spacedBy(14.dp)) {
            for ((key, time) in times.take(VISIBLE_GENRES)) key(key) {
                val (label, icon) = remember(key) { genreLabel(key) }
                val duration = if (time < 60) "$time min" else "${time / 60} h" +
                    if (time % 60 == 0L) "" else " ${time % 60} min"
                Row(Modifier.padding(vertical = 1.dp, horizontal = 3.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(icon, null, Modifier.size(17.dp), tint = ProfileMuted)
                    Column {
                        Text(label, color = ProfileMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                        Text(duration, color = ProfileMuted.copy(alpha = .8f),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp,
                                lineHeight = 14.sp, letterSpacing = 0.sp), maxLines = 1)
                    }
                }
            }
        }
    }
}
