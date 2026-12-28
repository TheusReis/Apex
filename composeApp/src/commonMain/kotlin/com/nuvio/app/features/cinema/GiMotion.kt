package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.sin

internal class GiMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val left = Path().apply {
        moveTo(242f, 311f)
        cubicTo(224f, 326f, 209f, 349f, 195f, 386f)
        lineTo(217f, 390f)
        lineTo(239f, 404f)
        lineTo(244f, 404f)
        cubicTo(248f, 374f, 252f, 333f, 261f, 318f)
        lineTo(256f, 301f)
        close()
    }
    private val right = Path().apply {
        moveTo(274f, 311f)
        cubicTo(278f, 334f, 280f, 369f, 285f, 401f)
        lineTo(309f, 388f)
        lineTo(329f, 393f)
        cubicTo(318f, 356f, 307f, 321f, 280f, 303f)
        close()
    }
    private val folds = Path().apply {
        moveTo(94f, 220f)
        lineTo(120f, 196f)
        lineTo(270f, 178f)
        lineTo(318f, 200f)
        lineTo(338f, 216f)
        lineTo(340f, 244f)
        lineTo(365f, 274f)
        lineTo(390f, 292f)
        lineTo(10f, 292f)
        lineTo(36f, 255f)
        lineTo(90f, 236f)
        close()
    }
    private val stone = Path().apply {
        moveTo(-5f, 1f)
        lineTo(-3f, -3f)
        lineTo(2f, -4f)
        lineTo(5f, 1f)
        lineTo(1f, 4f)
        lineTo(-4f, 3f)
        close()
    }
    private val glint = Path().apply {
        moveTo(-4f, 1f)
        lineTo(-2.5f, -2.6f)
        lineTo(2f, -3.5f)
        lineTo(0f, 0f)
        close()
    }
    private val stones = listOf(14f, 35f, 71f, 111f, 158f, 302f, 355f, 387f)

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val t = tau * (phase % 1f)
        val gust = .5f + .5f * sin(t * 2f)
        drawImage(source)
        clipPath(folds) {
            for (row in 185 until 292) {
                val y = row.toFloat()
                val weight = sin((y - 185f) * tau / 214f)
                val shift = weight * (1f + 4f * gust) *
                    (sin(t * 5f - y * .055f) + .28f * sin(t * 9f - y * .12f))
                clipRect(0f, y, 400f, y + 1f) {
                    drawImage(source, Offset(shift, 0f))
                }
            }
        }
        // Extend the adjacent fabric and rock under the trailing edges.
        fun flutter(tail: Path, pivot: Offset, lag: Float) {
            val angle = (.7f + 3.3f * gust) *
                (1.3f + sin(t * 5f + lag) + .3f * sin(t * 11f + lag))
            clipPath(tail) { drawImage(source, Offset(20f, 0f)) }
            rotate(-angle, pivot) { clipPath(tail) { drawImage(source) } }
        }
        flutter(right, Offset(278f, 309f), .9f)
        flutter(left, Offset(252f, 309f), 0f)
        stones.forEachIndexed { i, x ->
            val beat = t * 2f + i * .38f
            val lift = .5f + .5f * sin(beat)
            val y = (if (x < 48f || x > 340f) 314f else 254f) -
                (110f + i % 3 * 23f) * lift - 4f * sin(t * 7f + i)
            translate(x + 4f * sin(beat), y) {
                rotate(360f * phase + i * 74f, Offset.Zero) {
                    scale(.89f + (i * 5 % 7) * .14f, Offset.Zero) {
                        drawPath(stone, Color(0xFF382B24))
                        drawPath(glint, Color(0xFFD1A979))
                    }
                }
            }
        }
    }
}
