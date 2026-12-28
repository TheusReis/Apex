package com.nuvio.app.features.cinema

import androidx.compose.runtime.Composable
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

// Coordinates of the circular apertures in cinema_medal_ranks.png.
// The crests extend beyond the ring, so the two rows have unequal heights.
internal enum class MedalRank(val label: StringResource, val centerY: Int, val radius: Int) {
    Silver(Res.string.medal_silver, 242, 177),
    Gold(Res.string.medal_gold, 243, 173),
    Sapphire(Res.string.medal_sapphire, 243, 174),
    Diamond(Res.string.medal_diamond, 745, 174),
    Master(Res.string.medal_master, 745, 173),
    Imperial(Res.string.medal_imperial, 743, 168),
}

internal data class MedalProgress(val completed: Int, val available: Int) {
    // Short collections use only the ranks they can reach. Larger collections
    // spread the six milestones across their run, rounding up to whole units.
    fun threshold(rank: MedalRank): Int {
        if (available <= 8) return if (rank == MedalRank.Imperial) 8 else rank.ordinal + 2
        val levels = MedalRank.entries.size
        return ((rank.ordinal + 1) * available + levels - 1) / levels
    }

    val rank: MedalRank?
        get() = MedalRank.entries.lastOrNull { completed >= threshold(it) }
}

internal fun FranchiseProgress.medalProgress(): MedalProgress {
    if (series == null) return MedalProgress(watched.size, total)
    // One missing episode keeps its entire season out of the completed count.
    val seasons = watched.mapTo(mutableSetOf()) { episodeSeason(it.id) }
    val pending = remaining.mapTo(mutableSetOf()) { episodeSeason(it.id) }
    seasons.removeAll(pending)
    return MedalProgress(seasons.size, seasons.size + pending.size)
}

internal val FranchiseProgress.medalRank: MedalRank?
    get() {
        verifiedLevel?.let { return MedalRank.entries.getOrNull(it - 1) }
        val progress = medalProgress()
        // Rank follows the released roster, never the historic platinum.
        if (series != null && progress.available == 1 && qualifiesForPlatinum) return MedalRank.Silver
        return progress.rank
    }

@Composable
internal fun FranchiseProgress.medalCaption(): String {
    val rank = medalRank ?: return ""
    val progress = medalProgress()
    val units = if (series == null) Res.string.medal_films else Res.string.medal_seasons
    val count = stringResource(units, progress.completed, progress.available)
    val detail = if (series == null && platinum != null && platinum.filmIds.size == total && remaining.isEmpty()) {
        platinum.caption()
    } else count
    return stringResource(rank.label) + "  ·  " + detail
}
