package com.apex.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class SlideBoxMotion : EngravedScene(1405) {
    private val red = Color(0xffbb1026)
    private val aqua = Color(0xff66c7bc)
    private val drop = Path().apply {
        moveTo(200f,129f)
        cubicTo(185f,165f,147f,200f,147f,226f)
        cubicTo(147f,299f,253f,299f,253f,226f)
        cubicTo(253f,200f,215f,165f,200f,129f)
    }
    private val leaf = Path().apply {
        moveTo(0f,0f)
        quadraticTo(30f,-42f,89f,-4f)
        quadraticTo(54f,-15f,0f,0f)
    }
    override fun DrawScope.illustrate(t: Float) {
        val a = tau*t
        drawRect(Brush.verticalGradient(listOf(aqua,paper,Color(0xfff66042)),endY=245f),size=field)
        drawCircle(paper,84f,Offset(253f,137f))
        repeat(21) { i ->
            val x = i*20f
            val y = 204f+i*73%109
            box(x,y,19f,220f,ink)
            repeat(5) { j -> box(x+5,y+8+j*15,8f,5f,aqua) }
        }
        for (s in listOf(-1f,1f)) scale(s,1f,Offset(200f,200f)) {
            drawPath(polygon(37,332,82,128,89,128,58,331),ink)
            translate(85f,129f) {
                repeat(7) { i ->
                    rotate(i*51f+6*sin(a*2+i),Offset.Zero) { drawPath(leaf,ink) }
                }
            }
        }
        repeat(9) { i ->
            val y = 7f+i*41+7*sin(a)
            line(-5f,y,405f,y+45,ink.copy(.28f),15f)
        }
        rotate(23f,Offset(200f,200f)) {
            box(118f,40f,164f,320f,ink,9f)
            box(124f,46f,152f,308f,aqua,5f)
            box(130f,52f,140f,296f,paper,4f)
            box(136f,58f,128f,63f,Color(0xfffaf3da))
            repeat(9) { i -> box(145f+12*i,68f,if (i%2==0) 7f else 3f,26f,ink) }
            line(145f,107f,223f,107f,ink,4f)
            line(134f,129f,266f,129f,aqua,2f)
            rotate(-23f,Offset(200f,205f)) {
                print(drop,red,ink,4f)
                drawArc(paper,139f,53f,false,Offset(160f,184f),Size(83f,82f),style=Stroke(7f))
            }
            repeat(4) { i -> drawCircle(red,3f+i,Offset(163f+i*27,297f+i*19%35)) }
            clipRect(127f,49f,273f,350f) {
                val y = 205f+247*cos(a*2)
                line(114f,y+75,284f,y-75,Color.White.copy(.54f),18f)
                line(114f,y+95,284f,y-55,Color.White.copy(.65f),5f)
            }
        }
    }
}

internal class FoxRiverMotion : EngravedScene(2288) {
    private val blue = Color(0xff3f788d)
    private val shade = Color(0xffbd8752)
    private val bird = listOf(
        polygon(143,221, 41,143, 113,254, 198,264) to shade,
        polygon(177,213, 254,98, 226,248) to paper,
        polygon(119,241, 219,206, 265,233, 203,279) to paper,
        polygon(119,241, 203,279, 196,252) to shade,
        polygon(201,277, 291,146, 315,145, 261,242) to paper,
        polygon(201,277, 291,146, 245,236) to shade,
        polygon(291,146, 318,134, 352,175) to paper,
        polygon(130,243, 104,84, 208,222) to paper,
        polygon(104,84, 208,222, 194,248) to shade
    )
    override fun DrawScope.illustrate(t: Float) {
        val a = tau*t
        drawRect(Brush.verticalGradient(listOf(ink,blue,ink)),size=field)
        repeat(16) { i ->
            line(i*25f,0f,i*25f,400f,paper.copy(.13f),1f)
            line(0f,i*25f,400f,i*25f,paper.copy(.13f),1f)
        }
        for (x in listOf(85f,317f)) {
            line(x,56f,x,400f,ink,25f)
            box(x-33,67f,66f,40f,ink)
            box(x-26,74f,52f,17f,paper)
            line(x,74f,x,91f,ink,5f)
        }
        rotate(38*sin(a*2),Offset(317f,94f)) {
            drawPath(polygon(317,94, -40,302, 164,448),paper.copy(.34f))
        }
        repeat(7) { i ->
            val x = 17f+61*i
            line(x,0f,x,400f,ink,13f)
            line(x+5,0f,x+5,400f,blue,2f)
        }
        line(0f,317f,400f,317f,ink,19f)
        translate(6*sin(a),13*cos(a*3)) {
            rotate(6*sin(a*3),Offset(200f,225f)) {
                for ((shape,c) in bird) print(shape,c,ink,4f)
            }
        }
    }
}

internal class BanknoteMotion : EngravedScene(71446) {
    private val red = Color(0xffd12630)
    private val green = Color(0xff73b19b)
    private val roof = polygon(49,165, 200,79, 351,165)

    override fun DrawScope.illustrate(t: Float) {
        val a = tau*t
        drawRect(Brush.verticalGradient(listOf(ink,red),endY=317f),size=field)
        repeat(23) { i ->
            rotate(i*360f/23,Offset(200f,213f)) {
                line(200f,5f,200f,211f,red.copy(.53f),12f)
            }
        }
        drawCircle(red,161f,Offset(200f,214f))
        box(79f,163f,242f,131f,ink)
        for (i in 0..5) {
            val x = 86f+i*42
            box(x,177f,18f,108f,paper)
            box(x-6,175f,30f,12f,paper,3f)
            box(x-5,277f,28f,9f,paper)
            line(x+11,193f,x+11,269f,Color(0xffbb905c),3f)
        }
        print(roof,paper,ink,6f)
        drawPath(polygon(91,154,200,95,309,154),ink)
        drawCircle(red,20f,Offset(200f,131f))
        drawCircle(paper,13f,Offset(200f,131f),style=Stroke(3f))
        box(58f,287f,284f,16f,ink)
        box(66f,291f,268f,7f,paper)
        box(46f,303f,308f,17f,ink)
        box(53f,306f,294f,7f,paper)
        repeat(8) { i ->
            val f = (t*2+i/8f)%1f
            val y = 520*f-60
            val x = 200+(if (i%2==0) -1 else 1)*(104+46*sin(a*3+i*4))
            translate(x,y) {
                rotate(35*sin(a*4+i)+i*43f,Offset.Zero) {
                    scale(1f,.72f+.28f*cos(a*6+i),Offset.Zero) {
                        box(-45f,-24f,90f,48f,ink,3f)
                        box(-42f,-21f,84f,42f,paper)
                        box(-38f,-17f,76f,34f,green)
                        drawCircle(ink,14f,Offset.Zero)
                        drawCircle(green,9f,Offset.Zero)
                        for (s in listOf(1f,-1f)) drawCircle(paper,5f,Offset(s*28,0f))
                    }
                }
            }
        }
    }
}

internal class NorseShieldMotion : EngravedScene(44217) {
    private val iron = Color(0xff7da6a6)
    private val rust = Color(0xffae381d)
    private val hub = Offset(200f,213f)
    private val blade = Path().apply {
        moveTo(184f,51f)
        lineTo(246f,41f)
        quadraticTo(305f,84f,281f,153f)
        quadraticTo(251f,104f,184f,103f)
        close()
    }

    override fun DrawScope.illustrate(t: Float) {
        val a = tau*t
        drawRect(Brush.verticalGradient(listOf(ink,iron,Color(0xff223549))),size=field)
        repeat(55) { i ->
            val x = i*117%400+10*sin(a+i)
            val y = (i*97+t*840)%420-10
            drawCircle(paper,1f+i%3,Offset(x,y))
        }
        for (s in listOf(-1f,1f)) scale(s,1f,hub) {
            rotate(39+5*cos(a*2),hub) {
                line(200f,47f,200f,394f,ink,26f)
                line(200f,49f,200f,392f,Color(0xffbd7543),14f)
                print(blade,iron,ink,6f)
                clipPath(blade) {
                    drawArc(paper,-53f,73f,false,Offset(116f,22f),Size(160f,159f),style=Stroke(14f))
                    val x = 222+83*sin(a*3)
                    line(x,36f,x-53,146f,paper.copy(.58f),9f)
                }
                box(184f,51f,32f,55f,ink,5f)
                line(191f,57f,191f,99f,iron,5f)
            }
        }
        rotate(7*sin(a*2),hub) {
            drawCircle(ink,118f,hub)
            drawCircle(paper,108f,hub,style=Stroke(8f))
            clipPath(Path().apply { addOval(Rect(hub,92f)) }) {
                drawCircle(rust,93f,hub)
                for (i in -4..4) line(200f+i*23,117f,200f+i*23,310f,ink.copy(.5f),2f)
                for (s in listOf(-1f,1f)) {
                    line(200+62*s,142f,200f,281f,ink,22f)
                    line(200+62*s,142f,200f,281f,paper,10f)
                }
            }
            repeat(16) { i ->
                rotate(i*22.5f,hub) { drawCircle(iron,4f,Offset(200f,115f)) }
            }
            drawCircle(ink,38f,hub)
            drawCircle(iron,31f,hub)
            drawCircle(paper,11f,Offset(189f,201f))
        }
    }
}

internal class BakerStreetMotion : EngravedScene(19885) {
    private val gold = Color(0xffe8ac4b)
    private val wood = Color(0xff183539)
    private val two = Path().apply {
        moveTo(-19f,-16f)
        cubicTo(-18f,-42f,22f,-39f,19f,-14f)
        cubicTo(18f,1f,-19f,11f,-19f,31f)
        lineTo(21f,31f)
        lineTo(21f,22f)
    }
    private val letter = Path().apply {
        moveTo(-21f,-31f)
        lineTo(-21f,31f)
        lineTo(-1f,31f)
        cubicTo(35f,31f,33f,-1f,-1f,-1f)
        lineTo(-21f,-1f)
        lineTo(-1f,-1f)
        cubicTo(29f,-1f,29f,-31f,-1f,-31f)
        close()
    }
    private fun DrawScope.address(color: Color, w: Float) {
        for (x in listOf(106f,171f)) translate(x,121f) {
            drawPath(two,color,style=Stroke(w,join=StrokeJoin.Round,cap=StrokeCap.Round))
        }
        line(221f,100f,237f,90f,color,w)
        line(237f,90f,237f,152f,color,w)
        line(221f,152f,253f,152f,color,w)
        translate(301f,121f) { drawPath(letter,color,style=Stroke(w,join=StrokeJoin.Round)) }
    }
    override fun DrawScope.illustrate(t: Float) {
        val a = t*tau
        drawRect(wood,size=field)
        for (x in listOf(34f,214f)) {
            box(x,192f,152f,211f,ink,4f)
            box(x+9,201f,134f,205f,Color(0xff3c6055))
            box(x+16,208f,120f,192f,wood)
        }
        for (y in listOf(56f,175f)) {
            line(0f,y,400f,y,ink,10f)
            line(0f,y+6,400f,y+6,Color(0xff497265),3f)
        }
        translate(3f,5f) { address(ink,14f) }
        address(gold,10f)
        address(paper,3f)
        val hit = max(0f,cos(a*3))
        val lift = hit*hit
        oval(200f,272f,46f,79f,ink)
        oval(200f,272f,37f,70f,gold)
        oval(200f,272f,31f,62f,wood)
        drawCircle(gold,26f,Offset(200f,313f))
        drawCircle(ink,16f,Offset(200f,313f))
        // Project the ring around its hinge and keep the shadow on the door.
        for (shadow in listOf(true,false)) {
            val h = 1-.42f*lift
            val p = Offset(200f,220+52*h+if (shadow) 7+22*lift else 0f)
            scale(1f,h,p) {
                drawCircle(ink.copy(if (shadow) .68f else 1f),58f,p,style=Stroke(25f))
                if (!shadow) {
                    drawCircle(gold,58f,p,style=Stroke(16f))
                    drawArc(paper,117f,103f,false,p-Offset(58f,58f),Size(116f,116f),style=Stroke(5f))
                }
            }
        }
        box(165f,194f,70f,43f,ink,11f)
        box(171f,200f,58f,31f,gold,7f)
        line(179f,207f,221f,207f,paper,5f)
        val x = 200+315*cos(a)
        line(x,0f,x-103,400f,paper.copy(.08f),67f)
    }
}
