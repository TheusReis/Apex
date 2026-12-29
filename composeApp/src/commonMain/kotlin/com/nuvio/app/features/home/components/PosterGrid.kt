package com.nuvio.app.features.home.components

import com.nuvio.app.core.ui.nuvioFocusBorder
import com.nuvio.app.core.ui.rememberAnimatedArtworkAnimation
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.nuvio.app.core.ui.tvFocusGroup
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.format.formatReleaseDateForDisplay
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.NuvioAsyncImage
import com.nuvio.app.core.ui.LocalInlinePosterHighlight
import com.nuvio.app.core.ui.NuvioCardDepthSurface
import com.nuvio.app.core.ui.NuvioDesktopImageScaling
import com.nuvio.app.core.ui.NuvioPosterWatchedOverlay
import com.nuvio.app.core.ui.TvLibraryBadge
import com.nuvio.app.core.ui.SkeletonPoster
import com.nuvio.app.core.ui.desktopPosterHoverScale
import com.nuvio.app.core.ui.nuvioCardDepth
import com.nuvio.app.core.ui.posterCardClickable
import com.nuvio.app.core.ui.rememberPosterCardStyleUiState
import com.nuvio.app.core.ui.rememberPosterCardFocusId
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.home.PosterShape
import com.nuvio.app.features.watching.application.WatchingState
import com.nuvio.app.isDesktop

internal fun discoverGridInset(width: Dp) = 24.dp.coerceAtMost(width / 16)

internal fun discoverGridColumns(width: Dp, height: Dp): Int {
    val available = (width - discoverGridInset(width) * 2).value
    val maxTile = ((height.value - 155f) / 1.5f).coerceIn(105f, 180f)
    return kotlin.math.ceil((available + 12f) / (maxTile + 12f)).toInt().coerceIn(2, 12)
}

internal fun posterGridColumnCountForWidth(screenWidth: Dp): Int =
    com.nuvio.app.core.ui.posterGridColumnCountForWidth(screenWidth)

@Composable
internal fun PosterGridRow(
    items: List<MetaPreview>,
    columns: Int,
    modifier: Modifier = Modifier,
    watchedKeys: Set<String> = emptySet(),
    fullyWatchedSeriesKeys: Set<String> = emptySet(),
    onPosterClick: ((MetaPreview) -> Unit)? = null,
    onPosterLongClick: ((MetaPreview) -> Unit)? = null,
    focusId: ((MetaPreview) -> String)? = null,
    onVerticalMove: ((Int, Int) -> Boolean)? = null,
    simplifiedCards: Boolean = false,
    hoverPreview: Boolean = !simplifiedCards,
    footer: (@Composable (MetaPreview) -> Unit)? = null,
) {
    val posterCardStyle = rememberPosterCardStyleUiState()

    Row(
        modifier = modifier.fillMaxWidth().tvFocusGroup(),
        horizontalArrangement = Arrangement.spacedBy(if (simplifiedCards) 20.dp else 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        items.forEachIndexed { column, item ->
            PosterGridTile(
                item = item,
                focusId = focusId?.invoke(item),
                cornerRadiusDp = posterCardStyle.cornerRadiusDp,
                hideLabels = posterCardStyle.hideLabelsEnabled,
                simplifiedCard = simplifiedCards,
                hoverPreview = hoverPreview,
                footer = footer,
                modifier = Modifier.weight(1f),
                isWatched = WatchingState.isPosterWatched(
                    watchedKeys = watchedKeys,
                    item = item,
                    fullyWatchedSeriesKeys = fullyWatchedSeriesKeys,
                ),
                onClick = onPosterClick?.let { { it(item) } },
                onLongClick = onPosterLongClick?.let { { it(item) } },
                onMoveUp = onVerticalMove?.let { { it(column, -1) } },
                onMoveDown = onVerticalMove?.let { { it(column, 1) } },
            )
        }
        repeat(columns - items.size) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
internal fun PosterGridSkeletonRow(
    columns: Int,
    modifier: Modifier = Modifier,
    simplifiedCards: Boolean = false,
) {
    val posterCardStyle = rememberPosterCardStyleUiState()

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (simplifiedCards) 20.dp else 12.dp),
    ) {
        repeat(columns) {
            SkeletonPoster(
                modifier = Modifier.weight(1f),
                cornerRadius = posterCardStyle.cornerRadiusDp.dp,
                showLabels = !simplifiedCards && !posterCardStyle.hideLabelsEnabled,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PosterGridTile(
    focusId: String?,
    item: MetaPreview,
    cornerRadiusDp: Int,
    hideLabels: Boolean,
    simplifiedCard: Boolean,
    hoverPreview: Boolean = !simplifiedCard,
    footer: (@Composable (MetaPreview) -> Unit)? = null,
    modifier: Modifier = Modifier,
    isWatched: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onMoveUp: (() -> Boolean)? = null,
    onMoveDown: (() -> Boolean)? = null,
) {
    val highlightId = if (LocalInlinePosterHighlight.current && onClick != null) {
        rememberPosterCardFocusId(focusId, item.poster)
    } else null
    HomePosterHoverPreview(
        item = item,
        isWatched = isWatched,
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier,
        enabled = hoverPreview,
    ) {
        Column(
            modifier = Modifier
                .desktopPosterHoverScale(focusId = highlightId)
                .fillMaxWidth()
                .then(it),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(item.posterShape.posterGridAspectRatio())
                    // Compose focus border must be outside the clickable focus target.
                    .nuvioFocusBorder(RoundedCornerShape(cornerRadiusDp.dp))
                    .posterCardClickable(
                        focusId = highlightId ?: focusId,
                        onClick = onClick,
                        onLongClick = onLongClick,
                        zoomImageUrl = item.poster,
                        zoomCornerRadius = cornerRadiusDp.dp,
                        hoverScaleEnabled = false,
                        onMoveUp = onMoveUp,
                        onMoveDown = onMoveDown,
                    )
                    .clip(RoundedCornerShape(cornerRadiusDp.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .nuvioCardDepth(
                        shape = RoundedCornerShape(cornerRadiusDp.dp),
                        surface = NuvioCardDepthSurface.Posters,
                    ),
            ) {
                if (item.poster != null) {
                    val platformContext = coil3.compose.LocalPlatformContext.current
                    val hasFallback = !item.rawPosterUrl.isNullOrBlank() && item.rawPosterUrl != item.poster
                    val imageModel = remember(item.poster, item.rawPosterUrl, platformContext) {
                        if (hasFallback) {
                            coil3.request.ImageRequest.Builder(platformContext)
                                .data(item.poster)
                                .memoryCacheKeyExtra(
                                    com.nuvio.app.core.poster.CustomPosterFallbackInterceptor.FALLBACK_URL_KEY,
                                    item.rawPosterUrl!!,
                                )
                                .build()
                        } else {
                            item.poster
                        }
                    }
                    if (isDesktop) {
                        NuvioAsyncImage(
                            model = imageModel,
                            contentDescription = item.name,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            desktopImageScaling = NuvioDesktopImageScaling.Card,
                            desktopAnimation = rememberAnimatedArtworkAnimation(),
                        )
                    } else {
                        AsyncImage(
                            model = imageModel,
                            contentDescription = item.name,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    }
                }
                TvLibraryBadge(item)
                NuvioPosterWatchedOverlay(isWatched = isWatched, media = item)
            }
            if (!hideLabels || (footer != null && item.poster == null)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = if (simplifiedCard) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!simplifiedCard) {
                    val detail = item.releaseInfo?.let { formatReleaseDateForDisplay(it) }
                    if (detail != null) {
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
            footer?.invoke(item)
        }
    }
}

private fun PosterShape.posterGridAspectRatio(): Float =
    when (this) {
        PosterShape.Poster -> 0.68f
        PosterShape.Square -> 1f
        PosterShape.Landscape -> 1.78f
    }
