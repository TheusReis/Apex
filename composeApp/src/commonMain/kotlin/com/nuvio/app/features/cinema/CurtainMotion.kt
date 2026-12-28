package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*
import kotlin.random.Random

internal class CurtainMotion : LivingScene {
    private val surface = PrintSurface()
    private val ink = Color(0xFF160F1B)
    private val cream = Color(0xFFFFE8B5)
    private val night = PrintSurface()
    private val grain = PrintSurface()
    private var prepared = false

    private fun DrawScope.forest() {
        val random = Random(31)
        drawRect(Brush.verticalGradient(listOf(ink, Color(0xFF235765), Color(0xFF8FC7AF)), endY = 211f))
        repeat(105) {
            drawCircle(cream.copy(alpha = random.nextFloat()), .45f + random.nextFloat(),
                Offset(90f + random.nextFloat()*220f, random.nextFloat()*153f))
        }
        val moon = Offset(200f, 86f)
        glow(200f, 86f, 93f, cream, .46f)
        drawCircle(cream, 36f, moon)
        for (r in 41..55 step 7) drawCircle(cream.copy(alpha = .28f), r.toFloat(), moon, style = Stroke(.7f))
        drawPath(polygon(50,190, 153,113, 190,157, 228,122, 315,193, 315,240, 50,240), Color(0xFF386675))
        drawPath(polygon(153,113, 171,135, 160,130, 155,135, 155,125, 130,139), Color(0xFFACC9B4))
        drawPath(polygon(228,122, 250,140, 228,131, 213,144), Color(0xFFACC9B4))
        for (layer in 0..2) {
            val trees = Path()
            for (x in 60..340 step (9 + 11*layer)) {
                val top = 151f + random.nextFloat()*36f - abs(x-200)*(.19f + layer*.32f)
                val h = 243f - top
                trees.moveTo(x.toFloat(), top)
                for (side in listOf(1,-1)) {
                    for (k in if (side == 1) 1..16 else 16 downTo 1) {
                        val w = side*h*(k+2)*(.007f + random.nextFloat()*.004f)
                        val y = top + h*k/16
                        if (side == 1) trees.lineTo(x+w*.46f, y-h*.04f)
                        trees.lineTo(x+w, y)
                        if (side == -1) trees.lineTo(x+w*.46f, y-h*.04f)
                    }
                    if (side == 1) trees.lineTo(x.toFloat(), 245f)
                }
                trees.close()
            }
            drawPath(trees, listOf(Color(0xFF387876), Color(0xFF153C46), ink)[layer])
        }
        drawRect(ink, Offset(0f,222f))
        for (row in 0..5) {
            val d = 43f*1.42f.pow(row)
            val stripe = Path()
            fun vertex(i: Int, depth: Float) {
                val x = 200f + i*depth*.365f
                val y = 184f + depth*(if (i%2 == 0) 1f else 1.16f)
                if (i == -16 && depth == d) stripe.moveTo(x,y) else stripe.lineTo(x,y)
            }
            for (i in -16..16) vertex(i,d)
            for (i in 16 downTo -16) vertex(i,d*1.19f)
            stripe.close()
            drawPath(stripe, cream)
        }
    }

    private fun DrawScope.drape(open: Float) {
        val colors = listOf(Color(0xFF320A1A), Color(0xFF940E24), Color(0xFFE43330),
            Color(0xFFBE1322), Color(0xFF630A23), Color(0xFF320A1A))
        for (i in 5 downTo 0) {
            val x = 152f - i*31f - open*22f
            val pull = (48f + open*28f)*(1f-i*.14f)
            val bottom = 274f - i*4f
            fun edge(u: Float, y: Float) = x + u*49f - pull*sin(y*.0082f) + u*6f*cos(y*.024f+i)
            for (j in 0..4) {
                val strip = Path()
                for (step in 0..32) {
                    val y = bottom*step/32
                    val a = edge(j/5f,y)
                    if (step == 0) strip.moveTo(a,y) else strip.lineTo(a,y)
                }
                for (step in 32 downTo 0) {
                    val y = bottom*step/32
                    strip.lineTo(edge((j+1)/5f,y)+1f,y - if (step == 32) (j-1)*(j-1)*.65f else 0f)
                }
                strip.close()
                drawPath(strip, Brush.horizontalGradient(listOf(colors[j],colors[j+1]), x-pull, x+49f))
                drawPath(strip, colors[j].copy(alpha = .78f))
            }
        }
    }

    private fun DrawScope.coffee(t: Float) {
        fun oval(x: Float,y: Float,w: Float,h: Float,c: Color) =
            drawOval(c,Offset(x-w,y-h),Size(w*2,h*2))
        val clay = Color(0xFFC67356)
        oval(210f,318f,99f,20f,ink)
        oval(200f,310f,83f,22f,clay)
        oval(200f,305f,85f,22f,cream)
        oval(198f,305f,68f,15f,clay)
        oval(203f,303f,60f,13f,ink)
        drawOval(cream, Offset(227f,245f), Size(48f,39f), style = Stroke(11f))
        val bowl = Path().apply {
            moveTo(136f,240f)
            cubicTo(139f,294f,163f,306f,190f,306f)
            cubicTo(224f,306f,242f,282f,244f,240f)
            close()
        }
        drawPath(bowl,Brush.horizontalGradient(listOf(clay,cream,cream,Color(0xFFEBA767),clay),136f,244f))
        drawPath(bowl, ink, style = Stroke(2f))
        oval(190f,240f,55f,16f,cream)
        oval(190f,241f,49f,12f,clay)
        oval(190f,243f,47f,10f,ink)
        oval(169f,240f,13f,1.2f,cream)
        for (i in 0..2) {
            val steam = Path()
            for (k in 0..36) {
                val y = 236f - k*(if (i == 1) 2.55f else 1.9f)
                val x = 173f+i*17f+(4f+k*.16f)*sin(k*.25f-t*3+i*2)
                if (k == 0) steam.moveTo(x,y) else steam.lineTo(x,y)
            }
            drawPath(steam,Brush.verticalGradient(listOf(Color.Transparent,cream.copy(alpha=.83f),Color.Transparent),145f,239f),
                style = Stroke(if (i == 1) 4f else 2.5f))
        }
    }

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val t = phase*tau
        night.render(this, retain = true) { if (!prepared) forest() }
        val open = wave(t+1.25f)
        drape(open)
        scale(-1f,1f,Offset(200f,200f)) { drape(open) }
        coffee(t)
        grain.render(this, retain = true) {
            if (!prepared) {
                val random = Random(14)
                repeat(19000) {
                    drawCircle((if (it%2 == 0) ink else cream).copy(alpha=.17f),
                        .25f+random.nextFloat()*.64f,Offset(random.nextFloat()*400,random.nextFloat()*400))
                }
            }
        }
        prepared = true
    }
}

