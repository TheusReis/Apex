package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.*
import kotlin.math.*

internal class BoxingMotion(private val source: ImageBitmap) : LivingScene {
    private val belt = Path().apply {
        moveTo(26f,310f)
        lineTo(30f,229f)
        cubicTo(31f,210f,58f,218f,107f,191f)
        cubicTo(174f,145f,234f,145f,303f,191f)
        cubicTo(347f,216f,371f,208f,373f,229f)
        lineTo(376f,310f)
        cubicTo(375f,331f,328f,324f,298f,326f)
        cubicTo(226f,359f,176f,363f,102f,326f)
        cubicTo(56f,327f,26f,328f,26f,310f)
        close()
    }
    private val gold = source.pigment(1.6f,.6f,0f,-342f)
    private val light = Color(0xFFFFEDA9)
    private val floor = ImageBitmap(400,43).also {
        Canvas(it).drawImage(source,Offset(0f,-357f),Paint())
    }
    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val a = phase*tau
        val lift = ramp((wave(a)-.07f)*1.55f)
        val height = lift*(54f+3*sin(a*4))
        val recoil = sin(a*15)*wave(a*2).pow(4)
        translate(0f,263f) {
            drawRect(ShaderBrush(ImageShader(floor,TileMode.Clamp,TileMode.Mirror)),size=Size(400f,137f))
        }
        drawRect(Brush.verticalGradient(listOf(Color(0x88203550),Color.Transparent),263f,340f),
            Offset(0f,263f),Size(400f,137f))
        // The corner post and the far rope stay behind the rising leather.
        drawRect(Color(0xFF172538),Offset(23f,213f),Size(355f,50f))
        for (x in listOf(35f,369f)) {
            drawLine(Color(0xFF938C85),Offset(x,211f),Offset(x,266f),9f)
        }
        drawRect(Color(0xFFAA4039),Offset(188f,208f),Size(30f,60f))
        val rope = Path().apply {
            moveTo(0f,222f)
            quadraticTo(200f,219f+10*recoil,400f,222f)
        }
        drawPath(rope,Color(0xFF702829),style=Stroke(11f))
        translate(0f,-2f) { drawPath(rope,Color(0xFFDF5943),style=Stroke(6f)) }
        for (i in -1..1) {
            val x = 203f+124*i
            val y = if (i==0) 36f else 28f
            val power = .16f+.42f*lift+.14f*wave(5*a+i)
            rotate(i*lift*24+6*sin(2*a+i),Offset(x,y)) {
                scale(1f,3.6f,Offset(x,119f)) {
                    glow(x,119f,65f,Color(0xFF70CFFF),.45f*power)
                }
            }
            glow(x,y,44f,light,power)
        }
        scale(1f,.12f,Offset(201f,331f)) {
            glow(201f,331f,211f,Color.Black,.97f-.32f*lift)
        }
        translate(0f,-height) {
            rotate(lift*1.4f*sin(a*3),Offset(204f,256f)) {
                clipPath(belt) {
                    drawImage(source)
                    drawImage(gold,alpha=.28f*lift,colorFilter=ColorFilter.tint(light))
                    val start = Offset(600*phase-110,250f)
                    drawRect(Brush.linearGradient(listOf(Color.Transparent,light.copy(alpha=.56f),Color.Transparent),
                        start,start+Offset(54f,17f)),size=Size(400f,400f),alpha=lift)
                    glow(204f,190f,25f,light,lift*wave(a*7))
                }
            }
        }
    }
}
