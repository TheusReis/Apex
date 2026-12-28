package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class WindenMotion(private val source: ImageBitmap) : LivingScene {
    private val grain = printGrain()
    private val coat = polygon(
        152,90,159,70,183,42,198,34,211,41,237,73,244,88,241,100,
        233,106,251,117,285,248,255,258,246,202,260,330,239,336,
        197,336,194,330,167,327,153,329,133,324,146,210,136,258,
        106,248,142,119,161,107
    )
    private val left = polygon(105,249,142,116,149,122,156,149,145,211,137,259)
    private val right = polygon(249,115,286,249,255,259,237,149,244,122)
    private val void = Color(0xff202528)
    private val gold = Color(0xffffcb51)
    private val center = Offset(198f,197f)
    private val mask = polygon(150,30,246,30,246,104,255,116,291,252,257,265,
        267,338,128,341,135,263,101,252,139,113,150,104)

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val a = phase*tau
        val gust = wave(3*a)
        val pull = wave(a)
        drawImage(source)
        drawPath(mask,void)
        glow(198f,197f,178f,Color(0xff91babb),.42f*pull)
        repeat(3) { i ->
            val t = (phase*3+i/3f)%1f
            val r = 158f-91*t
            val alpha = wave(t*tau)*(.12f+.61f*pull)
            rotate(phase*360+i*120,center) {
                drawCircle(gold,r,center,alpha*.34f,Stroke(1f))
                drawArc(gold,0f,78f,false,center-Offset(r,r),Size(2*r,2*r),
                    alpha=alpha,style=Stroke(1.6f))
                glow(198f+r,197f,11f,gold,alpha)
            }
            scale(.61f+.58f*t,.71f+.35f*t,center) {
                translate((1-t)*61*sin(a+i*2.0944f),0f) {
                    drawPath(coat,gold,alpha*.39f,Stroke(1.3f))
                }
            }
        }
        translate(4*sin(3*a),6*cos(2*a)) {
            rotate(2*sin(3*a),center) {
                // Swing each sleeve around its shoulder, with a slight lag behind the gust.
                fun sleeve(path: Path, x: Float, side: Float) {
                    val pivot = Offset(x,132f)
                    rotate(side*(2+6*gust)+3*sin(3*a-.7f),pivot) {
                        clipPath(path) { drawImage(source) }
                    }
                }
                sleeve(left,148f,1f)
                sleeve(right,245f,-1f)
                // The waist stays fixed. Wind lifts the corners of the split hem independently.
                val drift = 10*sin(3*a-1f)
                val lift = 8*gust
                val skirt = Path().apply {
                    moveTo(142f,269f)
                    cubicTo(140f,290f,137f+drift,309f,132f+drift,324f-lift)
                    cubicTo(155f+drift,334f-lift,168f,319f,194f+drift,331f)
                    lineTo(196f,277f)
                    lineTo(198f+drift,335f)
                    cubicTo(217f,330f,235f+drift,344f,260f+drift,329f-lift)
                    lineTo(252f,269f)
                    close()
                }
                drawPath(skirt,Color(0xfff6b936))
                clipPath(skirt) {
                    for (x in listOf(164f,189f,231f)) {
                        drawPath(Path().apply {
                            moveTo(x,269f)
                            lineTo(x+drift+3,340f)
                            lineTo(x+drift-6,299f)
                            close()
                        },Color(0x55482d10))
                    }
                }
                clipPath(polygon(150,32,245,32,245,106,251,119,239,147,
                    253,272,236,274,215,270,201,292,190,292,181,269,
                    155,275,141,273,155,149,142,118,150,108)) {
                    clipPath(coat) { drawImage(source) }
                }
            }
        }
        drawImage(grain)
    }
}

