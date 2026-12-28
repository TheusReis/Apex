package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.sin

internal class FishingMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val tip = Offset(358f, 25f)
    private val bobber = Path().apply {
        moveTo(354f, 183f)
        cubicTo(353f, 169f, 361f, 169f, 360f, 183f)
        cubicTo(370f, 185f, 373f, 209f, 360f, 213f)
        cubicTo(360f, 231f, 353f, 231f, 354f, 213f)
        cubicTo(341f, 210f, 342f, 186f, 354f, 183f)
        close()
    }

    // Sample at matching heights to carry the island contour and wave crests
    // across the spaces originally occupied by the line and float.
    private val background = ImageBitmap(400, 400).also { bitmap ->
        val canvas = Canvas(bitmap)
        val ink = Paint()
        canvas.drawImage(source, Offset.Zero, ink)
        fun patch(x: Int, y: Int, width: Int, height: Int, sampleX: Int) {
            val size = IntSize(width, height)
            canvas.drawImageRect(source, IntOffset(sampleX, y), size, IntOffset(x, y), size, ink)
        }
        patch(354, 26, 8, 146, 363)
        patch(350, 172, 14, 11, 365)
        patch(342, 183, 32, 31, 308)
        patch(350, 214, 14, 14, 365)
    }

    private val sea = Path().apply {
        moveTo(0f, 151f)
        lineTo(303f, 151f)
        lineTo(266f, 264f)
        lineTo(251f, 222f)
        quadraticBezierTo(246f, 188f, 188f, 191f)
        cubicTo(175f, 160f, 121f, 158f, 112f, 195f)
        cubicTo(69f, 192f, 64f, 202f, 49f, 265f)
        lineTo(42f, 265f)
        lineTo(42f, 251f)
        lineTo(0f, 246f)
        close()
        moveTo(324f, 151f)
        lineTo(400f, 151f)
        lineTo(400f, 350f)
        lineTo(360f, 348f)
        lineTo(360f, 254f)
        lineTo(294f, 251f)
        close()
    }

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val bite = wave(phase*tau*2f)
        val zoom = 1f + .82f*bite
        scale(zoom,zoom,Offset(381f,214f)) {
            surface.render(this) { shore(phase) }
        }
    }

    private fun DrawScope.shore(phase: Float) {
        val t = tau * (phase % 1f)
        drawImage(background)
        clipPath(sea) {
            for (y in 151 until 350) {
                val depth = ((y - 151) / 120f).coerceAtMost(1f)
                val drift = (.45f + 1.6f * depth) * sin(3f * t - y * .19f) +
                    .55f * sin(5f * t - y * .47f)
                clipRect(0f, y.toFloat(), 400f, y + 1f) {
                    translate(left = drift) { drawImage(background) }
                }
            }
        }
        rotate(7.1f * sin(4f * t) + 1.3f * sin(3f * t) + 3.4f, tip) {
            val pull = 33f*wave(t*2f).let { it*it*it*it }
            drawLine(Color(0xAD403831), tip, Offset(357f, 175f+pull), 1.55f)
            translate(top=pull) { clipPath(bobber) { drawImage(source) } }
            for (i in 0..2) {
                val u = (phase*2f+i*.15f)%1f
                val radius = 42f*u
                drawOval(Color(0xffe3fcff),Offset(357f-radius,216f-8f*u),androidx.compose.ui.geometry.Size(radius*2f,16f*u),alpha=.88f*(1f-u),style=Stroke(1.4f))
            }
        }
    }
}
