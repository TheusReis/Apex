package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.*

internal class StencilMotion(private val source: ImageBitmap) : LivingScene {
    private val star = polygon(15,142, 157,140, 200,13, 245,140, 392,142,
        277,226, 323,361, 202,280, 79,361, 122,220)
    private val stroke = polygon(39,246, 345,87, 392,83, 382,130, 90,278, 39,279)
    private class Run(val x: Int, val start: Int, val end: Int, val duration: Float)
    private val runs = listOf(Run(139,239,400,6f), Run(155,232,339,4.4f),
        Run(201,212,254,3f), Run(269,177,229,3.7f))

    // Replace only the stained area. Sample clean paper from the upper arm
    // and navy from above the slash, keeping the distressed print texture.
    private val clean = ImageBitmap(400,400).also { bitmap ->
        val canvas = Canvas(bitmap)
        val paint = Paint()
        canvas.drawImage(source, Offset.Zero, paint)
        for (run in runs) {
            val size = IntSize(10, run.end - run.start)
            canvas.drawImageRect(source, IntOffset(if (run.x == 155) 163 else run.x-17,run.start),size,
                IntOffset(run.x-5,run.start),size,paint)
        }
        canvas.clipPath(stroke)
        fun tile(x: Int, y: Int, w: Int, h: Int) {
            val size = IntSize(w,h)
            for (row in 80..274 step h) {
                for (col in 0..399 step w) {
                    canvas.drawImageRect(source,IntOffset(x,y),size,
                        IntOffset(col-(row % 37),row),size,paint)
                }
            }
        }
        tile(107,111,55,26)
        canvas.clipPath(star)
        tile(85,145,72,40)
    }

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = (phase % 1f) * 12f
        val hit = (t-1.38f).coerceAtLeast(0f)
        val kick = sin(hit*29f)*exp(-hit*5f)
        val zoom = 1f + .085f * wave(phase*tau) + .045f * abs(kick)
        val pivot = Offset(200f,200f)
        clipRect(0f,0f,400f,400f) {
            scale(zoom,zoom,pivot) {
                translate(6f*kick,-3f*kick) {
                    drawImage(clean)
                    val fade = ramp((12f-t)/1.7f)
                    val edge = 400f*ramp((t-1f)/.76f)
                    if (edge > 0f && fade > 0f) {
                        clipPath(stroke) {
                            clipRect(0f,0f,edge,400f) { drawImage(source,alpha=fade) }
                        }
                        for (run in runs) {
                            val age = t - 1.22f - run.x*.001f
                            val depth = ramp(age/run.duration)*(run.end-run.start)
                            if (depth <= 0f) continue
                            val bottom = run.start + depth
                            clipRect(run.x-5f,run.start.toFloat(),run.x+5f,bottom) {
                                drawImage(source,alpha=fade)
                            }
                            val bead = min(1f,depth/6f)*min(1f,(run.end-bottom)/6f)
                            if (bead > 0f) drawOval(Color(0xFF151412),
                                Offset(run.x-2.6f,bottom-4f),Size(5.2f,8f),alpha=fade*bead)
                        }
                    }
                }
            }
        }
    }
}

