package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.sin

internal class BeachMotion(private val source: ImageBitmap) : LivingScene {
    private val star = Path().apply {
        moveTo(186f,39f)
        quadraticBezierTo(198f,21f,209f,39f)
        lineTo(233f,85f)
        lineTo(286f,94f)
        quadraticBezierTo(305f,98f,292f,114f)
        lineTo(256f,149f)
        lineTo(264f,194f)
        lineTo(255f,211f)
        lineTo(246f,211f)
        lineTo(197f,186f)
        lineTo(143f,213f)
        quadraticBezierTo(122f,220f,126f,199f)
        lineTo(138f,149f)
        lineTo(102f,114f)
        quadraticBezierTo(90f,98f,110f,94f)
        lineTo(161f,85f)
        close()
    }

    // Continue the sky at the same height so its blue fades toward the horizon.
    private val sky = ImageBitmap(400,400).also { bitmap ->
        val canvas = Canvas(bitmap)
        val paint = Paint()
        canvas.drawImage(source,Offset.Zero,paint)
        canvas.clipPath(star)
        fun fillBand(top: Int, bottom: Int, sample: Int) {
            val tile = IntSize(16,bottom-top)
            for (x in 90 until 305 step 16) {
                canvas.drawImageRect(source,IntOffset(sample,top),tile,IntOffset(x,top),tile,paint)
            }
        }
        fillBand(20,76,142)
        fillBand(76,140,78)
        fillBand(140,220,107)
    }

    private val shore = polygon(0,315, 150,315, 250,330, 261,340, 309,345,
        306,371, 244,383, 225,400, 0,400)
    private val surface = PrintSurface()

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val angle = tau*(phase%1f)
        drawImage(sky)
        translate(-5f+11f*sin(angle),-5f+15f*sin(2f*angle)) {
            rotate(11f*sin(angle*2),Offset(198f,127f)) { clipPath(star) { drawImage(source) } }
        }
        // Keep the rock face in front of the lower point.
        clipPath(cliff) { drawImage(source) }

        clipPath(shore) {
            for (y in 315 until 400) {
                val depth = ((y-315)/42f).coerceAtMost(1f)
                val surge = .055f*sin(3f*angle-depth*1.8f) + .014f*sin(6f*angle-y*.13f)
                clipRect(0f,y.toFloat(),310f,y+1f) {
                    scale(1f+depth*surge,1f,Offset.Zero) { drawImage(source) }
                }
            }
        }
    }

    private val cliff = polygon(244,210, 250,205, 255,206, 259,185, 266,173,
        270,166, 280,164, 280,225, 244,225)
}
