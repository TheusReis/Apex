package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.*
import kotlin.math.*

internal class RoadMotion(private val source: ImageBitmap) : LivingScene {
    private val hub = Offset(198f,198f)
    private val wheel = Path().apply {
        fillType = PathFillType.EvenOdd
        addOval(Rect(18f,13f,378f,383f))
        addOval(Rect(54f,49f,342f,347f))
    }
    private val spokes = Path().apply {
        moveTo(47f,150f)
        quadraticBezierTo(123f,170f,146f,163f)
        cubicTo(166f,129f,228f,129f,250f,163f)
        quadraticBezierTo(278f,168f,347f,147f)
        lineTo(347f,207f)
        quadraticBezierTo(332f,188f,258f,219f)
        quadraticBezierTo(255f,240f,235f,255f)
        lineTo(222f,295f)
        quadraticBezierTo(216f,340f,226f,345f)
        lineTo(226f,360f)
        lineTo(169f,360f)
        lineTo(169f,345f)
        quadraticBezierTo(184f,341f,174f,293f)
        lineTo(161f,255f)
        quadraticBezierTo(143f,242f,139f,219f)
        quadraticBezierTo(64f,189f,48f,207f)
        close()
    }
    private val bindings = Path().apply {
        addOval(Rect(318f,238f,373f,287f))
        addOval(Rect(282f,292f,337f,343f))
        addOval(Rect(299f,261f,357f,322f))
        addOval(Rect(27f,86f,81f,146f))
        addOval(Rect(67f,47f,116f,96f))
        addOval(Rect(48f,67f,99f,119f))
        addOval(Rect(51f,280f,98f,336f))
    }
    private val desert = ImageBitmap(400,400).also { result ->
        val canvas = Canvas(result)
        val paint = Paint()
        val random = kotlin.random.Random(42)
        for (y in 0 until 400) {
            val k = (y / 400f)
            paint.color = Color(0xffed6941).copy(green=.41f-.23f*k, red=.93f-.4f*k)
            canvas.drawRect(0f,y.toFloat(),400f,y+1f,paint)
        }
        paint.color = Color(0xff993826)
        canvas.drawPath(polygon(0,107,36,102,64,113,80,111,89,87,115,87,120,112,
            139,122,170,124,196,135,225,130,259,125,277,110,289,109,299,79,
            327,78,334,109,361,114,400,96,400,146,0,146),paint)
        for (i in 0..13500) {
            val x = random.nextFloat()*400
            val y = random.nextFloat()*400
            paint.color = if (i%2==0) Color(0x2effcc80) else Color(0x37321815)
            canvas.drawRect(x,y,x+1+y*.005f,y+1f,paint)
        }
    }

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase * 2f * PI.toFloat()
        val turn = sin(t*3) + .45f*sin(t*7)
        drawImage(desert)
        val focus = Offset(200f-14*turn,138f)
        val road = Path().apply {
            moveTo(focus.x,focus.y)
            lineTo(-16f,400f)
            lineTo(416f,400f)
            close()
        }
        drawPath(road,Color(0x62411B17))
        repeat(140) { i ->
            val depth = (phase*16 + i*.618034f)%1f
            val d = depth*depth
            val ray = Offset((i*137%800)-400f,270f)
            val p = focus + ray*d
            drawLine(if(i%3==0) Color(0x99FFBA62) else Color(0x90532118),
                p,p+ray*(d*.09f),.5f+d*2)
            if(i%4==0) {
                val side = if(i%8==0) 1 else -1
                drawCircle(Color(0xFFFFBC65).copy(alpha=.14f*sin(depth*3.14159f)),
                    5+depth*46,focus+Offset(side*(125+d*165),d*150-20*sin(t*4+i)))
            }
        }
        rotate(14*turn+sin(t*37)*.5f,hub) {
            clipPath(wheel) { drawImage(source) }
            clipPath(spokes) { drawImage(source) }
            clipPath(bindings) { drawImage(source) }
        }
    }
}

