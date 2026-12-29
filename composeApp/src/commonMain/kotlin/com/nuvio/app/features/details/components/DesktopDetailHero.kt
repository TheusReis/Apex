package com.nuvio.app.features.details.components

import com.nuvio.app.LocalDesktopTvMode
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.nuvio.app.core.ui.nuvioFocusBorder
import com.nuvio.app.features.details.MetaCompany
import com.nuvio.app.features.details.toMetaPreview
import com.nuvio.app.features.home.TvHeroInfo
import com.nuvio.app.features.home.components.TvHeroFacts
import com.nuvio.app.features.cinema.CinemaDetailLink
import com.nuvio.app.features.cinema.LocalCinemaDetail
import com.nuvio.app.core.ui.NuvioDesktopAnimation
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.build.AppFeaturePolicy
import com.nuvio.app.core.ui.NuvioAsyncImage as AsyncImage
import com.nuvio.app.core.ui.NuvioDesktopImageScaling
import com.nuvio.app.core.ui.NuvioTokens
import com.nuvio.app.core.ui.DesktopBackdropVerticalBias
import com.nuvio.app.core.ui.StandardDesktopViewportAspectRatio
import com.nuvio.app.core.ui.FullscreenActionButton
import com.nuvio.app.core.ui.desktopPageHorizontalPaddingForWidth
import com.nuvio.app.core.ui.fullscreenActionHorizontalInsetForWidth
import com.nuvio.app.core.ui.expandingWideArtworkWidthDp
import com.nuvio.app.core.ui.isFullscreenActionSupported
import com.nuvio.app.core.ui.WideDesktopViewportAspectRatio
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.formatRuntimeForDisplay
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.detail_logo_content_description
import nuvio.composeapp.generated.resources.details_season_count
import nuvio.composeapp.generated.resources.hero_add_to_library
import nuvio.composeapp.generated.resources.hero_mark_unwatched
import nuvio.composeapp.generated.resources.playback_unavailable
import nuvio.composeapp.generated.resources.play_manually
import nuvio.composeapp.generated.resources.library_manage_lists
import nuvio.composeapp.generated.resources.random_episode_title
import nuvio.composeapp.generated.resources.shuffle_stop
import nuvio.composeapp.generated.resources.hero_mark_watched
import nuvio.composeapp.generated.resources.hero_remove_from_library
import nuvio.composeapp.generated.resources.rating_imdb
import nuvio.composeapp.generated.resources.source_imdb
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
fun DesktopDetailBackdrop(
    meta: MetaDetails,
    viewportHeight: Dp,
    heroTrailerSourceUrl: String?,
    heroTrailerSourceAudioUrl: String?,
    heroTrailerReady: Boolean,
    heroTrailerPlayWhenReady: Boolean,
    heroTrailerMuted: Boolean,
    heroGradientColor: Color? = null,
    blurBackdrop: Boolean = false,
    immersive: Boolean = false,
    onBackdropLoaded: (Painter) -> Unit = {},
    onHeroTrailerReady: () -> Unit,
    onHeroTrailerEnded: () -> Unit,
    onHeroTrailerError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val sideGradientColor = heroGradientColor ?: colorScheme.background
    val tvDetails = LocalDesktopTvMode.current?.enabled == true
    val opacity = NuvioTokens.Opacity
    val showTrailer = heroTrailerReady && (!tvDetails || heroTrailerPlayWhenReady)
    val trailerAlpha by animateFloatAsState(
        targetValue = if (showTrailer) 1f else 0f,
        animationSpec = tween(durationMillis = NuvioTokens.Motion.sheetEnterMillis),
        label = "desktop_detail_hero_trailer_alpha",
    )
    val gradientIntensity by animateFloatAsState(
        targetValue = if (showTrailer) 0.3f else 1f,
        animationSpec = tween(durationMillis = NuvioTokens.Motion.sheetEnterMillis),
        label = "desktop_detail_hero_gradient_intensity",
    )
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(sideGradientColor),
    ) {
        val aspectRatio = maxWidth.value / viewportHeight.value
        val useWideArtworkFrame = aspectRatio > StandardDesktopViewportAspectRatio
        val cropSideBackdrop = aspectRatio > WideDesktopViewportAspectRatio
        val backdropWidth = if (tvDetails) {
            if (immersive) maxWidth else maxWidth * (if (aspectRatio > 2.05f) 0.68f else 0.76f)
        } else if (useWideArtworkFrame) {
            expandingWideArtworkWidthDp(maxWidth.value, viewportHeight.value).dp
        } else {
            maxWidth
        }
        val backdropModifier = Modifier
            .align(Alignment.CenterEnd)
            .width(backdropWidth)
            .fillMaxHeight()
        val artworkModifier = if (blurBackdrop) backdropModifier.blur(30.dp) else backdropModifier
        val bottomSpreadStrength = ((21f / 9f - aspectRatio) / (5f / 9f)).coerceIn(0f, 1f)
        val baseSideFade = Brush.horizontalGradient(
            colorStops = arrayOf(
                0.00f to sideGradientColor,
                0.12f to sideGradientColor.copy(alpha = 0.98f * gradientIntensity),
                0.34f to sideGradientColor.copy(alpha = (if (immersive) 0.86f else opacity.overlayHeavy) * gradientIntensity),
                0.62f to sideGradientColor.copy(alpha = opacity.overlayLight * gradientIntensity),
                0.86f to sideGradientColor.copy(alpha = opacity.subtle * gradientIntensity),
                1.00f to Color.Transparent,
            ),
        )
        val imageUrl = meta.background ?: meta.poster
        if (imageUrl != null) {
            AsyncImage(
                model = imageUrl,
                contentDescription = meta.name,
                desktopAnimation = NuvioDesktopAnimation.Always,
                modifier = artworkModifier,
                alignment = BiasAlignment(0f, DesktopBackdropVerticalBias),
                contentScale = if (!tvDetails && useWideArtworkFrame && !cropSideBackdrop) ContentScale.Fit else ContentScale.Crop,
                desktopImageScaling = NuvioDesktopImageScaling.Disabled,
                onSuccess = { state -> onBackdropLoaded(state.painter) },
            )
        } else {
            DesktopStripePlaceholder(modifier = backdropModifier)
        }

        // Keep the paused surface until its fade-out finishes, without restarting playback.
        var lastTrailer by remember(meta.id) { mutableStateOf<Pair<String, String?>?>(null) }
        androidx.compose.runtime.LaunchedEffect(heroTrailerSourceUrl, heroTrailerSourceAudioUrl) {
            if (heroTrailerSourceUrl != null) lastTrailer = heroTrailerSourceUrl to heroTrailerSourceAudioUrl
        }
        val fading = tvDetails && heroTrailerSourceUrl == null && trailerAlpha > 0f
        val visibleSource = heroTrailerSourceUrl ?: lastTrailer?.first?.takeIf { fading }
        if (visibleSource != null) {
            HeroTrailerPlayerSurface(
                sourceUrl = visibleSource,
                sourceAudioUrl = if (fading) lastTrailer?.second else heroTrailerSourceAudioUrl,
                playWhenReady = heroTrailerPlayWhenReady,
                muted = fading || heroTrailerMuted,
                fillFrame = true,
                modifier = artworkModifier.graphicsLayer { alpha = trailerAlpha },
                onReady = onHeroTrailerReady,
                onEnded = onHeroTrailerEnded,
                onError = onHeroTrailerError,
            )
        }

        Box(
            modifier = backdropModifier
                .drawWithCache {
                    val bottomSpread = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.00f to sideGradientColor.copy(alpha = 0.12f * gradientIntensity * bottomSpreadStrength),
                            0.55f to sideGradientColor.copy(alpha = 0.12f * gradientIntensity * bottomSpreadStrength),
                            1.00f to Color.Transparent,
                        ),
                        center = Offset(0f, size.height * 1.15f),
                        radius = size.width * 0.72f,
                    )
                    onDrawBehind {
                        drawRect(baseSideFade)
                        if (bottomSpreadStrength > 0f) drawRect(bottomSpread)
                    }
                },
        )
    }
}

@Composable
fun DesktopDetailHero(
    meta: MetaDetails,
    inlineCredits: List<MetaCompany> = emptyList(),
    creditKind: String = "company",
    onDetailBack: (() -> Unit)? = null,
    onCompanyClick: ((MetaCompany, String) -> Unit)? = null,
    viewportHeight: Dp,
    focusPrimaryOnEntry: Boolean,
    onActionFocused: () -> Unit,
    showOverallRatings: Boolean,
    isMdbListActive: Boolean,
    playButtonLabel: String,
    isPrimaryPlayEnabled: Boolean,
    isSaved: Boolean,
    isWatched: Boolean,
    onHeightChanged: (Int) -> Unit,
    heroTrailerSourceUrl: String?,
    heroTrailerReady: Boolean,
    heroTrailerMuted: Boolean,
    onHeroTrailerMuteToggle: () -> Unit,
    onPlayClick: () -> Unit,
    onPlayLongClick: (() -> Unit)?,
    onShuffleClick: (() -> Unit)?,
    shuffleEnabled: Boolean,
    onWatchedClick: () -> Unit,
    onSaveClick: () -> Unit,
    onSaveLongClick: (() -> Unit)?,
    stretchPx: () -> Float = { 0f },
    tvListState: LazyListState? = null,
    onGaps: (() -> Unit)? = null,
    playProgress: Float? = null,
) {
    val colorScheme = MaterialTheme.colorScheme
    val space = NuvioTokens.Space
    val trailerAlpha by animateFloatAsState(
        targetValue = if (heroTrailerReady) 1f else 0f,
        animationSpec = tween(durationMillis = NuvioTokens.Motion.sheetEnterMillis),
        label = "desktop_detail_hero_controls_alpha",
    )
    var logoLoaded by remember(meta.id, meta.logo) { mutableStateOf(false) }
    val logoUrl = meta.logo?.takeIf { it.isNotBlank() }
    val tvDetails = LocalDesktopTvMode.current?.enabled == true

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val stretch = stretchPx().coerceAtLeast(0f).roundToInt()
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height + stretch) { placeable.place(0, stretch) }
            }
            .heightIn(min = if (tvDetails) (viewportHeight * 0.42f).coerceIn(212.dp, 288.dp) else 660.dp)
            .onSizeChanged { onHeightChanged(it.height) },
    ) {
        val actionHorizontalInset = fullscreenActionHorizontalInsetForWidth(maxWidth.value)
        val pageHorizontalPadding = desktopPageHorizontalPaddingForWidth(maxWidth.value)

        Column(
            modifier = Modifier
                .align(if (tvDetails) Alignment.TopStart else Alignment.BottomStart)
                .widthIn(max = if (tvDetails) (maxWidth * .50f).coerceIn(410.dp, 620.dp) else 760.dp)
                .padding(
                    start = pageHorizontalPadding,
                    end = space.s32,
                    top = if (tvDetails) 12.dp else 0.dp,
                    bottom = if (!tvDetails) space.s40 else if (viewportHeight < 540.dp) 16.dp else 26.dp,
                ),
        ) {
            if (tvDetails && onDetailBack != null) {
                com.nuvio.app.features.cinema.CinemaReturn(onDetailBack, "details_back")
                Spacer(Modifier.height(6.dp))
            }
            Box(contentAlignment = Alignment.CenterStart) {
                if (logoUrl != null) {
                    AsyncImage(
                        model = logoUrl,
                        contentDescription = stringResource(Res.string.detail_logo_content_description, meta.name),
                        modifier = Modifier
                            .widthIn(max = if (tvDetails) 350.dp else 560.dp)
                            .height(if (tvDetails) (viewportHeight * .08f).coerceIn(40.dp, 60.dp) else 120.dp),
                        alignment = Alignment.CenterStart,
                        contentScale = ContentScale.Fit,
                        onLoading = { logoLoaded = false },
                        onSuccess = { logoLoaded = true },
                        onError = { logoLoaded = false },
                    )
                }
                if (!logoLoaded) {
                    Text(
                        text = meta.name,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = if (!tvDetails) NuvioTokens.Type.displayMd else if (viewportHeight < 540.dp) 26.sp else 32.sp,
                            lineHeight = if (!tvDetails) NuvioTokens.LineHeight.displayMd else if (viewportHeight < 540.dp) 30.sp else 36.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = NuvioTokens.LetterSpacing.none,
                        ),
                        color = colorScheme.onBackground,
                        maxLines = if (tvDetails) 2 else 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.height(if (tvDetails) 8.dp else space.s20))
            DesktopHeroMetaRow(meta, showOverallRatings && !isMdbListActive, inlineCredits, creditKind, onCompanyClick)
            com.nuvio.app.features.cinema.MovieCompletionSeal(meta)
            if (isMdbListActive && meta.externalRatings.isNotEmpty()) {
                Spacer(modifier = Modifier.height(if (tvDetails) 8.dp else space.s12))
                DetailRatingsRow(
                    ratings = meta.externalRatings,
                    modifier = Modifier.widthIn(max = 520.dp),
                )
            }
            if (!tvDetails && meta.genres.isNotEmpty()) {
                Spacer(modifier = Modifier.height(if (tvDetails) 6.dp else space.s12))
                Text(
                    text = meta.genres.take(4).joinToString(" \u2022 "),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = NuvioTokens.Type.bodyMd,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = NuvioTokens.LetterSpacing.none,
                    ),
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            meta.description?.trim()?.takeIf { it.isNotBlank() && !it.equals(meta.name.trim(), ignoreCase = true) }?.let { synopsis ->
                Spacer(modifier = Modifier.height(if (tvDetails) 10.dp else space.s16))
                ExpandableDescription(
                    text = synopsis,
                    collapsedMaxLines = if (!tvDetails) 4 else if (viewportHeight < 540.dp) 2 else 3,
                    style = if (tvDetails) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge.copy(
                        fontSize = NuvioTokens.Type.bodyLg,
                        lineHeight = NuvioTokens.LineHeight.bodyLg,
                        letterSpacing = NuvioTokens.LetterSpacing.none,
                    ),
                    color = if (tvDetails) Color.White.copy(alpha = .90f) else colorScheme.onSurface,
                )
            }
            Spacer(modifier = Modifier.height(if (!tvDetails) space.s28 else if (viewportHeight < 540.dp) 12.dp else 18.dp))
            val shuffleAction = onShuffleClick?.let { onClick ->
                DetailSecondaryAction(
                    label = stringResource(if (shuffleEnabled) Res.string.shuffle_stop else Res.string.random_episode_title),
                    icon = Icons.Default.Shuffle,
                    isActive = shuffleEnabled,
                    onClick = onClick,
                )
            }
            val saveAction = DetailSecondaryAction(
                label = stringResource(if (isSaved) Res.string.hero_remove_from_library else Res.string.hero_add_to_library),
                icon = if (isSaved) Icons.Default.Check else Icons.Default.Add,
                isActive = isSaved,
                onClick = onSaveClick,
                onLongClick = onSaveLongClick,
            )
            val pinned = shuffleAction?.takeIf { shuffleEnabled } ?: saveAction.takeIf { tvDetails }
            DetailActionButtons(
                modifier = Modifier.widthIn(max = if (tvDetails) 350.dp else 520.dp),
                playLabel = if (isPrimaryPlayEnabled) playButtonLabel else stringResource(Res.string.playback_unavailable),
                playEnabled = isPrimaryPlayEnabled,
                pinnedAction = pinned,
                playProgress = playProgress.takeIf { tvDetails },
                secondaryActions = buildList {
                    if (tvDetails && onPlayLongClick != null) add(DetailSecondaryAction(
                        label = stringResource(Res.string.play_manually),
                        icon = Icons.Default.PlayArrow,
                        onClick = onPlayLongClick,
                    ))
                    if (!shuffleEnabled) shuffleAction?.let(::add)
                    if (onGaps != null) add(DetailSecondaryAction(
                        label = com.nuvio.app.htpcText("Trechos sem registro", "Unrecorded segments"), icon = Icons.Default.History, onClick = onGaps,
                    ))
                    add(DetailSecondaryAction(
                        label = if (isWatched) {
                            stringResource(Res.string.hero_mark_unwatched)
                        } else {
                            stringResource(Res.string.hero_mark_watched)
                        },
                        icon = if (isWatched) {
                            Icons.Default.CheckCircle
                        } else {
                            Icons.Default.CheckCircleOutline
                        },
                        isActive = isWatched,
                        onClick = onWatchedClick,
                    ))
                    if (pinned !== saveAction) add(saveAction)
                    if (tvDetails && onSaveLongClick != null) add(DetailSecondaryAction(
                        label = stringResource(Res.string.library_manage_lists),
                        icon = Icons.Default.Add,
                        onClick = onSaveLongClick,
                    ))
                },
                isTablet = true,
                onPlayClick = onPlayClick,
                onPlayLongClick = onPlayLongClick,
                focusPrimaryOnEntry = focusPrimaryOnEntry,
                onActionFocused = {
                    if (tvListState?.canScrollBackward == true) tvListState.requestScrollToItem(0)
                    onActionFocused()
                },
            )
            LocalCinemaDetail.current?.let { cinema ->
                Spacer(Modifier.height(12.dp))
                CinemaDetailLink(cinema, compact = true)
            }
        }

        if (heroTrailerSourceUrl != null) {
            Surface(
                onClick = onHeroTrailerMuteToggle,
                enabled = heroTrailerReady,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(
                        top = space.s32,
                        end = actionHorizontalInset + if (isFullscreenActionSupported) 60.dp else 0.dp,
                    )
                    .size(48.dp)
                    .graphicsLayer { alpha = trailerAlpha },
                shape = CircleShape,
                color = colorScheme.surfaceVariant.copy(alpha = 0.82f),
                contentColor = colorScheme.onSurface,
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (heroTrailerMuted) {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        if (isFullscreenActionSupported) {
            FullscreenActionButton(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(0, -stretchPx().coerceAtLeast(0f).roundToInt()) }
                    .statusBarsPadding()
                    .padding(top = space.s32, end = actionHorizontalInset),
                buttonSize = 48.dp,
                iconSize = 24.dp,
                containerColor = colorScheme.surfaceVariant.copy(alpha = 0.82f),
                contentColor = colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun DesktopHeroMetaRow(
    meta: MetaDetails,
    showOverallRatings: Boolean,
    inlineCredits: List<MetaCompany>,
    creditKind: String,
    onCompanyClick: ((MetaCompany, String) -> Unit)?,
) {
    val colorScheme = MaterialTheme.colorScheme
    val space = NuvioTokens.Space
    val opacity = NuvioTokens.Opacity
    val seasonCount = remember(meta.videos) { meta.videos.mapNotNull { it.season }.filter { it > 0 }.distinct().size }
    val seasonLabel = if (seasonCount > 0) pluralStringResource(Res.plurals.details_season_count, seasonCount, seasonCount) else null
    val metaItems = buildList {
        desktopYearLabel(meta)?.let(::add)
        seasonLabel?.let(::add)
        formatRuntimeForDisplay(meta.runtime)?.let(::add)
    }
    val validImdbRating = meta.imdbRating
        ?.takeIf { raw -> raw.toDoubleOrNull()?.let { it > 0.0 } == true }
    val ratingMedia = remember(meta) { meta.ratingReference() }
    val ratingState by rememberRatingState(ratingMedia)
    if (LocalDesktopTvMode.current?.enabled == true) {
        val info = remember(meta, showOverallRatings) {
            TvHeroInfo(meta.toMetaPreview().copy(
                runtime = meta.runtime,
                ageRating = meta.ageRating,
                imdbRating = meta.imdbRating.takeIf { showOverallRatings },
            ))
        }
        val year = desktopYearLabel(meta)
        if (year != null || inlineCredits.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                val style = MaterialTheme.typography.labelLarge
                val tint = Color.White.copy(alpha = .88f)
                if (year != null) Text(year, style = style, color = tint)
                inlineCredits.forEachIndexed { index, credit ->
                    if (year != null || index > 0) Text("·", style = style, color = tint)
                    val link = if (onCompanyClick != null && credit.tmdbId != null) {
                        Modifier.nuvioFocusBorder(RoundedCornerShape(4.dp))
                            .clickable { onCompanyClick(credit, creditKind) }
                    } else Modifier
                    Text(credit.name, modifier = link, style = style, color = tint, maxLines = 1)
                }
            }
            Spacer(Modifier.height(4.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f, fill = false)) { TvHeroFacts(info, seasonLabel) }
            if (ratingState.isAvailable) DetailRating(media = ratingMedia, title = meta.name, state = ratingState)
        }
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space.s16),
    ) {
        metaItems.forEach { item ->
            Text(
                text = item,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = NuvioTokens.Type.bodyLg,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = NuvioTokens.LetterSpacing.none,
                ),
                color = colorScheme.onBackground,
                maxLines = 1,
            )
        }
        meta.ageRating?.takeIf { it.isNotBlank() }?.let { rating ->
            Box(
                modifier = Modifier
                    .border(
                        NuvioTokens.Border.thin,
                        colorScheme.onBackground.copy(alpha = opacity.overlayLight),
                        RoundedCornerShape(NuvioTokens.Radius.sm),
                    )
                    .padding(horizontal = space.s8, vertical = space.s2),
            ) {
                Text(
                    text = rating,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = NuvioTokens.Type.bodySm,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = NuvioTokens.LetterSpacing.none,
                    ),
                    color = colorScheme.onSurfaceVariant,
                )
            }
        }
        if (validImdbRating != null && showOverallRatings) {
            val imdbTextStyle = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.sp,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ImdbRatingSourceLabel(
                    storeTextStyle = imdbTextStyle,
                    storeTextColor = ImdbYellow,
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = validImdbRating,
                    style = imdbTextStyle,
                    color = ImdbYellow,
                )
            }
        }
        if (ratingState.isAvailable) {
            DetailRating(
                media = ratingMedia,
                title = meta.name,
                state = ratingState,
            )
        }
    }
}
