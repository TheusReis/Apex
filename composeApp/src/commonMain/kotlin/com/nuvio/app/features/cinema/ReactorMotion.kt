package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.sin

internal class ReactorMotion(private val source: ImageBitmap) : LivingScene {
    private val core = polygon(203,108, 284,248, 124,248)
    private val hub = Offset(204f, 199f)
    private val shade = Brush.radialGradient(
        listOf(Color(0xFF350E15), Color(0xEE350E15), Color.Transparent), hub, 126f
    )
    private val gold = Color(0xFFFFB841)
    private val hot = Color(0xFFFFF5CD)
    private val iron = Color(0xFF391A19)

    // Local Y points towards the centre of the chamber for each piston.
    private class Piston(val pivot: Offset, val angle: Float, val width: Float, val plate: Path)
    private val pistons = listOf(
        Piston(Offset(206f,71f), 0f, 55f, polygon(178,71, 235,71, 235,101, 178,101)),
        Piston(Offset(204f,331f), 180f, 73f, polygon(166,331, 166,298, 169,290, 240,290, 242,298, 242,331)),
        Piston(Offset(87f,223f), -90f, 49f, polygon(87,198, 120,198, 120,248, 87,247)),
        Piston(Offset(321f,223f), 90f, 49f, polygon(288,198, 321,198, 321,247, 288,248))
    )

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = (phase % 1f) * 12f
        fun step(start: Float, duration: Float) = ramp((t - start) / duration)
        val charge = step(2.1f, 2.3f) - step(8.3f, 1.7f)
        val ignition = step(4.15f, .24f) - step(4.39f, .85f)
        val pulse = charge * (.5f + .5f * sin(t * tau * 1.5f))
        drawImage(source, Offset.Zero)
        drawRect(shade, size = Size(400f, 400f), alpha = .87f * (1f - charge))
        drawPath(core, iron, alpha = .85f * (1f - charge))
        drawPath(core, gold, style = Stroke(2f), alpha = .35f + .65f * charge)
        val fill = step(1.8f, 2.45f) - step(8.5f, 1.4f)
        if (fill > 0f) {
            val edge = 248f - 140f * fill
            clipPath(core) {
                clipRect(0f, edge, 400f, 400f) {
                    drawImage(source, Offset.Zero)
                    drawLine(gold, Offset(124f, edge), Offset(284f, edge), 6f)
                }
            }
        }

        pistons.forEachIndexed { index, piston ->
            val delay = if (index < 2) 0f else .72f
            val lock = step(.25f + delay, .68f) - step(10.8f - delay, .85f)
            val travel = 23f * lock - 10f * charge - 5f * ignition
            if (travel > 0f) {
                val p = piston.pivot
                rotate(piston.angle, p) {
                    drawRect(iron, Offset(p.x - piston.width / 2f, p.y), Size(piston.width, travel + 1f))
                    for (sign in -1..1 step 2) {
                        val x = p.x + sign * piston.width * .24f
                        val a = Offset(x, p.y)
                        val b = Offset(x, p.y + travel)
                        drawLine(Color(0xFFA7602A), a, b, 10f)
                        drawLine(gold, a, b, 5f)
                        drawLine(hot, a, b, 1.5f)
                    }
                }
                val delta = when (index) {
                    0 -> Offset(0f, travel)
                    1 -> Offset(0f, -travel)
                    2 -> Offset(travel, 0f)
                    else -> Offset(-travel, 0f)
                }
                translate(delta.x, delta.y) {
                    drawPath(piston.plate, iron, style = Stroke(3f))
                    clipPath(piston.plate) { drawImage(source, Offset.Zero) }
                }
            }
        }
        glow(204f, 199f, 157f, gold, .28f * charge + .18f * pulse)
        glow(204f, 199f, 242f, hot, .84f * ignition)
    }
}
