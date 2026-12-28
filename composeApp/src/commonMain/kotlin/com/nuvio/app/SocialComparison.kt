package com.nuvio.app

import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import kotlinx.serialization.json.*
import kotlinx.coroutines.CancellationException
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class SocialTaste(
    val watched:Set<String>,val ratings:Map<String,Int>,val genres:Set<String>,
    val favorites:Set<String>,val list:Set<String>
)
internal data class TasteSignal(val label: String, val agreement: Double, val weight: Double, val sample: Int)

internal fun tasteSignals(a: SocialTaste, b: SocialTaste): List<TasteSignal> = buildList {
    fun overlap(label: String, x: Set<String>, y: Set<String>, weight: Int, fullSample: Int) {
        val sample = minOf(x.size, y.size)
        if (sample > 0) {
            val agreement = x.intersect(y).size.toDouble() / x.union(y).size
            add(TasteSignal(label, agreement, weight * minOf(1.0, sample.toDouble() / fullSample), sample))
        }
    }
    val shared = a.ratings.keys.intersect(b.ratings.keys)
    if (shared.isNotEmpty()) {
        val agreement = shared.map { 1.0 - abs(a.ratings.getValue(it) - b.ratings.getValue(it)) / 9.0 }.average()
        add(TasteSignal("Notas em comum", agreement, 35 * minOf(1.0, shared.size / 10.0), shared.size))
    }
    overlap("Gêneros", a.genres, b.genres, 25, 4)
    overlap("Histórico do Trakt", a.watched, b.watched, 20, 10)
    overlap("Favoritos", a.favorites, b.favorites, 10, 3)
    overlap("Lista para assistir", a.list, b.list, 10, 10)
}

private fun List<TasteSignal>.score(): Int? = takeIf { it.isNotEmpty() }?.let { signals ->
    (100 * signals.sumOf { it.agreement * it.weight } / signals.sumOf { it.weight }).roundToInt()
}

internal fun compatibility(a: SocialTaste, b: SocialTaste): Int? = tasteSignals(a, b).score()

private val SocialEvent.titleKey get() = "$type:$id"
private val SocialEvent.ratingKey get() = if (episode.isBlank()) titleKey else "$titleKey:$episode"

private suspend fun taste(slug:String,profile:JsonObject?):Pair<SocialTaste,List<SocialEvent>> {
    val activity=SocialData.activity(slug)
    val genres=activity.filter { it.kind=="Assistiu" }.flatMap {it.genres}.groupingBy {it}.eachCount()
        .entries.sortedByDescending {it.value}.take(4).map {it.key}.toSet()
    val ratings = activity.filter { it.kind == "Nota" }.sortedByDescending { it.date }
        .mapNotNull { event ->
            event.note.substringBefore("/").toIntOrNull()?.takeIf { it in 1..10 }?.let { event.ratingKey to it }
        }.distinctBy { it.first }.toMap()
    return SocialTaste(activity.filter {it.kind=="Assistiu"}.map {it.titleKey}.toSet(),
        ratings,
        genres,profile?.obj("prefs")?.str("favorites").orEmpty().lowercase().split(" · ").filter {it.isNotBlank()}.toSet(),
        activity.filter {it.kind=="Lista"}.map {it.titleKey}.toSet()) to activity
}

@Composable
internal fun SocialComparison(slug:String,other:JsonObject?,profile:Int,username:String,onTitle:(String,String,String)->Unit){
    var summary by remember(slug){mutableStateOf("Comparando as atividades recentes…")}
    var suggestions by remember(slug){mutableStateOf(emptyList<SocialEvent>())}
    LaunchedEffect(slug, other, profile, username){
        summary = "Comparando as atividades recentes…"
        suggestions = emptyList()
        try{
            val own = if (SocialSync.configured) {
                SocialSync.call("read", profile, username) { put("includeCollectionItems", true) }
            } else null
            val (a,mine)=taste("me",own)
            val (b,theirs)=taste(slug,other)
            val common=a.watched.intersect(b.watched)
            val signals = tasteSignals(a,b)
            val score = signals.score()
            val confidence = when {
                signals.sumOf { it.weight } >= 65 -> "alta"
                signals.sumOf { it.weight } >= 30 -> "média"
                else -> "baixa"
            }
            fun metrics(taste: SocialTaste, data: JsonObject?): String {
                val counts = data.socialVerifiedCounts()
                val medals = data?.takeIf { it.str("active") == "true" }?.socialProfileMedals()?.size
                return "${counts.films ?: "—"} filmes verificados   •   " +
                    "${counts.episodes ?: "—"} episódios verificados   •   " +
                    "${taste.ratings.size} avaliações   •   ${medals ?: "—"} medalhas"
            }
            summary=(if(score==null)"Sem dados comparáveis" else "Afinidade recente   "+score+"%   ·   confiança "+confidence)+
                "\nVocê     "+metrics(a,own)+"\n@"+slug+"     "+metrics(b,other)+
                "\nHistórico em comum no Trakt   "+mine.filter {it.titleKey in common && it.kind=="Assistiu"}.map {it.name}.distinct().take(6).joinToString().ifBlank {"—"}+
                "\nLista em comum   "+a.list.intersect(b.list).size+"   •   Amostra de até 20 registros por categoria"+
                signals.joinToString(separator = "") {
                    "\n${it.label}   ${(it.agreement * 100).roundToInt()}%   ·   Amostra de ${it.sample}"
                }
            suggestions=theirs.filter {
                (it.titleKey in a.list && it.titleKey in b.list || (b.ratings[it.ratingKey] ?: 0)>=8) &&
                    it.titleKey !in a.watched
            }.distinctBy {it.titleKey}.take(5)
        }catch(e:CancellationException){throw e}catch(_:Exception){summary="Não foi possível comparar estes perfis."}
    }
    Text(summary,color=Color.White)
    for(e in suggestions)SocialButton("Sugestão   ·   "+e.name){onTitle(e.type,e.id,e.name)}
}
