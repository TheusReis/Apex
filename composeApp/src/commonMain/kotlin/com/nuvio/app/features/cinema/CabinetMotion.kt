package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.sin

internal class CabinetMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val background = ImageBitmap(400, 400).also {
        val canvas = Canvas(it)
        val paint = Paint()
        canvas.drawImage(source, Offset.Zero, paint)
        // Reflect the grain beside each flame inward, keeping the wax intact.
        fun clearFlame(x: Int, y: Int) {
            val strip = IntSize(1, 40)
            for (i in 0..9) for (side in listOf(-1, 1)) {
                val edge = x + if (side < 0) -1 else 0
                canvas.drawImageRect(source, IntOffset(edge + side * (19 - i), y), strip,
                    IntOffset(edge + side * i, y), strip, paint)
            }
        }
        clearFlame(70, 203)
        clearFlame(334, 207)
    }

    private fun ramp(t: Float): Float {
        val u = t.coerceIn(0f, 1f)
        return u * u * (3f - 2f * u)
    }

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val seconds = (phase % 1f) * 12f
        val angle = seconds * .5235988f
        drawImage(background)
        fun candle(x: Float, y: Float, gust: Float, returnAt: Float) {
            val age = seconds - gust
            val light = 1f - ramp(age / .42f) + ramp((seconds - returnAt) / .75f)
            val flutter = sin(angle * 29f + x) + .5f * sin(angle * 47f + x)
            val lean = 2f * flutter + 29f * ramp((age + .4f) / .65f) *
                (1f - ramp(age - .5f))
            val center = Offset(x + lean * .38f, y - 12f)
            val darkness = (1f - light) * .66f + .055f - .03f * flutter
            drawCircle(Brush.radialGradient(listOf(Color(0xff100e18).copy(alpha = darkness),
                Color.Transparent), Offset(x + 8f * sin(angle * 3f), y), 245f),
                245f, Offset(x + 8f * sin(angle * 3f), y))
            drawLine(Color(0xff38221b), Offset(x, y + 4f), Offset(x, y - 3f), 2f)
            if (light > 0f) {
                drawCircle(Brush.radialGradient(listOf(Color(0xffffa535).copy(alpha = light *
                    (.42f + .065f * flutter)), Color.Transparent), center, 68f), 68f, center)
                translate(x, y) {
                    scale(light, light * (1f + .075f * flutter), Offset.Zero) {
                        val flame = Path().apply {
                            moveTo(0f, 0f)
                            cubicTo(-15f, -6f, lean - 2f, -23f, lean, -38f)
                            cubicTo(lean + 1f, -23f, 16f, -7f, 0f, 0f)
                        }
                        drawPath(flame, Color(0xffffcf64))
                        drawCircle(Color(0xffffedaa), 4f, Offset(lean * .15f, -9f))
                        drawLine(Color(0xff84411b), Offset.Zero, Offset(0f, -5f), 1.4f)
                    }
                }
            }
            if (age in .32f..4.6f) {
                for (i in 0..80) {
                    val u = i / 80f
                    val opacity = ramp((age - .32f - 2.5f * u) * 5f) *
                        (1f - ramp((age - 1f - 2.5f * u) / 1.1f)) * (1f - u)
                    if (opacity <= 0f) continue
                    val drift = 16f * sin(3f * u) + (2f + 12f * u) *
                        sin(13f * u - age * 3f) * ramp(u * 8f)
                    drawCircle(Color(0xffe9dcc6), 1.3f + u * 5f,
                        Offset(x + drift, y - 4f - u * 93f), alpha = opacity * .21f)
                }
            }
        }
        candle(70f, 241f, 3.2f, 9.5f)
        candle(334f, 245f, 4.1f, 8.7f)
    }
}
