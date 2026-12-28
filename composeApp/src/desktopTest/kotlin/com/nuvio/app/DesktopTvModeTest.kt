package com.nuvio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.unit.dp
import com.nuvio.app.controller.ControllerFocusEngine
import com.nuvio.app.controller.ControllerManager
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.features.library.LibraryScreen
import com.nuvio.app.features.settings.TvDockSettingsRow
import com.nuvio.app.features.settings.AppIconOption
import com.nuvio.app.features.settings.brandedIconResource
import kotlinx.coroutines.runBlocking
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.apex_app_icon
import nuvio.composeapp.generated.resources.compose_nav_library
import nuvio.composeapp.generated.resources.compose_nav_search
import nuvio.composeapp.generated.resources.compose_nav_settings
import nuvio.composeapp.generated.resources.cinema_room
import nuvio.composeapp.generated.resources.library_source_cloud
import nuvio.composeapp.generated.resources.settings_appearance_exit_tv_mode
import nuvio.composeapp.generated.resources.settings_appearance_tv_mode
import org.jetbrains.compose.resources.getString
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DesktopTvModeTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun libraryStartsInPlatinumProgressWithSavedNextAndNoCloudTab() {
        val (roomLabel, cloudLabel) = runBlocking {
            getString(Res.string.cinema_room) to getString(Res.string.library_source_cloud)
        }
        val portuguese = androidx.compose.ui.text.intl.Locale.current.language == "pt"
        compose.setContent {
            CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                NuvioTheme {
                    Box(Modifier.size(900.dp, 550.dp)) {
                        LibraryScreen(topChromePadding = 12.dp, onCinemaCollection = { _, _ -> })
                    }
                }
            }
        }
        val platinum = compose.onNodeWithText(if (portuguese) "Platinas" else "Platinum progress")
        val saved = compose.onNodeWithText(if (portuguese) "Salvos" else "Saved")
        val room = compose.onNode(hasText(roomLabel) or hasContentDescription(roomLabel))
        room.assertDoesNotExist()
        assertTrue(platinum.fetchSemanticsNode().boundsInRoot.right <= saved.fetchSemanticsNode().boundsInRoot.left)
        compose.onNodeWithText(cloudLabel).assertDoesNotExist()

        saved.performClick()
        room.assertDoesNotExist()
        platinum.performClick()
        room.assertDoesNotExist()
    }

    @Test
    fun persistentNavigationExposesSocialInsteadOfLayoutSwitch() {
        val (enterLabel, exitLabel) = runBlocking {
            getString(Res.string.settings_appearance_tv_mode) to
                getString(Res.string.settings_appearance_exit_tv_mode)
        }
        var opened=false
        ControllerFocusEngine.setNavigationZoneExpanded(true)
        try {
            compose.setContent {
                NuvioTheme {
                    TvModernSidebar(HtpcTab.Home, { opened = it == HtpcTab.Social })
                }
            }
            compose.onNodeWithText(enterLabel).assertDoesNotExist()
            compose.onNodeWithText(exitLabel).assertDoesNotExist()
            compose.onNodeWithContentDescription("Social").performClick()
            kotlin.test.assertTrue(opened)
        } finally {
            ControllerFocusEngine.setNavigationZoneExpanded(false)
        }
    }

    @Test
    fun dockShowsSearchBeforeHomeAndKeepsItAvailableOnController() {
        val selected = mutableStateOf(HtpcTab.Home)
        val settings = runBlocking { getString(Res.string.compose_nav_settings) }
        val search = runBlocking { getString(Res.string.compose_nav_search) }
        val library = runBlocking { getString(Res.string.compose_nav_library) }
        ControllerManager.forceDeactivateController()
        compose.setContent {
            androidx.compose.runtime.CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                NuvioTheme {
                    TvModernSidebar(selected.value, { selected.value = it })
                }
            }
        }
        compose.onNodeWithContentDescription(library).assertExists()
        val homeBounds = compose.onNodeWithTag("tv_sidebar_home").fetchSemanticsNode().boundsInRoot
        val profileBounds = compose.onNodeWithTag("htpc_profile_menu").fetchSemanticsNode().boundsInRoot
        assertEquals(homeBounds.center.y, profileBounds.center.y)
        assertEquals(homeBounds.height, profileBounds.height)
        compose.onNodeWithText("Calendário").assertDoesNotExist()
        compose.onNodeWithText("Calendar").assertDoesNotExist()
        val searchBounds = compose.onNodeWithContentDescription(search).fetchSemanticsNode().boundsInRoot
        assertTrue(searchBounds.right < homeBounds.left)
        compose.onNodeWithContentDescription(settings).assertDoesNotExist()
        compose.onNodeWithContentDescription(search).performClick()
        compose.runOnIdle { assertEquals(HtpcTab.Search, selected.value) }
        assertEquals(HtpcTab.Search, HtpcTab.Home.move(-1))
        assertEquals(HtpcTab.Home, HtpcTab.Search.move(1))
        try {
            compose.runOnIdle { ControllerManager.notifyControllerInput() }
            compose.onNodeWithContentDescription(search).assertIsDisplayed()
            compose.onNodeWithContentDescription(settings).assertDoesNotExist()
        } finally {
            compose.runOnIdle { ControllerManager.forceDeactivateController() }
        }
    }

    @Test
    fun clickingDockTabReplacesDirectionalOutlineWithSelectedFill() {
        val selection = mutableStateOf(HtpcTab.Home)
        ControllerManager.forceDeactivateController()
        try {
            compose.setContent {
                NuvioTheme { TvModernSidebar(selection.value, { selection.value = it }) }
            }
            val achievements = compose.onNodeWithTag("tv_sidebar_cinema")
            fun topEdgeBrightness(): Float {
                val pixels = achievements.captureToImage().toPixelMap()
                return (0..2).maxOf { y -> pixels[pixels.width / 2, y].red }
            }
            compose.runOnIdle {
                ControllerManager.notifyNavigationInput()
                assertTrue(ControllerFocusEngine.requestFocus("tv_sidebar_cinema", triggerScroll = false))
            }
            assertTrue(topEdgeBrightness() > .65f)

            achievements.performMouseInput { click() }
            achievements.assertIsSelected()
            compose.runOnIdle { assertTrue(!ControllerManager.isNavigationActive.value) }
            assertTrue(topEdgeBrightness() < .55f)

            compose.runOnIdle { ControllerManager.notifyControllerInput() }
            assertTrue(topEdgeBrightness() > .65f)
        } finally {
            compose.runOnIdle {
                ControllerManager.forceDeactivateController()
                ControllerFocusEngine.clearFocus()
            }
        }
    }

    @Test
    fun dockCollapsesAfterIdleAndReopensWhenTabChanges() {
        val tab = mutableStateOf(HtpcTab.Home)
        ControllerManager.forceDeactivateController()
        compose.mainClock.autoAdvance = false
        try {
            compose.setContent {
                NuvioTheme { TvModernSidebar(tab.value, {}, collapseAfterMillis = 400) }
            }
            compose.mainClock.advanceTimeBy(850)
            val collapsed = compose.onNodeWithTag("htpc_collapsed_dock", useUnmergedTree = true)
            val openLabel = if (androidx.compose.ui.text.intl.Locale.current.language == "pt") "Abrir navegação" else "Open navigation"
            val hotspot = compose.onNodeWithContentDescription(openLabel)
            val handleBounds = hotspot.fetchSemanticsNode().boundsInRoot
            val headerBounds = compose.onNodeWithTag("htpc_navigation_header").fetchSemanticsNode().boundsInRoot
            kotlin.test.assertTrue(handleBounds.top > headerBounds.top)
            kotlin.test.assertTrue(kotlin.math.abs(handleBounds.center.x - headerBounds.center.x) <= 1f)
            collapsed.assertIsDisplayed()
            val pixels = collapsed.captureToImage().toPixelMap()
            val handleColor = pixels[pixels.width / 2, pixels.height / 2]
            assertTrue(handleColor.alpha > .9f && handleColor.red > .65f && handleColor.blue > .75f)
            compose.onNodeWithTag("htpc_icon_dock").assertDoesNotExist()

            compose.runOnIdle {
                ControllerManager.notifyControllerInput()
                tab.value = HtpcTab.Profile
            }
            compose.mainClock.advanceTimeBy(320)
            compose.onNodeWithTag("htpc_profile_menu").assertExists()
            collapsed.assertDoesNotExist()
            val openBounds = compose.onNodeWithTag("htpc_icon_dock").fetchSemanticsNode().boundsInRoot
            kotlin.test.assertTrue(handleBounds.top < openBounds.top)
            kotlin.test.assertTrue(handleBounds.height < openBounds.height)
            compose.mainClock.advanceTimeBy(540)
            collapsed.assertDoesNotExist()
            hotspot.assertDoesNotExist()
            compose.onNodeWithTag("htpc_icon_dock").assertDoesNotExist()
            compose.runOnIdle { ControllerManager.forceDeactivateController() }
            compose.mainClock.advanceTimeBy(320)
            collapsed.assertIsDisplayed()
            hotspot.assertExists()

            compose.runOnIdle { tab.value = HtpcTab.Social }
            compose.mainClock.advanceTimeBy(850)
            collapsed.assertIsDisplayed()
            compose.onNodeWithTag("htpc_icon_dock").assertDoesNotExist()
            hotspot.performMouseInput { moveTo(center) }
            compose.mainClock.advanceTimeBy(320)
            compose.onNodeWithTag("htpc_icon_dock").assertExists()
        } finally {
            ControllerManager.forceDeactivateController()
            compose.mainClock.autoAdvance = true
        }
    }

    @Test
    fun apexBrandShowsOnLaunchAndUsesTheNewDefaultIcon() {
        assertEquals(Res.drawable.apex_app_icon, brandedIconResource(AppIconOption.ORIGINAL, apex = true))
        compose.setContent {
            CompositionLocalProvider(LocalApexBrand provides true) {
                NuvioTheme {
                    LaunchScreen(profile = null, backdropVisible = false, showProfiles = false,
                        onLoadingShown = {}) { }
                }
            }
        }
        compose.onNodeWithContentDescription(ApexName).assertIsDisplayed()
    }

    @Test
    fun interfaceScaleShortcutsAcceptMainKeyboardAndNumberPad() {
        val source = java.awt.Canvas()
        fun delta(key: Int, modifiers: Int = java.awt.event.KeyEvent.CTRL_DOWN_MASK): Int? =
            java.awt.event.KeyEvent(source, java.awt.event.KeyEvent.KEY_PRESSED, 0L, modifiers, key,
                java.awt.event.KeyEvent.CHAR_UNDEFINED).tvScaleDelta()
        assertEquals(1, delta(java.awt.event.KeyEvent.VK_EQUALS))
        assertEquals(1, delta(java.awt.event.KeyEvent.VK_ADD))
        assertEquals(-1, delta(java.awt.event.KeyEvent.VK_MINUS))
        assertEquals(-1, delta(java.awt.event.KeyEvent.VK_SUBTRACT))
        assertEquals(null, delta(java.awt.event.KeyEvent.VK_MINUS, 0))
    }

    @Test
    fun dockSettingsApplyEachChoice() {
        val preferences = mutableStateOf(TvDockPreferences())
        val portuguese = androidx.compose.ui.text.intl.Locale.current.language == "pt"
        fun label(pt: String, en: String) = if (portuguese) pt else en
        compose.setContent {
            CompositionLocalProvider(
                LocalDesktopTvMode provides DesktopTvMode(true) {},
                LocalTvDockConfiguration provides TvDockConfiguration(preferences.value) { preferences.value = it },
            ) {
                NuvioTheme { TvDockSettingsRow(isTablet = true) }
            }
        }

        compose.onNodeWithText(label("Menu suspenso", "Navigation dock")).performClick()
        compose.onNodeWithTag("tv_dock_preview", useUnmergedTree = true).assertIsDisplayed()
        val previewDock = compose.onNodeWithTag("htpc_icon_dock", useUnmergedTree = true)
        val initialPreview = previewDock.fetchSemanticsNode().boundsInRoot
        compose.onNodeWithText(label("Grafite", "Graphite")).performClick()
        compose.runOnIdle { assertEquals(TvDockStyle.Graphite, preferences.value.style) }
        compose.onNodeWithText(label("Vidro claro", "Frosted glass")).performClick()
        compose.runOnIdle { assertEquals(TvDockStyle.Frosted, preferences.value.style) }
        compose.onNodeWithText(label("Acrílico escuro", "Dark acrylic")).performClick()
        compose.onNodeWithText(label("Grande", "Large")).performClick()
        compose.onNodeWithText(label("Direita", "Right")).performClick()
        val updatedPreview = previewDock.fetchSemanticsNode().boundsInRoot
        assertTrue(updatedPreview.width > initialPreview.width && updatedPreview.center.x > initialPreview.center.x)
        compose.onNodeWithText(label("Ocultar", "Hide")).performClick()
        compose.runOnIdle {
            assertEquals(TvDockPreferences(TvDockStyle.DarkAcrylic, TvDockSize.Large, TvDockPosition.Right,
                TvDockIdleBehavior.Hide), preferences.value)
        }
    }

    @Test
    fun dockPreferencesApplySizePositionAndBothIdleStates() {
        val preferences = mutableStateOf(TvDockPreferences(idleBehavior = TvDockIdleBehavior.AlwaysVisible))
        val dock = compose.onNodeWithTag("htpc_icon_dock")
        val handle = compose.onNodeWithTag("htpc_collapsed_dock", useUnmergedTree = true)
        ControllerManager.forceDeactivateController()
        compose.mainClock.autoAdvance = false
        try {
            compose.setContent {
                CompositionLocalProvider(LocalTvDockConfiguration provides TvDockConfiguration(preferences.value)) {
                    NuvioTheme {
                        Box(Modifier.size(850.dp, 550.dp)) {
                            TvModernSidebar(HtpcTab.Home, {}, collapseAfterMillis = 400)
                        }
                    }
                }
            }
            compose.mainClock.advanceTimeBy(850)
            val centered = dock.fetchSemanticsNode().boundsInRoot
            compose.runOnIdle {
                preferences.value = preferences.value.copy(
                    style = TvDockStyle.DarkAcrylic, size = TvDockSize.Large, position = TvDockPosition.Right,
                )
            }
            compose.mainClock.advanceTimeBy(320)
            val right = dock.fetchSemanticsNode().boundsInRoot
            assertTrue(right.center.x > centered.center.x && right.width > centered.width && right.height > centered.height)

            compose.runOnIdle {
                preferences.value = preferences.value.copy(
                    position = TvDockPosition.Left, idleBehavior = TvDockIdleBehavior.Minimize,
                )
                ControllerManager.notifyControllerInput()
            }
            compose.mainClock.advanceTimeBy(850)
            dock.assertDoesNotExist()
            assertTrue(handle.fetchSemanticsNode().boundsInRoot.center.x < centered.left)

            compose.runOnIdle {
                ControllerManager.forceDeactivateController()
                preferences.value = preferences.value.copy(idleBehavior = TvDockIdleBehavior.Hide)
            }
            compose.mainClock.advanceTimeBy(850)
            handle.assertDoesNotExist()
            dock.assertDoesNotExist()
            val openLabel = if (androidx.compose.ui.text.intl.Locale.current.language == "pt") "Abrir navegação" else "Open navigation"
            compose.onNodeWithContentDescription(openLabel).performMouseInput { moveTo(center) }
            compose.mainClock.advanceTimeBy(320)
            dock.assertIsDisplayed()
        } finally {
            ControllerManager.forceDeactivateController()
            compose.mainClock.autoAdvance = true
        }
    }

    @Test
    fun bothBannerAndContentSlideTogetherInBothDirections() {
        val tab = mutableStateOf(HtpcTab.Home)
        val direction = mutableStateOf(1)
        compose.setContent {
            NuvioTheme {
                HtpcTabHost(tab.value.appTab, tab.value, direction.value, true, null, Modifier.size(640.dp, 360.dp)) { _, section ->
                    Box {
                        Text("${section?.name} banner", Modifier.offset(x = 160.dp, y = 32.dp))
                        Text("${section?.name} content", Modifier.offset(x = 160.dp, y = 128.dp))
                    }
                }
            }
        }
        fun left(label: String) = compose.onNodeWithText(label).fetchSemanticsNode().boundsInRoot.left
        val resting = left("Home banner")
        compose.mainClock.autoAdvance = false
        try {
            compose.runOnIdle { tab.value = HtpcTab.Library }
            compose.mainClock.advanceTimeBy(110)
            val fromRight = left("Library banner")
            assertTrue(fromRight > resting)
            assertTrue(kotlin.math.abs(left("Library content") - fromRight) < 1f)

            compose.mainClock.advanceTimeBy(400)
            compose.runOnIdle {
                direction.value = -1
                tab.value = HtpcTab.Home
            }
            compose.mainClock.advanceTimeBy(110)
            val fromLeft = left("Home banner")
            assertTrue(fromLeft < resting)
            assertTrue(kotlin.math.abs(left("Home content") - fromLeft) < 1f)
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }
}
