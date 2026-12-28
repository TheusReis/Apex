package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.cos
import kotlin.math.sin

internal class BannerMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val cloth = ImageBitmap(400, 400)
    private val canvas = Canvas(cloth)
    private val ink = Paint().apply { filterQuality = FilterQuality.Low }

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val t = tau * phase
        val wind = .79f + .21f * sin(t)

        // Bend the weave across the folds first. A small overscan keeps the
        // edges covered even at the crest of a gust.
        canvas.save()
        canvas.translate(-7f, 0f)
        canvas.scale(1.035f, 1f)
        for (row in 0 until 400) {
            val y = row.toFloat()
            val dx = wind * (4.4f * sin(y * .023f - 2f * t) + 1.8f * sin(y * .041f - 3f * t))
            canvas.save()
            canvas.clipRect(0f, y, 400f, y + 1f)
            canvas.drawImage(source, Offset(dx, 0f), ink)
            canvas.restore()
        }
        canvas.restore()

        // The free end lifts farther. Light follows the slope of each fold.
        scale(1f, 1.04f, pivot = Offset(200f, 200f)) {
            for (column in 0 until 400) {
                val x = column.toFloat()
                val lift = wind * (.4f + x * .0015f)
                val fold = x * .034f - 3f * t + .45f * sin(t)
                val ripple = x * .061f - 5f * t
                val dy = lift * (5.6f * sin(fold) + 1.9f * sin(ripple))
                val light = lift * (.72f * cos(fold) + .28f * cos(ripple))
                clipRect(x, 0f, x + 1f, 400f) {
                    drawImage(cloth, Offset(0f, dy))
                    if (light < 0f) drawRect(Color.Black, alpha = -.43f * light)
                    else drawRect(Color(0xFFFFD6AD), alpha = .16f * light * light)
                }
            }
        }
    }
}
