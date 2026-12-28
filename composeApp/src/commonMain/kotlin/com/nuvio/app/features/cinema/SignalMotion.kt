package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.*

internal class SignalMotion(private val source: ImageBitmap) : LivingScene {
    private val light = Color(0xffffe2ab)
    private val pivot = Offset(198.5f, 162f)
    private val disc = Path().apply { addOval(Rect(33f, 4f, 364f, 320f)) }
    // Retain the inked silhouette and its original distressed edges. Replace the
    // spires below it with patches of the same illuminated paper.
    private val print = polygon(0,0,400,0,400,164,282,164,280,201,224,201,
        221,233,168,233,166,195,0,195)
    private val skyline = polygon(
        0,341,8,341,8,306,11,306,14,277,16,296,19,297,22,311,22,343,
        31,343,31,315,41,315,41,305,48,305,49,281,51,305,57,305,57,315,
        69,315,69,336,80,336,80,277,95,277,95,253,98,253,100,235,102,253,
        105,253,105,237,108,235,110,200,111,224,113,236,114,253,117,253,
        119,236,121,253,124,253,124,277,132,277,132,330,145,330,145,311,
        149,310,149,295,152,294,153,276,155,294,157,295,158,306,161,310,
        161,345,177,345,177,296,183,296,183,279,198,279,198,266,205,266,
        206,259,208,244,209,259,211,260,212,266,215,266,215,278,220,278,
        220,296,225,296,225,321,239,321,239,304,242,304,243,294,246,275,
        249,294,250,304,255,304,255,267,259,267,262,256,263,242,264,256,
        267,256,269,267,272,267,272,321,278,321,278,237,287,237,287,210,
        297,210,297,197,300,197,301,169,303,197,305,197,305,210,314,210,
        314,237,323,237,324,342,335,342,335,305,343,305,343,284,356,284,
        357,254,359,284,372,284,372,305,378,305,378,313,385,313,385,256,
        391,256,393,235,395,256,400,256,400,400,0,400)
    private fun paper(lit: Boolean, symbol: Boolean = false): ImageBitmap {
        val result = ImageBitmap(400,400)
        val canvas = Canvas(result)
        val paint = Paint()
        val tile = IntSize(36,36)
        val random = kotlin.random.Random(44)
        for (y in 0 until 400 step 36) for (x in 0 until 400 step 36) {
            val origin = if (lit) IntOffset(random.nextInt(128,212),random.nextInt(35,43))
                else IntOffset(random.nextInt(0,19),random.nextInt(0,26))
            canvas.drawImageRect(source,origin,tile,IntOffset(x,y),tile,paint)
        }
        if (symbol) {
            canvas.clipPath(print)
            canvas.drawImage(source,Offset.Zero,paint)
        }
        return result
    }
    private val sky = paper(false)
    private val symbolMask = polygon(45,154, 80,102, 130,75, 258,75, 323,104, 355,154,
        276,187, 228,207, 202,225, 160,193, 100,179)
    private val moon = ImageBitmap(400,400).also { result ->
        val c = Canvas(result)
        val p = Paint()
        val random = kotlin.random.Random(391)
        val map = source.toPixelMap()
        for (y in 0 until 400) for (x in 0 until 400) {
            val sample = map[random.nextInt(131,253),random.nextInt(32,78)]
            p.color = if (sample.red < .55f) light else sample
            c.drawRect(x.toFloat(),y.toFloat(),x+1f,y+1f,p)
        }
    }
    private val projection = paper(true, true).pigment(-3f,0f,0f,492f)
    private val mist = Brush.verticalGradient(listOf(Color.Transparent,Color(0xaa88a1ac)),120f,354f)
    private val cone = Path()
    private val windows = source.pigment(2f,0f,0f,-292f)
    private val white = ColorFilter.tint(Color.White)

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val a = (phase % 1f)*tau
        val x = 200f + 54f*sin(a)
        val y = 155f - 23f*wave(2*a)
        val focus = .75f - .04f*wave(2*a)
        val center = Offset(x,y)
        drawImage(sky,Offset.Zero)
        drawRect(mist,size=Size(400f,400f))
        clipPath(disc) { drawImage(moon) }
        // Project from a fixed roof. The cone widens towards the cloud bank.
        cone.reset()
        cone.moveTo(147f,354f)
        cone.lineTo(x-104f*focus,y)
        cone.lineTo(x+104f*focus,y)
        cone.lineTo(157f,354f)
        cone.close()
        drawPath(cone,Brush.linearGradient(listOf(light.copy(alpha=.64f),light.copy(alpha=.12f)),
            Offset(152f,354f),center))
        glow(152f,341f,65f,light,.48f)
        glow(x,y,210f*focus,light,.47f)
        translate(x-pivot.x,y-pivot.y) {
            rotate(7f*sin(a),pivot) {
                scale(focus,focus,pivot) {
                    clipPath(symbolMask) {
                        drawImage(projection,Offset.Zero,alpha=.97f-.12f*wave(4*a))
                    }
                }
            }
        }
        clipPath(skyline) {
            drawImage(source,Offset.Zero)
            for (i in 0..5) {
                val left = 15f+i*61f
                clipRect(left,325f+i%3*14f,left+42f,400f) {
                    drawImage(windows,Offset.Zero,alpha=.68f*wave(3*a+i*2f),colorFilter=white)
                }
            }
        }
        glow(301f,169f,6f,light,wave(6*a).pow(8))
    }
}
