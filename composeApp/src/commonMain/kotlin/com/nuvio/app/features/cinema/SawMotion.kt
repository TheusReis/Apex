package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class SawMotion(private val source: ImageBitmap) : LivingScene {
    private val saw = polygon(
        0,258,21,249,32,224,64,209,61,183,65,174,124,144,140,144,154,152,
        183,213,334,149,357,144,376,151,387,174,379,204,350,222,184,304,
        186,317,177,331,153,327,74,358,40,366,35,354,0,367,0,342,
        8,342,3,328,3,302,8,287,0,292

    ).apply {
        fillType = PathFillType.EvenOdd
        addPath(polygon(17,340,11,328,11,304,18,288,33,281,43,331))
        moveTo(73f,205f)
        lineTo(73f,187f)
        lineTo(132f,164f)
        lineTo(144f,169f)
        lineTo(167f,219f)
        lineTo(153f,214f)
        lineTo(128f,205f)
        lineTo(108f,212f)
        lineTo(96f,200f)
        lineTo(83f,199f)
        close()
    }
    private val chip = polygon(280,128,287,109,301,101,294,119)
    private val tooth = polygon(-6,1,0,-6,7,-8,4,-3,6,1)
    private val ink = Color(0xFF17232D)
    private val cream = Color(0xFFFFDFAB)

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        drawImage(source)
        val t = tau * (phase % 1f)
        val rev = wave(3*t).pow(2)
        // Replace the print under the moving tool, including its antialiased edge.
        drawPath(saw, Color(0xff334657))
        drawPath(saw, Color(0xff334657), style = Stroke(3.5f))
        val shake = .35f + 1.8f*rev
        translate(shake*sin(61*t), shake*cos(73*t)) {
            clipPath(saw) { drawImage(source) }
            // Follow both rails and the semicircular nose, accelerating on each rev.
            translate(173f,261f) {
                rotate(-23.5f, Offset.Zero) {
                    val length = 193f
                    val radius = 37f
                    val loop = 2*length + radius*PI.toFloat()
                    val travel = 5*t - 1.25f*sin(3*t)
                    for (i in 0 until 32) {
                        val s = loop*((i/32f + travel/tau)%1f)
                        val angle = ((s-length)/radius).coerceIn(0f,PI.toFloat())
                        val x = min(s,min(length,loop-s)) + radius*sin(angle)
                        translate(x,-radius*cos(angle)) {
                            rotate(angle*180f/PI.toFloat(), Offset.Zero) {
                                drawPath(tooth,ink)
                                drawLine(cream,Offset(0f,-5f),Offset(6f,-8f),1.6f)
                            }
                        }
                    }
                }
            }
        }
        glow(371f,166f,38f,cream,rev*.52f)
        for (i in 0 until 23) {
            val u = (phase*3f+i*.618034f)%1f
            val side = if (i%3==0) 1f else -1f
            val x = 374f-u*(47f+i*6f)
            val y = 173f+side*u*(90f+74f*sin(i*2.4f))+u*u*48f
            val size = (.16f+.08f*(i%5))*sin(PI.toFloat()*u).coerceAtLeast(0f)
            if (size < .015f) continue
            translate(x-290f,y-115f) {
                val center = Offset(290f,115f)
                rotate(540f*u+i*37f,center) {
                    scale(size,size,center) {
                        clipPath(chip) { drawImage(source) }
                    }
                }
            }
        }
    }
}

