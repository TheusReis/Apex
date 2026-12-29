package com.nuvio.app

import com.nuvio.app.core.ui.tvDirectionalFocus
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.controller.ControllerFocusEngine
import com.nuvio.app.controller.ControllerManager
import com.nuvio.app.controller.ControllerFocusZone
import com.nuvio.app.controller.controllerFocusable
import com.nuvio.app.controller.rememberIsControllerNavigationActive
import com.nuvio.app.core.ui.NuvioAsyncImage
import com.nuvio.app.features.profiles.*
import com.nuvio.app.features.search.DockSearchClearId
import com.nuvio.app.features.search.DockSearchInputId
import com.nuvio.app.features.search.DockSearchState
import com.nuvio.app.features.search.DockSearchVoiceId
import com.nuvio.app.features.search.TvSearchInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.compose_nav_home
import nuvio.composeapp.generated.resources.compose_nav_library
import nuvio.composeapp.generated.resources.compose_nav_profile
import nuvio.composeapp.generated.resources.compose_nav_search
import org.jetbrains.compose.resources.stringResource
import kotlinx.coroutines.delay

internal val HtpcChromeHeight = 62.dp

private data class DockPalette(
    val surface: List<Color>,
    val hazeTint: Color,
    val blur: Dp,
    val edge: Color,
    val ink: Color,
    val selectedFill: Color,
    val selectedInk: Color,
    val focus: Color,
)

private fun TvDockStyle.palette(): DockPalette {
    val whiteInk = Color.White.copy(alpha = .94f)
    val whiteEdge = Color.White.copy(alpha = .15f)
    val whiteFocus = Color.White.copy(alpha = .76f)
    val selected = Color.White.copy(alpha = .18f)
    return when (this) {
        TvDockStyle.Glass -> DockPalette(
            surface = listOf(Color(0x4C35343B), Color(0x6015161B)),
            hazeTint = Color(0x601A1B20),
            blur = 13.dp,
            edge = Color.White.copy(alpha = .12f),
            ink = whiteInk,
            selectedFill = Color(0xFFEAE8F5).copy(alpha = .24f),
            selectedInk = Color.White,
            focus = whiteFocus,
        )
        TvDockStyle.DarkAcrylic -> DockPalette(listOf(Color(0xEA29282E), Color(0xEA17171C)),
            Color(0xE21B1B20), 24.dp, whiteEdge, whiteInk, selected, whiteInk, whiteFocus)
        TvDockStyle.Graphite -> DockPalette(listOf(Color(0xE22C3032), Color(0xE01C2021)),
            Color(0xA7202223), 18.dp, Color(0x446D7475), Color(0xFFC0C6C4),
            Color(0xFF414946), Color(0xFFE1F1CF), Color(0xFFB9D5AE))
        TvDockStyle.Frosted -> DockPalette(listOf(Color(0xE8F7F8F4), Color(0xE1DEE7EE)),
            Color(0xBAEBF0F4), 22.dp, Color(0xE0FFFFFF), Color(0xFF202D37),
            Color(0xFFCDDEF3), Color(0xFF17569A), Color(0xFF285B86))
    }
}
private fun HtpcTab.focusId(): String = when (this) {
    HtpcTab.Achievements -> "tv_sidebar_cinema"
    else -> "tv_sidebar_${name.lowercase()}"
}

@Composable
internal fun Modifier.tvDockSurface(hazeState: HazeState? = null): Modifier {
    val preferences = LocalTvDockConfiguration.current.preferences
    val visuals = LocalApexVisuals.current
    val glass = preferences.style == TvDockStyle.Glass
    val palette = remember(preferences.style) { preferences.style.palette() }
    val dockRadius = 24.dp
    val shape = RoundedCornerShape(dockRadius)
    return this.clip(shape)
        .then(if (hazeState == null || visuals.solidDock) Modifier else Modifier.hazeEffect(state = hazeState) {
            backgroundColor = if (preferences.style == TvDockStyle.Frosted) Color(0xFFE8EDF0) else Color(0xFF171619)
            blurRadius = palette.blur
            tints = listOf(HazeTint(palette.hazeTint))
        })
        .then(if (glass && hazeState == null && !visuals.solidDock) Modifier.background(Color(0x9914171B)) else Modifier)
        .background(Brush.linearGradient(if (visuals.solidDock) palette.surface.map { it.copy(alpha = 1f) } else palette.surface))
        .then(if (glass) Modifier.softDockOutline(palette.edge, dockRadius)
            else Modifier.border(.65.dp, palette.edge, shape))
}

private fun Modifier.softDockOutline(color: Color, cornerRadius: Dp): Modifier = drawWithCache {
    val radius = minOf(cornerRadius.toPx(), size.width / 2, size.height / 2)
    val sideWidth = .35.dp.toPx()
    val straightWidth = .65.dp.toPx()
    if (radius <= straightWidth) return@drawWithCache onDrawWithContent { drawContent() }

    // Inset the sides less than the top and bottom so the outline tapers around the curved ends.
    val outline = Path().apply {
        fillType = PathFillType.EvenOdd
        addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(radius)))
        addRoundRect(RoundRect(
            Rect(sideWidth, straightWidth, size.width - sideWidth, size.height - straightWidth),
            CornerRadius(radius - sideWidth, radius - straightWidth),
        ))
    }
    val rim = Brush.horizontalGradient(
        0f to color.copy(alpha = color.alpha * .46f),
        .2f to color,
        .8f to color,
        1f to color.copy(alpha = color.alpha * .46f),
    )
    onDrawWithContent {
        drawContent()
        drawPath(outline, rim)
    }
}

@Composable
internal fun htpcText(pt: String, en: String): String = if (Locale.current.language == "pt") pt else en

@Composable
internal fun TvModernSidebar(
    selectedTab: HtpcTab,
    onSelectTab: (HtpcTab) -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    collapseAfterMillis: Long = 2_800,
    preview: Boolean = false,
    dockSearch: DockSearchState? = null,
    searchFocusRequestCount: Int = 0,
) {
    val preferences = LocalTvDockConfiguration.current.preferences
    val visuals = LocalApexVisuals.current
    val reduced = visuals.reduceMotion
    val glass = preferences.style == TvDockStyle.Glass
    val palette = remember(preferences.style) { preferences.style.palette() }
    val bubbleBrush = remember(glass, palette.selectedFill) {
        if (glass) {
            Brush.verticalGradient(listOf(Color.White.copy(alpha = .22f), Color.White.copy(alpha = .12f)))
        } else SolidColor(palette.selectedFill)
    }
    val bubbleRim = remember {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = .14f), Color.White.copy(alpha = .05f)))
    }
    val dockAlignment = when (preferences.position) {
        TvDockPosition.Left -> AbsoluteAlignment.TopLeft
        TvDockPosition.Center -> Alignment.TopCenter
        TvDockPosition.Right -> AbsoluteAlignment.TopRight
    }
    val profileState by ProfileRepository.state.collectAsStateWithLifecycle()
    val expanded by ControllerFocusEngine.isNavigationZoneExpanded.collectAsStateWithLifecycle()
    val focus by ControllerFocusEngine.focusedNodeId.collectAsStateWithLifecycle()
    val controllerActive by ControllerManager.isControllerActive.collectAsStateWithLifecycle()
    val usingController = !preview && controllerActive
    val navigating = !preview && rememberIsControllerNavigationActive()
    val activeSearch = dockSearch?.takeIf { !preview && selectedTab == HtpcTab.Search }
    val activeId = if (activeSearch != null) DockSearchInputId else selectedTab.focusId()
    val focusInDock = focus?.startsWith("tv_sidebar_") == true ||
        (activeSearch != null && (focus == DockSearchInputId || focus == DockSearchClearId || focus == DockSearchVoiceId))
    val hoverSource = remember { MutableInteractionSource() }
    val hovered by hoverSource.collectIsHoveredAsState()
    var focusedTab by remember { mutableStateOf<HtpcTab?>(null) }
    var dockOpen by remember { mutableStateOf(true) }
    var openRequests by remember { mutableIntStateOf(0) }
    val rooms = LocalSocialRooms.current
    val keepOpen = rooms?.inboxVisible == true || rooms?.expanded == true || activeSearch != null || (!usingController && hovered) || expanded ||
        (navigating && (focusInDock || (!usingController && focusedTab != null)))
    val topInset by animateDpAsState(if (dockOpen) 9.dp else 2.dp,
        tween(if (reduced) 0 else 200, easing = FastOutSlowInEasing), label = "dock_top_inset")

    LaunchedEffect(selectedTab, keepOpen, openRequests, collapseAfterMillis, preferences.idleBehavior) {
        dockOpen = true
        if (!preview && !keepOpen && preferences.idleBehavior != TvDockIdleBehavior.AlwaysVisible) {
            delay(collapseAfterMillis)
            dockOpen = false
        }
    }

    LaunchedEffect(expanded, activeId) {
        if (!preview && expanded && !focusInDock) {
            repeat(8) {
                withFrameNanos { }
                if (ControllerFocusEngine.requestFocus(activeId, triggerScroll = false)) return@LaunchedEffect
            }
        }
    }

    BoxWithConstraints(modifier.fillMaxWidth().height(HtpcChromeHeight).zIndex(10f)
        .then(if (preview) Modifier.testTag("tv_dock_preview").clearAndSetSemantics { }
        else Modifier.testTag("htpc_navigation_header")),
        contentAlignment = Alignment.TopCenter) {
        val tabWidth = if (glass) 41 else 37
        val partyState by com.nuvio.app.features.party.PartyRepository.state.collectAsStateWithLifecycle()
        val showRoom = !preview && (rooms?.room?.isNotEmpty() == true || partyState.party != null)
        val bell = rooms != null && !preview
        val roomSpace = if (showRoom) 96.dp else 0.dp
        val usable = (maxWidth - 24.dp - roomSpace).coerceAtLeast(0.dp)
        val fixedUnits = 5 * tabWidth + 20 + 9 + (if (bell) 48 else 0)
        val searchUnits = if (activeSearch != null) 160 else 39
        val scale = minOf(preferences.size.scale, (usable.value / (fixedUnits + searchUnits)).coerceAtLeast(.72f))
        val iconWidth = tabWidth.dp * scale
        val tabSpacing = 3.dp * scale
        val sideSize = 39.dp * scale
        val dockGap = 9.dp * scale
        val remainingDockWidth = (5 * tabWidth + 4 * 3 + 8).dp * scale + 24.dp + dockGap + if (bell) sideSize + dockGap else 0.dp
        val roomWidth = if (showRoom) maxOf(roomSpace, 94.dp * scale) else 0.dp
        val searchWidth by animateDpAsState(
            targetValue = if (activeSearch != null) {
                (maxWidth - remainingDockWidth - roomWidth).coerceIn(sideSize, 298.dp * scale)
            } else sideSize,
            animationSpec = tween(if (reduced) 0 else 210, easing = FastOutSlowInEasing),
            label = "dock_search_width",
        )
        val bubbleTab by animateFloatAsState(
            targetValue = (selectedTab.ordinal - HtpcTab.Home.ordinal).coerceAtLeast(0).toFloat(),
            animationSpec = if (reduced) tween(0) else spring(dampingRatio = .94f, stiffness = 520f),
            label = "dock_selected_bubble",
        )
        val compact = maxWidth < remainingDockWidth + searchWidth + 145.dp * scale
        Row(Modifier.align(dockAlignment).padding(horizontal = 12.dp).padding(top = topInset),
            verticalAlignment = Alignment.CenterVertically) {
        AnimatedContent(
            targetState = dockOpen || activeSearch != null,
            modifier = Modifier
                .hoverable(hoverSource, enabled = !preview)
                .then(if (preview) Modifier else Modifier.pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        // An actual press takes over immediately, even just after a directional key.
                        ControllerManager.forceDeactivateController()
                    }
                }),
            contentAlignment = dockAlignment,
            transitionSpec = {
                (fadeIn(tween(if (reduced) 70 else 155)) togetherWith
                    fadeOut(tween(if (reduced) 60 else 110))).using(if (reduced) null else androidx.compose.animation.SizeTransform())
            },
            label = "dock_size",
        ) { open ->
            val showHandle = preferences.idleBehavior.showsHandle(usingController)
            if (!open && (!usingController || showHandle)) {
                val label = htpcText("Abrir navegação", "Open navigation")
                var keyboardFocused by remember { mutableStateOf(false) }
                Box(
                    Modifier.size(44.dp * scale, 24.dp * scale)
                        .then(if (usingController) Modifier else Modifier
                            .onFocusChanged { keyboardFocused = it.isFocused }
                            .clickable(role = Role.Button, onClickLabel = label) { openRequests++ }
                            .semantics { contentDescription = label }),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    if (showHandle || keyboardFocused) Box(Modifier.padding(top = 1.dp).size(37.dp * scale, 12.dp * scale)
                        .testTag("htpc_collapsed_dock")
                        .background(if (preferences.style == TvDockStyle.Frosted) palette.surface.first() else Color(0xE6201F28), CircleShape)
                        .border(1.dp, if (navigating && keyboardFocused) palette.focus else palette.edge, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.size(22.dp * scale, 3.dp * scale)
                            .background(if (preferences.style == TvDockStyle.Frosted) palette.selectedInk else Color(0xFFD1C8DF), CircleShape))
                    }
                }
            } else if (open) {
                val dockSurface = Modifier.tvDockSurface(hazeState)
                @Composable
                fun DockTab(tab: HtpcTab, modifier: Modifier) {
                    val label = when (tab) {
                        HtpcTab.Home -> stringResource(Res.string.compose_nav_home)
                        HtpcTab.Library -> stringResource(Res.string.compose_nav_library)
                        HtpcTab.Achievements -> htpcText("Conquistas", "Achievements")
                        HtpcTab.Social -> "Social"
                        HtpcTab.Search -> stringResource(Res.string.compose_nav_search)
                        HtpcTab.Profile -> stringResource(Res.string.compose_nav_profile)
                    }
                    val active = selectedTab == tab
                    val tabIcon = TvDockIcons.forTab(tab, active)
                    val action = { onSelectTab(tab) }
                    val itemShape = RoundedCornerShape(20.dp)
                    var keyboardFocus by remember(tab) { mutableStateOf(false) }
                    // Compose can retain keyboard focus after the controller moves into the page.
                    val focused = navigating && if (usingController) focus == tab.focusId() else keyboardFocus || focus == tab.focusId()
                    Box(
                        modifier
                            .testTag(if (tab == HtpcTab.Profile) "htpc_profile_menu" else tab.focusId())
                            .then(if (preview) Modifier else Modifier.controllerFocusable(id = tab.focusId(), zone = ControllerFocusZone.Navigation,
                                groupKey = "top_nav", shape = itemShape, isDefaultFocus = active, hideFocusRing = true,
                                selectLabel = label, onSelect = action))
                            .onFocusChanged {
                                keyboardFocus = it.isFocused
                                if (it.isFocused) focusedTab = tab else if (focusedTab == tab) focusedTab = null
                            }
                            .then(if (navigating) Modifier.tvDirectionalFocus(itemShape, focused, inside = true) else Modifier)
                            .clip(itemShape)
                            .clickable(enabled = !preview, role = Role.Tab, onClick = action)
                            .semantics { selected = active; contentDescription = label },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (tabIcon != null) Icon(tabIcon, null, Modifier.size(19.dp * scale),
                            tint = if (active) palette.selectedInk else palette.ink)
                        else HtpcAvatar(profileState.activeProfile, 20.dp * scale, describe = false)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(dockGap), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.testTag("htpc_search_surface").size(searchWidth, sideSize).then(dockSurface),
                        contentAlignment = Alignment.Center) {
                        if (activeSearch == null) {
                            DockTab(HtpcTab.Search, Modifier.fillMaxSize())
                        } else {
                            Box(Modifier.padding(3.dp * scale).clip(CircleShape).background(bubbleBrush)) {
                                TvSearchInput(
                                    state = activeSearch,
                                    width = searchWidth - 6.dp * scale,
                                    scale = scale,
                                    ink = palette.selectedInk,
                                    edge = palette.edge,
                                    focusRing = palette.focus,
                                    focusRequestCount = searchFocusRequestCount,
                                )
                            }
                        }
                    }
                    Row(
                        Modifier.testTag("htpc_icon_dock").then(dockSurface)
                            .padding(horizontal = 4.dp * scale, vertical = 3.dp * scale)
                            .drawBehind {
                                if (selectedTab == HtpcTab.Search) return@drawBehind
                                val start = (iconWidth + tabSpacing).toPx() * bubbleTab
                                val width = iconWidth.toPx()
                                val left = if (layoutDirection == LayoutDirection.Rtl) size.width - start - width else start
                                val bubbleSize = Size(width, size.height)
                                val radius = CornerRadius(size.height / 2f)
                                val topLeft = Offset(left, 0f)
                                drawRoundRect(bubbleBrush, topLeft, bubbleSize, radius)
                                if (glass) drawRoundRect(bubbleRim, topLeft, bubbleSize, radius, style = Stroke(.7.dp.toPx()))
                            },
                        horizontalArrangement = Arrangement.spacedBy(tabSpacing),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HtpcTab.entries.forEach { tab ->
                            if (tab != HtpcTab.Search) DockTab(tab, Modifier.size(iconWidth, 33.dp * scale))
                        }
                    }
                    if (bell && rooms != null) {
                        DisposableEffect(rooms) { onDispose { rooms.inboxBounds = null } }
                        val openInbox = {
                            ControllerFocusEngine.setNavigationZoneExpanded(false)
                            rooms.expanded = false
                            rooms.inboxVisible = true
                        }
                        val label = "Caixa de entrada"
                        Box(Modifier.testTag("htpc_inbox_button").size(sideSize)
                            .onGloballyPositioned { rooms.inboxBounds = it.boundsInRoot() }
                            .controllerFocusable(id = "tv_sidebar_inbox", zone = ControllerFocusZone.Navigation,
                                groupKey = "top_nav", shape = CircleShape, actionLabel = label, onSelect = openInbox)
                            .then(dockSurface).clickable(role = Role.Button, onClick = openInbox)
                            .semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Notifications, null, Modifier.size(19.dp * scale), tint = palette.ink)
                            if (rooms.unread) SocialUnreadDot(Modifier.align(Alignment.TopEnd).padding(6.dp * scale))
                        }
                    }
                }
            }
        }
        if (showRoom) RoomCapsule(scale, compact) {
            ControllerFocusEngine.setNavigationZoneExpanded(false)
            if (rooms != null) rooms.expanded = true else onSelectTab(HtpcTab.Social)
        }
        }
    }
}

@Composable
internal fun HtpcAvatar(profile: NuvioProfile?, size: Dp, describe: Boolean = true) {
    val avatars by AvatarRepository.avatars.collectAsStateWithLifecycle()
    val photo = rememberSocialProfilePhoto(profile?.profileIndex, avatars)
    val model = photo ?: profile?.let { p -> profileAvatarImageUrl(p, avatars.firstOrNull { it.id == p.avatarId }) }
    Box(Modifier.size(size).clip(CircleShape).background(Color(0xFF343638)), contentAlignment = Alignment.Center) {
        if (model != null) NuvioAsyncImage(model = model, contentDescription = profile?.name?.takeIf { describe }, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop, desktopAnimation = com.nuvio.app.core.ui.NuvioDesktopAnimation.Always)
        else Text(profile?.name?.take(1).orEmpty().ifBlank { "?" }, color = Color.White, style = MaterialTheme.typography.titleMedium)
    }
}
