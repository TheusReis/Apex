package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*
import kotlin.random.Random

private val field = Size(400f,400f)
private val snow = Color(0xfffdf1d7)
private val midnight = Color(0xff152542)
private val fire = Color(0xffff490a)
private val gold = Color(0xffffc53e)
private val rim = Color(0xff452310)

private fun DrawScope.peak(x: Float,y: Float,r: Float,base: Color,lit: Color,shade: Color) {
    translate(x,y) {
        scale(r,r,Offset.Zero) {
            drawPath(polygon(-159,132,-103,82,-88,75,-36,29,-29,30,0,0,20,19,27,20,68,64,
                80,66,152,132,152,220,-159,220),base)
            drawPath(polygon(0,0,20,19,27,20,68,64,80,66,152,132,43,98,17,68,22,90,-4,43),shade)
            drawPath(polygon(-119,99,-86,73,-36,29,-29,30,0,0,-5,27,-16,40,-10,25,-43,62,-36,48,
                -80,85,-54,53),lit)
            drawPath(polygon(0,0,20,19,27,20,68,64,42,46,31,32,39,51,14,21,16,32),lit)
            drawPath(polygon(-82,120,-37,75,-48,94,-27,79,-51,108,-48,100),shade)
            drawPath(polygon(-37,113,2,54,-7,81,-3,80,-28,109,-20,92),lit.copy(alpha=.54f))
            drawPath(polygon(14,58,58,103,26,85),base)
        }
    }
}

private fun DrawScope.grainLayer(texture: ImageBitmap) {
    scale(2f/3,2f/3,Offset.Zero) { drawImage(texture,Offset.Zero) }
}

internal class MountainRing : LivingScene {
    private val texture = printGrain()
    private val sky = Brush.verticalGradient(listOf(Color(0xff34619b),Color(0xffa0c9dd)),0f,400f)
    private val face = Brush.horizontalGradient(listOf(Color(0xff7e360b),gold,Color(0xffbc5908),
        Color(0xffffae21),snow,gold,Color(0xff8d3706)), -142f,142f)
    private val inner = Brush.horizontalGradient(listOf(rim,Color(0xff9a470d),gold,Color(0xff8d420f),rim),-130f,130f)

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val a = tau*(phase%1f)
        val heat = wave(a).pow(2)
        drawRect(sky,size=field)
        drawRect(Color(0xff294a73),Offset(0f,154f),Size(400f,246f))
        translate(5*sin(a),0f) {
            peak(68f,59f,.94f,Color(0xff648fb7),snow,Color(0xff325989))
            peak(341f,54f,1.1f,Color(0xff658bad),snow,Color(0xff305384))
        }
        peak(232+12*sin(a),12f,1.55f,Color(0xff3d6b9c),snow,Color(0xff244774))
        peak(128+16*sin(a),96f,1.48f,Color(0xff2a5080),snow,Color(0xff213e6b))
        peak(369+24*sin(a),244f,1.3f,Color(0xff5480a0),snow,Color(0xff294a73))
        peak(54+24*sin(a),282f,1.45f,Color(0xff5783a2),snow,Color(0xff214277))
        drawRect(midnight.copy(alpha=.64f*heat),size=field)
        translate(200+9*sin(a),213-39*wave(a)+4*sin(a*2)) {
            rotate(-24+28*wave(a)+5*sin(a),Offset.Zero) {
                val tilt = .46f+.22f*sin(a+.12f)
                val flatten = sin(tilt)
                val half = 22*cos(tilt)
                fun edge(radius: Float, offset: Float) = Rect(-radius,offset-radius*flatten,radius,offset+radius*flatten)
                // Orthographic projection of the band. The inner wall is visible only through the top opening.
                val outer = edge(142f,-half)
                val hole = edge(129f,-half)
                val wall = Path().apply {
                    arcTo(outer,180f,180f,true)
                    arcTo(edge(142f,half),0f,180f,false)
                    close()
                }
                val opening = Path().apply { addOval(hole) }
                clipPath(opening,ClipOp.Difference) {
                    drawPath(wall,face)
                    drawPath(wall,rim,style=Stroke(2.6f))
                    drawOval(gold,outer.topLeft,outer.size)
                }
                drawOval(snow,outer.topLeft,outer.size,style=Stroke(2.1f))
                val inside = Path().apply {
                    arcTo(hole,180f,180f,true)
                    arcTo(edge(129f,half),0f,-180f,false)
                    close()
                }
                clipPath(opening) {
                    drawPath(inside,inner)
                    drawPath(inside,rim,style=Stroke(2f))
                }
                drawPath(opening,rim,style=Stroke(1.25f))
                val front = Path().apply {
                    arcTo(outer,0f,180f,true)
                    arcTo(edge(142f,half),180f,-180f,false)
                    close()
                }
                clipPath(front) {
                    val shine = 113*sin(a-1.6f)
                    glow(shine,flatten*sqrt(142f*142-shine*shine),46f,snow,.82f)
                    // Place each stroke on the cylindrical surface, foreshortening it near the silhouette.
                    repeat(40) { i ->
                        val theta = tau*i/40+a
                        if (cos(theta) <= 0f) return@repeat
                        val opacity = heat*ramp(5*cos(theta))*ramp(2+3*sin(theta)+3*heat)
                        fun project(u: Float,v: Float): Offset {
                            val angle = theta+u/142
                            return Offset(142*sin(angle),142*flatten*cos(angle)+v*cos(tilt))
                        }
                        val at = project(0f,0f)
                        glow(at.x,at.y,25f,fire,opacity*.95f)
                        val script = Path().apply {
                            fun line(u: Float,v: Float) { val q = project(u,v); lineTo(q.x,q.y) }
                            fun move(u: Float,v: Float) { val q=project(u,v); moveTo(q.x,q.y) }
                            fun arc(u: Float,v: Float,x: Float,y: Float) {
                                val q=project(u,v); val end=project(x,y)
                                quadraticTo(q.x,q.y,end.x,end.y)
                            }
                            move(-10f,2f)
                            when ((i*7+i/3)%5) {
                                0 -> { arc(5f,-12f,1f,5f); arc(-5f,10f,-3f,1f); line(5f,-11f) }
                                1 -> { arc(6f,4f,4f,-8f); arc(-5f,-3f,0f,5f); arc(2f,9f,8f,3f) }
                                2 -> { arc(-1f,-9f,0f,0f); arc(3f,10f,8f,-1f); move(-1f,-8f); line(-5f,10f) }
                                3 -> { arc(8f,-11f,4f,3f); arc(1f,7f,-3f,3f); arc(7f,6f,4f,12f) }
                                else -> { line(1f,-4f); arc(-8f,11f,6f,2f); line(9f,-5f) }
                            }
                        }
                        drawPath(script,snow.copy(alpha=opacity),style=Stroke(1.65f,cap=StrokeCap.Round))
                        if (i%3!=0) drawCircle(snow.copy(alpha=opacity),1.25f,project(-4f,-9f))
                    }
                }
                drawPath(front,rim,style=Stroke(1.2f))
            }
        }
        grainLayer(texture)
    }
}

internal class FourStars : LivingScene {
    private val texture = printGrain()
    private val sky = Brush.verticalGradient(listOf(Color(0xff348fa1),Color(0xffa8decd)),0f,195f)
    private val meadow = Brush.verticalGradient(listOf(Color(0xff73a040),Color(0xffd8d95d),Color(0xff7fa239)),190f,400f)
    private val glass = Brush.radialGradient(listOf(Color(0xffffd555),Color(0xffffa00b),
        Color(0xffee6506),Color(0xffffb51c)),Offset(-16f,-12f),136f)
    private val blades = Random(4).let { rng ->
        List(410) { Offset(rng.nextFloat()*400,214+rng.nextFloat()*190) }.sortedBy { it.y }
    }
    private val star = Path().apply {
        repeat(10) { i ->
            val a = tau*i/10
            val r = if (i%2==0) 23f else 10f
            if (i==0) moveTo(0f,-r) else lineTo(sin(a)*r,-cos(a)*r)
        }
        close()
    }

    override fun paint(scope: DrawScope,phase: Float) = with(scope) {
        val t = phase%1
        val a = tau*t
        val rise = wave(a)
        val pulse = rise.pow(5)
        val x = 200+11*sin(a*2)*rise
        val y = 230-88*rise+5*sin(3*a)*rise
        drawRect(sky,size=field)
        repeat(5) { i ->
            val cx = (i*137+600*(1-t))%600-100
            val cy = 35f+i*47%90
            drawOval(snow,Offset(cx-79,cy),Size(158f,4f))
            repeat(9) { k ->
                val r = 8+wave(k*9f+i)*13
                drawCircle(snow,r,Offset(cx+k*11-44,cy-r*.3f))
            }
        }
        val hill = Color(0xff407d66)
        peak(70f,68f,1.2f,hill,Color(0xffb7ca55),Color(0xff225863))
        peak(330f,86f,1.2f,hill,Color(0xff94bc60),Color(0xff215561))
        drawRect(meadow,Offset(0f,190f),Size(400f,210f))
        drawPath(polygon(0,141,118,175,315,202,400,232,0,247),Color(0xff95b446))
        drawPath(polygon(400,138,274,178,0,231,0,244,400,212),Color(0xffbaca55))
        drawRect(midnight.copy(alpha=.42f*pulse),size=field)
        val radius = 96-31*rise
        val ground = Offset(x,338f)
        scale(1f,.21f,ground) { glow(x,338f,radius*1.43f,midnight,.98f-.51f*rise) }
        repeat(3) { i ->
            val p = (t*3+i/3f)%1
            val r = p*211
            drawOval(snow.copy(alpha=.62f*rise*wave(tau*p)),Offset(x-r,338-.2f*r),Size(2*r,.4f*r),style=Stroke(1.7f))
        }
        fun grass(front: Boolean) {
            blades.forEachIndexed { i,b ->
                if ((b.y>340)!=front) return@forEachIndexed
                val dx = b.x-x
                val distance = hypot(dx,b.y-338)
                val push = rise*ramp(1-distance/200)*(.8f+.2f*sin(distance*.09f-a*3))
                val len = (b.y-167)*(.04f+.055f*wave(i*7f))
                val bend = .34f*sin(a*3+b.x*.06f)+(dx/18f).coerceIn(-1f,1f)*push*1.5f
                val path = Path().apply {
                    moveTo(b.x-2,b.y)
                    quadraticTo(b.x-2,b.y-len*.7f,b.x+bend*len,b.y-len*(1-push*.45f))
                    lineTo(b.x+2,b.y);close()
                    moveTo(b.x,b.y)
                    quadraticTo(b.x-4,b.y-len*.55f,b.x+(bend-.66f)*len,b.y-len*.72f)
                    lineTo(b.x-4,b.y);close()
                    moveTo(b.x+2,b.y)
                    quadraticTo(b.x+3,b.y-len*.43f,b.x+4+(bend+.56f)*len,b.y-len*.58f)
                    lineTo(b.x+5,b.y);close()
                }
                val c = when(i%3) {
                    0 -> Color(0xff28594c)
                    1 -> Color(0xff66882f)
                    else -> Color(0xfff0de65)
                }
                drawPath(path,c)
            }
        }
        grass(false)
        glow(x,y,171f,gold,.73f*pulse)
        translate(x,y) {
            val r = 109f
            drawCircle(glass,r,Offset.Zero)
            drawCircle(gold,r,Offset.Zero,style=Stroke(3f))
            drawArc(snow.copy(alpha=.73f),195f,90f,false,Offset(-106f,-106f),Size(212f,212f),style=Stroke(2f))
            // Rotate a constellation embedded inside the glass, independent of the sky reflections.
            rotate(90*rise,Offset.Zero) {
                repeat(4) { i ->
                    val u = if (i%2==0) -34f else 34f
                    val v = if (i<2) -34f else 34f
                    val yaw = .56f*sin(a)
                    translate(u*cos(yaw)+18*sin(yaw),v) {
                        scale(cos(yaw),1f,Offset.Zero) {
                            drawPath(star,Color(0xffbb251d))
                            drawPath(star,fire.copy(alpha=.72f*pulse))
                        }
                    }
                }
            }
            val reflex = Offset(-55+13*sin(a),-66-8*sin(a))
            rotate(-36+9*sin(a),reflex) {
                drawOval(snow.copy(alpha=.88f),reflex-Offset(34f,9f),Size(68f,18f))
                drawCircle(snow,.05f*r,reflex-Offset(41f,0f))
            }
            drawArc(snow.copy(alpha=.82f),21+14*rise,23f,false,Offset(-96f,-96f),Size(192f,192f),
                style=Stroke(7f,cap=StrokeCap.Round))
        }
        grass(true)
        grainLayer(texture)
    }
}

