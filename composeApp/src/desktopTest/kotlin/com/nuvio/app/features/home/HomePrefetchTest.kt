package com.nuvio.app.features.home

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalPlatformPrefetchScheduler
import androidx.compose.ui.platform.PlatformPrefetchRequest
import androidx.compose.ui.platform.PlatformPrefetchRequestScope
import androidx.compose.ui.platform.PlatformPrefetchScheduler
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.NuvioReorderableLazyColumn
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(InternalComposeUiApi::class)
class HomePrefetchTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun requestsPrefetchForTheNextRowWithoutMeasuringTheWholeList() {
        val state = LazyListState()
        val measured = mutableSetOf<Int>()
        val requests = ArrayDeque<PlatformPrefetchRequest>()
        val scheduler = object : PlatformPrefetchScheduler, PlatformPrefetchRequestScope {
            override fun availableTimeNanos() = Long.MAX_VALUE
            override fun scheduleHighPriorityPrefetch(request: PlatformPrefetchRequest) {
                requests.addFirst(request)
            }
            override fun scheduleLowPriorityPrefetch(request: PlatformPrefetchRequest) {
                requests.addLast(request)
            }
        }
        compose.setContent {
            ProvideHomePrefetch {
                // Drive the queued work explicitly because the test scene has no desktop frame scheduler.
                CompositionLocalProvider(LocalPlatformPrefetchScheduler provides scheduler) {
                    NuvioReorderableLazyColumn(
                        state = state,
                        onReorder = null,
                        itemSpacing = 0.dp,
                        modifier = Modifier.size(600.dp, 500.dp),
                    ) {
                        items(32) { index ->
                            Spacer(
                                Modifier.size(600.dp, 350.dp).layout { measurable, constraints ->
                                    val placeable = measurable.measure(constraints)
                                    measured += index
                                    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                                },
                            )
                        }
                    }
                }
            }
        }
        compose.runOnIdle {
            assertTrue(state.dispatchRawDelta(24f) > 0f)
            assertEquals(listOf(0, 1), state.layoutInfo.visibleItemsInfo.map { it.index })
            assertEquals(1, requests.size)
            val request = requests.removeFirst()
            with(request) { scheduler.execute() }
            assertEquals(setOf(0, 1, 2), measured)
        }
    }
}
