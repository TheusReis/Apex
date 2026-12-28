package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*

import kotlin.math.*

internal class PotaraMotion(private val source: ImageBitmap) : LivingScene {
    private val left = polygon(
        119,144, 109,140, 101,132, 96,120, 95,107, 98,94, 104,83,
        114,73, 127,66, 141,64, 153,66, 162,72, 168,82, 170,94,
        168,105, 162,116, 153,124, 140,130, 140,141, 145,149,
        144,157, 137,165, 142,171, 144,179, 154,183, 163,190,
        172,205, 179,212, 179,218, 184,237, 183,254, 177,270,
        168,283, 155,293, 140,299, 124,300, 108,297, 94,290,
        82,279, 74,265, 70,250, 71,233, 76,218, 77,212, 85,204,
        92,192, 102,184, 115,179, 117,171, 122,165, 116,158,
        116,149, 121,141, 122,127, 125,120, 130,116, 136,117,
        138,123, 149,118, 158,109, 162,98, 161,87, 156,78,
        147,73, 136,72, 123,76, 112,85, 105,97, 102,111, 104,124,
        110,133, 118,139
    ).apply {
        fillType = PathFillType.EvenOdd
        addPath(polygon(130,131, 134,132, 134,140, 130,140))
        addPath(polygon(122,150, 127,153, 133,153, 137,148, 137,156, 132,161, 125,159))
    }
    private val right = polygon(
        280,141, 283,136, 292,126, 296,114, 296,102, 292,90,
        285,79, 275,71, 262,66, 250,66, 242,70, 236,77, 233,87,
        235,99, 241,109, 250,116, 258,119, 260,114, 266,112,
        271,115, 274,126, 273,139, 279,147, 279,155, 273,163,
        278,169, 279,178, 290,182, 300,190, 309,204, 316,211,
        316,216, 321,235, 320,252, 314,267, 305,280, 292,290,
        278,295, 262,296, 247,293, 233,285, 222,274, 215,260,
        212,245, 214,228, 217,217, 218,211, 225,204, 232,192,
        241,184, 251,179, 253,170, 257,164, 251,156, 250,148,
        253,141, 257,138, 257,127, 245,123, 235,115, 228,104,
        225,92, 226,81, 231,70, 241,62, 252,58, 264,58, 277,62,
        289,71, 298,84, 303,99, 303,113, 299,126, 291,136
    ).apply {
        fillType = PathFillType.EvenOdd
        addPath(polygon(263,128, 267,127, 266,139, 263,138))
        addPath(polygon(256,148, 261,151, 268,150, 272,145, 272,154, 267,159, 260,157))
    }

    // Clone narrow strips of open space, keeping both planets in the original print.
    private val sky = ImageBitmap(400,400).also {
        val canvas = Canvas(it)
        val ink = Paint()
        canvas.drawImage(source, Offset.Zero, ink)
        // Fade the original sky into a continuous star field behind both earrings.
        val rng = kotlin.random.Random(258)
        for (inset in 0..42) {
            val d = inset.toFloat()
            val previous = ramp((d-1f)/42f)
            val opacity = (ramp(d/42f)-previous)/(1f-previous)
            ink.color = Color(0xFF141739).copy(alpha=opacity.coerceIn(0f,1f))
            canvas.drawRect(12f+d,12f+d,389f-d,336f-d,ink)
        }
        repeat(4500) { i ->
            val x = 12f+rng.nextFloat()*376f
            val y = 12f+rng.nextFloat()*323f
            val fade = ramp(minOf(x-12f,388f-x,y-12f,335f-y)/42f)
            val star = i%18==0
            ink.color = if (star) Color.White.copy(alpha=.73f*fade)
                else Color(0xFF938FFF).copy(alpha=.18f*fade)
            canvas.drawCircle(Offset(x,y),if (star) .45f+rng.nextFloat() else .65f,ink)
        }
    }
    private val green = Color(0xFFBAFF64)
    private val gold = Color(0xFFFFDB78)

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase % 1f * 12f
        val approach = ramp((t-2f)/3.1f)*(1-ramp((t-6.6f)/3.4f))
        val fusion = ramp((t-5.1f)/.8f)*(1-ramp((t-6.1f)/.5f))
        val pulse = sin(t*tau/3f)
        val core = Offset(197f,241f)
        drawImage(sky,Offset.Zero)
        for (i in 0..1) {
            val sign = if (i==0) -1f else 1f
            val pivot = if (i==0) Offset(127f,244f) else Offset(266f,241f)
            val span = (69.5f + 22f*sin(t*tau/6f)*(1-approach) - 14f*approach)*(1-fusion)
            val center = core + Offset(sign*span,sign*11f*pulse*(1-approach))
            translate(center.x-pivot.x,center.y-pivot.y) {
                rotate(sign*(7f*sin(t*tau/4f)*(1-approach)+10f*approach),pivot) {
                    glow(pivot.x,pivot.y,92f,green,.23f+.48f*approach)
                    clipPath(if (i==0) left else right) {
                        drawImage(source,Offset.Zero)
                        glow(pivot.x,pivot.y,63f,green,.42f*approach)
                    }
                }
            }
        }
        glow(core.x,core.y,105f,gold,approach*.55f)
        if (fusion > 0f) {
            glow(core.x,core.y,180f,green,.72f*fusion)
            glow(core.x,core.y,94f,Color.White,.65f*fusion)
            drawCircle(Color.White,28f*fusion,core,alpha=.8f*fusion)
        }
        val u = (t-5.75f)/1.55f
        if (u in 0f..1f) {
            val radius = 335f*u*(2-u)
            val alpha = 1-ramp(u)
            drawCircle(gold,radius,core,alpha,Stroke(4f))
            repeat(32) { i ->
                val angle = i*2.4f
                val ray = Offset(cos(angle),sin(angle))
                val end = core + ray*(radius*(.52f+.085f*(i%7)))
                drawLine(Color.White,end-ray*(u*29f),end,1.6f,alpha=alpha)
            }
        }
    }
}
