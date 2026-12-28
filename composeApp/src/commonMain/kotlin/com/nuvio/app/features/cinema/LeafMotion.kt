package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class LeafMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val looseEnd = ImageBitmap(400,400)
    private val counter = ImageBitmap(400,400)
    init {
        val cloth = Canvas(looseEnd)
        val table = Canvas(counter)
        val pixels = source.toPixelMap()
        val paint = Paint()
        for (y in 328 until 400) for (x in 134..370) {
            val c = pixels[x,y]
            val fabric = c.blue > c.red || (c.red < .24f && x > 180 && x < 335)
            if (fabric) {
                paint.color = c
                cloth.drawRect(x.toFloat(),y.toFloat(),x+1f,y+1f,paint)
            }
            paint.color = if (fabric) pixels[125 + x%51,y] else c
            table.drawRect(x.toFloat(),y.toFloat(),x+1f,y+1f,paint)
        }
    }
    private val lamps = listOf(
        polygon(103,73,109,72,109,68,124,68,125,73,134,76,140,84,141,113,
            138,124,129,130,129,138,105,138,104,132,96,126,92,116,92,88,96,79),
        polygon(371,56,374,49,397,49,397,55,411,62,411,113,398,116,398,123,
            372,123,372,116,364,111,359,101,359,74,363,63)
    )
    private val panels = listOf(
        polygon(151,74,209,70,209,152,150,152),
        polygon(211,70,305,62,304,152,214,152),
        polygon(306,62,359,56,359,153,308,153)
    )
    private val petal = Path().apply {
        moveTo(-7f,0f)
        cubicTo(-4f,-4f,2f,-5f,7f,-2f)
        lineTo(4f,0f)
        lineTo(7f,1f)
        cubicTo(4f,4f,-3f,4f,-7f,0f)
    }

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val a = tau * phase
        val shade = Color(0xFF302625)
        panels.forEachIndexed { i, path ->
            val t = a*3 - i*.78f
            val pivot = Offset(listOf(180f,258f,332f)[i],76f-i*7)
            clipRect(0f,pivot.y+3,400f,160f) {
                drawPath(path,shade)
                // Each panel lifts and turns in sequence as the breeze passes.
                rotate(2.4f*sin(t)+.55f*sin(2*t),pivot) {
                    scale(1f,.993f-.045f*wave(2*t+.4f),pivot) {
                        clipPath(path) {
                            drawImage(source, Offset.Zero)
                            val x = pivot.x+18*sin(t)
                            drawRect(Brush.horizontalGradient(
                                listOf(Color.Transparent,Color(0x2AFFCE86),Color.Transparent),
                                x-15,x+15))
                        }
                    }
                }
            }
        }
        lamps.forEachIndexed { i, path ->
            val x = 116f+i*269
            val y = 68f-i*19
            val t = a*4-i*.9f
            drawPath(path,shade)
            rotate(5f*sin(t)+1.4f*sin(a*7+i),Offset(x,y)) {
                clipPath(path) {
                    drawImage(source,Offset.Zero)
                    if (i == 1) scale(-1f,1f,Offset(400f,y)) {
                        drawImage(source,Offset.Zero)
                    }
                }
                glow(x,y+34,37f,Color(0xFFFFBD56),.18f+.23f*wave(t*2))
            }
        }
        // The loose end slides across the counter, pinned at the knot.
        drawImage(counter)
        for (y in 328 until 400) {
            val h = (y-328)/72f
            val dx = h*h*(20f*sin(3f*a-3f*h)+10f*sin(5f*a-4f*h))
            clipRect(142f,y.toFloat(),361f,y+1f) {
                drawImage(looseEnd,Offset(dx,0f))
            }
        }
        repeat(18) { i ->
            val f = (phase*(1+i%2)+i*.618034f)%1f
            val t = f*tau
            val sway = t*3+i*7f
            val x = 12+i*53%160+f*(105+i*39%150)+24*sin(sway)
            val y = 14+f*397+9*cos(sway)
            val k = .55f+.72f*wave(i*23f)
            translate(x,y) {
                rotate(45*sin(sway)+t*57.29578f,Offset.Zero) {
                    scale(k,k*(.15f+.85f*wave(t*7+i)),Offset.Zero) {
                        drawPath(petal,if (i%2==0) Color(0xFFFFB2A4) else Color(0xFFFFD3BC),
                            alpha = ramp(f*9)*ramp((1-f)*12))
                    }
                }
            }
        }
    }
}

