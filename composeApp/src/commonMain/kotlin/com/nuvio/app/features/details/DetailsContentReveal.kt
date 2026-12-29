package com.nuvio.app.features.details

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.nuvio.app.supportsPosterNavigationMotion

@Composable
internal fun Modifier.detailsContentReveal(enabled: Boolean): Modifier {
    val tv = com.nuvio.app.LocalDesktopTvMode.current?.enabled == true
    if ((!tv && (!supportsPosterNavigationMotion || !enabled)) || com.nuvio.app.LocalApexVisuals.current.reduceMotion) return this
    val opacity = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (!tv) withFrameNanos { }
        opacity.animateTo(1f, tween(if (tv) 170 else 350, easing = CubicBezierEasing(0.5f, 0f, 0.14f, 1f)))
    }
    return graphicsLayer {
        alpha = opacity.value
    }
}
