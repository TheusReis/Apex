package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class GuitarMotion(private val source: ImageBitmap) : LivingScene {
    private class Cap(val x: Float, val y: Float, val radius: Float, val height: Float) {
        val rim = Path().apply {
            moveTo(x-radius, y)
            cubicTo(x-radius, y-height*.42f, x-radius*.63f, y-height*.46f, x-radius*.32f, y-height*.88f)
            cubicTo(x-radius*.05f, y-height*1.14f, x+radius*.21f, y-height, x+radius*.43f, y-height*.7f)
            cubicTo(x+radius*.77f, y-height*.52f, x+radius, y-height*.37f, x+radius, y)
            quadraticBezierTo(x, y-height*.46f, x-radius, y)
            close()
        }
    }

    private val caps = listOf(
        Cap(191f,164f,30f,18f), Cap(226f,194f,33f,19f),
        Cap(237f,235f,55f,32f), Cap(221f,272f,29f,17f),
        Cap(279f,293f,40f,25f), Cap(245f,333f,40f,24f)
    )
    private val string = Path()
    private val gold = Color(0xFFFFDB91)

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        drawImage(source)
        // Two alternating arpeggios. Each note travels down to a different cap.
        for (i in 0..5) {
            val beat = (phase % 1f)*2f
            val order = if (beat < 1f) i else 5-i
            val age = beat%1f - order*.125f
            if (age in 0f..0.36f) {
                val strength = (age * 64f).coerceAtMost(1f) * (1f-age/.36f)
                val bend = 8f*strength*sin(tau*age*20f)
                val x = 75f+i*3.6f
                val end = 167f+i*5.4f
                string.reset()
                string.moveTo(x, 48f)
                string.quadraticBezierTo((x+end)*.5f+bend, 158f, end, 268f-i)
                drawPath(string, gold, alpha = strength*.92f, style = Stroke(2.2f))
                glow(136f+i*4.6f,193f,15f,gold,.42f*strength)
            }
        }
        caps.forEachIndexed { i, cap ->
            for (pass in 0..1) {
                val note = pass + (if (pass == 0) i else 5-i)*.125f
                val t = (phase*2f-note-.065f+2f)%2f
                if (t > .76f) continue
                val pulse = sin(PI.toFloat()*(t/.67f).coerceAtMost(1f)).pow(2)
                val pivot = Offset(cap.x,cap.y)
                if (pulse > 0f) {
                    scale(1f+.12f*pulse,1f+.32f*pulse,pivot) {
                        clipPath(cap.rim) { drawImage(source) }
                    }
                    glow(cap.x,cap.y-3f,cap.radius*.8f,gold,.38f*pulse)
                }
                for (j in 0..7) {
                    val u = (t-j*.02f)/.62f
                    if (u !in 0f..1f) continue
                    val a = sin(PI.toFloat()*u).coerceAtLeast(0f)
                    val side = if (j%2 == 0) 1f else -1f
                    val x = cap.x + side*cap.radius*(.38f+j*.072f) +
                        u*(32f+side*18f+12f*sin(i+j+tau*u))
                    val y = cap.y+3f-u*(55f+j*6f)+8f*sin(PI.toFloat()*u*2f)
                    drawCircle(gold, 1.1f+j*.14f, Offset(x,y), alpha = a*.87f)
                }
            }
        }
    }
}
