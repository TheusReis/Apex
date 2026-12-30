package com.apex.app.features.home

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import com.apex.app.LocalApexBrand
import com.apex.app.core.ui.ApexTheme
import com.apex.app.features.catalog.CatalogScreen
import com.apex.app.features.catalog.CatalogTarget
import com.apex.app.features.home.components.HomeContinueWatchingSection
import com.apex.app.features.tracking.WatchProgressSource
import com.apex.app.features.watchprogress.ContinueWatchingItem
import com.apex.app.features.watchprogress.ContinueWatchingSectionStyle
import kotlin.test.*

@OptIn(ExperimentalTestApi::class)
class PersonalHomeScreenTest {
    @Test fun expandedRecommendationsPreserveOrder() = runDesktopComposeUiTest(width = 1280, height = 720) {
        val items = listOf("Zeta", "Alfa").map { MetaPreview(it, "movie", it, poster = "file:///test-$it.png") }
        setContent {
            ApexTheme {
                CatalogScreen("Sugestões", "Trakt", CatalogTarget.CollectionSource(ApexHome.id, BECAUSE_ROW,
                    BECAUSE_ROW, "movie"), onBack = {}, recommendations = items)
            }
        }
        val first = onNodeWithContentDescription("Zeta", useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode()
        val second = onNodeWithContentDescription("Alfa", useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode()
        assertTrue(first.boundsInRoot.left < second.boundsInRoot.left)
    }

    @Test fun selectingReleaseCountFocusesTheNewEpisode() = runDesktopComposeUiTest(width = 1080, height = 600) {
        val entries = (1..9).map {
            ContinueWatchingItem("sample$it", "test", "v$it", "Test $it", "", null,
                isNextUp = true, resumePositionMs = 0, durationMs = 0, progressFraction = 0f, isReleaseAlert = it == 9)
        }
        var focused: String? = null
        setContent {
            ApexTheme {
                CompositionLocalProvider(LocalApexBrand provides true) {
                    HomeContinueWatchingSection(entries, ContinueWatchingSectionStyle.Card,
                        WatchProgressSource.NUVIO_SYNC, onItemFocused = { focused = it.parentMetaId })
                }
            }
        }
        onNode(hasText("1 série com novidade", substring = true) or hasText("1 updated series", substring = true)).performClick()
        waitForIdle()
        assertEquals("sample9", focused)
    }
}
