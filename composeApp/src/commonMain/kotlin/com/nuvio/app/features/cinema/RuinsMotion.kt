package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.sin

internal class RuinsMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val plasma = Color(0xFFCEAAFF)
    private val light = Color(0xFFDAF8FF)
    private val sky = polygon(
        0,0, 103,0, 103,141, 105,177, 114,200, 110,246,
        103,246, 101,228, 94,228, 94,237, 85,232, 83,207,
        74,207, 74,224, 71,224, 71,132, 64,132, 64,142,
        55,139, 55,131, 51,131, 51,137, 44,132, 44,93,
        32,93, 32,126, 24,126, 23,143, 6,153, 6,178, 0,178
    )
    private val east = polygon(
        297,0, 400,0, 400,130, 393,130, 391,111, 388,111,
        388,69, 380,69, 379,76, 370,81, 369,60, 365,60,
        364,86, 343,101, 343,198, 338,196, 337,186, 331,186,
        330,193, 327,192, 326,172, 317,172, 316,196, 313,196,
        312,192, 308,192, 308,206, 303,208, 303,229, 294,229,
        294,245, 288,245, 284,199, 296,174
    )
    private val beam = polygon(-2,0, -32,-310, 32,-310, 2,0)
    private val haze = Brush.verticalGradient(
        listOf(light.copy(alpha = 0f), light.copy(alpha = .38f)), -310f, 0f
    )

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        drawImage(source)
        val p = phase % 1f
        val t = tau * p
        fun sweep(mask: Path, x: Float, angle: Float) {
            clipPath(mask) {
                translate(x, 249f) {
                    rotate(angle, Offset.Zero) { drawPath(beam, haze) }
                }
            }
        }
        sweep(sky, 94f, -10f + 21f * sin(t * 2f))
        sweep(east, 301f, 12f + 18f * sin(t * 3f + 1f))

        clipPath(polygon(0,0, 101,0, 101,180, 111,202, 100,295, 0,295)) {
            salvo((p * 3f + .12f) % 1f)
            rubble(p)
        }
        clipPath(polygon(299,0, 400,0, 400,295, 300,295, 288,200, 299,180)) {
            scale(-1f, 1f, Offset(200f, 200f)) {
                salvo((p * 2f + .74f) % 1f)
                rubble((p + .37f) % 1f)
            }
        }
    }

    private fun DrawScope.salvo(age: Float) {
        if (age > .39f) return
        val hit = Offset(77f, 229f)
        if (age < .092f) {
            val head = age / .092f
            fun point(u: Float) = Offset(-4f + 81f * u, 184f + 45f * u)
            drawLine(plasma.copy(alpha = .44f), point(head - .36f), point(head), 4f)
            drawLine(Color.White, point(head - .26f), point(head), 1.2f)
            return
        }
        val u = (age - .092f) / .298f
        val fade = (1f - u).coerceIn(0f, 1f)
        glow(hit.x, hit.y, 54f + 32f * u, plasma, fade * fade)
        glow(hit.x, hit.y, 14f * fade + 1f, Color.White, fade)
        for (i in 0..10) {
            val x = (i - 5) * 10f * u
            val y = u * (93f * u - 44f - i * 23 % 55)
            drawCircle(light.copy(alpha = fade), 2.3f * fade, hit + Offset(x, y))
        }
    }

    private fun DrawScope.rubble(p: Float) {
        for (i in 0..20) {
            val u = (p * (3 + i % 4) + i * .618f) % 1f
            val x = 8f + i * 31 % 82 + 6f * sin(u * tau + i)
            val y = 66f + 210f * u * u
            val alpha = .85f * sin(u * tau * .5f).coerceAtLeast(0f)
            val ink = if (i % 3 == 0) light else Color(0xFF162D45)
            drawLine(ink.copy(alpha = alpha), Offset(x, y),
                Offset(x + sin(19f * u + i), y + 1f + i % 3), 1f + i % 2)
        }
    }
}
