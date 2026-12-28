package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

internal class LaundryMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()

    // A short pressure pulse followed by progressively smaller reversals.
    private fun gust(seconds: Float): Float {
        if (seconds <= 0f || seconds >= 4f) return 0f
        return sin(seconds * 5.2f) * exp(-seconds * 1.05f) * (1f - ramp(seconds - 3f))
    }

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val seconds = 12f * (phase % 1f)
        val t = tau * (phase % 1f)
        drawImage(source, Offset.Zero)

        // The narrow yellow gap between the two silhouettes moves with the glove.
        // Keep a margin of sky on both sides so each row covers the original ink.
        for (y in 101..384) {
            val depth = (y - 101) / 283f
            val swing = sin(3f * t - .7f * depth) * 4f +
                gust(seconds - 2f - .25f * depth) * 27f +
                gust(seconds - 8f - .25f * depth) * 13f
            val dx = (depth * swing).roundToInt()
            val seam = when {
                y < 161 -> 158 - (y - 101) / 5
                y < 273 -> 146
                else -> 146 - (y - 273) / 5
            }
            if (y <= 329 && dx != 0) {
                // Leave enough yellow to cover the fingertips at peak rightward swing.
                val left = 12
                val row = IntSize(seam - left, 1)
                drawImage(source, IntOffset(left, y), row, IntOffset(left + dx, y), row)
            }

            // The gust reaches the cape later. Compress its folds toward the
            // right edge, keeping the off-frame fabric continuous on recoil.
            val arrival = 2.32f + depth * .72f
            val billow = 6f * sin(3f * t - 3f * depth) + 3f * sin(6f * t - 7f * depth) +
                47f * gust(seconds - arrival) + 23f * gust(seconds - arrival - 6f)
            val shift = (depth * billow).roundToInt()
            val start = seam + shift
            val edge = if (y <= 329) seam + dx else seam
            if (start > edge) {
                drawImage(source, IntOffset(seam - 4, y), IntSize(4, 1),
                    IntOffset(edge, y), IntSize(start - edge, 1))
            }
            if (shift != 0) {
                drawImage(source, IntOffset(seam, y), IntSize(400 - seam, 1),
                    IntOffset(start, y), IntSize(400 - start, 1))
            }
        }
    }
}
