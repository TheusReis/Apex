package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class AirlockMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val wall = Path().apply {
        moveTo(0f, 67f)
        cubicTo(98f, 20f, 366f, 111f, 361f, 238f)
        lineTo(350f, 277f)
        lineTo(329f, 304f)
        lineTo(328f, 332f)
        lineTo(291f, 316f)
        lineTo(287f, 296f)
        lineTo(235f, 281f)
        cubicTo(189f, 240f, 127f, 285f, 157f, 400f)
        lineTo(400f, 400f)
        lineTo(400f, 0f)
        lineTo(0f, 0f)
        close()
    }
    private val recess = Brush.horizontalGradient(
        listOf(Color(0xff061921), Color(0xff355459), Color(0xff081218)), 190f, 350f)
    private val alarm = Color(0xffff502f)
    private val steel = Color(0xff0f282b)

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        drawImage(source)
        val t = phase % 1f
        val open = ramp((t - .17f) / .19f) * (1f - ramp((t - .61f) / .13f))
        val pulse = wave(t * tau * 8f).pow(3) * open
        clipPath(wall) {
            clipRect(0f, 86f, 400f, 400f) {
                val split = 264f
                val travel = 99f * open
                drawRect(recess)
                for (i in 0..5) {
                    val x = 170f + 34f*i
                    drawLine(steel, Offset(x, 86f), Offset(x, 400f), 13f)
                    drawLine(alarm, Offset(x+5f, 86f), Offset(x+5f, 400f), 2f, alpha=.65f*pulse)
                }
                for (i in 0..16) {
                    val u = (t*3f + i*.618f) % 1f
                    glow(307f + i%4*12f + u*38f, 405f-u*216f, 15f+u*38f,
                        Color(0xffcee8ce), .25f * sin(PI.toFloat()*u) * open)
                }
                clipRect(right = split-travel) { drawImage(source, Offset(-travel,0f)) }
                clipRect(left = split+travel) { drawImage(source, Offset(travel,0f)) }
                for (side in listOf(-1,1)) {
                    val x = split + side*travel
                    drawRect(steel, Offset(x-3f,86f), Size(6f,314f), alpha=open)
                    drawLine(alarm,Offset(x,86f),Offset(x,400f),2f,alpha=pulse)
                }
            }
        }
        glow(233f, 55f, 209f, alarm, .53f*pulse)
        glow(339f, 310f, 95f, alarm, .49f*pulse)
    }
}
