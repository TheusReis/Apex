package com.nuvio.app.features.settings

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.graphics.toAwtImage
import javax.imageio.ImageIO
import java.io.File
import com.nuvio.app.DesktopTvMode
import com.nuvio.app.LocalDesktopTvMode
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.features.home.*
import kotlin.test.*

@OptIn(ExperimentalTestApi::class)
class PersonalHomeSettingsTest {
    @Test fun interfaceOpensPersonalization() = runDesktopComposeUiTest(width = 1280, height = 760) {
        setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    SettingsScreen(topChromePadding = androidx.compose.ui.unit.Dp(0f))
                }
            }
        }
        onNode(hasText("Tela inicial") or hasText("Home screen")).performClick()
        waitForIdle()
        onNode(hasText("Usar histórico") or hasText("Use watch history")).assertIsDisplayed()
        onNode(hasText("Avisos de episódios novos") or hasText("New episode alerts")).assertIsDisplayed()
        ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File("build/home-interface-73.png"))
    }

    @Test fun controlsChangeOrderAndVisibility() = runDesktopComposeUiTest(width = 960, height = 720) {
        val rows = listOf(HomeCatalogSettingsItem("a", "Streaming", "Apex"),
            HomeCatalogSettingsItem("b", "Anime", "Apex"))
        var settings by mutableStateOf(PersonalHome())
        setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    LazyColumn(content = personalHomeRows(settings, settings.arrange(rows)) { settings = it })
                }
            }
        }
        onNodeWithText("Streaming").assertIsDisplayed()
        ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File("build/home-settings-73.png"))
        fun button(name: String, english: String) = onNode(hasContentDescription(name) or hasContentDescription(english))
        button("Subir Anime", "Move up Anime").performClick()
        waitForIdle()
        assertEquals(listOf("b", "a"), settings.order)
        button("Ocultar Streaming", "Hide Streaming").performClick()
        waitForIdle()
        assertEquals(setOf("a"), settings.hidden)
        button("Ocultar Anime", "Hide Anime").assertIsNotEnabled()
        onNode(hasText("Restaurar fileiras") or hasText("Reset rows")).performClick()
        waitForIdle()
        assertEquals(PersonalHome(), settings)
    }

    @Test fun settingsSurviveRestartAndStayWithProfile() {
        val disk = mutableMapOf<String, String>()
        fun open() = PersonalHomeStore(disk::get) { k, value -> disk[k] = value }
        val saved = PersonalHome(listOf("b","a"), setOf("a"), false, false, false)
        open().save(2, saved)
        assertEquals(PersonalHome(), open().state(1).value)
        assertEquals(saved, open().state(2).value)
        disk[disk.keys.single()] = "corrupt"
        assertEquals(PersonalHome(), open().state(2).value)
    }
}
