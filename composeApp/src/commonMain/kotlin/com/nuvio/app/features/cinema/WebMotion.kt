package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class WebMotion(private val source: ImageBitmap) : LivingScene {
    private val body = polygon(174,166,178,154,175,143,182,126,192,116,190,136,
        201,133,212,136,210,116,220,126,227,143,224,154,228,166,226,187,
        240,212,237,238,225,269,201,302,177,269,165,238,162,212,176,187)
    private val legs = listOf(
        intArrayOf(185,156,151,129,128,121,134,86,152,30,141,40,124,70,
            112,101,106,138,120,138,149,147,182,168),
        intArrayOf(181,163,117,144,85,152,90,111,113,57,101,64,82,96,
            68,127,61,159,60,186,87,174,118,165,181,177),
        intArrayOf(181,171,132,176,69,216,79,273,97,321,115,344,
            102,289,97,227,136,195,182,181),
        intArrayOf(184,176,151,193,119,220,129,282,148,341,168,377,
            175,378,158,314,146,226,171,200,188,188)
    ).flatMap { points ->
        listOf(polygon(*points), polygon(*IntArray(points.size) { i ->
            if (i % 2 == 0) 402 - points[i] else points[i]
        }))
    }
    // The red channel separates ink from paper within each articulated part.
    private val ink = source.pigment(-3.5f, 0f, 0f, 427f)
    private val hub = Offset(201f,193f)
    private val plate = ImageBitmap(400,400).also { image ->
        val canvas = Canvas(image)
        val paint = Paint()
        // Keep the entire web stationary, including the areas revealed by the legs.
        paint.color = Color(0xffe93420)
        canvas.drawRect(Rect(0f,0f,400f,400f), paint)
        canvas.drawImage(printGrain(), Offset.Zero, Paint())
        paint.color = Color(0xff462123)
        paint.strokeWidth = 2.6f
        val spokes = List(12) { i ->
            val angle = tau*i/12f
            Offset(cos(angle),sin(angle))
        }
        paint.style = PaintingStyle.Stroke
        for ((i, direction) in spokes.withIndex()) {
            canvas.drawLine(hub,hub+direction*300f,paint)
            val next = spokes[(i+1)%spokes.size]
            for (r in listOf(78f,129f,177f,226f)) {
                val start = hub+direction*r
                val end = hub+next*r
                val middle = hub+(direction+next)*(.432f*r)
                val silk = Path().apply {
                    moveTo(start.x,start.y)
                    quadraticTo(middle.x,middle.y,end.x,end.y)
                }
                canvas.drawPath(silk,paint)
            }
        }
    }

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val a = tau * (phase % 1f)
        val lunge = wave(a).pow(8)
        val stride = sin(12*a) * (.22f + .78f * wave(2*a))
        drawImage(plate)
        translate(4f*sin(2*a), 6f*sin(3*a) - 15f*lunge + 2f*abs(stride)) {
            rotate(3f*sin(a) + stride, hub) {
                legs.forEachIndexed { i, leg ->
                    val side = if (i%2 == 0) -1f else 1f
                    val row = i/2
                    val pivot = Offset(201f + 18f*side, 160f + 8f*row)
                    val step = if (row%2 == 0) stride else -stride
                    rotate(6f*step + side*lunge*(row-1.5f)*4f, pivot) {
                        clipPath(leg) { drawImage(ink) }
                    }
                }
                scale(1f, 1f + .025f*sin(4*a), hub) {
                    clipPath(body) { drawImage(ink) }
                }
            }
        }
    }
}

