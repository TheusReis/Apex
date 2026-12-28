package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.sin

internal class VaultMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val axle = Offset(391f, 178f)
    private val spokes = Path().apply {
        fillType = PathFillType.EvenOdd
        addOval(Rect(335f, 69f, 447f, 285f))
        addOval(Rect(357f, 118f, 425f, 244f))
    }

    // Complete the cropped wheel before rotating it in the plane of the door.
    private val wheel = ImageBitmap(460, 400).also {
        val canvas = Canvas(it)
        val paint = Paint()
        canvas.drawImage(source, Offset.Zero, paint)
        canvas.translate(798f, 0f)
        canvas.scale(-1f, 1f)
        canvas.drawImage(source, Offset.Zero, paint)
    }

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val t = tau * (phase % 1f)
        drawImage(source)
        clipPath(spokes) {
            scale(.52f, 1f, axle) {
                rotate(32f * sin(t) + 5f * sin(3f * t), axle) {
                    scale(1f / .52f, 1f, axle) { drawImage(wheel) }
                }
            }
        }

        // Cover the printed beam once. Moving its full strip would copy the fingertips.
        val travel = 30f * wave(2f * t)
        clipRect(0f, 311f, 400f, 316f) {
            translate(top = -6f) { drawImage(source) }
        }
        clipRect(0f, 316f, 400f, 319f) {
            translate(top = -5f) { drawImage(source) }
        }
        val red = Color(0xFFFF3929)
        val y = 313f + travel
        val intensity = .74f + .22f * sin(7f * t)
        val edge = kotlin.math.sqrt(200f * 200f - (y - 200f) * (y - 200f))
        glow(200f - edge, y, 19f, red, intensity)
        glow(200f + edge, y, 19f, red, intensity)
        drawLine(red, Offset(0f, y), Offset(400f, y), 10f, alpha = .12f * intensity)
        drawLine(red, Offset(0f, y), Offset(400f, y), 3.6f)
        drawLine(Color(0xFFFFAC75), Offset(0f, y), Offset(400f, y), 1f, alpha = .6f * intensity)

        // Foreshorten the reflection toward the wall/floor seam.
        val reflection = 357f + (357f - y) * .64f
        for (width in 1..5) {
            drawLine(red, Offset(0f, reflection), Offset(400f, reflection),
                width * 2.5f, alpha = intensity * .17f / width)
        }
    }
}
