package com.apex.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class LightGridMotion : EngravedScene(63043) {
    private val neon = Color(0xff39efff)
    private val amber = Color(0xffff8c32)
    private val hub = Offset(200f,177f)

    override fun DrawScope.illustrate(t: Float) {
        val a = tau*t
        drawRect(Brush.verticalGradient(listOf(ink,Color(0xff115073),ink),endY=305f),size=field)
        repeat(19) { i ->
            val x = i*23f
            val y = 80f+i*71%133
            box(x,y,21f,250-y,ink)
            line(x+4,y,x+4,239f,neon.copy(.45f),2f)
            box(x+9,y+9,6f,4f,amber)
        }
        box(0f,240f,400f,160f,ink)
        for (i in -10..10) line(200f+i*11,240f,200f+i*77,400f,neon.copy(.66f),2f)
        repeat(9) { i ->
            val f = (i+24*t)%9/9
            val y = 240+165*f*f
            line(0f,y,400f,y,neon.copy(.7f),1+3*f)
        }
        line(0f,240f,400f,240f,amber,5f)
        translate(0f,10f*sin(a*3)) {
            drawCircle(Brush.radialGradient(listOf(neon.copy(.56f),Color.Transparent),hub,174f),174f,hub)
            rotate(t*720,hub) {
                drawCircle(ink,119f,hub)
                drawCircle(neon,113f,hub,style=Stroke(8f))
                drawCircle(Color.White,113f,hub,style=Stroke(2f))
                drawCircle(neon,62f,hub,style=Stroke(6f))
                for (i in 0..2) rotate(i*120f,hub) {
                    drawArc(neon,-81f,92f,false,Offset(106f,83f),Size(188f,188f),style=Stroke(10f))
                    drawArc(amber,-90f,43f,false,Offset(124f,101f),Size(152f,152f),style=Stroke(3f))
                    line(200f,77f,200f,103f,paper,5f)
                }
            }
            drawCircle(Brush.radialGradient(listOf(Color(0xff104263),ink),hub,56f),56f,hub)
        }
    }
}

internal class MapLensMotion : EngravedScene(52984) {
    private val sepia = Color(0xff623320)
    private val gold = Color(0xffcd8530)
    private val route = Path().apply {
        moveTo(21f,297f)
        cubicTo(150f,323f,81f,213f,166f,229f)
        cubicTo(257f,246f,234f,153f,354f,124f)
    }
    private val dash = PathEffect.dashPathEffect(floatArrayOf(9f,7f),0f)
    private fun DrawScope.chart() {
        drawPath(route,sepia,style=Stroke(4f,pathEffect=dash))
        for (i in -1..1) {
            val x = 187f+i*35
            val y = 117f+abs(i)*24
            drawPath(Path().apply {
                moveTo(x-23,y+30)
                lineTo(x,y-5)
                lineTo(x+23,y+30)
                close()
            },sepia,style=Stroke(3f))
            line(x,y+3,x+12,y+24,sepia,4f)
        }
        for (d in listOf(-1f,1f)) line(178f,225f+20*d,222f,225f-20*d,Color(0xffb2281c),10f)
    }
    override fun DrawScope.illustrate(t: Float) {
        drawRect(Brush.radialGradient(listOf(paper,Color(0xffd2944c)),Offset(200f,200f),216f),size=field)
        repeat(12) { i ->
            val x = i*36f
            line(x,0f,x,400f,sepia.copy(.18f),2f)
            line(0f,x,400f,x,sepia.copy(.18f),2f)
        }
        translate(102f,106f) {
            drawCircle(sepia,41f,Offset.Zero,style=Stroke(3f))
            repeat(8) { i -> rotate(45f*i,Offset.Zero) {
                val length = if(i%2==0) 67 else 35
                print(polygon(-9,0,0,-length,9,0),paper,sepia)
                drawPath(polygon(0,0,0,-length,9,0),sepia)
            } }
        }
        repeat(7) { i -> line(136f,306f+i*8,257f-(i*17%46),306f+i*8,sepia.copy(.62f),2f) }
        chart()
        val a = t*tau*2
        val lens = Offset(200+70*sin(a),197+28*cos(a))
        val end = lens+Offset(94f,97f)
        drawLine(ink,lens,end,35f,StrokeCap.Round)
        drawLine(sepia,lens,end,24f,StrokeCap.Round)
        drawLine(gold,lens+Offset(5f,-3f),end+Offset(5f,-3f),5f,StrokeCap.Round)
        clipPath(Path().apply { addOval(Rect(lens,87f)) }) {
            drawCircle(paper,88f,lens)
            scale(1.55f,1.55f,lens) { chart() }
            drawArc(Color.White,-160f,49f,false,lens-Offset(66f,66f),Size(132f,132f),style=Stroke(7f))
        }
        drawCircle(ink,87f,lens,style=Stroke(19f))
        drawCircle(gold,87f,lens,style=Stroke(10f))
        drawCircle(paper,90f,lens,style=Stroke(2f))
    }
}

internal class FlowerDoorMotion : EngravedScene(137696) {
    private val pink = Color(0xffff86ac)
    private val purple = Color(0xff773c86)
    private val aqua = Color(0xff60d9ce)
    private fun DrawScope.flower(x: Float,y: Float,r: Float,c: Color) {
        val p = Offset(x,y)
        repeat(5) { i -> rotate(72f*i,p) { oval(x,y-r*.55f,r*.36f,r*.53f,c) } }
        drawCircle(paper,r*.31f,p)
    }
    override fun DrawScope.illustrate(t: Float) {
        val a = t*tau
        val open = .5f-.5f*cos(a*2)
        drawRect(Brush.verticalGradient(listOf(ink,Color(0xff268699)),endY=315f),size=field)
        repeat(7) { i ->
            val x = i*83f-83-(t*249)%83
            line(x,0f,x,136f,ink,6f)
            box(x-30,130f,60f,121f,ink,4f)
            box(x-24,138f,48f,108f,aqua.copy(.52f))
            drawCircle(paper,4f,Offset(x+14,200f))
        }
        line(0f,88f,400f,88f,aqua,5f)
        oval(200f,335f,156f,32f,ink)
        oval(200f,330f,134f,17f,aqua)
        box(93f,64f,214f,270f,ink,7f)
        box(102f,73f,196f,260f,paper)
        box(115f,86f,170f,247f,ink)
        box(166f,39f,68f,40f,ink,10f)
        box(175f,46f,50f,25f,Color(0xffff4933),7f)
        box(181f,51f,32f,6f,paper,3f)
        clipRect(118f,88f,282f,331f) {
            drawCircle(Brush.radialGradient(listOf(paper,aqua,purple),Offset(227f,255f),168f),175f,Offset(227f,255f))
            repeat(35) { i ->
                drawCircle(paper,2f+i%3,Offset(122f+i*37%160,345f-(i*67+270*t)%270))
            }
        }
        val angle = 1.16f*open
        val width = 164*cos(angle)
        val edge = 12*sin(angle)
        val rise = 20*sin(angle)
        val x = 118+width
        val panel = Path().apply {
            moveTo(118f,89f)
            lineTo(x,89-rise)
            lineTo(x,330+rise)
            lineTo(118f,330f)
            close()
        }
        translate(edge,0f) { print(panel,purple,ink,4f) }
        print(panel,pink,ink,4f)
        scale(cos(angle),1f,Offset(118f,209f)) {
            flower(166f,143f,30f,purple)
            flower(235f,182f,23f,paper)
            flower(179f,250f,27f,paper)
            flower(230f,291f,21f,purple)
            flower(243f,118f,14f,purple)
        }
        drawCircle(ink,14f,Offset(x-20*cos(angle),222f))
        drawCircle(paper,9f,Offset(x-20*cos(angle),220f))
    }
}

internal class DiveMaskMotion : EngravedScene(137697) {
    private val sea = Color(0xff054876)
    private val foam = Color(0xff68e7e0)
    private val orange = Color(0xffff7540)
    private val glass = Path().apply {
        moveTo(200f,139f)
        cubicTo(98f,111f,44f,138f,71f,217f)
        cubicTo(90f,267f,155f,275f,184f,224f)
        quadraticTo(200f,193f,216f,224f)
        cubicTo(245f,275f,310f,267f,329f,217f)
        cubicTo(356f,138f,302f,111f,200f,139f)
        close()
    }
    override fun DrawScope.illustrate(t: Float) {
        val a = tau*t
        drawRect(Brush.verticalGradient(listOf(foam,sea,ink)),size=field)
        repeat(6) { i ->
            val x = i*80f+14*sin(a+i)
            line(x,0f,x-105,300f,foam.copy(.14f),32f)
        }
        repeat(24) { i ->
            val p = Offset(15+i*83%364+9*sin(a*3+i),423f-(i*67+t*880)%440)
            drawCircle(foam,5f+i%9,p,style=Stroke(2f))
            drawCircle(paper,2f,p-Offset(3f,3f))
        }
        for (s in listOf(-1f,1f)) scale(s,1f,Offset(200f,200f)) {
            repeat(7) { i ->
                val x = 35f+i*22
                val y = 238f+i*16+10*sin(i+a*3)
                val c = if(i%2==0) orange else Color(0xffe84456)
                line(x,397f,x-12,y,c,13f)
                line(x-8,y+53,x+13,y+35,c,10f)
                line(x+13,y+35,x+12,y+15,c,10f)
            }
        }
        translate(6*sin(a*2),13*cos(a*3)) {
            rotate(-12f+6*sin(a*2),Offset(200f,195f)) {
                drawPath(glass,sea)
                clipPath(glass) {
                    val x = 127f+42*sin(a*2)
                    for (offset in listOf(0f,129f)) {
                        line(x+offset,130f,x+offset-55,253f,foam,18f)
                        line(x+offset+23,130f,x+offset-32,253f,paper,5f)
                    }
                }
                drawPath(glass,ink,style=Stroke(36f))
                drawPath(glass,Color(0xfffab537),style=Stroke(21f))
                drawPath(glass,paper,style=Stroke(4f))
                print(polygon(200,200,172,252,182,267,218,267,228,252),orange,ink,6f)
            }
        }
    }
}

internal class TailorMotion : EngravedScene(391860) {
    private val gold = Color(0xffe9af51)
    private val wool = Color(0xff1b344b)
    private val dial = Offset(200f,239f)
    private val lapel = polygon(92,15, 170,15, 200,369, 56,142, 101,133, 58,112)

    override fun DrawScope.illustrate(t: Float) {
        val a = t*tau
        drawRect(ink,size=field)
        for (i in -6..19) {
            val x = i*24f
            line(x,0f,x+109,400f,wool,2f)
        }
        drawPath(polygon(116,0,284,0,200,363),paper)
        drawPath(polygon(158,0,242,0,214,77,234,184,166,184,186,77),Color(0xff83262b))
        for (i in 0..4) line(181f,92f+i*16,216f,79f+i*16,gold,4f)
        for (s in listOf(1f,-1f)) scale(s,1f,Offset(200f,200f)) {
            print(lapel,wool,ink,4f)
            line(58f,146f,184f,347f,gold,2f)
            line(131f,0f,185f,117f,ink,4f)
            drawPath(polygon(131,0,199,35,154,102),paper)
            repeat(10) { i ->
                val f = i/9f
                val p = Offset(35+94*f,155+56*f+32*sin(f*3.14159f))
                drawCircle(gold,9f,p,style=Stroke(4f))
            }
        }
        drawCircle(gold,28f,Offset(200f,123f),style=Stroke(10f))
        box(178f,127f,44f,27f,gold,6f)
        drawCircle(ink,108f,dial)
        drawCircle(gold,98f,dial,style=Stroke(11f))
        drawCircle(paper,88f,dial,style=Stroke(2f))
        repeat(60) { i ->
            rotate(i*6f,dial) { line(200f,158f,200f,if (i%5==0) 172f else 163f,gold,if (i%5==0) 5f else 2f) }
        }
        rotate(-55f,dial) { line(200f,239f,200f,194f,paper,9f) }
        rotate(51+360*t,dial) { line(200f,239f,200f,174f,paper,6f) }
        rotate(4320*t,dial) { line(200f,254f,200f,172f,Color(0xffff5635),3f) }
        drawCircle(gold,9f,dial)
        val x = 85+230*(.5f+.5f*sin(a*2))
        clipPath(Path().apply { addOval(Rect(dial,85f)) }) {
            line(x,142f,x-75,335f,paper.copy(.12f),20f)
        }
    }
}
