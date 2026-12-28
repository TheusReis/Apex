package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.sin

internal class BadgeMotion(private val source: ImageBitmap) : LivingScene {
    private val artPivot = Offset(200f, 214f)
    private val tips = listOf(
        Offset(200f, 58f), Offset(339f, 136f), Offset(339f, 295f),
        Offset(200f, 364f), Offset(63f, 295f), Offset(63f, 136f)
    )
    private val badge = tips.fold(
        polygon(191,70, 209,70, 245,135, 330,134, 332,149, 290,214,
            332,281, 329,296, 246,293, 210,351, 190,351, 154,293,
            72,296, 69,281, 110,214, 69,149, 73,134, 155,135)
    ) { shape, p ->
        Path.combine(PathOperation.Union, shape, Path().apply {
            addOval(Rect(p.x - 16.6f, p.y - 17.4f, p.x + 16.6f, p.y + 17.4f))
        })
    }

    // Sample uninterrupted sky from the left margin and keep its printed grain.
    private val sky = ImageBitmap(400, 400).also { bitmap ->
        val canvas = Canvas(bitmap)
        val paint = Paint()
        val tile = IntSize(68, 68)
        for (y in 0 until 400 step 68) {
            for (x in 0 until 400 step 68) {
                canvas.drawImageRect(source, IntOffset(1, 167), tile, IntOffset(x, y), tile, paint)
            }
        }
    }
    private val clouds = source.pigment(3.4f, 0f, 0f, -410f)
    private val light = Color(0xFFFFF3C8)
    private val printSize = IntSize(400, 400)

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase % 1f
        val angle = tau * t
        clipRect(0f, 0f, 400f, 400f) {
            drawImage(sky, srcSize = printSize, dstSize = printSize)
            // Two copies per row repeat at one half-width, so each row can
            // drift a different integer number of spacings per loop.
            for (row in 0..4) {
                val x = (200f * (t * (2 + row % 2) + row * .61f)) % 200f
                val y = 4f + row * 81f + 3f * sin(angle + row)
                for (i in -1..1) {
                    translate(x + i * 200f, y) {
                        val width = if (row % 2 == 0) 170 else 132
                        drawImage(clouds, srcOffset = IntOffset(13, 2), srcSize = IntSize(170, 71),
                            dstOffset = IntOffset.Zero, dstSize = IntSize(width, width * 71 / 170))
                    }
                }
            }
            val lift = wave(angle * 6f)
            translate(4f * sin(angle * 2f), -4f - 17f * lift) {
                rotate(5f * sin(angle * 3f), artPivot) {
                    scale(1.012f - .018f * lift, .985f + .022f * lift, artPivot) {
                        clipPath(badge) {
                            drawImage(source, srcSize = printSize, dstSize = printSize)
                            val x = 580f * ((t * 3f) % 1f) - 90f
                            drawRect(Brush.linearGradient(
                                listOf(Color.Transparent, light.copy(alpha = .38f), Color.Transparent),
                                Offset(x - 31f, 204f), Offset(x + 31f, 224f)
                            ), size = Size(400f, 400f), blendMode = BlendMode.Screen)
                        }
                        tips.forEachIndexed { index, tip ->
                            val age = (t * 2f + 1f - index / 6f) % 1f
                            if (age < .16f) {
                                val a = wave(tau * age / .16f)
                                val p = tip - Offset(5f, 7f)
                                glow(p.x, p.y, 22f, light, a * .8f)
                                val dx = Offset(11f * a, 0f)
                                val dy = Offset(0f, 15f * a)
                                drawLine(light, p - dx, p + dx, 1.7f, alpha = a)
                                drawLine(light, p - dy, p + dy, 1.7f, alpha = a)
                            }
                        }
                    }
                }
            }
        }
    }
}

