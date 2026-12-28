package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class WaveMotion(private val source: ImageBitmap) : LivingScene {
    private val mantle = Path().apply {
        moveTo(25f, 409f)
        cubicTo(65f, 352f, 157f, 282f, 225f, 292f)
        cubicTo(280f, 299f, 290f, 273f, 337f, 248f)
        quadraticBezierTo(364f, 235f, 405f, 241f)
        lineTo(405f, 410f)
        close()
    }
    private val steel = Path().apply {
        moveTo(231f, 294f)
        lineTo(282f, 159f)
        lineTo(297f, 161f)
        lineTo(248f, 294f)
        close()
    }
    private val glint = Brush.linearGradient(
        listOf(Color.Transparent, Color.White, Color.Transparent),
        Offset(240f, -14f), Offset(273f, 14f)
    )

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase * (2 * PI).toFloat()
        drawImage(source)
        // A travelling swell loses amplitude before reaching the blade.
        clipRect(0f, 0f, 230f, 400f) {
            for (i in 0 until 230 step 2) {
                val x = i.toFloat()
                val strength = ((228f - x) / 85f).coerceIn(0f, 1f)
                val lift = strength * (14f * sin(4*t - .024f*x) + 3f * sin(8*t - .048f*x))
                clipRect(x, 0f, x + 2f, 400f) {
                    scale(1f, 1.10f, Offset(0f, 200f)) {
                        translate(top = lift) { drawImage(source) }
                    }
                }
            }
        }
        for (i in 0 until 38) {
            val age = (phase * 5 + i * .618034f) % 1f
            val rise = sin(PI.toFloat() * age)
            val high = i % 2 == 0
            val x = (if (high) 135f else 150f) + i * 37 % 57
            val y = (if (high) 41f else 221f) + i * 13 % 28
            drawCircle(Color(0xFFFFEFDD), (.8f + i % 4 * .52f) * rise,
                Offset(x + age * (25 + i % 30), y + 28f * age - rise * (25 + i % 40)),
                alpha = rise * .92f)
        }
        clipPath(steel) {
            translate(top = 355f - 270f * (phase * 3 % 1f)) {
                drawRect(glint, Offset(220f, -40f), androidx.compose.ui.geometry.Size(100f, 80f), alpha = .84f)
            }
        }
        // Keep the fabric attached at the sword and let the free ends ripple.
        clipPath(mantle) {
            for (i in 24 until 400 step 2) {
                val x = i.toFloat()
                val flutter = min(1f, abs(x - 249f) / 135f) *
                    (4f * sin(3*t + x*.038f) + 1.4f * sin(6*t + x*.055f))
                clipRect(x, 230f, x + 2f, 400f) {
                    scale(1f, 1f + flutter / 105f, Offset(x, 400f)) {
                        drawImage(source)
                    }
                }
            }
        }
    }
}
