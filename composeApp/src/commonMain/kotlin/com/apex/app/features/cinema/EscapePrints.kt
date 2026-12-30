package com.apex.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

private val tide = Path().apply {
    moveTo(-80f,0f)
    repeat(7) { relativeCubicTo(20f,-21f,60f,21f,80f,0f) }
    lineTo(480f,200f)
    lineTo(-80f,200f)
    close()
}

internal class TitanFistMotion : EngravedScene(363369) {
    private val steel = Color(0xff326489)
    private val light = Color(0xff84f5f7)
    private val heat = Color(0xffff612a)
    private val arm = polygon(127,394, 149,233, 267,233, 299,394)
    private val palm = polygon(101,149, 119,106, 282,89, 295,179, 263,251, 149,251, 109,208)
    private val thumb = polygon(93,206, 94,135, 124,123, 202,157, 189,195, 142,185, 143,215, 120,227)

    override fun DrawScope.illustrate(t: Float) {
        val a = tau*t
        drawRect(Brush.verticalGradient(listOf(ink,heat,paper),endY=281f),size=field)
        drawCircle(paper,132f,Offset(200f,181f))
        repeat(18) { i ->
            val x = i*24f
            val y = 151f+i*47%106
            box(x,y,22f,160f,ink)
            box(x+5,y+7,5f,67f,heat)
            line(x+8,y-19,x+8,y,ink,3f)
        }
        val lift = cos(a*2)
        translate(0f,22f-43*lift) {
            rotate(-11f,Offset(200f,202f)) {
                print(arm,steel,ink,8f)
                for (x in listOf(160f,249f)) line(x,247f,x,355f,light,6f)
                print(palm,steel,ink,9f)
                for (i in 0..3) {
                    val x = 109f+46*i
                    val y = listOf(97f,73f,78f,99f)[i]
                    box(x,y,51f,94f,ink,11f)
                    box(x+6,y+6,39f,49f,steel,6f)
                    line(x+13,y+11,x+37,y+11,light,5f)
                    box(x+8,y+61,34f,24f,steel,5f)
                    line(x+16,y+73,x+33,y+73,heat,5f)
                }
                print(thumb,steel,ink,7f)
                line(107f,144f,121f,137f,light,4f)
                line(121f,137f,188f,165f,light,4f)
                line(148f,152f,139f,181f,ink,5f)
                box(139f,235f,132f,32f,ink,5f)
                repeat(6) { i -> box(149f+19*i,242f,15f,17f,light.copy(.65f+.35f*sin(3*a+i))) }
                val core = Offset(207f,307f)
                drawCircle(ink,42f,core)
                drawCircle(heat,33f,core,style=Stroke(6f))
                drawCircle(paper,20+4*lift,core)
            }
        }
        repeat(3) { i ->
            translate((t*320+i*23)%80,294f+i*37+6*sin(a*4+i)) {
                drawPath(tide,if (i==1) steel else ink)
                drawPath(tide,light,style=Stroke(4f))
            }
        }
        repeat(48) { i ->
            val y = (i*139+t*1780)%445-30
            val x = i*71%460-y*.17f
            line(x,y,x-4,y+23,light.copy(.48f),1.5f)
        }
    }
}

internal class MoonHotelMotion : EngravedScene(185103) {
    private val grape = Color(0xff422551)
    private val lantern = Color(0xffffa032)
    private val wing = Path().apply {
        moveTo(0f,0f)
        quadraticTo(17f,-26f,42f,-15f)
        quadraticTo(32f,-14f,29f,1f)
        quadraticTo(18f,-8f,14f,7f)
        quadraticTo(7f,1f,0f,12f)
        close()
    }
    private fun DrawScope.spire(x: Float,y: Float,w: Float) = translate(x,y) {
        box(-w,0f,2*w,330f,ink)
        box(-w+4,0f,w-6,330f,grape)
        scale(w/40,1f,Offset.Zero) {
            print(polygon(-52,3, -25,-33, 0,-107, 25,-33, 52,3),ink,ink)
            drawPath(polygon(-41,-2, -19,-34, 0,-107, -4,-20, -20,-2),Color(0xffa43769))
        }
        repeat(3) { j ->
            for (s in listOf(-1f,1f)) box(s*w*.48f-5,14f+j*42,10f,25f,lantern,5f)
        }
    }
    override fun DrawScope.illustrate(t: Float) {
        val a = t*tau
        drawRect(Brush.verticalGradient(listOf(ink,Color(0xff804595),Color(0xffec6781)),endY=265f),size=field)
        repeat(43) { i ->
            drawCircle(paper.copy(.65f+.34f*sin(i+a*2)),2f,Offset(i*71%400f,i*47%224f))
        }
        drawCircle(paper,87f,Offset(239f,121f))
        spire(187f,150f,44f)
        spire(97f,230f,31f)
        spire(292f,209f,31f)
        box(109f,246f,180f,91f,ink)
        print(polygon(107,253,200,177,293,253),grape,ink,6f)
        drawCircle(lantern,17f,Offset(200f,222f))
        line(187f,222f,213f,222f,ink,4f)
        line(200f,207f,200f,238f,ink,4f)
        oval(200f,374f,234f,66f,ink)
        box(172f,253f,56f,83f,lantern,28f)
        line(200f,255f,200f,320f,ink,4f)
        drawPath(polygon(173,314,227,314,294,400,106,400),grape)
        repeat(5) { i -> line(172f-7*i,320f+i*13,228f+7*i,320f+i*13,lantern,3f) }
        repeat(4) { i ->
            val x = (t*570+i*147)%570-85
            val y = 89f+24*(i%3)+13*sin(a*3+i)
            translate(x,y) {
                scale(.7f+i*.08f,.7f+i*.08f,Offset.Zero) {
                    oval(0f,3f,6f,11f,ink)
                    for (s in listOf(-1f,1f)) scale(s,1f,Offset.Zero) {
                        rotate(32*sin(a*12+i),Offset.Zero) { drawPath(wing,ink) }
                    }
                }
            }
        }
    }
}

internal class SpellCaseMotion : EngravedScene(435259) {
    private val leather = Color(0xff934323)
    private val brass = Color(0xfff1ac43)
    private val magic = Color(0xff60ffcc)
    private val feather = polygon(0,39,-14,14,-16,-9,-7,-2,-14,-17,0,-46,15,-11,6,3,15,-2,11,19)

    override fun DrawScope.illustrate(t: Float) {
        val a = tau*t
        val glow = .5f+.5f*cos(a*3)
        val source = Offset(200f,214f)
        drawRect(Brush.radialGradient(listOf(Color(0xff2c957f),ink),source,225f),size=field)
        repeat(23) { i ->
            val x = i*19f
            val y = 177f+i*53%100
            box(x,y,18f,250f,ink)
            box(x+4,y-13,7f,18f,ink)
            box(x+7,y+7,5f,14f,brass)
        }
        box(50f,183f,300f,135f,ink,16f)
        box(58f,190f,284f,120f,leather,10f)
        box(65f,199f,270f,43f,ink,8f)
        oval(200f,213f,128f,12f,magic)
        drawCircle(Brush.radialGradient(listOf(magic,Color.Transparent),source,98+69*glow),170f,source)
        repeat(38) { i ->
            val f = (t*3+i*.618f)%1f
            val x = 200+112*sin(i*5f+a+f)
            val y = 223-199*f
            drawCircle(paper.copy(1-f),2f+i%4,Offset(x,y))
        }
        repeat(3) { i ->
            val x = 112f+86*i+14*sin(a*2+i)
            val y = 133f+19*sin(a*3+i)-32*(i%2)
            translate(x,y) {
                rotate(-34f+33*i+19*sin(a*2+i),Offset.Zero) {
                    print(feather,if (i==1) brass else magic,ink,3f)
                    line(0f,-26f,0f,53f,paper,3f)
                }
            }
        }
        box(55f,222f,290f,84f,leather,9f)
        line(56f,225f,344f,225f,ink,6f)
        line(68f,299f,332f,299f,brass,3f)
        for (x in listOf(105f,295f)) {
            box(x-15,228f,30f,82f,ink)
            box(x-21,219f,42f,48f,brass,5f)
            drawCircle(ink,6f,Offset(x,237f))
            line(x,238f,x,251f,ink,6f)
        }
        box(146f,243f,108f,37f,brass,12f)
        box(156f,250f,88f,30f,ink,8f)
        line(149f,278f,251f,278f,leather,12f)
    }
}

internal class DriftingCrateMotion : EngravedScene(14740) {
    private val ocean = Color(0xff16829a)
    private val palm = Color(0xff114d43)
    private val wood = Color(0xffdc7632)
    private val frond = Path().apply {
        moveTo(0f,0f)
        quadraticTo(26f,-41f,87f,-9f)
        lineTo(48f,-8f)
        lineTo(55f,-14f)
        close()
    }
    override fun DrawScope.illustrate(t: Float) {
        val a = tau*t
        drawRect(Brush.verticalGradient(listOf(Color(0xffff7352),paper),endY=211f),size=field)
        drawCircle(paper,66f,Offset(209f,107f))
        for (s in listOf(1f,-1f)) scale(s,1f,Offset(200f,200f)) {
            oval(55f,225f,84f,31f,wood)
            drawPath(Path().apply {
                moveTo(41f,205f)
                quadraticTo(48f,144f,86f,115f)
            },palm,style=Stroke(15f))
            translate(86f,115f) {
                repeat(6) { i ->
                    rotate(i*56f-34+4*sin(a*2+i),Offset.Zero) { drawPath(frond,palm) }
                }
            }
        }
        box(0f,214f,400f,186f,ocean)
        translate(12*sin(a*2),10*cos(a*4)) {
            rotate(8*sin(a*4),Offset(200f,250f)) {
                box(97f,116f,206f,212f,ink,6f)
                box(104f,123f,192f,198f,wood)
                repeat(5) { i -> line(111f,157f+i*31,292f,157f+i*31,ink,3f) }
                for (s in listOf(1f,-1f)) scale(s,1f,Offset(200f,200f)) {
                    line(119f,138f,281f,300f,ink,33f)
                    line(119f,138f,281f,300f,paper,25f)
                    box(103f,123f,21f,195f,wood)
                    line(124f,124f,124f,319f,ink,4f)
                    for (y in listOf(138f,272f)) drawCircle(ink,5f,Offset(114f,y))
                }
                rotate(-12f,Offset(200f,213f)) {
                    box(155f,174f,90f,78f,ink,5f)
                    box(159f,178f,82f,70f,paper,4f)
                    for (x in listOf(184f,216f)) {
                        line(x,230f,x,196f,ink,6f)
                        line(x-9,207f,x,196f,ink,6f)
                        line(x+9,207f,x,196f,ink,6f)
                    }
                    line(171f,237f,229f,237f,ink,5f)
                }
            }
        }
        repeat(4) { i ->
            translate(80-(t*320+i*28)%80,279f+i*27+5*sin(a*4+i)) {
                drawPath(tide,if (i%2==0) ocean else ink)
                drawPath(tide,paper,style=Stroke(4f))
            }
        }
    }
}

internal class VegasDiceMotion : EngravedScene(86119) {
    private val red = Color(0xffef413a)
    private val pink = Color(0xffff5291)
    private val sky = Color(0xff663290)
    private val lens = Path().apply {
        moveTo(50f,124f)
        cubicTo(50f,86f,190f,106f,185f,144f)
        cubicTo(178f,219f,59f,251f,50f,124f)
    }
    private fun DrawScope.die(p: Offset, angle: Float, count: Int) = translate(p.x,p.y) {
        rotate(angle,Offset.Zero) {
            box(-49f,-46f,98f,103f,ink,16f)
            box(-44f,-41f,88f,92f,Color(0xff8a1c44),12f)
            box(-44f,-44f,88f,84f,red,12f)
            line(-29f,-38f,29f,-38f,paper,3f)
            for (s in listOf(-1f,1f)) {
                drawCircle(paper,8f,Offset(s*23,s*22))
                if (count==5) drawCircle(paper,8f,Offset(-s*23,s*22))
            }
            if (count==5) drawCircle(paper,8f,Offset.Zero)
        }
    }
    override fun DrawScope.illustrate(t: Float) {
        val a = tau*t
        drawRect(Brush.verticalGradient(listOf(ink,sky,pink),endY=263f),size=field)
        for (i in 0..17) {
            val x = i*24f
            val y = 160f+53*sin(i*3.7f)
            box(x,y,23f,290f,ink)
            for (j in 0..11) box(x+5,y+8+j*13,12f,5f,if (j%2==0) pink else sky)
        }
        repeat(32) { i ->
            val p = Offset(200f,201f)
            rotate(i*11.25f,p) {
                drawCircle(if (sin(i*1.57f+a*6)>0) paper else red,6f,Offset(200f,26f))
            }
        }
        line(180f,133f,220f,133f,paper,9f)
        line(171f,155f,229f,155f,paper,9f)
        for (s in listOf(1f,-1f)) scale(s,1f,Offset(200f,200f)) {
            print(lens,ink,paper,7f)
            clipPath(lens) {
                val x = 139f+33*sin(a*2)
                line(x,97f,x-76,212f,sky,21f)
                line(x+22,97f,x-54,212f,pink,7f)
            }
        }
        die(Offset(143f,272f+8*sin(a*3)),-19f+9*cos(a*3),5)
        die(Offset(255f,279f-8*sin(a*3)),21f-9*cos(a*3),2)
    }
}
