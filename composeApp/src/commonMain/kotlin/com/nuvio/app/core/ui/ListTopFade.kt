package com.nuvio.app.core.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer

internal fun Modifier.transparentListTopFade(list: LazyListState): Modifier = graphicsLayer {
    compositingStrategy = CompositingStrategy.Offscreen
}.drawWithCache {
    val mask = Brush.verticalGradient(listOf(Color.Transparent, Color.Black), endY = 24.dp.toPx())
    onDrawWithContent {
        drawContent()
        if (list.canScrollBackward) drawRect(mask, blendMode = BlendMode.DstIn)
    }
}

internal fun Modifier.listTopFade(list: LazyListState, background: Color): Modifier =
    topFade(background, 0) { list.canScrollBackward }

internal fun Modifier.gridTopFade(grid: LazyGridState, background: Color, headerHeightPx: Int): Modifier =
    topFade(background, headerHeightPx) { grid.canScrollBackward }

private fun Modifier.topFade(background: Color, insetPx: Int, visible: () -> Boolean): Modifier = drawWithCache {
    val top = insetPx.toFloat().coerceIn(0f, size.height)
    val height = 18.dp.toPx().coerceAtMost(size.height - top)
    val fade = Brush.verticalGradient(
        0f to background,
        .35f to background.copy(alpha = .78f),
        1f to background.copy(alpha = 0f),
        startY = top,
        endY = top + height,
    )
    onDrawWithContent {
        drawContent()
        if (visible() && height > 0f) drawRect(fade, topLeft = Offset(0f, top), size = size.copy(height = height))
    }
}
