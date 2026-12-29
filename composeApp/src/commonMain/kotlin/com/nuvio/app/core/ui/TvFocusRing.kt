package com.nuvio.app.core.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.FocusTargetModifierNode
import androidx.compose.ui.focus.Focusability
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.focus.getFocusedRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.nuvio.app.controller.ControllerFocusEngine
import com.nuvio.app.controller.rememberIsControllerNavigationActive
import com.nuvio.app.LocalDesktopTvMode

// A shaped control can take over the focus drawing from its enclosing options panel.
internal val LocalTvFocusRingOwner = compositionLocalOf<MutableState<Any?>?> { null }

@Composable
internal fun Modifier.tvOwnedFocusRing(shape: Shape): Modifier {
    if (LocalDesktopTvMode.current?.enabled != true) return this
    val owner = LocalTvFocusRingOwner.current
    val manager = androidx.compose.ui.platform.LocalFocusManager.current
    val mayShow = TvPad.popup?.let { it === manager } ?: true
    val expanded by ControllerFocusEngine.isNavigationZoneExpanded.collectAsState()
    val navigating = rememberIsControllerNavigationActive()
    var focused by remember { mutableStateOf(false) }
    val key = remember { Any() }
    fun release() {
        if (owner != null && owner.value === key) owner.value = null
    }
    DisposableEffect(owner) {
        onDispose { release() }
    }
    return onFocusChanged {
        focused = it.isFocused
        if (it.isFocused) owner?.value = key else release()
    }.then(
        if (navigating && mayShow && !expanded) Modifier.tvDirectionalFocus(shape, focused)
        else Modifier,
    )
}

// Observe the actual child focus, including chips, custom switches and text fields.
// Recompute relative bounds during drawing so the outline travels with the lazy list.
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.tvOptionsFocusRing(list: LazyListState? = null): Modifier {
    val expanded by ControllerFocusEngine.isNavigationZoneExpanded.collectAsState()
    val hidden = TvPad.popup?.let { it !== androidx.compose.ui.platform.LocalFocusManager.current } == true
    val navigating = rememberIsControllerNavigationActive()
    val revision = remember { mutableIntStateOf(0) }
    val tint = if (LocalDesktopTvMode.current?.enabled == true) Color.White else MaterialTheme.nuvio.colors.accent
    return then(OptionsRing(tint, list, !navigating || expanded || hidden, revision, LocalTvFocusRingOwner.current))
        .onFocusEvent { revision.intValue++ }
}

private data class OptionsRing(
    val tint: Color,
    val list: LazyListState?,
    val hidden: Boolean,
    val revision: IntState,
    val owner: State<Any?>?,
) :
    ModifierNodeElement<OptionsRingNode>() {
    override fun create() = OptionsRingNode(this)
    override fun update(node: OptionsRingNode) { node.style = this }
    override fun InspectorInfo.inspectableProperties() { name = "tvOptionsFocusRing" }
}

private class OptionsRingNode(var style: OptionsRing) : DelegatingNode(), DrawModifierNode {
    private val group = delegate(FocusTargetModifierNode(Focusability.Never))

    override fun ContentDrawScope.draw() {
        drawContent()
        style.revision.intValue
        if (style.hidden || style.owner?.value != null || !group.focusState.hasFocus) return
        // Observe placements even when only the list's inner layer scrolls.
        style.list?.layoutInfo
        val bounds = group.getFocusedRect() ?: return
        if (bounds.isEmpty || bounds.bottom <= 0 || bounds.top >= size.height) return
        val tint = style.tint
        val stroke = 2.dp.toPx()
        val inset = 3.dp.toPx()
        val width = bounds.width - inset * 2
        val height = bounds.height - inset * 2
        if (width <= 0 || height <= 0) return
        val radius = CornerRadius(minOf(15.dp.toPx(), height / 2))
        val origin = bounds.topLeft + Offset(inset, inset)
        val area = Size(width, height)
        clipRect {
            drawRoundRect(tint.copy(alpha = .08f), origin, area, radius)
            drawRoundRect(Color.Black.copy(alpha = .86f), origin, area, radius, style = Stroke(5.dp.toPx()))
            drawRoundRect(tint, origin, area, radius, style = Stroke(stroke))
        }
    }
}
