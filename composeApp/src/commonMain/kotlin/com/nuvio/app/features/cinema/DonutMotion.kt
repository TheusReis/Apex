package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class DonutMotion(private val source: ImageBitmap) : LivingScene {
    private val pivot = Offset(200f,139f)
    private val grain = printGrain()
    private val pastry = Path()
    private val clouds = Path()
    private val bites = listOf(Offset(252f,35f), Offset(282f,51f), Offset(304f,80f))
    private val sky = Brush.verticalGradient(listOf(Color(0xff55afdc),Color(0xff76bfe9)),0f,240f)

    init {
        val pixels = source.toPixelMap()
        for (y in 0..264) {
            var prev: Path? = null
            var start = 0
            for (x in 0..400) {
                val path = if (x == 400) null else {
                    val c = pixels[x,y]
                    val dx = (x-200)/128f
                    val dy = (y-139)/124f
                    when {
                        c.blue-c.red > .16f && c.green > .43f && (dx*dx+dy*dy > .85f || (x in 162..238 && y in 114..168)) -> null
                        y < 235 && (x < 107 || x > 305) && c.red > .72f &&
                            (dx*dx+dy*dy > 1f || (y < 75 && c.green > .8f && c.blue > .73f && c.green > c.blue)) -> clouds
                        dx*dx+dy*dy < 1f -> pastry
                        else -> null
                    }
                }
                if (prev !== path) {
                    prev?.addRect(Rect(start.toFloat(),y.toFloat(),x.toFloat(),y+1f))
                    prev = path
                    start = x
                }
            }
        }
    }

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val a = phase * 2f * PI.toFloat()
        drawImage(source)
        clipRect(right=400f,bottom = 235f) {
            drawRect(sky,size=Size(400f,400f))
            drawImage(grain)
            for (left in listOf(true,false)) clipRect(left=if(left) 0f else 200f,right=if(left) 200f else 400f) { translate((if(left) -10f else 10f)*(1f-cos(a))) {
                clipPath(clouds) { drawImage(source) } }
            }
        }
        clipPath(pastry) {
            drawRect(sky,size=Size(400f,400f))
            drawImage(grain)
        }
        val bite = ((phase-.5f)*100f).coerceIn(0f,1f) *
            ((.94f-phase)*15f).coerceIn(0f,1f)
        translate(13f*sin(a),23f-5f*sin(2*a)) {
            rotate(720f*phase,pivot) {
                val cut = Path()
                if (bite > 0f) bites.forEach { cut.addOval(Rect(it,24f*bite)) }
                clipPath(pastry) {
                    clipPath(cut,ClipOp.Difference) {
                    drawImage(source)
                    if (bite > 0f) {
                        for (r in listOf(30f,28f,24f)) {
                            for (p in bites) drawCircle(
                                if (r == 28f) Color(0xffefae58) else Color(0xff301a21),
                                r*bite,p)
                        }
                    }
                    }
                }
            }
        }
        val t = (phase-.5f)*9f
        if (t in 0f..1f) repeat(19) { i ->
            val p = bites[i%3]+Offset(13f*sin(a),23f-5f*sin(2*a))+Offset((i*71%200-85)*t,430*t*t-(i*53%155)*t)
            val r = (2+i%4)*(1-t*t)
            drawCircle(Color(0xff422127),r*1.3f,p)
            drawCircle(if (i%3==0) Color(0xffff8591) else Color(0xffefae58),r,p)
        }
    }
}

