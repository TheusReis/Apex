package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*
import kotlin.random.Random

internal class ShelterMotion : LivingScene {
    private val surface = PrintSurface()
    private val ink = Color(0xFF0B1C2A)
    private val steel = Color(0xFF32759A)
    private val edge = Color(0xFF87C1C9)
    private val gold = Color(0xFFFFC447)
    private val light = Color(0xFFFFF0AE)
    private val rust = Color(0xFF984729)
    private val hub = Offset(200f, 200f)
    private val opening = Path().apply { addOval(Rect(40f,40f,360f,360f)) }
    private val cog = Path().apply {
        repeat(16) { n ->
            fun vertex(angle: Float, r: Float) {
                val a = (n + angle) * tau / 16
                val x = 200 + r * cos(a)
                val y = 200 + r * sin(a)
                if (n == 0 && angle == 0f) moveTo(x,y) else lineTo(x,y)
            }
            vertex(0f,163f)
            vertex(.21f,163f)
            vertex(.29f,183f)
            vertex(.71f,183f)
            vertex(.79f,163f)
        }
        close()
    }
    private val numeral = polygon(0,0,46,0,57,11,57,41,49,49,57,57,57,89,46,100,
        0,100,0,81,35,81,35,59,10,59,10,40,35,40,35,19,0,19)
    private val grain = Random(33).run {
        List(3600) { Offset(nextFloat()*400,nextFloat()*400) }
    }

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val t = tau * (phase % 1f)
        val travel = ((wave(t)-.12f)/.7f).coerceIn(0f,1f)
        val shift = travel * travel * (3-2*travel) * 323
        drawRect(ink)
        drawCircle(steel,194f)
        drawCircle(ink,188f)
        repeat(48) {
            rotate(it*7.5f,hub) {
                drawPath(polygon(190,15,208,15,201,31,184,31), if (it%2==0) gold else steel)
            }
        }
        drawCircle(edge,164f)
        clipPath(opening) { desert(t) }
        translate(-shift,0f) {
            rotate(-shift*.335f,hub) {
                translate(9f,6f) { drawPath(cog,ink) }
                drawPath(cog,Brush.linearGradient(listOf(edge,steel,ink),Offset(90f,40f),Offset(290f,360f)))
                drawPath(cog,ink,style=Stroke(4f))
                drawCircle(ink,155f)
                drawCircle(steel,150f)
                drawCircle(edge,147f,style=Stroke(2f))
                repeat(16) { i ->
                    rotate(i*22.5f,hub) {
                        drawLine(ink,Offset(200f,41f),Offset(200f,86f),3f)
                        drawLine(edge,Offset(203f,55f),Offset(203f,80f),1f)
                        drawCircle(ink,9f,Offset(226f,69f))
                        drawCircle(edge,5f,Offset(225f,67f))
                        drawLine(ink,Offset(222f,68f),Offset(228f,66f),2f)
                        drawLine(gold,Offset(225f,35f),Offset(237f,37f),5f)
                    }
                }
                drawCircle(ink,121f)
                drawCircle(gold,114f)
                drawCircle(ink,106f)
                drawCircle(Brush.verticalGradient(listOf(Color(0xFF295D7E),ink),95f,300f),100f)
                repeat(3) { i ->
                    rotate(i*120f,hub) {
                        drawRect(gold,Offset(184f,107f),Size(32f,6f))
                        drawCircle(light,3f,Offset(200f,90f))
                    }
                }
                for (x in listOf(136f,207f)) translate(x,150f) {
                    translate(3f,5f) { drawPath(numeral,ink) }
                    drawPath(numeral,gold)
                    drawLine(light,Offset.Zero,Offset(45f,0f),2f)
                }
                clipPath(cog) {
                    drawPoints(grain.take(950),PointMode.Points,ink.copy(alpha=.43f),2f)
                    repeat(45) {
                        val p = grain[it]
                        drawLine(ink.copy(alpha=.55f),p,p+Offset(9f,-4f),1.3f)
                    }
                }
            }
        }
        drawPoints(grain,PointMode.Points,light.copy(alpha=.17f),1.1f)
    }

    private fun DrawScope.desert(t: Float) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF548990),gold,light),35f,220f))
        glow(259f,141f,105f,light,.88f)
        drawCircle(light,40f,Offset(259f,141f))
        repeat(7) {
            val x = 55f + it*38 + 14*sin(t+it)
            drawLine(light.copy(alpha=.6f),Offset(x,106f+it*11),Offset(x+57,106f+it*11),2f)
        }
        drawPath(polygon(0,207,78,151,103,161,147,201,196,180,219,196,275,185,
            313,153,400,187,400,400,0,400),Color(0xFFD78A4A))
        repeat(16) { i ->
            val h = 15 + (i*37)%54
            translate(78f+i*15,231f-h) {
                drawPath(polygon(0,6,6,0,8,5,14,2,14,h,0,h),rust)
                repeat(h/9) { j ->
                    drawRect(gold,Offset(3f,7f+j*9),Size(3f,4f))
                }
            }
        }
        drawPath(polygon(0,185,113,213,203,227,294,208,400,191,400,400,0,400),rust)
        drawPath(polygon(0,253,209,223,400,238,400,400,0,400),Color(0xFFE69A4C))
        drawPath(polygon(205,223,221,223,312,400,62,400),ink)
        drawPath(polygon(211,228,213,228,207,262,202,262),gold)
        drawPath(polygon(198,279,205,279,195,349,180,349),gold)
        for (i in 0..3) {
            val s = .29f+i*i*.09f
            translate(181f-i*i*10,232f+i*i*5) {
                scale(s,s,Offset.Zero) {
                    rotate(-8f,Offset.Zero) {
                        drawLine(ink,Offset.Zero,Offset(0f,-156f),8f)
                        for (y in listOf(-141f,-119f))
                            drawLine(ink,Offset(-30f,y),Offset(30f,y),6f)
                    }
                }
            }
        }
        drawPath(polygon(240,261,259,251,267,228,303,221,321,237,362,231,400,290,255,279),ink)
        drawPath(polygon(268,244,273,231,298,226,309,239),gold)
        drawCircle(ink,17f,Offset(276f,273f))
        drawCircle(rust,8f,Offset(276f,273f))
        drawPath(polygon(0,272,76,281,144,311,185,371,400,273,400,400,0,400),ink)
        repeat(55) {
            val p = grain[it]
            drawCircle(light.copy(alpha=.68f),1.2f,Offset(p.x+11*cos(t+it),217+p.y*.27f+6*sin(t+it)))
        }
    }
}
