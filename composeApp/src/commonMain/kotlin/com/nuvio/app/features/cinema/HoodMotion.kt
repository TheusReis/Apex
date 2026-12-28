package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class HoodMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val left = polygon(39,0, 104,0, 175,76, 184,132, 74,132)
    private val right = polygon(323,0, 400,0, 400,34, 314,131, 220,131, 248,48)
    private val brow = Path().apply {
        moveTo(93f,193f)
        cubicTo(147f,132f,173f,126f,241f,180f)
        lineTo(312f,230f)
        lineTo(312f,264f)
        lineTo(224f,213f)
        lineTo(161f,184f)
        lineTo(93f,220f)
        close()
    }
    private val mint = Color(0xFF31FFCB)
    private val arc = Path()

    private fun DrawScope.discharge(start: Offset, end: Offset, strength: Float, time: Float) {
        if (strength < .015f) return
        val delta = end - start
        val normal = Offset(-delta.y, delta.x) / delta.getDistance()
        arc.reset()
        arc.moveTo(start.x, start.y)
        for (i in 1..12) {
            val u = i / 12f
            val jitter = sin(time + i * 8.3f) * 7f + sin(time * 2f - i * 2.9f) * 4f
            val p = start + delta * u + normal * (jitter * sin(PI.toFloat() * u))
            arc.lineTo(p.x, p.y)
            if (i == 4 || i == 9) {
                val fork = p + normal * (if (i == 4) 13f else -12f)
                arc.lineTo(fork.x, fork.y)
                arc.lineTo(fork.x + delta.x * .11f, fork.y + delta.y * .11f)
                arc.moveTo(p.x, p.y)
            }
        }
        drawPath(arc, mint, strength * .22f, Stroke(8f))
        drawPath(arc, mint, strength, Stroke(3f))
        drawPath(arc, Color.White, strength, Stroke(1.2f))
        glow(start.x, start.y, 30f, mint, strength * .65f)
        glow(end.x, end.y, 24f, mint, strength * .55f)
    }

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val t = tau * (phase % 1f)
        val charge = wave(3f * t + .55f * sin(t)).pow(3)
        val flash = charge * (.69f + .31f * wave(18f * t))
        drawImage(source)

        // Flex each point from the sewn base, carrying the ink outline with it.
        fun bend(mask: Path, side: Float): Float {
            fun drift(u: Float) = u * u * (4f * sin(4f * t - u + side) +
                side * charge * (6f + 2f * sin(27f * t - u * 3f)))
            clipPath(mask) {
                for (y in 0 until 132) {
                    clipRect(0f, y.toFloat(), 400f, y + 1f) {
                        translate(left = drift(1f - y / 132f)) { drawImage(source) }
                    }
                }
            }
            return drift(.9f)
        }
        val a = bend(left, -1f)
        val b = bend(right, 1f)
        // Keep the respirator rigid while tension travels along the opening.
        clipPath(brow) {
            for (x in 93 until 312) {
                val u = (x - 93) / 219f
                val dy = sin(PI.toFloat() * u) * (1.7f * sin(4f * t - 7f * u) +
                    charge * (1.2f * sin(19f * t - 10f * u) - 2f))
                clipRect(x.toFloat(), 130f, x + 1f, 265f) {
                    translate(top = dy) { drawImage(source) }
                }
            }
        }
        discharge(Offset(122f,210f), Offset(283f,246f), flash*wave(6f*t), 22f*t)
        discharge(Offset(69f + a, 12f), Offset(111f, 143f), flash, 31f * t)
        discharge(Offset(363f + b, 14f), Offset(289f, 135f), flash, 37f * t)
        discharge(Offset(112f, 142f), Offset(232f, 111f), flash * wave(9f * t), 29f * t)
        discharge(Offset(287f, 145f), Offset(323f, 263f), flash * wave(9f * t + 3f), 33f * t)
    }
}
