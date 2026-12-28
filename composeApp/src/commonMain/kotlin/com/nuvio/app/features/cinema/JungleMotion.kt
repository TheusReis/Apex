package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.*

internal class JungleMotion(private val source: ImageBitmap) : LivingScene {
    private val blade = polygon(67,365, 98,321, 119,274, 196,180, 202,180,
        232,147, 269,169, 252,193, 252,198, 158,313, 129,339, 98,355)
    private val falls = polygon(132,172, 141,101, 160,46, 247,36, 240,130,
        203,175, 194,177, 166,208, 94,208)
    // Leave a margin of jungle around the moving cloth, tapering at the knot.
    private val ribbon = polygon(290,153, 392,153, 392,272, 270,292,
        259,382, 137,400, 137,340, 186,324, 199,284, 239,236, 293,224,
        318,206, 317,189, 304,183)
    private val foam = Color(0xFFFFFAE5)

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase * tau
        clipPath(ribbon) {
            var y = 153
            while (y < 400) {
                val amplitude = ramp((y-153)/57f) * (6f + 11f*ramp((y-266)/122f))
                val dx = amplitude * (.72f*sin(t*4-y*.047f) + .28f*sin(t*7-y*.082f))
                val h = min(3,400-y)
                translate(left = dx) {
                    drawImage(source, IntOffset(118,y), IntSize(282,h),
                        IntOffset(118,y), IntSize(282,h), filterQuality = FilterQuality.Low)
                }
                y += h
            }
        }
        clipPath(falls) {
            repeat(73) { i ->
                val p = (phase*(15+i%5) + i*.618034f) % 1f
                val x = 158f + (i*37%91) - 22f*(1f-(1f-p).pow(3))
                val start = Offset(x,37f+158*p)
                drawLine(foam.copy(alpha=.46f*sin(PI.toFloat()*p)), start,
                    start+Offset(-3f*(1-p),8f+i%14),1f+i%3,StrokeCap.Round)
            }
            repeat(29) { i ->
                val p = (phase*12+i*.382f)%1f
                drawCircle(foam.copy(alpha=.65f*(1-p)),1f+i%3,
                    Offset(127f+(i*19%52)-15*p,201f-(12+i%22)*sin(p*2.7f)))
            }
        }
        clipPath(blade) {
            val p = (phase*3)%1f
            val center = Offset(283f-269*p,114f+311*p)
            val delta = Offset(-24f,18f)
            drawRect(Brush.linearGradient(listOf(Color.Transparent,foam.copy(alpha=.62f),
                Color.Transparent),center-delta,center+delta),size=androidx.compose.ui.geometry.Size(400f,400f))
        }
    }
}

