package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.*
import kotlin.random.Random

internal class KatanaMotion(private val source: ImageBitmap) : LivingScene {
    private val artPivot = Offset(200f, 200f)
    private val gold = Color(0xFFFFB531)
    private val ivory = Color(0xFFFFF7CF)

    // The two swords are mirror prints. Use the uninterrupted edge of the
    // foreground katana for the entire rear blade, including the hidden bevel.
    private val sword = polygon(
        375,8, 373,20, 367,39, 358,57, 345,75, 326,98, 300,127,
        259,169, 215,214, 178,247, 158,265, 153,271, 159,284,
        160,294, 157,298, 150,298, 139,290, 43,373, 32,382,
        27,380, 15,366, 14,360, 25,351, 119,263, 114,251,
        114,245, 118,241, 126,243, 136,251, 142,247, 149,242,
        180,216, 199,199, 240,162, 282,120, 316,82, 349,42
    )
    private val paper = ImageBitmap(400,400).also { bitmap ->
        val canvas = Canvas(bitmap)
        val ink = Paint()
        val rng = Random(112)
        // Sample only the clear strip of paper between the tips.
        for (y in 0 until 400 step 32) for (x in 0 until 400 step 40) {
            canvas.drawImageRect(source, IntOffset(167+rng.nextInt(24),125+rng.nextInt(12)),
                IntSize(40,32), IntOffset(x,y), IntSize(40,32), ink)
        }
        ink.color = Color(0xD820101B)
        for (row in -48..48) for (col in -48..48) {
            val x = 200f + col*10f + row*6f
            val y = 200f - col*6f + row*10f
            if (x !in -6f..406f || y !in -6f..406f) continue
            val radius = 4.5f*ramp((abs(x*.78f+y-357f)-72f)/190f)
            if (radius > .35f) canvas.drawCircle(Offset(x,y),radius*(.84f+.24f*rng.nextFloat()),ink)
        }
    }

    private val hits = floatArrayOf(2.6f, 5.5f, 8.15f, 10.5f)

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = (phase % 1f)*12f
        drawImage(paper, Offset.Zero)
        var open = 0f
        hits.forEachIndexed { i, hit ->
            val dt = t-hit
            val windup = if (i == 0) 2.1f else 1.82f
            open += ramp((dt+windup)/1.05f)*(1-ramp((dt+.5f)/.5f))
            if (dt in 0f..1f) open -= .055f*sin(dt*21)*exp(-dt*5)*(1-ramp(dt))
        }
        val zoom = .76f-.12f*ramp(open*1.7f)
        for (side in listOf(1,-1)) {
            translate(left = side*58f*open) {
                scale(-side*zoom,zoom,artPivot) {
                    rotate(-48f*open,artPivot) {
                        clipPath(sword) { drawImage(source,Offset.Zero) }
                    }
                }
            }
        }
        for (hit in hits) {
            val dt = t-hit
            if (dt !in 0f.. .92f) continue
            val flash = exp(-dt*12)
            glow(200f,210f,110f,gold,flash)
            glow(200f,210f,45f,Color.White,flash)
            val origin = Offset(200f,210f)
            scale(1f,.045f,origin) { glow(200f,210f,182f,ivory,flash) }
            repeat(36) { i ->
                val angle = i*2.4f+hit
                val speed = Offset(cos(angle),sin(angle))*(110f+i*7f)
                val point = origin+speed*dt+Offset(0f,215f*dt*dt)
                val tail = point-(speed+Offset(0f,430f*dt))*.045f
                val alpha = 1-ramp(dt/(.39f+i*.015f))
                drawLine(gold,tail,point,3f,StrokeCap.Round,alpha=alpha*.72f)
                drawLine(ivory,tail,point,1.2f,StrokeCap.Round,alpha=alpha)
            }
        }
    }
}
