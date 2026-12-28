package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.*

internal class WizardMotion(private val source: ImageBitmap) : LivingScene {
    private val wings = listOf(
        polygon(10,35,55,35,142,164,141,227,167,251,161,298,144,330,110,323,10,241),
        polygon(391,35,348,35,264,165,264,224,225,265,226,335,277,334,391,246)
    )
    private val feathers = source.pigment(0f, 3f, 0f, -264f)
    private val bolt = polygon(280,16,223,168,265,157,131,390,198,202,151,213)
    private val gold = Color(0xFFFFDC85)
    private val light = Color(0xFFFFF5CE)

    // Reuse the unprinted paper under both wings so their tips can lift clear.
    private val paper = ImageBitmap(400,400).also { sheet ->
        val canvas = Canvas(sheet)
        val ink = Paint()
        canvas.drawImage(source, Offset.Zero, ink)
        val tile = IntSize(82,82)
        for (wing in wings) {
            canvas.save()
            canvas.clipPath(wing)
            for (x in 0..4) for (y in 0..4) {
                canvas.drawImageRect(source, IntOffset(3,315), tile, IntOffset(x*82,y*82), tile, ink)
            }
            canvas.restore()
        }
    }

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        drawImage(paper)
        val cycle = (phase % 1f * 3f) % 1f
        val beat = tau * cycle
        val fold = wave(beat*2f + .7f*sin(beat))
        val charge = wave(beat).pow(6)
        wings.forEachIndexed { i, wing ->
            val side = if (i == 0) -1f else 1f
            val root = Offset(if (i == 0) 155f else 237f, 281f)
            rotate(side * (10f*fold - 5f*charge), root) {
                scale(1f-.36f*fold, 1f-.14f*fold, root) {
                    clipPath(wing) {
                        drawImage(feathers)
                        drawImage(feathers, alpha = charge*.48f, colorFilter = ColorFilter.tint(light))
                    }
                }
            }
            for (j in 0..11) {
                val t = (cycle + j/12f) % 1f
                val x = root.x + side*(24f+j*8f+28f*t)
                val y = 274f-j*9f + 100f*t + 6f*sin(beat+j)
                drawCircle(gold, .8f+j%3*.32f, Offset(x,y), alpha = sin(t*tau*.5f)*.84f)
            }
        }
        val y = -65f + 540f*ramp((cycle-.25f)/.52f)
        val x = if (y < 184f) 280f-(y-16f)*.46f else 229f-(y-184f)*.48f
        clipPath(bolt) {
            drawPath(bolt, gold, alpha = charge*.44f)
            glow(x,y,74f,light,.98f)
        }
        glow(x,y,43f,gold,.48f*charge)
    }
}
