package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.cos
import kotlin.math.sin

internal class SpyMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val left = Offset(39f, 43f)
    private val right = Offset(354f, 47f)
    private val brass = Color(0xFFFFE3A7)
    private val dial = Path().apply { addOval(Rect(Offset.Zero, 39f)) }
    private val blade = Path().apply {
        moveTo(356f, 205f)
        lineTo(380f, 146f)
        lineTo(360f, 206f)
        close()
    }

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val t = tau * (phase % 1f)
        drawImage(source)
        // Borrow uninterrupted paper from below the knife for both dial beds.
        for (center in listOf(left, right)) {
            translate(center.x, center.y) {
                clipPath(dial) {
                    scale(1.5f, pivot = Offset.Zero) { drawImage(source, Offset(-370f, -320f)) }
                }
                if (center == right) {
                    clipRect(-6f, 37f, 6f, 44f) { drawImage(source, Offset(-370f, -320f)) }
                }
                val direction = if (center == left) 1f else -1f
                val pulse = .5f + .5f * direction * cos(4f * t)
                val radius = 32f + 4f * pulse
                val extent = radius + 4f
                val sweep = direction * (360f * phase + 12f * sin(4f * t))
                repeat(4) { index ->
                    drawArc(
                        brass, sweep + index * 90f, 54f, false,
                        Offset(-extent, -extent), Size(2f * extent, 2f * extent),
                        alpha = .35f + .4f * pulse, style = Stroke(1.2f)
                    )
                }
                rotate(direction * 90f * phase + 9f * sin(3f * t), Offset.Zero) {
                    repeat(8) { index ->
                        rotate(index * 45f, Offset.Zero) {
                            val end = Offset(0f, if (index % 2 == 0) radius else radius * .7f)
                            drawLine(brass, Offset.Zero, end, 2.5f)
                            drawCircle(brass, if (index % 2 == 0) 3.6f else 2.7f, end)
                        }
                    }
                }
            }
        }
        // Frame the surveillance shot, then close opposing shutter blades.
        val shot = (phase * 2f) % 1f
        val aim = ramp(shot/.27f)*(1f-ramp((shot-.67f)/.29f))
        val aperture = ramp((shot-.48f)/.045f)*(1f-ramp((shot-.54f)/.06f))
        val lens = Offset(200f+46f*sin(t),182f+24f*cos(2f*t))
        val radius = 128f - 50f*aim
        for (side in listOf(-1f,1f)) for (row in listOf(-1f,1f)) {
            val corner = lens + Offset(side*radius,row*radius*.79f)
            drawLine(brass,corner,corner-Offset(side*27f,0f),3f,alpha=aim)
            drawLine(brass,corner,corner-Offset(0f,row*27f),3f,alpha=aim)
        }
        if (aperture > 0f) {
            rotate(-21f, Offset(200f,200f)) {
                val h = 300f*aperture
                for (y in listOf(-100f,500f-h)) {
                    drawRect(Color(0xff0d2526),Offset(-100f,y),Size(600f,h))
                    for (i in 1..6) drawLine(Color(0xff284340),Offset(-100f,y+i*h/7f),
                        Offset(500f,y+i*h/7f),2f)
                }
            }
        }
        val travel = (phase * 3f) % 1f
        val point = Offset(358f + 22f * travel, 205f - 59f * travel)
        val shine = sin(travel * tau * .5f)
        clipPath(blade) {
            drawCircle(Color.White, 9f, point, alpha = shine * .8f)
        }
        rotate(20f, point) {
            val span = Offset(8f * shine, 0f)
            drawLine(Color.White, point - span, point + span, 1.4f, alpha = shine)
        }
    }
}

