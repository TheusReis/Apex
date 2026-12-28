package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.sin

internal class PhoneMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val pivot = Offset(145f, 345f)
    private val phone = Path().apply {
        moveTo(261f, 78f)
        lineTo(287f, 17f)
        cubicTo(290f, 8f, 306f, 11f, 303f, 24f)
        lineTo(281f, 93f)
        cubicTo(296f, 117f, 290f, 120f, 281f, 161f)
        cubicTo(277f, 198f, 261f, 196f, 252f, 218f)
        cubicTo(234f, 264f, 214f, 318f, 192f, 356f)
        cubicTo(181f, 378f, 149f, 370f, 109f, 360f)
        cubicTo(93f, 357f, 86f, 331f, 94f, 317f)
        cubicTo(121f, 263f, 158f, 202f, 166f, 171f)
        cubicTo(169f, 161f, 156f, 141f, 178f, 124f)
        cubicTo(200f, 67f, 215f, 70f, 261f, 78f)
        close()
    }
    private val kernels = source.pigment(0f, 4f, 0f, -362f)
    private val pieces = listOf(
        Offset(60f, 294f), Offset(309f, 311f), Offset(85f, 272f),
        Offset(270f, 340f), Offset(344f, 334f), Offset(304f, 369f)
    )
    private val widths = listOf(20f, 22f, 12f, 25f, 10f, 12f)
    private val heights = listOf(14f, 16f, 10f, 18f, 8f, 9f)

    private val tabletop = ImageBitmap(400, 400).also { bitmap ->
        val canvas = Canvas(bitmap)
        canvas.drawImage(kernels, Offset.Zero, Paint())
        val ink = Paint().apply { blendMode = BlendMode.SrcIn }
        pieces.forEachIndexed { i, center ->
            val w = widths[i]
            val h = heights[i]
            canvas.save()
            canvas.clipRect(center.x - w, center.y - h, center.x + w, center.y + h)
            canvas.drawImage(source, center - Offset(47f, 235f), ink)
            canvas.restore()
        }
    }

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val seconds = (phase % 1f) * 12f
        val beat = seconds % 4f
        fun pulse(t: Float) = ramp(t * 10f) * ramp((.82f - t) * 7f)
        val ring = pulse(beat) + pulse(beat - 1.08f)
        drawImage(source)
        if (ring > 0f) {
            // Keep the printed cast shadow anchored while the handset rocks.
            drawPath(phone, Color(0xFF332529))
            val shake = sin(tau * 6.5f * seconds)
            translate(top = -3.2f * ring * shake * shake) {
                rotate(2.1f * ring * shake, pivot) {
                    clipPath(phone) { drawImage(source) }
                }
            }
        }
        pieces.forEachIndexed { i, center ->
            val local = beat - .08f * i
            val u = ((if (local >= 1.08f) local - 1.08f else local) / .41f).coerceIn(0f, 1f)
            val jump = 4f * u * (1f - u)
            if (jump > 0f) {
                val w = widths[i]
                val h = heights[i]
                val side = if (i % 2 == 0) -1f else 1f
                fun DrawScope.piece(image: ImageBitmap) {
                    clipRect(center.x - w, center.y - h, center.x + w, center.y + h) {
                        drawImage(image)
                    }
                }
                // Replace only the warm highlights with sampled tabletop grain.
                clipRect(center.x - w, center.y - h, center.x + w, center.y + h) {
                    drawImage(tabletop)
                }
                translate(top = h * .8f) {
                    scale(.96f, .32f, center) {
                        clipRect(center.x - w, center.y - h, center.x + w, center.y + h) {
                            drawImage(kernels, colorFilter = ColorFilter.tint(Color(0xBF321F26)))
                        }
                    }
                }
                translate(side * jump * 3f, -jump * (10f + i * 1.6f)) {
                    rotate(side * jump * 17f, center) { piece(kernels) }
                }
            }
        }
    }
}

