package com.nuvio.app.features.details.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.intl.Locale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.NuvioAsyncImage as AsyncImage
import com.nuvio.app.core.ui.Menu
import com.nuvio.app.core.ui.MenuItem
import com.nuvio.app.core.ui.NuvioCardDepthSurface
import com.nuvio.app.core.ui.backdropControlColor
import com.nuvio.app.core.ui.nuvioFocusBorder
import com.nuvio.app.core.ui.nuvioCardDepth
import com.nuvio.app.core.ui.nuvioDesktopDragScroll
import com.nuvio.app.core.ui.nuvioHorizontalScrollBleed
import com.nuvio.app.core.ui.rememberPosterCardStyleUiState
import com.nuvio.app.LocalDesktopTvMode
import com.nuvio.app.controller.TvControllerHintSafeArea
import com.nuvio.app.core.ui.tvFocusGroup
import com.nuvio.app.features.details.MetaTrailer
import nuvio.composeapp.generated.resources.*
import nuvio.composeapp.generated.resources.detail_tab_trailer
import nuvio.composeapp.generated.resources.detail_trailer_category_count
import nuvio.composeapp.generated.resources.detail_trailers_title
import org.jetbrains.compose.resources.stringResource

internal fun trailerCategoryLabel(type: String, portuguese: Boolean): String =
    if (!portuguese) type else when (type.trim().lowercase()) {
        "trailer" -> "Trailers"
        "behind the scenes" -> "Bastidores"
        "featurette" -> "Vídeos especiais"
        "teaser" -> "Prévias"
        "clip" -> "Trechos"
        "bloopers" -> "Erros de gravação"
        "opening credits" -> "Créditos de abertura"
        "interview" -> "Entrevistas"
        "recap" -> "Resumos"
        else -> type
    }

@Composable
fun DetailTrailersSection(
    trailers: List<MetaTrailer>,
    onTrailerClick: (MetaTrailer) -> Unit,
    modifier: Modifier = Modifier,
    showHeader: Boolean = true,
    horizontalScrollPadding: Dp = 0.dp,
) {
    if (trailers.isEmpty()) return

    val trailerLabel = stringResource(Res.string.detail_tab_trailer)
    val grouped = remember(trailers) {
        linkedMapOf<String, MutableList<MetaTrailer>>().apply {
            trailers.forEach { trailer ->
                val category = trailer.type.ifBlank { trailerLabel }
                getOrPut(category) { mutableListOf() }.add(trailer)
            }
        }
    }

    if (grouped.isEmpty()) return

    val initialCategory = remember(grouped) {
        grouped.keys.firstOrNull { it.equals(trailerLabel, ignoreCase = true) }
            ?: grouped.keys.first()
    }
    var selectedCategory by remember { mutableStateOf(initialCategory) }
    val activeCategory = selectedCategory.takeIf { it in grouped } ?: initialCategory
    val portuguese = Locale.current.language == "pt"
    var menuExpanded by remember { mutableStateOf(false) }

    val selectedTrailers = grouped[activeCategory].orEmpty()
    val posterCardStyle = rememberPosterCardStyleUiState()
    val userCornerRadius = posterCardStyle.cornerRadiusDp.dp

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val sizing = trailerSectionSizing(maxWidth.value, userCornerRadius)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showHeader) {
                    DetailSectionTitle(
                        title = stringResource(Res.string.detail_trailers_title),
                        fullWidth = false,
                    )
                }

                if (LocalDesktopTvMode.current?.enabled == true) {
                    val filterState = rememberLazyListState()
                    if (grouped.size > 1) LazyRow(
                        state = filterState,
                        modifier = Modifier.weight(1f).tvFocusGroup(horizontal = true)
                            .nuvioHorizontalScrollBleed(8.dp)
                            .nuvioDesktopDragScroll(filterState),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(grouped.keys.toList(), key = { _, category -> category }) { _, category ->
                            val active = category == activeCategory
                            val shape = RoundedCornerShape(10.dp)
                            Surface(
                                shape = shape,
                                color = if (active) Color.White else Color(0xFF101113).copy(alpha = .78f),
                                modifier = Modifier.nuvioFocusBorder(shape).clickable { selectedCategory = category },
                            ) {
                                Text(
                                    stringResource(Res.string.detail_trailer_category_count,
                                        trailerCategoryLabel(category, portuguese), grouped.getValue(category).size),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    color = if (active) Color(0xFF101113) else Color.White.copy(alpha = .9f),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                } else Box {
                    Surface(
                        shape = RoundedCornerShape(sizing.selectorRadius),
                        color = backdropControlColor(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                        tonalElevation = 0.dp,
                        modifier = Modifier
                            .nuvioFocusBorder(RoundedCornerShape(sizing.selectorRadius))
                            .clip(RoundedCornerShape(sizing.selectorRadius))
                            .clickable { menuExpanded = true },
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = sizing.selectorHorizontalPadding,
                                vertical = sizing.selectorVerticalPadding,
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = trailerCategoryLabel(activeCategory, portuguese),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Icon(
                                imageVector = Icons.Filled.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(sizing.selectorIconSize),
                            )
                        }
                    }

                    Menu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        grouped.keys.forEach { category ->
                            val count = grouped[category]?.size ?: 0
                            MenuItem(
                                text = stringResource(Res.string.detail_trailer_category_count, trailerCategoryLabel(category, portuguese), count),
                                selected = category == activeCategory,
                                onClick = {
                                    selectedCategory = category
                                    menuExpanded = false
                                },
                            )
                        }
                    }
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val sizing = trailerSectionSizing(maxWidth.value, userCornerRadius)
            val rowState = rememberLazyListState()
            LaunchedEffect(activeCategory) { rowState.scrollToItem(0) }
            val tvMode = LocalDesktopTvMode.current?.enabled == true
            var lastFocusedTrailer by remember(selectedCategory) { mutableStateOf<FocusRequester?>(null) }
            val restoreTrailerFocus = if (tvMode) Modifier.focusProperties {
                onEnter = {
                    if (requestedFocusDirection == FocusDirection.Up || requestedFocusDirection == FocusDirection.Down) {
                        lastFocusedTrailer?.let { runCatching { it.requestFocus() } }
                    }
                }
            } else Modifier
            LazyRow(
                state = rowState,
                modifier = restoreTrailerFocus
                    .tvFocusGroup(horizontal = true)
                    .nuvioHorizontalScrollBleed(horizontalScrollPadding)
                    .fillMaxWidth()
                    .nuvioDesktopDragScroll(rowState),
                contentPadding = PaddingValues(horizontal = horizontalScrollPadding),
                horizontalArrangement = Arrangement.spacedBy(sizing.cardSpacing),
            ) {
                itemsIndexed(
                    items = selectedTrailers,
                    key = { index, trailer -> "${trailer.type}-${trailer.id}-${trailer.seasonNumber ?: 0}#$index" },
                ) { _, trailer ->
                    TrailerCard(
                        trailer = trailer,
                        cardWidth = sizing.cardWidth,
                        cornerRadius = sizing.cardRadius,
                        titleFontSize = sizing.titleFontSize,
                        metaFontSize = sizing.metaFontSize,
                        onFocused = { lastFocusedTrailer = it },
                        onClick = { onTrailerClick(trailer) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TrailerCard(
    trailer: MetaTrailer,
    cardWidth: androidx.compose.ui.unit.Dp,
    cornerRadius: androidx.compose.ui.unit.Dp,
    titleFontSize: androidx.compose.ui.unit.TextUnit,
    metaFontSize: androidx.compose.ui.unit.TextUnit,
    onFocused: (FocusRequester) -> Unit,
    onClick: () -> Unit,
) {
    val tvMode = LocalDesktopTvMode.current?.enabled == true
    val focusRequester = remember { FocusRequester() }
    val cardScrollRequester = remember { BringIntoViewRequester() }
    var cardSize by remember { mutableStateOf(IntSize.Zero) }
    var focused by remember { mutableStateOf(false) }
    val focusMargin = with(LocalDensity.current) { TvControllerHintSafeArea.toPx() }
    LaunchedEffect(focused, cardSize, focusMargin) {
        if (focused && cardSize != IntSize.Zero) {
            cardScrollRequester.bringIntoView(
                Rect(0f, 0f, cardSize.width.toFloat(), cardSize.height + focusMargin),
            )
        }
    }
    Column(
        modifier = Modifier.width(cardWidth).then(
            if (tvMode) Modifier.bringIntoViewRequester(cardScrollRequester)
                .onSizeChanged { cardSize = it }
            else Modifier,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .nuvioFocusBorder(RoundedCornerShape(cornerRadius))
                .clip(RoundedCornerShape(cornerRadius))
                .nuvioCardDepth(
                    shape = RoundedCornerShape(cornerRadius),
                    surface = NuvioCardDepthSurface.Trailers,
                )
                .then(if (tvMode) Modifier.focusRequester(focusRequester).onFocusChanged {
                    focused = it.isFocused
                    if (focused) onFocused(focusRequester)
                } else Modifier)
                .clickable(onClick = onClick),
        ) {
            AsyncImage(
                model = trailer.key.takeIf { it.isNotBlank() }?.let { "https://img.youtube.com/vi/$it/hqdefault.jpg" },
                contentDescription = trailer.displayName ?: trailer.name,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clip(RoundedCornerShape(cornerRadius)),
                contentScale = ContentScale.Crop,
            )

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.2f))
            )
        }

        Text(
            text = trailer.displayName ?: trailer.name,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = titleFontSize,
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )

        val year = trailer.publishedAt?.take(4).orEmpty()
        if (year.isNotBlank()) {
            Text(
                text = year,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = metaFontSize),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private data class TrailerSectionSizing(
    val cardWidth: androidx.compose.ui.unit.Dp,
    val cardSpacing: androidx.compose.ui.unit.Dp,
    val cardRadius: androidx.compose.ui.unit.Dp,
    val selectorRadius: androidx.compose.ui.unit.Dp,
    val selectorHorizontalPadding: androidx.compose.ui.unit.Dp,
    val selectorVerticalPadding: androidx.compose.ui.unit.Dp,
    val selectorIconSize: androidx.compose.ui.unit.Dp,
    val titleFontSize: androidx.compose.ui.unit.TextUnit,
    val metaFontSize: androidx.compose.ui.unit.TextUnit,
)

private fun trailerSectionSizing(maxWidthDp: Float, userCornerRadius: androidx.compose.ui.unit.Dp = 16.dp): TrailerSectionSizing =
    when {
        maxWidthDp >= 1200f -> TrailerSectionSizing(
            cardWidth = 280.dp,
            cardSpacing = 16.dp,
            cardRadius = userCornerRadius,
            selectorRadius = 20.dp,
            selectorHorizontalPadding = 14.dp,
            selectorVerticalPadding = 8.dp,
            selectorIconSize = 22.dp,
            titleFontSize = 16.sp,
            metaFontSize = 14.sp,
        )

        maxWidthDp >= 1024f -> TrailerSectionSizing(
            cardWidth = 260.dp,
            cardSpacing = 14.dp,
            cardRadius = userCornerRadius,
            selectorRadius = 18.dp,
            selectorHorizontalPadding = 12.dp,
            selectorVerticalPadding = 6.dp,
            selectorIconSize = 20.dp,
            titleFontSize = 15.sp,
            metaFontSize = 13.sp,
        )

        maxWidthDp >= 768f -> TrailerSectionSizing(
            cardWidth = 240.dp,
            cardSpacing = 12.dp,
            cardRadius = userCornerRadius,
            selectorRadius = 16.dp,
            selectorHorizontalPadding = 10.dp,
            selectorVerticalPadding = 5.dp,
            selectorIconSize = 18.dp,
            titleFontSize = 14.sp,
            metaFontSize = 12.sp,
        )

        else -> TrailerSectionSizing(
            cardWidth = 200.dp,
            cardSpacing = 12.dp,
            cardRadius = userCornerRadius,
            selectorRadius = 16.dp,
            selectorHorizontalPadding = 10.dp,
            selectorVerticalPadding = 5.dp,
            selectorIconSize = 18.dp,
            titleFontSize = 12.sp,
            metaFontSize = 10.sp,
        )
    }
