package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import kotlin.math.sin

internal class FallsMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val foam = Color(0xfffff4df)
    private val current = Color(0xff6596a9)

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val surge = ramp((phase-.13f)/.23f)*(1f-ramp((phase-.66f)/.23f))
        val zoom = 1f+.66f*surge
        scale(zoom, zoom, Offset(236f,382f)) {
            surface.render(this) { valley(phase) }
        }
    }

    private fun DrawScope.valley(phase: Float) {
        val p = phase % 1f
        val t = 6.2831853f * p
        drawImage(source)

        // Keep the outer edge covered and taper the breeze to zero at the roots.
        fun sway(left: Float, right: Float, top: Int, base: Int, lag: Float, side: Float) {
            for (y in top until base) {
                val weight = (base - y).toFloat() / (base - top)
                val gust = sin(3f * t + lag + weight) + .32f * sin(7f * t + lag)
                val dx = side * weight * weight * (3.3f + 2.4f * gust)
                clipRect(left, y.toFloat(), right, y + 1f) {
                    drawImage(source, Offset(dx, 0f))
                }
            }
        }
        sway(0f, 78f, 98, 312, .2f, -1f)
        sway(333f, 400f, 217, 374, 1.5f, 1f)

        // The velocity changes sign around mid-loop. Spray and streams share the clock.
        val flow = 6f * p + 2.35f * sin(t)
        repeat(15) { i ->
            val u = (flow + i * .38197f) % 1f
            val lane = (i * 7 % 15) / 14f
            val x = 227f + 19f * lane + 6f * (1f - u) * (1f - u)
            val y = 328f + 49f * u
            val length = (3f + i % 6) * sin(3.141593f * u)
            drawLine(if (i % 3 == 0) current else foam,
                Offset(x, y), Offset(x - length * .22f * (1f - u), y + length),
                1.45f, StrokeCap.Round, alpha = .82f * sin(3.141593f * u))
        }
        repeat(18) { i ->
            val u = (flow * 2f + i * .618f) % 1f
            val side = if (i % 2 == 0) 1f else -1f
            val x = 237f + side * (4f + i % 7 + 18f * u)
            val y = 381f - (5f + i % 9) * 4f * u * (1f - u)
            drawCircle(foam, 1.65f * sin(3.141593f * u), Offset(x, y))
        }
        repeat(3) { i ->
            val u = (flow + i / 3f) % 1f
            val r = 8f + 25f * u
            drawOval(foam, Offset(236f - r, 383f + u * 4f), Size(r * 2f, 1f + u * 6f),
                alpha = .52f * (1f - u), style = Stroke(1f))
        }

        // The reversal pulls spray out of the falls and back into the sky.
        repeat(38) { i ->
            val u = (p*3f+i*.618f)%1f
            val reversed = ramp((-sin(t+1.5707963f)-.35f)*2f)
            val x = 237f+(i%7-3)*3f + u*(46f+8f*sin(5f*t+i))
            val y = 361f - u*(92f+4f*(i%9))
            drawLine(foam,Offset(x,y),Offset(x+1f,y-7f),
                2.2f,StrokeCap.Round,alpha=reversed*sin(u*3.1415926f))
        }
        // Loose needles rise out of the forest as the waterfall reverses.
        val lift = (-sin(t + 1.5707963f)).coerceAtLeast(0f)
        repeat(24) { i ->
            val x = (if (i % 2 == 0) 16f else 335f) + i * 23 % 54 + 6f * sin(t * 3 + i)
            val y = 335f + i * 11 % 43 - lift * lift * (159f + i * 13 % 120)
            val angle = t * 4f + i
            drawLine(Color(0xffd6ae62), Offset(x, y),
                Offset(x + 9f * sin(angle), y + 7f * sin(angle + 1.57f)),
                3f, StrokeCap.Round, alpha = lift)
        }
    }
}
