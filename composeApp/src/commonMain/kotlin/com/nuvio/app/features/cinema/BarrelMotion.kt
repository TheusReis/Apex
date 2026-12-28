package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*

internal class BarrelMotion(private val source: ImageBitmap) : LivingScene {
    private val pivot = Offset(200f, 200f)
    private val lettering = polygon(
        65,195, 94,146, 343,146, 349,154, 345,168, 322,172,
        313,187, 303,189, 286,209, 255,210, 226,250, 74,250, 65,240
    )
    private val gold = source.pigment(0f, 2.6f, 0f, -193f)
    private val layer = Paint()

    // Replace the gold ink with samples of the same dark paper above and below it.
    private val barrel = ImageBitmap(400, 400).also { bitmap ->
        val canvas = Canvas(bitmap)
        val paint = Paint()
        canvas.drawImage(source, Offset.Zero, paint)
        canvas.clipPath(lettering)
        canvas.saveLayer(Rect(0f, 0f, 400f, 400f), paint)
        canvas.drawImage(source.pigment(0f, 6f, 0f, -340f), Offset.Zero, paint)
        paint.blendMode = BlendMode.SrcIn
        for (row in 0..2) {
            for (col in 0..1) {
                canvas.drawImageRect(
                    source, IntOffset(113 + 21 * col, if (row == 1) 254 else 106),
                    IntSize(144, 36),
                    IntOffset(62 + 144 * col, 144 + 36 * row),
                    IntSize(144, 36), paint
                )
            }
        }
        canvas.restore()
    }

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase % 1f
        val open = wave(tau * t)
        // The push-in covers the corners exposed by the turning square print.
        val zoom = 1f + .34f * open
        clipRect(0f, 0f, 400f, 400f) {
            rotate(19f * open, pivot) {
                scale(zoom, zoom, pivot) { drawImage(barrel) }
            }
            clipPath(lettering) {
                val x = -30f + 490f * ramp((t - .33f) / .34f)
                if (x <= 0f || x >= 410f) {
                    drawImage(gold)
                } else {
                    drawContext.canvas.saveLayer(Rect(62f, 144f, 352f, 252f), layer)
                    drawImage(gold)
                    val shine = Brush.linearGradient(
                        listOf(Color.Transparent, Color(0xA6FFF3C8), Color.Transparent),
                        Offset(x - 30f, 188f), Offset(x + 30f, 212f)
                    )
                    drawRect(shine, size = Size(400f, 400f), blendMode = BlendMode.SrcAtop)
                    drawContext.canvas.restore()
                }
            }
        }
    }
}
