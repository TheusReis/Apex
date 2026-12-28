package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class ShieldMotion(private val source: ImageBitmap) : LivingScene {
    private val hub = Offset(198f, 194f)
    private val face = Path().apply { addOval(Rect(hub, 191f)) }
    private val sky = Brush.radialGradient(
        listOf(Color(0xFF39516A), Color(0xFF152339), Color(0xFF080F1E)),
        Offset(145f, 100f), 310f
    )
    private val shade = Brush.radialGradient(
        listOf(Color(0xAC030813), Color.Transparent), Offset.Zero, 166f
    )
    private val edge = Brush.linearGradient(
        listOf(Color(0xFF552821), Color(0xFFFFCC90), Color(0xFF7C392A), Color(0xFF321924)),
        hub - Offset(190f, 0f), hub + Offset(190f, 0f)
    )

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val p = phase % 1f
        val a = tau * p
        val depth = wave(a)
        val zoom = .94f - .45f * depth
        val bank = sin(a)
        val tilt = 1f - .64f * bank * bank - .17f * depth
        val x = 200f + 119f * bank * depth
        val y = 200f - 55f * depth
        drawRect(sky, size = Size(400f, 400f))
        translate(x, 368f - 72f * depth) {
            scale(zoom, .11f + .07f * depth, Offset.Zero) {
                drawCircle(shade, 166f, Offset.Zero, alpha = 1f - .65f * depth)
            }
        }
        translate(x - hub.x, y - hub.y) {
            rotate(-32f * bank, hub) {
                scale(zoom, zoom * tilt, hub) {
                    val thickness = 14f * (1f - tilt) / tilt
                    drawCircle(edge, 193f, hub + Offset(0f, thickness))
                    drawCircle(edge, 193f, hub)
                    clipPath(face) {
                        // The artwork stops spinning smoothly as the shield comes home.
                        rotate(360f * (5f * p - 4.9f * sin(a) / tau), hub) {
                            drawImage(source, Offset.Zero)
                        }
                        val sweep = hub + Offset(110f * bank, -60f)
                        drawRect(
                            Brush.linearGradient(
                                listOf(Color.Transparent, Color(0x45FFF4D4), Color.Transparent, Color(0x600B1021)),
                                sweep - Offset(120f, 90f), sweep + Offset(200f, 220f)
                            ),
                            size = Size(400f, 400f)
                        )
                    }
                }
            }
        }
    }
}

