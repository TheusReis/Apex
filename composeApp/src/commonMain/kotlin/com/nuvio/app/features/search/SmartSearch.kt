package com.nuvio.app.features.search

import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.home.stableKey
import com.nuvio.app.features.watched.watchedItemKeys
import kotlin.math.abs

internal fun searchKey(value: String): String = buildString {
    for (c in value.lowercase()) {
        when (c) {
            'á','à','â','ã','ä' -> append('a')
            'ç' -> append('c')
            'é','è','ê','ë' -> append('e')
            'í','ì','î','ï' -> append('i')
            'ñ' -> append('n')
            'ó','ò','ô','õ','ö' -> append('o')
            'ú','ù','û','ü' -> append('u')
            in '\u0300'..'\u036f' -> Unit
            else -> if (c.isLetterOrDigit()) append(c) else if (isNotEmpty() && last() != ' ') append(' ')
        }
    }
}.trimEnd()

// A single insertion, deletion, replacement or adjacent swap. Avoid fuzzy matches on short words.
private fun near(a: String, b: String): Boolean {
    if (a.length !in 4..96 || abs(a.length - b.length) > 1) return false
    val i = (0 until minOf(a.length, b.length)).firstOrNull { a[it] != b[it] } ?: return true
    return when {
        a.length > b.length -> a.regionMatches(i + 1, b, i, b.length - i)
        b.length > a.length -> b.regionMatches(i + 1, a, i, a.length - i)
        else -> a.regionMatches(i + 1, b, i + 1, a.length - i - 1) ||
            (i + 1 < a.length && a[i] == b[i + 1] && a[i + 1] == b[i] &&
                a.regionMatches(i + 2, b, i + 2, a.length - i - 2))
    }
}

// Scan word boundaries without allocating every word for every keystroke.
private fun containsNearWord(title: String, query: String): Boolean {
    if (query.length !in 5..96) return false
    var start = 0
    while (start < title.length) {
        val space = title.indexOf(' ', start)
        val end = if (space < 0) title.length else space
        if (abs(end - start - query.length) <= 1 && near(query, title.substring(start, end))) return true
        start = end + 1
    }
    return false
}

private fun score(query: String, title: String): Int = when {
    title == query -> 0
    title.startsWith(query) -> 1
    " $query" in title -> 2
    query in title -> 3
    near(query, title) || containsNearWord(title, query) -> 4
    else -> 5
}

internal class TitleIndex(items: List<MetaPreview>, localized: (MetaPreview) -> String? = { null }) {
    private val entries = items.map { item ->
        val local = localized(item)
        val aliases = listOfNotNull(local, item.name, item.originalTitle).distinct().map(::searchKey)
        (if (local == null) item else item.copy(name = local)) to aliases
    }

    // When a full title misses, offer related names without silently changing the user's query.
    fun alternatives(text: String): List<String> {
        val words = searchKey(text).split(' ').filter { it.length >= 4 }.distinct()
        if (words.isEmpty()) return emptyList()
        val prefixes = words.map { " $it" }
        return entries.mapNotNull { (item, names) ->
            val count = words.indices.count { i ->
                names.any { name -> name.startsWith(words[i]) || prefixes[i] in name }
            }
            if (count > 0) item.name to count else null
        }.sortedByDescending { it.second }.asSequence().map { it.first }.distinctBy(::searchKey).take(4).toList()
    }

    fun matches(query: String, includeUnmatched: Boolean = false): List<Pair<MetaPreview, Int>> =
        entries.mapNotNull { (item, names) ->
            val rank = names.minOf { score(query, it) }
            if (includeUnmatched || rank < 5) item to rank else null
        }
}

internal fun tvResults(
    items: List<MetaPreview>, text: String, local: TitleIndex? = null,
): List<MetaPreview> {
    val query = searchKey(text)
    if (query.isEmpty()) return items.distinctBy { it.stableKey() }
    val known = if (query.length >= 2) local?.matches(query).orEmpty() else emptyList()
    // Preserve hits returned by providers for aliases we don't know locally.
    return (TitleIndex(items).matches(query, includeUnmatched = true) + known)
        .sortedBy { it.second }.distinctBy { it.first.stableKey() }.map { it.first }
}

internal fun suggestions(text: String, recent: List<String>, hits: List<MetaPreview>): List<String> {
    val query = searchKey(text)
    if (text.isBlank()) return recent
    if (query.isEmpty()) return emptyList()
    return (recent.filter { score(query, searchKey(it)) < 5 } + hits.take(16).map { it.name })
        .distinctBy(::searchKey).filter { searchKey(it) != query }.take(5)
}

internal enum class DiscoveryOrder { Source, Popularity, Rating, Recent }

private val yearPattern = Regex("""\b(?:18|19|20)\d{2}\b""")
internal fun MetaPreview.firstYear() = yearPattern.find(releaseInfo.orEmpty())?.value
    ?: yearPattern.find(rawReleaseDate.orEmpty())?.value

internal fun MetaPreview.rating() = (imdbRating?.trim()?.replace(',', '.')?.toDoubleOrNull() ?: catalogRating)
    ?.takeIf { it in 0.0..10.0 }

internal data class DiscoveryFilters(
    val year: String? = null,
    val minimum: Int = 0,
    val order: DiscoveryOrder = DiscoveryOrder.Source,
    val genre: String? = null,
) {
    fun applyTo(items: List<MetaPreview>): List<MetaPreview> {
        val matches = items.filter { item ->
            (genre == null || item.genres.any { it.equals(genre, ignoreCase = true) }) &&
                (year == null || item.firstYear() == year) && (minimum == 0 || (item.rating() ?: -1.0) >= minimum)
        }
        return when (order) {
            DiscoveryOrder.Source -> matches
            DiscoveryOrder.Popularity -> matches.sortedWith(compareByDescending<MetaPreview> { it.popularity }
                .thenByDescending { it.voteCount })
            DiscoveryOrder.Rating -> matches.map { it to it.rating() }.sortedByDescending { it.second }.map { it.first }
            DiscoveryOrder.Recent -> matches.map { it to it.firstYear() }
                .sortedWith(compareByDescending<Pair<MetaPreview, String?>> { it.second }
                    .thenByDescending { it.first.rawReleaseDate })
                .map { it.first }
        }
    }
}

internal fun surprisePool(cards: List<MetaPreview>, watched: Set<String>, complete: Set<String>): List<MetaPreview> =
    cards.filter { card -> watchedItemKeys(card.type, card.id).none { it in watched || it in complete } }
        .ifEmpty { cards }
