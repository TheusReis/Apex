package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.sin

internal class RazorMotion(private val source: ImageBitmap) : LivingScene {
    private val hinge = Offset(359f,265f)
    private val blade = polygon(145,309,149,306,237,281,284,268,348,258,332,277,
        308,280,277,289,274,300,158,338,153,336,147,328,144,319)
    private val clear = polygon(142,306,183,294,221,283,288,266,348,256,
        315,296,283,302,277,310,241,318,160,354,149,351,143,343)
    private val capShadow = polygon(139,296,190,295,247,282,308,267,350,260,350,288,284,293,213,298)
    private val handle = polygon(247,363,251,354,318,292,351,255,358,251,368,252,376,260,
        373,275,351,304,302,360,278,381,263,384,251,380)
    private val sky = polygon(0,0,358,0,358,73,296,73,296,58,284,58,284,79,
        115,79,114,61,100,61,100,81,0,81)
    private val lamps = source.pigment(2f,1f,0f,-370f)
    private val gold = Color(0xffffd69b)
    private val light = ColorFilter.tint(gold)

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val a = phase * tau
        clipPath(sky) {
            scale(1f + .045f*wave(a*2),1f + .13f*wave(a*3),Offset(54f,81f)) {
                drawImage(source)
            }
            clipRect(278f,0f,358f,58f) {
                scale(1f+.08f*wave(a*3),1f+.18f*wave(a*2+1),Offset(290f,58f)) {
                    drawImage(source)
                }
            }
        }
        for (i in 0..5) {
            val x = if (i == 5) 37f else 201f + 32*i
            val y = if (i == 5) 169f else 117f
            val power = wave(a*3+i*1.8f)*(.77f+.2f*sin(a*19+i))
            clipRect(x-14,y-7,x+14,y+7) { drawImage(lamps,alpha=power,colorFilter=light) }
            glow(x,y,22f,gold,.34f*power)
        }

        // Continue the mortar courses and pavement from the unobstructed left side.
        clipPath(clear) {
            drawImage(source,Offset(144f,0f))
            clipRect(143f,255f,400f,318f) {
                scale(2f,1f,Offset.Zero) { drawImage(source,Offset(56f,0f)) }
            }
            clipPath(capShadow) { drawPath(capShadow,Color(0xff211e1c),alpha=.87f) }
        }
        rotate(-13f*wave(2*a),hinge) {
            translate(2f,12f) { drawPath(blade,Color(0xff170f0e),alpha=.79f) }
            clipPath(blade) {
                drawImage(source)
                val x = 117f+260f*wave(a*2+.56f)
                drawRect(Brush.linearGradient(listOf(Color.Transparent,Color(0xbbfff6e0),Color.Transparent),
                    Offset(x-16,300f),Offset(x+16,311f)),size=androidx.compose.ui.geometry.Size(400f,400f))
            }
        }
        clipPath(handle) { drawImage(source) }
    }
}
