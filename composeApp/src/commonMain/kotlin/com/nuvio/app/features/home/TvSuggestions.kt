package com.nuvio.app.features.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.*
import com.nuvio.app.features.watched.watchedItemKeys
import kotlin.random.Random

internal enum class SuggestionFilter { All, Movies, Series, Similar }

internal fun suggestionDeck(
    items: List<MetaPreview>, anchor: MetaPreview?, watched: Set<String>, complete: Set<String>,
    random: Random = Random.Default,
): Map<SuggestionFilter, List<MetaPreview>> {
    val genres = anchor?.takeIf { it.type != "collection" }?.genres.orEmpty()
        .map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
    val deck = items.filter { it.type in setOf("movie", "series") && it.id.isNotBlank() && it.name.isNotBlank() }
        .distinctBy { it.stableKey() }.shuffled(random)
    val (seen, fresh) = deck.partition { item ->
        watchedItemKeys(item.type, item.id).any { it in watched || it in complete }
    }
    val ordered = fresh + seen
    return SuggestionFilter.entries.associateWith { mode ->
        val matches = when (mode) {
            SuggestionFilter.All -> ordered
            SuggestionFilter.Movies -> ordered.filter { it.type == "movie" }
            SuggestionFilter.Series -> ordered.filter { it.type == "series" }
            SuggestionFilter.Similar -> ordered.filter { item ->
                item.genres.any { it.trim().lowercase() in genres }
            }
        }
        if (matches.size > 1 || mode == SuggestionFilter.Similar)
            matches.filterNot { it.stableKey() == anchor?.stableKey() } else matches
    }.filterValues { it.isNotEmpty() }
}

@Composable
internal fun TvSuggestionDialog(
    items: List<MetaPreview>, anchor: MetaPreview?, watched: Set<String>, complete: Set<String>,
    onDismiss: () -> Unit, onOpen: (MetaPreview) -> Unit,
) {
    val pt = Locale.current.language == "pt"
    fun tr(br: String, en: String) = if (pt) br else en
    // Keep the selection stable while the background catalog refreshes.
    val decks = remember { suggestionDeck(items, anchor, watched, complete) }
    val filters = decks.keys.toList()
    var filter by remember { mutableStateOf(0) }
    var positions by remember { mutableStateOf(emptyMap<SuggestionFilter, Int>()) }
    val mode = filters.getOrNull(filter)
    val deck = decks[mode].orEmpty()
    val index = positions[mode] ?: 0
    val item = deck.getOrNull(index)
    DialogSurface(onDismissRequest = onDismiss, title = tr("Surpreenda-me", "Surprise me")) {
        if (item != null && mode != null) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    val art = item.poster ?: item.banner
                    if (!art.isNullOrBlank()) {
                        NuvioAsyncImage(model = art, contentDescription = null, contentScale = ContentScale.Crop,
                            modifier = Modifier.size(78.dp, 116.dp).clip(MaterialTheme.shapes.medium))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(listOfNotNull(if (item.type == "movie") tr("Filme", "Movie") else tr("Série", "Series"),
                            item.releaseInfo, item.genres.firstOrNull(), item.imdbRating?.let { "IMDb $it" }).joinToString("  ·  "),
                            style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                item.description?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
            DialogButton(tr("Ver detalhes", "View details"), { onOpen(item) }, Modifier.fillMaxWidth(), DialogButtonStyle.Primary)
            if (filters.size > 1) {
                val name = when (mode) {
                    SuggestionFilter.All -> tr("Tudo", "All")
                    SuggestionFilter.Movies -> tr("Filmes", "Movies")
                    SuggestionFilter.Series -> tr("Séries", "Series")
                    SuggestionFilter.Similar -> tr("Gêneros em comum", "Shared genres")
                }
                DialogButton(tr("Filtro", "Filter") + "  ·  " + name + "  ›", {
                    filter = (filter + 1) % filters.size
                }, Modifier.fillMaxWidth())
            }
            if (deck.size > 1) {
                DialogButton(tr("Outra sugestão", "Another pick") + "   ${index + 1}/${deck.size}", {
                    positions = positions + (mode to (index + 1) % deck.size)
                }, Modifier.fillMaxWidth())
            }
        } else {
            Text(tr("Ainda não há títulos disponíveis aqui.", "No titles available here yet."))
            DialogButton(tr("Voltar", "Back"), onDismiss, Modifier.fillMaxWidth())
        }
    }
}
