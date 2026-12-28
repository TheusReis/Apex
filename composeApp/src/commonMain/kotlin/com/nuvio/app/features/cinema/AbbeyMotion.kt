package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.sin

internal class AbbeyMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val stone = ImageBitmap(400, 400)
    private val ivy = ImageBitmap(400, 400)
    private val light = ImageBitmap(400, 400)
    private val fog = Brush.radialGradient(
        listOf(Color(0x668FA5AC), Color(0x008FA5AC)), Offset.Zero, 92f
    )

    init {
        val pixels = source.toPixelMap()
        val wall = Canvas(stone)
        val leaves = Canvas(ivy)
        val windows = Canvas(light)
        val ink = Paint().apply { filterQuality = FilterQuality.None }
        val gold = Paint().apply { color = Color(0xFFFFBD55) }
        wall.drawImage(source, Offset.Zero, ink)

        // Separate the olive ink from the masonry, retaining its printed grain.
        fun leaf(x: Int, y: Int): Boolean {
            if (x in 112..295 || y >= 350) return false
            val c = pixels[x, y]
            return c.green - c.blue > .085f && c.green > c.red - .045f
        }
        fun lit(x: Int, y: Int) = x in 122..293 && y >= 29 &&
            !(x in 219..245 && y in 182..210) && pixels[x, y].red > .74f

        for (y in 0 until 350) {
            var x = 0
            while (x < 400) {
                if (leaf(x, y)) {
                    val start = x
                    while (x < 400 && leaf(x, y)) x++
                    val pos = IntOffset(start, y)
                    val size = IntSize(x - start, 1)
                    leaves.drawImageRect(source, pos, size, pos, size, ink)
                    // Extend nearby shadow into the narrow gap exposed by the sway.
                    for (k in start until x) {
                        val sample = (if (k-start < x-k && start > 0) 2*start-k-1 else 2*x-k-1)
                            .coerceIn(0,399)
                        val sx = if (leaf(sample,y)) 105 + (k % 6) else sample
                        wall.drawImageRect(source, IntOffset(sx,y), IntSize(1,1),
                            IntOffset(k,y), IntSize(1,1), ink)
                    }
                } else if (lit(x, y)) {
                    val start = x
                    while (lit(x, y)) x++
                    windows.drawRect(Rect(start.toFloat(), y.toFloat(), x.toFloat(), y + 1f), gold)
                } else x++
            }
        }
    }

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val t = tau * (phase % 1f)
        drawImage(stone)
        // The light drains from the lancet windows before the lightning strikes.
        val darkness = ramp((phase-.18f)/.28f)*(1f-ramp((phase-.74f)/.24f))
        val flash = ramp(1f-kotlin.math.abs(phase-.54f)*38f) +
            .76f*ramp(1f-kotlin.math.abs(phase-.61f)*23f)
        drawImage(light, alpha = .87f*darkness*(1f-flash),
            colorFilter = ColorFilter.tint(Color(0xff111829)))
        drawImage(light, alpha = flash, colorFilter = ColorFilter.tint(Color(0xffe0faff)))
        glow(213f,124f,163f,Color(0xffbcdeff),.36f*flash)
        for (side in 0..1) {
            val left = side * 200f
            clipRect(left, 0f, left + 200f, 350f) {
                for (y in 0 until 350 step 2) {
                    val bend = sin(y * .008976f)
                    val wind = 2.8f * sin(2f * t - y * .018f + side) +
                        .85f * sin(5f * t - y * .04f)
                    clipRect(left, y.toFloat(), left + 200f, y + 2f) {
                        drawImage(ivy, Offset(bend * wind, 0f))
                    }
                }
            }
            // Keep mist below the ruins and clear of the central silhouette.
            clipRect(if (side == 0) 0f else 260f, 255f, if (side == 0) 117f else 400f, 374f) {
                for (i in 0..2) {
                    val angle = t + i * 2.0944f + side
                    val x = (if (side == 0) 3f else 380f) + 23f * sin(angle)
                    translate(x, 291f + i * 29f + 9f * sin(angle * 2f)) {
                        scale(1f, .24f, Offset.Zero) { drawCircle(fog, 92f, Offset.Zero) }
                    }
                }
            }
        }
    }
}

