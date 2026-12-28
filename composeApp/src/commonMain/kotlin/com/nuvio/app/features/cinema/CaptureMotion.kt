package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class CaptureMotion(private val source: ImageBitmap) : LivingScene {
    private val hub = Offset(198.5f, 216f)
    private val shell = Path().apply { addOval(Rect(hub, 98.6f)) }
    private val moss = polygon(
        98,302, 115,292, 132,288, 138,291, 146,289, 152,294,
        161,292, 169,298, 181,298, 187,294, 194,296, 200,292,
        210,293, 217,288, 223,289, 228,285, 236,282, 246,286,
        252,284, 261,286, 270,282, 285,288, 304,288, 304,320, 98,320
    )
    private val red = Color(0xFFFF4432)
    private val gold = Color(0xFFFFE783)
    private val star = polygon(
        0,-13, 3,-3, 11,0, 3,3, 0,13, -3,3, -11,0, -3,-3
    )

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        drawImage(source)
        val seconds = (phase % 1f)*12f
        // Three attempts, each settling a little sooner against the moss.
        val attempt = floor(seconds/2f).toInt()
        val t = ((seconds%2f)/(1.55f-.14f*attempt)).coerceIn(0f,1f)
        if (attempt < 3 && t < 1f) {
            val pulse = wave(tau*t)
            val angle = (24f-4f*attempt)*sin(tau*t)*pulse
            scale(1f+.016f*pulse, 1f+.016f*pulse, hub) {
                rotate(angle, hub) {
                    clipPath(shell) { drawImage(source) }
                }
            }
            clipPath(moss) { drawImage(source) }
            drawCircle(red, 14f, hub, alpha = .88f*pulse)
            glow(hub.x,hub.y,45f,red,pulse)
        }

        val finish = seconds-5.85f
        if (finish in 0f..3f) {
            val light = ramp(finish*6f)*ramp(3f-finish)
            glow(hub.x,hub.y,48f,gold,light)
            drawCircle(gold,14f,hub,alpha = light*.73f)
            for (i in -1..1) {
                val u = (finish-.12f*abs(i))/1.65f
                if (u <= 0f || u >= 1f) continue
                val flare = sin(u*tau*.5f)
                val x = hub.x+i*(45f+104f*u)
                val y = 136f-234f*u+211f*u*u+abs(i)*29f
                glow(x,y,28f,gold,.72f*flare)
                translate(x,y) {
                    rotate(55f*i*u,Offset.Zero) {
                        scale(flare,flare,Offset.Zero) { drawPath(star,gold) }
                    }
                }
            }
        }
    }
}
