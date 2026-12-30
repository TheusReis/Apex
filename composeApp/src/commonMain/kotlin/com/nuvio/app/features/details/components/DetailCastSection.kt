package com.nuvio.app.features.details.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.semantics.semantics
import com.nuvio.app.LocalDesktopTvMode
import com.nuvio.app.core.ui.tvFocusGroup
import com.nuvio.app.core.ui.tvFocusAboveHints
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.NuvioAsyncImage as AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.nuvio.app.core.ui.NuvioCardDepthSurface
import com.nuvio.app.core.ui.nuvioFocusBorder
import com.nuvio.app.core.ui.nuvioHorizontalScrollBleed
import com.nuvio.app.core.ui.nuvioCardDepth
import com.nuvio.app.core.ui.nuvioDesktopDragScroll
import com.nuvio.app.features.details.MetaPerson
import com.nuvio.app.features.details.castAvatarSharedTransitionKey
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
@OptIn(ExperimentalSharedTransitionApi::class)
fun DetailCastSection(
    cast: List<MetaPerson>,
    modifier: Modifier = Modifier,
    showHeader: Boolean = true,
    horizontalScrollPadding: Dp = 0.dp,
    onCastClick: ((MetaPerson, String?) -> Unit)? = null,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
    if (cast.isEmpty()) return

    DetailSection(
        title = stringResource(Res.string.settings_meta_cast),
        modifier = modifier,
        showHeader = showHeader,
    ) {
        BoxWithConstraints {
            val sizing = castSectionSizing(maxWidth.value)
            val rowState = rememberLazyListState()
            val tvMode = LocalDesktopTvMode.current?.enabled == true
            val firstActor = remember { FocusRequester() }
            val entry = if (tvMode) Modifier.focusProperties {
                onEnter = {
                    if (requestedFocusDirection == FocusDirection.Down && rowState.firstVisibleItemIndex == 0) {
                        runCatching { firstActor.requestFocus() }
                    }
                }
            } else Modifier

            LazyRow(
                state = rowState,
                modifier = entry
                    .tvFocusGroup(horizontal = true)
                    .nuvioHorizontalScrollBleed(horizontalScrollPadding)
                    .fillMaxWidth()
                    .nuvioDesktopDragScroll(rowState),
                contentPadding = PaddingValues(horizontal = horizontalScrollPadding),
                horizontalArrangement = Arrangement.spacedBy(sizing.avatarGap),
            ) {
                itemsIndexed(
                    items = cast,
                    key = { index, person -> "${person.name}-${person.role.orEmpty()}-${person.photo.orEmpty()}-$index" },
                ) { index, person ->
                    val sharedTransitionKey = person.tmdbId
                        ?.takeIf { it > 0 }
                        ?.let { castAvatarSharedTransitionKey(it, occurrenceIndex = index) }
                    CastItem(
                        person = person,
                        modifier = if (tvMode && index == 0) Modifier.focusRequester(firstActor) else Modifier,
                        sharedTransitionKey = sharedTransitionKey,
                        sizing = sizing,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        onClick = if (onCastClick != null && person.tmdbId != null && person.tmdbId > 0) {
                            { onCastClick(person, sharedTransitionKey) }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalSharedTransitionApi::class)
private fun CastItem(
    person: MetaPerson,
    modifier: Modifier = Modifier,
    sharedTransitionKey: String? = null,
    sizing: CastSectionSizing,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    onClick: (() -> Unit)? = null,
) {
    val avatarCacheKey = sharedTransitionKey
    val platformContext = LocalPlatformContext.current
    val avatarRequest = if (!person.photo.isNullOrBlank() && !avatarCacheKey.isNullOrBlank()) {
        remember(platformContext, person.photo, avatarCacheKey) {
            ImageRequest.Builder(platformContext)
                .data(person.photo)
                .memoryCacheKey(avatarCacheKey)
                .placeholderMemoryCacheKey(avatarCacheKey)
                .diskCacheKey(person.photo)
                .build()
        }
    } else {
        null
    }

    val avatarSharedElementModifier = if (
        sharedTransitionScope != null &&
            animatedVisibilityScope != null &&
            !sharedTransitionKey.isNullOrBlank()
    ) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                sharedContentState = rememberSharedContentState(
                    key = sharedTransitionKey,
                ),
                animatedVisibilityScope = animatedVisibilityScope,
            )
        }
    } else {
        Modifier
    }
    val clickInteractionSource = remember { MutableInteractionSource() }
    val focused by clickInteractionSource.collectIsFocusedAsState()
    val tvMode = LocalDesktopTvMode.current?.enabled == true
    val labelShadow = if (tvMode) Shadow(Color.Black, Offset(0f, 1f), blurRadius = 5f) else null

    Column(
        modifier = modifier
            .width(sizing.itemWidth)
            .tvFocusAboveHints()
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = clickInteractionSource,
                        indication = null,
                        onClick = onClick,
                    )
                } else if (LocalDesktopTvMode.current?.enabled == true) {
                    // An addon may supply an actor without a TMDB page. Keep them browsable.
                    Modifier.semantics(mergeDescendants = true) {}
                        .focusable(interactionSource = clickInteractionSource)
                } else {
                    Modifier
                },
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (tvMode) 3.dp else 8.dp),
    ) {
        Box(
            modifier = Modifier
                .then(avatarSharedElementModifier)
                .size(sizing.avatarSize)
                .nuvioFocusBorder(CircleShape, focused)
                .clip(CircleShape)
                .background(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = CircleShape,
                )
                .nuvioCardDepth(
                    shape = CircleShape,
                    surface = NuvioCardDepthSurface.Cast,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (person.photo != null) {
                AsyncImage(
                    model = avatarRequest ?: person.photo,
                    contentDescription = person.name,
                    modifier = Modifier.matchParentSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Text(
                    text = person.name.initials(),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Text(
            text = person.name,
            modifier = Modifier.fillMaxWidth().padding(top = if (tvMode) 5.dp else 0.dp),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = sizing.nameLabelSize,
                shadow = labelShadow,
            ),
            color = if (tvMode) Color.White else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (tvMode) FontWeight.SemiBold else null,
            textAlign = TextAlign.Center,
            maxLines = if (tvMode || focused) 2 else 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!person.role.isNullOrBlank()) {
            Text(
                text = person.role,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = sizing.subLabelSize,
                    shadow = labelShadow,
                ),
                color = if (tvMode) Color(0xFFE1E1E4) else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = if (tvMode) 2 else 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private data class CastSectionSizing(
    val avatarSize: androidx.compose.ui.unit.Dp,
    val itemWidth: androidx.compose.ui.unit.Dp,
    val avatarGap: androidx.compose.ui.unit.Dp,
    val nameLabelSize: TextUnit,
    val subLabelSize: TextUnit,
)

private fun castSectionSizing(maxWidthDp: Float): CastSectionSizing =
    when {
        maxWidthDp >= 1200f -> CastSectionSizing(
            avatarSize = 100.dp,
            itemWidth = 152.dp,
            avatarGap = 12.dp,
            nameLabelSize = 16.sp,
            subLabelSize = 14.sp,
        )
        maxWidthDp >= 840f -> CastSectionSizing(
            avatarSize = 90.dp,
            itemWidth = 140.dp,
            avatarGap = 12.dp,
            nameLabelSize = 15.sp,
            subLabelSize = 13.sp,
        )
        maxWidthDp >= 600f -> CastSectionSizing(
            avatarSize = 85.dp,
            itemWidth = 98.dp,
            avatarGap = 16.dp,
            nameLabelSize = 14.sp,
            subLabelSize = 12.sp,
        )
        else -> CastSectionSizing(
            avatarSize = 80.dp,
            itemWidth = 92.dp,
            avatarGap = 16.dp,
            nameLabelSize = 14.sp,
            subLabelSize = 12.sp,
        )
    }

private fun String.initials(): String {
    val parts = trim().split(" ").filter { it.isNotBlank() }
    return when {
        parts.size >= 2 -> "${parts.first().first().uppercaseChar()}${parts.last().first().uppercaseChar()}"
        parts.size == 1 -> parts.first().take(2).uppercase()
        else -> ""
    }
}
