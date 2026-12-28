package com.nuvio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.DialogSurface
import kotlinx.serialization.json.*

internal data class PlaybackGap(val start: Int, val endExclusive: Int)

internal data class PlaybackGaps(val duration: Int, val ranges: List<PlaybackGap>) {
    val recorded = duration - ranges.sumOf { it.endExclusive - it.start }
    val remaining = ((9 * duration + 9) / 10 - recorded).coerceAtLeast(0)

    // Only subtract intervals acknowledged by social_tick.
    fun record(segments: List<IntRange>): PlaybackGaps = copy(ranges = segments.fold(ranges) { gaps, span ->
        gaps.flatMap { gap ->
            if (span.last <= gap.start || span.first >= gap.endExclusive) listOf(gap)
            else buildList {
                if (gap.start < span.first) add(PlaybackGap(gap.start, span.first))
                if (span.last < gap.endExclusive) add(PlaybackGap(span.last, gap.endExclusive))
            }
        }
    })
}

internal fun JsonObject.playbackGaps(): Map<String, PlaybackGaps> = obj("gaps").mapNotNull { (key, raw) ->
    val item = raw as? JsonObject ?: return@mapNotNull null
    val duration = item.str("duration").toIntOrNull()?.takeIf { it in 1..86400 } ?: return@mapNotNull null
    val ranges = item["ranges"] as? JsonArray ?: return@mapNotNull null
    var previous = 0
    val gaps = mutableListOf<PlaybackGap>()
    for (range in ranges) {
        val pair = range as? JsonArray ?: return@mapNotNull null
        val start = (pair.getOrNull(0) as? JsonPrimitive)?.intOrNull ?: return@mapNotNull null
        val end = (pair.getOrNull(1) as? JsonPrimitive)?.intOrNull ?: return@mapNotNull null
        if (start < previous || end <= start || end > duration) return@mapNotNull null
        gaps.add(PlaybackGap(start, end))
        previous = end
    }
    if (gaps.isEmpty()) null else key to PlaybackGaps(duration, gaps)
}.toMap()

internal fun VerifiedCinema.gapsFor(id: String, imdb: String? = null, season: Int? = null, episode: Int? = null): PlaybackGaps? {
    if (gaps.isEmpty() || (season == null) != (episode == null)) return null
    val kind = if (season == null) "movie" else "tv"
    for (raw in listOfNotNull(id, imdb)) {
        val ref = raw.removePrefix("imdb:").removePrefix("tmdb:").removePrefix("movie:").substringBefore(':')
        val media = aliases[ref] ?: "$kind:$ref"
        if (!media.startsWith("$kind:")) continue
        val key = if (season == null) media else "$media:$season:$episode"
        if (key !in verified) gaps[key]?.let { return it }
    }
    return null
}

internal fun gapTime(seconds: Int): String {
    fun two(n: Int) = n.toString().padStart(2, '0')
    val hours = if (seconds >= 3600) "${seconds / 3600}:" else ""
    return "$hours${two(seconds / 60 % 60)}:${two(seconds % 60)}"
}

private val GapOrange = Color(0xFFFF955C)

@Composable
internal fun GapBadge(gaps: PlaybackGaps, modifier: Modifier = Modifier) {
    var open by remember(gaps) { mutableStateOf(false) }
    val time = gapTime(gaps.remaining)
    Row(modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xED171415))
        .semantics { contentDescription = "Trechos sem registro. Faltam $time para o selo" }
        .clickable { open = true }.padding(horizontal = 7.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.History, null, Modifier.size(14.dp), tint = GapOrange)
        Text(time, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
    }
    if (open) GapDialog(gaps) { open = false }
}

@Composable
internal fun GapDialog(gaps: PlaybackGaps, close: () -> Unit) {
    DialogSurface(onDismissRequest = close, title = "Trechos sem registro", containerColor = Color(0xFF18181B)) {
        Text("Faltam ${gapTime(gaps.remaining)} para o selo", color = GapOrange, fontWeight = FontWeight.Bold)
        Text("${gapTime(gaps.recorded)} registrados de ${gapTime(gaps.duration)} · Meta de 90%", color = Color.White)
        Column(Modifier.fillMaxWidth().heightIn(max = 180.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (gap in gaps.ranges) {
                val tail = gap.endExclusive == gaps.duration
                Text("${gapTime(gap.start)} – ${gapTime(gap.endExclusive)}" + if (tail) "  ·  Final estimado" else "",
                    color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }
        Text("Uma falha de sincronização também pode deixar trechos sem registro. A duração do catálogo pode incluir créditos ou passar do fim do vídeo.",
            style = MaterialTheme.typography.bodySmall, color = Color.LightGray)
        TextButton(onClick = close, modifier = Modifier.align(Alignment.End)) { Text("Fechar", color = GapOrange) }
    }
}
