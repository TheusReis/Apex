package com.nuvio.app.features.cinema

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import com.nuvio.app.core.ui.NuvioAsyncImage
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

@Composable
internal fun PlatinumEmblem(item: FranchiseProgress, modifier: Modifier) {
    val rank = remember(item) { item.medalRank }
    if (item.total < 2 && rank == null) return
    PlatinumEmblem(rank != null, item.fraction, modifier, item.id, item.logoPath, item.artworkPath,
        rank ?: MedalRank.Silver)
}

@Composable
internal fun PlatinumEmblem(
    earned: Boolean, fraction: Float, modifier: Modifier, collectionId: Int = 0, logoPath: String? = null, artworkPath: String? = null,
    rank: MedalRank = MedalRank.Silver,
) {
    val design = trophyCatalog[collectionId]
    val progress = if (earned) 1f else fraction.coerceIn(0f, .99f)
    val base = Color(0xFF101929)
    val tint = trophyTint(collectionId)
    val light = if (earned) 1f else .19f + progress * .52f
    val accent = lerp(base, tint, light)
    val ink = lerp(base, ice, light)
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight)
        var failedLogo by remember(collectionId, logoPath) { mutableStateOf(false) }
        val logo = logoPath?.takeUnless { failedLogo }
        val path = logo ?: artworkPath
        var loaded by remember(collectionId, path) { mutableStateOf(false) }
        CollectionMedal(collectionId, Modifier.size(side * .94f), light, progress, rank = rank)
        if (design != null || collectionId in worldArt) return@BoxWithConstraints
        Box(Modifier.size(side * .82f).drawWithCache {
            val unit = size.minDimension / 100f
            val c = Offset(50f, 50f)
            val rim = Brush.linearGradient(
                listOf(Color.White, ice, Color(0xFF7990AF), Color.White, Color(0xFF8CAACF), ice)
                    .map { lerp(base, it, light) }, Offset(25f, 8f), Offset(73f, 92f))
            val gold = Brush.linearGradient(listOf(ink, accent, lerp(accent, base, .26f), accent),
                Offset(35f, 26f), Offset(65f, 72f))
            onDrawBehind {
                scale(unit, unit, Offset.Zero) {
                    if (!loaded) {
                        drawCircle(rim, 24f, c)
                        drawCircle(base, 20f, c)
                        drawCircle(gold, 18.5f, c)
                        repeat(5) { rotate(it * 72f, c) { drawCircle(base, 5f, Offset(50f, 38.5f)) } }
                        drawCircle(base, 3f, c)
                        drawLine(accent, Offset(50f, 73f), Offset(69f, 73f), 2.5f, StrokeCap.Round)
                    }
                }
            }
        })
        if (path != null) key(path) {
            val isLogo = logo != null
            val frame = if (isLogo) {
                Modifier.size(side * .45f, side * .24f)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(Brush.verticalGradient(listOf(ink, accent, Color.White, ink)),
                            blendMode = BlendMode.SrcIn)
                    }
            } else {
                Modifier.size(side * .44f).clip(CircleShape).drawWithContent {
                    drawContent()
                    if (loaded) drawRect(Brush.radialGradient(listOf(accent.copy(alpha = .14f),
                        Color.Transparent, base.copy(alpha = .85f))))
                }
            }
            NuvioAsyncImage(
                model = cinemaImageUrl(path, "w500"),
                contentDescription = null, modifier = frame.graphicsLayer { alpha = light },
                contentScale = if (isLogo) ContentScale.Fit else ContentScale.Crop,
                colorFilter = if (isLogo) null else ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(.18f) }),
                onSuccess = { loaded = true },
                onError = {
                    loaded = false
                    if (isLogo) failedLogo = true
                },
            )
        }
    }
}
