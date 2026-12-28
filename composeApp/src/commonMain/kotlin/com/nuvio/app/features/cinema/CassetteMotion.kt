package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.sin

internal class CassetteMotion(private val source: ImageBitmap) : LivingScene {
    private val print = IntSize(400, 400)
    private val hubs = listOf(Offset(164.5f, 239.5f), Offset(251.5f, 239.5f))
    private val masks = hubs.map { Path().apply { addOval(Rect(it, 14f)) } }
    private val left = Path().apply {
        moveTo(43f, 207f)
        cubicTo(52f, 198f, 75f, 194f, 81f, 204f)
        cubicTo(90f, 218f, 102f, 288f, 97f, 304f)
        cubicTo(94f, 316f, 64f, 319f, 59f, 313f)
        lineTo(56f, 304f)
        cubicTo(19f, 311f, 10f, 222f, 35f, 215f)
        lineTo(36f, 234f)
        lineTo(45f, 232f)
        close()
    }
    private val right = Path().apply {
        moveTo(353f, 208f)
        cubicTo(343f, 199f, 317f, 195f, 312f, 205f)
        cubicTo(305f, 220f, 293f, 293f, 299f, 308f)
        cubicTo(303f, 318f, 332f, 323f, 338f, 315f)
        lineTo(341f, 307f)
        cubicTo(377f, 314f, 385f, 225f, 362f, 217f)
        lineTo(360f, 236f)
        lineTo(351f, 234f)
        close()
    }

    private fun DrawScope.art() {
        drawImage(source, IntOffset.Zero, print, IntOffset.Zero, print)
    }

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val seconds = (phase % 1f) * 12f
        art()
        val press = ramp((seconds - .35f) / .16f) * ramp((11.55f - seconds) / .18f)
        if (press > 0f) {
            // Borrow the purple paper immediately above the key as it latches.
            clipRect(197f, 129f, 233f, 147.5f) {
                translate(0f, 21f) { art() }
                translate(0f, 9f * press) { art() }
            }
        }

        val progress = ((seconds - .5f) / 11f).coerceIn(0f, 1f)
        if (progress <= 0f || progress >= 1f) return@with
        val beats = progress * 22f
        val speed = progress - .012f * sin(tau * progress)
        hubs.forEachIndexed { i, center ->
            clipPath(masks[i]) {
                val winding = .35f * wave(tau * progress)
                rotate(360f * (8f * speed + if (i == 0) -winding else winding), center) { art() }
            }
        }

        // Expand out from the metal stays so the cable ends remain seated.
        val kick = wave(tau * beats)
        val accent = wave(tau * beats * .5f)
        val pulse = kick * kick
        // Two banks of level meters on the blue strip above the tape window.
        for (i in 0..13) {
            val x = 128f + i * 10.5f
            val level = (2f+3f*wave(tau*(beats*.5f+i*.24f))+2f*kick) *
                ramp(progress*15f)*ramp((1f-progress)*15f)
            for (j in 0..6) {
                val c = if (j>4) Color(0xffff8c54) else Color(0xffffde97)
                drawRect(c,Offset(x,193f-j*4f),Size(7f,2.5f),alpha=(level-j).coerceIn(0f,1f))
            }
        }
        scale(1f + pulse * (.075f + .06f * accent), 1f + .044f * pulse, Offset(46f, 263f)) {
            clipPath(left) { art() }
        }
        scale(1f + pulse * (.135f - .06f * accent), 1f + .044f * pulse, Offset(354f, 266f)) {
            clipPath(right) { art() }
        }
    }
}
