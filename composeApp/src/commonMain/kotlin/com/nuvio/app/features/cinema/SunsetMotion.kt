package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset

import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.*

internal class SunsetMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val disc = Path().apply {
        addOval(androidx.compose.ui.geometry.Rect(4f, 170f, 152f, 319f))
    }

    // Keep the grain and the silhouettes in the original print. The upper limb
    // of the sun can descend as far as the first bank of clouds.
    private val sky = Path().apply {
        moveTo(0f, 158f)
        lineTo(131f, 158f)
        lineTo(164f, 190f)
        lineTo(164f, 202f)
        lineTo(0f, 202f)
        close()
    }

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val t = tau * (phase % 1f)
        val dusk = .5f - .5f * cos(t)
        drawImage(source)
        clipPath(sky) {
            for (y in 158 until 202) {
                val weight = min((y - 158) / 11f, (202 - y) / 33f)
                val shift = 9f * dusk * weight
                clipRect(0f, y.toFloat(), 164f, y + 1f) {
                    drawImage(source, Offset(0f, shift))
                }
            }
        }

        // Sample only within each side of the solar rim. The cloud texture
        // travels through the disc while the bright edge stays registered.
        fun bank(top: Int, bottom: Int, left: Float, right: Float, dx: Float) {
            clipRect(left, top.toFloat(), right, bottom.toFloat()) {
                drawImage(source, Offset(dx, 0f))
            }
        }
        bank(113, 139, 0f, 91f, -18f * dusk)
        bank(143, 157, 56f, 115f, 9f * sin(t))
        clipPath(disc) {
            bank(202, 217, 60f, 152f, -12f * dusk)
            bank(229, 247, 0f, 153f, -14f * dusk)
            bank(266, 278, 90f, 153f, -11f * dusk)
            drawCircle(Brush.radialGradient(listOf(Color(0xffff7835), Color.Transparent), Offset(78f, 213f), 41f), 41f, Offset(78f, 213f), alpha = .45f * dusk)
        }

        // Deflect the wires together, pinning both ends at the crossarms.
        fun span(start: Int, end: Int, top: Int, bottom: Int, lag: Float) {

            for (x in start until end) {
                val u = (x - start).toFloat() / (end - start)
                val edge = top
                val strip = IntSize(1, bottom - edge)
                val sway = sin(u * tau * .5f) *
                    (2.2f * sin(3f * t - lag) + .85f * sin(5f * t - 4f * u))
                translate(0f, sway) {
                    drawImage(source, IntOffset(x, edge), strip, IntOffset(x, edge), strip)
                }
            }
        }
        span(72, 130, 256, 322, 0f)
        // Power failure advances across the sunset in successive blocks.
        val blackout = ramp((phase-.25f)/.24f)*(1f-ramp((phase-.64f)/.31f))
        drawRect(Brush.verticalGradient(listOf(Color(0x9F201238), Color(0x250A2353),
            Color(0xCE0F0C2B))), alpha=blackout)
        for (i in 0..2) {
            val u = (phase*2f+i*.23f)%1f
            val beam = Offset(60f+98f*u,305f)
            rotate(47f*sin(t+i*2f),beam) {
                val cone = Path().apply {
                    moveTo(beam.x,beam.y)
                    lineTo(beam.x-39f,73f)
                    lineTo(beam.x+39f,73f)
                    close()
                }
                drawPath(cone,Brush.verticalGradient(listOf(Color.Transparent,Color(0xffffdda7)),73f,305f),
                    alpha=.57f*blackout*sin(u*PI.toFloat()))
            }
        }

    }
}


