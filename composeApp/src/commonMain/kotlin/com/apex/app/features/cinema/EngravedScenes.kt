package com.apex.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

// Coordinates are in the same 400-unit print as the illustrated atlas cells.
internal abstract class EngravedScene(seed: Int) : LivingScene {
    protected val paper = Color(0xffffe3ad)
    protected val ink = Color(0xff101325)
    protected val field = Size(400f,400f)
    private val grain = List(2) { layer ->
        val r = kotlin.random.Random(seed + layer)
        Path().apply {
            repeat(if (layer == 0) 6200 else 2900) {
                val x = r.nextFloat()*400f
                val y = r.nextFloat()*400f
                moveTo(x,y)
                lineTo(x + .3f + r.nextFloat()*1.6f, y + r.nextFloat()*.8f)
            }
        }
    }

    protected fun DrawScope.oval(x: Float, y: Float, rx: Float, ry: Float, color: Color) =
        drawOval(color,Offset(x-rx,y-ry),Size(rx*2,ry*2))

    protected fun DrawScope.box(x: Float, y: Float, w: Float, h: Float, color: Color, r: Float = 0f) =
        drawRoundRect(color,Offset(x,y),Size(w,h),CornerRadius(r))

    protected fun DrawScope.line(x: Float, y: Float, u: Float, v: Float, color: Color, width: Float) =
        drawLine(color,Offset(x,y),Offset(u,v),width,StrokeCap.Round)

    protected fun DrawScope.print(path: Path, color: Color, edge: Color, width: Float = 2f) {
        drawPath(path,color)
        drawPath(path,edge,style=Stroke(width,join=StrokeJoin.Round))
    }

    protected abstract fun DrawScope.illustrate(t: Float)

    final override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        clipRect(0f,0f,400f,400f) {
            illustrate(phase % 1f)
            drawPath(grain[0],ink,alpha=.26f,style=Stroke(1f))
            drawPath(grain[1],paper,alpha=.16f,style=Stroke(.9f))
        }
    }
}

// A striped channel buoy pitches in the wake. The fin dives before reversing.
internal class FinMotion : EngravedScene(2366) {
    private val sea = Color(0xff104765)
    private val foam = Color(0xff92dbcf)
    private val red = Color(0xffe34327)
    private val fin = Path().apply {
        moveTo(-81f,6f)
        cubicTo(-45f,-19f,-37f,-79f,-55f,-127f)
        cubicTo(-5f,-110f,42f,-43f,68f,6f)
        close()
    }
    private val rim = Path().apply {
        moveTo(-48f,-120f)
        quadraticTo(-1f,-93f,58f,-3f)
        quadraticTo(16f,-86f,-48f,-120f)
    }
    private val buoy = polygon(-10,-56, 10,-56, 16,-21, 28,-13, 24,5, -24,5, -28,-13, -16,-21)
    private val swell = Path().apply {
        moveTo(-120f,0f)
        for (x in -120..480 step 60) {
            relativeCubicTo(20f,-11f,42f,11f,60f,0f)
        }
        lineTo(540f,200f)
        lineTo(-120f,200f)
        close()
    }

    override fun DrawScope.illustrate(t: Float) {
        val a = tau*t
        drawRect(Brush.verticalGradient(listOf(red,Color(0xffffaa5e)),endY=189f),size=field)
        drawCircle(paper,92f,Offset(185f,145f))
        for (i in 0..5) {
            val y = 113f+i*13f
            line(61f,y,300f,y,Color(0xffff9854),1f+i)
        }
        for (i in 0..2) {
            val x = 205f+28f*i+9f*sin(a)
            val y = 102f-12f*i+5f*cos(a+i)
            val tip = y-6f*cos(4*a+i)
            line(x-9f,tip,x,y,ink,2.5f)
            line(x,y,x+9f,tip,ink,2.5f)
        }
        box(0f,183f,400f,217f,sea)
        repeat(4) { i ->
            line(140f+i*9,187f+i*6,226f-i*8,187f+i*6,paper,3f)
        }
        val u = (t+.25f)%1f
        val crossing = u < .5f
        val p = (u*2f)%1f
        val dive = 1f-ramp(p*5f)*ramp((1f-p)*5f)
        val x = if (crossing) 32f+335f*p else 367f-335f*p
        val water = 246f+3f*sin(a*4)
        clipRect(0f,0f,400f,water+4f) {
            translate(x,water+142f*dive) {
                scale(if (crossing) 1f else -.75f,if (crossing) 1f else .75f,Offset.Zero) {
                    print(fin,ink,sea)
                    drawPath(rim,foam)
                }
            }
        }
        repeat(5) { i ->
            translate(55f*sin(a*2+i),water+26*i) {
                drawPath(swell,if (i%2==0) ink else sea)
                drawPath(swell,foam,style=Stroke(if (i==0) 3f else 1.3f))
            }
        }
        val bob = sin(3*a)
        translate(283f,281f+8f*bob) {
            rotate(12f*sin(3*a+.8f),Offset.Zero) {
                print(buoy,red,ink,3f)
                box(-12f,-45f,24f,13f,paper)
                line(-23f,-12f,23f,-12f,paper,3f)
                line(0f,-57f,0f,-76f,ink,4f)
                drawCircle(red,7f,Offset(0f,-79f))
                glow(0f,-79f,26f,paper,wave(6*a))
            }
            oval(0f,7f,36f,4f,foam)
        }
        for (i in 0..18) {
            val v = (t*5f+i*.618f)%1f
            val dx = (if (i%2==0) 1 else -1)*(38f+56f*v)
            drawCircle(paper,(1f-v)*3.5f,Offset(x+dx,water-29f*sin(v*tau/2)*abs(sin(7f*i))),
                alpha=1f-dive)
        }
        repeat(14) { i ->
            val left = 130f+81f*sin(41f*i)+13f*sin(a*2+i)
            line(left,254f+i*6,left+28f,254f+i*6,foam,1.6f)
        }
    }
}

// A rose on a dinner jacket opens in layers and sheds its outer petals.
internal class LapelMotion : EngravedScene(230) {
    private val black = Color(0xff100e18)
    private val satin = Color(0xff29202b)
    private val crimson = Color(0xffad132c)
    private val scarlet = Color(0xffff5043)
    private val shirt = polygon(89,0, 311,0, 200,332)
    private val lapel = polygon(103,0, 193,302, 49,129, 104,120, 53,83)
    private val collar = polygon(101,0, 200,67, 123,119)
    private val tie = Path().apply {
        moveTo(206f,93f)
        cubicTo(172f,88f,129f,45f,119f,68f)
        cubicTo(112f,90f,114f,130f,126f,133f)
        quadraticTo(147f,134f,201f,109f)
        close()
    }
    private val petal = Path().apply {
        moveTo(0f,10f)
        cubicTo(-31f,6f,-50f,-30f,-33f,-46f)
        cubicTo(-23f,-53f,-16f,-46f,-3f,-54f)
        cubicTo(14f,-66f,38f,-54f,37f,-36f)
        cubicTo(37f,-17f,24f,0f,0f,10f)
    }
    private val leaf = Path().apply {
        moveTo(0f,0f)
        quadraticTo(-33f,-34f,5f,-89f)
        quadraticTo(25f,-23f,0f,0f)
    }
    override fun DrawScope.illustrate(t: Float) {
        val a = t*tau
        drawRect(black,size=field)
        drawPath(shirt,paper)
        repeat(2) { side ->
            scale(if (side==0) 1f else -1f,1f,Offset(200f,200f)) {
                print(collar,Color(0xfffff0ca),satin,2f)
                print(lapel,satin,paper,2.2f)
                line(65f,134f,173f,266f,black,3f)
                drawPath(tie,black)
                line(134f,89f,181f,99f,satin,5f)
                line(136f,115f,175f,105f,satin,3f)
            }
        }
        box(181f,82f,38f,37f,satin,9f)
        box(186f,84f,23f,33f,black,7f)
        repeat(4) { i -> drawCircle(black,5.5f,Offset(200f,146f+i*38)) }
        val bloom = wave(a+2.4f)
        translate(279f,211f) {
            rotate(4f*sin(a),Offset.Zero) {
                line(-24f,105f,1f,0f,Color(0xff75805a),5f)
                for (angle in listOf(27f,118f,227f)) {
                    rotate(angle,Offset.Zero) {
                        print(leaf,Color(0xff384a35),black)
                        line(0f,-13f,4f,-75f,Color(0xff99a36a),2f)
                    }
                }
                for (layer in 0..3) {
                    val size = (1.03f-.225f*layer)*(.74f+.32f*bloom)
                    repeat(5) { i ->
                        rotate(72f*i+36f*layer+8f*layer*bloom,Offset.Zero) {
                            scale(size,size,Offset.Zero) {
                                translate(0f,-10f*bloom) {
                                    print(petal,if (layer%2==0) crimson else Color(0xffdf2330),black,3f)
                                    drawArc(scarlet,203f,105f,false,Offset(-29f,-49f),Size(57f,39f),style=Stroke(4f))
                                }
                            }
                        }
                    }
                }
            }
        }
        repeat(3) { i ->
            val u = (t+.18f+i*.074f)%1f
            val fade = ramp(u*18f)*ramp((1f-u)*9f)
            translate(263f-186f*u+34f*sin(u*tau+i),239f+189f*u) {
                rotate(u*415f+i*59f,Offset.Zero) {
                    scale(.31f*fade+.001f,.37f*fade+.001f,Offset.Zero) {
                        print(petal,crimson,scarlet,3f)
                    }
                }
            }
        }
    }
}

// The trap opens on a skyline. A ribbon of vapor spirals down between the lids.
internal class SpecterMotion : EngravedScene(2980) {
    private val mint = Color(0xff9eff91)
    private val violet = Color(0xff46305e)
    private val iron = Color(0xff74849b)
    private val amber = Color(0xffffbc36)
    private val lid = polygon(200,254, 200,218, 111,218, 86,254)
    private val face = polygon(86,254, 315,254, 309,323, 91,323)
    private val cord = Path().apply {
        moveTo(112f,290f)
        cubicTo(-48f,241f,35f,393f,209f,349f)
        quadraticTo(316f,321f,425f,405f)
    }
    private val spiral = Path()
    override fun DrawScope.illustrate(t: Float) {
        val a = tau*t
        val open = ramp((t-.09f)/.14f)*(1f-ramp((t-.72f)/.10f))
        drawRect(violet,size=field)
        drawCircle(Color(0xffff9774),81f,Offset(184f,126f))
        repeat(16) { i ->
            val x = 25f*i
            val y = 110f+69f*abs(sin(9f*i))
            box(x,y,26f,260f-y,ink)
            if (i%3==0) line(x+11,y,x+11,y-43,ink,3f)
            repeat(4) { j ->
                if (i%4!=j) box(x+6,y+8+13*j,6f,6f,amber)
            }
        }
        box(0f,228f,400f,172f,ink)
        drawPath(cord,iron,style=Stroke(8f))
        drawPath(cord,ink,style=Stroke(4f))
        for (x in listOf(109f,261f)) box(x,307f,29f,28f,iron,6f)
        glow(200f,207f,163f,mint,.57f*open)
        if (open>0f) {
            repeat(3) { band ->
                spiral.reset()
                for (j in 0..96) {
                    val u = j/96f
                    val y = 244f-191f*u*open
                    val x = 200f+u*76f*sin(15f*u+a*4+band*2.1f)
                    if (j==0) spiral.moveTo(x,y) else spiral.lineTo(x,y)
                }
                drawPath(spiral,mint,alpha=.32f*open,style=Stroke(21f))
                drawPath(spiral,mint,alpha=open,style=Stroke(5f))
            }
            repeat(39) { i ->
                val u = (t*5+i*.618f)%1f
                drawCircle(paper,1f+i%3,Offset(200f+129f*(1f-u)*sin(i*8f+a),48f+u*193f),
                    alpha=open*sin(u*tau/2).coerceAtLeast(0f))
            }
        }
        oval(200f,239f,91f,15f,ink)
        oval(200f,239f,77f,11f,mint)
        repeat(2) { side ->
            scale(if (side==0) 1f else -1f,1f,Offset(200f,245f)) {
                rotate(-62f*open,Offset(94f,249f)) {
                    print(lid,amber,ink,4f)
                    clipPath(lid) {
                        for (x in 90..220 step 24) line(x.toFloat(),258f,x-26f,213f,ink,12f)
                    }
                }
            }
        }
        print(face,ink,iron,5f)
        box(104f,266f,56f,43f,iron,4f)
        repeat(4) { i -> line(112f,274f+i*9,151f,274f+i*9,ink,4f) }
        box(174f,269f,80f,34f,violet)
        repeat(7) { i -> box(179f+10*i,275f,6f,22f,if (i<1+6*open) mint else ink) }
        drawCircle(iron,16f,Offset(280f,286f))
        drawCircle(Color(0xffff3b39),10f,Offset(280f,286f))
        glow(280f,286f,37f,Color.Red,wave(a*9))
        glow(200f,233f,78f,mint,open)
    }
}

// Six arcs of water behind a button-tufted sofa.
internal class FountainMotion : EngravedScene(1668) {
    private val velvet = Color(0xffcb4f24)
    private val piping = Color(0xffffac50)
    private val wine = Color(0xff6c232c)
    private val stone = Color(0xff6baeb6)
    private val water = Color(0xffa4ebe0)
    private val back = Path().apply {
        moveTo(86f,249f)
        lineTo(77f,193f)
        cubicTo(70f,165f,92f,156f,119f,166f)
        cubicTo(154f,178f,151f,143f,200f,146f)
        cubicTo(249f,143f,246f,178f,281f,166f)
        cubicTo(308f,156f,330f,165f,323f,193f)
        lineTo(314f,249f)
        close()
    }
    private val arm = Path().apply {
        moveTo(91f,298f)
        lineTo(76f,258f)
        cubicTo(29f,241f,60f,195f,94f,214f)
        quadraticTo(110f,222f,110f,255f)
        lineTo(110f,298f)
        close()
    }
    private val cushion = polygon(114,238, 286,238, 299,268, 101,268)
    private val jet = Path()
    override fun DrawScope.illustrate(t: Float) {
        val a = tau*t
        drawRect(Color(0xff10243e),size=field)
        glow(200f,156f,184f,stone,.65f)
        repeat(13) { i ->
            val x = 14f+i*31
            val y = 108f+29f*sin(i*8f)
            drawCircle(paper,2.6f,Offset(x,y))
            glow(x,y,16f,piping,.36f+.35f*wave(a+i))
        }
        oval(200f,196f,183f,30f,stone)
        box(187f,71f,26f,119f,stone)
        oval(200f,113f,74f,16f,stone)
        oval(200f,108f,74f,10f,ink)
        oval(200f,104f,64f,4f,water)
        drawCircle(stone,12f,Offset(200f,66f))
        for (side in listOf(-1,1)) {
            repeat(3) { i ->
                val h = 95f+i*34f+18f*sin(2*a+i)
                val dx = side*(76f+i*37f)
                val start = 200f+side*10
                jet.reset()
                jet.moveTo(start,104f)
                jet.quadraticTo(start+.64f*dx,104f-h,start+dx,191f)
                drawPath(jet,stone,style=Stroke(3.6f))
                repeat(12) { j ->
                    val u = (t*6+j/12f)%1f
                    val p = Offset(start+dx*(1.28f*u-.28f*u*u),104f-2*h*u*(1-u)+87*u*u)
                    drawCircle(water,1.6f+u,p)
                }
            }
        }
        box(0f,222f,400f,178f,ink)
        repeat(10) { i ->
            val x = 74f+i*28f+9f*sin(a*2+i)
            line(x,325f+i%4*9,x+21f,325f+i%4*9,stone,1.4f)
        }
        for (x in listOf(100f,284f)) box(x,288f,16f,30f,wine,4f)
        print(back,velvet,piping,4f)
        clipPath(back) {
            for (x in 44..356 step 38) {
                line(x.toFloat(),164f,x+57f,236f,wine,1.4f)
                line(x.toFloat(),236f,x+57f,164f,wine,1.4f)
            }
            for (x in 120..290 step 38) {
                drawCircle(piping,3f,Offset(x+9.5f,200f))
                drawCircle(piping,3f,Offset(x-9.5f,224f))
            }
        }
        box(90f,254f,220f,45f,wine,9f)
        box(94f,278f,212f,12f,velvet,5f)
        print(cushion,velvet,piping,3f)
        line(200f,239f,200f,267f,wine,2f)
        for (side in listOf(1f,-1f)) {
            scale(side,1f,Offset(200f,200f)) {
                print(arm,velvet,piping,3f)
                drawCircle(wine,17f,Offset(81f,235f))
                drawArc(piping,30f,272f,false,Offset(69f,223f),Size(24f,24f),style=Stroke(3f))
            }
        }
        val dots = listOf(Color(0xffef4047),water,piping,paper)
        repeat(6) { i ->
            drawCircle(dots[i%4],4f,Offset(150f+i*20,347f+4f*sin(3*a+i)))
        }
    }
}

// Trace the pressed umbrella in sugar. The needle lifts before the next pass.
internal class SugarMotion : EngravedScene(93405) {
    private val pink = Color(0xffff3667)
    private val teal = Color(0xff11434a)
    private val caramel = Color(0xff9b421b)
    private val honey = Color(0xffffbe54)
    private val umbrella = Path().apply {
        moveTo(98f,213f)
        cubicTo(112f,107f,182f,116f,194f,109f)
        lineTo(200f,94f)
        lineTo(206f,109f)
        cubicTo(218f,116f,288f,107f,302f,213f)
        quadraticTo(274f,184f,249f,213f)
        quadraticTo(230f,192f,207f,206f)
        lineTo(207f,274f)
        cubicTo(207f,315f,152f,315f,152f,274f)
        lineTo(166f,274f)
        cubicTo(166f,295f,193f,295f,193f,274f)
        lineTo(193f,206f)
        quadraticTo(170f,192f,151f,213f)
        quadraticTo(126f,184f,98f,213f)
        close()
    }
    private val measure = PathMeasure().apply { setPath(umbrella,true) }
    private val cut = Path()
    private val pores = kotlin.random.Random(456).let { r ->
        List(210) {
            val a = r.nextFloat()*tau
            Offset(200f,200f)+Offset(cos(a),sin(a))*(sqrt(r.nextFloat())*123f)
        }
    }
    private val triangle = polygon(185,54,200,29,215,54)
    override fun DrawScope.illustrate(t: Float) {
        val center = Offset(200f,200f)
        drawRect(teal,size=field)
        drawCircle(ink,178f,center)
        drawCircle(pink,175f,center,style=Stroke(4f))
        drawCircle(paper,139f,center,style=Stroke(3f))
        repeat(3) { i ->
            rotate(i*120f,center) {
                drawCircle(pink,12f,Offset(156f,48f),style=Stroke(4f))
                drawPath(triangle,pink,style=Stroke(4f))
                drawRect(pink,Offset(232f,36f),Size(24f,24f),style=Stroke(4f))
            }
        }
        drawCircle(caramel,131f,center)
        drawCircle(honey,128f,Offset(199f,197f))
        drawCircle(Color(0xffed8e30),120f,center,style=Stroke(4f))
        pores.forEachIndexed { i,p ->
            drawCircle(if (i%3==0) paper else caramel,.65f+i%5*.54f,p,alpha=.42f)
        }
        translate(1f,3f) { drawPath(umbrella,paper,style=Stroke(5f)) }
        drawPath(umbrella,caramel,style=Stroke(5f,join=StrokeJoin.Round))
        val progress = ramp((t-.06f)/.74f)
        val distance = progress*measure.length
        cut.reset()
        measure.getSegment(0f,distance,cut,true)
        drawPath(cut,ink,alpha=1f-ramp((t-.89f)/.11f),style=Stroke(4f))
        val tip = measure.getPosition(distance)
        val lift = 1f-ramp(t/.06f)+ramp((t-.8f)/.09f)
        val point = tip + Offset(370f,-260f)*lift
        val tail = point+Offset(321f,-165f)
        drawLine(caramel,point,tail+Offset(0f,9f),6f,alpha=.45f)
        drawLine(ink,point,tail,5f)
        drawLine(paper,point,tail,2.8f)
        glow(point.x,point.y,17f,paper,wave(21*tau*t))
        if (t>.8f) drawPath(umbrella,paper,alpha=wave((t-.8f)*5*tau),style=Stroke(4f))
    }
}
