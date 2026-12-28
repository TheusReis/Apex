package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class BoilerMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val gauge = Offset(275f, 35f)
    private val dial = Path().apply {
        addOval(androidx.compose.ui.geometry.Rect(gauge, 17f))
    }
    private val steam = Color(0xffeee7cf)

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val t = (phase % 1f) * tau
        val pressure = (.5f - .5f * cos(t * 2f)).pow(3)
        drawImage(source)
        clipPath(dial) {
            rotate(-85f + pressure * (142f + 5f * sin(38f*t)), gauge) {
                drawImage(source)
            }
        }
        glow(275f, 35f, 31f, Color(0xffff5520), .38f * pressure)
        // The hanging knit shudders under pressure. Pin both shoulders and the pipes.
        for (row in 220 until 400) {
            val y = row.toFloat()
            val weight = (y - 220f) / 180f
            val dx = weight * (3f * sin(3f*t - weight * 2f) +
                pressure * 4f * sin(19f*t - weight * 6f))
            clipRect(29f, y, 330f + min(0f, y - 325f) * .14f, y + 1f) {
                drawImage(source, Offset(dx, 0f))
            }
        }
        // Two short releases at the elbow and safety vent.
        for (i in 0 until 36) {
            val age = (phase * 2f + i / 36f) % 1f
            val lift = age * 69f
            val x = if (i % 2 == 0) 40f + age * 108f else 277f - age * 129f
            val y = if (i % 2 == 0) 126f else 114f
            glow(x + 9f * age * sin(i * 7f + t * 4f), y - lift,
                4f + age * 33f, steam, pressure * sin(age * PI.toFloat()) * .46f)
        }
    }
}
