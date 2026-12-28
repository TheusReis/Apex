package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class PineappleMotion(private val source: ImageBitmap) : LivingScene {
    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase * tau
        drawImage(source)
        translate(top=13f) {
        drawImage(source)

        // Move the water with each blade. The displacement falls to zero at the roots.
        fun current(left: Float, right: Float, top: Int, root: Int, amplitude: Float, lag: Float) {
            for (y in top until root step 2) {
                val h = (root - y).toFloat() / (root - top)
                val dx = amplitude * h * h * (sin(2*t + lag + h) + .24f*sin(5*t + lag + 4*h))
                clipRect(left, y.toFloat(), right, y + 2f) {
                    drawImage(source, Offset(dx, 0f))
                }
            }
        }
        current(91f, 316f, 0, 122, 14f, 0f)
        current(0f, 55f, 202, 342, 5f, .45f)
        current(340f, 400f, 220, 356, 6f, -.6f)

        val foam = Color(0xFFFFF8D9)
        fun stream(x: Float, y: Float, drift: Float, count: Int, delay: Float) {
            repeat(count) { i ->
                val u = (phase * 2 + i.toFloat() / count + delay) % 1f
                val a = min(1f, min(u * 12, (1-u) * 7))
                val r = (3f + i % 3 * 1.5f) * (.65f + u)
                val center = Offset(
                    x + drift * (1 - exp(-6*u)) + 7*sin(13*u + i*4f + t),
                    y - (y + 12)*u
                )
                drawCircle(Color(0xFF89E9FC), r, center, .26f*a)
                drawCircle(foam, r, center, .84f*a, style = Stroke(1.25f))
                drawCircle(foam, .23f*r, center - Offset(.36f*r, .39f*r), a)
            }
        }
        stream(142f, 183f, -39f, 5, .07f)
        stream(286f, 262f, 47f, 6, .13f)
        stream(312f, 119f, 9f, 3, .26f)
        }
    }
}
