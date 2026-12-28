package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class WatchMotion(private val source: ImageBitmap) : LivingScene {
    private val grain = printGrain()
    private val hub = Offset(185f, 190f)
    private val bezel = Path().apply { addOval(Rect(hub, 104f)) }
    private val lamps = Path().apply {
        addOval(Rect(Offset(188f, 100f), 11.5f))
        addOval(Rect(Offset(277f, 189f), 11.5f))
        addOval(Rect(Offset(180f, 280f), 11.5f))
        addOval(Rect(Offset(92f, 187f), 11.5f))
    }
    private val glass = Path().apply {
        moveTo(138f, 142f)
        cubicTo(165f, 119f, 208f, 117f, 236f, 141f)
        lineTo(197f, 190f)
        lineTo(233f, 240f)
        cubicTo(205f, 265f, 163f, 265f, 134f, 239f)
        lineTo(172f, 190f)
        close()
    }

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase * 12f
        fun ease(start: Float, end: Float): Float {
            val u = ((t - start) / (end - start)).coerceIn(0f, 1f)
            return u * u * (3f - 2f * u)
        }
        fun click(at: Float) = 49f * ease(at, at + .35f) - 4f * ease(at + .35f, at + .49f)
        val angle = click(1.5f) + click(2.35f) + click(3.15f) + click(3.8f) -
            180f * ease(10.2f, 11.42f)
        val lift = ease(.65f, .91f) - ease(4.6f, 4.74f) +
            .55f * (ease(9.86f, 10.1f) - ease(11.5f, 11.73f))
        val active = ease(4.65f, 4.77f) - ease(7.95f, 8.3f)
        val warning = (ease(8.1f, 8.35f) - ease(9.85f, 10.18f)) *
            (.74f + .25f * cos(tau * t * 2f))
        val flash = ease(4.7f, 4.82f) - ease(4.82f, 5.6f)
        val lime = Color(0xFFC6FF39)
        val red = Color(0xFFFF4125)
        drawImage(source)
        val housing = Color(0xFF161611)
        drawCircle(housing, 105f, hub)
        translate(2f * lift, -13f * lift) {
            scale(1f + .045f * lift, 1f + .045f * lift, hub) {
                rotate(angle, hub) {
                    drawCircle(housing, 106f, hub)
                    clipPath(bezel) { drawImage(source) }
                    for (mask in listOf(glass, lamps)) {
                        drawPath(mask, Color(0xFFF4FFBA), alpha = active * .64f)
                        drawPath(mask, red, alpha = warning)
                    }
                    clipPath(glass) {
                        val x = 70f + 245f * ease(.85f, 1.55f)
                        drawLine(Color.White.copy(alpha = .35f), Offset(x, 118f),
                            Offset(x - 38f, 265f), 15f)
                    }
                }
            }
        }
        val intensity = active * (.31f + .09f * sin(tau * t)) + flash * .55f + warning * .32f
        drawCircle(Brush.radialGradient(listOf(if (warning > .1f) red else lime, Color.Transparent),
            hub, 173f + flash * 150f), 330f, hub, alpha = intensity.coerceIn(0f, 1f))
        if (flash > 0f) {
            val wave = ease(4.74f, 5.6f)
            drawCircle(lime, 69f + wave * 240f, hub, alpha = flash, style = Stroke(9f - wave * 8f))
        }
        scale(2f / 3f, 2f / 3f, Offset.Zero) { drawImage(grain, alpha = .4f) }
    }
}
