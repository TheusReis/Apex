package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.*

internal class NecklaceMotion(private val source: ImageBitmap) : LivingScene {
    private val necklace = polygon(
        31,0, 48,0, 57,33, 67,60, 80,82, 95,101, 112,124, 132,144,
        157,160, 179,170, 222,169, 248,160, 271,144, 291,125, 309,101,
        322,81, 337,51, 348,21, 354,0, 371,0, 359,42, 344,76, 326,110,
        341,126, 352,145, 360,167, 364,191, 348,171, 328,156, 302,139,
        282,158, 292,178, 300,203, 303,225, 302,247, 293,224, 280,206,
        262,188, 252,174, 225,186, 225,213, 221,239, 201,305, 185,254,
        179,229, 177,208, 177,186, 150,174, 141,188, 122,208, 109,226,
        98,248, 97,226, 101,199, 108,176, 119,158, 100,139, 77,154,
        56,171, 36,192, 40,171, 47,150, 57,132, 74,111, 56,80, 43,46
    )
    // Preserve the tree line and cloud banks. Clone clear sky at matching heights.
    private val sky = ImageBitmap(400,400).also {
        val canvas = Canvas(it)
        val ink = Paint()
        canvas.drawImage(source,Offset.Zero,ink)
        fun patch(start: Int, end: Int, y: Int, height: Int, from: Int, width: Int) {
            for (x in start until end step width) {
                val size = IntSize(min(width,end-x),height)
                canvas.drawImageRect(source,IntOffset(from,y),size,IntOffset(x,y),size,ink)
            }
        }
        patch(24,121,0,80,1,22)
        patch(282,380,0,80,378,22)
        patch(26,377,80,120,1,24)
        patch(89,135,200,54,61,25)
        patch(266,312,200,54,316,24)
        patch(169,234,200,66,132,32)
        patch(181,219,266,43,221,38)
        val sun = Path().apply { addOval(androidx.compose.ui.geometry.Rect(124f,41f,283f,200f)) }
        canvas.save()
        canvas.clipPath(sun)
        canvas.clipRect(124f,0f,283f,200f)
        canvas.drawImage(source,Offset.Zero,ink)
        patch(124,283,144,23,174,50)
        for (y in 167 until 200) {
            for (x in 124 until 283 step 48) {
                val size = IntSize(48,1)
                canvas.drawImageRect(source,IntOffset(177,164-(y-167)%15),size,IntOffset(x,y),size,ink)
            }
        }
        canvas.restore()
    }
    private val violet = Color(0xFFAE50FF)
    private val tips = listOf(Offset(38f,188f),Offset(99f,244f),Offset(201f,300f),
        Offset(301f,244f),Offset(362f,188f))

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase % 1f * 12f
        val cycle = t % 6f
        val release = cycle - 4f
        val charge = ramp((cycle-1.2f)/2.8f)*(1-ramp(release/.58f))
        val kick = if (release > 0f) sin(release*15f)*exp(-release*3f)*(1-ramp(release/2f)) else 0f
        drawImage(sky,Offset.Zero)
        translate(top = -19f - 12f*charge + 18f*kick) {
            rotate(5f*sin(t*tau/4f)+1.2f*sin(t*tau/3f),Offset(200f,-42f)) {
                for ((i,p) in tips.withIndex()) {
                    val power = charge * (.82f+.18f*sin(10f*t+i))
                    glow(p.x,p.y-22f,86f,violet,power)
                }
                clipPath(necklace) {
                    drawImage(source,Offset.Zero)
                    drawRect(violet,size=Size(400f,400f),alpha=.23f*charge)
                    for (p in tips) glow(p.x,p.y-26f,70f,Color.White,charge)
                }
                if (release in 0f..1.3f) {
                    val u = release/1.3f
                    val center = Offset(201f,192f)
                    glow(center.x,center.y,162f,violet,.53f*(1-ramp(u*2)))
                    glow(center.x,center.y,85f,Color.White,.66f*(1-ramp(u*5)))
                    val radius = 365f*(2*u-u*u)
                    drawCircle(violet,radius,center,alpha=.65f*(1-ramp(u)),style=Stroke(18f))
                    drawCircle(Color.White,radius,center,alpha=.88f*(1-ramp(u)),style=Stroke(2f))
                    repeat(40) { i ->
                        val a = i*2.4f
                        val dir = Offset(cos(a),sin(a))
                        val point = center+dir*(radius*(.5f+.09f*(i%7)))
                        drawLine(Color(0xFFF5CEFF),point-dir*(22f*u),point,2f,alpha=1-ramp(u))
                    }
                }
            }
        }
    }
}


