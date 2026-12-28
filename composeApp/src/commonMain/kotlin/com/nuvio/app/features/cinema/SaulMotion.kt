package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntSize
import kotlin.math.*

internal class SaulMotion(private val source: ImageBitmap) : LivingScene {
    private val print = IntSize(400, 400)
    private val body = Path().apply {
        moveTo(9f,275f)
        lineTo(16f,273f)
        lineTo(16f,253f)
        lineTo(21f,241f)
        lineTo(59f,236f)
        lineTo(101f,206f)
        cubicTo(114f,199f,190f,197f,237f,204f)
        quadraticBezierTo(252f,209f,287f,241f)
        cubicTo(325f,245f,365f,256f,380f,264f)
        lineTo(383f,279f)
        lineTo(391f,281f)
        lineTo(391f,293f)
        lineTo(382f,311f)
        lineTo(343f,320f)
        lineTo(287f,324f)
        cubicTo(280f,304f,279f,276f,251f,277f)
        cubicTo(230f,277f,222f,296f,223f,319f)
        lineTo(95f,312f)
        cubicTo(91f,287f,83f,271f,65f,272f)
        cubicTo(50f,272f,45f,286f,45f,303f)
        lineTo(24f,301f)
        lineTo(10f,293f)
        close()
    }
    private val lower = Path().apply {
        moveTo(0f,284f)
        lineTo(42f,284f)
        lineTo(63f,265f)
        lineTo(110f,291f)
        lineTo(210f,298f)
        lineTo(250f,263f)
        lineTo(302f,301f)
        lineTo(400f,290f)
        lineTo(400f,400f)
        lineTo(0f,400f)
        close()
    }
    private val coughs = floatArrayOf(1.57f, 3.82f, 4.23f, 6.35f, 6.67f, 7.04f, 7.91f, 8.75f, 9.63f, 10.14f)

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase * 12f
        val push = ramp((t-.5f)/5f)*(1f-ramp((t-8f)/4f))
        scale(1f+.23f*push,1f+.23f*push,Offset(210f,274f)) {
            ignition(t)
        }
    }

    private fun DrawScope.ignition(t: Float) {
        fun pulse(start: Float, end: Float) =
            ((t-start)*9f).coerceIn(0f,1f) * ((end-t)*6f).coerceIn(0f,1f)
        val crank = pulse(.42f,1.68f) + pulse(2.65f,4.3f) + pulse(5.38f,6.52f)
        val idle = pulse(6.38f,10.24f)
        val shake = crank * sin(31f*t) + idle * .36f * sin(53f*t)
        fun kick(start: Float): Float {
            val age = t-start
            return if (age in 0f..1.5f) sin(16f*age)*exp(-3.4f*age)*pulse(start, start+1.5f) else 0f
        }
        val roll = kick(1.46f) + kick(3.76f) + 1.6f*kick(6.28f) - kick(10.07f)
        drawImage(source, dstSize = print)
        // Extend the skyline down behind the roof, and the road up under the sills.
        clipPath(body) {
            translate(top = 9f) { drawImage(source, dstSize = print) }
            clipPath(lower) {
                translate(top = -9f) { drawImage(source, dstSize = print) }
            }
        }
        for (start in coughs) {
            val u = (t-start)/1.25f
            if (u !in 0f..1f) continue
            val center = Offset(33f-43f*u,299f-24f*u*u)
            val r = 5f+19f*u
            drawCircle(Brush.radialGradient(listOf(Color(0xFFB3A38F),Color.Transparent),center,r),
                r,center,alpha = .85f*(1f-u))
        }
        translate(.72f*shake, 1.55f*shake - 1.9f*roll) {
            rotate(.44f*shake - 1.35f*roll, Offset(169f,306f)) {
                clipPath(body) { drawImage(source, dstSize = print) }
                val light = (crank*(.44f+.3f*sin(31f*t)) + idle*.86f).coerceIn(0f,1f)
                if (light > 0f) {
                    for (lamp in listOf(Offset(330f,277f), Offset(376f,273f))) {
                        val r = if (lamp.x < 350f) 28f else 18f
                        drawCircle(Brush.radialGradient(listOf(Color.White,Color(0xAFFFF399),Color.Transparent),
                            lamp,r),r,lamp,alpha = light)
                    }
                }
            }
        }
    }
}
