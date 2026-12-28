package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class CrescentMotion(private val source: ImageBitmap) : LivingScene {
    private val gold = Color(0xffffedac)
    private val rose = Color(0xffff9abb)
    private val star = polygon(0,-11,2,-2,8,0,2,2,0,11,-2,2,-8,0,-2,-2)
    private val wand = Path().apply {
        moveTo(191f,7f)
        cubicTo(254f,12f,258f,105f,204f,129f)
        cubicTo(165f,143f,126f,124f,120f,83f)
        lineTo(116f,82f)
        quadraticBezierTo(109f,128f,143f,158f)
        quadraticBezierTo(139f,177f,159f,185f)
        quadraticBezierTo(162f,197f,172f,201f)
        quadraticBezierTo(171f,213f,179f,223f)
        lineTo(178f,231f)
        lineTo(182f,233f)
        quadraticBezierTo(187f,298f,181f,353f)
        lineTo(176f,358f)
        lineTo(180f,369f)
        cubicTo(180f,395f,219f,396f,220f,368f)
        lineTo(223f,357f)
        lineTo(218f,352f)
        quadraticBezierTo(213f,292f,218f,233f)
        lineTo(222f,229f)
        lineTo(220f,223f)
        quadraticBezierTo(228f,211f,227f,202f)
        quadraticBezierTo(238f,197f,241f,186f)
        quadraticBezierTo(258f,178f,260f,157f)
        cubicTo(325f,102f,282f,-7f,191f,3f)
        close()
    }

    // Fill the space behind the print with violet paper sampled above the left cloud.
    private val sky = ImageBitmap(400,400).also {
        val canvas = Canvas(it)
        val paint = Paint()
        canvas.drawImage(source, Offset.Zero, paint)
        canvas.clipPath(wand)
        for (y in 0..390 step 60) {
            canvas.save()
            canvas.clipRect(100f,y.toFloat(),300f,y+60f)
            canvas.drawImage(source, Offset(100f,y.toFloat()),paint)
            canvas.clipRect(206f,y.toFloat(),300f,y+60f)
            canvas.drawImage(source, Offset(206f,y.toFloat()),paint)
            canvas.restore()
        }
    }

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val a = tau*(phase%1f)
        val beat = 2*a
        val flash = wave(beat-1.1f).pow(6)
        drawImage(sky)
        translate(6*sin(a), 2f-4*cos(beat)) {
            scale(.87f,.87f, Offset(200f,200f)) {
            rotate(5*sin(beat)+2*sin(a), Offset(200f,224f)) {
                clipPath(wand) { drawImage(source) }
                // The pulse climbs the handle, lights both stones and leaves the horns.
                val u = ramp((beat%tau)/3.4f)
                glow(199f,366f-201*u,23f,rose,.78f*sin(u*tau*.5f).coerceAtLeast(0f))
                glow(199f,205f,29f,rose,.86f*wave(beat+.7f).pow(9))
                glow(199f,166f,47f,rose,.94f*wave(beat).pow(7))
                glow(187f,70f,94f,gold,.56f*flash)
                for (i in 0..1) {
                    val x = if (i == 0) 118f else 194f
                    val y = if (i == 0) 86f else 6f
                    glow(x,y,26f,gold,.9f*flash)
                    translate(x,y) {
                        scale(.01f+flash, pivot=Offset.Zero) { drawPath(star,Color.White,alpha=flash) }
                    }
                }
                for (i in 0..17) {
                    val t = (beat/tau+.42f-i*.013f)%1f
                    val power = sin(t*tau*.5f).pow(2)
                    val angle = i*2.4f+t*2f
                    val radius = 9f+t*(114f+i%4*15f)
                    val x = 186f+radius*cos(angle)
                    val y = 73f+radius*sin(angle)+45*t
                    translate(x,y) {
                        scale(.01f+power*(.25f+i%4*.13f),pivot=Offset.Zero) {
                            drawPath(star,if (i%3==0) Color.White else gold,alpha=power)
                        }
                    }
                }
            }
        }
        }
    }
}
