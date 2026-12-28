package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.*

internal class ZipperMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val metal = source.pigment(2f, 1f, 0f, -287f)
    private val tab = polygon(287,175, 315,174, 317,230, 311,239, 292,239, 290,196, 287,193)
    private val cloth = ImageBitmap(400, 400).also {
        val canvas = Canvas(it)
        val paint = Paint()
        canvas.drawImage(source, Offset.Zero, paint)
        canvas.save()
        canvas.clipPath(tab)
        canvas.drawImage(source, Offset(28f, -27f), paint)
        canvas.restore()
    }

    // Follow the shallow curve of the printed seam.
    private fun seam(x: Float): Float {
        val d = 300f - x
        return 186.5f + d * (.056f + .00051f * d)
    }

    override fun paint(scope: DrawScope, phase: Float) {
        val open = ramp((phase - .08f) / .29f) - ramp((phase - .61f) / .30f)
        val slider = 300f - 164f * open
        val pivot = Offset(slider, seam(slider))
        val swing = 15f * sin(tau * phase) * (1f - abs(2f * open - 1f)) +
            3f * sin(4f * tau * phase) * open

        surface.render(scope) {
            drawImage(cloth, Offset.Zero)
            // Separate both banks of teeth, tapering the gap at the fixed end.
            val strip = IntSize(1, 12)
            val fabric = IntSize(1, 24)
            for (x in slider.toInt() until 287) {
                val u = (x - slider) / (287f - slider)
                val gap = (18f * open * sin(PI * u)).roundToInt()
                if (gap <= 0) continue
                val y = seam(x.toFloat()).roundToInt()
                // Compress the surrounding fabric while keeping the teeth rigid.
                val compressed = IntSize(1, fabric.height - gap)
                drawImage(cloth, IntOffset(x, y - 36), fabric, IntOffset(x, y - 36), compressed)
                drawImage(cloth, IntOffset(x, y + 12), fabric, IntOffset(x, y + gap + 12), compressed)
                drawRect(Color(0xFF110F12), Offset(x.toFloat(), (y - gap).toFloat()), Size(1f, gap * 2f))
                drawRect(Color(0xFF751D1A), Offset(x.toFloat(), y + gap * .45f), Size(1f, gap * .55f))
                drawImage(cloth, IntOffset(x, y - 12), strip, IntOffset(x, y - gap - 12), strip)
                drawImage(cloth, IntOffset(x, y), strip, IntOffset(x, y + gap), strip)
            }
            rotate(swing, pivot) {
                translate(slider - 300f, pivot.y - 186.5f) {
                    clipPath(tab) { drawImage(metal, Offset.Zero) }
                }
            }
        }
    }
}

