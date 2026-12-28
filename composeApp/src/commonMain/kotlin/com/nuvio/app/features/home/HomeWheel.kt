package com.nuvio.app.features.home

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.withFrameNanos
import kotlin.math.abs
import androidx.compose.foundation.MutatePriority
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal class HomeWheelTarget {
    var index = 0
        private set
    private var direction = 0
    private var previousTime = 0L
    private var accumulated = 0f

    fun advance(delta: Float, time: Long, first: Int, offset: Int, count: Int, moving: Boolean): Boolean {
        if (count == 0 || delta == 0f) return false
        val sign = if (delta > 0) 1 else -1
        val reversed = direction != sign
        if (reversed || time - previousTime > 260) accumulated = 0f
        direction = sign
        previousTime = time
        accumulated += abs(delta)
        if (accumulated < 1f) return false
        accumulated = 0f
        // Keep at most one extra shelf ahead. Reversals discard any pending destination.
        val adjacent = if (sign > 0) first + 1 else if (offset > 0) first else first - 1
        index = when {
            !moving || reversed -> adjacent
            sign > 0 -> minOf(index + 1, adjacent + 1)
            else -> maxOf(index - 1, adjacent - 1)
        }.coerceIn(0, count - 1)
        return index != first || offset != 0
    }
}

// Keep velocity across shelf boundaries and brake only for the final destination.
internal class ShelfMotion {
    private var velocity = 0f

    fun step(distance: Float, elapsedMs: Float): Float {
        val dt = elapsedMs.coerceIn(1f, 32f) / 1000f
        val acceleration = 85f // shelves / second²
        val direction = if (distance > 0f) 1f else -1f
        if (velocity * direction < 0f) velocity = 0f
        val speed = minOf(5.6f, abs(velocity) + acceleration * dt, sqrt(2f * acceleration * abs(distance)))
        val travel = (abs(velocity) + speed) * .5f * dt
        velocity = speed * direction
        return direction * minOf(travel, abs(distance))
    }
}

internal suspend fun LazyListState.followHomeWheel(
    wheel: HomeWheelTarget,
    onFrame: ((Int, Int) -> Unit)? = null,
) {
    scroll(MutatePriority.UserInput) {
        val motion = ShelfMotion()
        var index = firstVisibleItemIndex
        var offset = firstVisibleItemScrollOffset.toFloat()
        var lastFrame = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val elapsedMs = ((now - lastFrame) / 1_000_000f).coerceAtMost(17f)
            lastFrame = now
            val info = layoutInfo
            if (index !in 0 until info.totalItemsCount) break
            val target = wheel.index.coerceIn(0, info.totalItemsCount - 1)
            val row = info.visibleItemsInfo.firstOrNull { it.index == index }
                ?: info.visibleItemsInfo.firstOrNull() ?: break
            val stride = (row.size + info.mainAxisItemSpacing).coerceAtLeast(1).toFloat()
            // Keep the fractional position independent of interim lazy-list measurements.
            // A negative offset reveals the previous shelf, whose height is not yet known.
            val distance = (target - index) * stride - offset
            if (distance == 0f) break
            val step = motion.step(distance / stride, elapsedMs) * stride
            offset = if (abs(step) >= abs(distance)) (target - index) * stride else offset + step
            if (offset >= stride && index < info.totalItemsCount - 1) {
                index++
                offset -= stride
            }
            val pixels = offset.roundToInt()
            if (pixels != firstVisibleItemScrollOffset || index != firstVisibleItemIndex) {
                val delta = pixels - firstVisibleItemScrollOffset + (index - firstVisibleItemIndex) * stride
                if (abs(scrollBy(delta)) < .5f) break
                if (firstVisibleItemIndex != index) {
                    // Preserve subpixel progress when crossing the boundary in either direction.
                    index = firstVisibleItemIndex
                    offset = firstVisibleItemScrollOffset + (offset - pixels)
                }
                onFrame?.invoke(firstVisibleItemIndex, firstVisibleItemScrollOffset)
            }
            if (index == wheel.index && offset.roundToInt() == 0) break
        }
    }
}
