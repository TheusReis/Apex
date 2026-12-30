package com.apex.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

// Curved strands join adjacent spokes. A single path keeps the fine lines
// legible at shelf size, even when the plate moves behind a foreground object.
private fun silk(spokes: Int, rings: Int, spacing: Float) = Path().apply {
    repeat(spokes) { i ->
        val a = tau*i/spokes
        val b = tau*(i+1)/spokes
        val x = Offset(cos(a),sin(a))
        val y = Offset(cos(b),sin(b))
        moveTo(0f,0f)
        lineTo(x.x*520f,x.y*520f)
        for (j in 1..rings) {
            val r = j*spacing
            val mid = (x+y)*(.42f*r)
            moveTo(x.x*r,x.y*r)
            quadraticTo(mid.x,mid.y,y.x*r,y.y*r)
        }
    }
}

internal class ShutterMotion : EngravedScene(556) {
    private val vermilion = Color(0xffd63523)
    private val gold = Color(0xffffad42)
    private val blue = Color(0xff244364)
    private val web = silk(14,9,31f)
    private val prism = polygon(138,146,163,110,232,110,256,146)
    private val blade = polygon(-64,-60, 60,-60, 24,-7, -44,11)
    private val lens = Offset(200f,212f)
    private val aperture = Path().apply { addOval(Rect(lens,48f)) }

    override fun DrawScope.illustrate(t: Float) {
        val a = tau*t
        val snap = wave(3*a).pow(24)
        drawRect(vermilion,size=field)
        drawCircle(gold,128f,Offset(223f,172f))
        translate(211f,180f) { drawPath(web,ink,alpha=.65f,style=Stroke(1.65f)) }
        repeat(16) { i ->
            val x = i*26f
            val y = 224f + 63*sin(5.6f*i)
            box(x,y,27f,400f-y,ink)
            if (i%3==0) line(x+11,y,x+11,y-41f,ink,3f)
            repeat(6) { j -> box(x+9,y+8+14*j,5f,7f,gold) }
        }
        // The strap and the camera swing from the same fixed attachment.
        rotate(7f*sin(a*2),Offset(200f,22f)) {
            for (x in listOf(82f,318f)) {
                line(200f,8f,x,178f,ink,10f)
                line(200f,8f,x,178f,paper,2f)
            }
            box(87f,128f,44f,24f,ink,4f)
            box(270f,132f+5*snap,34f,18f,paper,3f)
            print(prism,ink,paper,3f)
            box(66f,143f,268f,143f,paper,14f)
            box(70f,147f,260f,135f,ink,11f)
            box(71f,150f,258f,27f,paper,7f)
            box(81f,185f,44f,86f,blue,8f)
            repeat(5) { i -> line(88f,196f+15*i,117f,196f+15*i,ink,3f) }
            box(274f,156f,42f,14f,ink,3f)
            drawCircle(vermilion,7f,Offset(298f,198f))
            drawCircle(ink,83f,lens)
            drawCircle(paper,77f,lens,style=Stroke(4f))
            repeat(36) { i ->
                rotate(10f*i+18f*sin(a),lens) { line(200f,141f,200f,147f,paper,2f) }
            }
            drawCircle(blue,59f,lens)
            drawCircle(ink,48f,lens)
            clipPath(aperture) {
                translate(lens.x,lens.y) {
                    repeat(6) { i ->
                        rotate(60f*i+26f*snap,Offset.Zero) {
                            translate(0f,-34f+36f*snap) { print(blade,blue,ink,2f) }
                        }
                    }
                }
            }
            drawCircle(paper,7f,Offset(184f,195f))
            drawCircle(paper,3f,Offset(173f,206f))
            glow(200f,212f,108f,paper,snap)
            glow(295f,163f,140f,paper,snap)
            scale(1f,.1f,Offset(295f,163f)) { glow(295f,163f,166f,paper,snap) }
        }
    }
}

internal class VoltageMotion : EngravedScene(125574) {
    private val cobalt = Color(0xff133a76)
    private val ice = Color(0xff63ecff)
    private val red = Color(0xffd92a40)
    private val web = silk(12,6,27f)
    private val bolt = Path()
    private val tower = polygon(-32,298,-23,68,-13,53,-8,68,8,68,13,53,23,68,32,298)
    private val span = Path().apply {
        moveTo(-54f,240f)
        quadraticTo(49f,197f,95f,88f)
        quadraticTo(200f,264f,305f,88f)
        quadraticTo(351f,197f,454f,240f)
    }

    override fun DrawScope.illustrate(t: Float) {
        val a = tau*t
        val energy = wave(a*3)
        drawRect(ink,size=field)
        glow(200f,175f,212f,cobalt,1f)
        drawCircle(red,79f,Offset(200f,189f))
        translate(200f,188f) {
            rotate(4f*sin(a),Offset.Zero) {
                drawPath(web,ice,alpha=.5f,style=Stroke(1.6f))
            }
        }
        for (x in listOf(95f,305f)) {
            translate(x,0f) {
                print(tower,ink,ice,2f)
                for (side in listOf(-1,1)) {
                    val p = side*10f
                    line(p,105f,p,226f,cobalt,11f)
                    line(p,105f,p,226f,ice,1.2f)
                }
                box(-23f,81f,46f,9f,red)
                box(-26f,236f,52f,9f,red)
                glow(0f,77f,48f,ice,.26f+.65f*energy)
            }
        }
        drawPath(span,ink,style=Stroke(8f))
        drawPath(span,ice,style=Stroke(2f))
        for (i in 1..11) {
            val u = i/12f
            val x = 95f+210f*u
            line(x,88f+352f*u*(1-u),x,266f,ink,3f)
        }
        box(0f,267f,400f,133f,ink)
        box(0f,269f,400f,6f,red)
        repeat(24) { i ->
            val x = (i*57f+t*800f)%400f
            line(x,263f,x+8f,263f,paper,3f)
            line(11f*i+75f,296f+i%6*11f,11f*i+91f,296f+i%6*11f,cobalt,4f)
        }
        // An arc sweeps from tower to tower and releases a charge into the water.
        val x = 95f+210f*wave(a*2)
        val y = 93f+81f*sin(a*2).pow(2)
        for (branch in 0..2) {
            val end = when (branch) {
                0 -> Offset(95f,78f)
                1 -> Offset(305f,78f)
                else -> Offset(200f+51f*sin(a*3),315f)
            }
            bolt.reset()
            bolt.moveTo(x,y)
            for (i in 1..17) {
                val u = i/17f
                val d = sin(u*tau/2)
                bolt.lineTo(x+(end.x-x)*u+17f*d*sin(i*17f+a*9),
                    y+(end.y-y)*u+20f*d*cos(i*9f+a*13))
            }
            val strength = if (branch==2) energy else .45f+.55f*energy
            drawPath(bolt,ice,alpha=.26f*strength,style=Stroke(10f,join=StrokeJoin.Round))
            drawPath(bolt,paper,alpha=strength,style=Stroke(2.7f))
        }
        glow(x,y,65f,ice,.82f)
        drawCircle(paper,5f,Offset(x,y))
    }
}

internal class HalftoneMotion : EngravedScene(573436) {
    private val magenta = Color(0xffff2364)
    private val cyan = Color(0xff27f1ea)
    private val purple = Color(0xff51268d)
    private val web = silk(10,5,18f)
    private val portal = polygon(0,-100, 87,-50, 87,50, 0,100, -87,50, -87,-50)
    private val shoulder = polygon(-46,-59,-23,-89,23,-89,46,-59)
    private val label = Path().apply { addRect(Rect(-42f,-51f,42f,59f)) }
    private val dots = Path().apply {
        for (x in 0..400 step 12) for (y in 0..400 step 12) {
            addOval(Rect(Offset(x.toFloat(),y.toFloat()),1f+2f*wave(x*.016f)))
        }
    }

    override fun DrawScope.illustrate(t: Float) {
        val a = tau*t
        val spray = ramp((wave(a*2)-.36f)*3f)
        drawRect(purple,size=field)
        drawPath(dots,ink,alpha=.56f)
        translate(241f,143f) {
            repeat(5) { i ->
                val u = (i*.2f+2*t)%1f
                val radius = .19f+u*1.65f
                rotate(27f*u,Offset.Zero) {
                    scale(radius,radius,Offset.Zero) {
                        drawPath(portal,if (i%2==0) cyan else magenta,
                            alpha=sin(u*tau/2).coerceIn(0f,1f),style=Stroke(5f))
                    }
                }
            }
        }
        repeat(2) { side ->
            rotate(180f*side-11f,Offset(200f,200f)) {
                repeat(11) { i ->
                    val x = i*40f-15
                    val y = 288f+43f*sin(i*7f+a)
                    box(x+6,y-4,42f,210f,if (side==0) cyan else magenta)
                    box(x,y,42f,210f,ink)
                    repeat(4) { j -> box(x+9,y+9+15*j,7f,6f,magenta) }
                }
            }
        }
        translate(159f,233f+9f*sin(a*2)) {
            rotate(21f+6f*sin(a*3),Offset.Zero) {
                box(-18f,-117f+5f*spray,36f,36f,paper,6f)
                box(7f,-109f+5f*spray,10f,12f,ink,4f)
                print(shoulder,cyan,ink,5f)
                box(-49f,-63f,98f,146f,ink,8f)
                box(-43f,-55f,86f,118f,magenta,4f)
                clipPath(label) {
                    translate(-6f,4f) { drawPath(web,ink,style=Stroke(2f)) }
                }
                box(-48f,71f,96f,9f,cyan,4f)
                repeat(100) { i ->
                    val u = (t*6+i*.618034f)%1f
                    val spread = sin(i*123f)*.53f
                    val dx = u*174f
                    drawCircle(if (i%3==0) cyan else magenta,1.3f+u*4f,
                        Offset(19f+dx*cos(spread),-103f+5f*spray+dx*sin(spread)-dx*.51f),
                        alpha=spray*(1f-u))
                }
            }
        }
    }
}

internal class StaplerMotion : EngravedScene(2316) {
    private val jelly = Color(0xffeeb31f)
    private val gleam = Color(0xfffff092)
    private val blue = Color(0xff47697b)
    private val mold = Path().apply {
        moveTo(51f,271f)
        lineTo(82f,156f)
        cubicTo(90f,129f,119f,129f,144f,121f)
        cubicTo(179f,112f,221f,112f,256f,121f)
        cubicTo(281f,129f,310f,129f,318f,156f)
        lineTo(349f,271f)
        cubicTo(352f,314f,48f,314f,51f,271f)
    }
    private val lever = polygon(113,188, 129,170, 274,170, 289,184, 286,205, 118,205)
    private val base = polygon(111,243, 117,232, 284,232, 291,246, 290,251, 111,251)

    override fun DrawScope.illustrate(t: Float) {
        val a = tau*t
        drawRect(blue,size=field)
        repeat(10) { i ->
            val y = i*22f
            box(0f,y,400f,15f,paper)
            box(0f,y+14f,400f,5f,ink)
        }
        line(124f,0f,124f,214f,ink,3f)
        line(279f,0f,279f,214f,ink,3f)
        box(0f,208f,400f,192f,Color(0xff86412b))
        repeat(10) { i -> line(22f,229f+16*i,391f,229f+16*i,Color(0xff6b3123),2f) }
        oval(200f,304f,178f,48f,ink)
        oval(200f,293f,178f,47f,paper)
        oval(200f,286f,151f,36f,blue)
        // Alternate two damped shakes. The bottom stays planted on the plate.
        val cycle = (t*2f)%1f
        val wobble = sin(5f*tau*cycle)*exp(-3.9f*cycle)*.16f*ramp(cycle*32f)
        val pivot = Offset(200f,292f)
        val shear = Matrix().apply {
            this[1,0] = wobble
            this[3,0] = -292f*wobble
        }
        withTransform({ transform(shear) }) {
            scale(1f+wobble*.4f,1f-wobble*.4f,pivot) {
                print(mold,jelly,ink,4f)
                oval(200f,143f,106f,23f,gleam)
                oval(200f,142f,82f,15f,jelly)
                clipPath(mold) {
                    repeat(39) { i ->
                        val y = 308f-(t*180f+i*87f)%180f
                        drawCircle(gleam,1.5f+i%3,Offset(77f+244f*wave(i*19f+a),y),alpha=.8f)
                    }
                }
                translate(0f,3f*sin(a*2)) {
                    rotate(-9f+wobble*18f,Offset(200f,213f)) {
                        drawPath(base,ink)
                        box(121f,194f,32f,42f,ink,5f)
                        box(138f,197f,145f,18f,ink)
                        box(147f,205f,127f,6f,paper)
                        print(lever,Color(0xffab3120),ink,5f)
                        line(140f,177f,267f,177f,paper,2f)
                        drawCircle(paper,8f,Offset(136f,197f))
                        drawCircle(ink,5f,Offset(136f,197f))
                    }
                }
                drawPath(mold,jelly,alpha=.18f)
                line(102f,168f,80f,257f,gleam,9f)
                line(291f,159f,303f,204f,gleam,5f)
                oval(201f,281f,109f,8f,Color(0xffcb7312))
            }
        }
    }
}

internal class CounterMotion : EngravedScene(136315) {
    private val navy = Color(0xff122e50)
    private val tile = Color(0xff32668b)
    private val crust = Color(0xffee9d43)
    private val beef = Color(0xff893920)
    private val relish = Color(0xff83aa58)
    private val bun = Path().apply {
        moveTo(-119f,-12f)
        cubicTo(-121f,-78f,112f,-92f,119f,-12f)
        close()
    }
    private val slices = List(3) { i ->
        Path().apply {
            moveTo(-115f,0f)
            for (x in -115..115 step 10) lineTo(x.toFloat(),6f*sin(x*.14f+i))
            lineTo(116f,13f)
            for (x in 115 downTo -115 step 10) lineTo(x.toFloat(),15f+6f*sin(x*.22f+i))
            close()
        }
    }
    private val steam = Path()
    override fun DrawScope.illustrate(t: Float) {
        val a = tau*t
        drawRect(navy,size=field)
        repeat(8) { i ->
            for (j in -1..6) box(72f*j+i%2*36,36f*i,69f,33f,tile,3f)
        }
        box(0f,264f,400f,136f,ink)
        val ring = sin(10f*a)*wave(a*2).pow(3)
        translate(199f,135f) {
            box(-66f,-4f,132f,13f,ink,6f)
            rotate(12f*ring,Offset.Zero) {
                box(-4f,-67f+6f*ring,8f,18f,paper)
                box(-15f,-70f+6f*ring,30f,7f,paper,3f)
                drawArc(paper,180f,180f,true,Offset(-56f,-56f),Size(112f,104f))
                drawArc(navy,201f,53f,false,Offset(-44f,-47f),Size(88f,80f),style=Stroke(5f))
                box(-61f,-9f,122f,6f,paper,3f)
            }
            for (side in listOf(-1,1)) for (j in 0..2) {
                val p = Offset(side*74f,-32f)
                val ray = Offset(side*28f,20f*j-20f)
                drawLine(crust,p+ray*.24f,p+ray*(.64f+.42f*abs(ring)),4f,StrokeCap.Round)
            }
        }
        oval(200f,309f,154f,33f,paper)
        oval(200f,304f,139f,22f,navy)
        oval(200f,307f,112f,12f,ink)
        translate(200f,250f) {
            rotate(-3f,Offset.Zero) {
                box(-114f,21f,228f,38f,crust,19f)
                for (i in 2 downTo 0) translate(0f,i*13f-4f) {
                    print(slices[i],beef,ink,3f)
                }
                repeat(13) { i ->
                    val x = -98f+16*i
                    drawCircle(if (i%3==0) Color(0xffe64420) else relish,9f,Offset(x,-7f+4f*cos(i*3f)))
                }
                print(bun,crust,ink,4f)
                repeat(3) { i ->
                    val x = -58f+i*55
                    line(x,-47f,x-19f,-26f,paper,6f)
                }
                line(-110f,-17f,110f,-17f,paper,4f)
            }
        }
        repeat(4) { i ->
            val u = (t*3+i*.25f)%1f
            val x = 107f+i*60
            val y = 208f-96f*u
            val dx = sin(a*3+i)*19f
            steam.reset()
            steam.moveTo(x,y)
            steam.cubicTo(x+dx,y-18f,x-dx,y-30f,x,y-47f)
            drawPath(steam,paper,alpha=.72f*sin(u*tau/2).coerceIn(0f,1f),style=Stroke(4f))
        }
    }
}
