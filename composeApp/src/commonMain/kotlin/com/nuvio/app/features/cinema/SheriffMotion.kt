package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class SheriffMotion(private val source: ImageBitmap) : LivingScene {
    private val tips = listOf(
        Offset(94f,235f), Offset(94f,336f), Offset(206f,371f),
        Offset(205f,193f), Offset(310f,237f), Offset(314f,335f)
    )
    private val badge = polygon(101,232,173,237,201,193,210,192,237,236,309,235,
        310,241,272,282,313,333,306,336,239,319,210,370,201,371,
        172,317,94,337,94,330,136,278,95,239).let { star ->
        tips.fold(star) { shape, tip ->
            Path.combine(PathOperation.Union, shape, Path().apply { addOval(Rect(tip, 13f)) })
        }
    }
    private val ink = Color(0xFF302B34)
    private val sand = Color(0xFFFFCA80)
    private val sun = Color(0xFFFFEDC0)
    private val coat = polygon(-4,-31,2,-33,6,-29,3,-23,4,-15,-2,-17,-5,-14)
    private val metal = source.pigment(1.4f,.65f,0f,-255f)

    private fun DrawScope.walker(x: Float, y: Float, sizeFactor: Float, step: Float, index: Int) {
        translate(x,y) {
            scale(sizeFactor,sizeFactor,Offset.Zero) {
                drawOval(ink,Offset(-14f,-2f),Size(20f,4f),alpha=.46f)
                val sway = sin(step + .45f*index*sin(step))
                val drop = 1.5f*wave(step*2f)
                for (side in listOf(-1f,1f)) {
                    val knee = Offset(2f+side*3f*sway,-8f+drop)
                    val foot = Offset(side*(5f+index)*sway,-1f-max(0f,side*cos(step))*3f)
                    drawLine(ink,Offset(side,-17f+drop),knee,3.8f)
                    drawLine(ink,knee,foot,2.9f,StrokeCap.Round)
                    drawLine(ink,foot,foot+Offset(2f,0f),2f)
                }
                translate(0f,drop) {
                    rotate(5f*sway + 12f*(index-1),Offset(0f,-16f)) {
                        drawPath(coat,ink)
                        drawCircle(ink,3.6f,Offset(5f,-35f))
                        drawLine(ink,Offset(3f,-29f),Offset(12f,-24f+sway),3f)
                        drawLine(ink,Offset(12f,-24f+sway),Offset(19f,-30f+6f*index+3f*sway),2f)
                        drawLine(ink,Offset(-2f,-29f),Offset(-6f-3f*sway,-14f),2.6f)
                    }
                }
            }
        }
    }

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase % 1f
        drawImage(source)
        // Stagger the walkers across three depths of the highway.
        for (i in 0..2) {
            val u = (t+i*.31f)%1f
            walker(-55f+510f*u,158f+36f*i,.84f+.41f*i,tau*(u*(19-i*4)+i*.3f),i)
        }
        for (i in 0..42) {
            val u = (2f*t+i*.618f)%1f
            val x = 600f*u-100f
            val y = 163f+i*2.9f+9f*sin(tau*u+i)
            val a = wave(tau*u)
            if (i%4 == 0) scale(2.8f,.55f,Offset(x,y)) {
                glow(x,y,38f,sand,.29f*a)
            }
            drawCircle(sand,1.3f,Offset(x,y),alpha=.76f*a)
        }
        clipPath(badge) {
            drawImage(source)
            val x = -70f+560f*((t*2f)%1f)
            clipPath(polygon((x+12).toInt(),170,(x+70).toInt(),170,
                (x-8).toInt(),400,(x-66).toInt(),400)) {
                drawImage(metal,alpha=.46f,blendMode=BlendMode.Screen)
            }
        }
        tips.forEach { p ->
            val age = (2f*t-(p.x+.34f*(p.y-285f)+70f)/560f+1f)%1f
            if (age < .12f) {
                val a = wave(tau*age/.12f)
                val c = p-Offset(5f,6f)
                glow(c.x,c.y,23f,sun,.9f*a)
                val d = Offset(12f*a,0f)
                drawLine(sun,c-d,c+d,1.4f,alpha=a)
                val v = Offset(0f,8f*a)
                drawLine(sun,c-v,c+v,1.4f,alpha=a)
            }
        }
    }
}

