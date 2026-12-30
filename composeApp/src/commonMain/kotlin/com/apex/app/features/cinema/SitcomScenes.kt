package com.apex.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class DrivewayMotion : EngravedScene(2692) {
    private val roof = polygon(0,190, 0,141, 125,141, 216,64, 311,141, 400,141, 400,190)
    private val seam = Path().apply {
        moveTo(-34f,-43f)
        cubicTo(0f,-25f,0f,25f,-34f,43f)
    }
    override fun DrawScope.illustrate(t: Float) {
        val blue = Color(0xff256680)
        val red = Color(0xffb64221)
        drawRect(Color(0xff7cd4dc),size=field)
        drawCircle(paper,54f,Offset(106f,92f))
        box(0f,170f,400f,170f,paper)
        for (i in 0..14) line(0f,181f+i*10,400f,181f+i*10,Color(0xffdbac76),2f)
        print(roof,red,ink,5f)
        line(116f,150f,216f,64f,paper,5f)
        line(216f,64f,316f,150f,paper,5f)
        for (x in listOf(48f,135f,277f,350f)) {
            box(x-30,201f,60f,80f,blue)
            box(x-22,197f,44f,89f,ink)
            box(x-18,201f,36f,79f,Color(0xffffbc40))
            line(x,200f,x,281f,ink,4f)
            line(x-19,240f,x+19,240f,ink,4f)
        }
        box(179f,210f,74f,128f,ink,6f)
        box(186f,217f,60f,120f,blue)
        box(193f,224f,46f,35f,paper,4f)
        drawCircle(paper,4f,Offset(236f,277f))
        box(0f,325f,400f,75f,Color(0xffda8951))
        line(0f,325f,400f,325f,ink,7f)
        box(71f,108f,13f,215f,ink)
        box(62f,66f,131f,96f,ink,9f)
        box(67f,71f,121f,86f,paper,6f)
        box(94f,98f,67f,51f,red)
        box(99f,103f,57f,42f,paper)
        for (i in 0..6) {
            line(83f+12*i,148f,110f+7*i,209f,ink,3f)
            line(101f+12*i,148f,101f+7*i,209f,ink,3f)
        }
        line(100f,209f,152f,209f,ink,4f)
        line(74f,148f,181f,148f,ink,13f)
        line(74f,147f,181f,147f,Color(0xffff5522),7f)
        val f = (t*6+.13f)%1f
        val h = 4*f*(1-f)
        val x = 251f+24f*sin(t*tau*2)
        oval(x,343f,54-21*h,9-4*h,ink.copy(alpha=.7f-.42f*h))
        withTransform({ translate(x,286f-123*h); rotate(720*t,Offset.Zero) }) {
            drawCircle(ink,59f,Offset.Zero)
            drawCircle(Color(0xfff27224),54f,Offset.Zero)
            drawArc(red,15f,155f,false,Offset(-48f,-48f),Size(96f,96f),style=Stroke(10f))
            for (j in 0..1) rotate(j*180f,Offset.Zero) {
                drawPath(seam,ink,style=Stroke(4f))
            }
            line(-55f,0f,55f,0f,ink,4f)
            line(0f,-55f,0f,55f,ink,4f)
        }
    }
}

internal class BrooklynMotion : EngravedScene(252) {
    override fun DrawScope.illustrate(t: Float) {
        val yellow = Color(0xffffb917)
        drawRect(Color(0xfffa8853),size=field)
        drawCircle(paper,84f,Offset(202f,102f))
        for (i in 0..6) {
            val x = i*75f-75-(t*150)%75
            val y = 57f+((i+floor(t*2).toInt())%2)*52
            box(x,y,75f,270f,Color(0xff943732))
            line(x,y,x+75,y,ink,8f)
            for (k in 0..3) {
                for (j in 0..1) box(x+13+j*33,y+15+k*46,19f,28f,ink)
                line(x,y+45+k*46,x+75,y+45+k*46,ink,4f)
                line(x+17,y+45+k*46,x+56,y+91+k*46,ink,4f)
            }
        }
        box(0f,289f,400f,111f,ink)
        repeat(6) { box(it*100f-(300*t)%100,351f,63f,6f,paper) }
        translate(0f,2f*sin(8*tau*t)) {
            box(45f,124f,258f,181f,ink,17f)
            box(50f,129f,248f,171f,yellow,12f)
            box(84f,135f,177f,18f,ink,4f)
            repeat(8) { box(96f+it*20,140f,12f,7f,yellow,1f) }
            repeat(5) {
                val x = 58f+48*it
                box(x,161f,42f,61f,ink,4f)
                box(x+4,165f,34f,34f,Color(0xff528696))
                line(x+9,193f,x+28,170f,paper,2f)
            }
            box(288f,217f,70f,86f,ink,10f)
            box(291f,223f,62f,75f,yellow,6f)
            for (y in listOf(233f,248f,281f)) box(49f,y,276f,6f,ink)
            box(323f,243f,33f,31f,ink,6f)
            drawCircle(paper,10f,Offset(341f,258f))
            for (x in listOf(107f,282f)) {
                val hub = Offset(x,296f)
                drawCircle(ink,41f,hub)
                drawCircle(paper,23f,hub)
                drawCircle(ink,14f,hub)
                rotate(1080*t,hub) {
                    line(x-12,296f,x+12,296f,yellow,4f)
                }
            }
        }
    }
}

internal class BelAirMotion : EngravedScene(1892) {
    private val crown = polygon(137,119, 111,53, 168,80, 200,24, 232,80, 289,53, 263,119)
    override fun DrawScope.illustrate(t: Float) {
        val mint = Color(0xff38ebba)
        val pink = Color(0xffff487f)
        val gold = Color(0xffffcf30)
        val a = tau*t
        drawRect(Color(0xff633499),size=field)
        repeat(24) {
            val x = it*137%400f
            val y = it*47%400f
            rotate(-27f,Offset(x,y)) {
                box(x-80,y,160f,10f,if (it%2==0) pink else mint)
                box(x-53,y+15,90f,4f,ink)
            }
        }
        translate(0f,12f+7*sin(a*3)) {
            rotate(-8f+5*sin(a*3),Offset(200f,90f)) {
                print(crown,gold,ink,6f)
                line(140f,106f,260f,106f,ink,5f)
                drawCircle(pink,10f,Offset(200f,83f))
            }
        }
        rotate(-7f,Offset(200f,244f)) {
            box(40f,155f,320f,162f,ink,12f)
            box(47f,162f,306f,148f,mint,8f)
            box(56f,170f,288f,28f,ink,4f)
            repeat(34) {
                val h = 11+8*sin(a*9+it)
                box(65f+8*it,194-h,5f,h,if(it%5==0) gold else pink)
            }
            for (x in listOf(110f,290f)) {
                val hub = Offset(x,253f)
                drawCircle(ink,51f,hub)
                drawCircle(pink,37+4*cos(a*12),hub,style=Stroke(5f))
                drawCircle(gold,17+3*cos(a*12),hub)
                drawCircle(paper,6f,hub-Offset(5f,5f))
            }
            box(165f,229f,70f,56f,ink,5f)
            box(171f,235f,58f,31f,paper,4f)
            for (x in listOf(185f,215f)) {
                drawCircle(ink,10f,Offset(x,250f))
                rotate(t*720,Offset(x,250f)) { line(x-6,250f,x+6,250f,pink,3f) }
            }
            repeat(5) { box(167f+14*it,209f,10f,12f,ink) }
        }
    }
}

internal class AtomMotion : EngravedScene(1418) {
    private val hub = Offset(200f,197f)
    override fun DrawScope.illustrate(t: Float) {
        val chalk = Color(0xff8edcd3)
        val red = Color(0xffff503f)
        drawRect(Brush.radialGradient(listOf(Color(0xff24515a),ink),hub,252f),size=field)
        repeat(16) {
            val z = it*25f
            line(z,0f,z,400f,chalk.copy(.1f),1f)
            line(0f,z,400f,z,chalk.copy(.1f),1f)
        }
        repeat(40) {
            rotate(it*9f+t*90,hub) { line(200f,12f,200f,if(it%2==0) 25f else 18f,paper,2f) }
        }
        repeat(3) { i ->
            rotate(i*60f+8f*sin(tau*t),hub) {
                drawOval(chalk,Offset(43f,141f),Size(314f,112f),style=Stroke(5f))
                val a = t*tau*3+i*tau/3
                val p = hub+Offset(157*cos(a),56*sin(a))
                drawCircle(ink,18f,p)
                drawCircle(paper,13f,p)
                drawCircle(red,8f,p)
            }
        }
        drawCircle(ink,44f,hub)
        drawCircle(red,38f+3*sin(t*tau*6),hub)
        drawCircle(paper,10f,hub-Offset(12f,13f))
    }
}

internal class UmbrellaMotion : EngravedScene(1100) {
    private val canopy = Path().apply {
        moveTo(48f,207f)
        cubicTo(64f,50f,336f,50f,352f,207f)
        repeat(4) { relativeQuadraticTo(-38f,-30f,-76f,0f) }
        close()
    }
    private val hook = Path().apply {
        moveTo(200f,71f)
        lineTo(200f,291f)
        cubicTo(200f,342f,141f,342f,141f,298f)
    }
    override fun DrawScope.illustrate(t: Float) {
        val gold = Color(0xffffcd0f)
        val sky = Color(0xff47618b)
        drawRect(Brush.verticalGradient(listOf(ink,sky,Color(0xfffa8971)),endY=345f),size=field)
        repeat(13) {
            val x = it*34f
            val y = 176f+it*47%126
            box(x,y,32f,250f,ink)
            repeat(5) { j -> box(x+6,y+9+j*16,15f,6f,if ((j+it)%3==0) paper else sky) }
        }
        repeat(100) {
            val y = (it*137+t*1350)%450-25
            val x = (it*53)%420-y*.16f
            line(x,y,x-3,y+18,paper.copy(.56f),1.8f)
        }
        translate(9*sin(t*tau),9*cos(t*tau*2)) {
            rotate(14f+6*sin(t*tau),Offset(200f,200f)) {
                drawPath(hook,ink,style=Stroke(18f,cap=StrokeCap.Round))
                drawPath(hook,paper,style=Stroke(9f,cap=StrokeCap.Round))
                print(canopy,gold,ink,6f)
                for (x in listOf(124f,276f)) {
                    val rib = Path().apply {
                        moveTo(200f,89f)
                        quadraticTo(x,112f,x,207f)
                    }
                    drawPath(rib,Color(0xffb46a12),style=Stroke(4f))
                }
                line(200f,89f,200f,206f,Color(0xffb46a12),4f)
            }
        }
    }
}
