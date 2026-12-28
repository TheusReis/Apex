package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntSize
import kotlin.math.*

internal class ArcadeMotion(private val source: ImageBitmap) : LivingScene {
    private val frame = IntSize(400, 400)
    private val glass = Path().apply {
        moveTo(107f, 174f)
        cubicTo(108f, 167f, 164f, 170f, 171f, 175f)
        cubicTo(178f, 179f, 184f, 218f, 181f, 225f)
        cubicTo(179f, 230f, 121f, 228f, 116f, 226f)
        close()
    }
    private val stick = Path().apply {
        moveTo(141f, 232f)
        cubicTo(134f, 229f, 136f, 217.5f, 144f, 217.5f)
        cubicTo(152f, 217.5f, 154f, 230f, 146f, 232f)
        lineTo(144f, 247f)
        lineTo(140f, 247f)
        close()
    }
    private val glow = Brush.radialGradient(
        listOf(Color(0x9952529B), Color(0xEF15142F)), Offset(144f, 199f), 39f
    )

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val p = phase % 1f
        val approach = ramp((p-.05f)/.34f)*(1f-ramp((p-.68f)/.30f))
        translate(56f*approach,0f) {
            scale(1f+1.4f*approach,1f+1.4f*approach,Offset(144f,200f)) {
                cabinet(p)
            }
        }
    }

    private fun DrawScope.cabinet(p: Float) {
        val a = tau * p
        drawImage(source, srcSize = frame, dstSize = frame)
        // Replace the stationary lever with the neighboring strip of bezel and deck.
        clipPath(stick) { drawImage(source, Offset(13f, 0f)) }
        clipPath(glass) {
            drawRect(Color(0xFF17112E), size = Size(400f,400f))
            drawRect(glow, size = Size(400f, 400f))
            repeat(21) { i ->
                val y = 169f + 60f * ((i * .38197f + p * (2 + i % 3)) % 1f)
                drawRect(Color(0x88CADCFF), Offset(107f + i * 37 % 75, y), Size(1f, 1.5f))
            }
            // The two paddles meet the comet at each end of its flight.
            fun comet(t: Float): Offset {
                val y = 179f + 36f * abs(2f * ((t + 1f) * 6f % 1f) - 1f)
                return Offset(142f + 20f * sin(tau * 3f * t) + (y - 197f) * .14f, y)
            }
            val cyan = Color(0xFF71FFF1)
            val pink = Color(0xFFFF799E)
            drawRoundRect(pink, Offset(131f + 20f * sin(3f * a), 174f), Size(17f, 3f), CornerRadius(1f))
            drawRoundRect(cyan, Offset(136f + 20f * sin(3f * a), 217f), Size(17f, 3f), CornerRadius(1f))
            repeat(7) { i ->
                drawCircle(Color(0xFFFFCE73), 2.6f - .28f * i, comet(p - i * .002f), alpha = .5f - i * .07f)
            }
            drawCircle(Color(0xFFFFF7BF), 2f, comet(p))
            repeat(20) { i ->
                drawLine(Color(0x3313102D), Offset(105f, 170f + i * 3), Offset(184f, 172f + i * 3), .7f)
            }
        }
        rotate(15f * cos(3f * a), Offset(142f, 246f)) {
            clipPath(stick) { drawImage(source, srcSize = frame, dstSize = frame) }
        }
        rotate(8.5f, Offset(161f, 118f)) {
            repeat(9) { i ->
                val light = (.5f + .5f * cos(4f * a - i * .72f)).pow(4)
                val center = Offset(161f + (i - 4) * 9f, 118f)
                drawCircle(Color(0xFFFFA53D), 6f, center, alpha = .26f * light)
                drawCircle(Color(0xFFFFE39A), 1.8f, center, alpha = .24f + .76f * light)
            }
        }
    }
}
