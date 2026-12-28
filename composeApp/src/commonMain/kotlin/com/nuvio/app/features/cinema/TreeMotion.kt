package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.sin

internal class TreeMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val bridge = polygon(108,195, 134,213, 171,220, 183,225,
        180,248, 155,248, 135,254, 110,238)
    private val left = polygon(17,121, 102,122, 115,170, 113,204, 106,211,
        114,244, 91,253, 79,226, 67,228, 75,302, 19,287)
    private val crown = polygon(118,140, 151,141, 197,151, 233,164, 262,157,
        309,140, 316,211, 323,264, 268,276, 253,250, 244,238,
        268,204, 230,197, 231,176, 192,173, 186,191, 157,193, 167,217, 114,215)
    private val right = polygon(312,104, 376,103, 374,208, 353,233,
        337,228, 344,178, 318,193)

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val t = tau * (phase % 1f)
        drawImage(source)

        // Bend the hanging foliage progressively below each attachment point.
        fun sway(mask: androidx.compose.ui.graphics.Path, top: Int, bottom: Int, lag: Float) {
            clipPath(mask) {
                for (y in top until bottom) {
                    val depth = (y - top).toFloat() / (bottom - top)
                    val wind = 5.6f * sin(3f*t - lag - depth) + 1.4f * sin(5f*t - 2f*depth)
                    clipRect(0f, y.toFloat(), 400f, y + 1f) {
                        drawImage(source, Offset(depth * depth * wind, 0f))
                    }
                }
            }
        }
        sway(left, 145, 300, 0f)
        sway(right, 113, 232, 1.7f)
        sway(crown, 135, 276, .8f)

        // Keep both landings fixed while the suspended span flexes.
        clipPath(bridge) {
            for (x in 110 until 181) {
                val sag = sin((x - 110) * tau / 142f)
                clipRect(x.toFloat(), 190f, x + 1f, 255f) {
                    drawImage(source, Offset(0f, sag * 3.2f * sin(4f*t)))
                }
            }
        }
        clipRect(32f, 13f, 132f, 72f) {
            rotate(3.8f * sin(3f*t), Offset(89f, 72f)) { drawImage(source) }
        }
        for (x in 344 until 381) {
            val d = (x - 344) / 33f
            val flutter = d * (4f * sin(9f*t - 7f*d) + 1.6f * sin(14f*t - 10f*d))
            clipRect(x.toFloat(), 17f, x + 1f, 56f) {
                drawImage(source, Offset(0f, flutter))
            }
        }

        // Dusk settles under the canopy, then the windows light up one by one.
        val dusk = ramp((phase-.18f)/.26f)*(1f-ramp((phase-.72f)/.24f))
        drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(
            listOf(Color(0xff243874),Color(0xff142042))),alpha=.67f*dusk)
        fun lamp(x: Float, y: Float, delay: Float) {
            val light = ramp(dusk*2f-delay*.22f)*(.87f+.12f*sin(7f*t+delay))
            glow(x, y, 38f, Color(0xFFFFAC34), light)
            glow(x, y, 8f, Color(0xFFFFED91), light)
        }
        lamp(255f, 68f, 0f)
        lamp(284f, 146f, 2f)
        lamp(85f, 182f, 4f)
        lamp(35f, 201f, 4.5f)
    }
}
