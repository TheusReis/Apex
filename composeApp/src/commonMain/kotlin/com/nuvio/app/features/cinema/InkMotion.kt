package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.*

internal class InkMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val ink = Color(0xFF151516)
    private val shine = Color(0xFFEFE2CB)
    private val row = IntSize(400, 1)
    private val neck = Path()

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val t = phase * tau
        val lift = wave(3f * t)
        // Keep the apex pinned. The narrow neck trails the weight of the face.
        for (y in 0 until 400) {
            val h = y / 400f
            val sy = y + 32f * lift * h * sin(PI.toFloat() * h)
            val bend = 16f * sin(t * 2f - h * 5f) * sin(PI.toFloat() * h)
            val width = (400f + 34f * lift * h * sin(PI.toFloat() * h)
                - 32f * wave(t * 3f + 1f) * exp(-((h - .27f) * 7f).pow(2))).roundToInt()
            val x = (200f + bend - width / 2f).roundToInt()
            if (x > 0 || x + width < 400) {
                drawImage(source, IntOffset(0, y), row, IntOffset(0, y), row)
            }
            drawImage(source, IntOffset(0, sy.roundToInt().coerceIn(0, 399)), row,
                IntOffset(x, y), IntSize(width, 1))
        }

        // Each bead emerges from inside the silhouette and sinks back into it.
        for (i in 0..3) {
            val side = if (i % 2 == 0) -1f else 1f
            val a = 2f * t + i * 1.61f
            val reach = wave(a)
            val upper = i < 2
            val base = if (upper) 24f else 68f
            // Rise along the circular rim so the entire lower bead clears the frame.
            val y = if (upper) 145f + 35f * sin(a) else 321f - 46f * reach + 9f * sin(a)
            val distance = base + (if (upper) 118f else 88f) * reach
            val radius = (if (upper) 10f else 14f) * (.75f + .25f * reach)
            translate(200f, y) {
                scale(side, 1f, Offset.Zero) {
                    val pinch = (1f - reach / .73f).coerceIn(0f, 1f)
                    if (pinch > 0f) {
                        val middle = (base + distance) * .5f
                        val root = 24f * pinch
                        val tip = radius * sqrt(pinch)
                        neck.reset()
                        neck.moveTo(base, -root)
                        neck.cubicTo(middle, -pinch, middle, -pinch, distance, -tip)
                        neck.lineTo(distance, tip)
                        neck.cubicTo(middle, pinch, middle, pinch, base, root)
                        neck.close()
                        drawPath(neck, ink)
                    }
                    drawCircle(ink, radius, Offset(distance, 0f))
                    rotate(-side * 34f, Offset(distance, 0f)) {
                        drawOval(shine, Offset(distance - side * radius * .6f - 1.3f, -radius * .48f),
                            Size(2.6f, radius * .72f), alpha = reach)
                    }
                }
            }
        }
    }
}

