package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.sin

internal class CloudMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    // Trace the isolated wisp above the right shoulder, keeping its printed grain.
    private val wisp = polygon(
        305,183, 313,178, 320,179, 325,174, 332,174, 336,168,
        343,167, 350,171, 356,170, 360,172, 369,170, 375,177,
        383,178, 387,181, 368,183, 355,182, 345,185, 330,184, 321,182
    )
    private val cloud = ImageBitmap(90, 26).also {
        Canvas(it).apply {
            translate(-302f, -164f)
            clipPath(wisp)
            drawImage(source, Offset.Zero, Paint())
        }
    }

    // Extend the dark folds past both edges for the moving hem.
    private val cloth = ImageBitmap(424, 400).also {
        val canvas = Canvas(it)
        val ink = Paint()
        canvas.drawImage(source, Offset(12f, 0f), ink)
        for (x in listOf(0, 399)) {
            canvas.drawImageRect(source, IntOffset(x, 0), IntSize(1, 400),
                IntOffset(if (x == 0) 0 else 412, 0), IntSize(12, 400), ink)
        }
    }

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val cycle = phase % 1f
        val t = tau * cycle
        drawImage(source)
        glow(198f, 75f, 105f, Color(0xFFFFDC92), .13f * wave(t))
        // Repeat beyond both sides so a cloud can straddle the loop boundary.
        fun drift(start: Float, height: Float, zoom: Float, opacity: Float) {
            val x = (start + cycle * 520f) % 520f
            for (left in listOf(x, x - 520f)) {
                if (left >= 400f || left + zoom * 90f <= 0f) continue
                translate(left, height + 2f * sin(t + height)) {
                    scale(zoom, zoom, Offset.Zero) { drawImage(cloud, alpha = opacity) }
                }
            }
        }
        drift(86f, 49f, 1.12f, .74f)
        drift(234f, 89f, 1.31f, .92f)

        // The collar stays pinned while successive ripples travel down the back.
        for (y in 193 until 400) {
            val depth = (y - 193) / 207f
            val sway = depth * (9f * sin(2f * t - depth * 4f) +
                2.6f * sin(3f * t - depth * 9f))
            clipRect(0f, y.toFloat(), 400f, y + 1f) {
                translate(left = sway - 12f) { drawImage(cloth) }
            }
        }
    }
}
