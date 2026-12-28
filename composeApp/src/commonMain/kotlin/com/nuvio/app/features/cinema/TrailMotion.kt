package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class TrailMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val sun = Offset(265f, 78f)
    private val glow = Brush.radialGradient(
        listOf(Color(0xFFFFEF98), Color(0x80FFBB52), Color.Transparent), sun, 76f
    )
    private val windows = listOf(
        Offset(11f, 170f), Offset(27f, 184f), Offset(40f, 199f),
        Offset(73f, 194f), Offset(85f, 204f), Offset(194f, 209f),
        Offset(228f, 174f), Offset(242f, 188f), Offset(292f, 154f),
        Offset(330f, 185f), Offset(340f, 199f), Offset(353f, 173f),
        Offset(376f, 153f), Offset(388f, 167f)
    )
    private val leaf = Path().apply {
        moveTo(-3f, 0f)
        quadraticBezierTo(0f, -2.6f, 3f, 0f)
        quadraticBezierTo(0f, 2.2f, -3f, 0f)
        close()
    }

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val loop = phase % 1f
        val t = tau * loop
        drawImage(source)
        // Carry the original printed cloud texture across the sky. Ease the
        // displacement to zero at the sun's rim and above the raised gloves.
        for (y in 0 until 94) {
            val edge = ((94 - y) / 19f).coerceAtMost(1f)
            val shift = edge * (14f * sin(t - y * .022f) + 3f * sin(2f * t + y * .05f))
            val gap = sqrt(max(0f, 39f * 39f - (78f - y) * (78f - y)))
            clipRect(0f, y.toFloat(), 400f, y + 1f) {
                fun drift(left: Float, right: Float) {
                    val stretch = 1f + (17f * edge + (if (left == 0f) -shift else shift)) / (right - left)
                    val pivot = if (left == 0f) right else left
                    clipRect(left, 0f, right, 94f) {
                        scale(stretch, 1f, Offset(pivot, 0f)) { drawImage(source) }
                    }
                }
                drift(0f, sun.x - gap)
                drift(sun.x + gap, 400f)
            }
        }
        // Daybreak travels down the avenue, reaching the steps last.
        val dawn = wave(t)
        val line = 29f + 420f * dawn
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0xA2172546)),
            line - 108f, line + 92f))
        drawCircle(glow, 76f, sun, alpha = .16f + .74f * dawn)
        for (i in 0..6) {
            val u = (loop + i / 7f) % 1f
            val x = 470f - 550f * u
            val y = 50f + i * 6f + 8f * sin(i + tau * u)
            val flutter = 5.7f * sin(14f * tau * u + i)
            val wing = Color(0xFF4C3537)
            for (side in listOf(-1f,1f)) {
                drawLine(wing, Offset(x,y), Offset(x+side*4f,y-2f),1.6f)
                drawLine(wing, Offset(x+side*4f,y-2f), Offset(x+side*9f,y+flutter),1.1f)
            }
        }
        windows.forEachIndexed { i, point ->
            val light = (.5f + .5f * sin((2 + i % 3) * t + i * 2.4f)).pow(3)
            drawCircle(Color(0xFFFFBD67), 3f, point, alpha = .18f * light)
            drawRect(Color(0xFFFFE2A6), point - Offset(1f, 1.5f), Size(2f, 3f), alpha = .86f * light)
        }
        // Stagger the falls and fade each leaf under the canopy and at the curb.
        repeat(14) { i ->
            val u = (loop * 2f + i * .381966f) % 1f
            val side = if (i % 2 == 0) 1f else -1f
            val x = (if (side > 0f) 0f else 400f) + side *
                (12f + i * 17 % 39 + 22f * u + 10f * sin(tau * 2f * u + i))
            val y = 216f + i * 11 % 30 + 79f * u + 4f * sin(tau * 3f * u)
            translate(x, y) {
                rotate(720f * u + i * 31f, Offset.Zero) {
                    scale(2.3f, 1.6f + .75f * sin(5f * tau * u), Offset.Zero) {
                        drawPath(leaf, if (i % 3 == 0) Color(0xFF974620) else Color(0xFFEEA451),
                            alpha = .9f * sin(PI.toFloat() * u).coerceAtLeast(0f))
                    }
                }
            }
        }
    }
}

