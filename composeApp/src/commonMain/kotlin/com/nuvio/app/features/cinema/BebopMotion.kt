package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.*

internal class BebopMotion(private val source: ImageBitmap) : LivingScene {
    private val craft = polygon(
        3,300,112,265,118,226,122,226,122,238,126,234,139,253,142,253,
        149,245,174,234,114,215,79,214,79,210,122,201,138,157,177,151,
        166,196,171,198,166,201,165,208,199,216,205,213,216,199,229,192,
        244,190,279,198,284,193,328,183,343,184,332,127,336,128,
        372,162,379,199,393,201,399,210,399,223,382,230,358,237,349,235,
        347,244,335,249,325,260,311,258,305,253,275,248,345,277,354,253,
        374,249,372,296,345,346,305,380,330,312,316,317,316,313,332,302,
        235,259,205,265,205,277,223,277,223,286,211,291,202,297,190,299,
        182,292,178,281,3,303
    )
    private val probe = polygon(202,281,249,272,250,276,203,285)
    private val horizon = polygon(0,0,400,0,400,145,358,145,332,126,329,147,
        177,147,131,154,118,198,0,201)
    private val planet = Path().apply { addOval(Rect(62f,5f,281f,225f)) }
    private val lower = polygon(118,198,131,154,177,147,290,147,290,235,118,235)
    private val ice = Color(0xFFBFEAFF)
    private val engine = Color(0xFFFFA671)
    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val a = phase*tau
        // Mirror the bottom margin into a continuous field beneath the rings.
        for (row in 0..3) {
            val y = 312 - row*88
            val tile = IntSize(300,88)
            scale(1f, if (row%2 == 0) 1f else -1f,Offset(0f,y+44f)) {
                drawImage(source,IntOffset(0,312),tile,IntOffset(0,y),tile)
                scale(-1f,1f,Offset(300f,0f)) {
                    drawImage(source,IntOffset(0,312),tile,IntOffset(0,y),tile)
                }
            }
        }
        clipPath(horizon) { drawImage(source) }
        clipPath(planet) {
            clipPath(lower) {
                // Continue the blue cloud bands along their printed slope.
                drawRect(Brush.linearGradient(
                    listOf(Color(0xffa28d87), Color(0xff6e7390), Color(0xff323f65)),
                    Offset(190f,125f), Offset(217f,218f)),size=Size(400f,400f))
                for (i in 0..32) {
                    val y = 171f + i*2.8f
                    drawLine(if (i%3 == 0) Color(0x45ffd297) else Color(0x47172749),
                        Offset(101f,y),Offset(289f,y-66f),1f+sin(i*1.8f))
                }
                clipRect(178f,147f,281f,189f) { drawImage(source) }
                drawRect(Brush.verticalGradient(listOf(Color.Transparent,Color(0xB5122845)),160f,225f))
            }
        }
        for (i in 0..32) {
            val x = (i*127f+phase*400)%400
            val y = 228f+i*73%170
            val k = wave(3*a+i*9f)
            drawLine(ice,Offset(x,y),Offset(x+1+k*4,y-1),.85f,
                alpha = k*.8f*ramp(min(x,400-x)/20f))
        }
        glow(359f,110f,13f,ice,.65f*wave(a*3))
        val pivot = Offset(222f,234f)
        translate(-9*sin(a),-9*sin(2*a)) {
            rotate(5*sin(a)+2*sin(2*a),pivot) {
                scale(1f-.12f*wave(a),1f-.12f*wave(a),pivot) {
                    val thrust = .35f+.45f*wave(2*a)+.16f*wave(17*a)
                    scale(2.6f,.46f,Offset(396f,215f)) {
                        glow(396f,215f,29f,engine,thrust)
                    }
                    clipPath(craft) { drawImage(source) }
                    clipPath(probe) { drawImage(source) }
                    glow(395f,214f,13f,engine,thrust)
                    glow(228f,201f,8f,ice,.8f*wave(2*a).pow(8))
                }
            }
        }
    }
}

