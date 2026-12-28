package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class ChemistryMotion(private val source: ImageBitmap) : LivingScene {
    private val sunlight = Color(0xFFFFE5AC)
    private val sand = Color(0xFFFFCC7B)
    private val lamps = listOf(Offset(284f,286f), Offset(344f,285f))

    private val surface = PrintSurface()
    private val desert = ImageBitmap(400,400)
    private val fumes = ImageBitmap(400,400)
    init {
        val map = source.toPixelMap()
        val backdrop = Canvas(desert)
        val plume = Canvas(fumes)
        val paint = Paint()
        backdrop.drawImage(source,Offset.Zero,paint)
        fun smoke(x: Int, y: Int): Boolean {
            val c = map[x, y.coerceIn(0,168)]
            return c.green - c.red > -.016f && c.green-c.blue > .035f
        }
        for (y in 0..168) for (x in 103..342) {
            val c = map[x,y]
            if (smoke(x,y)) {
                paint.color = c
                plume.drawRect(x.toFloat(),y.toFloat(),x+1f,y+1f,paint)
            } else if (!smoke(x-2,y) && !smoke(x+2,y) && !smoke(x,y-2) && !smoke(x,y+2)) continue
            val sx = when {
                y < 97 -> if (x < 199) 24 + x%82 else 350 + x%46
                y < 146 -> 210 + (x*5+y*7)%29
                else -> 176 + (x+y)%7
            }
            paint.color = map[sx,y]
            backdrop.drawRect(x.toFloat(),y.toFloat(),x+1f,y+1f,paint)
        }
    }

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val t = tau * (phase % 1f)
        drawImage(desert)

        // Follow the narrowing plume down to the vent. Keep the mesas outside
        // the moving strips and let the gust travel from the roof upwards.
        for (row in 0 until 84) {
            val y = row * 2f
            val h = (168f-y)/168f
            val shift = h * (36f*sin(2f*t-5f*h) + 13f*sin(4f*t-9f*h))
            val left = when {
                y < 102f -> 84f
                y < 140f -> 117f
                else -> 149f
            }
            val right = when {
                y < 90f -> 371f
                y < 132f -> 252f
                y < 148f -> 208f
                else -> 184f
            }
            clipRect(left,y,right,y+2f) {
                drawImage(fumes, Offset(shift,0f))
            }
        }

        val power = ramp((phase-.19f)*65f) * ramp((.68f-phase)*18f) *
            (1f-.72f*exp(-((phase-.22f)*130f).pow(2)))
        if (power > 0f) {
            for (lamp in lamps) {
                glow(lamp.x,lamp.y,29f,sunlight,.8f*power)
                glow(lamp.x,lamp.y,10f,Color.White,.94f*power)
                scale(3.4f,.45f,Offset(lamp.x+13f,332f)) {
                    glow(lamp.x+13f,332f,14f,sunlight,.52f*power)
                }
            }
        }

        // Wind carries grit across the tire shadows in two low gusts.
        for (i in 0 until 54) {
            val u = (phase*2f+i*.137f)%1f
            val gust = sin(PI.toFloat()*u).coerceAtLeast(0f)
            val x = 435f-470f*u+27f*sin(i*7f)
            val y = 353f+14f*sin(i*13f)-gust*(20f+12f*sin(i+t*4f))
            drawLine(sand,Offset(x,y),Offset(x+2f+i%6,y-.4f),1.1f,alpha=.67f*gust)
        }
    }
}
