package com.apex.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class WizardMotion : EngravedScene(1241) {
    private val gold = Color(0xffe0a651)
    private val cloak = polygon(200,49, 50,309, 350,309)
    private val centerStone = Offset(200f,222.4f)
    private val forest = Path().apply {
        for (i in 0..24) {
            val x = i*18f-10
            val y = 222f + 85*sin(x*.008f) - (i*43%67)
            for (j in 0..5) {
                val d = 7f+j*4
                moveTo(x,y+j*17)
                lineTo(x-d,y+j*17+44)
                lineTo(x+d,y+j*17+44)
                close()
            }
            addRect(Rect(x-3,y+80,x+3,400f))
        }
    }

    override fun DrawScope.illustrate(t: Float) {
        val a = tau*t
        val gleam = .5f+.5f*cos(a*3)
        drawRect(Brush.radialGradient(listOf(Color(0xff427473),Color(0xff122638),ink),centerStone,233f),size=field)
        repeat(82) { i ->
            val x = (i*137%400).toFloat()
            val y = (i*i*29%397)+7f*sin(a+i)
            drawCircle(paper.copy(alpha=.55f+.4f*sin(a*2+i)),1f+i%3*.55f,Offset(x,y))
        }
        translate(2f*sin(a),0f) { drawPath(forest,ink) }
        drawPath(cloak,ink.copy(alpha=.66f))
        clipPath(cloak) {
            for (k in -6..6) {
                line(200f,49f,200f+k*26f+7f*sin(a+k),309f,gold.copy(alpha=.13f),3f)
            }
        }
        drawPath(cloak,gold,style=Stroke(10f,join=StrokeJoin.Round))
        drawPath(cloak,paper,style=Stroke(3f))
        drawCircle(Brush.radialGradient(listOf(Color(0xff74cbbe),Color(0xff18374a),ink),centerStone,72f+10*gleam),85f,centerStone)
        drawCircle(gold,86.6f,centerStone,style=Stroke(8f))
        drawCircle(paper,86.6f,centerStone,style=Stroke(2f))
        drawCircle(gold,77f,centerStone,style=Stroke(1f))
        line(200f,48f,200f,310f,ink,12f)
        line(200f,48f,200f,310f,gold,7f)
        line(199f,48f,199f,310f,paper,2f)
        for (y in listOf(99f,136f,248f,275f,299f)) {
            oval(200f,y,7f,10f,gold)
            oval(198f,y-2,3f,5f,paper)
            line(194f,y+4,206f,y+4,ink,1.5f)
        }
        repeat(3) { i ->
            val f = (t*3+i)/3 % 1f
            val x = when {
                f < 1f/3 -> 200-450*f
                f < 2f/3 -> 50+900*(f-1f/3)
                else -> 350-450*(f-2f/3)
            }
            val y = min(309f,49f+780*min(f,1-f))
            val p = Offset(x,y)
            drawCircle(Brush.radialGradient(listOf(paper,Color.Transparent),p,33f),33f,p)
            line(x-12,y,x+12,y,Color.White,2f)
            line(x,y-15,x,y+15,Color.White,2f)
        }
        repeat(3) { i ->
            val y = 334f+i*10
            val w = 70f-i*19+8f*sin(a*2+i)
            line(200-w,y,200+w,y,gold.copy(alpha=.55f-i*.14f),2f)
        }
    }
}
