package com.nuvio.app.features.cinema

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.VerifiedCinemaRepository
import com.nuvio.app.cinemaAchievementState
import kotlinx.coroutines.delay
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.cinema_earned
import nuvio.composeapp.generated.resources.medal_earned
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PlatinumOverlay(profile: Int, modifier: Modifier) {
    val queue by VerifiedCinemaRepository.notices.collectAsStateWithLifecycle()
    val notice = queue.firstOrNull { it.profile == profile } ?: return
    val cinema = cinemaAchievementState()
    val item = cinema.collections.firstOrNull { cinema.profileId == profile && it.id == notice.collection && it.medalRank != null } ?: return
    key(notice) {
        PlatinumAnimation(notice.name, modifier, notice.collection, item) { VerifiedCinemaRepository.dismiss(notice) }
    }
}

@Composable
internal fun PlatinumAnimation(name: String, modifier: Modifier, collectionId: Int, item: FranchiseProgress? = null, onFinished: () -> Unit) {
    val entry = remember { Animatable(0f) }
    val gleam = remember { Animatable(0f) }
    val finish by rememberUpdatedState(onFinished)
    LaunchedEffect(Unit) {
        entry.animateTo(1f, tween(440))
        gleam.animateTo(1f, tween(860))
        delay(2900)
        entry.animateTo(0f, tween(280))
        finish()
    }
    val shape = RoundedCornerShape(24.dp)
    Row(modifier.widthIn(max = 390.dp).graphicsLayer {
        alpha = entry.value
        translationY = -size.height * .45f * (1f - entry.value)
    }.semantics { liveRegion = LiveRegionMode.Polite }
        .clip(shape).background(Brush.horizontalGradient(listOf(
            androidx.compose.ui.graphics.lerp(Color(0xFF18253A), trophyTint(collectionId), .28f), Color(0xFF101925))))
        .border(1.dp, ice.copy(alpha = .5f), shape)
        .drawWithContent {
            drawContent()
            val x = (gleam.value * 1.8f - .4f) * size.width
            drawRect(Brush.linearGradient(listOf(Color.Transparent, ice.copy(alpha = .23f), Color.Transparent),
                Offset(x - size.width * .2f, 0f), Offset(x + size.width * .2f, size.height * .35f)))
        }.padding(start = 8.dp, end = 24.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PlatinumEmblem(true, 1f, Modifier.size(86.dp).graphicsLayer {
            val scale = .55f + .45f * entry.value
            scaleX = scale
            scaleY = scale
            rotationZ = (entry.value - 1f) * 120f
        }, collectionId, item?.logoPath, item?.artworkPath, item?.medalRank ?: MedalRank.Silver)
        Column(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            val rank = item?.medalRank
            val title = if (rank == null) stringResource(Res.string.cinema_earned)
                else stringResource(Res.string.medal_earned, stringResource(rank.label))
            Text(title, color = ice, style = MaterialTheme.typography.labelLarge)
            Text(name, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
