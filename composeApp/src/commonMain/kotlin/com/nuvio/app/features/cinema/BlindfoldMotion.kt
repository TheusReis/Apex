package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.cos
import kotlin.math.sin

internal class BlindfoldMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val lenses = Path().apply {
        addOval(Rect(Offset(120f, 182f), 46f))
        addOval(Rect(Offset(259f, 162f), 46f))
    }
    private val fold = Path().apply {
        moveTo(49f, 242f)
        lineTo(293f, 202f)
        lineTo(365f, 169f)
        lineTo(338f, 246f)
        cubicTo(274f, 258f, 234f, 277f, 180f, 293f)
        lineTo(55f, 327f)
        lineTo(55f, 308f)
        lineTo(39f, 302f)
        close()
    }
    private val ice = Color(0xFF71DFFF)
    private fun point(a: Float): Offset {
        val x = 111f * cos(a)
        return Offset(189f + x, 171f - .145f * x + 27f * sin(2f * a))
    }
    private val infinity = Path().apply {
        moveTo(300f, 154.905f)
        for (i in 1..160) {
            val p = point(tau * i / 160f)
            lineTo(p.x, p.y)
        }
        close()
    }

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val t = tau * (phase % 1f)
        drawImage(source)
        // Keep the stitched perimeter and the overlapping rear flap stationary.
        clipPath(fold) {
            for (x in 40 until 365) {
                val u = (x - 40) / 325f
                val ripple = sin(u * tau * .5f) *
                    (3.6f * sin(3f * t - 9f * u) + 1.3f * sin(5f * t - 16f * u))
                clipRect(x.toFloat(), 169f, x + 1f, 327f) {
                    translate(top = ripple) { drawImage(source) }
                    drawRect(ice, alpha = .055f * wave(3f * t - 9f * u))
                }
            }
        }
        val pulse = wave(2f * t)
        // A faint thread crosses the bridge and brightens inside the glass.
        drawPath(infinity, ice, .18f * pulse, style = Stroke(1f))
        clipPath(lenses) {
            drawPath(infinity, ice, .09f + .12f * pulse, style = Stroke(7f))
            drawPath(infinity, ice, .38f + .5f * pulse, style = Stroke(1.4f))
            for (side in 0..1) {
                val a = 2f * t + side * tau * .5f
                val head = point(a)
                glow(head.x, head.y, 38f, ice, .58f)
                for (i in 24 downTo 0) {
                    val strength = 1f - i / 25f
                    drawCircle(Color.White, 2.1f * strength, point(a - i * .019f), strength)
                }
            }
        }
    }
}
