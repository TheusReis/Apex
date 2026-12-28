package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.sin

internal class HockeyMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val pivot = Offset(342f, 37f)

    // Trace the printed maple so the moving leaves retain the woodcut grain.
    private val maple = Path().apply {
        moveTo(288f, 41f)
        val outline = intArrayOf(
            309, 31, 306, 28, 317, 24, 310, 17, 330, 20, 329, 16,
            346, 21, 342, 2, 353, 11, 357, 7, 364, 26, 380, 39,
            371, 39, 373, 52, 367, 49, 362, 66, 355, 51, 346, 65,
            344, 60, 333, 75, 332, 70, 313, 86, 321, 62, 314, 63,
            329, 48, 326, 45, 336, 40, 310, 45, 312, 40
        )
        for (i in outline.indices step 2) lineTo(outline[i].toFloat(), outline[i + 1].toFloat())
        close()
    }
    private val openings = Path().apply {
        addOval(Rect(153f, 188f, 216f, 240f))
        addOval(Rect(278f, 175f, 320f, 222f))
        val vents = intArrayOf(
            156, 90, 163, 118, 171, 146, 211, 146, 116, 128, 121, 173,
            117, 270, 146, 282, 133, 302, 208, 328, 252, 314, 254, 348,
            255, 378, 296, 308, 299, 342
        )
        for (i in vents.indices step 2) {
            addOval(Rect(Offset(vents[i].toFloat(), vents[i + 1].toFloat()), 5.5f))
        }
        addOval(Rect(264f, 262f, 281f, 276f))
    }
    private val shade = Brush.linearGradient(
        listOf(Color.Transparent, Color.Black, Color.Transparent),
        Offset.Zero, Offset(83f, 27f)
    )

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val loop = phase % 1f
        drawImage(source)
        clipPath(openings) {
            drawRect(Color(0xFF754224), alpha = .24f)
            for (i in 0..2) {
                val u = (loop + i / 3f) % 1f
                translate(650f * u - 210f) {
                    drawRect(shade, topLeft = Offset(-150f, 0f), size = androidx.compose.ui.geometry.Size(260f, 400f))
                }
            }
        }
        for (i in 0 until 7) {
            val u = (loop * (if (i % 3 == 0) 2f else 1f) + i * .381966f) % 1f
            val angle = tau * (2f * u + i * .27f)
            val x = 460f - 520f * u + 16f * sin(angle)
            val y = -48f + (i * 73 % 310) + 216f * u + 24f * sin(angle + 1f)
            val width = .22f + .055f * (i % 5)
            val rotation = 460f * u + 79f * i + 32f * sin(angle)
            val height = width * (.62f + .38f * sin(angle * 2f))
            // Keep the cast shadow down and right as the leaf turns.
            withTransform({
                translate(x - pivot.x + 6f * width, y - pivot.y + 9f * width)
                rotate(rotation, pivot)
                scale(width, height, pivot)
            }) { drawPath(maple, Color.Black, alpha = .32f) }
            withTransform({
                translate(x - pivot.x, y - pivot.y)
                rotate(rotation, pivot)
                scale(width, height, pivot)
            }) {
                drawLine(Color(0xFFAE5D24), Offset(361f, 30f), Offset(381f, 3f), 2f)
                clipPath(maple) {
                    drawImage(source)
                    drawRect(Color(0xFFE78125), alpha = .22f)
                }
            }
        }
    }
}
