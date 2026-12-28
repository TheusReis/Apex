package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class HatchMotion : LivingScene {
    private val surface = PrintSurface()
    private val ink = Color(0xff071f26)
    private val pine = Color(0xff104039)
    private val jade = Color(0xff217060)
    private val moss = Color(0xff8eaf57)
    private val brass = Color(0xffecad54)
    private val glow = Color(0xfffff8c9)
    private val iron = Color(0xff39555a)
    private val edge = Color(0xff94aaa0)
    private val leaf = Path().apply {
        moveTo(0f, 0f)
        cubicTo(8f, -20f, 49f, -45f, 100f, -22f)
        cubicTo(62f, -23f, 48f, 18f, 0f, 0f)
    }
    private val vein = Path().apply {
        moveTo(0f, 0f)
        quadraticBezierTo(46f, -30f, 94f, -23f)
    }
    private val grain = List(2) { layer ->
        val rng = kotlin.random.Random(174 + layer)
        List(4500) { Offset(rng.nextFloat()*400f, rng.nextFloat()*400f) }
    }

    private fun DrawScope.frond(x: Float, y: Float, angle: Float, length: Float, light: Color, dark: Color) {
        translate(x,y) {
            rotate(angle, Offset.Zero) {
                scale(length/100f, length/100f, Offset.Zero) {
                    drawPath(leaf, dark)
                    drawPath(vein, light, style = Stroke(1.6f))
                    for (i in 1..7) {
                        val u = i/10f
                        val p = Offset(92f*u+2f*u*u, -60f*u+37f*u*u)
                        drawLine(light,p,p+Offset(13f, -9f+6f*u),1.1f)
                        drawLine(ink.copy(alpha=.55f),p,p+Offset(13f, 10f-7f*u),1.8f)
                    }
                }
            }
        }
    }

    private fun DrawScope.disc(c: Color, x: Float, y: Float, r: Float, h: Float) =
        drawOval(c, Offset(x-r,y-h), Size(2*r,2*h))

    private fun DrawScope.lid(t: Float) {
        drawCircle(ink, 108f, Offset.Zero)
        drawCircle(edge, 104f, Offset.Zero)
        drawCircle(iron, 99f, Offset.Zero)
        drawCircle(ink, 84f, Offset.Zero)
        drawCircle(pine, 79f, Offset.Zero)
        repeat(16) { i ->
            rotate(i*22.5f, Offset.Zero) {
                val p = Offset(92f,0f)
                drawCircle(ink,4.6f,p)
                drawCircle(if (i%3==0) brass else edge,2.7f,p-Offset(1f,1f))
                if (i%2==0) {
                    drawLine(ink, Offset.Zero, Offset(79f,0f),14f)
                    drawLine(iron, Offset.Zero, Offset(79f,0f),9f)
                    drawLine(edge, Offset(49f,-4f), Offset(78f,-4f),1.5f)
                }
            }
        }
        rotate(90f*wave(t),Offset.Zero) {
            repeat(5) { i ->
                rotate(i*72f,Offset.Zero) {
                    drawLine(ink,Offset.Zero,Offset(43f,0f),12f)
                    drawLine(brass,Offset.Zero,Offset(43f,0f),6f)
                }
            }
            drawCircle(ink,43f,Offset.Zero,style=Stroke(15f))
            drawCircle(Color(0xffc25a32),43f,Offset.Zero,style=Stroke(9f))
            drawArc(brass,195f,150f,false,Offset(-45f,-45f),Size(90f,90f),style=Stroke(3f))
            drawCircle(ink,15f,Offset.Zero)
            drawCircle(brass,10f,Offset.Zero)
            drawCircle(iron,6f,Offset.Zero)
        }
    }

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val t = tau*(phase%1f)
        val open = .24f + .76f*wave(t+1.2f)
        drawRect(ink)
        drawCircle(Brush.radialGradient(listOf(moss,jade,pine,ink),Offset(211f,152f),210f),210f,Offset(211f,152f))
        for (i in 0..16) {
            val x = i*26f
            val foot = Offset(x, 175f+28f*sin(i*8f))
            val top = Offset(x+45f*cos(i*3f),-20f)
            val color = if (i%3==0) ink else pine
            drawLine(color,foot,top,5f+i%4*4f)
            drawLine(color,foot+(top-foot)*.52f,top+Offset(51f,-4f),5f)
        }
        for (i in 0..31) {
            val a = tau*i/32
            frond(200f+220f*cos(a),200f+212f*sin(a),i*11.25f+181f+12f*sin(i*4f+t),92f+i%4*14f,
                if(i%2==0) moss else jade,if(i%2==0) jade else pine)
        }

        disc(ink,200f,274f,151f,82f)
        disc(iron,200f,265f,137f,76f)
        for(i in 0..16) {
            val a = i*tau/32
            val p = Offset(200f+134f*cos(a),264f+74f*sin(a))
            drawLine(ink,p,p-Offset(0f,20f),6f)
        }
        disc(ink,200f,247f,139f,79f)
        disc(edge,200f,247f,134f,75f)
        disc(iron,200f,249f,130f,71f)
        repeat(24) { i ->
            val a = tau*i/24
            val p = Offset(200f+121f*cos(a),248f+65f*sin(a))
            drawCircle(ink,4f,p)
            drawCircle(brass,2.5f,p-Offset(0f,1f))
        }
        disc(ink,200f,247f,113f,60f)
        disc(brass,200f,247f,108f,56f)
        disc(glow,200f,247f,102f,52f)
        repeat(9) { i ->
            val x = 110f+i*20f
            val drift = (x-200f)*.7f+15f*sin(t+i)
            val beam = Path().apply {
                moveTo(x,246f)
                lineTo(x+drift,-10f)
                lineTo(x+drift+if(i%2==0) 46f else 24f,-10f)
                lineTo(x+21f,246f)
                close()
            }
            drawPath(beam,Brush.verticalGradient(listOf(Color.Transparent,if(i%2==0) brass else glow,glow),-10f,245f),alpha=open)
        }
        drawCircle(Brush.radialGradient(listOf(glow,brass.copy(alpha=.48f),Color.Transparent),Offset(208f,218f),160f),160f,Offset(208f,218f),alpha=open)
        val angle = open*1.19f
        val cx = 92f+108f*cos(angle)
        val cy = 247f-105f*sin(angle)
        // Project the horizontal hinge distance onto the ground and the vertical axis.
        val projection = Matrix().apply {
            this[0,0] = cos(angle)
            this[0,1] = -.972f*sin(angle)
            this[1,1] = .52f
        }
        translate(cx,cy) {
            withTransform({ transform(projection) }) { lid(t) }
        }
        repeat(42) { i ->
            val u = (phase*(1+i%3)+i*.618f)%1f
            val p = Offset(207f+91f*sin(i*45f)+9f*sin(t+i),251f-217f*u)
            drawCircle(glow, (.8f+i%3*.6f)*sin(u*PI.toFloat()).coerceAtLeast(0f),p,alpha=open)
        }
        for (i in 0..23) {
            val a = tau*i/24
            frond(200f+218f*cos(a),200f+217f*sin(a),i*15f+146f+4f*sin(t+i),80f+i%3*16f,
                if(i%3==0) moss else jade,if(i%3==0) pine else ink)
        }
        drawPoints(grain[0],PointMode.Points,ink.copy(alpha=.29f),1.3f)
        drawPoints(grain[1],PointMode.Points,glow.copy(alpha=.17f),1f)
    }
}
