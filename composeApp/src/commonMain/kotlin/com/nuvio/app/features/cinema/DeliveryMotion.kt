package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*
import kotlin.random.Random

internal class DeliveryMotion(private val source: ImageBitmap) : LivingScene {
    private val grain = printGrain()
    private val night = Brush.verticalGradient(listOf(Color(0xff192348), Color(0xff393866),
        Color(0xffc587bc)), 0f, 400f)
    private val hull = polygon(23,54,118,50,130,52,191,81,230,74,245,57,254,53,
        265,54,304,42,305,47,281,59,275,64,284,69,321,70,343,76,375,92,
        386,103,386,111,378,118,351,130,318,139,296,158,271,171,244,177,
        205,181,190,195,145,202,164,181,152,179,124,204,39,218,35,212,
        103,171,97,166,85,171,76,165,70,149,72,130,80,122,94,119,103,110,
        116,108,99,82,24,60)
    private val tower = polygon(278,400,289,281,258,262,243,256,243,245,261,237,
        274,223,295,215,304,192,303,167,311,167,312,196,321,215,339,221,
        356,237,371,244,371,256,351,263,326,279,337,400)
    private val rail = Path().apply {
        moveTo(125f,400f)
        quadraticTo(101f,351f,400f,305f)
        lineTo(400f,320f)
        quadraticTo(120f,362f,140f,400f)
        close()
    }
    private val rng = Random(872)
    private val stars = List(310) { Offset(rng.nextFloat()*400,rng.nextFloat()*330) }

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase * 6.2831855f
        drawRect(night, size = Size(400f,400f))
        stars.forEachIndexed { i, p ->
            val x = (p.x + 400 - phase*400)%400
            val c = Color.White.copy(alpha=.55f+.38f*sin(t*3+i))
            drawCircle(c, if(i%17==0) 1.6f else .72f,Offset(x,p.y))
            if(i%17==0) {
                drawLine(c,Offset(x-4,p.y),Offset(x+4,p.y))
                drawLine(c,Offset(x,p.y-6),Offset(x,p.y+6))
            }
        }
        drawCircle(Color(0x99fff0de),49f,Offset(114f-13*sin(t),294f))
        repeat(2) { j ->
            val ink = if(j==0) Color(0xff454166) else Color(0xff202743)
            repeat(18) { i ->
                val x = (i*26f+936-phase*468*(j+1)+j*13)%468-34
                val y = 325f+j*30-58*cos(i*8.2f+j)
                drawRect(ink,Offset(x,y),Size(22f,405-y))
                drawLine(ink,Offset(x+11,y),Offset(x+11,y-27),2f)
                if(i%3==0) drawOval(ink,Offset(x-6,y-10),Size(34f,17f))
                repeat(3) { k ->
                    drawRect(Color(0x88b6e7ff),Offset(x+3+k*6,y+3),Size(3f,10f))
                }
            }
        }
        translate(190f-670f*phase,0f) {
            clipPath(tower) { drawImage(source,Offset.Zero) }
            drawCircle(Color(0xffffab55),3f+sin(t*8),Offset(307f,173f))
        }
        clipPath(rail) { drawImage(source,Offset.Zero) }
        translate(-12f+8*sin(t),16f+11*sin(2*t)) {
            scale(.78f,.78f, Offset(200f,130f)) {
            rotate(3*cos(t), Offset(200f,130f)) {
                translate(83f,145f) {
                    rotate(-13f,Offset.Zero) {
                        val reach = 92f+12*sin(t*21)+8*cos(t*14)
                        scale(reach/100f,1f,Offset.Zero) {
                            drawPath(polygon(0,-14,-64,-9,-40,-6,-109,1,-55,4,-82,12,0,14),
                                Color(0xffffa735))
                            drawPath(polygon(0,-9,-45,-7,-25,-4,-87,1,-32,3,-53,8,0,8),
                                Color(0xffffefad))
                        }
                    }
                }
                clipPath(hull) { drawImage(source,Offset.Zero) }
                drawCircle(Color(0x66fff7b6), 3f+sin(t*6), Offset(225f,98f))
            }
        }
        }
        scale(2f/3,2f/3,Offset.Zero) { drawImage(grain,Offset.Zero) }
    }
}
