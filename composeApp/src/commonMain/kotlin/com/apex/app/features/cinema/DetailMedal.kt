package com.apex.app.features.cinema

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.apex.app.core.ui.backdropControlColor
import apex.composeapp.generated.resources.*
import com.apex.app.core.ui.apexFocusBorder
import com.apex.app.features.details.MetaDetails
import org.jetbrains.compose.resources.stringResource

// Before the first watch there may be no progress record or collection route yet.
internal fun MetaDetails.registeredMedal(): Int? {
    if (type.lowercase() in movieTypes) {
        return tmdbCollectionId?.takeIf { it > 0 && (it in worldArt || it in trophyCatalog || it in classicPrints) }
    }
    return listOfNotNull(id, imdbId).firstNotNullOfOrNull { key ->
        seriesKey(type, key)?.let(::seriesId)?.takeIf { it in worldArt }
    }
}

@Composable
internal fun DetailMedal(meta: MetaDetails, size: Dp) {
    val detail = LocalCinemaDetail.current
    val item = detail?.item
    val id = item?.id ?: meta.registeredMedal() ?: return
    val rank = remember(item) { item?.medalRank }
    if (rank == null && item != null && item.total < 2 && meta.registeredMedal() == null) return
    val progress = remember(item) { item?.medalProgress() }
    val label = if (rank == null) stringResource(Res.string.detail_medal_locked)
        else stringResource(Res.string.detail_medal_rank, stringResource(rank.label))
    val description = if (progress != null && progress.available > 0) {
        val units = if (item?.series == null) Res.string.medal_films else Res.string.medal_seasons
        label + " · " + stringResource(units, progress.completed, progress.available)
    } else label
    val action = if (detail == null) Modifier else Modifier.apexFocusBorder(CircleShape)
        .clip(CircleShape).clickable(role = Role.Button, onClick = detail.open)
    Spacer(Modifier.width(12.dp))
    Box(Modifier.size(size).then(action)
        .background(backdropControlColor(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .82f)), CircleShape)
        .semantics { contentDescription = description },
        contentAlignment = Alignment.Center) {
        PlatinumEmblem(rank != null, 0f, Modifier.fillMaxSize(), id, item?.logoPath, item?.artworkPath,
            rank ?: MedalRank.Silver)
        if (rank == null) Icon(Icons.Default.Lock, null,
            Modifier.background(Color(0xda151922), CircleShape).padding(3.dp).size(17.dp), tint = Color.White)
    }
}
