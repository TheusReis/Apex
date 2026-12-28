package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

internal class SlashMotion(private val source: ImageBitmap) : LivingScene {
    // Mirror a clean corner of the actual weave so adjacent patches meet continuously.
    private val cloth = ImageBitmap(400, 400).also {
        val canvas = Canvas(it)
        val ink = Paint()
        val patch = IntSize(100, 100)
        for (row in 0..3) for (col in 0..3) {
            canvas.save()
            canvas.translate(100f * (col + col % 2), 100f * (row + row % 2))
            canvas.scale(if (col % 2 == 0) 1f else -1f, if (row % 2 == 0) 1f else -1f)
            canvas.drawImageRect(source, IntOffset.Zero, patch, IntOffset.Zero, patch, ink)
            canvas.restore()
        }
    }

    // Separators run through intact cloth between the frayed edges.
    private val cuts = listOf(
        polygon(222,0, 353,0, 204,125, 114,230, 24,340, 0,340, 0,210),
        polygon(353,0, 400,0, 400,68, 303,155, 215,259, 116,400, 0,400, 0,340, 24,340, 114,230, 204,125),
        polygon(400,68, 400,212, 251,400, 116,400, 215,259, 303,155)
    )
    private val tracks = listOf(
        intArrayOf(311,-5, 254,34, 193,84, 131,143, 92,198, 51,240, 13,295),
        intArrayOf(375,20, 312,80, 250,143, 197,201, 151,262, 97,325, 49,396),
        intArrayOf(400,94, 353,146, 309,208, 265,256, 227,308, 190,358, 156,405)
    )

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val time = (phase * 12f + 3f) % 12f
        drawImage(cloth, Offset.Zero)
        // Even closed tears leave a crease in the weave between strikes.
        drawImage(source, Offset.Zero, alpha = .25f)
        cuts.forEachIndexed { index, cut ->
            val strike = ramp((time - .06f - index * .15f) / .89f)
            val mend = ramp((time - 6.18f - index * .57f) / 4.65f)
            val progress = strike - mend
            if (progress <= 0f) return@forEachIndexed
            clipPath(cut) {
                if (progress >= 1f) {
                    drawImage(source, Offset.Zero)
                } else {
                    val track = tracks[index]
                    val step = progress * 6f
                    val segment = step.toInt().coerceAtMost(5)
                    fun coordinate(i: Int) = track[i] + (track[i + 2] - track[i]) * (step - segment)
                    val x = coordinate(segment * 2)
                    val y = coordinate(segment * 2 + 1)
                    // The leading edge is perpendicular to the diagonal tear.
                    val front = y - x
                    val opened = Path().apply {
                        moveTo(-500f, -500f + front)
                        lineTo(900f, 900f + front)
                        lineTo(900f, -1000f)
                        lineTo(-500f, -1000f)
                        close()
                    }
                    clipPath(opened) { drawImage(source, Offset.Zero) }
                    val intensity = (progress * (1f - progress) * 9f).coerceAtMost(1f)
                    glow(x, y, if (mend > 0f) 15f else 28f, Color(0xFFFFF4BD), intensity * .8f)
                }
            }
        }
    }
}
