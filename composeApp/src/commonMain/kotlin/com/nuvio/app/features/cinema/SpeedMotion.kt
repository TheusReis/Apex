package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class SpeedMotion(private val source: ImageBitmap) : LivingScene {
    private val needle = polygon(187,180, 254,121, 315,82, 316,85, 214,181)
    private val ink = Color(0xFF191A20)
    private val cream = Color(0xFFFFE3B6)
    private val lamps = floatArrayOf(193f,219f,346f,368f)
    private val car = Path().apply {
        moveTo(7f,269f)
        lineTo(10f,242f)
        quadraticBezierTo(26f,232f,50f,227f)
        cubicTo(72f,205f,82f,192f,102f,188f)
        cubicTo(134f,179f,214f,180f,244f,189f)
        lineTo(270f,216f)
        quadraticBezierTo(288f,210f,285f,224f)
        quadraticBezierTo(385f,235f,389f,246f)
        quadraticBezierTo(395f,286f,377f,297f)
        lineTo(367f,309f)
        lineTo(353f,313f)
        cubicTo(348f,359f,300f,355f,291f,326f)
        lineTo(181f,325f)
        cubicTo(176f,357f,129f,350f,121f,309f)
        lineTo(76f,303f)
        cubicTo(73f,345f,27f,339f,28f,293f)
        lineTo(14f,283f)
        close()
    }
    // Reuse the unprinted centre of the dial behind the moving cutouts.
    private val repair = polygon(184,181,249,121,316,80,318,86,217,181)
    private val pivot = Offset(201f,180f)
    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase % 1f
        val a = tau*t
        val speed = wave(a)
        val distance = 9f*(t-.78f*sin(a)/tau)
        drawRect(ink,size=Size(400f,400f))
        translate(top = -21f) {
        // Continue the dark dial behind the car when the roof drops below the hub.
        for (j in 0..2) for (i in 0..4) {
            drawImage(source,androidx.compose.ui.unit.IntOffset(116,98),
                androidx.compose.ui.unit.IntSize(82,54),androidx.compose.ui.unit.IntOffset(i*82,178+j*54),
                androidx.compose.ui.unit.IntSize(82,54))
        }
        clipRect(0f,0f,400f,181f) { drawImage(source,Offset.Zero) }
        clipPath(repair) { drawImage(source,Offset(107f,0f)) }
        // Preserve the two outer ends of the dial below the needle axis.
        clipRect(0f,181f,62f,222f) { drawImage(source,Offset.Zero) }
        clipRect(310f,181f,400f,222f) { drawImage(source,Offset.Zero) }
        rotate(-104f+139f*speed+2f*sin(9*a),pivot) {
            clipPath(needle) { drawImage(source,Offset.Zero) }
        }
        drawCircle(cream,14f,pivot)
        drawCircle(ink,11f,pivot)
        drawCircle(Color(0xFFD93D2B),5f,pivot)
        glow(344f,161f,74f,Color(0xFFFF3820),.32f*ramp((speed-.73f)*4f))
        }
        drawLine(cream,Offset(-10f,316f),Offset(410f,334f),23f)
        drawLine(ink,Offset(-10f,312f),Offset(410f,323f),2f)
        clipRect(0f,351f,400f,400f) { drawImage(source,Offset.Zero) }
        // Tracking camera. Streaks retreat towards the left vanishing point.
        for (i in 0..46) {
            val u = (distance+i*.618034f)%1f
            val slope = .025f+(i*37%47)*.006f
            val x = 540f*(1f-u)*(1f-u)
            val start = Offset(x,315f+(x+50f)*slope)
            val length = (25f+speed*74f)*(1f-u)
            drawLine(if(i%3==0) ink else cream,start,start+Offset(length,length*slope),
                .6f+i%4*.52f,alpha=.8f*ramp((1f-u)*5f))
        }
        val zoom = .67f+.33f*speed
        translate(-45f*(1f-speed),.7f*sin(17*a)) {
            scale(zoom,zoom,Offset(198f,322f)) {
                drawOval(ink,Offset(28f,328f),Size(344f,20f))
                clipPath(car) { drawImage(source,Offset.Zero) }
                for (x in lamps) {
                    glow(x,262f,32f,cream,.55f*speed)
                    scale(1f,.045f,Offset(x,262f)) { glow(x,262f,63f,cream,.79f*speed) }
                }
            }
        }
    }
}

