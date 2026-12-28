package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class WolfMotion(private val source: ImageBitmap) : LivingScene {
    private val chain = polygon(120,0,143,0,158,22,159,30,177,48,190,59,214,59,
        230,48,237,31,251,21,259,0,285,0,278,18,265,29,264,39,252,56,
        244,58,234,75,221,84,182,84,166,73,161,66,151,56,145,37,133,31)
    private val wolf = polygon(187,59,217,59,217,95,225,104,225,116,245,96,
        267,137,278,132,275,160,283,174,329,203,319,220,303,235,292,239,
        277,237,256,240,247,249,240,270,236,260,226,278,221,307,216,298,
        199,360,192,348,183,327,178,332,166,305,161,309,153,289,134,311,
        128,289,119,293,120,263,96,272,105,244,117,217,99,220,125,182,
        120,180,134,160,134,138,129,129,145,126,153,100,181,120,180,106,188,95)
    private val plate = ImageBitmap(400,400).also { result ->
        val canvas = Canvas(result)
        val paint = Paint()
        canvas.drawImage(source,Offset.Zero,paint)
        canvas.clipPath(Path.combine(PathOperation.Union,chain,wolf))
        paint.shader = LinearGradientShader(Offset.Zero,Offset(0f,365f),
            listOf(Color(0xff29557c),Color(0xff38658b),Color(0xff527da0),
                Color(0xffb8cde0),Color(0xff739cbc),Color(0xff5985ab)),
            listOf(0f,.22f,.36f,.51f,.71f,1f))
        canvas.drawRect(Rect(0f,0f,400f,400f),paint)
        canvas.drawImage(printGrain(),Offset.Zero,Paint())
    }

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val a = phase*tau
        val alarm = wave(a).pow(9)
        val tremor = alarm*(sin(64*a)+.6f*sin(91*a))
        val shift = 3*sin(3*a)+1.6f*tremor
        drawImage(plate)
        fun snow(front: Boolean) {
            repeat(if (front) 39 else 116) { i ->
                val y = ((phase*(if (front) 3 else 1+i%2)+i*.618034f)%1)*414-7
                val x = (i*137f+48*sin(a+i)+y*.19f+440)%440-20
                drawCircle(Color(0xfffff6e7),if(front) 1.5f else .85f,
                    Offset(x,y),alpha=.23f+.51f*wave(a*4+i))
            }
        }
        for (i in 0..4) {
            val p = Offset((phase*640+i*128)%640-120,274f+33*sin(a+i))
            scale(1f,.27f,p) { glow(p.x,p.y,109f,Color.White,.13f) }
        }
        snow(false)
        // Keep both upper links fixed while the clasp follows the pendant.
        withTransform({ transform(Matrix().apply { this[1,0] = shift/72f }) }) {
            clipPath(chain) { drawImage(source) }
        }
        translate(shift,0f) {
            rotate(-1.75f*sin(3*a-.42f)+.8f*tremor,Offset(202f,74f)) {
                clipPath(wolf) { drawImage(source) }
                val flare = alarm*(.74f+.26f*wave(31*a))
                glow(252f,180f,23f,Color(0xffff3515),flare)
                glow(252f,180f,6f,Color(0xffff9d37),flare)
                drawCircle(Color.White,1.65f,Offset(252f,180f),alpha=flare)
            }
        }
        snow(true)
    }
}
