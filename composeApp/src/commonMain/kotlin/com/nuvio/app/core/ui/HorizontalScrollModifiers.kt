package com.nuvio.app.core.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.offset
import com.nuvio.app.LocalDesktopTvMode
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal val TvFocusGutter = 8.dp

// Allow a 3dp offset, half of the 5dp shadow stroke and the animated lift.
// Expand the scroll viewport and return the same space inside it, including wrap-content rows.
@Composable
internal fun Modifier.tvFocusScroll(state: ScrollState): Modifier {
    if (LocalDesktopTvMode.current?.enabled != true) return horizontalScroll(state)
    return layout { measurable, constraints ->
        val margin = TvFocusGutter.roundToPx()
        val child = measurable.measure(constraints.offset(horizontal = 2 * margin))
        layout((child.width - 2 * margin).coerceAtLeast(0), child.height) {
            child.place(-margin, 0)
        }
    }.horizontalScroll(state).padding(horizontal = TvFocusGutter)
}

private val NoPadding = PaddingValues()

/**
 * Keeps the initial horizontal inset while allowing a horizontal scroller's
 * content to move through that inset once scrolling starts.
 */
fun Modifier.nuvioHorizontalScrollBleed(horizontalPadding: Dp): Modifier =
    nuvioHorizontalScrollBleed(PaddingValues(horizontal = horizontalPadding.coerceAtLeast(0.dp)))

fun Modifier.nuvioHorizontalScrollBleed(padding: PaddingValues): Modifier {
    if (padding == NoPadding) return this

    return layout { measurable, constraints ->
        val leftPx = padding.calculateLeftPadding(layoutDirection).roundToPx()
        val rightPx = padding.calculateRightPadding(layoutDirection).roundToPx()
        if (!constraints.hasBoundedWidth || leftPx + rightPx == 0) {
            val placeable = measurable.measure(constraints)
            return@layout layout(placeable.width, placeable.height) {
                placeable.place(0, 0)
            }
        }

        val visibleWidth = constraints.maxWidth
        val expandedWidth = visibleWidth + leftPx + rightPx
        val expandedConstraints = Constraints(
            minWidth = expandedWidth,
            maxWidth = expandedWidth,
            minHeight = constraints.minHeight,
            maxHeight = constraints.maxHeight,
        )
        val placeable = measurable.measure(expandedConstraints)

        layout(visibleWidth, placeable.height) {
            placeable.place(-leftPx, 0)
        }
    }
}
