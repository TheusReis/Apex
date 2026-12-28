package com.nuvio.app.features.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFalse

class HomeWheelTest {
    @get:Rule val compose = createComposeRule()

    @Test fun rapidInputDoesNotRestartAtShelfBoundariesOrOvershoot() {
        for (direction in listOf(1f, -1f)) {
            val motion = ShelfMotion()
            var position = 0f
            var destination = 1f
            repeat(60) { frame ->
                if (frame == 4) destination = 2f
                if (frame == 9) destination = 3f
                val distance = destination - position
                if (distance > 0f) {
                    val step = direction * motion.step(direction * distance, 16f)
                    assertTrue(step > 0f && step <= distance)
                    if (position in .85f..1.15f || position in 1.85f..2.15f) assertEquals(5.6f * .016f, step, .0001f)
                    position += step
                }
            }
            assertEquals(3f, position)
            assertTrue(direction * motion.step(-direction, 16f) < 0f)
        }
    }

    @Test fun smallDeltasAccumulateAndReversalDropsQueuedShelves() {
        val wheel = HomeWheelTarget()
        assertFalse(wheel.advance(.4f, 0, 3, 0, 10, false))
        assertTrue(wheel.advance(.7f, 10, 3, 0, 10, false))
        assertEquals(4, wheel.index)
        repeat(15) { wheel.advance(1f, 20L + it, 3, 25, 10, true) }
        assertEquals(5, wheel.index)
        wheel.advance(-1f, 40, 3, 25, 10, true)
        assertEquals(3, wheel.index)
        assertFalse(wheel.advance(-1f, 60, 0, 0, 10, false))
    }

    @Test fun coldAndWarmShelvesNeverReplayPartOfADescent() {
        lateinit var state: LazyListState
        lateinit var scope: CoroutineScope
        compose.setContent {
            scope = rememberCoroutineScope()
            state = rememberLazyListState()
            LazyColumn(Modifier.size(400.dp, 340.dp), state,
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 96.dp)) {
                items(14, key = { "shelf-$it" }) { Box(Modifier.height(256.dp)) }
            }
        }
        val wheel = HomeWheelTarget()
        val stride = compose.runOnIdle {
            val info = state.layoutInfo
            info.visibleItemsInfo.first().size + info.mainAxisItemSpacing
        }
        repeat(2) {
            for (direction in listOf(1, -1)) {
                val positions = mutableListOf<Int>()
                var resetInjected = false
                compose.runOnIdle {
                    wheel.advance(direction.toFloat(), 0, state.firstVisibleItemIndex, 0, 14, false)
                    scope.launch {
                        state.followHomeWheel(wheel) { index, offset ->
                            positions.add(index * stride + offset)
                            // Reproduce the observed jump back to the beginning of a moving shelf.
                            if (direction > 0 && index == 3 && offset > 90 && !resetInjected) {
                                resetInjected = true
                                state.dispatchRawDelta(-offset.toFloat())
                            }
                            if (index in 1..7 && wheel.index in 1..7)
                                wheel.advance(direction.toFloat(), 10, index, offset, 14, true)
                        }
                    }
                }
                compose.runOnIdle {
                    assertTrue(positions.isNotEmpty())
                    if (direction > 0) assertTrue(resetInjected)
                    // A 17 ms frame at 5.6 shelves/sec travels under 10% of a row.
                    positions.zipWithNext().forEach { (a, b) ->
                        val travel = (b - a) * direction
                        assertTrue(travel >= 0 && travel <= stride * .10f + 1f, "$a -> $b, stride=$stride")
                    }
                    assertEquals(if (direction > 0) 8 else 0, state.firstVisibleItemIndex)
                    assertEquals(0, state.firstVisibleItemScrollOffset)
                }
            }
        }
    }

    @Test fun reversingMidShelfDropsTheQueuedDestination() {
        lateinit var state: LazyListState
        lateinit var scope: CoroutineScope
        val wheel = HomeWheelTarget()
        compose.setContent {
            scope = rememberCoroutineScope()
            state = rememberLazyListState()
            LazyColumn(Modifier.size(400.dp, 340.dp), state,
                cacheWindow = androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow(
                    ahead = 640.dp, behind = 300.dp),
                contentPadding = PaddingValues(bottom = 96.dp)) {
                items(10) { Box(Modifier.height(256.dp)) }
            }
        }
        val frames = mutableListOf<Int>()
        compose.runOnIdle {
            wheel.advance(1f, 0, 0, 0, 10, false)
            scope.launch {
                state.followHomeWheel(wheel) { index, offset ->
                    frames.add(index * 100000 + offset)
                    if (frames.size == 2) wheel.advance(1f, 32, index, offset, 10, true)
                    if (frames.size == 6) wheel.advance(-1f, 96, index, offset, 10, true)
                }
            }
        }
        compose.runOnIdle {
            assertTrue(frames.size > 6)
            assertTrue(frames.take(6).zipWithNext().all { (a, b) -> b > a })
            assertTrue(frames.drop(5).zipWithNext().all { (a, b) -> b < a })
            assertEquals(0, frames.last())
        }
    }

    @Test fun scrollsBothWaysAcrossUnequalRowsWithoutBouncing() {
        lateinit var state: LazyListState
        lateinit var scope: CoroutineScope
        val wheel = HomeWheelTarget()
        compose.setContent {
            scope = rememberCoroutineScope()
            state = rememberLazyListState()
            LazyColumn(Modifier.size(400.dp, 260.dp), state, contentPadding = PaddingValues(bottom = 260.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                items(6) { i -> Box(Modifier.height(if (i % 2 == 0) 140.dp else 280.dp)) }
            }
        }
        fun move(delta: Float, expected: Int) {
            compose.runOnIdle {
                wheel.advance(delta, 0L, state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset, 6, false)
                scope.launch { state.followHomeWheel(wheel) }
            }
            compose.runOnIdle {
                assertEquals(expected, state.firstVisibleItemIndex)
                assertEquals(0, state.firstVisibleItemScrollOffset)
            }
        }
        move(1f, 1)
        move(1f, 2)
        move(-1f, 1)
        move(-1f, 0)
    }
}
