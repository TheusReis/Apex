package com.nuvio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.controller.ControllerManager
import com.nuvio.app.controller.XboxButtonGlyphBadge
import com.nuvio.app.controller.XboxGlyph
import com.nuvio.app.features.details.components.episodeProgress
import com.nuvio.app.features.details.components.episodeProgressLabel
import com.nuvio.app.features.home.PersonalHomeStore
import com.nuvio.app.features.player.OpeningOverlay
import com.nuvio.app.features.search.DockSearchState
import com.nuvio.app.features.settings.VisualControls
import com.nuvio.app.features.settings.SettingsPage
import com.nuvio.app.features.settings.SettingsScreen
import com.nuvio.app.features.settings.isEnabledByPolicy
import com.nuvio.app.features.settings.isFixedApexLayout
import com.nuvio.app.features.watchprogress.WatchProgressEntry
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.*

@OptIn(ExperimentalTestApi::class)
class ApexVisualsTest {
    @Test fun undoOnlyAppliesToLatestToastAndPreservesOtherChanges() {
        val store = com.nuvio.app.features.home.personalHomeStore
        val controller = com.nuvio.app.core.ui.NuvioToastController
        val profile = com.nuvio.app.features.profiles.ProfileRepository.activeProfileId
        try {
            val isolated = PersonalHomeStore({ null }, { _, _ -> })
            com.nuvio.app.features.home.personalHomeStore = isolated
            val saved = isolated.state(profile).value.copy(hiddenProgress = setOf("a", "b"), hiddenRecommendations = setOf("c"))
            isolated.save(profile, saved)
            undoHiddenTitle(profile, "a", true, "First")
            val stale = controller.currentToast.value!!.id
            undoHiddenTitle(profile, "c", false, "Second")
            val current = controller.currentToast.value!!.id
            controller.undo(stale)
            assertEquals(saved, isolated.state(profile).value)
            val modified = saved.copy(visuals = ApexVisuals(reduceMotion = true))
            isolated.save(profile, modified)
            controller.undo(current)
            assertEquals(modified.copy(hiddenRecommendations = emptySet()), isolated.state(profile).value)
            assertNull(controller.currentToast.value)
            undoHiddenTitle(profile, "b", true, "Third")
            controller.undo(controller.currentToast.value!!.id)
            assertEquals(setOf("a"), isolated.state(profile).value.hiddenProgress)
        } finally {
            controller.dismiss()
            com.nuvio.app.features.home.personalHomeStore = store
        }
    }

    @Test fun playStationHintsFollowActiveController() = runDesktopComposeUiTest(width = 496, height = 176) {
        val previous = ControllerManager.isDualSenseActive.value
        try {
            ControllerManager.updateControllerGlyphs(true)
            setContent {
                CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(2f)) {
                    Column(Modifier.fillMaxSize().background(ProfileBackground).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            for (glyph in listOf(XboxGlyph.Y, XboxGlyph.B, XboxGlyph.A, XboxGlyph.X,
                                XboxGlyph.Menu, XboxGlyph.View, XboxGlyph.DPad)) {
                                XboxButtonGlyphBadge(glyph, followController = true)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            for (glyph in listOf(XboxGlyph.LB_RB, XboxGlyph.LT_RT, XboxGlyph.LS, XboxGlyph.RS)) {
                                XboxButtonGlyphBadge(glyph, followController = true)
                            }
                        }
                    }
                }
            }
            for (symbol in listOf("✕", "○", "□", "△", "Create", "Options", "D-Pad")) {
                onNodeWithContentDescription(symbol).assertIsDisplayed()
            }
            for (label in listOf("L1", "R1", "L2", "R2", "L3", "R3")) onNodeWithText(label).assertIsDisplayed()
            // Compare visible ink with the center of each keycap at double density.
            fun checkCenters() {
                val image = onRoot().captureToImage().toAwtImage()
                val centers = listOf(52, 116, 180, 244, 309, 375, 441, 56, 110, 182, 236, 308, 380)
                for ((i, cx) in centers.withIndex()) {
                    val cy = if (i < 7) 52 else 124
                    var left = 20
                    var top = 20
                    var right = -20
                    var bottom = -20
                    for (x in -19..18) for (y in -17..16) {
                        val dx = kotlin.math.abs(x + .5)
                        val dy = kotlin.math.abs(y + .5)
                        if (i < 4 && kotlin.math.hypot(dx, dy) > 18.5) continue
                        if (i >= 4 && dx > 16 && dy > 14) continue
                        if (((image.getRGB(cx + x, cy + y) ushr 16) and 255) >= 129) continue
                        left = minOf(left, x)
                        right = maxOf(right, x)
                        top = minOf(top, y)
                        bottom = maxOf(bottom, y)
                    }
                    assertTrue(right > left && bottom > top)
                    assertEquals(0.0, (left + right + 1) / 2.0, 1.0, "Horizontal center of key $i")
                    assertEquals(0.0, (top + bottom + 1) / 2.0, 1.0, "Vertical center of key $i")
                }
            }
            val triangle = onNodeWithContentDescription("△").captureToImage().toAwtImage()
            val radius = triangle.width / 2.0
            for (y in 0 until triangle.height) for (x in 0 until triangle.width) {
                val distance = kotlin.math.hypot(x + .5 - radius, y + .5 - radius)
                if (distance in (radius - 2.0)..(radius - 1.0)) {
                    val red = (triangle.getRGB(x, y) ushr 16) and 255
                    assertTrue(red > 140, "Triangle touches the rim at ($x, $y)")
                }
            }
            ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File("build/pad76.png"))
            checkCenters()
            runOnIdle { ControllerManager.updateControllerGlyphs(false) }
            for (label in listOf("A", "B", "X", "Y", "LB", "RB", "LT", "RT", "LS", "RS")) {
                onNodeWithText(label).assertIsDisplayed()
            }
            onNodeWithContentDescription("✕").assertDoesNotExist()
            ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File("build/xbox76.png"))
            checkCenters()
        } finally {
            ControllerManager.updateControllerGlyphs(previous)
        }
    }

    @Test fun hintBarWrapsWithoutSplittingActions() = runDesktopComposeUiTest(width = 680, height = 300) {
        val previous = ControllerManager.isDualSenseActive.value
        try {
            val hints = listOf(
                XboxGlyph.A to "Selecionar", XboxGlyph.X to "Mais opções",
                XboxGlyph.LB_RB to "Alternar abas", XboxGlyph.B to "Voltar"
            ).map { (glyph, label) -> com.nuvio.app.controller.ControllerHintItem(glyph, label) }
            ControllerManager.updateControllerGlyphs(true)
            setContent {
                NuvioTheme {
                    CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                        Column(Modifier.fillMaxSize().background(ProfileBackground)) {
                            for (compact in listOf(false, true)) {
                                Box(Modifier.fillMaxWidth().weight(1f)
                                    .background(if (compact) androidx.compose.ui.graphics.Color(0xFFE0E1E4) else ProfileBackground)
                                    .padding(20.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                                    com.nuvio.app.controller.ControllerHintBar(hints, Modifier.widthIn(max = if (compact) 300.dp else 640.dp))
                                }
                            }
                        }
                    }
                }
            }
            fun row(text: String, index: Int) = onAllNodesWithText(text)[index].assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertEquals(row("Selecionar", 0).top, row("Voltar", 0).top, 1f)
            assertTrue(row("Selecionar", 1).bottom < row("Voltar", 1).top)
            ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File("build/hints76.png"))
            runOnIdle { ControllerManager.updateControllerGlyphs(false) }
            assertTrue(row("Selecionar", 1).bottom < row("Voltar", 1).top)
            ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File("build/hintsXbox76.png"))
        } finally {
            ControllerManager.updateControllerGlyphs(previous)
        }
    }

    @Test fun desktopSettingsPagesRenderInShortWindow() = runDesktopComposeUiTest(width = 820, height = 460) {
        var page by mutableStateOf(SettingsPage.Root)
        setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}, LocalApexBrand provides true) {
                    key(page) { SettingsScreen(topChromePadding = 60.dp, initialPageName = page.name) }
                }
            }
        }
        for (target in SettingsPage.entries.filter { it.isEnabledByPolicy() && !it.isFixedApexLayout() }) {
            runOnIdle { page = target }
            waitForIdle()
            val labels = onAllNodes(hasText("", substring = true), useUnmergedTree = true).fetchSemanticsNodes()
            assertTrue(labels.any { it.boundsInRoot.width > 0 && it.boundsInRoot.height > 0 }, target.name)
            ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File("build/pane76-${target.name}.png"))
        }
    }

    @Test fun compactEpisodeKeepsCountdownAndExitAvailable() = runDesktopComposeUiTest(width = 320, height = 220) {
        var exited = false
        val info = com.nuvio.app.features.player.skip.NextEpisodeInfo("show:1:2", 1, 2,
            "Um episódio com um nome grande para testar a quebra de linha", null, null, null, true, false, null)
        setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalApexVisuals provides ApexVisuals(reduceMotion = true)) {
                    Box(Modifier.fillMaxSize().background(ProfileBackground), contentAlignment = androidx.compose.ui.Alignment.BottomEnd) {
                        com.nuvio.app.features.player.skip.NextEpisodeCard(info, true, false, null, null, 37,
                            false, {}, { exited = true })
                    }
                }
            }
        }
        onNodeWithText("37", substring = true, useUnmergedTree = true).assertIsDisplayed()
        val exit = onNode(hasText("Sair") or hasText("Exit"), useUnmergedTree = true).assertIsDisplayed()
        ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File("build/episode76.png"))
        exit.performMouseInput { click() }
        assertTrue(exited)
    }

    @Test fun playbackErrorKeepsClickableBackWithLongMessage() = runDesktopComposeUiTest(width = 460, height = 230) {
        var closed = false
        setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    com.nuvio.app.features.player.ErrorModal("Não foi possível abrir esta fonte. ".repeat(25)) { closed = true }
                }
            }
        }
        val button = onNode(hasText("Voltar") or hasText("Go Back") or hasText("Go back") or hasText("Back"))
        ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File("build/error76.png"))
        button.assertIsDisplayed().performClick()
        assertTrue(closed)
    }

    @Test fun libraryFailureOffersRetryWithoutEmptyInstructions() = runDesktopComposeUiTest(width = 480, height = 440) {
        var failed by mutableStateOf(true)
        setContent {
            NuvioTheme {
                val rows = com.nuvio.app.features.library.SmartLibraryRows(emptyList(), emptyList(), false,
                    failed, 3, "", emptySet(), emptySet(), null, null, { failed = false }) {}
                LazyColumn(Modifier.fillMaxSize().background(ProfileBackground), content = rows)
            }
        }
        val empty = hasText("Salve um filme", substring = true) or hasText("Save a movie", substring = true)
        onNode(empty).assertDoesNotExist()
        onNode(hasText("Tentar novamente", substring = true) or hasText("Retry", substring = true))
            .performScrollTo().performClick()
        onNode(empty).performScrollTo().assertIsDisplayed()
        ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File("build/library76.png"))
    }

    @Test fun compactUndoActionCanBeClickedOnce() = runDesktopComposeUiTest(width = 340, height = 200) {
        val controller = com.nuvio.app.core.ui.NuvioToastController
        var calls = 0
        try {
            setContent { NuvioTheme { com.nuvio.app.core.ui.NuvioToastHost() } }
            runOnIdle { controller.showUndo("Título ocultado das recomendações") { calls++ } }
            val id = controller.currentToast.value!!.id
            onNode(hasText("Desfazer") or hasText("Undo")).assertIsDisplayed().performClick()
            waitForIdle()
            controller.undo(id)
            assertEquals(1, calls)
            assertNull(controller.currentToast.value)
        } finally {
            controller.dismiss()
        }
    }

    @Test fun visualSettingsAreIndependentAndReadExistingProfiles() {
        val disk = mutableMapOf("apex_home_layout_1" to """{"useHistory":false}""")
        fun store() = PersonalHomeStore(disk::get) { k, v -> disk[k] = v }
        val old = store().state(1).value
        assertFalse(old.useHistory)
        assertEquals(ApexVisuals(), old.visuals)
        val updated = old.copy(visuals = ApexVisuals(true, true, false))
        store().save(1, updated)
        assertEquals(updated, store().state(1).value)
        assertEquals(ApexVisuals(), store().state(2).value.visuals)
    }

    @Test fun episodeMarksUseProgressEvenWithoutDuration() {
        val entry = WatchProgressEntry("series", "tt1", "series", "tt1:1:2", "Show",
            lastPositionMs = 0, durationMs = 0, lastUpdatedEpochMs = 1, progressPercent = 46f)
        assertEquals("T1 E2  ·  46%", episodeProgressLabel("T1 E2", episodeProgress(entry, false)))
        assertNull(episodeProgress(entry.copy(progressPercent = 0f), false))
        assertNull(episodeProgress(entry.copy(progressPercent = 92f), false))
        assertNull(episodeProgress(entry, true))
    }

    @Test fun visualControlsCanBeChanged() = runDesktopComposeUiTest(width = 760, height = 480) {
        var value by mutableStateOf(ApexVisuals())
        setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    LazyColumn(Modifier.fillMaxSize().background(ProfileBackground).padding(16.dp)) {
                        item { VisualControls(value) { value = it } }
                    }
                }
            }
        }
        fun toggle(pt: String, en: String) = onNode(hasText(pt) or hasText(en)).assertIsDisplayed().performClick()
        toggle("Reduzir movimento", "Reduce motion")
        toggle("Barra de navegação opaca", "Opaque navigation bar")
        toggle("Prévias ao passar o mouse", "Hover previews")
        waitForIdle()
        assertEquals(ApexVisuals(true, true, false), value)
        ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File("build/visual76.png"))
    }

    @Test fun narrowSearchKeepsLargeDockAvailable() = runDesktopComposeUiTest(width = 460, height = 240) {
        val search = DockSearchState(mutableStateOf("Horizonte"))
        setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {},
                    LocalApexVisuals provides ApexVisuals(solidDock = true),
                    LocalTvDockConfiguration provides TvDockConfiguration(TvDockPreferences(size = TvDockSize.Large))) {
                    Box(Modifier.fillMaxSize().background(ProfileBackground)) {
                        TvModernSidebar(HtpcTab.Search, {}, dockSearch = search)
                    }
                }
            }
        }
        val field = onNodeWithTag("htpc_search_surface", true).fetchSemanticsNode().boundsInRoot
        val dock = onNodeWithTag("htpc_icon_dock", true).fetchSemanticsNode().boundsInRoot
        val profile = onNodeWithTag("htpc_profile_menu", true).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(field.width >= 140 && field.right < dock.left)
        assertTrue(profile.width > 25 && dock.right <= 460)
        ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File("build/dock76.png"))
    }

    @Test fun ultrawideTabsLimitTravelAndRespectReducedMotion() = runDesktopComposeUiTest(width = 2160, height = 480) {
        var tab by mutableStateOf(HtpcTab.Home)
        var reduced by mutableStateOf(false)
        setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalApexVisuals provides ApexVisuals(reduceMotion = reduced)) {
                    HtpcTabHost(tab.appTab, tab, 1, true, null, Modifier.fillMaxSize()) { _, section ->
                        Text(section!!.name, Modifier.offset(x = 150.dp))
                    }
                }
            }
        }
        fun x(label: String) = onNodeWithText(label).fetchSemanticsNode().boundsInRoot.left
        val start = x("Home")
        mainClock.autoAdvance = false
        runOnIdle { tab = HtpcTab.Library }
        mainClock.advanceTimeBy(64)
        assertTrue(x("Library") - start in 1f..65f)
        mainClock.advanceTimeBy(400)
        runOnIdle { reduced = true }
        mainClock.advanceTimeBy(32)
        runOnIdle { tab = HtpcTab.Search }
        mainClock.advanceTimeBy(48)
        assertEquals(start, x("Search"), 1f)
        mainClock.autoAdvance = true
    }

    @Test fun compactOpeningKeepsStatusBelowTitle() = runDesktopComposeUiTest(width = 620, height = 320) {
        val title = "A última viagem até o outro lado do horizonte"
        val status = "Preparando a reprodução…"
        setContent { NuvioTheme { OpeningOverlay(null, null, title, {}, 0.dp, message = status, progress = .48f) } }
        val heading = onNodeWithText(title).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val message = onNodeWithText(status).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(heading.bottom < message.top && message.height >= 13)
        ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File("build/opening76.png"))
    }
}
