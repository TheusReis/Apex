/*
 * Ported from NuvioDeck (https://github.com/kllakm/NuvioDeck), GPLv3.
 */
package com.nuvio.app.controller

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.nuvio.app.AppScreenTab
import com.nuvio.app.HtpcTab
import com.nuvio.app.LocalDesktopTvMode
import com.nuvio.app.navigation.AppRoute
import com.nuvio.app.navigation.CatalogRoute
import com.nuvio.app.navigation.CinemaCollectionRoute
import com.nuvio.app.navigation.DetailRoute
import com.nuvio.app.navigation.EntityBrowseRoute
import com.nuvio.app.navigation.FolderDetailRoute
import com.nuvio.app.navigation.PersonDetailRoute
import com.nuvio.app.navigation.PlayerRoute
import com.nuvio.app.navigation.StreamRoute
import com.nuvio.app.navigation.TabsRoute

/**
 * Keeps the spatial focus engine in sync with navigation state and registers app-level actions.
 *
 * Mount once, inside the app's root composition, where the current route and the back handler are
 * available.
 */
@Composable
internal fun ControllerNavigationHost(
    currentRoute: AppRoute?,
    selectedTab: AppScreenTab,
    onBack: () -> Boolean,
    onBumperLeft: (() -> Boolean)? = null,
    onBumperRight: (() -> Boolean)? = null,
    onSearch: (() -> Boolean)? = null,
    onOpenSettings: (() -> Boolean)? = null,
    onOpenNavigation: (() -> Boolean)? = null,
    htpcTab: HtpcTab? = null,
) {
    val navigationScope = rememberCoroutineScope()
    val routeIdentity = when (currentRoute) {
        is CinemaCollectionRoute -> "CinemaCollection:${currentRoute.profileId}:${currentRoute.collectionId}"
        is DetailRoute -> "DetailRoute:${currentRoute.type}:${currentRoute.id}"
        is CatalogRoute -> "CatalogRoute:${currentRoute.launchId}"
        is PersonDetailRoute -> "PersonDetailRoute:${currentRoute.personId}"
        is EntityBrowseRoute -> "EntityBrowseRoute:${currentRoute.entityId}"
        is FolderDetailRoute -> "FolderDetailRoute:${currentRoute.collectionId}:${currentRoute.folderId}"
        null -> ""
        else -> currentRoute::class.simpleName ?: ""
    }

    // Switch focus history before the incoming tab registers its cards during layout.
    DisposableEffect(currentRoute, selectedTab, htpcTab) {
        ControllerFocusEngine.isHomeTabActive =
            currentRoute is TabsRoute && selectedTab == AppScreenTab.Home && (htpcTab == null || htpcTab == HtpcTab.Home)
        val deferToCompose = when (currentRoute) {
            // Screens instrumented with controllerFocusable are driven by the spatial engine.
            is TabsRoute, is com.nuvio.app.navigation.SocialRoute, is com.nuvio.app.navigation.TvCalendarRoute, is com.nuvio.app.navigation.CinemaRoute,
            is CinemaCollectionRoute, is com.nuvio.app.navigation.TrophyRoomRoute, is com.nuvio.app.navigation.HtpcProfileRoute, is com.nuvio.app.navigation.SocialOwnProfileRoute,
            is CatalogRoute, is FolderDetailRoute, is EntityBrowseRoute -> false
            // Details, streams, player and settings leaves rely on Compose focus instead.
            null -> false
            else -> true
        }
        ControllerFocusEngine.deferNavigationToCompose = deferToCompose
        val screenIdentity = if (currentRoute is TabsRoute && htpcTab != null) htpcTab.name else selectedTab.name
        ControllerFocusEngine.onRouteOrTabChanged("$routeIdentity:$screenIdentity", navigationScope)
        if (deferToCompose) {
            // Compose owns focus on these routes; drop any spatial selection so the engine ring
            // does not stay frozen on a node while Compose focus moves (details rails looked
            // like they could not move left/right).
            ControllerFocusEngine.clearFocus()
        }
        ControllerManager.updateScreenContext(
            when {
                currentRoute is PlayerRoute -> ControllerScreenContext(
                    screenType = ControllerScreenType.Player,
                    selectLabel = "Play / Pause",
                    backLabel = "Exit Player",
                )
                currentRoute is DetailRoute -> ControllerScreenContext(
                    screenType = ControllerScreenType.Details,
                    selectLabel = "Select",
                    backLabel = "Back",
                    rightStickLabel = "Scroll",
                )
                currentRoute is StreamRoute -> ControllerScreenContext(
                    screenType = ControllerScreenType.Streams,
                    selectLabel = "Play Stream",
                    backLabel = "Back",
                )
                currentRoute is FolderDetailRoute || currentRoute is CatalogRoute || currentRoute is EntityBrowseRoute ->
                    ControllerScreenContext(
                        screenType = ControllerScreenType.Catalog,
                        selectLabel = "Open",
                        backLabel = "Back",
                        rightStickLabel = "Scroll",
                    )
                currentRoute != null && currentRoute !is TabsRoute -> ControllerScreenContext(
                    screenType = ControllerScreenType.Settings,
                    canNavigateBack = true,
                    selectLabel = "Select",
                    backLabel = "Back",
                    rightStickLabel = "Scroll",
                )
                currentRoute is TabsRoute && htpcTab in setOf(HtpcTab.Achievements, HtpcTab.Social, HtpcTab.Profile) -> ControllerScreenContext(
                    screenType = ControllerScreenType.Catalog,
                    selectLabel = "Open",
                    backLabel = "Home",
                    rightStickLabel = "Scroll",
                )
                selectedTab == AppScreenTab.Home -> ControllerScreenContext(
                    screenType = ControllerScreenType.Home,
                    selectLabel = "Open",
                    backLabel = "Exit",
                    rightStickLabel = "Scroll",
                )
                selectedTab == AppScreenTab.Search -> ControllerScreenContext(
                    screenType = ControllerScreenType.Search,
                    selectLabel = "Select",
                    backLabel = "Home",
                    rightStickLabel = "Scroll",
                )
                selectedTab == AppScreenTab.Library -> ControllerScreenContext(
                    screenType = ControllerScreenType.Library,
                    selectLabel = "Open",
                    backLabel = "Home",
                    rightStickLabel = "Scroll",
                )
                selectedTab == AppScreenTab.Settings -> ControllerScreenContext(
                    screenType = ControllerScreenType.Settings,
                    hasSeasonsOrTabs = true,
                    selectLabel = "Select",
                    backLabel = "Home",
                    rightStickLabel = "Scroll",
                )
                else -> ControllerScreenContext()
            },
        )
        onDispose {}
    }

    RegisterControllerHandler(
        key = "app_shell",
        onBack = onBack,
        onBumperLeft = onBumperLeft,
        onBumperRight = onBumperRight,
        onActionY = onSearch,
        onViewButton = onOpenSettings,
        onMenuButton = onOpenNavigation,
    )
}

/** Bottom-right controller hints for screens that show them. */
@Composable
internal fun BoxScope.ControllerMainOverlay(currentRoute: AppRoute?, htpcTab: HtpcTab? = null,
    hazeState: dev.chrisbanes.haze.HazeState? = null,
) {
    val tvMode = LocalDesktopTvMode.current?.enabled == true
    val home = tvMode && currentRoute is TabsRoute && htpcTab == HtpcTab.Home
    val tvKeyboardOpen = tvMode && PlatformVirtualKeyboard.isKeyboardActive
    if (currentRoute !is PlayerRoute && !home && !tvKeyboardOpen) {
        ControllerHintToolbar(
            hazeState = hazeState,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    end = if (tvMode) 20.dp else 24.dp,
                    bottom = if (tvMode) 12.dp else 20.dp,
                )
                .zIndex(100f),
        )
    }
}
