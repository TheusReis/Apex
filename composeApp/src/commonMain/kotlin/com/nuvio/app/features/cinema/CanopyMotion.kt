package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.cos
import kotlin.math.sin

internal class CanopyMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val shell = Path().apply {
        moveTo(94f, 80f)
        quadraticBezierTo(96f, 48f, 144f, 34f)
        lineTo(149f, 42f)
        quadraticBezierTo(201f, 31f, 256f, 42f)
        lineTo(261f, 34f)
        quadraticBezierTo(331f, 57f, 301f, 111f)
        lineTo(288f, 160f)
        quadraticBezierTo(314f, 198f, 281f, 212f)
        lineTo(283f, 265f)
        lineTo(236f, 309f)
        lineTo(222f, 302f)
        lineTo(187f, 302f)
        lineTo(174f, 309f)
        lineTo(124f, 265f)
        lineTo(125f, 213f)
        quadraticBezierTo(97f, 198f, 118f, 161f)
        lineTo(97f, 103f)
        close()
    }
    private val jungle = ImageBitmap(400, 400).also {
        val canvas = Canvas(it)
        val ink = Paint()
        val rng = kotlin.random.Random(133)
        ink.color = Color(0xff102d20)
        canvas.drawRect(0f,0f,400f,400f,ink)
        // Draw successive layers of foliage at native scale behind the visor.
        val blade = Path().apply {
            moveTo(0f,0f)
            quadraticBezierTo(27f,-48f,85f,-44f)
            quadraticBezierTo(37f,-31f,0f,0f)
        }
        for (layer in 0..2) {
            ink.color = listOf(Color(0xff234432),Color(0xff456530),Color(0xff839b3c))[layer]
            for (i in 0..13) {
                canvas.save()
                canvas.translate(rng.nextFloat()*340f, rng.nextFloat()*355f)
                canvas.rotate(360f*rng.nextFloat())
                repeat(5) {
                    canvas.drawPath(blade,ink)
                    canvas.rotate(30f)
                }
                canvas.restore()
            }
        }
        canvas.drawImage(printGrain(),Offset.Zero,Paint().apply { alpha=.31f })

    }

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val t = tau * (phase % 1f)
        drawImage(source)
        // Wind displacement fades to zero where the leaves meet the armour.
        fun wind(start: Int, end: Int, root: Int) {
            for (y in start until end) {
                val d = (y - root) / (end - start).toFloat()
                val dx = d * d * (3.7f * sin(3f * t + y * .018f) + 1.2f * sin(5f * t))
                clipRect(0f, y.toFloat(), 400f, y + 1f) {
                    translate(left = dx) { drawImage(source) }
                }
            }
        }
        wind(0, 33, 33)
        wind(310, 400, 310)

        val front = 188f - 245f * cos(t)
        if (front > 0f) clipPath(shell) {
            for (y in 33..309 step 3) {
                val edge = front + (y - 170) * .19f + 5f * sin(y * .22f + t * 7f)
                if (edge <= 90f) continue
                clipRect(80f, y.toFloat(), edge, y + 3f) {
                    translate(left = 4f * sin(y * .055f + t * 3f)) {
                        drawImage(jungle, alpha = .76f)
                    }
                    drawLine(Color(0xA6CAFFDA), Offset(edge - 1f, y.toFloat()),
                        Offset(edge - 1f, y + 3f), 2f)
                }
            }
        }

        val power = ((-cos(t) - .08f) * 3f).coerceIn(0f, 1f)
        if (power > 0f) {
            val aim = Offset(204f + 74f * sin(t * 2f), 141f + 54f * cos(t * 3f))
            val radius = 8f + 17f * (1f - power)
            repeat(3) { i ->
                val a = tau * (i / 3f - .25f)
                val p = aim + Offset(cos(a), sin(a)) * radius
                drawCircle(Color.Red, 7f, p, alpha = .22f * power)
                drawCircle(Color(0xFFFF2813), 3.1f, p, alpha = power)
                drawCircle(Color(0xFFFFE9CE), 1.35f, p, alpha = power)
            }
        }
    }
}

