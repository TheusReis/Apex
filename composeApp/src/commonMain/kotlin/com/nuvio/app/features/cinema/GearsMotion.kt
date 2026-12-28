package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.sin

internal class GearsMotion(private val source: ImageBitmap) : LivingScene {
    private val print = IntSize(400, 400)
    private val emblem = polygon(77,112, 126,114, 150,106, 181,101, 206,100,
        241,104, 277,115, 326,112, 308,187, 299,193, 293,271, 233,324,
        168,324, 110,271, 104,193, 94,187)
    private val west = polygon(0,147, 75,181, 85,202, 102,227, 94,232,
        72,206, 68,198, 45,237, 0,215)
    private val east = polygon(301,233, 360,199, 373,221, 400,250, 400,265,
        369,233, 364,225, 301,258)
    private val lever = polygon(277,341, 286,320, 298,320, 400,359, 400,381)
    private val foot = polygon(0,392, 211,329, 249,400, 0,400)
    private val leftWell = polygon(0,298, 15,285, 48,273, 86,278, 119,297,
        138,323, 149,355, 0,400)
    private val rightWell = polygon(337,344, 353,330, 380,324, 400,324,
        400,400, 344,400)
    private val cutouts = listOf(leftWell, rightWell, west, east, lever)
    private val backing = ImageBitmap(400, 400).also {
        val canvas = Canvas(it)
        val paint = Paint()
        val tile = IntSize(50, 50)
        for (x in 0 until 400 step 50) for (y in 0 until 400 step 50) {
            canvas.drawImageRect(source, IntOffset(3, 3), tile, IntOffset(x, y), tile, paint)
        }
    }

    // Rebuild the hidden quadrants from the exposed spoke and five teeth.
    private val wheel = ImageBitmap(400, 400).also {
        val canvas = Canvas(it)
        val paint = Paint().apply { isAntiAlias = true }
        val sector = polygon(56,360, 18,296, 25,292, 23,286, 33,282,
            37,288, 47,286, 47,279, 56,279, 57,286, 68,287, 70,280,
            80,282, 78,290, 88,294, 92,288, 101,294, 97,300, 106,308,
            111,303, 118,311, 112,316, 121,325, 56,362)
        repeat(4) { index ->
            canvas.save()
            canvas.translate(200f, 200f)
            canvas.rotate(index * 90f)
            canvas.translate(-56f, -360f)
            canvas.clipPath(sector)
            canvas.drawImageRect(source, IntOffset.Zero, print, IntOffset.Zero, print, paint)
            canvas.restore()
        }
        canvas.clipPath(Path().apply { addOval(androidx.compose.ui.geometry.Rect(177f, 177f, 223f, 223f)) })
        canvas.drawImageRect(source, IntOffset.Zero, print, IntOffset(144, -160), print, paint)
    }

    private fun DrawScope.cog(x: Float, y: Float, ratio: Float, angle: Float) {
        translate(x - 200f, y - 200f) {
            rotate(angle, Offset(200f, 200f)) {
                scale(ratio, ratio, Offset(200f, 200f)) {
                    drawImage(wheel, srcSize = print, dstSize = print)
                }
            }
        }
    }

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase % 1f
        val cycle = (t * 2f + .47f) % 1f
        fun stroke(start: Float): Float {
            val u = ((cycle - start) / .13f).coerceIn(0f, 1f)
            return u * u * (3f - 2f * u)
        }
        val lock = stroke(.21f) - stroke(.68f)
        val latch = stroke(.34f) - stroke(.55f)
        val angle = 360f * t + 12f * sin(tau * cycle)
        clipRect(0f, 0f, 400f, 400f) {
            drawImage(source, srcSize = print, dstSize = print)
            for (part in cutouts) {
                clipPath(part) { drawImage(backing, srcSize = print, dstSize = print) }
            }
            cog(56f, 360f, 1f, angle)
            cog(382f, 371f, .56f, -2f * angle)
            clipPath(foot) { drawImage(source, srcSize = print, dstSize = print) }
            // Overlap the guide rails at the crop boundary through the full stroke.
            clipRect(0f, 147f, 25f, 217f) {
                clipPath(west) { drawImage(source, srcSize = print, dstSize = print) }
            }
            clipRect(372f, 212f, 400f, 265f) {
                clipPath(east) { drawImage(source, srcSize = print, dstSize = print) }
            }
            translate(23f * lock, 10f * lock) {
                clipPath(west) { drawImage(source, srcSize = print, dstSize = print) }
            }
            rotate(-13f * lock, Offset(398f, 257f)) {
                clipPath(east) { drawImage(source, srcSize = print, dstSize = print) }
            }
            rotate(17f * latch, Offset(395f, 368f)) {
                clipPath(lever) { drawImage(source, srcSize = print, dstSize = print) }
            }
            drawPath(emblem,Color(0xff142237))
            clipPath(emblem) {
                cog(202f,212f,.94f,-angle)
                val spread = 32f * (1f-lock)
                for (side in listOf(-1,1)) {
                    val offset = side*spread
                    clipRect(if (side < 0) 0f else 201f+offset, 0f,
                        if (side < 0) 201f+offset else 400f,400f) {
                        translate(offset,0f) {
                            clipPath(emblem) { drawImage(source, srcSize = print, dstSize = print) }
                        }
                    }
                }
                val light = Color(0xFFFFDC8C)
                glow(149f, 222f, 33f, light, .54f * latch)
                glow(253f, 222f, 33f, light, .54f * latch)
            }
        }
    }
}


