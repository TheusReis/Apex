package com.nuvio.app.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PosterZoomActionOverlayTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun fiveActionsFitAtTvScale() = checkActions(900, 576, horizontal = true)

    @Test
    fun fiveActionsFitUltrawide() = checkActions(900, 377, horizontal = true)

    @Test
    fun narrowWindowKeepsVerticalLayout() = checkActions(450, 576, horizontal = false)

    private fun checkActions(width: Int, height: Int, horizontal: Boolean) {
        val anchor = PosterZoomAnchor(Rect(0f, 0f, 320f, 180f), null, 12.dp)
        val actions = List(5) { PosterZoomOverlayAction(Icons.Default.Info, "Action $it") {} }
        val haze = HazeState()
        compose.setContent {
            Box(Modifier.size(width.dp, height.dp).testTag("root")) {
                NuvioPosterZoomActionOverlay(
                    imageUrl = null,
                    title = "Backrooms: Um Não-Lugar",
                    subtitle = "Filme",
                    anchor = anchor,
                    actions = actions,
                    hazeState = haze,
                    onDismissed = {},
                )
            }
        }
        compose.waitForIdle()
        val root = compose.onNodeWithTag("root").fetchSemanticsNode().boundsInRoot
        val last = compose.onNodeWithText("Action 4").fetchSemanticsNode().boundsInRoot
        assertEquals(horizontal, last.left > root.center.x, "Action placement: $last in $root")
        assertTrue(last.height > 0 && last.bottom < root.bottom - 8f, "Last action $last in $root")
    }

    @Test
    fun wideRowCardIsLiftedWithoutStretching() {
        var anchor by mutableStateOf<PosterZoomAnchor?>(null)
        compose.setContent {
            Box(Modifier.size(900.dp, 600.dp).testTag("root")) {
                Box(
                    modifier = Modifier
                        .width(800.dp)
                        .height(100.dp)
                        .posterCardClickable(
                            onClick = {},
                            onLongClick = { anchor = PosterZoomAnchorHolder.consume() },
                            hoverScaleEnabled = false,
                        )
                        .testTag("card"),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Box(Modifier.size(80.dp).background(Color.Red))
                }
                anchor?.let {
                    NuvioPosterZoomActionOverlay(
                        imageUrl = null,
                        title = "Episode",
                        subtitle = null,
                        anchor = it,
                        actions = emptyList(),
                        hazeState = HazeState(),
                        onDismissed = {},
                    )
                }
            }
        }

        compose.onNodeWithTag("card").performMouseInput { rightClick() }
        compose.waitForIdle()

        val pixels = compose.onNodeWithTag("root").captureToImage().toPixelMap()
        val red = buildList {
            for (x in 0 until pixels.width) {
                for (y in 0 until pixels.height) {
                    val color = pixels[x, y]
                    if (color.red > 0.8f && color.green < 0.1f && color.blue < 0.1f) add(x to y)
                }
            }
        }
        val width = red.maxOf { it.first } - red.minOf { it.first } + 1
        val height = red.maxOf { it.second } - red.minOf { it.second } + 1
        assertTrue(kotlin.math.abs(width - height) <= 2, "square drawn as ${width}x$height")
    }
}
