package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*
import kotlin.random.Random

// Keep the engraved hilt from the print. The blade, heart and pool have separate
// geometry so no part of the old illustration remains behind the falling knife.
internal class PoolScene(private val source: ImageBitmap) : LivingScene {
    private val ink = Color(0xff10152b)
    private val cream = Color(0xffffebc7)
    private val lamp = Color(0xffffb957)
    private val foam = Color(0xffb5f0ff)
    private val grain = printGrain()
    private val sky = Brush.verticalGradient(listOf(Color(0xff13255b),Color(0xff8a8bbf)),0f,200f)
    private val deep = Brush.verticalGradient(listOf(Color(0xff063357),Color(0xff127ba0)),308f,400f)
    private val heart = Path().apply {
        moveTo(202f,174f)
        cubicTo(166f,119f,101f,149f,108f,204f)
        cubicTo(113f,242f,167f,287f,202f,317f)
        cubicTo(245f,281f,295f,238f,298f,203f)
        cubicTo(303f,146f,241f,121f,202f,174f)
        close()
    }
    private val enamel = Brush.verticalGradient(listOf(Color(0xffff8279),Color(0xffea4554),Color(0xffa7273e)),144f,326f)
    private val hilt = Path().apply {
        moveTo(188f,43f)
        cubicTo(170f,21f,195f,-1f,214f,15f)
        quadraticTo(226f,27f,214f,43f)
        lineTo(218f,106f)
        cubicTo(270f,99f,273f,137f,250f,128f)
        quadraticTo(243f,115f,220f,121f)
        lineTo(203f,136f); lineTo(184f,121f)
        quadraticTo(153f,115f,155f,129f)
        cubicTo(133f,136f,130f,99f,185f,106f)
        close()
    }
    private val blade = polygon(184,115,221,115,217,270,203,367,189,270)
    private val windows = listOf(Rect(56f,209f,115f,247f),Rect(322f,203f,374f,255f))
    private val leaves = Random(737382).run {
        List(130) { Offset(nextFloat()*400,140+nextFloat()*50) }
    }
    private val ladder = Path().apply {
        for (x in listOf(307f,331f)) {
            moveTo(x,328f); lineTo(x,299f)
            cubicTo(x+7,267f,x+19,262f,x+19,282f)
            lineTo(x+19,304f)
        }
    }

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase%1f
        val a = tau*t
        val off = ramp((t-.397f)*90)*ramp((.906f-t)*15)
        val right = 1-ramp((t-.426f)*76)*ramp((.844f-t)*26)
        val impact = ramp((t-.383f)*24)
        val release = ramp((t-.62f)*3.7f)
        val lift = ramp((t-.22f)*7)
        val dy = (-6f*lift + 37f*impact)*(1-release)
        val beat = wave(a*8).pow(14)+.48f*wave(a*8-.96f).pow(18)
        val strike = ramp((t-.41f)*75)*ramp((.55f-t)*9)
        val strength = 1+.041f*beat-.074f*strike
        drawRect(sky,size=Size(400f,400f))
        repeat(56) { i ->
            drawCircle(cream.copy(alpha=.22f+.65f*wave(i*2f+a)),.65f,Offset((i*73%400).toFloat(),(i*37%141).toFloat()))
        }
        glow(305f,76f,66f,cream,.26f)
        drawCircle(cream,23f,Offset(305f,76f))
        repeat(9) { i ->
            drawCircle(lamp.copy(alpha=.27f),1f+i%4,Offset(305+13*cos(i*4f),76+13*sin(i*3f)))
        }
        leaves.forEachIndexed { i,p ->
            drawCircle(ink,8f+i%11,p+Offset(0f,12*sin(.05f*p.x)+.8f*sin(a+i)))
        }
        drawRect(ink,Offset(0f,174f),Size(400f,134f))
        drawPath(polygon(0,197,103,167,182,194,372,156,400,161,400,195,0,207),Color(0xff334a77))
        drawLine(Color(0xff829bc6),Offset(0f,206f),Offset(400f,194f),3f)
        for (i in 0..48) {
            val x = i*8f
            drawLine(Color(0xff1b3254),Offset(x,208f-x*.03f),Offset(x,295f),4f)
        }
        val night = Color(0xff162841)
        windows.forEachIndexed { i,rect ->
            val light = if (i==0) 1-off else right
            glow(rect.center.x,rect.center.y,58f,lamp,.22f*light)
            clipRect(rect.left,rect.top,rect.right,rect.bottom) {
                drawRect(night,size=Size(400f,400f))
                drawRect(Brush.verticalGradient(listOf(lamp,cream),rect.top,rect.bottom),size=Size(400f,400f),alpha=light)
                drawLine(ink,Offset(rect.center.x,rect.top),Offset(rect.center.x,rect.bottom),3f)
            }
            drawRect(ink,rect.topLeft,rect.size,style=Stroke(3f))
        }
        // Each reflection follows the corresponding room light.
        drawRect(Color(0xff7187a7),Offset(0f,292f),Size(400f,16f))
        drawRect(deep,Offset(0f,308f),Size(400f,92f))
        repeat(96) { i ->
            val x = (i*67%400)+6*sin(a*3+i)
            val y = 311f+i*31%89
            drawLine(foam.copy(alpha=.07f+.29f*wave(a*3+i)),Offset(x,y),Offset(x+24,y),1.5f)
        }
        windows.forEachIndexed { i,rect ->
            repeat(16) { k ->
                val f = k/16f
                val y = 314+f*89
                val x = rect.center.x + (202-rect.center.x)*f*.27f + 6*sin(4*a+k)
                val edge = 6+20*wave(a*3+k*1.7f)
                val dim = if (i==0) 1-off else right
                drawLine(lamp.copy(alpha=dim*(1-f)),Offset(x-edge,y),Offset(x+edge,y),2.8f)
                drawLine(cream.copy(alpha=dim*(1-f)),Offset(x-edge,y),Offset(x,y),1.5f)
            }
        }
        drawPath(ladder,ink,style=Stroke(5f))
        drawPath(ladder,cream,style=Stroke(2.2f))
        repeat(3) { i ->
            val p = ((t-.417f-i*.04f)*3.9f).coerceIn(0f,1f)
            val r = 125*p
            if (p>0 && p<1) drawOval(foam.copy(alpha=(1-p)*.85f),Offset(203-r,350-r*.21f),
                Size(2*r,.42f*r),style=Stroke(2f-p))
        }
        scale(strength,strength,Offset(202f,218f)) {
            drawPath(heart,enamel)
            drawPath(heart,ink,style=Stroke(3.4f))
            drawArc(cream.copy(alpha=.65f),199f,47f,false,Offset(121f,158f),Size(76f,81f),style=Stroke(3f,cap=StrokeCap.Round))
            clipPath(heart) {
                withTransform({ translate(-8f,dy+4f); scale(1f,.91f,Offset.Zero) }) { drawPath(blade,ink.copy(alpha=.38f)) }
            }
        }
        // Refraction at the waterline hides the last few units of the point.
        clipRect(0f,0f,400f,350f) {
            withTransform({ translate(0f,dy+4f); scale(1f,.91f,Offset.Zero) }) {
                drawPath(blade,cream)
                drawPath(polygon(203,122,221,118,217,270,203,367),Color(0xffcfa778))
                drawPath(blade,ink,style=Stroke(2.7f))
                drawLine(ink,Offset(203f,132f),Offset(203f,275f),1.15f)
                clipPath(blade) { glow(212f,108+310*ramp((t-.27f)*6),32f,Color.White,.92f*lift*(1-impact)) }
                clipPath(hilt) { drawImage(source,Offset.Zero) }
                drawPath(hilt,ink,style=Stroke(2f))
            }
        }
        val depth = (dy+4+.91f*367-350).coerceAtLeast(0f)
        if (depth>0) {
            val wet = ramp(depth/6)
            val tip = Offset(203f+1.6f*sin(a*5),350+depth*.61f)
            val submerged = Path().apply {
                moveTo(203-depth*.16f,350f)
                lineTo(tip.x,tip.y)
                lineTo(203+depth*.16f,350f)
                close()
            }
            drawPath(submerged,Brush.verticalGradient(listOf(foam,Color(0xff0b577e)),350f,tip.y),alpha=.57f*wet)
            drawOval(foam.copy(alpha=.88f*wet),Offset(195f,349f),Size(16f,2f))
        }
        repeat(11) { i ->
            val p = ((t-.42f)*8).coerceIn(0f,1f)
            val dx = (i-5)*9f
            drawCircle(foam.copy(alpha=wave(tau*p)),1.6f,Offset(203+dx*p,350-(28+i%4*13)*4*p*(1-p)))
        }
        scale(2f/3,2f/3,Offset.Zero) { drawImage(grain,Offset.Zero) }
    }
}
