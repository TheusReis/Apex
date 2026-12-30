package com.apex.app.features.cinema

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
internal fun DetailMedal(meta: MetaDetails, modifier: Modifier = Modifier) {
    val detail = LocalCinemaDetail.current
    val item = detail?.item
    val id = item?.id ?: meta.registeredMedal() ?: return
    val rank = remember(item) { item?.medalRank }
    if (rank == null && item != null && item.total < 2 && meta.registeredMedal() == null) return
    val progress = remember(item) { item?.medalProgress() }
    val label = if (rank == null) stringResource(Res.string.detail_medal_locked)
        else stringResource(Res.string.detail_medal_rank, stringResource(rank.label))
    val accent = if (rank == null) Color(0xffe1e3eb) else Color(0xffffdfa1)
    val shape = RoundedCornerShape(24.dp)
    val action = if (detail == null) Modifier else Modifier.apexFocusBorder(shape)
        .clip(shape).clickable(role = Role.Button, onClick = detail.open)
    Row(modifier.padding(top = 10.dp).widthIn(max = 350.dp).then(action)
        .background(Color(0xe0191c25), shape).border(1.dp, accent.copy(.22f), shape)
        .padding(start = 4.dp, end = 12.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            PlatinumEmblem(rank != null, 0f, Modifier.fillMaxSize(), id, item?.logoPath, item?.artworkPath,
                rank ?: MedalRank.Silver)
            if (rank == null) Icon(Icons.Default.Lock, null,
                Modifier.background(Color(0xda151922), CircleShape).padding(3.dp).size(16.dp), tint = Color.White)
        }
        Text(label, Modifier.weight(1f, fill = false), color = accent, maxLines = 1,
            overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        if (progress != null && progress.available > 0) {
            Text("${progress.completed}/${progress.available}", color = Color.White.copy(.8f),
                style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
        if (detail != null) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight,
            stringResource(Res.string.cinema_title), Modifier.size(16.dp), tint = accent)
    }
}
