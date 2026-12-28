package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class HawkinsMotion(private val source: ImageBitmap) : LivingScene {
    private val canopy = polygon(54,94,343,94,346,170,308,181,235,182,213,216,186,216,169,184,51,167)
    private val fire = Color(0xFFFFBD72)
    private val core = Color(0xFFFFF2BA)
    private val rims = source.pigment(2f,0f,0f,-46f)
    private val highlights = List(2) { j ->
        ImageBitmap(400,400).also { bitmap ->
            val canvas = Canvas(bitmap)
            canvas.drawImage(rims, Offset(if (j == 0) -1.25f else 1.25f,1.6f), Paint())
            canvas.drawImage(rims, Offset.Zero, Paint().apply { blendMode = BlendMode.DstOut })
        }
    }
    private val tint = ColorFilter.tint(fire)

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val a = phase*tau
        val reach = wave(a)
        val tear = ramp((reach-.13f)*1.4f)
        val flash = tear*(.76f+.16f*sin(9*a)+.08f*cos(23*a))
        clipPath(canopy) {
            scale(1f,1f+.075f*reach,Offset(198f,94f)) {
                drawImage(source)
            }
        }
        // The fissure follows the seam between the two inverted crowns.
        val tip = 99f+115f*tear
        val slit = Path()
        fun edge(i: Int, side: Float) {
            val f = i/36f
            val y = 99f+(tip-99f)*f
            val width = tear*(.45f+sin(f*3.141593f)*(21f+3.3f*cos(i*4f+a*2)))
            val x = 198.7f + tear*(1.7f*sin(i*.54f)+sin(i*9f)) + side*width
            if (i == 0 && side < 0) slit.moveTo(x,y) else slit.lineTo(x,y)
        }
        for (i in 0..36) edge(i,-1f)
        for (i in 36 downTo 0) edge(i,1f)
        slit.close()

        drawPath(slit,Color(0xff2a1025),alpha = tear)
        clipPath(slit) {
            for (j in 0..11) {
                val y = 102f + ((phase*2f+j*.08333f)%1f)*118f
                glow(198f+12f*sin(j+a*3),y,18f,fire,.52f*flash)
            }
        }
        drawPath(slit,core,alpha = flash,style = Stroke(2f))
        glow(199f,tip,17f,core,flash)

        // Rock the frames about the tyre contact line as the pressure wave arrives.
        val gust = wave(a-.48f).pow(4)
        for (j in 0..1) {

            val lean = gust*sin(6*a-j*.8f)*.042f
            val matrix = Matrix().apply {
                this[1,0] = lean
                this[3,0] = -330f*lean
            }
            clipRect(if (j == 0) 44f else 215f, if (j == 0) 217f else 233f,
                if (j == 0) 215f else 351f,331f) {
                withTransform({ transform(matrix) }) {
                    drawImage(source)
                    // A displaced light mask leaves a narrow hot edge on the dark metal.
                    drawImage(highlights[j], Offset.Zero,
                        alpha = flash*.72f,colorFilter = tint)
                }

            }
        }
        glow(199f,tip,80f,fire,flash*.72f)
        for (x in listOf(117f,285f)) glow(x,251f,97f,fire,.18f*flash)
        repeat(46) { i ->
            val f = (phase*3+i*.618034f)%1f
            val side = if (i%2 == 0) -1f else 1f
            val p = Offset(199f+side*f*(29+123*wave(13f*i))+6*sin(4*a+i),
                tip+f*(90+88*wave(7f*i))-28*gust*sin(f*3.141593f))
            drawLine(core,p,p+Offset(side*gust*3,1.5f),1.1f,
                alpha = flash*wave(f*tau))
        }
    }
}

