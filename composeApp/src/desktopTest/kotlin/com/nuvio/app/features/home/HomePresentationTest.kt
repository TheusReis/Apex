package com.nuvio.app.features.home

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithTag
import com.nuvio.app.core.ui.LocalShelfHoverAllowed
import com.nuvio.app.core.ui.desktopPosterHoverScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.layout.onSizeChanged
import com.nuvio.app.features.catalog.CatalogTarget
import com.nuvio.app.features.home.components.HomeCatalogRowSection
import kotlin.test.assertTrue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.LocalInlinePosterHighlight
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.features.collection.Collection
import com.nuvio.app.features.collection.CollectionFolder
import com.nuvio.app.features.home.components.HomeCollectionRowSection
import com.nuvio.app.features.home.components.discoverGridColumns
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals

class HomePresentationTest {
    @get:Rule val compose = createComposeRule()

    @Test fun wheelCancelsDelayedHoverUntilPointerMovesAgain() {
        val allowed = mutableStateOf(true)
        var selections = 0
        compose.setContent {
            CompositionLocalProvider(LocalShelfHoverAllowed provides allowed) {
                Box(Modifier.size(120.dp).testTag("poster").desktopPosterHoverScale(
                    onHover = { selections++ },
                ))
            }
        }
        compose.mainClock.autoAdvance = false
        val poster = compose.onNodeWithTag("poster")
        poster.performMouseInput { moveTo(center) }
        compose.mainClock.advanceTimeBy(32)
        compose.runOnIdle { allowed.value = false }
        compose.mainClock.advanceTimeBy(240)
        compose.runOnIdle { assertEquals(0, selections) }
        poster.performMouseInput { moveTo(center + Offset(8f, 0f)) }
        compose.runOnIdle { allowed.value = true }
        compose.mainClock.advanceTimeBy(240)
        compose.runOnIdle { assertEquals(1, selections) }
    }

    @Test fun tvAddonAndMovieShelvesUseTheSameHeight() {
        val heights = mutableMapOf<String, Int>()
        compose.setContent {
            NuvioTheme {
                Column {
                    listOf("tv" to PosterShape.Landscape, "movie" to PosterShape.Poster).forEach { (type, shape) ->
                        val item = MetaPreview(type, type, "Teste", posterShape = shape)
                        HomeCatalogRowSection(
                            section = HomeCatalogSection(type, type, "", "Teste",
                                CatalogTarget.Addon("test", type, type), listOf(item)),
                            modifier = Modifier.onSizeChanged { heights[type] = it.height },
                            sectionPadding = 16.dp,
                            onPosterFocused = {},
                            onViewAllClick = {},
                        )
                    }
                }
            }
        }
        compose.runOnIdle {
            val tv = heights.getValue("tv")
            assertTrue(tv > 0 && kotlin.math.abs(tv - heights.getValue("movie")) <= 2, heights.toString())
        }
    }

    @Test fun discoveryGridFitsSevenPostersAtReferenceSize() {
        assertEquals(7, discoverGridColumns(1310.dp, 600.dp))
        assertEquals(2, discoverGridColumns(320.dp, 700.dp))
    }

    @Test fun movingPointerOverCollectionSelectsOnlyOnce() {
        val selected = mutableListOf<String>()
        val collection = Collection("genres", "Gêneros", folders = listOf(
            CollectionFolder("horror", "Terror", coverEmoji = "T"),
        ))
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalInlinePosterHighlight provides true) {
                    HomeCollectionRowSection(collection, onFolderFocused = { selected.add(it.id) },
                        onFolderClick = { _, _ -> })
                }
            }
        }
        compose.waitForIdle()
        assertEquals(emptyList(), selected)
        compose.onNodeWithText("T", useUnmergedTree = true).performMouseInput {
            moveTo(center)
            moveTo(center + Offset(3f, 0f))
            moveTo(center + Offset(6f, 0f))
        }
        compose.runOnIdle { assertEquals(listOf("horror"), selected) }
    }
}
