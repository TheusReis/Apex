package com.nuvio.app.core.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.nuvio.app.LocalApexVisuals

// The visual lift never changes the bounds used for directional search or scrolling.
// In a clipped container the ring stays in the row's own padding.
@Composable
internal fun Modifier.tvDirectionalFocus(shape: Shape, focused: Boolean, inside: Boolean = false): Modifier {
    val lift = if (inside || LocalApexVisuals.current.reduceMotion) null else
        animateFloatAsState(if (focused) 1f else 0f, tween(if (focused) 125 else 90), label = "tv_button_lift")
    return zIndex(if (focused) 1f else 0f).drawWithContent {
        val progress = lift?.value ?: 0f
        if ((!focused && progress == 0f) || size.minDimension <= 8.dp.toPx()) {
            drawContent()
            return@drawWithContent
        }
        // Cap growth at 1.5 dp per side, even for long labels and wide cards.
        val zoom = 1f + progress * minOf(.05f, 3.dp.toPx() / size.maxDimension)
        scale(zoom, zoom) {
            this@drawWithContent.drawContent()
            if (focused) {
                val inset = (if (inside) 3.dp else (-3).dp).toPx()
                val area = Size(size.width - inset * 2, size.height - inset * 2)
                val outline = shape.createOutline(area, layoutDirection, this)
                translate(inset, inset) {
                    drawOutline(outline, Color.Black.copy(alpha = .86f), style = Stroke(5.dp.toPx()))
                    drawOutline(outline, Color.White, style = Stroke(2.dp.toPx()))
                }
            }
        }
    }
}
