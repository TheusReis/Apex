package com.apex.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class PaintCanMotion : EngravedScene(9888) {
    private val red = Color(0xffac3428)
    private val snow = Color(0xfff4efe0)
    private val roof = polygon(-10,174, 55,94, 343,94, 412,174)
    private val handle = Path().apply {
        moveTo(-52f,5f)
        cubicTo(-52f,-82f,52f,-82f,52f,5f)
    }

    override fun DrawScope.illustrate(t: Float) {
        val a = tau*t
        drawRect(Brush.verticalGradient(listOf(ink,Color(0xff31829a)),endY=200f),size=field)
        drawCircle(paper,36f,Offset(124f,81f))
        box(274f,63f,28f,60f,red)
        box(269f,60f,38f,9f,snow)
        box(21f,164f,358f,166f,red)
        for (i in 0..13) line(20f,170f+i*12,380f,170f+i*12,ink.copy(.28f),2f)
        print(roof,ink,ink)
        line(54f,94f,345f,94f,snow,12f)
        for (x in listOf(78f,140f,260f,322f)) {
            for (y in listOf(188f,254f)) {
                box(x-26,y,52f,61f,ink)
                box(x-18,y,36f,61f,paper)
                box(x-14,y+4,28f,53f,Color(0xffffac26))
                line(x,y,x,y+58,ink,3f)
                line(x-16,y+29,x+16,y+29,ink,3f)
            }
        }
        box(168f,204f,64f,121f,paper,22f)
        box(175f,210f,50f,115f,Color(0xff104539),20f)
        drawCircle(red,15f,Offset(200f,247f),style=Stroke(6f))
        line(0f,168f,400f,168f,snow,10f)
        repeat(18) { i ->
            val bulb = if (i%2==0) Color(0xffff4c28) else Color(0xff5beb94)
            drawCircle(bulb.copy(.7f+.3f*cos(a*6+i)),4f,Offset(13f+i*22,177f))
        }
        oval(200f,371f,280f,51f,snow)
        repeat(120) { i ->
            val y = (i*73+t*420)%420-10
            drawCircle(snow,1f+i%3,Offset(i*137%400+9*sin(a*2+i),y))
        }
        // The wire handle and the can travel together around a fixed pivot.
        rotate(27*sin(a*3),Offset(200f,-30f)) {
            line(200f,-30f,200f,142f,ink,7f)
            line(199f,-30f,199f,142f,paper,3f)
            translate(200f,196f) {
                drawPath(handle,ink,style=Stroke(9f))
                drawPath(handle,snow,style=Stroke(3f))
                oval(0f,84f,56f,15f,ink)
                box(-56f,-4f,112f,90f,ink)
                oval(0f,83f,51f,11f,paper)
                box(-51f,0f,102f,83f,paper)
                box(-45f,0f,13f,85f,snow)
                box(27f,0f,20f,85f,Color(0xffbb966b))
                oval(0f,0f,57f,17f,ink)
                oval(0f,0f,51f,12f,snow)
                oval(0f,2f,46f,8f,red)
                for ((x,h) in listOf(-24f to 46f,-9f to 28f,30f to 60f)) {
                    line(x,7f,x,h,red,12f)
                }
            }
        }
    }
}

internal class FlashbulbMotion : EngravedScene(86055) {
    private val steel = Color(0xff8bb6c7)
    private val lens = Path().apply {
        moveTo(49f,130f)
        quadraticTo(95f,117f,183f,133f)
        cubicTo(181f,197f,149f,217f,83f,204f)
        quadraticTo(54f,199f,49f,130f)
        close()
    }

    override fun DrawScope.illustrate(t: Float) {
        val a = t*tau
        val flash = max(0f,cos(3*a-1.2f)).pow(36)
        drawRect(Brush.verticalGradient(listOf(ink,Color(0xff1d697a),steel)),size=field)
        repeat(60) { i -> drawCircle(paper,1f+i%2,Offset(i*97%400f,i*47%250f)) }
        for (i in 0..14) {
            val x = i*29f
            val y = 193f+i*53%115
            box(x,y,28f,230f,ink)
            line(x+14,y,x+14,y-21,ink,3f)
            repeat(7) { k -> box(x+6,y+6+k*13,12f,4f,steel.copy(.55f)) }
        }
        translate(200+97*sin(a),82+14*cos(a*2)) {
            rotate(9*cos(a),Offset.Zero) {
                oval(0f,0f,24f,22f,steel)
                oval(0f,2f,54f,12f,ink)
                oval(0f,-3f,51f,6f,paper)
                repeat(5) { i -> drawCircle(steel,2f,Offset(-32+i*16f,7f)) }
            }
        }
        line(159f,148f,241f,148f,ink,16f)
        for (side in listOf(1f,-1f)) scale(side,1f,Offset(200f,160f)) {
            print(lens,ink,steel,4f)
            clipPath(lens) {
                val x = 100f+60*sin(a*2)
                line(x,126f,x-58,208f,steel.copy(.65f),16f)
                line(x+17,126f,x-41,208f,steel,3f)
            }
            line(41f,131f,181f,138f,ink,12f)
            line(61f,138f,72f,138f,paper,3f)
        }
        translate(0f,6*sin(3*a)) {
            box(173f,239f,54f,170f,ink,9f)
            box(179f,248f,42f,158f,steel)
            box(185f,249f,9f,152f,paper)
            repeat(7) { line(181f,314f+10*it,219f,314f+10*it,ink,5f) }
            val p = Offset(200f,254f)
            drawCircle(ink,40f,p)
            drawCircle(steel,33f,p)
            drawCircle(ink,28f,p)
            drawCircle(Color(0xffe52f21),22f,p)
            drawCircle(paper,7f,p-Offset(6f,6f))
            drawCircle(Brush.radialGradient(listOf(paper.copy(.32f+.68f*flash),Color.Transparent),p,42+138*flash),42+138*flash,p)
            line(200-160*flash,254f,200+160*flash,254f,paper.copy(flash),4f)
        }
    }
}

internal class RoninMotion : EngravedScene(2883) {
    private val blade = Path().apply {
        moveTo(142f,196f)
        quadraticTo(305f,196f,395f,156f)
        quadraticTo(384f,210f,142f,223f)
        close()
    }
    override fun DrawScope.illustrate(t: Float) {
        val a = t*tau
        val yellow = Color(0xffffbf0b)
        drawRect(yellow,size=field)
        drawCircle(Color(0xffcb261f),109f,Offset(205f,176f))
        for (i in 0..4) {
            line(55f,139f+i*14,180f-i*16,139f+i*14,yellow,2f)
            line(230f+16*i,218f+i*14,351f,218f+i*14,yellow,2f)
        }
        rotate(31f,Offset(200f,200f)) {
            box(-30f,272f,460f,22f,ink)
            box(-30f,303f,460f,7f,ink)
        }
        rotate(-34f+3*sin(a*2),Offset(200f,200f)) {
            print(blade,paper,ink,5f)
            clipPath(blade) {
                drawPath(Path().apply {
                    moveTo(142f,209f)
                    quadraticTo(311f,202f,398f,164f)
                },Color(0xff87999c),style=Stroke(8f))
                val x = 265f+151*sin(a*2)
                line(x,155f,x-43,229f,Color.White,14f)
                line(x+16,155f,x-27,229f,Color.White,4f)
            }
            box(5f,191f,137f,37f,ink,7f)
            repeat(6) { i ->
                rotate(45f,Offset(22f+19*i,209f)) { box(16f+19*i,203f,12f,12f,yellow) }
            }
            oval(140f,209f,15f,46f,ink)
            oval(144f,209f,5f,36f,yellow)
            box(151f,196f,15f,25f,ink)
        }
        repeat(20) { i ->
            val y = (i*137+t*432)%432-16
            val x = i*97%400+21*sin(a*2+i)
            rotate(720*t+i*61,Offset(x,y)) { oval(x,y,4f,10f,if (i%3==0) ink else paper) }
        }
    }
}

internal class RouteMotion : EngravedScene(87118) {
    private val shield = Path().apply {
        moveTo(101f,79f)
        quadraticTo(150f,94f,200f,62f)
        quadraticTo(250f,94f,299f,79f)
        lineTo(313f,106f)
        cubicTo(271f,165f,336f,211f,200f,259f)
        cubicTo(64f,211f,129f,165f,87f,106f)
        close()
    }
    private val six = Path().apply {
        moveTo(17f,-40f)
        cubicTo(-22f,-40f,-41f,43f,0f,43f)
        cubicTo(32f,43f,34f,-16f,-15f,0f)
    }
    private val mesa = polygon(0,133, 46,133, 57,195, 71,195, 84,140, 104,140, 119,209, 164,254, 0,254)

    override fun DrawScope.illustrate(t: Float) {
        val red = Color(0xffc73122)
        drawRect(Brush.verticalGradient(listOf(Color(0xff215d85),Color(0xfffba851),red),endY=330f),size=field)
        drawCircle(paper,134f,Offset(200f,218f))
        for (side in listOf(1f,-1f)) scale(side,1f,Offset(200f,200f)) {
            drawPath(mesa,Color(0xff973124))
            line(44f,136f,52f,184f,paper,3f)
            line(101f,145f,115f,210f,paper,3f)
        }
        drawPath(polygon(189,236,211,236,400,400,0,400),ink)
        for (i in 0..5) {
            val z = (i+t*18)%6/6f
            val d = z*z
            val y = 242+180*d
            line(200f,y,200f,y+2+26*d,paper,2+9*d)
            for (s in listOf(1f,-1f)) {
                val x = 200+s*(24+225*d)
                line(x,y,x,y-5-34*d,ink,2+6*d)
                drawCircle(paper,1+5*d,Offset(x,y-5-34*d))
            }
        }
        line(29f,400f,194f,239f,paper,4f)
        line(371f,400f,206f,239f,paper,4f)
        print(shield,red,ink,7f)
        scale(.9f,.9f,Offset(200f,159f)) {
            drawPath(shield,paper,style=Stroke(5f))
        }
        for (x in listOf(166f,233f)) translate(x,163f) {
            drawPath(six,ink,style=Stroke(26f,cap=StrokeCap.Round))
            drawPath(six,paper,style=Stroke(17f,cap=StrokeCap.Round))
        }
        val w = 9f+7*cos(t*tau*4)
        line(276-w,94f,276+w,94f,Color.White,3f)
        line(276f,94-w,276f,94+w,Color.White,3f)
    }
}

internal class AcornMotion : EngravedScene(8354) {
    private val ice = Color(0xffb3f3fa)
    private val blue = Color(0xff19567e)
    private val nut = Path().apply {
        moveTo(117f,161f)
        cubicTo(121f,263f,172f,256f,200f,300f)
        cubicTo(228f,256f,279f,263f,283f,161f)
        close()
    }
    private val cap = Path().apply {
        moveTo(106f,170f)
        cubicTo(90f,42f,310f,42f,294f,170f)
        quadraticTo(200f,210f,106f,170f)
        close()
    }
    private val cracks = Path().apply {
        moveTo(200f,297f)
        lineTo(136f,312f)
        lineTo(155f,321f)
        lineTo(61f,347f)
        moveTo(139f,312f)
        lineTo(80f,306f)
        moveTo(200f,297f)
        lineTo(266f,318f)
        lineTo(244f,326f)
        lineTo(353f,350f)
        moveTo(200f,297f)
        lineTo(216f,335f)
        lineTo(179f,350f)
        lineTo(204f,409f)
    }

    override fun DrawScope.illustrate(t: Float) {
        val a = t*tau
        val strain = (.5f+.5f*cos(a*3)).pow(3)
        drawRect(Brush.verticalGradient(listOf(blue,ice,Color.White),endY=317f),size=field)
        for (s in listOf(1f,-1f)) scale(s,1f,Offset(200f,200f)) {
            drawPath(polygon(0,213, 81,102, 192,281, 0,281),ice)
            drawPath(polygon(81,102, 72,187, 49,179, 0,281, 0,213),Color.White)
            drawPath(polygon(0,260, 50,197, 134,276, 0,305),blue)
        }
        box(0f,274f,400f,126f,ice)
        repeat(12) { i ->
            val x = i*83%400f
            val y = 278f+i*43%120
            line(x,y,x+64,y,Color.White,3f)
        }
        oval(200f,299f,82f,10f,blue.copy(.34f))
        scale(.44f+.56f*strain,.44f+.56f*strain,Offset(200f,297f)) {
            drawPath(cracks,blue,style=Stroke(5f,join=StrokeJoin.Round))
        }
        rotate(-9f*sin(a*3)+strain*2*sin(a*24),Offset(200f,297f)) {
            print(nut,Color(0xffd77822),ink,6f)
            clipPath(nut) {
                drawArc(paper,130f,50f,false,Offset(138f,103f),Size(151f,322f/2),style=Stroke(10f))
                line(267f,192f,220f,279f,Color(0xff9e4316),14f)
            }
            line(199f,103f,203f,65f,ink,21f)
            line(203f,65f,228f,46f,ink,20f)
            line(202f,68f,225f,51f,paper,4f)
            print(cap,Color(0xff66311d),ink,6f)
            clipPath(cap) {
                for (i in 0..12) {
                    val x = i*25f
                    line(x,78f,x-87,189f,Color(0xffb66532),4f)
                    line(x,78f,x+87,189f,ink,4f)
                }
            }
        }
        repeat(66) { i ->
            val x = i*71%400f+10*sin(a+i)
            val y = (i*117+t*424)%424-12
            drawCircle(Color.White,1f+i%3,Offset(x,y))
        }
    }
}
