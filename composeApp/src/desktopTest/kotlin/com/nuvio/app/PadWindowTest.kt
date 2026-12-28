@file:OptIn(androidx.compose.runtime.tooling.ComposeToolingApi::class)

package com.nuvio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.nuvio.app.controller.*
import com.nuvio.app.core.ui.*
import com.nuvio.app.features.settings.*
import com.nuvio.app.features.search.*
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.home.TvSuggestionDialog
import java.awt.EventQueue
import java.awt.GraphicsEnvironment
import java.util.concurrent.FutureTask
import kotlin.test.*

class PadWindowTest {
    private fun <T> edt(action: () -> T): T {
        val task = FutureTask { action() }
        EventQueue.invokeAndWait(task)
        return task.get()
    }
    private lateinit var window: ComposeWindow
    private var searchTest by mutableStateOf(false)
    private var suggestionTest by mutableStateOf(false)
    @Volatile private var opened: MetaPreview? = null
    private var pointerTest by mutableStateOf(false)
    @Volatile private var clicks = 0
    private var page by mutableStateOf<SettingsPage?>(null)
    private val pad = DesktopControllerInput.PadState(DesktopPadRouter::dispatch)

    private fun focus(): SemanticsNode? = edt {
        fun find(node: SemanticsNode): SemanticsNode? {
            if (node.config.getOrNull(SemanticsProperties.Focused) == true) return node
            return node.children.firstNotNullOfOrNull { find(it) }
        }
        window.semanticsOwners.toList().asReversed().firstNotNullOfOrNull { find(it.rootSemanticsNode) }
    }
    private fun label() = focus()?.config?.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text
    private fun waitFor(note: String, condition: () -> Boolean) {
        repeat(110) {
            if (condition()) return
            Thread.sleep(35)
        }
        fail("$page $note, focus=${label()}, modal=${ComposePopupFocus.active != null}")
    }
    private fun input(direction: ControllerDirection? = null, button: XboxButton? = null) {
        edt {
            val now = System.currentTimeMillis()
            pad.update(setOfNotNull(direction), setOfNotNull(button), now)
            pad.update(emptySet(), emptySet(), now + 20)
        }
        Thread.sleep(95)

    }
    private fun down() = input(ControllerDirection.Down)
    private fun right() = input(ControllerDirection.Right)
    private fun select() = input(button = XboxButton.A)
    private fun back() = input(button = XboxButton.B)
    private fun open(target: SettingsPage) {
        edt { ControllerManager.notifyControllerInput(); page = null }
        waitFor("dispose") { edt { !ControllerFocusEngine.tvSettingsActive } }
        edt { page = target }
        waitFor("initial focus") { focus() != null && edt { ControllerFocusEngine.tvSettingsActive } }
        Thread.sleep(140)
    }

    @Test
    fun searchBackRestoresHome() {
        org.junit.Assume.assumeTrue(System.getProperty("user.home").endsWith("pad-profile"))
        var tab by mutableStateOf(AppScreenTab.Home)
        val homeId = "poster_two@home_test"
        val firstPaint = java.util.concurrent.atomic.AtomicReference<String?>(null)
        val checking = java.util.concurrent.atomic.AtomicBoolean(false)
        window = edt {
            ComposeWindow().apply {
                title = "Nuvio · Pesquisa e retorno ao catálogo"
                setSize(1200, 650)
                setLocationRelativeTo(null)
                setContent {
                    NuvioTheme {
                        CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                            PlatformKeyboardNavigationHost()
                            ControllerNavigationHost(com.nuvio.app.navigation.TabsRoute, tab,
                                onBack = { tab = AppScreenTab.Home; true },
                                onSearch = { tab = AppScreenTab.Search; true })
                            RootTabHost(tab) { current ->
                                if (current == AppScreenTab.Home) {
                                    NuvioScreen(listState = androidx.compose.foundation.lazy.rememberLazyListState(),
                                        alignFocusedItemToStart = true, modifier = Modifier.drawWithContent {
                                            drawContent()
                                            if (checking.compareAndSet(true, false)) {
                                                firstPaint.set(ControllerFocusEngine.focusedNodeId.value ?: "empty")
                                            }
                                        }) {
                                        item {
                                            NuvioShelfSection(title = "Catalog", entries = listOf("one","two","three"),
                                                key = { it }, focusGroup = "home_test") { title ->
                                                NuvioPosterCard(title = title, imageUrl = null, onClick = {})
                                            }
                                        }
                                    }
                                } else {
                                    TvSearchWorkspace("",
                                        androidx.compose.foundation.lazy.rememberLazyListState(), SearchUiState(),
                                        DiscoverUiState(items = (1..12).map { MetaPreview("$it", "movie", "Title $it") }),
                                        false, false, com.nuvio.app.core.network.NetworkCondition.Unknown, emptySet(), emptySet(),
                                        null, {}, {}, {}, null)
                                }
                            }
                        }
                    }
                }
                isVisible = true
                toFront()
            }
        }
        try {
            waitFor("home") { edt { ControllerManager.notifyControllerInput(); ControllerFocusEngine.requestFocus(homeId) } }
            repeat(3) { n ->
                assertEquals(homeId, ControllerFocusEngine.focusedNodeId.value)
                input(button = XboxButton.Y)
                waitFor("search") { tab == AppScreenTab.Search && ControllerFocusEngine.focusedNodeId.value?.startsWith("search_") == true }
                if (n == 1) down()
                val start = System.nanoTime()
                firstPaint.set(null)
                edt {
                    checking.set(true)
                    val now = System.currentTimeMillis()
                    pad.update(emptySet(), setOf(XboxButton.B), now)
                    pad.update(emptySet(), emptySet(), now + 20)
                }
                while ((firstPaint.get() == null || ControllerFocusEngine.focusedNodeId.value != homeId) &&
                    System.nanoTime() - start < 2000000000L) Thread.sleep(3)
                println("RETURN $n first=${firstPaint.get()} focus=${ControllerFocusEngine.focusedNodeId.value} ms=${(System.nanoTime()-start)/1000000}")
                assertEquals(homeId, firstPaint.get())
                assertEquals(homeId, ControllerFocusEngine.focusedNodeId.value)
                right()
                assertEquals("poster_three@home_test", ControllerFocusEngine.focusedNodeId.value)
                input(ControllerDirection.Left)
            }
        } finally {
            edt { window.dispose(); ControllerManager.forceDeactivateController(); ControllerFocusEngine.onRouteOrTabChanged(null) }
        }
    }

    @Test
    fun realWindow() {
        org.junit.Assume.assumeTrue(System.getProperty("user.home").endsWith("pad-profile"))
        check(!GraphicsEnvironment.isHeadless())
        window = edt {
            ComposeWindow().apply {
                title = "Nuvio 0.1.87 · Teste do controle"
                setSize(1200, 650)
                setLocationRelativeTo(null)
                setContent {
                    NuvioTheme {
                        CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                            PlatformKeyboardNavigationHost()
                            Box(Modifier.fillMaxSize().nuvioTrackFocusPresence()) {
                                if (searchTest) {
                                    val search = rememberDockSearchState(null)
                                    TvSearchWorkspace(search.query,
                                        androidx.compose.foundation.lazy.rememberLazyListState(), SearchUiState(),
                                        DiscoverUiState(items = (1..12).map { MetaPreview("$it", "movie", "Title $it") }),
                                        false, false, com.nuvio.app.core.network.NetworkCondition.Unknown, emptySet(), emptySet(),
                                        search.submission, search::consumeSubmission, {}, {}, null,
                                        topChromePadding = HtpcChromeHeight)
                                    TvModernSidebar(HtpcTab.Search, {}, dockSearch = search)
                                } else if (suggestionTest) {
                                    var show by remember { mutableStateOf(false) }
                                    RegisterControllerHandler(onRightStick = { show = true; true })
                                    NuvioPosterCard(title = "Test", imageUrl = null, onClick = {})
                                    if (show) TvSuggestionDialog(
                                        listOf(MetaPreview("a", "movie", "Alpha"), MetaPreview("b", "movie", "Bravo"),
                                            MetaPreview("c", "series", "Charlie")), null, emptySet(), emptySet(),
                                        onDismiss = { show = false }, onOpen = { opened = it; show = false })
                                } else if (pointerTest) {
                                    androidx.compose.material3.Button(onClick = { clicks++ }, modifier = Modifier.fillMaxSize()) {
                                        androidx.compose.material3.Text("Cursor")
                                    }
                                } else page?.let { current ->
                                    key(current) { SettingsScreen(topChromePadding = 48.dp, initialPageName = current.name) }
                                }
                            }
                        }
                    }
                }
                isVisible = true
                toFront()
            }
        }
        try {
            waitFor("window") { edt { window.isShowing && window.isActive && PadBindings.available } }
            val host = edt { com.nuvio.app.features.player.desktop.NativePlayerHost() }
            edt {
                ControllerManager.notifyControllerInput()
                host.resetCursorVisibility()
                assertEquals(java.awt.Cursor.CUSTOM_CURSOR, host.cursor.type)
            }
            // Ignore layout-generated movement in the first 180ms after controller input.
            Thread.sleep(220)
            edt {
                ControllerManager.notifyMouseOrKeyboardInput()
                host.resetCursorVisibility()
                assertEquals(java.awt.Cursor.DEFAULT_CURSOR, host.cursor.type)
                ControllerManager.notifyControllerInput()
            }
            open(SettingsPage.Root)
            waitFor("Look") { label() == "Look" }
            right()
            waitFor("Appearance") { label() == "Appearance" }
            select()
            waitFor("theme") { label() == "Custom" }
            repeat(3) { down() }
            waitFor("icon row") { label() == "App Icon" }
            select()
            waitFor("icon grid") { label() == "Original" }
            val picker = ComposePopupFocus.active
            val icons = mutableSetOf(label())
            for (dir in listOf(ControllerDirection.Right, ControllerDirection.Right, ControllerDirection.Down,
                ControllerDirection.Left, ControllerDirection.Left)) {
                input(dir)
                icons.add(label())
            }
            assertEquals(6, icons.size, icons.toString())
            select()
            waitFor("confirmation") { ComposePopupFocus.active != null && ComposePopupFocus.active !== picker }
            right()
            waitFor("OK") { label() == "OK" }
            back()
            waitFor("return to icons") { ComposePopupFocus.active === picker }
            back()
            waitFor("return to Appearance") { label() == "App Icon" && ComposePopupFocus.active == null }
            println("WINDOW icons $icons")
            edt { pointerTest = true }
            Thread.sleep(200)
            checkPointer()
            edt { pointerTest = false }
            audit()
            edt { page = null; suggestionTest = true }
            Thread.sleep(300)
            waitFor("catalog focus") { edt { ControllerFocusEngine.ensureValidFocus() } }
            input(button = XboxButton.RS)
            waitFor("R3") { label() == "View details" }
            down()
            waitFor("filter") { label()?.contains("All") == true }
            select()
            waitFor("movies") { label()?.contains("Movies") == true }
            down()
            waitFor("another") { label()?.contains("1/2") == true }
            select()
            waitFor("next") { label()?.contains("2/2") == true }
            back()
            waitFor("close suggestions") { ComposePopupFocus.active == null }
            assertNull(opened)
            input(button = XboxButton.RS)
            waitFor("reopen suggestions") { label() == "View details" }
            select()
            waitFor("open details") { opened != null && ComposePopupFocus.active == null }
            edt { suggestionTest = false; searchTest = true }
            waitFor("search input") { edt { ControllerFocusEngine.requestFocus("search_input_field") } }
            down()
            waitFor("poster grid") { ControllerFocusEngine.focusedNodeId.value == "search_card_movie:1" }
            down()
            waitFor("next poster row") { ControllerFocusEngine.focusedNodeId.value?.startsWith("search_card_") == true &&
                ControllerFocusEngine.focusedNodeId.value != "search_card_movie:1" }
            input(ControllerDirection.Up)
            waitFor("first poster row") { ControllerFocusEngine.focusedNodeId.value == "search_card_movie:1" }
            input(ControllerDirection.Up)
            waitFor("back to search") { ControllerFocusEngine.focusedNodeId.value == "search_input_field" }
        } finally {
            edt { PadBindings.reset(); window.dispose(); ControllerManager.forceDeactivateController() }
        }
    }

    private fun checkPointer() {
        val before = java.awt.MouseInfo.getPointerInfo().location
        waitFor("pointer window") { edt { window.isActive } }
        try {
            edt {
                ControllerManager.notifyControllerInput()
                pad.update(emptySet(), setOf(XboxButton.LS), System.currentTimeMillis())
            }
            Thread.sleep(760)
            edt { pad.update(emptySet(), emptySet(), System.currentTimeMillis()) }
            val middle = java.awt.MouseInfo.getPointerInfo().location
            val center = edt { java.awt.Point(window.x + window.width / 2, window.y + window.height / 2) }
            assertTrue(center.distance(middle) < 4.0, "pointer did not open")
            repeat(5) {
                edt { DesktopPadRouter.dispatch(ControllerEvent.AnalogScroll(0.55f, 0f)) }
                Thread.sleep(16)
            }
            assertTrue(java.awt.MouseInfo.getPointerInfo().location.x > middle.x)
            select()
            waitFor("pointer click") { clicks == 1 }
            back()
            println("WINDOW cursor open, move, click, back")
        } finally {
            if (edt { window.isActive }) java.awt.Robot().mouseMove(before.x, before.y)
        }
    }

    private fun audit() {
        val modals = setOf("Custom", "App Icon", "App Language", "Player", "Desktop Navigation", "Sidebar Style",
            "Auto-play Source Scope", "Allowed Addons", "Allowed Plugins", "Next Episode Threshold Mode",
            "Hold Speed", "Preferred Audio Language", "Secondary Audio Language", "Preferred Language",
            "Secondary Preferred Language", "Font", "Text Color", "Background Color", "Outline Color",
            "Decoder Priority", "Torrent profile", "Torrent cache size", "Badge position", "Fusion badge URLs",
            "Library Source", "Watch Progress", "Auto Stream Selection", "Controller bindings")
        val seen = mutableSetOf<String>()
        for (target in SettingsPage.entries.filter { it.isEnabledByPolicy() }) {
            open(target)
            if (target == SettingsPage.Root) input(ControllerDirection.Up)
            val ids = mutableSetOf<Int>()
            for (i in 0..64) {
                val id = checkNotNull(focus()) { "Lost focus on $target" }.id
                if (!ids.add(id)) break
                val name = label()
                if (name != null && name in modals && (name != "Player" || target == SettingsPage.PlaybackPlayer)) {
                    select()
                    waitFor("open $name") { ComposePopupFocus.active != null }
                    Thread.sleep(320)
                    val owner = ComposePopupFocus.active
                    val initial = focus()?.id
                    assertNotNull(initial)
                    assertNotEquals(id, initial, "Focus behind $name")
                    if (name == "Auto Stream Selection") {
                        assertEquals("Manual (choose stream)", label())
                        for (mode in listOf("Balanced", "Highest quality", "Fast start", "Portuguese audio")) {
                            down()
                            waitFor(mode) { label() == mode }
                        }
                    } else if (name == "Controller bindings") {
                        right()
                        select()
                        down()
                        down()
                        select()
                        waitFor("choose player binding") { ComposePopupFocus.active !== owner }
                        down()
                        select()
                        waitFor("saved binding") { PadBindings.target(true, XboxButton.X) == XboxButton.LB }
                        edt { PadBindings.reset() }
                        waitFor("return to bindings") { ComposePopupFocus.active === owner }
                    } else {
                        down()
                        if (name !in setOf("Allowed Addons", "Allowed Plugins")) {
                            waitFor("navigate $name") { focus()?.id != initial && focus() != null }
                        }
                    }
                    back()
                    waitFor("close $name") { ComposePopupFocus.active == null && focus()?.id == id }
                    seen += name
                    println("WINDOW modal $name")
                }
                down()
            }
            input(ControllerDirection.Up)
            assertNotNull(focus(), target.name)
            println("WINDOW page $target ${ids.size}")
        }
        assertEquals(emptySet(), modals - seen)
    }
}
