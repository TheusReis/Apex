package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.*

internal class SummitMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val sky = ImageBitmap(400, 400)
    private val silk = ImageBitmap(400, 400)
    // Trace the exposed planes down to the snow line. The sunset catches
    // the right faces first, then scatters blue light through the shaded ice.
    private val sunward = Path().apply {
        addPath(polygon(39,187, 57,211, 45,218))
        addPath(polygon(45,219, 57,212, 64,235, 52,267))
        addPath(polygon(68,184, 76,197, 71,203))
        addPath(polygon(106,127, 116,164, 102,169))
        addPath(polygon(102,170, 116,165, 116,174, 100,190))
        addPath(polygon(100,191, 133,148, 128,196, 115,209, 96,249))
        addPath(polygon(131,194, 141,193, 145,233, 135,225))
        addPath(polygon(159,216, 167,246, 157,251))
        addPath(polygon(157,252, 166,247, 166,288, 155,283))
        addPath(polygon(182,258, 188,278, 180,280))
        addPath(polygon(180,281, 187,279, 185,300, 176,296))
        addPath(polygon(210,289, 214,304, 207,312, 201,309))
    }
    private val shaded = Path().apply {
        addPath(polygon(14,247, 22,284, 10,288, 8,269))
        addPath(polygon(30,220, 39,188, 44,217))
        addPath(polygon(30,221, 44,219, 49,268, 38,274, 31,251))
        addPath(polygon(62,199, 70,204, 66,235))
        addPath(polygon(87,158, 105,128, 101,167))
        addPath(polygon(87,160, 101,170, 95,242, 86,205, 68,234))
        addPath(polygon(55,265, 85,208, 74,258))
        addPath(polygon(97,250, 114,212, 121,225, 116,259))
        addPath(polygon(145,234, 158,218, 156,249))
        addPath(polygon(132,255, 143,246, 145,277, 131,268))
        addPath(polygon(168,268, 178,280, 174,294, 168,290))
        addPath(polygon(191,296, 209,289, 200,309))
    }

    init {
        val background = Canvas(sky)
        val fabric = Canvas(silk)
        val ink = Paint()
        val full = IntSize(400, 400)
        background.drawImageRect(source, IntOffset.Zero, full, IntOffset.Zero, full, ink)
        val pixels = IntArray(400 * 400)
        source.readPixels(pixels)
        // Separate the burgundy folds from the peach clouds, including the two
        // narrow tips that split away from the main silhouette.
        for (x in 120..397) {
            fun red(y: Int): Boolean {
                if (y !in 45..209 || x < 122 && y > 77 + (x-119)*13) return false
                val c = pixels[400*y+x]
                val g = (c ushr 8) and 255
                return g < 133 && (c and 255) < 136 && ((c ushr 16) and 255) > g + 30
            }
            var y = 45
            while (y <= 209) {
                if (!red(y)) {
                    y++
                    continue
                }
                val start = y
                while (red(y)) y++
                val size = IntSize(1, y-start)
                val pos = IntOffset(x,start)
                fabric.drawImageRect(source,pos,size,pos,size,ink)
                // Continue the local paper grain from either edge into the
                // area exposed by the cloth. Avoid sampling another tip.
                val depth = min(20, size.height / 2)
                for (i in 0 until depth + size.height % 2) {
                    fun patch(dst: Int, sample: Int) {
                        val src = if (red(sample)) IntOffset(10+x%60,dst) else IntOffset(x,sample)
                        background.drawImageRect(source,src,IntSize(1,1),IntOffset(x,dst),IntSize(1,1),ink)
                    }
                    patch(start+i,start-3-i)
                    patch(y-1-i,y+2+i)
                }
            }
        }
    }

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val t = tau * (phase % 1f)
        drawImage(sky, Offset.Zero)
        val gust = 9f + 2f * sin(t*2)
        for (x in 120..397) {
            val u = (x-120)/277f
            val fold = 5*t - 8*u
            val rise = u*(gust*sin(fold) + 3f*u*sin(11*t-16*u))
            clipRect(x.toFloat(),0f,x+1f,400f) {
                translate(0f,rise) {
                    scale(1f,1f+.026f*u*cos(fold),Offset(200f,125f)) {
                        drawImage(silk, Offset.Zero)
                    }
                }
            }
        }
        // A diagonal reflection travels from the foothills toward the summit.
        // Both ends of the sweep fall outside the masks at the loop seam.
        val front = 485f - 445f * ((phase * 2f) % 1f)
        fun reflection(path: Path, center: Float, color: Color) {
            val clear = color.copy(alpha = 0f)
            drawPath(path, Brush.linearGradient(
                listOf(clear, color.copy(alpha = .24f), color, color.copy(alpha = .24f), clear),
                start = Offset(0f, center - 54f),
                end = Offset(45f, center + 30f)
            ))
        }
        reflection(shaded, front + 24f, Color(0xAD89E7FF))
        reflection(sunward, front, Color(0xE6FFF8DC))
        val flash = (1f - abs(front - 184f) / 38f).coerceAtLeast(0f)
        glow(106f,128f,18f,Color(0xFFFFF7D9),.56f*flash*flash)
    }
}

