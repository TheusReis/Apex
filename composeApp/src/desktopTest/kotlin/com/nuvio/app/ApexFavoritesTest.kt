package com.nuvio.app

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import javax.imageio.ImageIO
import java.io.File
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.NuvioTheme
import kotlinx.serialization.json.JsonObject
import org.junit.Rule
import kotlin.test.*

class ApexFavoritesTest {
    @get:Rule val compose = createComposeRule()

    @Test fun fourVisibleDragBetweenRowsAndPersist() {
        val entries = (1..4).map { ProfileFavorite("Título $it", it, "movie") }
        val current = mutableStateOf(entries)
        compose.setContent {
            NuvioTheme {
                Box(Modifier.width(440.dp)) {
                    SelectedFavorites(current.value) { current.value = it }
                }
            }
        }
        fun tile(id: Int) = compose.onNodeWithTag("favorite_tile_movie:$id", useUnmergedTree = true)
        for (id in 1..4) tile(id).assertIsDisplayed()
        ImageIO.write(compose.onRoot().captureToImage().toAwtImage(), "png", File("build/favorites-grid.png"))
        val first = tile(1).fetchSemanticsNode().boundsInRoot.center
        val last = tile(4).fetchSemanticsNode().boundsInRoot.center
        assertTrue(last.y > first.y)
        tile(4).performTouchInput { swipe(center, center + (first - last), durationMillis = 500) }
        compose.waitForIdle()
        val moved = current.value
        assertEquals(listOf(4, 1, 2, 3), moved.map { it.tmdbId })
        val empty = JsonObject(emptyMap())
        assertEquals(moved, readProfileFavorites(ProfileDraft.read(empty).copy(favorites = moved).update(empty)))
    }
}
