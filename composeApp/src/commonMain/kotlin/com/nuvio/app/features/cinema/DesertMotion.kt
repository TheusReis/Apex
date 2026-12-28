package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class DesertMotion : LivingScene {
    private val texture = printGrain()
    private val sky = Brush.verticalGradient(listOf(Color(0xffeb691e), Color(0xffffca61)), 0f, 221f)
    private val sun = Brush.verticalGradient(listOf(Color(0xffffdf75), Color(0xffffa32f)), 26f, 201f)
    private val light = Color(0xffffbf52)
    private val rust = Color(0xffa53f18)
    private val cream = Color(0xffffe399)

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase * 2f * PI.toFloat()
        drawRect(sky, size = Size(400f,400f))
        drawCircle(sun,86f,Offset(209f,115f+5f*sin(t)))
        repeat(6) { i ->
            val x = (if(i%2==0) 35f else 367f) + 24f*sin(t+i) + 21f*(i%3-1)
            val y = 111f+i*10f
            drawOval(cream.copy(alpha=.42f),Offset(x-86,y-4),Size(172f,5f))
            repeat(29) { j ->
                val r = (4f+12f*exp(-abs(j-14)*.24f))*(1f+.25f*sin(j*13f))
                drawCircle(cream.copy(alpha=.42f),r,Offset(x+(j-14)*6,y-r*.7f))
            }
        }

        val head = phase*720f-140f
        fun swell(x:Float):Float {
            val d = x-head
            return 34f*exp(-d*d/1150f)+9f*exp(-(d+60)*(d+60)/530f)
        }
        fun dune(cx:Float, top:Float, slope:Float, shade:Color, wake:Boolean=false) {
            val ridge = Path()
            val shadow = Path()
            fun height(x:Float):Float {
                val d = x-cx
                return top + slope*(sqrt(d*d+45f)-7f) + 4f*sin(d*.04f+t) -
                    (if(wake) swell(x) else 0f)
            }
            ridge.moveTo(-2f,420f)
            shadow.moveTo(cx,height(cx))
            for(i in -2..402 step 2) {
                val x = i.toFloat()
                val y = height(x)
                ridge.lineTo(x,y)
                if(x>cx) shadow.lineTo(x,y)
            }
            ridge.lineTo(402f,420f)
            ridge.close()
            shadow.lineTo(402f,420f)
            shadow.cubicTo(cx+120f,top+84f,cx-93f,top+70f,cx,height(cx))
            shadow.close()
            drawPath(ridge,light)
            clipPath(ridge) { drawPath(shadow,shade) }
            drawPath(ridge,cream.copy(alpha=.65f),style=Stroke(1.6f))
        }
        dune(43f,197f,.18f,Color(0xffcd6024))
        dune(366f,205f,.17f,Color(0xffc45820))
        dune(201f+9f*sin(t),171f,.42f,rust)
        dune(142f+8f*cos(t),222f,.21f,Color(0xffbd501b))
        dune(256f+7f*sin(t),250f,.28f,Color(0xff883217),true)
        repeat(210) { i ->
            val age = (phase*19+i*.618034f)%1f
            val x = head - age*89f + 24f*sin(i*7f)
            val y = 250f + abs(x-256f)*.28f - swell(x) - sin(age*PI.toFloat())*(18f+20f*cos(i*3f))
            drawCircle(cream.copy(alpha=.85f*(1-age)),.8f+i%4*.34f,Offset(x,y))
        }
        dune(117f+11f*cos(t),311f,.38f,rust)
        repeat(130) { i ->
            val x = (phase*(1+i%3)+i*.618034f)%1f*450f-25f
            val y = 193f+i*37%205+7f*sin(x*.03f+i)
            drawLine(cream.copy(alpha=.48f),Offset(x,y),Offset(x+1+i%11,y-1),1.25f)
        }
        scale(2f/3,2f/3,Offset.Zero) { drawImage(texture,Offset.Zero) }
    }
}
