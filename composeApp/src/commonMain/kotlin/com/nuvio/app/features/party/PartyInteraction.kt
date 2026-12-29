package com.nuvio.app.features.party

internal val partyReactions = listOf("👏", "😂", "❤️", "😮", "😢")

internal class ReactionGate {
    private val last = mutableMapOf<String, Long>()
    fun accept(party: ActiveParty, member: String, media: String, emoji: String, now: Long): Boolean {
        if (!party.connected || party.media.key != media || party.member(member) == null || emoji !in partyReactions) return false
        if (last[member]?.let { now - it in 0..1499 } == true) return false
        last.keys.retainAll(party.members.map { it.id }.toSet())
        last[member] = now
        return true
    }
}

internal fun ActiveParty.viewerLabel(id: String, playback: PartyPlayback?): String {
    if (!connected) return "Reconectando…"
    val peer = presence[id] ?: return "Aguardando conexão"
    if (peer.status == PartyMemberStatus.Browsing) return "No catálogo"
    if (peer.mediaKey != media.key) return "Trocando de título"
    return when (peer.status) {
        PartyMemberStatus.Loading -> "Carregando…"
        PartyMemberStatus.Buffering -> "Carregando vídeo…"
        PartyMemberStatus.Behind -> "Em outro ponto"
        PartyMemberStatus.Ready -> if (playback?.waiting == true && peer.readySeq != playback.seq) "Sincronizando…" else "Pronto"
        PartyMemberStatus.Browsing -> "No catálogo"
    }
}

internal fun shouldRetryPartyJoin(error: PartyError?): Boolean =
    error == PartyError.Network || error == PartyError.RateLimited || error == PartyError.Unavailable
