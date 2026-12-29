/*
 * Modern home composition adapted from NuvioMedia/NuvioTV (GPL-3.0).
 * Reference: ModernHomeContent.kt, ModernHomeHero.kt and ModernHomeModels.kt, commit 68ef290.
 */
package com.nuvio.app.features.home.components

import androidx.compose.animation.core.Animatable
import com.nuvio.app.features.home.stableKey
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.kmpalette.extensions.painter.rememberPainterDominantColorState
import com.nuvio.app.features.details.MetaScreenBackgroundMode
import com.nuvio.app.features.details.MetaScreenSettingsRepository
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.NuvioAsyncImage
import com.nuvio.app.core.ui.desktopCatalogShelfPosterBaseWidthDp
import com.nuvio.app.features.details.components.formatOneDecimal
import com.nuvio.app.features.details.formatRuntimeForDisplay
import com.nuvio.app.features.details.parseRuntimeMinutes
import com.nuvio.app.features.home.TvHeroInfo
import com.nuvio.app.htpcText
import kotlinx.coroutines.delay

internal fun tvModernRowsHeight(
    viewportHeight: Dp,
    posterWidthDp: Int,
    showLabels: Boolean,
): Dp {
    val width = desktopCatalogShelfPosterBaseWidthDp(posterWidthDp)
    val posterHeight = continueWatchingLandscapeCardHeight(width)
    val shelfHeight = posterHeight + if (showLabels) 104.dp else 68.dp
    // Leave the next heading and a sliver of artwork visible below the current shelf.
    val maxHeight = (viewportHeight - 224.dp).coerceAtLeast(viewportHeight * .52f)
    return (shelfHeight + 72.dp).coerceAtMost(maxHeight)
}

@Composable
internal fun TvModernHomeHero(
    info: TvHeroInfo,
    horizontalInset: Dp,
    contentHeight: Dp,
    ultraWide: Boolean = false,
    modifier: Modifier = Modifier,
    profileId: Int = 0,
) {
    LaunchedEffect(Unit) { MetaScreenSettingsRepository.ensureLoaded() }
    val mode = MetaScreenSettingsRepository.uiState.collectAsState().value.tvHomeBackground
    val identity = info.preview.stableKey() to info.episodeKey
    val key = Locale.current.language
    val cache = remember(profileId, key) { linkedMapOf<Pair<String, String?>, TvHeroInfo>() }
    val displayed = remember(profileId, key, identity) { mutableStateOf(info.takeIf { it.foregroundReady } ?: cache[identity]) }
    val loading = remember(profileId, key, identity) { mutableStateOf(false) }

    // Cached text is a placeholder. Accept translations and episode details arriving later.
    LaunchedEffect(profileId, key, identity, info) {
        if (!info.foregroundReady) return@LaunchedEffect
        cache[identity] = info
        if (cache.size > 24) cache.remove(cache.keys.first())
        displayed.value = info
    }
    LaunchedEffect(profileId, key, identity, displayed.value != null) {
        if (displayed.value == null) {
            delay(160)
            loading.value = true
        }
    }

    val foreground = displayed.value
    val media = info.preview
    Box(modifier.fillMaxSize()) {
        TvHeroBackdrop(media.banner ?: media.landscapePoster ?: media.poster, mode)
        if (foreground != null) {
            androidx.compose.runtime.key(identity) {
                TvHeroForeground(foreground, horizontalInset, contentHeight, ultraWide, loading.value)
            }
        } else if (loading.value) {
            TvHeroLoading(horizontalInset, contentHeight)
        }
    }
}

@Composable
internal fun rememberRequestedBackdrop(backdrop: String?, hasArtwork: Boolean): String? {
    val requested = remember { mutableStateOf(backdrop) }
    // A new selection cancels the pending load before it reaches Coil.
    LaunchedEffect(backdrop) {
        if (backdrop != null && requested.value != backdrop && hasArtwork) delay(55)
        requested.value = backdrop
    }
    return requested.value
}

@Composable
private fun TvHeroBackdrop(backdrop: String?, mode: MetaScreenBackgroundMode) {
    val base = MaterialTheme.colorScheme.background
    val immersive = mode != MetaScreenBackgroundMode.Normal
    val visible = remember { mutableStateOf<Painter?>(null) }
    val artwork = Modifier.fillMaxWidth(if (immersive) 1f else .72f)
        .fillMaxHeight(if (immersive) 1f else .78f)

    val source = rememberRequestedBackdrop(backdrop, visible.value != null)
    val currentSource = androidx.compose.runtime.rememberUpdatedState(source)
    LaunchedEffect(source) {
        if (source == null) visible.value = null
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopEnd) {
        if (source != null) {
            NuvioAsyncImage(
                model = source,
                contentDescription = null,
                modifier = artwork,
                alpha = 0f,
                onSuccess = { if (currentSource.value == source) visible.value = it.painter },
                onError = { if (currentSource.value == source) visible.value = null },
                contentScale = ContentScale.Crop,
            )
        }
        Crossfade(visible.value, artwork, animationSpec = tween(if (com.nuvio.app.LocalApexVisuals.current.reduceMotion) 0 else 185), label = "tvHeroArtwork") { art ->
            if (art != null) {
                val background = if (mode == MetaScreenBackgroundMode.DominantColor) {
                    val palette = rememberPainterDominantColorState(
                        defaultColor = base,
                        defaultOnColor = MaterialTheme.colorScheme.onBackground,
                    )
                    LaunchedEffect(art) { palette.updateFrom(art) }
                    androidx.compose.ui.graphics.lerp(base, palette.color, .32f)
                } else base
                Box(Modifier.fillMaxSize()) {
                    androidx.compose.foundation.Image(
                        painter = art,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.horizontalGradient(
                                0f to background,
                                .36f to background.copy(alpha = if (immersive) .82f else .68f),
                                .72f to Color.Transparent,
                            ),
                        ).background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                .46f to Color.Transparent,
                                .82f to background.copy(alpha = .82f),
                                1f to base,
                            ),
                        ),
                    )
                }
            }
        }
    }
}
@Composable
private fun TvHeroForeground(
    info: TvHeroInfo,
    horizontalInset: Dp,
    contentHeight: Dp,
    ultraWide: Boolean,
    showLoading: Boolean,
) {
    val media = info.preview
    val logo = media.logo?.takeIf(String::isNotBlank)
    val logoReady = remember(logo) { mutableStateOf(logo == null) }
    val logoFailed = remember(logo) { mutableStateOf(false) }
    val reduced = com.nuvio.app.LocalApexVisuals.current.reduceMotion
    val opacity = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(logo) {
        if (!logoReady.value) {
            delay(600)
            if (!logoReady.value) {
                logoFailed.value = true
                logoReady.value = true
            }
        }
    }
    LaunchedEffect(logoReady.value, reduced) {
        if (logoReady.value || reduced) opacity.animateTo(1f, tween(if (reduced) 0 else 145))
    }
    val compact = contentHeight < 300.dp
    val synopsisLines = when {
        contentHeight >= 290.dp -> 4
        contentHeight >= 254.dp -> 3
        contentHeight >= 220.dp -> 2
        else -> 1
    }
    if (!logoReady.value && showLoading && !reduced) TvHeroLoading(horizontalInset, contentHeight)
    BoxWithConstraints(Modifier.fillMaxWidth().height(contentHeight).graphicsLayer { alpha = opacity.value }
        .padding(top = 46.dp)) {
        Column(
            modifier = Modifier.align(Alignment.CenterStart)
                .width((maxWidth * (if (ultraWide) .41f else .46f)).coerceIn(350.dp, 680.dp))
                .padding(start = horizontalInset, end = 16.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 7.dp),
        ) {
            val titleHeight = (contentHeight * .17f).coerceIn(40.dp, 66.dp)
            Box(Modifier.height(titleHeight), contentAlignment = Alignment.CenterStart) {
                if (logo != null && !logoFailed.value) {
                    NuvioAsyncImage(
                        model = logo,
                        onSuccess = { logoReady.value = true },
                        onError = {
                            logoFailed.value = true
                            logoReady.value = true
                        },
                        contentDescription = media.name,
                        modifier = Modifier.fillMaxWidth(.76f).height(titleHeight),
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.CenterStart,
                    )
                } else Text(
                    media.name,
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = if (compact) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 7.dp)) {
                (info.episodeLabel ?: media.releaseInfo)?.takeIf(String::isNotBlank)?.let { label ->
                    Text(label, color = Color.White.copy(alpha = .88f),
                        style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TvHeroFacts(info)
                media.description?.takeIf(String::isNotBlank)?.let { description ->
                    Text(description, color = Color.White.copy(alpha = .90f),
                        style = MaterialTheme.typography.bodyMedium, maxLines = synopsisLines,
                        overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun TvHeroLoading(horizontalInset: Dp, contentHeight: Dp) {
    val compact = contentHeight < 300.dp
    val tint = Color.White.copy(alpha = .10f)
    val shape = RoundedCornerShape(4.dp)
    Column(
        Modifier.padding(start = horizontalInset, top = if (compact) 76.dp else 85.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Box(Modifier.width(104.dp).height(14.dp).background(tint, shape))
        Box(Modifier.width(76.dp).height(7.dp).background(tint, shape))
        Box(Modifier.width(136.dp).height(7.dp).background(tint, shape))
    }
}

@Composable
internal fun TvHeroFacts(info: TvHeroInfo, seasonLabel: String? = null) {
    val item = info.preview
    val rating = info.episodeImdbRating ?: item.imdbRating?.trim()?.replace(',', '.')?.toDoubleOrNull()
    val portuguese = Locale.current.language == "pt"
    val imdb = rating?.takeIf { it > 0.0 && it <= 10.0 }?.let(::formatOneDecimal)
        ?.let { if (portuguese) it.replace('.', ',') else it }
    val runtime = remember(item.runtime, portuguese) {
        val minutes = parseRuntimeMinutes(item.runtime)
        if (minutes != null && minutes in 1..59) "$minutes min"
        else formatRuntimeForDisplay(item.runtime)?.takeIf(String::isNotBlank)
    }
    val genres = item.genres.filter(String::isNotBlank).distinct().take(4).joinToString(" · ")
    val hasTechnicalInfo = item.ageRating != null || runtime != null || seasonLabel != null
    val hasTitleFacts = hasTechnicalInfo || genres.isNotEmpty()
    if (!hasTitleFacts && imdb == null) return

    val subdued = Color.White.copy(alpha = .68f)
    val detailStyle = MaterialTheme.typography.bodySmall.copy(letterSpacing = 0.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (hasTitleFacts) {
            Column(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (hasTechnicalInfo) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        item.ageRating?.let { certification ->
                            val description = htpcText("Classificação indicativa", "Age rating")
                            Text(
                                certification,
                                modifier = Modifier.border(.75.dp, Color.White.copy(alpha = .29f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                                    .semantics { contentDescription = "$description $certification" },
                                color = subdued, style = detailStyle, maxLines = 1,
                            )
                        }
                        seasonLabel?.let { Text(it, color = subdued, style = detailStyle, maxLines = 1) }
                        runtime?.let { Text(it, color = subdued, style = detailStyle, maxLines = 1) }
                    }
                }
                if (genres.isNotEmpty()) Text(genres, color = subdued, style = detailStyle,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        imdb?.let {
            if (hasTitleFacts) Box(Modifier.width(1.dp).height(29.dp).background(Color.White.copy(alpha = .16f)))
            val scoreLabel = when {
                info.episodeImdbRating != null -> htpcText("IMDb do episódio", "Episode IMDb")
                info.episodeLabel != null -> htpcText("IMDb da série", "Series IMDb")
                else -> "IMDb"
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(scoreLabel, color = subdued, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp), maxLines = 1)
                Text(it, color = Color.White.copy(alpha = .9f), style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}
