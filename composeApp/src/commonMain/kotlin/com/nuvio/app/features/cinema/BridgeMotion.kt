package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.sin

internal class BridgeMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val printSize = IntSize(400, 400)
    private val water = polygon(
        170,261, 184,261, 184,318, 203,318, 203,261, 233,261,
        233,271, 250,271, 250,262, 320,265, 390,268, 390,400,
        238,400, 204,372, 170,334
    )
    private val gold = Color(0xffffeb98)
    private val light = Color(0xfffffbe0)

    // Cross sections of the coloured deck, inside the stone parapets.
    private class Section(val y: Float, val left: Float, val right: Float)
    private val deck = listOf(
        Section(420f,-83f,208f), Section(400f,-80f,189f),
        Section(360f,-74f,157f), Section(320f,-58f,139f),
        Section(285f,-30f,132f), Section(262f,0f,136f),
        Section(241f,37f,144f), Section(222f,82f,159f),
        Section(206f,130f,181f), Section(193f,179f,212f),
        Section(182f,226f,248f), Section(171f,272f,282f)
    )

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val cycle = (phase % 1f) * 3f
        val angle = tau * cycle
        drawImage(source, srcSize = printSize, dstSize = printSize)
        clipPath(water) {
            for (y in 261 until 400) {
                val depth = (y - 260) / 140f
                val shift = (2f + depth * 5f) * sin(angle * 2f - y * .31f) +
                    2f * sin(angle * 3f + y * 1.57f)
                val strip = IntSize(400, 1)
                drawImage(source, IntOffset(0, y), strip, IntOffset(shift.toInt(), y), strip)
                if (y % 4 == 0) {
                    val shimmer = wave(angle * 2f - y * .2f)
                    val x = 284f + shift + 23f * sin(y * 3.1f)
                    drawLine(gold.copy(alpha = .55f * shimmer),
                        Offset(x - 12f * shimmer, y.toFloat()), Offset(x + 10f, y.toFloat()), 1f)
                }
            }
        }

        // Stagger the seven lanes and compress each luminous wake towards the gate.
        for (lane in 0..6) {
            val head = (cycle + 1f - lane * .014f) % 1f
            for (step in 0..24) {
                val progress = (head * 1.2f - step * .008f)
                if (progress !in 0f..1f) continue
                val position = progress * deck.lastIndex
                val index = position.toInt().coerceAtMost(deck.lastIndex - 1)
                val a = deck[index]
                val b = deck[index + 1]
                val f = position - index
                val left = a.left + f * (b.left - a.left)
                val width = a.right + f * (b.right - a.right) - left
                val x = left + width * (lane + .5f) / 7f
                val y = a.y + f * (b.y - a.y)
                val strength = (1f - step / 25f) * ((1f - progress) * 15f).coerceAtMost(1f)
                glow(x, y, 3f + width * .097f, light, .38f * strength)
                if (step == 0) drawCircle(light.copy(alpha = strength), .6f + width * .009f, Offset(x,y))
            }
        }
        val arrival = wave(angle - tau * .88f)
        val pulse = (1f - arrival) * (1f - arrival)
        glow(284f, 163f, 65f, gold, .88f * pulse * pulse)
        glow(286f, 81f, 47f, light, .68f * pulse * pulse)
    }
}
