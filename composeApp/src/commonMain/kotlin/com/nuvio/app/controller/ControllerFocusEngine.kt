/*
 * Ported from NuvioDeck (https://github.com/kllakm/NuvioDeck), GPLv3.
 * Spatial focus engine and controller hint UI for 10-foot navigation.
 */
package com.nuvio.app.controller

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import com.nuvio.app.core.ui.themePalette
import com.nuvio.app.core.ui.focusRingBrush
import com.nuvio.app.core.ui.tvDirectionalFocus
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.nuvio.app.controller.audio.ControllerSoundPlayer
import com.nuvio.app.core.ui.LocalScreenActive
import com.nuvio.app.core.ui.nuvio
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

internal val LocalIsControllerNavigationActive = compositionLocalOf<Boolean?> { null }

@Composable
internal fun rememberIsControllerNavigationActive(): Boolean {
    LocalIsControllerNavigationActive.current?.let { return it }
    val active by ControllerManager.isNavigationActive.collectAsState()
    return active
}

enum class ControllerFocusZone {
    Navigation,
    Content,
    Overlay,
}

data class ControllerFocusNodeSnapshot(
    val id: String,
    val zone: ControllerFocusZone,
    val groupKey: String?,
    val selectLabel: String,
    val secondaryActionLabel: String?,
    val tertiaryActionLabel: String?,
    val hasSecondaryAction: Boolean,
    val hasTertiaryAction: Boolean,
    val isTextInput: Boolean = false,
)

internal class ControllerFocusNode(
    val id: String,
    var zone: ControllerFocusZone,
    var groupKey: String?,
    boundsInRoot: Rect = Rect.Zero,
    unclippedBoundsInRoot: Rect = Rect.Zero,
    var enabled: Boolean = true,
    var isDefaultFocus: Boolean = false,
    var isTextInput: Boolean = false,
    var selectLabel: String = "Select",
    var secondaryActionLabel: String? = null,
    var tertiaryActionLabel: String? = null,
    var onSelect: () -> Unit = {},
    var onSecondaryAction: (() -> Unit)? = null,
    var onTertiaryAction: (() -> Unit)? = null,
    var onAnalogMotion: ((Float, Float) -> Unit)? = null,
    var onFocused: (() -> Unit)? = null,
    var onFocusedWithOption: ((allowVerticalScroll: Boolean) -> Unit)? = null,
    var onMoveUp: (() -> Boolean)? = null,
    var onMoveDown: (() -> Boolean)? = null,
    var onMoveLeft: (() -> Boolean)? = null,
    var onMoveRight: (() -> Boolean)? = null,
    var rowLazyListState: LazyListState? = null,
    var rowItemIndex: Int = -1,
    var rowTotalCount: Int = 0,
    var coroutineScope: CoroutineScope? = null,
) {
    private var cachedBoundsInRoot: Rect = boundsInRoot
    private var cachedUnclippedBoundsInRoot: Rect = unclippedBoundsInRoot
    var layoutCoordinates: LayoutCoordinates? = null

    var boundsInRoot: Rect
        get() = layoutCoordinates?.takeIf { it.isAttached }?.let { coords ->
            runCatching { coords.boundsInRoot() }.getOrNull()
        } ?: cachedBoundsInRoot
        set(value) {
            cachedBoundsInRoot = value
        }

    var unclippedBoundsInRoot: Rect
        get() = layoutCoordinates?.takeIf { it.isAttached }?.let { coords ->
            runCatching {
                val pos = coords.positionInRoot()
                Rect(pos.x, pos.y, pos.x + coords.size.width, pos.y + coords.size.height)
            }.getOrNull()
        } ?: cachedUnclippedBoundsInRoot
        set(value) {
            cachedUnclippedBoundsInRoot = value
        }

    val isVisibleAndValid: Boolean
        get() = enabled && (
            (boundsInRoot.height > 2f && (
                boundsInRoot.width > 2f ||
                (rowLazyListState != null && unclippedBoundsInRoot.width > 2f && boundsInRoot.width >= 0f)
            )) ||
            (zone == ControllerFocusZone.Navigation && unclippedBoundsInRoot.height > 2f && unclippedBoundsInRoot.width > 2f)
        )

    fun toSnapshot(): ControllerFocusNodeSnapshot = ControllerFocusNodeSnapshot(
        id = id,
        zone = zone,
        groupKey = groupKey,
        selectLabel = selectLabel,
        secondaryActionLabel = secondaryActionLabel,
        tertiaryActionLabel = tertiaryActionLabel,
        hasSecondaryAction = onSecondaryAction != null,
        hasTertiaryAction = onTertiaryAction != null,
        isTextInput = isTextInput,
    )
}

data class ControllerGlobalHandlers(
    val onBack: (() -> Boolean)? = null,
    val onBumperLeft: (() -> Boolean)? = null,
    val onBumperRight: (() -> Boolean)? = null,
    val onTriggerLeft: (() -> Boolean)? = null,
    val onTriggerRight: (() -> Boolean)? = null,
    val onActionX: (() -> Boolean)? = null,
    val onActionY: (() -> Boolean)? = null,
    val onViewButton: (() -> Boolean)? = null,
    val onMenuButton: (() -> Boolean)? = null,
    val onEnterNavigationZone: (() -> Unit)? = null,
    val onExitNavigationZone: (() -> Unit)? = null,
    val onSelect: (() -> Boolean)? = null,
    val onRightStick: (() -> Boolean)? = null,
)

val LocalControllerVerticalListState = compositionLocalOf<LazyListState?> { null }
val LocalControllerVerticalScrollState = compositionLocalOf<ScrollState?> { null }
val LocalControllerRowLazyListState = compositionLocalOf<LazyListState?> { null }
val LocalControllerGroupKey = compositionLocalOf<String?> { null }
val LocalControllerFocusZone = compositionLocalOf { ControllerFocusZone.Content }

@Composable
fun ProvideControllerRowLazyListState(
    state: LazyListState,
    content: @Composable () -> Unit,
) {
    androidx.compose.runtime.CompositionLocalProvider(
        LocalControllerRowLazyListState provides state,
        content = content,
    )
}

object ControllerFocusEngine {
    private val nodes = LinkedHashMap<String, ControllerFocusNode>()

    private val _focusedNodeId = MutableStateFlow<String?>(null)
    val focusedNodeId: StateFlow<String?> = _focusedNodeId.asStateFlow()

    private val _focusedNodeSnapshot = MutableStateFlow<ControllerFocusNodeSnapshot?>(null)
    val focusedNodeSnapshot: StateFlow<ControllerFocusNodeSnapshot?> = _focusedNodeSnapshot.asStateFlow()

    private val _isNavigationZoneExpanded = MutableStateFlow(false)
    val isNavigationZoneExpanded: StateFlow<Boolean> = _isNavigationZoneExpanded.asStateFlow()

    private val _isTopBarVisibleByScroll = MutableStateFlow(true)
    val isTopBarVisibleByScroll: StateFlow<Boolean> = _isTopBarVisibleByScroll.asStateFlow()

    var isHomeTabActive: Boolean = true

    /**
     * True on routes that are not instrumented with [controllerFocusable] (details, streams, player,
     * settings leaves). Keyboard and D-pad navigation is then handled by the Compose focus bridge in
     * PlatformKeyboardNavigationHost instead of the spatial engine, which would otherwise move its
     * ring across off-screen poster nodes.
     */
    var deferNavigationToCompose: Boolean = false

    private val _routeGeneration = MutableStateFlow(0)
    /** Increments on every route/tab change; used to re-seed Compose focus for the new screen. */
    val routeGeneration: StateFlow<Int> = _routeGeneration.asStateFlow()

    fun setTopBarVisibleByScroll(visible: Boolean) {
        _isTopBarVisibleByScroll.value = visible
    }

    val hasInteractiveContent: Boolean
        get() = nodes.values.any { it.zone == ControllerFocusZone.Content && it.isVisibleAndValid }

    private var lastFocusedByZone = mutableMapOf<ControllerFocusZone, String>()
    private var lastFocusedByGroup = mutableMapOf<String, String>()

    data class ControllerScrollableEntry(
        val lazyListState: LazyListState? = null,
        val scrollState: ScrollState? = null,
        val lazyGridState: LazyGridState? = null,
        val scope: CoroutineScope,
        val alignFocusedItemToStart: Boolean = false,
        /** Viewport bounds in root coordinates, tracked by [RegisterControllerVerticalScroll]. */
        var viewportTopInRoot: Float = Float.NaN,
        var viewportHeight: Float = 0f,
        var viewportLeftInRoot: Float = Float.NaN,
        var viewportWidth: Float = 0f,
    )

    private val registeredScrollables = mutableListOf<ControllerScrollableEntry>()
    private var activeCoroutineScope: CoroutineScope? = null
    private var activeVerticalScrollJob: Job? = null
    private var alignedShelfLayoutJob: Job? = null
    private val pendingShelfDirections = ArrayDeque<ControllerDirection>()
    private var activeHorizontalScrollJob: Job? = null
    private val SnappyEaseOut = CubicBezierEasing(0.16f, 1.0f, 0.3f, 1.0f)
    private var manualSidebarOpen = false
    private var lastNavigationDirection: ControllerDirection? = null

    private data class RouteFocusMemory(
        val focusedNodeId: String?,
        val lastFocusedByZone: Map<ControllerFocusZone, String>,
        val lastFocusedByGroup: Map<String, String>,
        val alignedShelfIndex: Int?,
    )

    private const val PENDING_RESTORE_POLL_MS = 40L
    private const val PENDING_RESTORE_TIMEOUT_MS = 1500L

    private val routeFocusHistory = mutableMapOf<String, RouteFocusMemory>()
    private var pendingRestoredNodeId: String? = null
    private var pendingRestoredAt = 0L
    private var pendingRestoreFallbackJob: Job? = null
    private var isInternalCleanupFocus: Boolean = false

    private val handlerStack = mutableListOf<Pair<String, ControllerGlobalHandlers>>()
    private var customPlayerEventHandler: ((ControllerEvent) -> Boolean)? = null

    internal fun registerPlayerEventHandler(
        isActive: () -> Boolean,
        handler: (ControllerEvent) -> Boolean,
    ): () -> Unit {
        val registration: (ControllerEvent) -> Boolean = { event -> isActive() && handler(event) }
        customPlayerEventHandler = registration
        return {
            if (customPlayerEventHandler === registration) customPlayerEventHandler = null
        }
    }

    fun registerGlobalHandlers(key: String, handlers: ControllerGlobalHandlers) {
        handlerStack.removeAll { it.first == key }
        handlerStack.add(key to handlers)
    }

    fun unregisterGlobalHandlers(key: String) {
        handlerStack.removeAll { it.first == key }
    }

    fun registerVerticalScrollable(
        lazyListState: LazyListState? = null,
        scrollState: ScrollState? = null,
        lazyGridState: LazyGridState? = null,
        scope: CoroutineScope? = null,
        alignFocusedItemToStart: Boolean = false,
    ) {
        if (scope != null) activeCoroutineScope = scope
        if (scope == null) return
        registeredScrollables.removeAll {
            (lazyListState != null && it.lazyListState === lazyListState) ||
            (scrollState != null && it.scrollState === scrollState) ||
            (lazyGridState != null && it.lazyGridState === lazyGridState)
        }
        registeredScrollables.add(
            ControllerScrollableEntry(lazyListState, scrollState, lazyGridState, scope, alignFocusedItemToStart),
        )
    }

    fun unregisterVerticalScrollable(
        lazyListState: LazyListState? = null,
        scrollState: ScrollState? = null,
        lazyGridState: LazyGridState? = null,
    ) {
        registeredScrollables.removeAll {
            (lazyListState != null && it.lazyListState === lazyListState) ||
            (scrollState != null && it.scrollState === scrollState) ||
            (lazyGridState != null && it.lazyGridState === lazyGridState)
        }
    }

    /** Records the on-screen bounds of a registered scroll container. */
    internal fun updateScrollableViewport(
        lazyListState: LazyListState? = null,
        scrollState: ScrollState? = null,
        lazyGridState: LazyGridState? = null,
        topInRoot: Float,
        height: Float,
        leftInRoot: Float = Float.NaN,
        width: Float = 0f,
    ) {
        registeredScrollables.firstOrNull {
            (lazyListState != null && it.lazyListState === lazyListState) ||
            (scrollState != null && it.scrollState === scrollState) ||
            (lazyGridState != null && it.lazyGridState === lazyGridState)
        }?.let { entry ->
            entry.viewportTopInRoot = topInRoot
            entry.viewportHeight = height
            entry.viewportLeftInRoot = leftInRoot
            entry.viewportWidth = width
        }
    }

    internal fun getActiveScrollable(): ControllerScrollableEntry? {
        val valid = registeredScrollables.filter { entry ->
            val l = entry.lazyListState
            val s = entry.scrollState
            val g = entry.lazyGridState
            (l != null && l.layoutInfo.visibleItemsInfo.isNotEmpty()) ||
            (g != null && g.layoutInfo.visibleItemsInfo.isNotEmpty()) ||
            (s != null && s.maxValue > 0) ||
            (l != null) || (g != null)
        }
        return valid.lastOrNull { entry ->
            entry.lazyListState?.layoutInfo?.visibleItemsInfo?.isNotEmpty() == true ||
            entry.lazyGridState?.layoutInfo?.visibleItemsInfo?.isNotEmpty() == true
        } ?: valid.lastOrNull() ?: registeredScrollables.lastOrNull()
    }

    /**
     * Keeps the spatial selection on screen after a programmatic or lazy-list scroll.
     *
     * Lazy containers can keep an item composed while it leaves the viewport, so the focused node
     * stays "valid" but is no longer visible and its ring disappears. When that happens, move the
     * selection to the nearest visible content item without scrolling again.
     */
    internal fun ensureFocusWithinActiveViewport() {
        if (alignedShelfLayoutJob?.isActive == true) return
        val entry = getActiveScrollable() ?: return
        val viewportTop = entry.viewportTopInRoot.takeIf { it.isFinite() } ?: return
        val viewportHeight = entry.viewportHeight
        if (viewportHeight <= 0f) return
        val viewportBottom = viewportTop + viewportHeight
        val viewportLeft = entry.viewportLeftInRoot.takeIf { it.isFinite() } ?: Float.NEGATIVE_INFINITY
        val viewportRight = if (viewportLeft.isFinite()) viewportLeft + entry.viewportWidth else Float.POSITIVE_INFINITY

        val current = _focusedNodeId.value?.let { nodes[it] }?.takeIf { it.isVisibleAndValid } ?: return
        if (current.zone != ControllerFocusZone.Content) return
        // The fixed search header and tabs live outside the scrollable results.
        if (current.groupKey in setOf("search_hints", "search_types", "discover_filters", "social_tabs", "library_modes") ||
            current.id == "search_input_field" || current.id == "discover_pick" || current.id == "discover_expand") return

        // Only act when the focused item is completely outside the viewport. A card that merely
        // peeks in at the bottom (the next row) must keep the focus, otherwise the ring jumps to
        // the row below while the user is still on the current one.
        val bounds = current.boundsInRoot
        val overlapsVertically = bounds.bottom > viewportTop + 2f && bounds.top < viewportBottom - 2f
        if (overlapsVertically) return

        val candidates = nodes.values.filter {
            it.zone == ControllerFocusZone.Content &&
                it.id != current.id &&
                it.isVisibleAndValid &&
                it.boundsInRoot.top >= viewportTop + 2f &&
                it.boundsInRoot.bottom <= viewportBottom - 2f &&
                it.boundsInRoot.center.x in viewportLeft..viewportRight
        }
        if (candidates.isEmpty()) return

        val sameGroup = candidates.filter { it.groupKey != null && it.groupKey == current.groupKey }
        val pool = sameGroup.ifEmpty { candidates }
        val target = pool.minByOrNull { abs(it.boundsInRoot.center.y - bounds.center.y) } ?: return
        focusNodeInternal(target, triggerScroll = false)
    }

    internal var tvSettingsActive = false
    internal var adjustSettingsSlider: ((Int) -> Unit)? = null
    internal val useSettingsFocus: Boolean
        get() = tvSettingsActive && !_isNavigationZoneExpanded.value &&
            _focusedNodeSnapshot.value?.zone != ControllerFocusZone.Overlay

    internal fun dismissTvNavigation() {
        manualSidebarOpen = false
        _isNavigationZoneExpanded.value = false
        clearFocusInZone(ControllerFocusZone.Navigation)
        if (!tvSettingsActive) ensureValidFocus()
    }

    fun setNavigationZoneExpanded(expanded: Boolean) {
        _isNavigationZoneExpanded.value = expanded
    }

    private var activeRouteKey: String? = null
    private var hasUserNavigatedOnCurrentRoute: Boolean = false

    private fun saveCurrentRouteFocusMemory(overrideNodeId: String? = null) {
        val routeKey = activeRouteKey ?: return
        val targetId = overrideNodeId ?: _focusedNodeId.value ?: lastFocusedByZone[ControllerFocusZone.Content]
        if (targetId != null) {
            val alignedShelfIndex = nodes[targetId]?.takeIf { it.zone == ControllerFocusZone.Content }?.let {
                getActiveScrollable()?.focusedListItemIndex(it)
            } ?: routeFocusHistory[routeKey]?.takeIf { it.focusedNodeId == targetId }?.alignedShelfIndex
            routeFocusHistory[routeKey] = RouteFocusMemory(
                focusedNodeId = targetId,
                lastFocusedByZone = HashMap(lastFocusedByZone),
                lastFocusedByGroup = HashMap(lastFocusedByGroup),
                alignedShelfIndex = alignedShelfIndex,
            )
        }
    }

    private fun restoreRouteNode(node: ControllerFocusNode) {
        // Recycling a shelf while scrolling is not a request to navigate to it.
        if (isInternalCleanupFocus && alignsFocusedItemToStart(node)) {
            focusNodeInternal(node, triggerScroll = false)
            return
        }
        // A saved lazy-list offset already places the card. Avoid a second animated alignment.
        val visible = node.boundsInRoot
        val full = node.unclippedBoundsInRoot
        val inPlace = node.rowLazyListState != null && visible.width > 2f && visible.height > 2f &&
            visible.width >= full.width - 1f && visible.height >= full.height - 1f
        focusNodeInternal(node, triggerScroll = !inPlace, suppressVerticalScroll = inPlace || !alignsFocusedItemToStart(node))
    }

    fun onRouteOrTabChanged(routeKey: Any? = null, navigationScope: CoroutineScope? = null) {
        val newRouteStr = routeKey?.toString()
        val routeChanged = activeRouteKey != null && activeRouteKey != newRouteStr
        if (routeChanged) {
            alignedShelfLayoutJob?.cancel()
            activeVerticalScrollJob?.cancel()
            pendingShelfDirections.clear()
            // Disposal can briefly focus a neighbour while the outgoing shelf is removed.
            // A content selection is already saved when it happens.
            if (activeRouteKey?.let { routeFocusHistory[it] } == null) saveCurrentRouteFocusMemory()
            _routeGeneration.value = _routeGeneration.value + 1
        }
        activeRouteKey = newRouteStr

        // Purge nodes whose enabled is false or whose bounds are empty
        val invalidIds = nodes.entries.filter { !it.value.isVisibleAndValid }.map { it.key }
        invalidIds.forEach { nodes.remove(it) }

        if (routeChanged) {
            pendingRestoreFallbackJob?.cancel()
            pendingRestoredNodeId = null
            val savedMemory = newRouteStr?.let { routeFocusHistory[it] }
            if (savedMemory != null && savedMemory.focusedNodeId != null) {
                lastFocusedByZone.clear()
                lastFocusedByZone.putAll(savedMemory.lastFocusedByZone)
                lastFocusedByGroup.clear()
                lastFocusedByGroup.putAll(savedMemory.lastFocusedByGroup)
                manualSidebarOpen = false
                hasUserNavigatedOnCurrentRoute = true
                _isNavigationZoneExpanded.value = false

                val targetId = savedMemory.focusedNodeId
                val existingNode = nodes[targetId]?.takeIf { it.isVisibleAndValid }
                if (existingNode != null) {
                    pendingRestoredNodeId = null
                    restoreRouteNode(existingNode)
                    return
                } else {
                    _focusedNodeId.value = null
                    _focusedNodeSnapshot.value = null
                    pendingRestoredNodeId = targetId
                    pendingRestoredAt = System.currentTimeMillis()
                    val scope = navigationScope ?: activeCoroutineScope ?: nodes.values.firstNotNullOfOrNull { it.coroutineScope }
                    pendingRestoreFallbackJob = scope?.launch {
                        var waited = 0L
                        var requestedShelf = false
                        val homeGroup = savedMemory.lastFocusedByGroup.entries
                            .firstOrNull { it.value == targetId }?.key?.takeIf { isHomeTabActive }
                        var replacement: ControllerFocusNode? = null
                        while (pendingRestoredNodeId == targetId && waited < PENDING_RESTORE_TIMEOUT_MS) {
                            val scrollable = getActiveScrollable()?.takeIf { it.alignFocusedItemToStart }
                            val listState = scrollable?.lazyListState
                            val savedIndex = savedMemory.alignedShelfIndex
                            if (!requestedShelf && isHomeTabActive && listState != null && savedIndex != null &&
                                savedIndex in 0 until listState.layoutInfo.totalItemsCount
                            ) {
                                requestedShelf = true
                                listState.requestScrollToItem(savedIndex)
                            }
                            // The item can disappear from Continue Watching while playing.
                            // Once its own row is ready, avoid blocking input for the full timeout.
                            if (homeGroup != null && waited >= 120 && nodes[targetId]?.isVisibleAndValid != true) {
                                replacement = nodes.values.filter {
                                    it.groupKey == homeGroup && it.zone == ControllerFocusZone.Content &&
                                        it.isVisibleAndValid && it.boundsInRoot.width > 2f
                                }.minByOrNull { it.boundsInRoot.left }
                                if (replacement != null) break
                            }
                            delay(PENDING_RESTORE_POLL_MS)
                            waited += PENDING_RESTORE_POLL_MS
                            if (nodes[targetId]?.isVisibleAndValid == true) break
                        }
                        if (pendingRestoredNodeId == targetId) {
                            val lateNode = nodes[targetId]?.takeIf { it.isVisibleAndValid } ?: replacement
                            pendingRestoredNodeId = null
                            if (lateNode != null) {
                                restoreRouteNode(lateNode)
                            } else {
                                ensureValidFocus()
                            }
                        }
                    }
                    return
                }
            } else {
                pendingRestoredNodeId = null
                _focusedNodeId.value = null
                _focusedNodeSnapshot.value = null
                lastFocusedByZone.clear()
                lastFocusedByGroup.clear()
                manualSidebarOpen = false
                hasUserNavigatedOnCurrentRoute = false
                _isNavigationZoneExpanded.value = false
            }
        } else {
            val current = _focusedNodeId.value?.let { nodes[it] }
            if (current == null || !current.isVisibleAndValid) {
                _focusedNodeId.value = null
                _focusedNodeSnapshot.value = null
            }
        }
        ensureValidFocus()
    }

    internal fun awaitsLayout(id: String) = pendingRestoredNodeId == id

    internal fun upsertNode(node: ControllerFocusNode) {
        nodes[node.id] = node
        if (!ControllerManager.isNavigationActive.value) return
        val currentId = _focusedNodeId.value
        val activeOverlayNodes = nodes.values.filter { it.zone == ControllerFocusZone.Overlay && it.isVisibleAndValid }
        if (activeOverlayNodes.isNotEmpty()) {
            val currentNode = currentId?.let { nodes[it] }
            if (currentNode == null || currentNode.zone != ControllerFocusZone.Overlay || !currentNode.isVisibleAndValid) {
                val target = activeOverlayNodes.firstOrNull { it.isDefaultFocus }
                    ?: activeOverlayNodes.minWithOrNull(compareBy({ it.boundsInRoot.top }, { it.boundsInRoot.left }))
                if (target != null) {
                    focusNodeInternal(target, triggerScroll = false)
                }
            } else if (currentNode.id == node.id) {
                _focusedNodeSnapshot.value = node.toSnapshot()
            }
            return
        }

        val pendingId = pendingRestoredNodeId
        if (pendingId != null) {
            if (node.id == pendingId && node.isVisibleAndValid) {
                pendingRestoreFallbackJob?.cancel()
                pendingRestoredNodeId = null
                _isNavigationZoneExpanded.value = false
                restoreRouteNode(node)
                return
            }
            if (System.currentTimeMillis() - pendingRestoredAt < PENDING_RESTORE_TIMEOUT_MS) return
        }

        if (currentId == node.id) {
            _focusedNodeSnapshot.value = node.toSnapshot()
            return
        }

        if (alignedShelfLayoutJob?.isActive == true) return
        val currentNode = currentId?.let { nodes[it] }
        if (node.zone == ControllerFocusZone.Content && node.isVisibleAndValid) {
            val shouldPromoteDefaultNode = node.isDefaultFocus &&
                !hasUserNavigatedOnCurrentRoute &&
                currentNode?.isDefaultFocus != true
            if (shouldPromoteDefaultNode || currentNode == null || !currentNode.isVisibleAndValid || (currentNode.zone == ControllerFocusZone.Navigation && !manualSidebarOpen)) {
                if (node.isDefaultFocus || currentId == null || currentNode?.zone == ControllerFocusZone.Navigation) {
                    val contentNodes = nodes.values.filter { it.zone == ControllerFocusZone.Content && it.isVisibleAndValid }
                    val rememberedId = lastFocusedByZone[ControllerFocusZone.Content]
                    val rememberedNode = rememberedId?.let { id -> contentNodes.firstOrNull { it.id == id } }
                    val settingsSidebarTopNode = contentNodes
                        .filter { it.groupKey == "settings_sidebar" }
                        .minByOrNull { it.boundsInRoot.top }
                    val target = if (hasUserNavigatedOnCurrentRoute && rememberedNode != null) {
                        rememberedNode
                    } else {
                        // Several rows may mark their first card as the default entry point. Pick the
                        // topmost one (then leftmost) so the initial selection is the first card of
                        // the first shelf, not whichever row happened to compose first.
                        contentNodes.filter { it.isDefaultFocus }
                            .minWithOrNull(
                                compareBy<ControllerFocusNode> { (it.boundsInRoot.top / 32f).toInt() }
                                    .thenBy { it.boundsInRoot.left },
                            )
                            ?: rememberedNode
                            ?: settingsSidebarTopNode
                            ?: contentNodes.minWithOrNull(
                                compareBy<ControllerFocusNode> { (it.boundsInRoot.top / 32f).toInt() }
                                    .thenBy { it.boundsInRoot.left },
                            )
                    }
                    if (target != null) {
                        _isNavigationZoneExpanded.value = false
                        if (alignsFocusedItemToStart(target)) restoreRouteNode(target)
                        else focusNodeInternal(target, triggerScroll = false)
                        return
                    }
                }
            }
        }
    }

    internal fun removeNode(node: ControllerFocusNode) {
        val id = node.id
        // A lazy grid can register the replacement before disposing the previous node.
        if (nodes[id] !== node) return
        nodes.remove(id)
        if (!ControllerManager.isNavigationActive.value && _focusedNodeId.value != id) return
        if (_focusedNodeId.value == id) {
            _focusedNodeId.value = null
            _focusedNodeSnapshot.value = null
            if (alignedShelfLayoutJob?.isActive == true && node.zone == ControllerFocusZone.Content) return
            isInternalCleanupFocus = true
            try {
                // If an overlay just closed, restore Content focus unless Navigation focus is actively selected
                if (node.zone == ControllerFocusZone.Overlay) {
                    val remainingOverlay = nodes.values.filter { it.zone == ControllerFocusZone.Overlay && it.isVisibleAndValid }
                    if (remainingOverlay.isNotEmpty()) {
                        focusNodeInternal(remainingOverlay.first(), triggerScroll = false)
                        return
                    }
                    val currentNav = _focusedNodeId.value?.let { nodes[it] }?.takeIf { it.isVisibleAndValid }
                    if (currentNav?.zone == ControllerFocusZone.Navigation) {
                        return
                    }
                    val restoredContentId = lastFocusedByZone[ControllerFocusZone.Content]
                    val restoredContent = restoredContentId?.let { nodes[it] }?.takeIf { it.isVisibleAndValid }
                    if (restoredContent != null) {
                        focusNodeInternal(restoredContent, triggerScroll = false)
                        return
                    }
                }
                if (pendingRestoredNodeId == null) {
                    ensureValidFocus(preferBounds = node.boundsInRoot, preferZone = node.zone)
                }
            } finally {
                isInternalCleanupFocus = false
            }
        }
    }

    /**
     * Scrolls the active container by one page. Used on Compose-driven screens where Compose focus
     * reaches the last focusable element but the page still has content below/above it.
     */
    fun scrollActivePage(down: Boolean): Boolean {
        val entry = getActiveScrollable() ?: return false
        val listState = entry.lazyListState
        val gridState = entry.lazyGridState
        val scrollState = entry.scrollState
        val viewport = listState?.layoutInfo?.viewportSize?.height?.toFloat()
            ?: gridState?.layoutInfo?.viewportSize?.height?.toFloat()
            ?: 720f
        val delta = if (down) viewport * 0.7f else -viewport * 0.7f
        entry.scope.launch {
            when {
                listState != null -> runCatching { listState.scrollBy(delta) }
                gridState != null -> runCatching { gridState.scrollBy(delta) }
                scrollState != null -> runCatching { scrollState.scrollBy(delta) }
            }
        }
        return true
    }

    /** Focuses the topmost node of a group (used by popups and sheets). */
    fun focusFirstInGroup(groupKey: String): Boolean = focusFirstVisible { it.groupKey == groupKey }

    internal fun focusFirstWithPrefix(prefix: String): Boolean = focusFirstVisible { it.id.startsWith(prefix) }

    private fun focusFirstVisible(matches: (ControllerFocusNode) -> Boolean): Boolean {
        val node = nodes.values
            .filter { matches(it) && it.isVisibleAndValid }
            .minWithOrNull(compareBy({ it.boundsInRoot.top }, { it.boundsInRoot.left }))
            ?: return false
        focusNodeInternal(node, triggerScroll = false)
        return true
    }

    internal fun canSetInitialContentFocus(): Boolean =
        !hasUserNavigatedOnCurrentRoute && !manualSidebarOpen && pendingRestoredNodeId == null &&
            nodes.values.none { it.zone == ControllerFocusZone.Overlay && it.isVisibleAndValid }

    fun requestFocus(id: String, triggerScroll: Boolean = true): Boolean {
        val node = nodes[id]?.takeIf { it.isVisibleAndValid } ?: return false
        if (node.zone == ControllerFocusZone.Navigation && node.groupKey == "top_nav") manualSidebarOpen = true
        hasUserNavigatedOnCurrentRoute = true
        focusNodeInternal(node, triggerScroll = triggerScroll)
        return true
    }

    fun clearFocusInZone(zone: ControllerFocusZone) {
        val current = _focusedNodeId.value?.let { nodes[it] }
        if (current?.zone == zone) {
            _focusedNodeId.value = null
            _focusedNodeSnapshot.value = null
        }
    }

    /** Drops the spatial selection, e.g. when a Compose-driven gate (profile picker) takes over. */
    fun clearFocus() {
        _focusedNodeId.value = null
        _focusedNodeSnapshot.value = null
    }

    fun ensureValidFocus(
        preferBounds: Rect? = null,
        preferZone: ControllerFocusZone? = null,
    ): Boolean {
        val overlayNodes = nodes.values.filter { it.zone == ControllerFocusZone.Overlay && it.isVisibleAndValid }
        if (overlayNodes.isNotEmpty()) {
            val current = _focusedNodeId.value?.let { nodes[it] }
            if (current != null && current.zone == ControllerFocusZone.Overlay && current.isVisibleAndValid) {
                return true
            }
            val target = overlayNodes.firstOrNull { it.isDefaultFocus }
                ?: overlayNodes.minWithOrNull(compareBy({ it.boundsInRoot.top }, { it.boundsInRoot.left }))
            if (target != null) {
                focusNodeInternal(target, triggerScroll = false)
                return true
            }
        }

        if (pendingRestoredNodeId != null) {
            val pendingNode = nodes[pendingRestoredNodeId]?.takeIf { it.isVisibleAndValid }
            if (pendingNode != null) {
                pendingRestoreFallbackJob?.cancel()
                pendingRestoredNodeId = null
                restoreRouteNode(pendingNode)
                return true
            }
            if (System.currentTimeMillis() - pendingRestoredAt >= PENDING_RESTORE_TIMEOUT_MS) {
                pendingRestoredNodeId = null
            } else {
                return false
            }
        }

        val current = _focusedNodeId.value?.let { nodes[it] }
        if (current != null && current.isVisibleAndValid) {
            return true
        }

        val contentNodes = nodes.values.filter { it.zone == ControllerFocusZone.Content && it.isVisibleAndValid }
        if (contentNodes.isNotEmpty()) {
            // On Home prefer real shelf posters over header/search nodes when no memory is available,
            // so returning from a detail screen never parks focus in the search field.
            val candidates = if (isHomeTabActive) {
                contentNodes.filter { it.groupKey?.startsWith("shelf_") == true }.ifEmpty { contentNodes }
            } else {
                contentNodes
            }
            val routeSavedId = activeRouteKey?.let { routeFocusHistory[it]?.focusedNodeId }
            val rememberedId = routeSavedId ?: lastFocusedByZone[ControllerFocusZone.Content]
            val remembered = rememberedId?.let { id -> contentNodes.firstOrNull { it.id == id } }
            if (remembered != null) {
                if (alignsFocusedItemToStart(remembered)) restoreRouteNode(remembered)
                else focusNodeInternal(remembered, triggerScroll = false)
                return true
            }
            val alignedShelf = getActiveScrollable()?.takeIf { it.alignFocusedItemToStart }
            val alignedCard = alignedShelf?.let { scrollable ->
                candidates.asSequence()
                    .filterNot { it.id.startsWith("view_all_pill_") }
                    .mapNotNull { node -> scrollable.focusedListItemIndex(node)?.let { it to node } }
                    .minWithOrNull(compareBy({ it.first }, { it.second.boundsInRoot.left }))
                    ?.second
            }
            if (alignedCard != null) {
                restoreRouteNode(alignedCard)
                return true
            }
            if (preferBounds != null && preferZone == ControllerFocusZone.Content) {
                val nearest = candidates.minByOrNull {
                    hypot(
                        (it.boundsInRoot.center.x - preferBounds.center.x).toDouble(),
                        (it.boundsInRoot.center.y - preferBounds.center.y).toDouble(),
                    )
                }
                if (nearest != null) {
                    focusNodeInternal(nearest, triggerScroll = false)
                    return true
                }
            }
            val defaultNode = candidates.firstOrNull { it.isDefaultFocus }
            val settingsSidebarTopNode = candidates
                .filter { it.groupKey == "settings_sidebar" }
                .minByOrNull { it.boundsInRoot.top }
            val topLeftNode = candidates.minWithOrNull(
                compareBy<ControllerFocusNode> { (it.boundsInRoot.top / 32f).toInt() }
                    .thenBy { it.boundsInRoot.left },
            )
            val chosen = defaultNode ?: remembered ?: settingsSidebarTopNode ?: topLeftNode
            if (chosen != null) {
                focusNodeInternal(chosen, triggerScroll = false)
                return true
            }
        }

        // Only fall back to the navigation rail when the user explicitly entered it. Screens that
        // are not instrumented with controllerFocusable must keep using Compose's directional focus
        // search instead of having their arrow keys silently consumed by the sidebar.
        if (manualSidebarOpen) {
            val navNodes = nodes.values.filter { it.zone == ControllerFocusZone.Navigation && it.isVisibleAndValid }
            if (navNodes.isNotEmpty()) {
                val chosen = navNodes.firstOrNull { it.isDefaultFocus } ?: navNodes.first()
                focusNodeInternal(chosen, triggerScroll = false)
                return true
            }
        }
        return false
    }

    fun focusNodeById(id: String, triggerScroll: Boolean = true): Boolean {
        hasUserNavigatedOnCurrentRoute = true
        val node = nodes[id]?.takeIf { it.isVisibleAndValid }
        if (node != null) {
            pendingRestoreFallbackJob?.cancel()
            pendingRestoredNodeId = null
            focusNodeInternal(node, triggerScroll = triggerScroll)
            return true
        }
        pendingRestoredNodeId = id
        return false
    }

    private fun focusNodeInternal(
        node: ControllerFocusNode,
        triggerScroll: Boolean,
        suppressVerticalScroll: Boolean = false,
        suppressHorizontalScroll: Boolean = false,
        direction: ControllerDirection? = null,
    ) {
        // On Compose-driven routes the engine must not draw its ring at all: Compose owns focus.
        // A stale ring here made the details rails look frozen while Compose moved its own focus.
        if (deferNavigationToCompose) {
            _focusedNodeId.value = null
            _focusedNodeSnapshot.value = null
            return
        }
        val previousId = _focusedNodeId.value
        _focusedNodeId.value = node.id
        _focusedNodeSnapshot.value = node.toSnapshot()
        if (!isInternalCleanupFocus) {
            lastFocusedByZone[node.zone] = node.id
            node.groupKey?.let { group ->
                lastFocusedByGroup[group] = node.id
            }
            if (node.zone == ControllerFocusZone.Content) {
                saveCurrentRouteFocusMemory(node.id)
            }
        }
        if (node.zone == ControllerFocusZone.Navigation) {
            _isNavigationZoneExpanded.value = true
            _isTopBarVisibleByScroll.value = true
            invokeGlobalHandler { it.onEnterNavigationZone?.invoke(); false }
        } else if (node.zone == ControllerFocusZone.Content && _isNavigationZoneExpanded.value) {
            _isNavigationZoneExpanded.value = false
            manualSidebarOpen = false
            invokeGlobalHandler { it.onExitNavigationZone?.invoke(); false }
        }
        if (previousId != null && previousId != node.id && ControllerManager.isNavigationActive.value) {
            ControllerSoundPlayer.playNavigate()
        }
        if (triggerScroll) {
            node.onFocusedWithOption?.invoke(!suppressVerticalScroll) ?: node.onFocused?.invoke()
            if (!suppressVerticalScroll) {
                scrollVerticalContainerToNode(node, direction)
            }
            if (node.rowLazyListState != null && !suppressHorizontalScroll) {
                val effectiveDirection = direction ?: lastNavigationDirection
                scrollHorizontalContainerToNode(node, effectiveDirection)
            }
        }
    }

    private var isNavigatingLazyRow = false

    fun navigateLazyRowIndex(
        lazyListState: LazyListState,
        targetIndex: Int,
        totalItems: Int,
        isMovingRight: Boolean,
        coroutineScope: CoroutineScope,
        targetFocusId: String,
        edgeMarginPx: Float = 80f,
    ): Boolean {
        if (targetIndex < 0 || targetIndex >= totalItems) return false

        val layoutInfo = lazyListState.layoutInfo
        val viewportStart = layoutInfo.viewportStartOffset.toFloat()
        val viewportEnd = layoutInfo.viewportEndOffset.toFloat().takeIf { it > 100f } ?: 1920f
        val leftSafeZone = max(0f, viewportStart + edgeMarginPx)
        val rightSafeZone = (viewportEnd - max(layoutInfo.afterContentPadding.toFloat(), edgeMarginPx)).coerceAtLeast(leftSafeZone + 100f)

        val targetItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIndex }

        isNavigatingLazyRow = true
        activeHorizontalScrollJob?.cancel()

        if (targetItem != null) {
            val itemStart = targetItem.offset.toFloat()
            val itemEnd = (targetItem.offset + targetItem.size).toFloat()

            if (isMovingRight) {
                if (itemEnd <= rightSafeZone) {
                    requestFocus(targetFocusId, triggerScroll = false)
                    isNavigatingLazyRow = false
                    return true
                } else {
                    val delta = (itemEnd - rightSafeZone + 24f).coerceAtLeast(0f)
                    requestFocus(targetFocusId, triggerScroll = false)
                    activeHorizontalScrollJob = coroutineScope.launch {
                        try {
                            runCatching {
                                lazyListState.animateScrollBy(delta, tween(170, easing = SnappyEaseOut))
                            }
                            for (attempt in 0..5) {
                                if (requestFocus(targetFocusId, triggerScroll = false)) break
                                delay(30)
                            }
                        } finally {
                            isNavigatingLazyRow = false
                        }
                    }
                    return true
                }
            } else {
                // Moving Left
                if (targetIndex == 0) {
                    requestFocus(targetFocusId, triggerScroll = false)
                    if (lazyListState.firstVisibleItemIndex == 0 && lazyListState.firstVisibleItemScrollOffset == 0) {
                        isNavigatingLazyRow = false
                    } else {
                        activeHorizontalScrollJob = coroutineScope.launch {
                            try {
                                runCatching { lazyListState.animateScrollToItem(0, 0) }
                                for (attempt in 0..5) {
                                    if (requestFocus(targetFocusId, triggerScroll = false)) break
                                    delay(30)
                                }
                            } finally {
                                isNavigatingLazyRow = false
                            }
                        }
                    }
                    return true
                }

                if (itemStart >= leftSafeZone) {
                    requestFocus(targetFocusId, triggerScroll = false)
                    isNavigatingLazyRow = false
                    return true
                } else {
                    val delta = itemStart - leftSafeZone - 24f
                    requestFocus(targetFocusId, triggerScroll = false)
                    activeHorizontalScrollJob = coroutineScope.launch {
                        try {
                            runCatching {
                                lazyListState.animateScrollBy(delta, tween(170, easing = SnappyEaseOut))
                            }
                            for (attempt in 0..5) {
                                if (requestFocus(targetFocusId, triggerScroll = false)) break
                                delay(30)
                            }
                        } finally {
                            isNavigatingLazyRow = false
                        }
                    }
                    return true
                }
            }
        } else {
            // Target item is off-screen (not yet in visibleItemsInfo)
            if (isMovingRight) {
                val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()
                val avgSize = layoutInfo.visibleItemsInfo.map { it.size }.average().toFloat().takeIf { it > 20f } ?: 220f
                val delta = if (lastVisible != null) {
                    ((lastVisible.offset + lastVisible.size) - rightSafeZone + avgSize + 32f).coerceAtLeast(avgSize)
                } else {
                    avgSize + edgeMarginPx
                }
                activeHorizontalScrollJob = coroutineScope.launch {
                    try {
                        runCatching {
                            lazyListState.animateScrollBy(delta, tween(180, easing = SnappyEaseOut))
                        }
                        for (attempt in 0..6) {
                            if (requestFocus(targetFocusId, triggerScroll = true)) break
                            delay(30)
                        }
                    } finally {
                        isNavigatingLazyRow = false
                    }
                }
                return true
            } else {
                // Moving Left off-screen
                if (targetIndex == 0) {
                    activeHorizontalScrollJob = coroutineScope.launch {
                        try {
                            runCatching { lazyListState.animateScrollToItem(0, 0) }
                            for (attempt in 0..6) {
                                if (requestFocus(targetFocusId, triggerScroll = false)) break
                                delay(30)
                            }
                        } finally {
                            isNavigatingLazyRow = false
                        }
                    }
                } else {
                    val firstVisible = layoutInfo.visibleItemsInfo.firstOrNull()
                    val avgSize = layoutInfo.visibleItemsInfo.map { it.size }.average().toFloat().takeIf { it > 20f } ?: 220f
                    val delta = if (firstVisible != null) {
                        (firstVisible.offset - leftSafeZone - avgSize - 32f).coerceAtMost(-avgSize)
                    } else {
                        -(avgSize + edgeMarginPx)
                    }
                    activeHorizontalScrollJob = coroutineScope.launch {
                        try {
                            runCatching {
                                lazyListState.animateScrollBy(delta, tween(180, easing = SnappyEaseOut))
                            }
                            for (attempt in 0..6) {
                                if (requestFocus(targetFocusId, triggerScroll = true)) break
                                delay(30)
                            }
                        } finally {
                            isNavigatingLazyRow = false
                        }
                    }
                }
                return true
            }
        }
    }

    private fun scrollHorizontalContainerToNode(
        node: ControllerFocusNode,
        direction: ControllerDirection? = null,
    ) {
        if (isNavigatingLazyRow) return
        val rowState = node.rowLazyListState ?: return
        val scope = node.coroutineScope ?: activeCoroutineScope ?: return

        val layoutInfo = rowState.layoutInfo
        val viewportWidth = layoutInfo.viewportSize.width.toFloat().takeIf { it > 100f }
            ?: (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset).toFloat().takeIf { it > 100f }
            ?: 1920f

        val unclipped = if (node.unclippedBoundsInRoot.width > 2f) node.unclippedBoundsInRoot else node.boundsInRoot
        val cardLeft = unclipped.left
        val cardRight = unclipped.right
        if (cardRight <= 0f && cardLeft <= 0f) return

        val safeLeft = max(layoutInfo.beforeContentPadding.toFloat(), viewportWidth * 0.035f)
        val safeRight = (viewportWidth - max(layoutInfo.afterContentPadding.toFloat(), viewportWidth * 0.035f)).coerceAtLeast(safeLeft + 120f)

        // 1. Vertical navigation (Up / Down) or focus restoration:
        // Keep horizontal offset stationary if card is already fully inside safe bounds; otherwise reveal it completely.
        if (direction == ControllerDirection.Up || direction == ControllerDirection.Down || direction == null) {
            if (cardLeft >= safeLeft && cardRight <= safeRight) {
                return
            }
            if (cardRight > safeRight && rowState.canScrollForward) {
                val delta = (cardRight - safeRight + 24f).coerceAtLeast(0f)
                if (delta > 2f) {
                    activeHorizontalScrollJob?.cancel()
                    activeHorizontalScrollJob = scope.launch {
                        runCatching { rowState.animateScrollBy(delta, tween(105, easing = SnappyEaseOut)) }
                    }
                }
            } else if (cardLeft < safeLeft && rowState.canScrollBackward) {
                if (node.rowItemIndex == 0) {
                    activeHorizontalScrollJob?.cancel()
                    activeHorizontalScrollJob = scope.launch {
                        runCatching { rowState.animateScrollToItem(0, 0) }
                    }
                } else {
                    val delta = (cardLeft - safeLeft - 24f).coerceAtMost(0f)
                    if (delta < -2f) {
                        activeHorizontalScrollJob?.cancel()
                        activeHorizontalScrollJob = scope.launch {
                            runCatching { rowState.animateScrollBy(delta, tween(105, easing = SnappyEaseOut)) }
                        }
                    }
                }
            }
            return
        }

        // 2. Horizontal Left navigation:
        // Bring the target card 100% into view on a single Left press.
        if (direction == ControllerDirection.Left) {
            val rowNodes = nodes.values.filter {
                it.rowLazyListState === rowState && it.isVisibleAndValid && !it.id.startsWith("view_all_pill_")
            }.sortedBy {
                val b = if (it.unclippedBoundsInRoot.width > 2f) it.unclippedBoundsInRoot else it.boundsInRoot
                b.left
            }
            val isLeftmostNode = rowNodes.firstOrNull()?.id == node.id
            val isFirstItemInRow = node.rowItemIndex == 0 ||
                (isLeftmostNode && rowState.firstVisibleItemIndex == 0)

            if (isFirstItemInRow) {
                if (rowState.canScrollBackward || rowState.firstVisibleItemScrollOffset > 0) {
                    activeHorizontalScrollJob?.cancel()
                    activeHorizontalScrollJob = scope.launch {
                        runCatching { rowState.animateScrollToItem(0, 0) }
                    }
                }
                return
            }

            if (cardLeft < safeLeft && rowState.canScrollBackward) {
                val delta = (cardLeft - safeLeft - 24f).coerceAtMost(0f)
                if (delta < -2f) {
                    activeHorizontalScrollJob?.cancel()
                    activeHorizontalScrollJob = scope.launch {
                        runCatching { rowState.animateScrollBy(delta, tween(105, easing = SnappyEaseOut)) }
                    }
                }
            }
            return
        }

        // 3. Horizontal Right navigation:
        // Calculate using full UNCLIPPED right edge so any partially off-screen poster snaps 100% into view on the first press.
        if (cardRight > safeRight && rowState.canScrollForward) {
            val delta = (cardRight - safeRight + 24f).coerceAtLeast(0f)
            if (delta > 2f) {
                activeHorizontalScrollJob?.cancel()
                activeHorizontalScrollJob = scope.launch {
                    runCatching { rowState.animateScrollBy(delta, tween(105, easing = SnappyEaseOut)) }
                }
            }
        }
    }

    private data class FocusContentRow(
        val top: Float,
        val bottom: Float,
        val centerY: Float,
        val nodes: List<ControllerFocusNode>,
        val groupKey: String?,
        val rowLazyListState: LazyListState?,
    )

    private fun getComposedContentRows(): List<FocusContentRow> {
        val contentNodes = nodes.values
            .filter {
                it.zone == ControllerFocusZone.Content &&
                    it.isVisibleAndValid &&
                    !it.id.startsWith("view_all_pill_") &&
                    it.groupKey != "settings_sidebar" &&
                    it.groupKey != "search_history" &&
                    it.groupKey != "settings_content"
            }
            .sortedBy { it.boundsInRoot.center.y }
        if (contentNodes.isEmpty()) return emptyList()

        val rows = mutableListOf<MutableList<ControllerFocusNode>>()
        for (node in contentNodes) {
            val matchingRow = rows.firstOrNull { cluster ->
                val sample = cluster.first()
                if (node.rowLazyListState != null || sample.rowLazyListState != null) {
                    node.rowLazyListState != null && node.rowLazyListState === sample.rowLazyListState
                } else if (!node.groupKey.isNullOrEmpty() || !sample.groupKey.isNullOrEmpty()) {
                    node.groupKey == sample.groupKey
                } else {
                    val sampleCenterY = cluster.map { it.boundsInRoot.center.y }.average().toFloat()
                    val verticalOverlap = min(node.boundsInRoot.bottom, sample.boundsInRoot.bottom) -
                        max(node.boundsInRoot.top, sample.boundsInRoot.top)
                    val minHeight = min(node.boundsInRoot.height, sample.boundsInRoot.height).coerceAtLeast(1f)
                    val horizontalOverlap = cluster.maxOf { member ->
                        val hOverlap = min(node.boundsInRoot.right, member.boundsInRoot.right) -
                            max(node.boundsInRoot.left, member.boundsInRoot.left)
                        val minW = min(node.boundsInRoot.width, member.boundsInRoot.width).coerceAtLeast(1f)
                        hOverlap / minW
                    }
                    horizontalOverlap < 0.45f && ((verticalOverlap / minHeight) >= 0.35f || abs(node.boundsInRoot.center.y - sampleCenterY) <= 40f)
                }
            }
            if (matchingRow != null) {
                matchingRow.add(node)
            } else {
                rows.add(mutableListOf(node))
            }
        }

        return rows.map { list ->
            val sortedList = list.sortedBy { it.boundsInRoot.left }
            val minTop = sortedList.minOf { it.boundsInRoot.top }
            val maxBottom = sortedList.maxOf { it.boundsInRoot.bottom }
            val avgCenterY = sortedList.map { it.boundsInRoot.center.y }.average().toFloat()
            val sample = sortedList.first()
            FocusContentRow(
                top = minTop,
                bottom = maxBottom,
                centerY = avgCenterY,
                nodes = sortedList,
                groupKey = sample.groupKey,
                rowLazyListState = sample.rowLazyListState,
            )
        }.sortedBy { it.centerY }
    }

    private fun selectBestTargetNodeInRow(
        current: ControllerFocusNode,
        row: FocusContentRow,
    ): ControllerFocusNode? {
        val candidates = row.nodes.filter { !it.id.startsWith("view_all_pill_") }
        if (candidates.isEmpty()) return null

        if (!row.groupKey.isNullOrEmpty()) {
            val rememberedId = lastFocusedByGroup[row.groupKey]
            if (rememberedId != null) {
                val rememberedNode = candidates.firstOrNull { it.id == rememberedId }
                if (rememberedNode != null) return rememberedNode
            }
        }

        if (current.rowItemIndex >= 0) {
            val matchingIndexNode = candidates.firstOrNull { it.rowItemIndex == current.rowItemIndex }
            if (matchingIndexNode != null) return matchingIndexNode
        }

        val currentCenterX = current.boundsInRoot.center.x
        return candidates.minByOrNull { abs(it.boundsInRoot.center.x - currentCenterX) }
    }

    private fun ControllerScrollableEntry.focusedListItemIndex(node: ControllerFocusNode): Int? {
        if (!alignFocusedItemToStart || !viewportTopInRoot.isFinite()) return null
        val layout = lazyListState?.layoutInfo ?: return null
        val bounds = node.unclippedBoundsInRoot.takeIf { it.height > 0f } ?: node.boundsInRoot
        val centerInList = bounds.center.y - viewportTopInRoot + layout.viewportStartOffset
        return layout.visibleItemsInfo.firstOrNull {
            centerInList >= it.offset && centerInList < it.offset + it.size
        }?.index
    }

    internal fun alignsFocusedItemToStart(node: ControllerFocusNode): Boolean =
        node.zone == ControllerFocusZone.Content && getActiveScrollable()?.focusedListItemIndex(node) != null

    private fun ControllerScrollableEntry.moveToAdjacentItem(
        current: ControllerFocusNode,
        direction: ControllerDirection,
    ): Boolean {
        val listState = lazyListState ?: return false
        val itemIndex = focusedListItemIndex(current) ?: return false
        val targetIndex = itemIndex + if (direction == ControllerDirection.Down) 1 else -1
        if (targetIndex !in 0 until listState.layoutInfo.totalItemsCount) return false
        activeVerticalScrollJob?.cancel()
        scope.launch(start = CoroutineStart.LAZY) {
            // Wait for the next shelf to be laid out, without waiting for a scroll animation.
            listState.requestScrollToItem(targetIndex)
            var target: ControllerFocusNode? = null
            for (frame in 1..4) {
                withFrameNanos { }
                if (getActiveScrollable() !== this@moveToAdjacentItem) {
                    pendingShelfDirections.clear()
                    return@launch
                }
                if (listState.firstVisibleItemIndex != targetIndex || listState.firstVisibleItemScrollOffset != 0) continue
                val targetRow = getComposedContentRows().firstOrNull { row ->
                    row.nodes.any { focusedListItemIndex(it) == targetIndex }
                }
                target = targetRow?.let { selectBestTargetNodeInRow(current, it) }
                if (target != null) break
            }
            if (target != null) {
                focusNodeInternal(target, triggerScroll = true, suppressVerticalScroll = true, direction = direction)
            } else {
                listState.requestScrollToItem(itemIndex)
                withFrameNanos { }
                requestFocus(current.id, triggerScroll = false)
            }
            alignedShelfLayoutJob = null
            while (alignedShelfLayoutJob?.isActive != true && pendingShelfDirections.isNotEmpty()) {
                handleNavigate(pendingShelfDirections.removeFirst())
            }
        }.also { job ->
            alignedShelfLayoutJob = job
            job.start()
        }
        return true
    }

    private fun scrollVerticalContainerToNode(
        node: ControllerFocusNode,
        direction: ControllerDirection? = null,
    ) {
        if (node.zone != ControllerFocusZone.Content) return
        val activeScroll = getActiveScrollable()
        val listState = activeScroll?.lazyListState
        val gridState = activeScroll?.lazyGridState
        val scrollState = activeScroll?.scrollState
        val scope = activeScroll?.scope ?: activeCoroutineScope ?: node.coroutineScope ?: return
        val bounds = node.boundsInRoot
        if (bounds.height <= 0f) return

        val isTopOfPageNode = node.groupKey == "home_hero" ||
            node.id.startsWith("home_hero_") ||
            node.id == "search_input_field" ||
            node.groupKey == "recent_searches" ||
            node.groupKey == "discover_filters"
        if (isTopOfPageNode) {
            _isTopBarVisibleByScroll.value = true
            activeVerticalScrollJob?.cancel()
            activeVerticalScrollJob = scope.launch {
                if (listState != null && (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0)) {
                    runCatching { listState.animateScrollToItem(0, 0) }
                } else if (gridState != null && (gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0)) {
                    runCatching { gridState.animateScrollToItem(0, 0) }
                } else if (scrollState != null && scrollState.value > 0) {
                    runCatching { scrollState.animateScrollTo(0) }
                }
            }
            return
        }

        if (direction == ControllerDirection.Up) {
            _isTopBarVisibleByScroll.value = true
        } else if (direction == ControllerDirection.Down && isHomeTabActive) {
            _isTopBarVisibleByScroll.value = false
        }

        activeVerticalScrollJob?.cancel()
        val itemIndex = activeScroll?.focusedListItemIndex(node)
        if (listState != null && itemIndex != null) {
            if (isHomeTabActive && !ControllerManager.isNavigationActive.value && listState.isScrollInProgress) return
            if (listState.firstVisibleItemIndex != itemIndex || listState.firstVisibleItemScrollOffset != 0) {
                listState.requestScrollToItem(itemIndex)
            }
            return
        }
        activeVerticalScrollJob = scope.launch {
            val vh = listState?.layoutInfo?.viewportSize?.height?.toFloat()
                ?: gridState?.layoutInfo?.viewportSize?.height?.toFloat()
                ?: 900f
            val scaleFactor = (vh / 900f).coerceIn(0.85f, 1.6f)

            val composedRows = getComposedContentRows()
            val targetRow = composedRows.firstOrNull { row -> row.nodes.any { it.id == node.id } }

            val rowCardTop: Float
            val rowCardBottom: Float
            if (targetRow != null) {
                rowCardTop = targetRow.top
                rowCardBottom = targetRow.bottom
            } else if (node.id.startsWith("view_all_pill_")) {
                val rowBelow = composedRows.firstOrNull {
                    it.top >= node.boundsInRoot.bottom - 40f && it.top <= node.boundsInRoot.bottom + 180f
                }
                rowCardTop = rowBelow?.top ?: (node.boundsInRoot.bottom + 15f)
                rowCardBottom = rowBelow?.bottom ?: (rowCardTop + 280f * scaleFactor)
            } else {
                rowCardTop = node.boundsInRoot.top
                rowCardBottom = node.boundsInRoot.bottom
            }

            val isShelfRow = node.rowLazyListState != null || targetRow?.rowLazyListState != null ||
                (!node.groupKey.isNullOrEmpty() && node.groupKey?.startsWith("shelf_") == true) ||
                node.id.startsWith("view_all_pill_")

            val headerClearance = if (isShelfRow) 52f * scaleFactor else 0f

            val rowPill = if (isShelfRow) {
                nodes.values.firstOrNull {
                    it.zone == ControllerFocusZone.Content &&
                        it.isVisibleAndValid &&
                        it.id.startsWith("view_all_pill_") &&
                        it.boundsInRoot.bottom <= rowCardTop + 40f &&
                        it.boundsInRoot.top >= rowCardTop - 200f
                }
            } else null

            val visualTop = if (isShelfRow) {
                minOf(
                    rowPill?.boundsInRoot?.top?.let { it - 12f * scaleFactor } ?: Float.MAX_VALUE,
                    rowCardTop - headerClearance
                )
            } else {
                rowCardTop
            }

            val visualBottom = if (isShelfRow) {
                rowCardBottom + (56f * scaleFactor)
            } else {
                rowCardBottom
            }

            // Visual vertical center of the active row including title header and poster card
            val visualRowCenterY = (visualTop + visualBottom) / 2f

            // Viewport vertical center in root coordinates. The scroll container may start below a
            // header/tab bar, so use its tracked bounds instead of assuming it starts at y = 0.
            val viewportTop = activeScroll?.viewportTopInRoot?.takeIf { it.isFinite() } ?: 0f
            val viewportHeight = activeScroll?.viewportHeight?.takeIf { it > 0f } ?: vh
            val viewportCenterY = viewportTop + viewportHeight * 0.52f

            var delta = visualRowCenterY - viewportCenterY

            // Directional scroll safety:
            // When navigating UP, we must NEVER scroll down (positive delta)
            if (direction == ControllerDirection.Up && delta > 0f) {
                delta = 0f
            }
            // When navigating DOWN, we must NEVER scroll up (negative delta)
            if (direction == ControllerDirection.Down && delta < 0f) {
                delta = 0f
            }

            // If non-shelf vertical content is already fully visible inside viewport safe margins, do not scroll
            val topChromeSafeMargin = viewportTop + 85f * scaleFactor
            val bottomSafeMargin = viewportTop + viewportHeight - (40f * scaleFactor)
            if (!isShelfRow && visualTop >= topChromeSafeMargin && visualBottom <= bottomSafeMargin) {
                delta = 0f
            }

            // When navigating horizontally within the same row, suppress vertical micro-jitter
            if (direction == ControllerDirection.Left || direction == ControllerDirection.Right) {
                if (abs(delta) < 32f) return@launch
            }

            // Boundary clamping at top of container: never overscroll past offset 0
            if (delta < 0f) {
                val maxScrollUp = if (listState?.firstVisibleItemIndex == 0) {
                    listState.firstVisibleItemScrollOffset.toFloat()
                } else if (gridState?.firstVisibleItemIndex == 0) {
                    gridState.firstVisibleItemScrollOffset.toFloat()
                } else if (scrollState != null) {
                    scrollState.value.toFloat()
                } else {
                    Float.MAX_VALUE
                }
                delta = delta.coerceAtLeast(-maxScrollUp)

                if (visualTop >= topChromeSafeMargin && (visualTop - delta) > (topChromeSafeMargin + 80f)) {
                    val clampedDelta = visualTop - topChromeSafeMargin
                    if (clampedDelta > delta) {
                        delta = clampedDelta
                    }
                }
            }

            if (abs(delta) > 4f) {
                // Center the newly focused row immediately. An animated scroll (300 ms) cannot
                // finish between key repeats, so rows used to stay pinned at the screen edge where
                // the ring was clipped and looked like it had disappeared.
                if (listState != null) {
                    runCatching { listState.scrollBy(delta) }
                } else if (gridState != null) {
                    runCatching { gridState.scrollBy(delta) }
                } else if (scrollState != null) {
                    runCatching { scrollState.scrollBy(delta) }
                }
            }
        }
    }
    fun handleEvent(event: ControllerEvent): Boolean {
        if (com.nuvio.app.core.ui.ComposePopupFocus.capturesController) return false
        // If native player is active and handles the event directly, delegate first
        val overlayNodes = nodes.values.filter { it.zone == ControllerFocusZone.Overlay && it.isVisibleAndValid }
        if (overlayNodes.isEmpty()) {
            val playerHandler = customPlayerEventHandler
            if (playerHandler != null && playerHandler(event)) {
                return true
            }
        }

        // Routes without engine nodes belong to Compose: let the focus bridge move/activate the
        // Compose-focused element instead of dragging the spatial ring over hidden posters.
        val spatialChromeFocused = _focusedNodeId.value?.let { nodes[it] }?.groupKey == "top_nav"
        val quickMenuOpen = overlayNodes.any { it.groupKey == "htpc_menu" }
        if ((deferNavigationToCompose && !spatialChromeFocused && !quickMenuOpen) ||
            (useSettingsFocus && overlayNodes.isEmpty() && !spatialChromeFocused)) {
            when (event) {
                is ControllerEvent.Navigate -> {
                    val adjust = adjustSettingsSlider
                    if (useSettingsFocus && adjust != null && overlayNodes.isEmpty()) {
                        when (event.direction) {
                            ControllerDirection.Left -> adjust(-1)
                            ControllerDirection.Right -> adjust(1)
                            else -> return false
                        }
                        return true
                    }
                    return false
                }
                is ControllerEvent.ButtonPressed -> if (event.button == XboxButton.A) {
                    val handled = invokeGlobalHandler { it.onSelect?.invoke() == true }
                    if (handled) ControllerSoundPlayer.playSelect()
                    return handled
                }
                else -> Unit
            }
        }

        return when (event) {
            is ControllerEvent.Navigate -> handleNavigate(event.direction)
            is ControllerEvent.ButtonPressed -> handleButtonPressed(event.button)
            is ControllerEvent.ButtonReleased -> false
            is ControllerEvent.AnalogScroll -> handleAnalogScroll(event.dx, event.dy)
        }
    }

    private fun handleAnalogScroll(dx: Float, dy: Float): Boolean {
        _focusedNodeId.value?.let { nodes[it] }?.onAnalogMotion?.let {
            it(dx, dy)
            return true
        }
        val activeScroll = getActiveScrollable()
        val listState = activeScroll?.lazyListState
        val gridState = activeScroll?.lazyGridState
        val scrollState = activeScroll?.scrollState
        val scope = activeScroll?.scope ?: activeCoroutineScope ?: nodes.values.firstNotNullOfOrNull { it.coroutineScope } ?: return false
        if (abs(dy) > 0.05f) {
            _isTopBarVisibleByScroll.value = dy < 0f
            val pixels = dy * 32f
            if (listState != null) {
                scope.launch { runCatching { listState.scrollBy(pixels) } }
                return true
            } else if (gridState != null) {
                scope.launch { runCatching { gridState.scrollBy(pixels) } }
                return true
            } else if (scrollState != null) {
                scope.launch { runCatching { scrollState.scrollBy(pixels) } }
                return true
            }
        }
        if (abs(dx) > 0.1f) {
            val current = _focusedNodeId.value?.let { nodes[it] }
            val rowState = current?.rowLazyListState
            if (rowState != null) {
                val pixels = dx * 24f
                scope.launch { runCatching { rowState.scrollBy(pixels) } }
                return true
            }
        }
        return false
    }

    private fun handleButtonPressed(button: XboxButton): Boolean {
        val current = _focusedNodeId.value?.let { nodes[it] }?.takeIf { it.isVisibleAndValid }
        return when (button) {
            XboxButton.DPadUp -> handleNavigate(ControllerDirection.Up)
            XboxButton.DPadDown -> handleNavigate(ControllerDirection.Down)
            XboxButton.DPadLeft -> handleNavigate(ControllerDirection.Left)
            XboxButton.DPadRight -> handleNavigate(ControllerDirection.Right)
            XboxButton.A -> {
                ControllerSoundPlayer.playSelect()
                if (current == null) {
                    // Nothing spatially focused: seed the engine when possible, otherwise report the
                    // press as unhandled so the Compose focus bridge can activate the focused button.
                    ensureValidFocus()
                    false
                } else {
                    if (current.zone == ControllerFocusZone.Content) {
                        saveCurrentRouteFocusMemory(current.id)
                    }
                    if (current.isTextInput) {
                        PlatformVirtualKeyboard.show()
                    }
                    current.onSelect()
                    true
                }
            }
            XboxButton.B -> {
                ControllerSoundPlayer.playBack()
                if (PlatformVirtualKeyboard.isKeyboardActive) {
                    PlatformVirtualKeyboard.hide()
                    return true
                }
                PlatformVirtualKeyboard.hide()
                if (tvSettingsActive && _isNavigationZoneExpanded.value) {
                    dismissTvNavigation()
                    return true
                }
                // If currently in Sidebar/Navigation zone, B returns focus to Content
                if (current?.zone == ControllerFocusZone.Navigation) {
                    manualSidebarOpen = false
                    val contentNodes = nodes.values.filter { it.zone == ControllerFocusZone.Content && it.isVisibleAndValid }
                    if (contentNodes.isNotEmpty()) {
                        val remembered = lastFocusedByZone[ControllerFocusZone.Content]?.let { id ->
                            contentNodes.firstOrNull { it.id == id }
                        } ?: contentNodes.first()
                        focusNodeInternal(remembered, triggerScroll = true)
                        return true
                    }
                }
                invokeGlobalHandler { it.onBack?.invoke() == true }
            }
            XboxButton.X -> {
                val secondary = current?.onSecondaryAction
                if (secondary != null) {
                    secondary.invoke()
                    true
                } else {
                    invokeGlobalHandler { it.onActionX?.invoke() == true }
                }
            }
            XboxButton.Y -> {
                // If a visible text input field exists on screen (e.g. search input field),
                // pressing Y immediately focuses it and invokes the virtual keyboard without requiring 'A' press confirmation
                val textInputNode = nodes.values.firstOrNull { it.isTextInput && it.isVisibleAndValid }
                if (textInputNode != null) {
                    ControllerSoundPlayer.playSelect()
                    if (_focusedNodeId.value != textInputNode.id) {
                        focusNodeInternal(textInputNode, triggerScroll = true)
                    }
                    textInputNode.onSelect()
                    PlatformVirtualKeyboard.show()
                    true
                } else {
                    val tertiary = current?.onTertiaryAction
                    if (tertiary != null) {
                        tertiary.invoke()
                        true
                    } else {
                        invokeGlobalHandler { it.onActionY?.invoke() == true }
                    }
                }
            }
            XboxButton.LB -> invokeGlobalHandler { it.onBumperLeft?.invoke() == true }
            XboxButton.RB -> invokeGlobalHandler { it.onBumperRight?.invoke() == true }
            XboxButton.LT -> {
                if (invokeGlobalHandler { it.onTriggerLeft?.invoke() == true }) {
                    true
                } else {
                    scrollPage(up = true)
                }
            }
            XboxButton.RT -> {
                if (invokeGlobalHandler { it.onTriggerRight?.invoke() == true }) {
                    true
                } else {
                    scrollPage(up = false)
                }
            }
            XboxButton.View -> {
                if (nodes.values.any { it.zone == ControllerFocusZone.Overlay && it.isVisibleAndValid }) {
                    false
                } else if (invokeGlobalHandler { it.onViewButton?.invoke() == true }) {
                    true
                } else {
                    toggleNavigationZoneFocus()
                }
            }
            XboxButton.Menu -> {
                if (invokeGlobalHandler { it.onMenuButton?.invoke() == true }) {
                    true
                } else {
                    toggleNavigationZoneFocus()
                }
            }
            XboxButton.LS -> false
            XboxButton.RS -> current?.zone == ControllerFocusZone.Content &&
                nodes.values.none { it.zone == ControllerFocusZone.Overlay && it.isVisibleAndValid } &&
                invokeGlobalHandler { it.onRightStick?.invoke() == true }
        }
    }

    private fun toggleNavigationZoneFocus(): Boolean {
        val current = _focusedNodeId.value?.let { nodes[it] }
        if (current?.zone == ControllerFocusZone.Navigation) {
            manualSidebarOpen = false
            val contentNodes = nodes.values.filter { it.zone == ControllerFocusZone.Content && it.isVisibleAndValid }
            val target = lastFocusedByZone[ControllerFocusZone.Content]?.let { id ->
                contentNodes.firstOrNull { it.id == id }
            } ?: contentNodes.firstOrNull()
            if (target != null) {
                focusNodeInternal(target, triggerScroll = true)
                return true
            }
        } else {
            manualSidebarOpen = true
            val navNodes = nodes.values.filter { it.zone == ControllerFocusZone.Navigation && it.isVisibleAndValid }
            val target = lastFocusedByZone[ControllerFocusZone.Navigation]?.let { id ->
                navNodes.firstOrNull { it.id == id }
            } ?: navNodes.firstOrNull { it.isDefaultFocus } ?: navNodes.firstOrNull()
            if (target != null) {
                focusNodeInternal(target, triggerScroll = false)
                return true
            }
        }
        return false
    }

    private fun scrollPage(up: Boolean): Boolean {
        val activeScroll = getActiveScrollable()
        val listState = activeScroll?.lazyListState
        val gridState = activeScroll?.lazyGridState
        val scrollState = activeScroll?.scrollState
        val scope = activeScroll?.scope ?: activeCoroutineScope ?: nodes.values.firstNotNullOfOrNull { it.coroutineScope } ?: return false
        val delta = if (up) -520f else 520f
        if (listState != null) {
            scope.launch {
                runCatching { listState.animateScrollBy(delta, tween(220)) }
                delay(240)
                val visibleContent = nodes.values.filter { it.zone == ControllerFocusZone.Content && it.isVisibleAndValid }
                val target = if (up) {
                    visibleContent.minByOrNull { it.boundsInRoot.top }
                } else {
                    visibleContent.maxByOrNull { it.boundsInRoot.bottom }
                }
                if (target != null) {
                    focusNodeInternal(target, triggerScroll = false)
                }
            }
            return true
        } else if (gridState != null) {
            scope.launch {
                runCatching { gridState.animateScrollBy(delta, tween(220)) }
                delay(240)
                val visibleContent = nodes.values.filter { it.zone == ControllerFocusZone.Content && it.isVisibleAndValid }
                val target = if (up) {
                    visibleContent.minByOrNull { it.boundsInRoot.top }
                } else {
                    visibleContent.maxByOrNull { it.boundsInRoot.bottom }
                }
                if (target != null) {
                    focusNodeInternal(target, triggerScroll = false)
                }
            }
            return true
        } else if (scrollState != null) {
            scope.launch {
                runCatching { scrollState.animateScrollBy(delta, tween(220)) }
            }
            return true
        }
        return false
    }

    internal fun requestSearchFromKeyboard(): Boolean = invokeGlobalHandler { it.onActionY?.invoke() == true }

    private fun invokeGlobalHandler(block: (ControllerGlobalHandlers) -> Boolean): Boolean {
        for (i in handlerStack.indices.reversed()) {
            if (block(handlerStack[i].second)) return true
        }
        return false
    }

    private fun handleContentVerticalNavigation(
        current: ControllerFocusNode,
        direction: ControllerDirection,
    ): Boolean {
        if (direction == ControllerDirection.Up) {
            _isTopBarVisibleByScroll.value = true
        } else if (direction == ControllerDirection.Down && isHomeTabActive) {
            _isTopBarVisibleByScroll.value = false
        }

        // Settings Column Isolation: Up and Down stay strictly within current column
        val isCurrentSettingsSidebar = current.groupKey == "settings_sidebar" || current.id.startsWith("settings_sidebar_")
        val isCurrentSettingsContent = current.groupKey == "settings_content" || (current.id.startsWith("settings_") && !isCurrentSettingsSidebar)

        if (isCurrentSettingsSidebar || isCurrentSettingsContent) {
            val columnNodes = nodes.values.filter {
                it.zone == ControllerFocusZone.Content &&
                    it.isVisibleAndValid &&
                    (if (isCurrentSettingsSidebar) (it.groupKey == "settings_sidebar" || it.id.startsWith("settings_sidebar_"))
                     else (it.groupKey == "settings_content" || (it.id.startsWith("settings_") && !it.id.startsWith("settings_sidebar_")))) &&
                    it.id != current.id
            }
            val target = if (direction == ControllerDirection.Down) {
                columnNodes.filter { it.boundsInRoot.top >= current.boundsInRoot.bottom - 10f || it.boundsInRoot.center.y > current.boundsInRoot.center.y + 10f }
                    .minByOrNull { it.boundsInRoot.top }
            } else {
                columnNodes.filter { it.boundsInRoot.bottom <= current.boundsInRoot.top + 10f || it.boundsInRoot.center.y < current.boundsInRoot.center.y - 10f }
                    .maxByOrNull { it.boundsInRoot.bottom }
            }
            if (target != null) {
                focusNodeInternal(target, triggerScroll = true, direction = direction)
                return true
            }
            return true
        }

        if (direction == ControllerDirection.Up && current.groupKey == "folder_tabs") {
            // Category tabs sit at the very top of a catalog; Up must not scroll the grid below.
            return true
        }

        val composedRows = getComposedContentRows()

        // 1. Strict handling if currently focused on a row's chevron ("See All" arrow):
        if (current.id.startsWith("view_all_pill_")) {
            if (direction == ControllerDirection.Down) {
                // Pressing Down MUST return focus back to the poster cards in that exact same row!
                val sameRowCards = nodes.values.filter {
                    it.zone == ControllerFocusZone.Content &&
                        it.isVisibleAndValid &&
                        !it.id.startsWith("view_all_pill_") &&
                        it.boundsInRoot.top >= current.boundsInRoot.bottom - 10f &&
                        it.boundsInRoot.top <= current.boundsInRoot.bottom + 220f
                }
                val target = sameRowCards.maxByOrNull { it.boundsInRoot.center.x }
                    ?: composedRows.firstOrNull { it.centerY > current.boundsInRoot.center.y }?.nodes?.lastOrNull()
                if (target != null) {
                    focusNodeInternal(target, triggerScroll = true, direction = direction)
                    return true
                }
            } else if (direction == ControllerDirection.Up) {
                // Pressing Up from the chevron moves to a poster card in the row above!
                val rowAbove = composedRows.lastOrNull { it.bottom < current.boundsInRoot.top + 30f }
                if (rowAbove != null) {
                    val target = selectBestTargetNodeInRow(current, rowAbove)
                    if (target != null) {
                        focusNodeInternal(target, triggerScroll = true, direction = direction)
                        return true
                    }
                }
            }
        }

        val rawRowIndex = composedRows.indexOfFirst { row -> row.nodes.any { it.id == current.id } }
        val effectiveRowIndex = if (rawRowIndex != -1) {
            rawRowIndex
        } else {
            val currentCenterY = current.boundsInRoot.center.y
            composedRows.indices.minByOrNull { abs(composedRows[it].centerY - currentCenterY) } ?: 0
        }
        val currentRow = composedRows[effectiveRowIndex]

        // 2. Strict Rule for Row Header Chevrons:
        // A row's chevron can be focused when:
        // (1) The user is currently focused on the very last (rightmost) poster card of that exact same row, AND
        // (2) The user presses Up.
        if (direction == ControllerDirection.Up && !current.id.startsWith("view_all_pill_")) {
            val isFarRightCard = (
                current.id == currentRow.nodes.lastOrNull()?.id ||
                (current.rowItemIndex >= 0 && current.rowTotalCount > 0 && current.rowItemIndex == current.rowTotalCount - 1) ||
                currentRow.nodes.none { it.boundsInRoot.center.x > current.boundsInRoot.center.x + 15f }
            )
            if (isFarRightCard) {
                val chevrons = nodes.values.filter {
                    it.zone == ControllerFocusZone.Content && it.isVisibleAndValid && it.id.startsWith("view_all_pill_")
                }
                val chevronAbove = chevrons.firstOrNull {
                    it.boundsInRoot.bottom <= current.boundsInRoot.top + 35f &&
                        it.boundsInRoot.top >= current.boundsInRoot.top - 180f
                }
                if (chevronAbove != null) {
                    focusNodeInternal(chevronAbove, triggerScroll = true, direction = direction)
                    return true
                }
            }
        }

        val activeScroll = getActiveScrollable()
        val listState = activeScroll?.lazyListState
        val gridState = activeScroll?.lazyGridState
        val scrollState = activeScroll?.scrollState
        val scope = activeScroll?.scope ?: activeCoroutineScope ?: current.coroutineScope
        val alignsItems = activeScroll?.alignFocusedItemToStart == true
        if (alignsItems && activeScroll?.moveToAdjacentItem(current, direction) == true) return true

        if (direction == ControllerDirection.Down) {
            if (isHomeTabActive) {
                _isTopBarVisibleByScroll.value = false
            }
            if (effectiveRowIndex < composedRows.lastIndex) {
                val nextRow = composedRows[effectiveRowIndex + 1]
                val targetNode = selectBestTargetNodeInRow(current, nextRow)
                if (targetNode != null) {
                    focusNodeInternal(targetNode, triggerScroll = true, direction = direction)
                    return true
                }
            }

            if (alignsItems) return true

            val canScrollDown = (listState != null && listState.canScrollForward) ||
                (gridState != null && gridState.canScrollForward) ||
                (scrollState != null && scrollState.canScrollForward)

            if (canScrollDown && scope != null) {
                // A held direction must not restart an in-flight scroll: cancelling the animation
                // on every key repeat kept focus on a row that was about to be recycled, so the
                // selection vanished and navigation crawled.
                if (activeVerticalScrollJob?.isActive == true) return true
                val vh = listState?.layoutInfo?.viewportSize?.height?.toFloat()
                    ?: gridState?.layoutInfo?.viewportSize?.height?.toFloat()
                    ?: 900f
                val scaleFactor = (vh / 900f).coerceIn(0.85f, 1.6f)
                val scrollDistance = (currentRow.bottom - currentRow.top + 160f * scaleFactor).coerceIn(380f * scaleFactor, 540f * scaleFactor)

                activeVerticalScrollJob?.cancel()
                activeVerticalScrollJob = scope.launch {
                    val fallbackSpec = tween<Float>(200, easing = FastOutSlowInEasing)
                    if (listState != null) {
                        runCatching { listState.animateScrollBy(scrollDistance, fallbackSpec) }
                    } else if (gridState != null) {
                        runCatching { gridState.animateScrollBy(scrollDistance, fallbackSpec) }
                    } else if (scrollState != null) {
                        runCatching { scrollState.animateScrollBy(scrollDistance, fallbackSpec) }
                    }
                    delay(220)
                    val refreshedRows = getComposedContentRows()
                    val currentInRefreshed = refreshedRows.indexOfFirst { r ->
                        (currentRow.rowLazyListState != null && r.rowLazyListState === currentRow.rowLazyListState) ||
                        (!currentRow.groupKey.isNullOrEmpty() && r.groupKey == currentRow.groupKey) ||
                        r.nodes.any { n -> currentRow.nodes.any { it.id == n.id } }
                    }
                    val targetRow = if (currentInRefreshed != -1 && currentInRefreshed < refreshedRows.lastIndex) {
                        refreshedRows[currentInRefreshed + 1]
                    } else {
                        refreshedRows.lastOrNull()
                    }
                    val target = targetRow?.let { selectBestTargetNodeInRow(current, it) }
                    if (target != null) {
                        focusNodeInternal(target, triggerScroll = true, suppressVerticalScroll = false, direction = direction)
                    } else {
                        ensureValidFocus()
                    }
                }
                return true
            }
            return true
        } else if (direction == ControllerDirection.Up) {
            // The Home hero lives outside the shelf rows; focus it explicitly when the user moves
            // up from the first row so Up reaches "View Details" before the top bar.
            if (effectiveRowIndex <= 0) {
                val heroNode = nodes.values.firstOrNull {
                    it.groupKey == "home_hero" &&
                        it.isVisibleAndValid &&
                        it.boundsInRoot.center.y < current.boundsInRoot.center.y - 8f
                }
                if (heroNode != null) {
                    focusNodeInternal(heroNode, triggerScroll = true, direction = direction)
                    return true
                }
            }
            if (effectiveRowIndex > 0) {
                val prevRow = composedRows[effectiveRowIndex - 1]
                val targetNode = selectBestTargetNodeInRow(current, prevRow)
                if (targetNode != null) {
                    focusNodeInternal(targetNode, triggerScroll = true, direction = direction)
                    return true
                }
            }

            val canScrollUp = !alignsItems && (
                (listState != null && listState.canScrollBackward) ||
                    (gridState != null && gridState.canScrollBackward) ||
                    (scrollState != null && scrollState.canScrollBackward)
                )

            if (canScrollUp && scope != null) {
                if (activeVerticalScrollJob?.isActive == true) return true
                val vh = listState?.layoutInfo?.viewportSize?.height?.toFloat()
                    ?: gridState?.layoutInfo?.viewportSize?.height?.toFloat()
                    ?: 900f
                val scaleFactor = (vh / 900f).coerceIn(0.85f, 1.6f)
                val scrollDistance = (currentRow.bottom - currentRow.top + 160f * scaleFactor).coerceIn(380f * scaleFactor, 540f * scaleFactor)

                val isAtTopBoundary = (listState != null && listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset <= scrollDistance) ||
                    (gridState != null && gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset <= scrollDistance) ||
                    (scrollState != null && scrollState.value <= scrollDistance)

                activeVerticalScrollJob?.cancel()
                activeVerticalScrollJob = scope.launch {
                    if (isAtTopBoundary) {
                        if (listState != null) runCatching { listState.animateScrollToItem(0, 0) }
                        else if (gridState != null) runCatching { gridState.animateScrollToItem(0, 0) }
                        else if (scrollState != null) runCatching { scrollState.animateScrollTo(0) }
                    } else {
                        val fallbackSpec = tween<Float>(200, easing = FastOutSlowInEasing)
                        if (listState != null) runCatching { listState.animateScrollBy(-scrollDistance, fallbackSpec) }
                        else if (gridState != null) runCatching { gridState.animateScrollBy(-scrollDistance, fallbackSpec) }
                        else if (scrollState != null) runCatching { scrollState.animateScrollBy(-scrollDistance, fallbackSpec) }
                    }
                    delay(220)
                    val refreshedRows = getComposedContentRows()
                    val currentInRefreshed = refreshedRows.indexOfFirst { r ->
                        (currentRow.rowLazyListState != null && r.rowLazyListState === currentRow.rowLazyListState) ||
                        (!currentRow.groupKey.isNullOrEmpty() && r.groupKey == currentRow.groupKey) ||
                        r.nodes.any { n -> currentRow.nodes.any { it.id == n.id } }
                    }
                    val targetRow = if (currentInRefreshed > 0) {
                        refreshedRows[currentInRefreshed - 1]
                    } else {
                        refreshedRows.firstOrNull()
                    }
                    val target = targetRow?.let { selectBestTargetNodeInRow(current, it) }
                    if (target != null) {
                        focusNodeInternal(target, triggerScroll = true, suppressVerticalScroll = false, direction = direction)
                    } else {
                        ensureValidFocus()
                    }
                }
                return true
            }

            val navNodes = nodes.values.filter { it.zone == ControllerFocusZone.Navigation && it.isVisibleAndValid }
            if (navNodes.isNotEmpty()) {
                val target = navNodes.firstOrNull { it.isDefaultFocus }
                    ?: lastFocusedByZone[ControllerFocusZone.Navigation]?.let { id -> navNodes.firstOrNull { it.id == id } }
                    ?: navNodes.minByOrNull { abs(it.boundsInRoot.center.x - current.boundsInRoot.center.x) }
                if (target != null) {
                    if (target.groupKey == "top_nav") manualSidebarOpen = true
                    focusNodeInternal(target, triggerScroll = false, direction = direction)
                    return true
                }
            }
            return true
        }

        return false
    }

    private fun handleNavigate(direction: ControllerDirection): Boolean {
        val overlayNodes = nodes.values.filter { it.zone == ControllerFocusZone.Overlay && it.isVisibleAndValid }
        if (alignedShelfLayoutJob?.isActive == true &&
            overlayNodes.isEmpty() &&
            (direction == ControllerDirection.Up || direction == ControllerDirection.Down)
        ) {
            pendingShelfDirections.addLast(direction)
            return true
        }
        hasUserNavigatedOnCurrentRoute = true
        lastNavigationDirection = direction
        if (PlatformVirtualKeyboard.isKeyboardActive) {
            PlatformVirtualKeyboard.hide()
        }
        val activeZone = if (overlayNodes.isNotEmpty()) {
            ControllerFocusZone.Overlay
        } else {
            val current = _focusedNodeId.value?.let { nodes[it] }?.takeIf { it.isVisibleAndValid }
            if (current == null) {
                return ensureValidFocus()
            }
            current.zone
        }

        val current = _focusedNodeId.value?.let { nodes[it] }?.takeIf { it.isVisibleAndValid && it.zone == activeZone }
            ?: run {
                return ensureValidFocus()
            }

        // Check custom node directional overrides first
        val customHandled = when (direction) {
            ControllerDirection.Up -> current.onMoveUp?.invoke() == true
            ControllerDirection.Down -> current.onMoveDown?.invoke() == true
            ControllerDirection.Left -> current.onMoveLeft?.invoke() == true
            ControllerDirection.Right -> current.onMoveRight?.invoke() == true
        }
        if (customHandled) return true

        // Deterministic Netflix/Android TV row navigation for Content zone Up and Down
        if (activeZone == ControllerFocusZone.Content &&
            (direction == ControllerDirection.Down || direction == ControllerDirection.Up)
        ) {
            return handleContentVerticalNavigation(current, direction)
        }

        // Settings Lateral Navigation: Always allow seamless handoff between Sidebar (left) and Content (right)
        if (activeZone == ControllerFocusZone.Content) {
            val isCurrentSettingsSidebar = current.groupKey == "settings_sidebar" || current.id.startsWith("settings_sidebar_")
            val isCurrentSettingsContent = current.groupKey == "settings_content" || (current.id.startsWith("settings_") && !isCurrentSettingsSidebar)

            if (isCurrentSettingsSidebar && direction == ControllerDirection.Right) {
                val contentNodes = nodes.values.filter {
                    it.zone == ControllerFocusZone.Content &&
                        it.isVisibleAndValid &&
                        (it.groupKey == "settings_content" || (it.id.startsWith("settings_") && !it.id.startsWith("settings_sidebar_")))
                }
                if (contentNodes.isNotEmpty()) {
                    val target = contentNodes.minByOrNull { it.boundsInRoot.top }
                        ?: contentNodes.first()
                    focusNodeInternal(target, triggerScroll = true, direction = direction)
                    return true
                }
            } else if (isCurrentSettingsContent && direction == ControllerDirection.Left) {
                // First check if there is an inner sibling item to the left within settings_content (e.g. chips, segmented buttons)
                val leftInnerNodes = nodes.values.filter {
                    it.zone == ControllerFocusZone.Content &&
                        it.isVisibleAndValid &&
                        (it.groupKey == "settings_content" || (it.id.startsWith("settings_") && !it.id.startsWith("settings_sidebar_"))) &&
                        it.boundsInRoot.center.x < current.boundsInRoot.center.x - 10f &&
                        abs(it.boundsInRoot.center.y - current.boundsInRoot.center.y) < 36f
                }
                if (leftInnerNodes.isNotEmpty()) {
                    val nextLeft = leftInnerNodes.maxByOrNull { it.boundsInRoot.center.x }
                    if (nextLeft != null) {
                        focusNodeInternal(nextLeft, triggerScroll = true, direction = direction)
                        return true
                    }
                }

                // If at the left edge of content, transition immediately to settings_sidebar
                val sidebarNodes = nodes.values.filter {
                    it.zone == ControllerFocusZone.Content &&
                        it.isVisibleAndValid &&
                        (it.groupKey == "settings_sidebar" || it.id.startsWith("settings_sidebar_"))
                }
                if (sidebarNodes.isNotEmpty()) {
                    val target = sidebarNodes.minByOrNull { abs(it.boundsInRoot.center.y - current.boundsInRoot.center.y) }
                        ?: sidebarNodes.first()
                    focusNodeInternal(target, triggerScroll = false, direction = direction)
                    return true
                }
            }
        }

        // If currently focused on a View All pill and pressing Left, return to that shelf row's rightmost card
        if (activeZone == ControllerFocusZone.Content && current.id.startsWith("view_all_pill_") && direction == ControllerDirection.Left) {
            val contentNodes = nodes.values.filter { it.zone == ControllerFocusZone.Content && it.isVisibleAndValid && !it.id.startsWith("view_all_pill_") }
            val sameRowCard = contentNodes.filter { it.boundsInRoot.top >= current.boundsInRoot.bottom - 10f && it.boundsInRoot.top <= current.boundsInRoot.bottom + 140f }
                .maxByOrNull { it.boundsInRoot.center.x }
            if (sameRowCard != null) {
                focusNodeInternal(sameRowCard, triggerScroll = true, direction = direction)
                return true
            }
        }

        val zoneCandidates = nodes.values.filter {
            it.zone == activeZone && it.isVisibleAndValid && it.id != current.id
        }

        val nextInZone = findBestSpatialCandidate(current, zoneCandidates, direction)
        if (nextInZone != null) {
            val isHorizontal = direction == ControllerDirection.Left || direction == ControllerDirection.Right
            val isSameRow = isHorizontal && (
                (current.rowLazyListState != null && current.rowLazyListState === nextInZone.rowLazyListState) ||
                (current.groupKey != null && current.groupKey == nextInZone.groupKey) ||
                abs(current.boundsInRoot.center.y - nextInZone.boundsInRoot.center.y) < 80f
            )
            focusNodeInternal(nextInZone, triggerScroll = true, suppressVerticalScroll = isSameRow, direction = direction)
            return true
        }

        // If on the rightmost card of a shelf and pressing Right, check if we can focus the row's Explore More / chevron pill
        if (direction == ControllerDirection.Right && !current.id.startsWith("view_all_pill_")) {
            val chevrons = nodes.values.filter {
                it.zone == ControllerFocusZone.Content && it.isVisibleAndValid && it.id.startsWith("view_all_pill_")
            }
            val chevron = chevrons.firstOrNull {
                it.boundsInRoot.bottom <= current.boundsInRoot.top + 35f &&
                    it.boundsInRoot.top >= current.boundsInRoot.top - 180f &&
                    it.boundsInRoot.center.x >= current.boundsInRoot.center.x - 50f
            }
            val rowCardsToRight = nodes.values.filter {
                it.zone == ControllerFocusZone.Content &&
                    it.isVisibleAndValid &&
                    !it.id.startsWith("view_all_pill_") &&
                    it.groupKey == current.groupKey &&
                    it.boundsInRoot.center.x > current.boundsInRoot.center.x + 10f
            }
            if (chevron != null && rowCardsToRight.isEmpty() && (current.rowLazyListState == null || !current.rowLazyListState!!.canScrollForward)) {
                focusNodeInternal(chevron, triggerScroll = true, direction = direction)
                return true
            }
        }

        // If moving Left or Right at the edge of a horizontal LazyRow shelf, scroll the LazyRow to reveal more items!
        if ((direction == ControllerDirection.Right || direction == ControllerDirection.Left) &&
            current.rowLazyListState != null
        ) {
            val rowState = current.rowLazyListState!!
            val canScroll = if (direction == ControllerDirection.Right) {
                rowState.canScrollForward
            } else {
                rowState.canScrollBackward
            }
            if (canScroll) {
                val scope = current.coroutineScope ?: activeCoroutineScope
                if (scope != null) {
                    if (direction == ControllerDirection.Left && (rowState.firstVisibleItemIndex == 0 || rowState.layoutInfo.visibleItemsInfo.firstOrNull()?.index == 0)) {
                        scope.launch {
                            runCatching { rowState.animateScrollToItem(0, 0) }
                        }
                        return true
                    }
                    val groupKey = current.groupKey
                    val layoutInfo = rowState.layoutInfo
                    val viewportWidth = layoutInfo.viewportSize.width.toFloat().takeIf { it > 100f }
                        ?: (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset).toFloat().takeIf { it > 100f }
                        ?: 1920f
                    val safeLeft = max(layoutInfo.beforeContentPadding.toFloat(), viewportWidth * 0.035f)
                    val safeRight = (viewportWidth - max(layoutInfo.afterContentPadding.toFloat(), viewportWidth * 0.035f)).coerceAtLeast(safeLeft + 120f)
                    val unclippedCurrent = if (current.unclippedBoundsInRoot.width > 2f) current.unclippedBoundsInRoot else current.boundsInRoot

                    val scrollDelta = if (direction == ControllerDirection.Right) {
                        val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()
                        val cardWidth = lastVisible?.size?.toFloat()
                            ?: unclippedCurrent.width.takeIf { it > 50f }
                            ?: 240f
                        val gap = 16f
                        val lastEnd = unclippedCurrent.right.coerceAtLeast(safeRight)
                        val overflow = (lastEnd - safeRight).coerceAtLeast(0f)
                        (overflow + cardWidth + gap + 24f)
                    } else {
                        val firstVisible = layoutInfo.visibleItemsInfo.firstOrNull()
                        val cardWidth = firstVisible?.size?.toFloat()
                            ?: unclippedCurrent.width.takeIf { it > 50f }
                            ?: 240f
                        val gap = 16f
                        val firstStart = unclippedCurrent.left.coerceAtMost(safeLeft)
                        val underflow = (safeLeft - firstStart).coerceAtLeast(0f)
                        -(underflow + cardWidth + gap + 24f)
                    }

                    activeHorizontalScrollJob?.cancel()
                    activeHorizontalScrollJob = scope.launch {
                        runCatching { rowState.animateScrollBy(scrollDelta, tween(105, easing = SnappyEaseOut)) }
                        for (attempt in 0..6) {
                            delay(30)
                            val refreshed = nodes.values.filter {
                                it.zone == activeZone &&
                                    it.isVisibleAndValid &&
                                    it.id != current.id &&
                                    (groupKey == null || it.groupKey == groupKey)
                            }
                            val newlyVisible = findBestSpatialCandidate(current, refreshed, direction)
                            if (newlyVisible != null) {
                                focusNodeInternal(newlyVisible, triggerScroll = true, suppressVerticalScroll = true, direction = direction)
                                break
                            }
                        }
                    }
                    return true
                }
            }
        }

        // Zone transitions between Navigation (Sidebar / TopBar) and Content
        if (activeZone == ControllerFocusZone.Content) {
            if (direction == ControllerDirection.Left) {
                // At the left edge of the content, hand focus back to the navigation rail. This is
                // the desktop counterpart of a sidebar: Left leaves a poster row and selects the
                // rail item closest to the current card.
                val navigationNodes = nodes.values.filter {
                    it.zone == ControllerFocusZone.Navigation && it.isVisibleAndValid && it.groupKey != "top_nav"
                }
                if (navigationNodes.isNotEmpty()) {
                    val target = navigationNodes.firstOrNull { it.isDefaultFocus }
                        ?: navigationNodes.minByOrNull {
                            abs(it.boundsInRoot.center.y - current.boundsInRoot.center.y)
                        }
                    if (target != null) {
                        manualSidebarOpen = true
                        focusNodeInternal(target, triggerScroll = false, direction = direction)
                        return true
                    }
                }
                return true
            } else if (direction == ControllerDirection.Up) {
                // First check if vertical list can scroll up to reveal upper content/hero
                val activeScroll = getActiveScrollable()
                val listState = activeScroll?.lazyListState
                val scrollState = activeScroll?.scrollState
                val canScrollUp = (listState != null && listState.canScrollBackward) ||
                    (scrollState != null && scrollState.canScrollBackward)
                if (canScrollUp) {
                    val scope = activeScroll?.scope ?: activeCoroutineScope ?: current.coroutineScope
                    if (scope != null) {
                        scope.launch {
                            if (listState != null) {
                                runCatching { listState.animateScrollBy(-360f, tween(160)) }
                            } else if (scrollState != null) {
                                runCatching { scrollState.animateScrollBy(-360f, tween(160)) }
                            }
                            delay(180)
                            val refreshed = nodes.values.filter {
                                it.zone == ControllerFocusZone.Content && it.isVisibleAndValid && it.id != current.id
                            }
                            val candidate = findBestSpatialCandidate(current, refreshed, ControllerDirection.Up)
                            if (candidate != null) {
                                focusNodeInternal(candidate, triggerScroll = true)
                            }
                        }
                        return true
                    }
                }
                // At the top of the content, Up enters the horizontal HTPC navigation.
                val topNav = nodes.values.filter {
                    it.zone == ControllerFocusZone.Navigation && it.groupKey == "top_nav" && it.isVisibleAndValid
                }
                val navTarget = topNav.firstOrNull { it.isDefaultFocus } ?: topNav.minByOrNull {
                    abs(it.boundsInRoot.center.x - current.boundsInRoot.center.x)
                }
                if (navTarget != null) {
                    manualSidebarOpen = true
                    focusNodeInternal(navTarget, triggerScroll = false, direction = direction)
                }
                return true
            } else if (direction == ControllerDirection.Down) {
                // Scroll vertical container down to compose the next shelf/row
                val activeScroll = getActiveScrollable()
                val listState = activeScroll?.lazyListState
                val scrollState = activeScroll?.scrollState
                val canScrollDown = (listState != null && listState.canScrollForward) ||
                    (scrollState != null && scrollState.canScrollForward)
                if (canScrollDown) {
                    val scope = activeScroll?.scope ?: activeCoroutineScope ?: current.coroutineScope
                    if (scope != null) {
                        scope.launch {
                            if (listState != null) {
                                runCatching { listState.animateScrollBy(360f, tween(160)) }
                            } else if (scrollState != null) {
                                runCatching { scrollState.animateScrollBy(360f, tween(160)) }
                            }
                            delay(180)
                            val refreshed = nodes.values.filter {
                                it.zone == ControllerFocusZone.Content && it.isVisibleAndValid && it.id != current.id
                            }
                            val candidate = findBestSpatialCandidate(current, refreshed, ControllerDirection.Down)
                            if (candidate != null) {
                                focusNodeInternal(candidate, triggerScroll = true)
                            }
                        }
                        return true
                    }
                }
            }
        } else if (activeZone == ControllerFocusZone.Navigation) {
            val isTopBar = current.groupKey == "top_nav" || current.id.startsWith("top_nav_")
            if (direction == ControllerDirection.Down || (!isTopBar && direction == ControllerDirection.Right)) {
                val contentNodes = nodes.values.filter { it.zone == ControllerFocusZone.Content && it.isVisibleAndValid }
                if (contentNodes.isNotEmpty()) {
                    val rememberedId = lastFocusedByZone[ControllerFocusZone.Content]
                    val target = rememberedId?.let { id -> contentNodes.firstOrNull { it.id == id } }
                        ?: contentNodes.filter { it.isDefaultFocus }
                            .minWithOrNull(
                                compareBy<ControllerFocusNode> { (it.boundsInRoot.top / 32f).toInt() }
                                    .thenBy { it.boundsInRoot.left },
                            )
                        ?: contentNodes.minWithOrNull(compareBy({ it.boundsInRoot.top }, { it.boundsInRoot.left }))
                    if (target != null) {
                        focusNodeInternal(target, triggerScroll = true)
                        return true
                    }
                }
            }
            if (isTopBar && direction == ControllerDirection.Down && deferNavigationToCompose) {
                dismissTvNavigation()
                return false
            }
            // Left/Up at the rail edge stay in the rail instead of leaking to Compose's focus
            // search, which would select an unrelated focusable.
            if (direction == ControllerDirection.Left || direction == ControllerDirection.Up) {
                return true
            }
        }

        // At the edge of a content row (e.g. the last poster of a shelf) consume horizontal input
        // instead of leaking to Compose's focus search: the fallback moved an invisible Compose
        // focus and made the spatial ring blink on and off at the end of the row.
        if (activeZone == ControllerFocusZone.Content &&
            (direction == ControllerDirection.Left || direction == ControllerDirection.Right)
        ) {
            return true
        }

        return false
    }

    private fun findBestSpatialCandidate(
        current: ControllerFocusNode,
        candidates: List<ControllerFocusNode>,
        direction: ControllerDirection,
    ): ControllerFocusNode? {
        val from = if (current.rowLazyListState != null && current.unclippedBoundsInRoot.width > 2f) {
            current.unclippedBoundsInRoot
        } else {
            current.boundsInRoot
        }
        val fromCenter = from.center

        if (direction == ControllerDirection.Left || direction == ControllerDirection.Right) {
            // 1. First look for candidates in the same groupKey or vertically overlapping row
            val sameRowCandidates = candidates.filter { candidate ->
                val to = if (candidate.rowLazyListState != null && candidate.unclippedBoundsInRoot.width > 2f) {
                    candidate.unclippedBoundsInRoot
                } else {
                    candidate.boundsInRoot
                }
                val toCenter = to.center
                val isCorrectHorizontalDir = if (direction == ControllerDirection.Right) {
                    toCenter.x > fromCenter.x + 8f
                } else {
                    toCenter.x < fromCenter.x - 8f
                }
                if (!isCorrectHorizontalDir) return@filter false

                val sameGroup = current.groupKey != null && current.groupKey == candidate.groupKey &&
                    abs(toCenter.y - fromCenter.y) < max(from.height, to.height) * 0.85f
                val verticalOverlap = min(from.bottom, to.bottom) - max(from.top, to.top)
                val minHeight = min(from.height, to.height).coerceAtLeast(1f)
                sameGroup || (verticalOverlap / minHeight) >= 0.25f || abs(toCenter.y - fromCenter.y) <= 36f
            }

            if (sameRowCandidates.isNotEmpty()) {
                return sameRowCandidates.minByOrNull { candidate ->
                    val to = if (candidate.rowLazyListState != null && candidate.unclippedBoundsInRoot.width > 2f) {
                        candidate.unclippedBoundsInRoot
                    } else {
                        candidate.boundsInRoot
                    }
                    val toCenter = to.center
                    val dx = abs(toCenter.x - fromCenter.x)
                    val dy = abs(toCenter.y - fromCenter.y)
                    val groupBonus = if (current.groupKey != null && current.groupKey == candidate.groupKey) -50f else 0f
                    dx + dy * 3.5f + groupBonus
                }
            }
            return null
        }

        // Up or Down navigation
        val directionalCandidates = candidates.filter { candidate ->
            val isChevron = candidate.id.startsWith("view_all_pill_")
            if (isChevron) {
                // Chevrons are ONLY reachable when direction is Up AND current is on the far-right (last) card of that row
                if (direction == ControllerDirection.Up) {
                    val isCurrentChevron = current.id.startsWith("view_all_pill_")
                    val isFarRightCard = !isCurrentChevron && (
                        (current.rowItemIndex >= 0 && current.rowTotalCount > 0 && current.rowItemIndex == current.rowTotalCount - 1) ||
                        candidates.none { other ->
                            other.groupKey != null && other.groupKey == current.groupKey &&
                                other.boundsInRoot.center.x > fromCenter.x + 10f
                        }
                    )
                    val to = candidate.boundsInRoot
                    val isDirectlyAbove = to.center.y < fromCenter.y - 14f && abs(to.center.y - fromCenter.y) < 320f
                    if (!isFarRightCard || !isDirectlyAbove) return@filter false
                } else {
                    // Down navigation never targets a chevron
                    return@filter false
                }
            }

            // If current IS a chevron, pressing Down must return straight back to that row's cards
            if (current.id.startsWith("view_all_pill_") && direction == ControllerDirection.Down) {
                if (isChevron) return@filter false
            }

            val to = candidate.boundsInRoot
            val toCenter = to.center
            if (direction == ControllerDirection.Down) {
                toCenter.y > fromCenter.y + 14f && !(current.groupKey != null && current.groupKey == candidate.groupKey && abs(toCenter.y - fromCenter.y) < from.height * 0.6f)
            } else {
                toCenter.y < fromCenter.y - 14f && !(current.groupKey != null && current.groupKey == candidate.groupKey && abs(toCenter.y - fromCenter.y) < from.height * 0.6f)
            }
        }

        if (directionalCandidates.isEmpty()) return null

        // Find the closest vertical row/band in that direction first
        val nearestVerticalDistance = directionalCandidates.minOf { candidate ->
            val to = candidate.boundsInRoot
            if (direction == ControllerDirection.Down) {
                max(0f, to.top - from.bottom) + abs(to.center.y - fromCenter.y) * 0.35f
            } else {
                max(0f, from.top - to.bottom) + abs(fromCenter.y - to.center.y) * 0.35f
            }
        }

        // Consider candidates in the nearest vertical band (within a reasonable vertical tolerance)
        val bandTolerance = 110f
        val bandCandidates = directionalCandidates.filter { candidate ->
            val to = candidate.boundsInRoot
            val vDist = if (direction == ControllerDirection.Down) {
                max(0f, to.top - from.bottom) + abs(to.center.y - fromCenter.y) * 0.35f
            } else {
                max(0f, from.top - to.bottom) + abs(fromCenter.y - to.center.y) * 0.35f
            }
            vDist <= nearestVerticalDistance + bandTolerance
        }

        // If the target band belongs to a groupKey where we have a remembered focused node (and it's a horizontal shelf, not a multi-row grid), prefer the remembered node or closest X
        val bestBandCandidate = bandCandidates.minByOrNull { candidate ->
            val to = candidate.boundsInRoot
            val dy = abs(to.center.y - fromCenter.y)
            val dx = abs(to.center.x - fromCenter.x)
            val horizontalOverlap = max(0f, min(from.right, to.right) - max(from.left, to.left))
            val overlapBonus = if (horizontalOverlap > 0f) -60f else 0f
            dy * 2.2f + dx * 0.85f + overlapBonus
        }

        return bestBandCandidate
    }
}

private var autoControllerNodeCounter = 0L

/**
 * Registers global/screen-level controller action handlers for the active composition scope.
 */
@Composable
fun RegisterControllerHandler(
    key: String = "",
    screenContext: ControllerScreenContext? = null,
    onBack: (() -> Boolean)? = null,
    onBumperLeft: (() -> Boolean)? = null,
    onBumperRight: (() -> Boolean)? = null,
    onShoulderLeft: (() -> Boolean)? = null,
    onShoulderRight: (() -> Boolean)? = null,
    onTriggerLeft: (() -> Boolean)? = null,
    onTriggerRight: (() -> Boolean)? = null,
    onActionX: (() -> Boolean)? = null,
    onActionY: (() -> Boolean)? = null,
    onSecondaryAction: (() -> Boolean)? = null,
    onTertiaryAction: (() -> Boolean)? = null,
    onViewButton: (() -> Boolean)? = null,
    onMenuButton: (() -> Boolean)? = null,
    onViewAction: (() -> Boolean)? = null,
    onMenuAction: (() -> Boolean)? = null,
    onEnterNavigationZone: (() -> Unit)? = null,
    onExitNavigationZone: (() -> Unit)? = null,
    onSelect: (() -> Boolean)? = null,
    onRightStick: (() -> Boolean)? = null,
) {
    val effectiveKey = remember(key) {
        key.ifEmpty { "controller_handler_${++autoControllerNodeCounter}" }
    }
    val latestBack by rememberUpdatedState(onBack)
    val latestLB by rememberUpdatedState(onBumperLeft ?: onShoulderLeft)
    val latestRB by rememberUpdatedState(onBumperRight ?: onShoulderRight)
    val latestLT by rememberUpdatedState(onTriggerLeft)
    val latestRT by rememberUpdatedState(onTriggerRight)
    val latestX by rememberUpdatedState(onActionX ?: onSecondaryAction)
    val latestY by rememberUpdatedState(onActionY ?: onTertiaryAction)
    val latestView by rememberUpdatedState(onViewButton ?: onViewAction)
    val latestMenu by rememberUpdatedState(onMenuButton ?: onMenuAction)
    val latestEnterNav by rememberUpdatedState(onEnterNavigationZone)
    val latestExitNav by rememberUpdatedState(onExitNavigationZone)
    val latestSelect by rememberUpdatedState(onSelect)
    val latestRightStick by rememberUpdatedState(onRightStick)

    LaunchedEffect(screenContext) {
        if (screenContext != null) {
            ControllerManager.updateScreenContext(screenContext)
        }
    }

    DisposableEffect(effectiveKey) {
        ControllerFocusEngine.registerGlobalHandlers(
            key = effectiveKey,
            handlers = ControllerGlobalHandlers(
                onBack = { latestBack?.invoke() == true },
                onBumperLeft = { latestLB?.invoke() == true },
                onBumperRight = { latestRB?.invoke() == true },
                onRightStick = { latestRightStick?.invoke() == true },
                onTriggerLeft = { latestLT?.invoke() == true },
                onTriggerRight = { latestRT?.invoke() == true },
                onActionX = { latestX?.invoke() == true },
                onActionY = { latestY?.invoke() == true },
                onViewButton = { latestView?.invoke() == true },
                onMenuButton = { latestMenu?.invoke() == true },
                onEnterNavigationZone = { latestEnterNav?.invoke() },
                onExitNavigationZone = { latestExitNav?.invoke() },
                onSelect = { latestSelect?.invoke() == true },
            ),
        )
        onDispose {
            ControllerFocusEngine.unregisterGlobalHandlers(effectiveKey)
        }
    }
}

/**
 * Registers a vertical LazyListState or ScrollState so the controller spatial engine
 * can automatically scroll shelves/rows into view and handle LT/RT page jumps and RS scrolling.
 *
 * The returned modifier reports the container's on-screen viewport to the engine so scroll
 * centring accounts for headers/tab rows above the list (otherwise focused rows could land
 * behind the header and appear to lose focus).
 */
@Composable
fun RegisterControllerVerticalScroll(
    lazyListState: LazyListState? = null,
    scrollState: ScrollState? = null,
    lazyGridState: LazyGridState? = null,
    alignFocusedItemToStart: Boolean = false,
): Modifier {
    val isScreenActive = LocalScreenActive.current
    val isControllerActive = rememberIsControllerNavigationActive()
    val scope = rememberCoroutineScope()
    var focusVisibilityJob by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(lazyListState, scrollState, lazyGridState, isScreenActive, alignFocusedItemToStart) {
        if (isScreenActive) {
            ControllerFocusEngine.registerVerticalScrollable(
                lazyListState = lazyListState,
                scrollState = scrollState,
                lazyGridState = lazyGridState,
                scope = scope,
                alignFocusedItemToStart = alignFocusedItemToStart,
            )
        }
        onDispose {
            ControllerFocusEngine.unregisterVerticalScrollable(
                lazyListState = lazyListState,
                scrollState = scrollState,
                lazyGridState = lazyGridState,
            )
        }
    }
    LaunchedEffect(lazyListState, scrollState, lazyGridState, isScreenActive, isControllerActive) {
        if (!isScreenActive || !isControllerActive) return@LaunchedEffect
        var lastIndex = lazyListState?.firstVisibleItemIndex ?: lazyGridState?.firstVisibleItemIndex ?: 0
        var lastOffset = lazyListState?.firstVisibleItemScrollOffset
            ?: lazyGridState?.firstVisibleItemScrollOffset
            ?: scrollState?.value
            ?: 0
        snapshotFlow {
            val idx = lazyListState?.firstVisibleItemIndex ?: lazyGridState?.firstVisibleItemIndex ?: 0
            val off = lazyListState?.firstVisibleItemScrollOffset
                ?: lazyGridState?.firstVisibleItemScrollOffset
                ?: scrollState?.value
                ?: 0
            idx to off
        }.collect { (idx, off) ->
            val topThreshold = if (ControllerFocusEngine.isHomeTabActive) 16 else 95
            if (idx == 0 && off <= topThreshold) {
                ControllerFocusEngine.setTopBarVisibleByScroll(true)
            } else if (idx > lastIndex || (idx == lastIndex && off > lastOffset + 8)) {
                ControllerFocusEngine.setTopBarVisibleByScroll(false)
            } else if (idx < lastIndex || (idx == lastIndex && off < lastOffset - 8)) {
                ControllerFocusEngine.setTopBarVisibleByScroll(true)
            }
            // A lazy container can keep the focused item composed after it leaves the viewport,
            // which hides its ring while the list keeps scrolling. Once scrolling settles, pull the
            // selection back to the nearest visible item.
            if (ControllerManager.isNavigationActive.value) {
                focusVisibilityJob?.cancel()
                focusVisibilityJob = scope.launch {
                    delay(260)
                    ControllerFocusEngine.ensureFocusWithinActiveViewport()
                }
            }
            lastIndex = idx
            lastOffset = off
        }
    }
    return Modifier.onGloballyPositioned { coordinates ->
        if (!isScreenActive || !coordinates.isAttached) return@onGloballyPositioned
        val bounds = coordinates.boundsInRoot()
        if (bounds.height <= 0f) return@onGloballyPositioned
        ControllerFocusEngine.updateScrollableViewport(
            lazyListState = lazyListState,
            scrollState = scrollState,
            lazyGridState = lazyGridState,
            topInRoot = bounds.top,
            height = bounds.height,
            leftInRoot = bounds.left,
            width = bounds.width,
        )
    }
}

/**
 * Makes any UI element focusable and navigable by the Windows 11 Controller Spatial Navigation Engine,
 * automatically scrolling it into view when focused and drawing a high-contrast visual focus ring.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.controllerFocusable(
    id: String = "",
    zone: ControllerFocusZone? = null,
    groupKey: String? = null,
    enabled: Boolean = true,
    isDefaultFocus: Boolean = false,
    isTextInput: Boolean = false,
    shape: Shape? = null,
    cornerRadius: Dp = 12.dp,
    focusScale: Float = 1.0f,
    scaleOnFocus: Float? = null,
    posterFocus: Boolean = false,
    hideFocusRing: Boolean = false,
    focusInside: Boolean = false,
    focusBottomInset: Dp = 0.dp,
    selectLabel: String = "Select",
    actionLabel: String? = null,
    secondaryActionLabel: String? = null,
    tertiaryActionLabel: String? = null,
    onFocused: (() -> Unit)? = null,
    onSecondaryAction: (() -> Unit)? = null,
    onTertiaryAction: (() -> Unit)? = null,
    onAnalogMotion: ((Float, Float) -> Unit)? = null,
    onMoveUp: (() -> Boolean)? = null,
    onMoveDown: (() -> Boolean)? = null,
    onMoveLeft: (() -> Boolean)? = null,
    onMoveRight: (() -> Boolean)? = null,
    /** Appends the ambient group key to [id] so the same card in two rows gets distinct ids. */
    dedupeByGroup: Boolean = false,
    onSelect: () -> Unit,
): Modifier = composed {
    val ambientZone = LocalControllerFocusZone.current
    val ambientGroupKey = LocalControllerGroupKey.current
    val ambientRowState = LocalControllerRowLazyListState.current
    val effectiveId = remember(id, ambientGroupKey, dedupeByGroup) {
        val base = id.ifEmpty { "ctrl_node_${++autoControllerNodeCounter}" }
        if (dedupeByGroup && !ambientGroupKey.isNullOrEmpty()) "$base@$ambientGroupKey" else base
    }
    val effectiveSelectLabel = actionLabel ?: selectLabel
    val ringBrush = MaterialTheme.themePalette.focusRingBrush()
    val htpc = com.nuvio.app.LocalDesktopTvMode.current?.enabled == true
    val effectiveFocusScale = if (htpc) 1f else scaleOnFocus ?: focusScale
    val isControllerActive = rememberIsControllerNavigationActive()
    val isScreenActive = LocalScreenActive.current
    val effectiveEnabled = enabled && isScreenActive

    val effectiveZone = zone ?: ambientZone
    val effectiveGroupKey = groupKey ?: ambientGroupKey

    val node = remember(effectiveId) {
        ControllerFocusNode(
            id = effectiveId,
            zone = effectiveZone,
            groupKey = effectiveGroupKey,
        )
    }

    node.zone = effectiveZone
    node.groupKey = effectiveGroupKey
    node.enabled = effectiveEnabled
    node.isDefaultFocus = isDefaultFocus
    node.isTextInput = isTextInput
    node.selectLabel = effectiveSelectLabel
    node.secondaryActionLabel = secondaryActionLabel
    node.tertiaryActionLabel = tertiaryActionLabel
    node.rowLazyListState = ambientRowState

    DisposableEffect(effectiveId, effectiveEnabled) {
        if (effectiveEnabled) {
            ControllerFocusEngine.upsertNode(node)
        } else {
            ControllerFocusEngine.removeNode(node)
        }
        onDispose {
            node.layoutCoordinates = null
            ControllerFocusEngine.removeNode(node)
        }
    }

    // Fast path when no controller/keyboard navigation is active: skip coroutineScope,
    // rememberUpdatedState wrappers, focus collectors, animations, graphicsLayer, and bounds checks.
    if (!isControllerActive) {
        node.onSelect = onSelect
        node.onSecondaryAction = onSecondaryAction
        node.onTertiaryAction = onTertiaryAction
        node.onMoveUp = onMoveUp
        node.onMoveDown = onMoveDown
        node.onMoveLeft = onMoveLeft
        node.onMoveRight = onMoveRight
        node.onFocusedWithOption = onFocused?.let { cb -> { _ -> cb() } }
        node.onFocused = onFocused
        return@composed this.onGloballyPositioned { coordinates ->
            node.layoutCoordinates = coordinates
        }
    }

    val coroutineScope = rememberCoroutineScope()
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestOnSecondary by rememberUpdatedState(onSecondaryAction)
    val latestOnTertiary by rememberUpdatedState(onTertiaryAction)
    val latestOnFocused by rememberUpdatedState(onFocused)
    val latestMoveUp by rememberUpdatedState(onMoveUp)
    val latestMoveDown by rememberUpdatedState(onMoveDown)
    val latestMoveLeft by rememberUpdatedState(onMoveLeft)
    val latestMoveRight by rememberUpdatedState(onMoveRight)

    node.onSelect = { latestOnSelect() }
    node.onSecondaryAction = latestOnSecondary
    node.onTertiaryAction = latestOnTertiary
    node.onAnalogMotion = onAnalogMotion
    node.onMoveUp = latestMoveUp
    node.onMoveDown = latestMoveDown
    node.onMoveLeft = latestMoveLeft
    node.onMoveRight = latestMoveRight
    node.coroutineScope = coroutineScope
    // Posters follow the same state as the visible ring, including no-scroll focus
    // restoration and a newly composed shelf. Other nodes retain their scroll callbacks.
    node.onFocusedWithOption = if (posterFocus) null else { _ -> latestOnFocused?.invoke() }
    node.onFocused = if (posterFocus) null else ({ latestOnFocused?.invoke() })

    val isFocused by remember(effectiveId, effectiveEnabled) {
        if (!effectiveEnabled) {
            MutableStateFlow(false)
        } else {
            ControllerFocusEngine.focusedNodeId
                .map { it == effectiveId }
                .distinctUntilChanged()
        }
    }.collectAsState(initial = effectiveEnabled && ControllerFocusEngine.focusedNodeId.value == effectiveId)

    if (posterFocus && isFocused && effectiveEnabled) {
        LaunchedEffect(effectiveId) {
            if (ControllerFocusEngine.focusedNodeId.value == effectiveId) latestOnFocused?.invoke()
        }
    }

    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val libraryInset = if (isFocused && htpc && effectiveZone == ControllerFocusZone.Content &&
        ControllerManager.screenContext.value.screenType == ControllerScreenType.Library
    ) TvLibraryHintInset else 0.dp
    val focusBottomInsetPx = with(androidx.compose.ui.platform.LocalDensity.current) {
        maxOf(focusBottomInset, libraryInset).toPx()
    }
    val focusMarginPx = with(androidx.compose.ui.platform.LocalDensity.current) {
        com.nuvio.app.core.ui.TvFocusGutter.toPx()
    }
    LaunchedEffect(isFocused, focusBottomInsetPx, focusMarginPx) {
        if (isFocused && !ControllerFocusEngine.alignsFocusedItemToStart(node)) {
            val size = node.layoutCoordinates?.size
            val margin = if (htpc && !focusInside) focusMarginPx else 0f
            val bounds = if (size != null && (focusBottomInsetPx > 0f || margin > 0f)) {
                Rect(-margin, -margin, size.width + margin, size.height + maxOf(margin, focusBottomInsetPx))
            } else null
            runCatching { bringIntoViewRequester.bringIntoView(bounds) }
        }
    }

    LaunchedEffect(
        effectiveId,
        effectiveEnabled,
        effectiveZone,
        effectiveGroupKey,
        effectiveSelectLabel,
        secondaryActionLabel,
        tertiaryActionLabel,
        onSecondaryAction != null,
        onTertiaryAction != null,
    ) {
        if (effectiveEnabled) {
            ControllerFocusEngine.upsertNode(node)
        }
    }

    val isSiblingActiveInGroup by remember(effectiveGroupKey, isFocused) {
        if (isFocused || effectiveGroupKey == null) {
            MutableStateFlow(false)
        } else {
            ControllerFocusEngine.focusedNodeSnapshot
                .map { it?.groupKey == effectiveGroupKey }
                .distinctUntilChanged()
        }
    }.collectAsState(
        initial = !isFocused &&
            effectiveGroupKey != null &&
            ControllerFocusEngine.focusedNodeSnapshot.value?.groupKey == effectiveGroupKey,
    )
    val targetAlpha = if (!htpc && isSiblingActiveInGroup) 0.82f else 1f
    val animatedAlpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(durationMillis = 150),
        label = "controller_sibling_alpha",
    )

    val scale by animateFloatAsState(
        targetValue = if (isFocused) effectiveFocusScale else 1f,
        animationSpec = tween(durationMillis = if (posterFocus) {
            if (isFocused) 160 else 115
        } else if (isFocused) 125 else 100),
        label = "controller_focus_scale",
    )

    val sheenProgress by animateFloatAsState(
        targetValue = if (isFocused && !hideFocusRing) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "controller_focus_sheen",
    )

    this
        .bringIntoViewRequester(bringIntoViewRequester)
        .onGloballyPositioned { coordinates ->
            val wasUnplaced = node.layoutCoordinates == null
            node.layoutCoordinates = coordinates
            if (effectiveEnabled && (wasUnplaced || ControllerFocusEngine.awaitsLayout(effectiveId))) {
                ControllerFocusEngine.upsertNode(node)
            }
        }
        .zIndex(if (isFocused) 15f else 0f)
        .then(if (htpc && !hideFocusRing) Modifier.tvDirectionalFocus(
            shape ?: RoundedCornerShape(cornerRadius), isFocused, inside = focusInside,
        ) else Modifier)
        .graphicsLayer {
            if (scale != 1f) {
                scaleX = scale
                scaleY = scale
            }
            if (animatedAlpha != 1f) {
                alpha = animatedAlpha
            }
        }
        .drawWithContent {
            drawContent()
            if (htpc) return@drawWithContent
            if (!posterFocus && sheenProgress > 0.01f) {
                val sheenShape = shape ?: RoundedCornerShape(cornerRadius)
                val sheenPath = Path().apply {
                    addOutline(sheenShape.createOutline(size, layoutDirection, this@drawWithContent))
                }
                clipPath(sheenPath) {
                    // Subtle artwork brightening + diagonal specular sheen on cover
                    drawRect(
                        color = Color.White.copy(alpha = 0.065f * sheenProgress),
                    )
                    drawRect(
                        brush = Brush.linearGradient(
                            colorStops = arrayOf(
                                0.0f to Color.White.copy(alpha = 0.20f * sheenProgress),
                                0.28f to Color.White.copy(alpha = 0.08f * sheenProgress),
                                0.55f to Color.Transparent,
                                1.0f to Color.White.copy(alpha = 0.04f * sheenProgress),
                            ),
                            start = Offset.Zero,
                            end = Offset(size.width, size.height),
                        ),
                    )
                }
            }
            if (posterFocus && !hideFocusRing && (isFocused || sheenProgress > 0.01f)) {
                // Keep both strokes inside the layer. Sibling opacity and poster recording
                // can clip any part drawn outside it, especially on the first scaled frame.
                val progress = if (isFocused) 0.55f + 0.45f * sheenProgress else 0.55f * sheenProgress
                val stroke = 2.dp.toPx()
                val shade = 1.dp.toPx()
                val radius = cornerRadius.toPx()
                fun edge(inset: Float, width: Float, color: Color) {
                    if (size.minDimension <= inset * 2) return
                    val r = (radius - inset).coerceAtLeast(0f)
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - inset * 2, size.height - inset * 2),
                        cornerRadius = CornerRadius(r, r),
                        style = Stroke(width = width),
                    )
                }
                edge(stroke + shade / 2, shade, Color.Black.copy(alpha = 0.44f * progress))
                edge(stroke / 2, stroke, Color.White.copy(alpha = 0.96f * progress))
            } else if (!posterFocus && isFocused && !hideFocusRing) {
                // Follow the actual outline, including asymmetric shapes.
                val shadowStrokePx = 5.dp.toPx()
                val glowStrokePx = 3.5f.dp.toPx()
                val ringStrokePx = 1.6f.dp.toPx()

                if (shape != null) {
                    val outline = shape.createOutline(size, layoutDirection, this)
                    drawOutline(
                        outline = outline,
                        color = Color.Black.copy(alpha = 0.50f),
                        style = Stroke(width = shadowStrokePx),
                    )
                    drawOutline(
                        outline = outline,
                        brush = ringBrush, alpha = 0.45f,
                        style = Stroke(width = glowStrokePx),
                    )
                    drawOutline(
                        outline = outline,
                        brush = ringBrush,
                        style = Stroke(width = ringStrokePx),
                    )
                } else {
                    val radiusPx = cornerRadius.toPx()
                    val cr = CornerRadius(radiusPx, radiusPx)
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.50f),
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = cr,
                        style = Stroke(width = shadowStrokePx),
                    )
                    drawRoundRect(
                        brush = ringBrush, alpha = 0.45f,
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = cr,
                        style = Stroke(width = glowStrokePx),
                    )
                    drawRoundRect(
                        brush = ringBrush,
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = cr,
                        style = Stroke(width = ringStrokePx),
                    )
                }
            }
        }
}

/**
 * Convenience check for whether a specific controller node currently holds active spatial focus.
 */
@Composable
fun isControllerNodeFocused(id: String): Boolean {
    val isControllerActive = rememberIsControllerNavigationActive()
    if (!isControllerActive) return false
    val isFocused by remember(id) {
        ControllerFocusEngine.focusedNodeId
            .map { it == id }
            .distinctUntilChanged()
    }.collectAsState(initial = ControllerFocusEngine.focusedNodeId.value == id)
    return isFocused
}


