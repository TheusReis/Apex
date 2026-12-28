package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class AlchemyMotion(private val source: ImageBitmap) : LivingScene {
    private val ink = source.pigment(0f, -3f, 0f, 444f)
    private val wings = listOf(
        polygon(71,33, 153,33, 160,49, 190,71, 126,76, 95,64),
        polygon(211,71, 242,49, 249,33, 331,33, 305,64, 273,76)
    )
    private val tongue = polygon(119,148, 132,137, 144,126, 162,117, 163,121, 146,133, 133,158)
    private val gold = Color(0xFFFFCE59)
    private val light = ColorFilter.tint(gold)
    private val coil = PathMeasure().apply {
        setPath(Path().apply {
            moveTo(213f,372f)
            cubicTo(241f,327f,174f,346f,175f,308f)
            cubicTo(175f,277f,239f,277f,239f,242f)
            cubicTo(239f,203f,160f,235f,160f,202f)
            cubicTo(160f,166f,242f,169f,242f,123f)
            cubicTo(242f,83f,182f,83f,158f,100f)
        }, false)
    }
    private val trail = Path()

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        drawRect(Color(0xfff3d7b0),size=androidx.compose.ui.geometry.Size(400f,400f))
        scale(.88f,.88f,Offset(200f,200f)) {
        drawImage(source)
        val t = phase % 1f
        val charge = wave(tau*t)
        val flare = charge.pow(5)
        // Borrow unprinted parchment from just below each moving stamp.
        wings.forEachIndexed { i, mask ->
            val side = if (i == 0) -1f else 1f
            val hinge = Offset(200f+side*18f,69f)
            clipPath(mask) { drawImage(source, Offset(-side*48f,-185f)) }
            rotate(-side*(6f*wave(tau*t*4f)+13f*flare), hinge) {
                clipPath(mask) {
                    drawImage(ink)
                    drawImage(ink, alpha = flare*.82f, colorFilter = light)
                }
            }
        }
        val flick = wave(tau*t*3f).pow(5)
        clipPath(tongue) { drawImage(source, Offset(61f,0f)) }
        val mouth = Offset(161f,120f)
        rotate(flick*13f*sin(tau*t*23f), mouth) {
            scale(1f+.38f*flick,1f+.27f*flick,mouth) {
                clipPath(tongue) { drawImage(ink) }
            }
        }
        val head = coil.length*ramp((t-.05f)/.44f)
        if (t < .62f) {
            trail.reset()
            coil.getSegment((head-86f).coerceAtLeast(0f),head,trail,true)
            val a = ramp(t*8f)*ramp((.62f-t)*8f)
            drawPath(trail,gold,alpha = .52f*a,style = Stroke(3f,cap = StrokeCap.Round))
            val point = coil.getPosition(head)
            glow(point.x,point.y,21f,gold,.94f*a)
        }
        glow(158f,100f,13f,gold,.95f*flare)
        val center = Offset(200f,178f)
        for (i in 0..1) {
            val u = (t-.46f-i*.09f)/.33f
            if (u !in 0f..1f) continue
            val radius = 169f*ramp(u)
            val a = sin(PI.toFloat()*u).pow(2)
            drawCircle(gold,radius,center,alpha = a,style = Stroke(2f))
            rotate(60f*u,center) {
                for (j in 0..5) {
                    val angle = tau*j/6f
                    val end = angle+tau/3f
                    drawLine(gold,center+Offset(cos(angle),sin(angle))*radius,
                        center+Offset(cos(end),sin(end))*radius,1.6f,alpha = a)
                }
            }
        }
        }
    }
}
