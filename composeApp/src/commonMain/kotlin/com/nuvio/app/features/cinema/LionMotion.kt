package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class LionMotion(private val source: ImageBitmap) : LivingScene {
    private val hub = Offset(200f, 200f)
    private val gold = source.pigment(2.1f, 0f, -2.1f, -12f)
    private val ink = Color(0xFF151417)
    private val light = Color(0xFFFFF4BE)
    private val rim = Brush.linearGradient(
        listOf(Color(0xFF743C12), light, Color(0xFFB56C1F), light, Color(0xFF84451A)),
        Offset(64f, 64f), Offset(336f, 336f)
    )
    private val edge = Brush.verticalGradient(
        listOf(Color(0xFF603314), Color(0xFFFFD883), Color(0xFF8E501D),
            Color(0xFF47240E), Color(0xFFCE8738)), 10f, 390f
    )
    private val jaw = Path().apply {
        moveTo(272f, 212f)
        cubicTo(292f, 211f, 293f, 230f, 309f, 225f)
        cubicTo(327f, 222f, 342f, 217f, 359f, 209f)
        lineTo(377f, 250f)
        lineTo(339f, 277f)
        lineTo(302f, 252f)
        lineTo(271f, 232f)
        close()
    }
    private val teeth = Path().apply {
        for (i in 0 until 120) {
            val a = tau * i / 120
            val ray = Offset(cos(a), sin(a))
            moveTo(200f + ray.x * 178f, 200f + ray.y * 178f)
            lineTo(200f + ray.x * 183f, 200f + ray.y * 183f)
        }
    }

    private fun DrawScope.spark(p: Offset, power: Float) {
        if (power <= .001f) return
        glow(p.x, p.y, 24f, light, power * .8f)
        scale(1f, .07f, p) { glow(p.x, p.y, 29f, light, power) }
        scale(.09f, 1f, p) { glow(p.x, p.y, 15f, light, power) }
        drawCircle(light, 2f * power, p)
    }

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase % 1f
        val a = tau * t
        val angle = tau * ramp((t - .32f) / .36f) + .34f * sin(2 * a)
        val width = abs(cos(angle)).coerceAtLeast(.002f)
        val depth = 9f * sin(angle) * if (cos(angle) < 0f) -1f else 1f
        drawRect(ink, size = Size(400f, 400f))
        glow(200f, 200f, 229f, Color(0xFFBC7125), .23f)
        // Project the cylindrical edge between the two elliptical faces.
        drawRect(edge, Offset(200f - abs(depth), 10f), Size(2f * abs(depth), 380f))
        translate(-depth, 0f) {
            scale(width, 1f, hub) { drawCircle(edge, 190f, hub) }
        }
        translate(depth, 0f) {
            scale(width, 1f, hub) {
                drawCircle(rim, 190f, hub)
                drawCircle(ink, 186f, hub)
                drawPath(teeth, rim, style = Stroke(2f))
                drawCircle(rim, 175f, hub, style = Stroke(1.6f))
                val sweep = (3f * t % 1f) * 680f - 140f
                val from = Offset(sweep - 55f, 185f)
                val shine = Brush.linearGradient(listOf(Color.Transparent, light, Color.Transparent),
                    from, from + Offset(110f, 30f))
                drawCircle(shine, 188f, hub, style = Stroke(4f))
                scale(.78f, .78f, hub) {
                    val roar = ramp((t - .72f) * 15f) * (1f - ramp((t - .83f) * 12f))
                    rotate(-3f * roar + sin(3 * a), hub) {
                        // Isolate the foil so the travelling reflection stops at the printed contours.
                        val canvas = drawContext.canvas
                        canvas.saveLayer(Rect(0f, 0f, 400f, 400f), Paint())
                        clipPath(jaw, ClipOp.Difference) { drawImage(gold, Offset.Zero) }
                        rotate(12f * roar, Offset(274f, 219f)) {
                            clipPath(jaw) { drawImage(gold, Offset.Zero) }
                        }
                        drawRect(shine, size = Size(400f, 400f), alpha = .71f, blendMode = BlendMode.SrcAtop)
                        canvas.restore()
                        spark(Offset(292f, 118f), max(roar, ramp(1f - abs(sweep - 273f) / 48f)))
                    }
                }
                spark(Offset(67f, 67f), ramp(1f - abs(sweep - 31f) / 42f))
                spark(Offset(333f, 333f), ramp(1f - abs(sweep - 369f) / 42f))
            }
        }
    }
}
