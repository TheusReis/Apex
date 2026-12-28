package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class ThroneMotion(private val source: ImageBitmap) : LivingScene {
    private val ice = Color(0xFFC2EDFF)
    private val ink = Color(0xFF182635)
    private val hilt = polygon(
        193,151, 201,145, 209,151, 208,158, 205,161, 206,181,
        222,183, 223,192, 209,191, 207,198, 195,198, 193,191,
        179,192, 179,183, 196,181, 196,161, 193,158
    )
    private val blade = polygon(195,188,207,188,206,267,201,285,196,267)
    private val grain = printGrain()

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val a = phase*tau
        val lift = ramp((wave(a)-.06f)/.8f)
        val rise = 98f*lift
        drawImage(source)
        // Fill the old guard with the dark steel of the backing swords.
        drawPath(hilt, ink, style = Stroke(3f))
        drawPath(hilt, ink)
        drawPath(blade, ink, style = Stroke(3f))
        drawPath(blade, ink)
        for (side in listOf(-1f,1f)) {
            drawLine(Color(0xFF867F77), Offset(201+side*13,166f),
                Offset(201+side*6,221f), 2f)
        }
        glow(201f,153-rise,85f,ice,.43f*lift)
        translate(top = -rise) {
            drawPath(blade, ink, style = Stroke(4f))
            clipPath(blade) {
                drawImage(source)
                drawPath(blade, ice.copy(alpha = .38f*lift))
                drawLine(ice.copy(alpha = .9f*lift),Offset(196f,189f),Offset(197f,272f),2f)
                val y = 310f-148*lift
                drawLine(Color.White.copy(alpha = .74f*lift), Offset(192f,y+9), Offset(210f,y-9), 8f)
            }
            drawPath(hilt, ink, style = Stroke(3f))
            clipPath(hilt) { drawImage(source) }
            glow(201f,153f,12f,Color.White,lift*.82f)
        }
        // Rime spreads from the existing icicles.
        repeat(32) { i ->
            val x = (i*73f)%400
            val y = if (x < 43 || x > 356) 261f else 0f
            val length = (24+102*wave(i*31f))*ramp(1.6f*lift-.6f*wave(i*7f))
            drawLine(ice.copy(alpha = .58f*lift),Offset(x,y),Offset(x,y+length),1.2f)
            repeat(5) { j ->
                val p = Offset(x,y+length*j/6)
                drawLine(ice.copy(alpha = .5f*lift),p,
                    p+Offset(if (j%2==0) 4f else -4f,length*.14f),.8f)
            }
        }
        drawRect(Brush.verticalGradient(listOf(Color(0xff9adfff),Color.Transparent),0f,350f),size=androidx.compose.ui.geometry.Size(400f,400f),alpha=.32f*lift)
        drawImage(grain, alpha = .14f*lift)
        repeat(145) { i ->
            val depth = i%3
            val t = (phase*(1+depth)+i*.618034f)%1f
            val x = (450+i*137.51f+115*t+14*sin(a*2+i)+8*sin(a*3+i*7))%440-20
            val p = Offset(x,420*t-10)
            val r = .86f+depth*.82f
            drawLine(Color.White.copy(alpha = .38f+.36f*wave(a*3+i)),p,
                p+Offset(.7f+cos(a*2+i),r),r*1.5f,StrokeCap.Round)
        }
    }
}
