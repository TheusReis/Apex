package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.*

internal class FlagMotion(private val source: ImageBitmap) : LivingScene {
    private val cloth = ImageBitmap(400, 400)
    private val sky = ImageBitmap(400, 400)
    private val water = ImageBitmap(400, 400)

    init {
        val paint = Paint()
        val sea = Canvas(water)
        sea.drawImage(source, Offset.Zero, paint)
        // Continue the distant water behind the lowest torn point.
        sea.clipPath(polygon(354,322, 375,322, 387,342, 370,334))
        sea.drawImage(source, Offset(59f, 0f), paint)

        val air = Canvas(sky)
        air.drawImage(source, Offset.Zero, paint)
        val fabric = Canvas(cloth)
        fabric.drawImage(source, Offset.Zero, paint)
        val erase = Paint().apply { blendMode = BlendMode.Clear }
        val pixels = IntArray(400 * 400)
        source.readPixels(pixels)
        // Key only the sky outside the printed crest. Keep the narrow gaps
        // between the ties and all the separate threads at the fly.
        fun isCloth(x: Int, y: Int): Boolean {
            if (x < 55 || y < 30) return false
            if (y >= 322) return x >= 358 + (y-322)*1.38f && x <= 374 + (y-322)*.54f && y < 339
            if (x in 103..333 && y in 96..270) return true
            val pixel = pixels[y*400+x]
            val red = (pixel ushr 16) and 255
            val blue = pixel and 255
            return blue < 146 && blue - red < 55
        }
        for (y in 0 until 400) {
            var start = 0
            while (start < 400) {
                val ink = isCloth(start,y)
                var end = start + 1
                while (end < 400 && isCloth(end,y) == ink) end++
                if (!ink) {
                    fabric.drawRect(Rect(start.toFloat(),y.toFloat(),end.toFloat(),y+1f),erase)
                } else if (y < 322) {
                    // Sample uninterrupted paper above the flag, retaining the grain.
                    var x = start
                    while (x < end) {
                        val width = min(150,end-x)
                        val span = IntSize(width,1)
                        air.drawImageRect(source,IntOffset(66+x%55,y%29),span,IntOffset(x,y),span,paint)
                        x += width
                    }
                }
                start = end
            }
        }
    }

    private val surface = PrintSurface()
    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val a = tau * (phase % 1f)
        drawImage(sky,Offset.Zero)
        // Horizontal orbital motion grows from the horizon towards the viewer.
        for (row in 322 until 400) {
            val depth = (row-322)/77f
            val drift = depth*(4f*sin(3*a-5*depth)+1.8f*sin(5*a-10*depth))
            clipRect(23f-(row-322)*.074f,row.toFloat(),400f,row+1f) {
                translate(drift,0f) {
                    scale(1.04f,1f,Offset(200f,360f)) { drawImage(water,Offset.Zero) }
                }
            }
        }
        // The hoist stays fixed. A slower gust modulates the travelling fold
        // and the smaller, faster flutter at the unsupported edge.
        val wind = 8f + 2f*sin(2*a)
        for (x in 55 until 400) {
            val u = (x-55)/345f
            val fold = 6*a - 8*u
            val lift = u*(wind*sin(fold)+3f*u*sin(11*a-17*u))
            val stretch = 1f + .019f*u*cos(fold)
            clipRect(x.toFloat(),0f,x+1f,400f) {
                translate(0f,lift) {
                    scale(1f,stretch,Offset(200f,180f)) {
                        drawImage(cloth,Offset.Zero)
                    }
                }
            }
        }
    }
}
