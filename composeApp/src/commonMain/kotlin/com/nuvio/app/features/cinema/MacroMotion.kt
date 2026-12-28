package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.cos
import kotlin.math.sin

internal class MacroMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val blade = Path().apply {
        moveTo(-22f, 0f)
        cubicTo(-12f, -13f, 6f, -10f, 22f, -2f)
        cubicTo(9f, 0f, -1f, 16f, -22f, 0f)
        close()
    }
    private val fold = Path().apply {
        moveTo(-22f, 0f)
        quadraticBezierTo(-4f, -4f, 22f, -2f)
        cubicTo(9f, 0f, -1f, 16f, -22f, 0f)
        close()
    }

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        drawImage(source)
        // The world grows around the stationary print. Keep the upper leaves
        // in the open red field and let the nearest ones cross the ant below.
        val cycle = phase % 1f
        val zoom = wave(tau * cycle)
        for (i in 0 until 10) {
            val near = i >= 6
            val fall = ((if (near) 2f else 1f) * cycle + i * .381966f) % 1f
            val angle = tau * fall + i * 2.4f
            val side = if (i % 2 == 0) 1f else -1f
            val y = -100f + 600f * fall
            val x = 36f + (i * 29 % 68) + 28f * sin(angle * 2f) +
                (if (near) 83f else 0f) * wave(tau * ((y - 150f) / 400f).coerceIn(0f, 1f))
            val magnification = if (near) .64f + 1.58f * zoom else .29f + .64f * zoom
            translate(if (side > 0f) x else 400f - x, y) {
                rotate(side * (angle * 57.29578f + 32f * sin(angle * 3f)), Offset.Zero) {
                    scale(magnification, magnification * (.15f + .85f * kotlin.math.abs(cos(angle * 3f))), Offset.Zero) {
                        val rim = if (near) Color(0xFFFFD493) else Color(0xFFFD9952)
                        drawPath(blade, if (near) Color(0xFF57241C) else Color(0xFFBF3520))
                        drawPath(fold, if (near) Color(0xFF251D1A) else Color(0xFF942D21))
                        drawPath(blade, rim, style = Stroke(.8f))
                        drawLine(rim, Offset(-28f, 1f), Offset(14f, -2f), .8f)
                        for (j in -1..1) {
                            val vein = j * 6f
                            drawLine(rim, Offset(vein - 5f, -1f), Offset(vein, -5f), .55f)
                        }
                    }
                }
            }
        }
    }
}

