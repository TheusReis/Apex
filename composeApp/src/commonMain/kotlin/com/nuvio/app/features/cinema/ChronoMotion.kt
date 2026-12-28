package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.floor

internal class ChronoMotion(private val source: ImageBitmap) : LivingScene {
    private val size400 = IntSize(400, 400)
    private val pivot = Offset(206f, 216f)
    private val pin = Path().apply { addOval(Rect(pivot, 10.7f)) }
    private val hour = Path().apply {
        moveTo(206f, 216f)
        lineTo(197f, 210f)
        cubicTo(187f, 202f, 185f, 206f, 179f, 194f)
        lineTo(170f, 186f)
        quadraticTo(159f, 191f, 158f, 178f)
        lineTo(144f, 161f)
        lineTo(162f, 172f)
        quadraticTo(176f, 171f, 172f, 183f)
        lineTo(181f, 190f)
        cubicTo(193f, 192f, 190f, 198f, 201f, 206f)
        close()
    }
    private val minute = Path().apply {
        moveTo(206f, 216f)
        lineTo(215f, 207f)
        cubicTo(224f, 201f, 228f, 197f, 238f, 195f)
        lineTo(249f, 188f)
        quadraticTo(251f, 179f, 261f, 180f)
        lineTo(277f, 172f)
        lineTo(279f, 176f)
        lineTo(264f, 185f)
        quadraticTo(260f, 197f, 251f, 191f)
        lineTo(239f, 198f)
        cubicTo(232f, 205f, 226f, 204f, 216f, 212f)
        close()
    }
    private val second = Path().apply {
        moveTo(202f, 220f)
        lineTo(185f, 257f)
        lineTo(170f, 271f)
        lineTo(178f, 270f)
        lineTo(167f, 294f)
        lineTo(169f, 295f)
        lineTo(181f, 270f)
        lineTo(184f, 268f)
        lineTo(188f, 257f)
        lineTo(207f, 221f)
        close()
    }
    // Include the printed shadows, stopping at the fixed Roman numerals.
    private val repair = Path().apply {
        moveTo(143f, 159f)
        lineTo(178f, 174f)
        lineTo(205f, 202f)
        lineTo(274f, 169f)
        lineTo(278f, 180f)
        lineTo(221f, 218f)
        lineTo(216f, 230f)
        lineTo(201f, 234f)
        lineTo(184f, 273f)
        lineTo(170f, 297f)
        lineTo(164f, 293f)
        lineTo(174f, 275f)
        lineTo(165f, 271f)
        lineTo(182f, 254f)
        lineTo(195f, 220f)
        lineTo(155f, 187f)
        close()
    }

    private fun DrawScope.printFace() = drawImage(source, srcSize = size400, dstSize = size400)

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        printFace()
        clipPath(repair) {
            val tile = IntSize(25, 25)
            for (y in 155..295 step 25) for (x in 140..278 step 25) {
                drawImage(source, IntOffset(211, 160), tile, IntOffset(x, y), tile)
            }
            val ink = Color(0xFF594934)
            drawLine(ink, Offset(169f, 156f), Offset(172f, 181f), 1f)
            drawLine(ink, Offset(172f, 181f), Offset(154f, 202f), 1f)
            drawLine(ink, Offset(172f, 173f), Offset(184f, 163f), 1f)
            drawLine(ink, Offset(164f, 274f), Offset(192f, 268f), 1.3f)
        }
        // Wind back twelve hours, slowing to individual ticks at either end.
        val u = phase % 1f
        val rewind = u * u * (3f - 2f * u)
        val beats = rewind * 1440f
        val step = floor(beats)
        val f = ((beats - step) * 2f).coerceAtMost(1f)
        fun hand(mask: Path, degrees: Float) {
            rotate(degrees, pivot) { clipPath(mask) { printFace() } }
        }
        hand(hour, -360f * rewind)
        hand(minute, -4320f * rewind)
        hand(second, -6f * (step + f * f * (3f - 2f * f)))
        clipPath(pin) { printFace() }
    }
}

