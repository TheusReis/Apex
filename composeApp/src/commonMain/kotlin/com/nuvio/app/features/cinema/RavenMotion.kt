package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class RavenMotion(private val source: ImageBitmap) : LivingScene {
    // Preserve the fine serrations along the crown without moving the pale glass.
    private val ink = source.pigment(-5f, 0f, 0f, 810f)
    private val head = polygon(
        208,137, 224,114, 230,101, 247,86, 265,80, 286,82, 306,91,
        330,95, 343,108, 339,112, 315,114, 300,119, 300,133,
        295,145, 281,153, 266,142, 248,135, 229,134
    )
    private val glass = Brush.radialGradient(
        listOf(Color(0xFFF1D3DF), Color(0xFFEAC0D9), Color(0xFFD49ACB)),
        Offset(260f,132f), 82f
    )
    private val paper = printGrain()
    private val neck = polygon(217,139, 239,125, 257,117, 287,120, 294,151, 269,157, 247,135)
    private val wing = polygon(
        89,291, 125,240, 142,228, 119,238, 136,211, 159,192,
        146,197, 172,169, 165,171, 194,145, 216,134, 242,130,
        262,141, 272,157, 258,192, 211,221, 179,237, 142,256
    )
    private val eye = Offset(277.6f,101f)
    private val lid = Color(0xFF26212E)

    private fun pulse(t: Float, center: Float, span: Float): Float =
        wave(tau * ((t - center) / span + .5f).coerceIn(0f, 1f))

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = (phase % 1f) * 12f
        val listen = pulse(t,2.5f,3.6f) + pulse(t,9.2f,2.8f)
        val nod = pulse(t,5.6f,.82f) + .55f*pulse(t,6.3f,.66f)
        val blink = pulse(t,1.35f,.23f) + pulse(t,5.62f,.26f) + pulse(t,10.7f,.2f)
        drawImage(source)
        drawPath(head, glass)
        clipPath(head) {
            drawImage(paper, alpha=.5f)
            drawLine(lid, Offset(202f,133f), Offset(346f,138f), 2.8f)
            drawLine(lid, Offset(252f,85f), Offset(304f,140f), 2.2f)
        }
        // Keep the neck joint under the shoulder as the bird tilts its head.
        drawPath(neck, lid)
        rotate(14f*nod - 11f*listen, Offset(264f,134f)) {
            clipPath(head) { drawImage(ink) }
            if (blink > 0f) {
                drawCircle(lid, 6.6f, eye)
            }
            scale(1f, 1f-.98f*blink, eye) {
                clipRect(271f,95f,284f,107f) { drawImage(source) }
            }
        }
        val ruffle = pulse(t,7.3f,1.6f) * (1f + .22f*sin(tau*t*3f))
        rotate(2f*wave(tau*t/4f) + 7f*ruffle, Offset(244f,153f)) {
            clipPath(wing) { drawImage(ink) }
        }
    }
}

