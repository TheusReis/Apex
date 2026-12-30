package com.apex.app.core.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import com.apex.app.features.cinema.VerifiedWatchBadge
import com.apex.app.features.cinema.movieTypes
import com.apex.app.features.home.MetaPreview
import com.apex.app.gapsFor
import com.apex.app.verifiedCinemaForActiveProfile
import apex.composeapp.generated.resources.Res
import apex.composeapp.generated.resources.episodes_cd_watched
import org.jetbrains.compose.resources.stringResource

@Composable
fun ApexWatchedBadge(
    modifier: Modifier = Modifier,
) {
    val tokens = MaterialTheme.apex
    val palette = MaterialTheme.themePalette
    Box(
        modifier = modifier
            .size(ApexTokens.Icon.md)
            .clip(tokens.shapes.avatar)
            .background(palette.accentBrush()),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = stringResource(Res.string.episodes_cd_watched),
            tint = palette.onSecondary,
            modifier = Modifier.size(ApexTokens.Icon.xs),
        )
    }
}

@Composable
fun ApexAnimatedWatchedBadge(
    isVisible: Boolean,
    modifier: Modifier = Modifier,
) {
    // Avoid allocating an AnimatedVisibility Transition on the 90%+ unwatched poster cards.
    val visibleState = remember { MutableTransitionState(initialState = isVisible) }
    visibleState.targetState = isVisible
    if (!visibleState.currentState && !visibleState.targetState) return
    AnimatedVisibility(
        visibleState = visibleState,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        ApexWatchedBadge()
    }
}

@Composable
fun BoxScope.ApexPosterWatchedOverlay(
    isWatched: Boolean,
    modifier: Modifier = Modifier,
    padding: Dp = ApexTokens.Space.s6,
    media: MetaPreview? = null,
) {
    val overlay = modifier.align(Alignment.TopEnd).padding(padding)
    val seal = if (media != null && media.type.lowercase() in movieTypes) {
        val state = verifiedCinemaForActiveProfile()
        val gaps = state?.gapsFor(media.id)
        if (gaps != null) {
            com.apex.app.GapBadge(gaps, overlay)
            return
        }
        state?.cinema?.films?.find(media.type, media.id)
    } else null
    if (seal != null) {
        VerifiedWatchBadge(overlay, seal.date)
        return
    }
    ApexAnimatedWatchedBadge(
        isVisible = isWatched,
        modifier = overlay,
    )
}
